package com.switchos.progress;

import com.switchos.common.ApiProblem;
import com.switchos.common.Ist;
import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProgressService {

    static final String[] LEVELS = {"Starter", "Explorer", "Builder", "Cloud Cadet", "Problem Solver", "System Thinker", "Interview Ready", "Offer Hunter"};
    static final int XP_PER_LEVEL = 250;

    private final JdbcClient jdbc;
    private final Clock clock;

    public ProgressService(JdbcClient jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record Stats(int xp, int level, String levelName, int xpIntoLevel, int xpPerLevel, int streakDays, int longestStreak,
                        boolean activeToday, List<String> badges) {
    }

    public Stats stats(UUID userId) {
        int xp = jdbc.sql("select coalesce(sum(amount), 0) from xp_event where user_id = ?").param(userId).query(Integer.class).single();
        TreeSet<LocalDate> days = new TreeSet<>(jdbc.sql("""
                        select distinct (created_at at time zone 'Asia/Kolkata')::date from xp_event where user_id = ?
                        """).param(userId).query((rs, n) -> rs.getDate(1).toLocalDate()).list());
        LocalDate today = Ist.today(clock);
        boolean activeToday = days.contains(today);
        int streak = 0;
        LocalDate cursor = activeToday ? today : today.minusDays(1);
        while (days.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        int longest = 0;
        int run = 0;
        LocalDate prev = null;
        for (LocalDate d : days) {
            run = prev != null && prev.plusDays(1).equals(d) ? run + 1 : 1;
            longest = Math.max(longest, run);
            prev = d;
        }
        int level = xp / XP_PER_LEVEL + 1;
        List<String> badges = jdbc.sql("select badge from user_badge where user_id = ? order by earned_at").param(userId).query(String.class).list();
        return new Stats(xp, level, LEVELS[Math.min(level - 1, LEVELS.length - 1)], xp % XP_PER_LEVEL, XP_PER_LEVEL, streak, longest,
                activeToday, badges);
    }

    public record TaskView(long id, LocalDate date, String windowLabel, String slot, String topicSlug, String topicTitle, int minutes,
                           int xp, String status, boolean sprint) {
    }

    public record Today(LocalDate date, List<TaskView> tasks, int minutesPlanned, int minutesDone, Stats stats) {
    }

    public Today today(UUID userId) {
        LocalDate today = Ist.today(clock);
        List<TaskView> tasks = jdbc.sql("""
                        select id, task_date, window_label, slot, topic_slug, topic_title, minutes, xp, status, sprint_id is not null
                        from scheduled_task where user_id = ? and task_date = ? and status in ('pending', 'done', 'skipped')
                        order by case slot when 'revise' then 0 when 'learn' then 1 when 'practice' then 2 else 3 end, id
                        """)
                .params(userId, Date.valueOf(today))
                .query((rs, n) -> new TaskView(rs.getLong(1), rs.getDate(2).toLocalDate(), rs.getString(3), rs.getString(4), rs.getString(5),
                        rs.getString(6), rs.getInt(7), rs.getInt(8), rs.getString(9), rs.getBoolean(10)))
                .list();
        int planned = tasks.stream().mapToInt(TaskView::minutes).sum();
        int done = tasks.stream().filter(t -> t.status().equals("done")).mapToInt(TaskView::minutes).sum();
        return new Today(today, tasks, planned, done, stats(userId));
    }

    public List<TaskView> upcoming(UUID userId, int days) {
        LocalDate today = Ist.today(clock);
        return jdbc.sql("""
                        select id, task_date, window_label, slot, topic_slug, topic_title, minutes, xp, status, sprint_id is not null
                        from scheduled_task where user_id = ? and task_date between ? and ? and status = 'pending'
                        order by task_date, case slot when 'revise' then 0 when 'learn' then 1 when 'practice' then 2 else 3 end, id
                        """)
                .params(userId, Date.valueOf(today), Date.valueOf(today.plusDays(days)))
                .query((rs, n) -> new TaskView(rs.getLong(1), rs.getDate(2).toLocalDate(), rs.getString(3), rs.getString(4), rs.getString(5),
                        rs.getString(6), rs.getInt(7), rs.getInt(8), rs.getString(9), rs.getBoolean(10)))
                .list();
    }

    @Transactional
    public Stats complete(UUID userId, long taskId) {
        Integer xp = jdbc.sql("""
                        update scheduled_task set status = 'done', updated_at = now()
                        where id = ? and user_id = ? and status in ('pending', 'skipped') returning xp
                        """)
                .params(taskId, userId).query(Integer.class).optional()
                .orElseThrow(() -> ApiProblem.notFound("Open task"));
        award(userId, "task:" + taskId, xp);
        grantBadges(userId);
        return stats(userId);
    }

    @Transactional
    public Stats undo(UUID userId, long taskId) {
        int updated = jdbc.sql("update scheduled_task set status = 'pending', updated_at = now() where id = ? and user_id = ? and status = 'done'")
                .params(taskId, userId).update();
        if (updated == 0) {
            throw ApiProblem.notFound("Completed task");
        }
        jdbc.sql("delete from xp_event where user_id = ? and source = ?").params(userId, "task:" + taskId).update();
        return stats(userId);
    }

    @Transactional
    public void skip(UUID userId, long taskId) {
        int updated = jdbc.sql("update scheduled_task set status = 'skipped', updated_at = now() where id = ? and user_id = ? and status = 'pending'")
                .params(taskId, userId).update();
        if (updated == 0) {
            throw ApiProblem.notFound("Open task");
        }
    }

    public void award(UUID userId, String source, int amount) {
        jdbc.sql("insert into xp_event (user_id, source, amount, created_at) values (?, ?, ?, ?)")
                .params(userId, source, amount, java.sql.Timestamp.from(clock.instant())).update();
    }

    public void grantBadges(UUID userId) {
        Stats s = stats(userId);
        List<String> earned = new ArrayList<>();
        int doneTasks = jdbc.sql("select count(*) from scheduled_task where user_id = ? and status = 'done'").param(userId).query(Integer.class).single();
        if (doneTasks >= 1) {
            earned.add("first-task");
        }
        if (s.streakDays() >= 3) {
            earned.add("streak-3");
        }
        if (s.streakDays() >= 7) {
            earned.add("streak-7");
        }
        if (s.xp() >= 500) {
            earned.add("xp-500");
        }
        for (String badge : earned) {
            jdbc.sql("insert into user_badge (user_id, badge) values (?, ?) on conflict do nothing").params(userId, badge).update();
        }
    }
}
