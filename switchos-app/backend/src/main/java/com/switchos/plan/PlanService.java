package com.switchos.plan;

import com.switchos.common.ApiProblem;
import com.switchos.common.Ist;
import com.switchos.content.ContentRepository;
import com.switchos.engine.EngineModel.PlanResult;
import com.switchos.engine.EngineModel.Profile;
import com.switchos.engine.EngineModel.Synonym;
import com.switchos.engine.EngineModel.TrackGraph;
import com.switchos.engine.PassedTopics;
import com.switchos.engine.RoadmapEngine;
import com.switchos.engine.Scheduler;
import com.switchos.engine.Scheduler.Availability;
import com.switchos.engine.Scheduler.Progress;
import com.switchos.engine.Scheduler.Slot;
import com.switchos.engine.Scheduler.Task;
import com.switchos.engine.Scheduler.Window;
import com.switchos.engine.Scheduler.WorkItem;
import java.sql.Date;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class PlanService {

    public static final int HORIZON_DAYS = 371;
    static final int DEFAULT_SHIFT_MINUTES = 90;

    private final JdbcClient jdbc;
    private final ContentRepository content;
    private final JsonMapper json;
    private final Clock clock;

    public PlanService(JdbcClient jdbc, ContentRepository content, JsonMapper json, Clock clock) {
        this.jdbc = jdbc;
        this.content = content;
        this.json = json;
        this.clock = clock;
    }

    public record ActivePlan(UUID planId, UUID versionId, int versionNo, long releaseId, PlanResult result, String createdBy) {
    }

    public PlanResult preview(OnboardingInput input) {
        long release = content.latestRelease();
        return fit(content.graph(release, input.track()), input, Set.of(), content.synonyms(release), release);
    }

    @Transactional
    public ActivePlan saveOnboarding(UUID userId, OnboardingInput input) {
        jdbc.sql("""
                        insert into onboarding (user_id, target_track, weekly_hours, deadline, answers, jd_text, schedule, updated_at)
                        values (?, ?, ?, ?, ?::jsonb, ?, ?::jsonb, now())
                        on conflict (user_id) do update set target_track = excluded.target_track, weekly_hours = excluded.weekly_hours,
                            deadline = excluded.deadline, answers = excluded.answers, jd_text = excluded.jd_text,
                            schedule = excluded.schedule, updated_at = now()
                        """)
                .params(userId, input.track(), input.weeklyHours(), input.deadline() == null ? null : Date.valueOf(input.deadline()),
                        json.writeValueAsString(input), input.jdText(), json.writeValueAsString(input.schedule()))
                .update();
        boolean existing = activePlan(userId).isPresent();
        return build(userId, existing ? "replan" : "onboarding");
    }

    public Optional<OnboardingInput> onboarding(UUID userId) {
        return jdbc.sql("select answers::text from onboarding where user_id = ?").param(userId).query(String.class).optional()
                .map(text -> json.readValue(text, OnboardingInput.class));
    }

    @Transactional
    public ActivePlan build(UUID userId, String createdBy) {
        OnboardingInput input = onboarding(userId).orElseThrow(() -> ApiProblem.conflict("Finish onboarding first"));
        long release = content.latestRelease();
        Set<String> testedOut = passedTopics(userId);
        TrackGraph graph = content.graph(release, input.track());
        PlanResult result = fit(graph, input, testedOut, content.synonyms(release), release);

        jdbc.sql("insert into skill_report (user_id, track_slug, release_id, report) values (?, ?, ?, ?::jsonb)")
                .params(userId, input.track(), release, json.writeValueAsString(skillReport(result, input, trackName(release, input.track()))))
                .update();
        UUID planId = jdbc.sql("""
                        insert into plan (user_id, track_slug) values (?, ?)
                        on conflict (user_id, track_slug) do update set track_slug = excluded.track_slug returning id
                        """)
                .params(userId, input.track()).query(UUID.class).single();
        int versionNo = nextVersionNo(planId);
        UUID parent = jdbc.sql("select active_version_id from plan where id = ?").param(planId).query(UUID.class).optional().orElse(null);
        UUID versionId = jdbc.sql("""
                        insert into plan_version (plan_id, version_no, release_id, inputs_hash, topics, cut_index, created_by, parent_id)
                        values (?, ?, ?, ?, ?::jsonb, ?, ?, ?) returning id
                        """)
                .params(planId, versionNo, release, result.inputsHash(), json.writeValueAsString(result), result.cutIndex(), createdBy, parent)
                .query(UUID.class).single();
        jdbc.sql("update plan set active_version_id = ? where id = ?").params(versionId, planId).update();
        PlanResult withPassed = PassedTopics.merge(result, graph, testedOut);
        regenerateSchedule(userId, versionId, withPassed, input);
        return new ActivePlan(planId, versionId, versionNo, release, withPassed, createdBy);
    }

    private Set<String> passedTopics(UUID userId) {
        return new HashSet<>(jdbc.sql("select distinct topic_slug from checkpoint_attempt where user_id = ? and score >= 4")
                .param(userId).query(String.class).list());
    }

    @Transactional
    public ActivePlan undo(UUID userId) {
        ActivePlan current = activePlan(userId).orElseThrow(() -> ApiProblem.notFound("Plan"));
        UUID previous = jdbc.sql("select parent_id from plan_version where id = ?").param(current.versionId()).query(UUID.class).optional()
                .orElse(null);
        if (previous == null) {
            throw ApiProblem.conflict("There is no earlier version to go back to");
        }
        jdbc.sql("update plan set active_version_id = ? where id = ?").params(previous, current.planId()).update();
        ActivePlan restored = activePlan(userId).orElseThrow();
        regenerateSchedule(userId, restored.versionId(), restored.result(), onboarding(userId).orElseThrow());
        return restored;
    }

    @Transactional
    public void reschedule(UUID userId) {
        ActivePlan plan = activePlan(userId).orElseThrow(() -> ApiProblem.notFound("Plan"));
        regenerateSchedule(userId, plan.versionId(), plan.result(), onboarding(userId).orElseThrow());
    }

    public Optional<ActivePlan> activePlan(UUID userId) {
        return jdbc.sql("""
                        select p.id, v.id, v.version_no, v.release_id, v.topics::text, v.created_by from onboarding o
                        join plan p on p.user_id = o.user_id and p.track_slug = o.target_track
                        join plan_version v on v.id = p.active_version_id
                        where o.user_id = ?
                        """)
                .param(userId)
                .query((rs, n) -> new ActivePlan(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getInt(3), rs.getLong(4),
                        json.readValue(rs.getString(5), PlanResult.class), rs.getString(6)))
                .optional()
                .map(plan -> withPassedTopics(userId, plan));
    }

    /** Stored versions leave out topics passed before (or after) they were built, so they are added back on every read. */
    private ActivePlan withPassedTopics(UUID userId, ActivePlan plan) {
        Set<String> passed = passedTopics(userId);
        Set<String> kept = new HashSet<>();
        plan.result().topics().stream().filter(t -> !t.cut()).forEach(t -> kept.add(t.slug()));
        if (kept.containsAll(passed)) {
            return plan;
        }
        PlanResult merged = PassedTopics.merge(plan.result(), content.graph(plan.releaseId(), plan.result().trackSlug()), passed);
        return new ActivePlan(plan.planId(), plan.versionId(), plan.versionNo(), plan.releaseId(), merged, plan.createdBy());
    }

    public void saveVersion(UUID userId, PlanResult result, String createdBy) {
        ActivePlan current = activePlan(userId).orElseThrow(() -> ApiProblem.notFound("Plan"));
        UUID versionId = jdbc.sql("""
                        insert into plan_version (plan_id, version_no, release_id, inputs_hash, topics, cut_index, created_by, parent_id)
                        values (?, ?, ?, ?, ?::jsonb, ?, ?, ?) returning id
                        """)
                .params(current.planId(), nextVersionNo(current.planId()), current.releaseId(), result.inputsHash(), json.writeValueAsString(result),
                        result.cutIndex(), createdBy, current.versionId())
                .query(UUID.class).single();
        jdbc.sql("update plan set active_version_id = ? where id = ?").params(versionId, current.planId()).update();
        regenerateSchedule(userId, versionId, result, onboarding(userId).orElseThrow());
    }

    void regenerateSchedule(UUID userId, UUID versionId, PlanResult result, OnboardingInput input) {
        LocalDate today = Ist.today(clock);
        jdbc.sql("delete from scheduled_task where user_id = ? and status = 'pending' and task_date >= ? and sprint_id is null")
                .params(userId, Date.valueOf(today)).update();
        List<WorkItem> missed = jdbc.sql("""
                        update scheduled_task set status = 'moved', updated_at = now()
                        where user_id = ? and status = 'pending' and task_date < ? and sprint_id is null and slot <> 'revise'
                        returning topic_slug, topic_title, slot, minutes
                        """)
                .params(userId, Date.valueOf(today))
                .query((rs, n) -> new WorkItem(rs.getString(1), rs.getString(2), Slot.valueOf(rs.getString(3).toUpperCase()), rs.getInt(4)))
                .list();
        Map<String, Map<Slot, Integer>> done = new HashMap<>();
        Map<String, LocalDate> lastLearn = new HashMap<>();
        Map<String, LocalDate> lastRevised = new HashMap<>();
        jdbc.sql("""
                        select topic_slug, slot, sum(minutes), max(task_date) from scheduled_task
                        where user_id = ? and status = 'done' and sprint_id is null group by topic_slug, slot
                        """)
                .param(userId)
                .query((rs, n) -> {
                    Slot slot = Slot.valueOf(rs.getString(2).toUpperCase());
                    done.computeIfAbsent(rs.getString(1), k -> new EnumMap<>(Slot.class)).put(slot, rs.getInt(3));
                    if (slot == Slot.LEARN) {
                        lastLearn.put(rs.getString(1), rs.getDate(4).toLocalDate());
                    } else if (slot == Slot.REVISE) {
                        lastRevised.put(rs.getString(1), rs.getDate(4).toLocalDate());
                    }
                    return null;
                })
                .list();
        Set<String> withCheckpoint = content.checkpointTopics(content.latestRelease());
        Set<String> passed = passedTopics(userId);
        Map<String, String> titles = new HashMap<>();
        result.topics().forEach(t -> titles.put(t.slug(), t.title()));
        List<WorkItem> work = new ArrayList<>(Scheduler.workFor(
                result.topics().stream().filter(t -> !passed.contains(t.slug())).toList(), done, withCheckpoint::contains));
        List<WorkItem> catchUp = new ArrayList<>();
        for (WorkItem m : missed) {
            for (int i = 0; i < work.size(); i++) {
                WorkItem w = work.get(i);
                if (w.topicSlug().equals(m.topicSlug()) && w.slot() == m.slot()) {
                    work.remove(i);
                    catchUp.add(w);
                    break;
                }
            }
        }
        Set<String> learnPending = new HashSet<>();
        work.stream().filter(w -> w.slot() == Slot.LEARN).forEach(w -> learnPending.add(w.topicSlug()));
        catchUp.stream().filter(w -> w.slot() == Slot.LEARN).forEach(w -> learnPending.add(w.topicSlug()));
        Map<String, LocalDate> learnFinished = new HashMap<>();
        lastLearn.forEach((topic, day) -> {
            if (!learnPending.contains(topic) && titles.containsKey(topic)) {
                learnFinished.put(topic, day);
            }
        });
        Set<LocalDate> sprintDays = new HashSet<>(jdbc.sql("""
                        select distinct task_date from scheduled_task where user_id = ? and sprint_id is not null and task_date >= ?
                        """).params(userId, Date.valueOf(today)).query((rs, n) -> rs.getDate(1).toLocalDate()).list());
        int doneToday = jdbc.sql("""
                        select coalesce(sum(minutes), 0) from scheduled_task
                        where user_id = ? and status = 'done' and task_date = ? and sprint_id is null
                        """).params(userId, Date.valueOf(today)).query(Integer.class).single();
        boolean studiedBefore = jdbc.sql("""
                        select exists (select 1 from scheduled_task where user_id = ? and status = 'done' and task_date < ?)
                        """).params(userId, Date.valueOf(today)).query(Boolean.class).single();
        Progress progress = new Progress(learnFinished, lastRevised, titles, doneToday, !studiedBefore && missed.isEmpty());
        List<Task> tasks = Scheduler.schedule(work, catchUp, progress, availability(input.schedule()), today, HORIZON_DAYS);
        List<Task> keep = tasks.stream()
                .filter(t -> !sprintDays.contains(t.date()) && !(t.slot() == Slot.REVISE && t.date().isBefore(today)))
                .toList();
        for (int from = 0; from < keep.size(); from += 200) {
            List<Task> chunk = keep.subList(from, Math.min(keep.size(), from + 200));
            List<Object> args = new ArrayList<>();
            for (Task t : chunk) {
                args.addAll(List.of(versionId, userId, Date.valueOf(t.date()), t.windowLabel(), t.slot().name().toLowerCase(), t.topicSlug(),
                        t.topicTitle(), t.minutes(), t.xp()));
            }
            jdbc.sql("insert into scheduled_task (plan_version_id, user_id, task_date, window_label, slot, topic_slug, topic_title, minutes, xp) values "
                            + String.join(", ", java.util.Collections.nCopies(chunk.size(), "(?, ?, ?, ?, ?, ?, ?, ?, ?)")))
                    .params(args)
                    .update();
        }
    }

    public SkillReport skillReport(PlanResult result, OnboardingInput input, String trackName) {
        LocalDate today = Ist.today(clock);
        LocalDate deadline = input.deadline() == null ? null : input.deadline().isAfter(targetEnd(input, today)) ? targetEnd(input, today) : input.deadline();
        return SkillReport.from(result, trackName, today, simulate(result, input, today), deadline, input.weeklyHours());
    }

    public static LocalDate targetEnd(OnboardingInput input, LocalDate today) {
        LocalDate max = today.plusWeeks(RoadmapEngine.MAX_WEEKS);
        return input.deadline() == null || input.deadline().isAfter(max) ? max : input.deadline();
    }

    private LocalDate simulate(PlanResult result, OnboardingInput input, LocalDate today) {
        try {
            Set<String> withCheckpoint = content.checkpointTopics(content.latestRelease());
            List<Task> tasks = Scheduler.schedule(Scheduler.workFor(result.topics(), Map.of(), withCheckpoint::contains), List.of(), Map.of(),
                    availability(input.schedule()), today, HORIZON_DAYS);
            return tasks.isEmpty() ? today : tasks.getLast().date();
        } catch (ApiProblem e) {
            return null;
        }
    }

    private PlanResult fit(TrackGraph graph, OnboardingInput input, Set<String> testedOut, List<Synonym> synonyms, long release) {
        LocalDate today = Ist.today(clock);
        LocalDate end = targetEnd(input, today);
        double factor = 1.0;
        PlanResult result = RoadmapEngine.build(graph, profile(input, testedOut, factor), synonyms, release);
        for (int i = 0; i < 5; i++) {
            LocalDate finish = simulate(result, input, today);
            if (finish == null || !finish.isAfter(end)) {
                break;
            }
            factor *= 0.97 * (ChronoUnit.DAYS.between(today, end) + 1) / (double) (ChronoUnit.DAYS.between(today, finish) + 1);
            result = RoadmapEngine.build(graph, profile(input, testedOut, factor), synonyms, release);
        }
        return result;
    }

    Profile profile(OnboardingInput input, Set<String> testedOut, double capacityFactor) {
        return new Profile(input.years(), input.variant(), input.companyType(), input.weeklyHours(), Ist.today(clock),
                input.deadline(), input.ratings(), testedOut, input.jdText(), capacityFactor);
    }

    public static Availability availability(OnboardingInput.Schedule schedule) {
        Map<DayOfWeek, List<Window>> windows = new EnumMap<>(DayOfWeek.class);
        if ("shift".equals(schedule.mode())) {
            if (schedule.wake() == null || schedule.shiftStart() == null) {
                throw ApiProblem.badRequest("Shift schedules need wake and shiftStart");
            }
            int minutes = schedule.shiftMinutes() == null ? DEFAULT_SHIFT_MINUTES : schedule.shiftMinutes();
            windows.putAll(Scheduler.sameEveryDay(
                    Scheduler.windowsForShift(LocalTime.parse(schedule.wake()), LocalTime.parse(schedule.shiftStart()), minutes),
                    EnumSet.allOf(DayOfWeek.class)));
        } else {
            for (OnboardingInput.Window w : schedule.windows() == null ? List.<OnboardingInput.Window>of() : schedule.windows()) {
                windows.computeIfAbsent(DayOfWeek.valueOf(w.day()), d -> new ArrayList<>())
                        .add(new Window(w.label(), LocalTime.parse(w.start()), w.minutes()));
            }
            windows.values().forEach(list -> list.sort((a, b) -> a.start().compareTo(b.start())));
        }
        if (windows.values().stream().allMatch(List::isEmpty)) {
            throw ApiProblem.badRequest("Add at least one study window");
        }
        return new Availability(windows, schedule.switchDays() == null ? Set.of() : Set.copyOf(schedule.switchDays()),
                schedule.catchUpDay() == null ? DayOfWeek.SUNDAY : DayOfWeek.valueOf(schedule.catchUpDay()));
    }

    public boolean canUndo(UUID versionId) {
        return jdbc.sql("select parent_id is not null from plan_version where id = ?").param(versionId).query(Boolean.class).optional().orElse(false);
    }

    private int nextVersionNo(UUID planId) {
        jdbc.sql("select id from plan where id = ? for update").param(planId).query(UUID.class).optional();
        return jdbc.sql("select coalesce(max(version_no), 0) + 1 from plan_version where plan_id = ?").param(planId).query(Integer.class).single();
    }

    private String trackName(long release, String slug) {
        return content.tracks(release).stream().filter(t -> t.slug().equals(slug)).map(ContentRepository.TrackSummary::name)
                .findFirst().orElse(slug);
    }
}
