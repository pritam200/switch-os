package com.switchos.report;

import com.switchos.auth.SwitchosPrincipal;
import com.switchos.common.ApiProblem;
import com.switchos.common.Ist;
import com.switchos.content.ContentRepository;
import com.switchos.engine.EngineModel.Competency;
import com.switchos.engine.EngineModel.CompetencyGap;
import com.switchos.engine.EngineModel.PlannedTopic;
import com.switchos.engine.EngineModel.Topic;
import com.switchos.engine.EngineModel.TrackGraph;
import com.switchos.plan.OnboardingInput;
import com.switchos.plan.PlanService;
import com.switchos.practice.PracticeService;
import com.switchos.practice.PracticeService.Item;
import com.switchos.practice.PracticeService.ItemProgress;
import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ReportController {

    static final int CHECKPOINT_PASS = 4;
    static final double TOPIC_DONE = 0.9;

    private final PlanService plans;
    private final PracticeService practice;
    private final ContentRepository content;
    private final JdbcClient jdbc;
    private final Clock clock;

    public ReportController(PlanService plans, PracticeService practice, ContentRepository content, JdbcClient jdbc, Clock clock) {
        this.plans = plans;
        this.practice = practice;
        this.content = content;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record AreaReport(String slug, String name, int startLevel, int targetLevel, int score, int topicsTotal, int topicsDone,
                             int questionsTotal, int questionsSolved, int questionsRevise, int checkpointsTotal, int checkpointsPassed,
                             double hoursTotal, double hoursDone, String nextTopicSlug, String nextTopicTitle) {
    }

    public record LiveReport(String trackName, int readinessPercent, LocalDate startDate, LocalDate finishDate, LocalDate deadline,
                             String paceStatus, int weeksLeft, int missedTasks, double plannedHoursPerWeek, double doneHoursPerWeek,
                             int topicsTotal, int topicsDone, int questionsTotal, int questionsSolved, int checkpointsTotal,
                             int checkpointsPassed, double hoursTotal, double hoursDone, List<AreaReport> areas, List<String> focus) {
    }

    @GetMapping("/report")
    public LiveReport report(@AuthenticationPrincipal SwitchosPrincipal me) {
        UUID userId = me.userId();
        PlanService.ActivePlan active = plans.activePlan(userId).orElseThrow(() -> ApiProblem.notFound("Plan"));
        OnboardingInput input = plans.onboarding(userId).orElseThrow(() -> ApiProblem.notFound("Onboarding"));
        LocalDate today = Ist.today(clock);
        TrackGraph graph = content.graph(active.releaseId(), active.result().trackSlug());

        Set<String> passed = new HashSet<>(jdbc.sql("select distinct topic_slug from checkpoint_attempt where user_id = ? and score >= ?")
                .params(userId, CHECKPOINT_PASS).query(String.class).list());
        Set<String> withCheckpoint = new HashSet<>(jdbc.sql("select topic_slug from checkpoint where release_id = ?")
                .param(active.releaseId()).query(String.class).list());
        Map<String, Integer> doneMinutes = new HashMap<>();
        jdbc.sql("select topic_slug, sum(minutes) from scheduled_task where user_id = ? and status = 'done' and slot <> 'revise' group by topic_slug")
                .param(userId).query((rs, n) -> doneMinutes.put(rs.getString(1), rs.getInt(2))).list();

        Map<String, PlannedTopic> planned = new LinkedHashMap<>();
        active.result().topics().stream().filter(t -> !t.cut()).forEach(t -> planned.put(t.slug(), t));
        List<Topic> inScope = graph.topics().stream().filter(t -> planned.containsKey(t.slug()) || passed.contains(t.slug())).toList();
        List<String> slugs = inScope.stream().map(Topic::slug).toList();
        Map<String, List<Item>> catalogue = practice.catalogue(active.releaseId(), slugs);
        Map<String, ItemProgress> progress = practice.progress(userId, slugs);
        Map<String, Integer> ratings = input.ratings() == null ? Map.of() : input.ratings();
        Map<String, CompetencyGap> gaps = new HashMap<>();
        active.result().gaps().forEach(g -> gaps.put(g.slug(), g));

        List<Topic> ordered = new ArrayList<>(inScope);
        Map<String, Integer> order = new HashMap<>();
        List<String> planOrder = new ArrayList<>(planned.keySet());
        for (int i = 0; i < planOrder.size(); i++) {
            order.put(planOrder.get(i), i);
        }
        ordered.sort(Comparator.comparingInt(t -> order.getOrDefault(t.slug(), -1)));

        List<AreaReport> areas = new ArrayList<>();
        int tTotal = 0, tDone = 0, qTotal = 0, qSolved = 0, cTotal = 0, cPassed = 0;
        double hTotal = 0, hDone = 0, weighted = 0;
        Map<String, Integer> firstSeen = new HashMap<>();
        for (Topic t : ordered) {
            firstSeen.putIfAbsent(t.competency(), firstSeen.size());
        }
        List<Competency> competencies = graph.competencies().stream()
                .sorted(Comparator.comparingInt(c -> firstSeen.getOrDefault(c.slug(), Integer.MAX_VALUE))).toList();
        for (Competency c : competencies) {
            int topicsTotal = 0, topicsDone = 0, questionsTotal = 0, questionsSolved = 0, questionsRevise = 0, checkpointsTotal = 0,
                    checkpointsPassed = 0;
            double hoursTotal = 0, hoursDone = 0;
            String nextSlug = null, nextTitle = null;
            for (Topic t : ordered) {
                if (!c.slug().equals(t.competency())) {
                    continue;
                }
                PlannedTopic p = planned.get(t.slug());
                double hours = p != null ? p.hours() : t.hours();
                boolean proven = passed.contains(t.slug());
                double fraction = proven ? 1 : Math.min(1, doneMinutes.getOrDefault(t.slug(), 0) / (hours * 60));
                topicsTotal++;
                hoursTotal += hours;
                hoursDone += hours * fraction;
                if (proven || fraction >= TOPIC_DONE) {
                    topicsDone++;
                } else if (nextSlug == null) {
                    nextSlug = t.slug();
                    nextTitle = t.title();
                }
                if (withCheckpoint.contains(t.slug())) {
                    checkpointsTotal++;
                    if (proven) {
                        checkpointsPassed++;
                    }
                }
                for (Item i : catalogue.getOrDefault(t.slug(), List.of())) {
                    questionsTotal++;
                    ItemProgress ip = progress.get(i.key());
                    if (ip != null && ("solved".equals(ip.status()) || "mastered".equals(ip.status()))) {
                        questionsSolved++;
                    } else if (ip != null && "revise".equals(ip.status())) {
                        questionsRevise++;
                    }
                }
            }
            if (topicsTotal == 0) {
                continue;
            }
            int score = score(hoursDone / hoursTotal, questionsTotal, questionsSolved, checkpointsTotal, checkpointsPassed);
            CompetencyGap g = gaps.get(c.slug());
            areas.add(new AreaReport(c.slug(), c.name(), Math.max(0, Math.min(5, ratings.getOrDefault(c.slug(), 0))),
                    g == null ? 4 : g.target(), score, topicsTotal, topicsDone, questionsTotal, questionsSolved, questionsRevise,
                    checkpointsTotal, checkpointsPassed, round1(hoursTotal), round1(hoursDone), nextSlug, nextTitle));
            tTotal += topicsTotal;
            tDone += topicsDone;
            qTotal += questionsTotal;
            qSolved += questionsSolved;
            cTotal += checkpointsTotal;
            cPassed += checkpointsPassed;
            hTotal += hoursTotal;
            hDone += hoursDone;
            weighted += score * hoursTotal;
        }
        int readiness = hTotal == 0 ? 0 : (int) Math.round(weighted / hTotal);

        LocalDate finish = jdbc.sql("select max(task_date) from scheduled_task where user_id = ? and status = 'pending'")
                .param(userId).query((rs, n) -> rs.getDate(1) == null ? null : rs.getDate(1).toLocalDate()).optional().orElse(null);
        if (finish == null || finish.isBefore(today)) {
            finish = today;
        }
        int missed = jdbc.sql("""
                        select count(*) from scheduled_task where user_id = ? and slot <> 'revise'
                        and (status = 'moved' or (status = 'pending' and task_date < ?))
                        """)
                .params(userId, Date.valueOf(today)).query(Integer.class).single();
        int doneLast28 = jdbc.sql("select coalesce(sum(minutes), 0) from scheduled_task where user_id = ? and status = 'done' and task_date between ? and ?")
                .params(userId, Date.valueOf(today.minusDays(27)), Date.valueOf(today)).query(Integer.class).single();
        LocalDate start = jdbc.sql("select min(task_date) from scheduled_task where user_id = ?").param(userId)
                .query((rs, n) -> rs.getDate(1) == null ? null : rs.getDate(1).toLocalDate()).optional().orElse(today);
        long daysIn = Math.max(1, Math.min(28, ChronoUnit.DAYS.between(start, today) + 1));
        double doneWeekly = round1(doneLast28 / 60.0 / daysIn * 7);
        LocalDate deadline = input.deadline() != null ? input.deadline() : start.plusWeeks(com.switchos.engine.RoadmapEngine.MAX_WEEKS);
        String pace = finish.isAfter(deadline) ? "late"
                : input.deadline() == null ? "default_weeks"
                : !finish.isAfter(deadline.minusDays(7)) ? "on_track" : "tight";

        List<String> focus = new ArrayList<>();
        areas.stream().filter(a -> a.questionsRevise() > 0).sorted(Comparator.comparingInt(AreaReport::questionsRevise).reversed())
                .limit(1).forEach(a -> focus.add(a.name() + ": " + a.questionsRevise() + " question" + (a.questionsRevise() == 1 ? "" : "s")
                        + " marked revise. Clear them before moving on."));
        areas.stream().filter(a -> a.nextTopicTitle() != null && a.startLevel() <= 1 && a.score() < 50)
                .sorted(Comparator.comparingInt(AreaReport::score)).limit(2)
                .forEach(a -> focus.add(a.name() + ": you rated yourself " + a.startLevel() + "/5 and are at " + a.score()
                        + "%. Next topic: " + a.nextTopicTitle() + "."));
        if (missed > 0) {
            focus.add(missed + " task" + (missed == 1 ? " is" : "s are") + " overdue. Re-plan from Today so your finish date stays honest.");
        }

        return new LiveReport(graph.name(), readiness, start, finish, deadline, pace,
                (int) Math.max(0, Math.ceil(ChronoUnit.DAYS.between(today, finish) / 7.0)), missed, round1(input.weeklyHours()), doneWeekly,
                tTotal, tDone, qTotal, qSolved, cTotal, cPassed, round1(hTotal), round1(hDone), areas, focus);
    }

    static int score(double hoursFraction, int questionsTotal, int questionsSolved, int checkpointsTotal, int checkpointsPassed) {
        double value = 0.5 * hoursFraction;
        double weight = 0.5;
        if (questionsTotal > 0) {
            value += 0.3 * questionsSolved / questionsTotal;
            weight += 0.3;
        }
        if (checkpointsTotal > 0) {
            value += 0.2 * checkpointsPassed / checkpointsTotal;
            weight += 0.2;
        }
        return (int) Math.round(100 * value / weight);
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
