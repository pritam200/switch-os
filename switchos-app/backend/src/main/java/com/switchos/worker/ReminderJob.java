package com.switchos.worker;

import com.switchos.common.Ist;
import com.switchos.config.SwitchosProperties;
import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@EnableScheduling
@ConditionalOnProperty(name = "switchos.worker.enabled", havingValue = "true")
public class ReminderJob {

    private static final Logger log = LoggerFactory.getLogger(ReminderJob.class);
    private static final long REMINDER_LOCK = 0x5317C401L;
    private static final long ROLL_LOCK = 0x5317C402L;

    private final JdbcClient jdbc;
    private final EmailSender email;
    private final Clock clock;
    private final com.switchos.plan.PlanService plans;
    private final String webBaseUrl;
    private final TransactionTemplate tx;
    private final TransactionTemplate perUser;

    public ReminderJob(JdbcClient jdbc, EmailSender email, Clock clock, com.switchos.plan.PlanService plans, SwitchosProperties props,
                       PlatformTransactionManager txManager) {
        this.jdbc = jdbc;
        this.email = email;
        this.clock = clock;
        this.plans = plans;
        this.webBaseUrl = props.webBaseUrl();
        this.tx = new TransactionTemplate(txManager);
        this.perUser = new TransactionTemplate(txManager);
        this.perUser.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    record Due(UUID userId, String email, int tasks, int minutes) {
    }

    @Scheduled(cron = "0 0 7 * * *", zone = "Asia/Kolkata")
    @Transactional
    public void sendReminders() {
        if (!tryLock(REMINDER_LOCK)) {
            return;
        }
        LocalDate today = Ist.today(clock);
        List<Due> due = jdbc.sql("""
                        select u.id, u.email, count(t.id), sum(t.minutes) from app_user u
                        join scheduled_task t on t.user_id = u.id and t.task_date = ? and t.status = 'pending'
                        left join notification_pref p on p.user_id = u.id and p.channel = 'email'
                        join subscription s on s.user_id = u.id
                        where coalesce(p.enabled, true) and u.deleted_at is null
                          and ((s.status = 'trialing' and s.trial_ends_at > now())
                            or (s.status in ('active', 'past_due') and (s.current_period_end is null or s.current_period_end + interval '3 days' > now()))
                            or (s.status = 'cancelled' and s.current_period_end > now()))
                          and not exists (select 1 from reminder_log r where r.user_id = u.id and r.sent_on = ?)
                        group by u.id, u.email
                        """)
                .params(Date.valueOf(today), Date.valueOf(today))
                .query((rs, n) -> new Due(rs.getObject(1, UUID.class), rs.getString(2), rs.getInt(3), rs.getInt(4)))
                .list();
        for (Due d : due) {
            email.send(d.email(), "Today's plan: " + d.tasks() + " tasks, " + d.minutes() + " min",
                    "Your SwitchOS plan for today is ready: " + d.tasks() + " tasks, about " + d.minutes() + " minutes.\n\n"
                            + webBaseUrl + "/today\n\nDon't want these? Turn them off here: " + webBaseUrl + "/settings#notifications");
            jdbc.sql("insert into reminder_log (user_id, sent_on) values (?, ?) on conflict do nothing").params(d.userId(), Date.valueOf(today)).update();
        }
        log.info("Sent {} reminders", due.size());
    }

    @Scheduled(cron = "0 0 2 * * *", zone = "Asia/Kolkata")
    public void rollForward() {
        LocalDate today = Ist.today(clock);
        tx.executeWithoutResult(outer -> {
            if (!tryLock(ROLL_LOCK)) {
                return;
            }
            List<UUID> users = jdbc.sql("""
                            select user_id from scheduled_task where sprint_id is null group by user_id
                            having bool_or(status = 'pending' and task_date < ?) or max(task_date) < ?
                            """)
                    .params(Date.valueOf(today), Date.valueOf(today.plusDays(7)))
                    .query(UUID.class).list();
            int failed = 0;
            for (UUID user : users) {
                try {
                    perUser.executeWithoutResult(inner -> plans.reschedule(user));
                } catch (RuntimeException e) {
                    failed++;
                }
            }
            log.info("Rolled forward {} plans, {} failed", users.size() - failed, failed);
        });
    }

    private boolean tryLock(long key) {
        return jdbc.sql("select pg_try_advisory_xact_lock(?)").param(key).query(Boolean.class).single();
    }
}
