package com.switchos.extras;

import com.switchos.common.ApiProblem;
import com.switchos.common.Ist;
import com.switchos.content.ContentRepository;
import com.switchos.engine.EngineModel.PlannedTopic;
import com.switchos.engine.Scheduler;
import com.switchos.engine.Scheduler.Availability;
import com.switchos.engine.Scheduler.Slot;
import com.switchos.engine.Scheduler.Window;
import com.switchos.plan.OnboardingInput;
import com.switchos.plan.PlanService;
import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SprintService {

    private final JdbcClient jdbc;
    private final PlanService plans;
    private final ContentRepository content;
    private final Clock clock;

    public SprintService(JdbcClient jdbc, PlanService plans, ContentRepository content, Clock clock) {
        this.jdbc = jdbc;
        this.plans = plans;
        this.content = content;
        this.clock = clock;
    }

    public record Sprint(String id, String companySlug, String companyName, int days, LocalDate startDate, LocalDate endDate,
                         List<String> focusTopics, int sourceCount) {
    }

    @Transactional
    public Sprint start(UUID userId, String companySlug, int days) {
        PlanService.ActivePlan active = plans.activePlan(userId).orElseThrow(() -> ApiProblem.notFound("Plan"));
        ContentRepository.Company company = content.company(active.releaseId(), companySlug)
                .orElseThrow(() -> ApiProblem.notFound("Verified interview data for " + companySlug));
        Map<String, String> titles = active.result().topics().stream().collect(Collectors.toMap(PlannedTopic::slug, PlannedTopic::title));
        List<String> focus = company.topicFrequencies().entrySet().stream()
                .filter(e -> titles.containsKey(e.getKey()))
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .map(Map.Entry::getKey).limit(12).toList();
        if (focus.isEmpty()) {
            throw ApiProblem.conflict("None of this company's reported topics are in your plan");
        }
        LocalDate start = Ist.today(clock);
        UUID sprintId;
        try {
            sprintId = jdbc.sql("insert into sprint (user_id, company_slug, days, start_date) values (?, ?, ?, ?) returning id")
                    .params(userId, companySlug, days, Date.valueOf(start)).query(UUID.class).single();
        } catch (DuplicateKeyException e) {
            throw ApiProblem.conflict("You already have a sprint running");
        }
        OnboardingInput input = plans.onboarding(userId).orElseThrow();
        Availability availability = PlanService.availability(input.schedule());
        int cursor = 0;
        for (int d = 0; d < days; d++) {
            LocalDate date = start.plusDays(d);
            for (Window w : availability.windows().getOrDefault(date.getDayOfWeek(), List.of())) {
                int left = w.minutes();
                while (left >= 15) {
                    String topic = focus.get(cursor % focus.size());
                    Slot slot = cursor % 3 == 2 ? Slot.REVISE : Slot.PRACTICE;
                    int minutes = Math.min(left, slot == Slot.REVISE ? 15 : 40);
                    jdbc.sql("""
                                    insert into scheduled_task (plan_version_id, user_id, task_date, window_label, slot, topic_slug, topic_title, minutes, xp, sprint_id)
                                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                                    """)
                            .params(active.versionId(), userId, Date.valueOf(date), w.label(), slot.name().toLowerCase(), topic, titles.get(topic),
                                    minutes, Scheduler.xp(slot), sprintId)
                            .update();
                    left -= minutes;
                    cursor++;
                }
            }
        }
        plans.reschedule(userId);
        return active(userId).orElseThrow();
    }

    public Optional<Sprint> active(UUID userId) {
        return jdbc.sql("select id::text, company_slug, days, start_date from sprint where user_id = ? and ended_at is null")
                .param(userId)
                .query((rs, n) -> {
                    long release = plans.activePlan(userId).map(PlanService.ActivePlan::releaseId).orElseGet(content::latestRelease);
                    Optional<ContentRepository.Company> c = content.company(release, rs.getString(2));
                    LocalDate start = rs.getDate(4).toLocalDate();
                    List<String> focus = jdbc.sql("select distinct topic_title from scheduled_task where sprint_id = ?::uuid")
                            .param(rs.getString(1)).query(String.class).list();
                    return new Sprint(rs.getString(1), rs.getString(2), c.map(ContentRepository.Company::name).orElse(rs.getString(2)),
                            rs.getInt(3), start, start.plusDays(rs.getInt(3) - 1L), focus, c.map(ContentRepository.Company::sourceCount).orElse(0));
                })
                .optional();
    }

    @Transactional
    public void end(UUID userId) {
        int ended = jdbc.sql("update sprint set ended_at = now() where user_id = ? and ended_at is null").param(userId).update();
        if (ended == 0) {
            throw ApiProblem.notFound("Running sprint");
        }
        jdbc.sql("delete from scheduled_task where user_id = ? and sprint_id is not null and status = 'pending'").param(userId).update();
        plans.reschedule(userId);
    }

    public record CompanyView(String slug, String name, String type, int sourceCount) {
    }

    public List<CompanyView> companies() {
        return content.companies(content.latestRelease()).stream()
                .map(c -> new CompanyView(c.slug(), c.name(), c.type(), c.sourceCount())).toList();
    }
}
