package com.switchos.practice;

import com.switchos.auth.SwitchosPrincipal;
import com.switchos.billing.AccessService;
import com.switchos.common.ApiProblem;
import com.switchos.common.Ist;
import com.switchos.content.ContentRepository;
import com.switchos.engine.EngineModel.PlannedTopic;
import com.switchos.plan.PlanService;
import com.switchos.practice.PracticeService.DueItem;
import com.switchos.practice.PracticeService.Item;
import com.switchos.practice.PracticeService.ItemProgress;
import com.switchos.practice.PracticeService.ScheduledPractice;
import com.switchos.progress.ProgressService;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PracticeController {

    private final PracticeService practice;
    private final PlanService plans;
    private final ContentRepository content;
    private final AccessService access;
    private final JdbcClient jdbc;
    private final Clock clock;
    private final ProgressService progressService;

    public PracticeController(PracticeService practice, PlanService plans, ContentRepository content, AccessService access, JdbcClient jdbc,
                              Clock clock, ProgressService progressService) {
        this.progressService = progressService;
        this.practice = practice;
        this.plans = plans;
        this.content = content;
        this.access = access;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record Row(Item item, ItemProgress progress, String note) {
    }

    public record NoteInput(String key, String topic, String body) {
    }

    @PutMapping(path = "/notes", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PracticeService.NoteRow saveNote(@AuthenticationPrincipal SwitchosPrincipal me, @RequestBody NoteInput body) {
        access.requireAccess(me.userId());
        return practice.saveNote(me.userId(), body.key(), body.topic(), body.body());
    }

    public record SearchHit(String type, String topicSlug, String topicTitle, String key, String title, String kind, String snippet) {
    }

    @GetMapping("/search")
    public List<SearchHit> search(@AuthenticationPrincipal SwitchosPrincipal me, @org.springframework.web.bind.annotation.RequestParam String q) {
        String query = q == null ? "" : q.strip().toLowerCase(java.util.Locale.ROOT);
        if (query.length() < 2 || query.length() > 80) {
            return List.of();
        }
        PlanService.ActivePlan active = plans.activePlan(me.userId()).orElseThrow(() -> ApiProblem.notFound("Plan"));
        Map<String, PlannedTopic> topics = new LinkedHashMap<>();
        active.result().topics().forEach(t -> topics.put(t.slug(), t));
        List<SearchHit> hits = new ArrayList<>();
        topics.values().stream().filter(t -> t.title().toLowerCase(java.util.Locale.ROOT).contains(query)
                        || (t.unit() != null && t.unit().toLowerCase(java.util.Locale.ROOT).contains(query)))
                .limit(15).forEach(t -> hits.add(new SearchHit("topic", t.slug(), t.title(), null, t.title(), null, t.unit())));
        practice.catalogue(active.releaseId(), topics.keySet()).forEach((slug, items) -> items.stream()
                .filter(i -> i.title().toLowerCase(java.util.Locale.ROOT).contains(query)
                        || (i.keyPoints() != null && i.keyPoints().stream().anyMatch(k -> k.toLowerCase(java.util.Locale.ROOT).contains(query))))
                .forEach(i -> hits.add(new SearchHit("question", slug, topics.get(slug).title(), i.key(), i.title(), i.kind(), null))));
        practice.allNotes(me.userId()).stream()
                .filter(n -> topics.containsKey(n.topicSlug()) && n.body().toLowerCase(java.util.Locale.ROOT).contains(query))
                .limit(20).forEach(n -> {
                    int at = Math.max(0, n.body().toLowerCase(java.util.Locale.ROOT).indexOf(query) - 40);
                    String snippet = n.body().substring(at, Math.min(n.body().length(), at + 140));
                    hits.add(new SearchHit("note", n.topicSlug(), topics.get(n.topicSlug()).title(), n.key(), "Your note", null, snippet));
                });
        return hits.size() > 60 ? hits.subList(0, 60) : hits;
    }

    public record NoteView(String key, String kind, String title, String body, java.time.Instant updatedAt) {
    }

    public record NoteGroup(String topicSlug, String topicTitle, String unit, List<NoteView> notes) {
    }

    @GetMapping("/notes")
    public List<NoteGroup> notes(@AuthenticationPrincipal SwitchosPrincipal me) {
        PlanService.ActivePlan active = plans.activePlan(me.userId()).orElseThrow(() -> ApiProblem.notFound("Plan"));
        List<PracticeService.NoteRow> all = practice.allNotes(me.userId());
        Map<String, PlannedTopic> topics = new LinkedHashMap<>();
        active.result().topics().forEach(t -> topics.put(t.slug(), t));
        List<String> slugs = all.stream().map(PracticeService.NoteRow::topicSlug).distinct().filter(topics::containsKey).toList();
        Map<String, Item> items = new HashMap<>();
        practice.catalogue(active.releaseId(), slugs).values().forEach(list -> list.forEach(i -> items.put(i.key(), i)));
        Map<String, List<NoteView>> grouped = new LinkedHashMap<>();
        for (PracticeService.NoteRow n : all) {
            if (!topics.containsKey(n.topicSlug())) {
                continue;
            }
            Item i = items.get(n.key());
            String kind = n.key().startsWith("t:") ? "topic" : i == null ? "question" : i.kind();
            String title = n.key().startsWith("t:") ? "Topic notes" : i == null ? "Question no longer in the bank" : i.title();
            grouped.computeIfAbsent(n.topicSlug(), k -> new ArrayList<>()).add(new NoteView(n.key(), kind, title, n.body(), n.updatedAt()));
        }
        List<NoteGroup> out = new ArrayList<>();
        topics.values().stream().filter(t -> grouped.containsKey(t.slug()))
                .forEach(t -> out.add(new NoteGroup(t.slug(), t.title(), t.unit(), grouped.get(t.slug()))));
        return out;
    }

    @PutMapping(path = "/practice", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PracticeService.UpdateResult update(@AuthenticationPrincipal SwitchosPrincipal me, @RequestBody PracticeService.Update body) {
        access.requireAccess(me.userId());
        return practice.update(me.userId(), body);
    }

    @GetMapping("/practice/due")
    public List<DueItem> due(@AuthenticationPrincipal SwitchosPrincipal me) {
        return practice.due(me.userId());
    }

    public record ResourceState(boolean done, Integer helpful) {
    }

    public record TopicPractice(String focus, Integer minutes, List<Row> items, Map<String, ResourceState> resources, String topicNote, String track) {
    }

    @GetMapping("/topics/{slug}/practice")
    public TopicPractice topicPractice(@AuthenticationPrincipal SwitchosPrincipal me, @PathVariable String slug) {
        PlanService.ActivePlan active = plans.activePlan(me.userId()).orElseThrow(() -> ApiProblem.notFound("Plan"));
        if (active.result().topics().stream().noneMatch(t -> t.slug().equals(slug))) {
            throw ApiProblem.notFound("Topic");
        }
        Map<String, ItemProgress> prog = practice.progress(me.userId(), List.of(slug));
        Map<String, String> notes = practice.notes(me.userId(), List.of(slug));
        List<Row> rows = practice.catalogue(active.releaseId(), List.of(slug)).get(slug).stream()
                .map(i -> new Row(i, prog.get(i.key()), notes.get(i.key()))).toList();
        var guide = content.learnGuide(active.releaseId(), slug).orElse(null);
        List<String> ids = content.learnResources(active.releaseId(), slug).stream().map(ContentRepository.LearnResource::id).toList();
        return new TopicPractice(guide == null ? null : guide.focus(), guide == null ? null : guide.minutes(), rows,
                resourceStates(me.userId(), ids), notes.get("t:" + slug), active.result().trackSlug());
    }

    private Map<String, ResourceState> resourceStates(UUID userId, List<String> ids) {
        Map<String, ResourceState> out = new HashMap<>();
        if (ids.isEmpty()) {
            return out;
        }
        jdbc.sql("select resource_id, done, helpful from resource_progress where user_id = :user and resource_id in (:ids)")
                .param("user", userId).param("ids", ids)
                .query((rs, n) -> out.put(rs.getString(1), new ResourceState(rs.getBoolean(2), (Integer) rs.getObject(3)))).list();
        return out;
    }

    public record ResourceUpdate(boolean done, Integer helpful) {
    }

    @PutMapping(path = "/resources/{id}/progress", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResourceState resourceProgress(@AuthenticationPrincipal SwitchosPrincipal me, @PathVariable String id,
                                          @RequestBody ResourceUpdate body) {
        access.requireAccess(me.userId());
        if (body.helpful() != null && body.helpful() != 1 && body.helpful() != -1) {
            throw ApiProblem.badRequest("helpful must be 1, -1 or empty");
        }
        PlanService.ActivePlan active = plans.activePlan(me.userId()).orElseThrow(() -> ApiProblem.notFound("Plan"));
        List<String> topics = active.result().topics().stream().map(PlannedTopic::slug).toList();
        int linked = jdbc.sql("select count(*) from topic_slot where release_id = :release and resource_id = :id and topic_slug in (:topics)")
                .param("release", active.releaseId()).param("id", id).param("topics", topics).query(Integer.class).single();
        if (linked == 0) {
            throw ApiProblem.notFound("Resource");
        }
        jdbc.sql("""
                        insert into resource_progress (user_id, resource_id, done, helpful, updated_at) values (?, ?, ?, ?, ?)
                        on conflict (user_id, resource_id) do update set done = excluded.done, helpful = excluded.helpful,
                            updated_at = excluded.updated_at
                        """)
                .params(me.userId(), id, body.done(), body.helpful(), Timestamp.from(clock.instant())).update();
        return new ResourceState(body.done(), body.helpful());
    }

    public record TodayPractice(Map<Long, List<Row>> tasks, List<DueItem> due, int missedTasks) {
    }

    @GetMapping("/today/practice")
    public TodayPractice todayPractice(@AuthenticationPrincipal SwitchosPrincipal me) {
        PlanSchedule s = schedule(me);
        LocalDate today = Ist.today(clock);
        Map<Long, List<Row>> tasks = new LinkedHashMap<>();
        s.weeks().forEach(w -> w.days().stream().filter(d -> d.date().equals(today))
                .forEach(d -> d.tasks().stream().filter(t -> !t.items().isEmpty()).forEach(t -> tasks.put(t.id(), t.items()))));
        return new TodayPractice(tasks, practice.due(me.userId()), s.missedTasks());
    }

    public record ScheduleTask(long id, String slot, String topicSlug, String topicTitle, String unit, int minutes, int xp, String status,
                               String focus, List<Row> items) {
    }

    public record ScheduleDay(LocalDate date, int dayNo, boolean today, boolean past, int minutes, List<ScheduleTask> tasks) {
    }

    public record WeekTopic(String slug, String title, String unit) {
    }

    public record ScheduleWeek(int weekNo, LocalDate start, String headline, List<WeekTopic> topics, int minutes, int minutesDone,
                               List<ScheduleDay> days) {
    }

    public record PlanSchedule(LocalDate today, LocalDate start, LocalDate end, int totalTasks, int doneTasks, int missedTasks,
                           List<ScheduleWeek> weeks) {
    }

    private record TaskRow(long id, LocalDate date, String slot, String topicSlug, String topicTitle, int minutes, int xp, String status) {
    }

    @GetMapping("/plan/schedule")
    public PlanSchedule schedule(@AuthenticationPrincipal SwitchosPrincipal me) {
        UUID userId = me.userId();
        PlanService.ActivePlan active = plans.activePlan(userId).orElseThrow(() -> ApiProblem.notFound("Plan"));
        LocalDate today = Ist.today(clock);
        List<TaskRow> rows = jdbc.sql("""
                        select id, task_date, slot, topic_slug, topic_title, minutes, xp, status from scheduled_task
                        where user_id = ? and status in ('pending', 'done', 'skipped') and sprint_id is null
                        order by task_date, case slot when 'revise' then 0 when 'learn' then 1 when 'practice' then 2 else 3 end, id
                        """)
                .param(userId)
                .query((rs, n) -> new TaskRow(rs.getLong(1), rs.getDate(2).toLocalDate(), rs.getString(3), rs.getString(4), rs.getString(5),
                        rs.getInt(6), rs.getInt(7), rs.getString(8)))
                .list();
        if (rows.isEmpty()) {
            return new PlanSchedule(today, today, today, 0, 0, 0, List.of());
        }
        Map<String, String> unitOf = new HashMap<>();
        active.result().topics().forEach(t -> unitOf.put(t.slug(), t.unit()));
        var guides = content.learnGuides(active.releaseId());
        List<ScheduledPractice> practiceTasks = rows.stream().filter(r -> "practice".equals(r.slot()) && "pending".equals(r.status()))
                .map(r -> new ScheduledPractice(r.id(), r.topicSlug(), r.minutes())).toList();
        Map<Long, List<Item>> assigned = practice.assignPractice(userId, active.releaseId(), practiceTasks);
        List<String> taskTopics = rows.stream().map(TaskRow::topicSlug).distinct().toList();
        Map<String, ItemProgress> prog = practice.progress(userId, taskTopics);
        Map<String, String> notes = practice.notes(userId, taskTopics);

        LocalDate start = rows.getFirst().date();
        Map<Integer, Map<LocalDate, List<ScheduleTask>>> byWeek = new LinkedHashMap<>();
        int done = 0;
        int missed = 0;
        for (TaskRow r : rows) {
            if ("done".equals(r.status())) {
                done++;
            } else if (r.date().isBefore(today)) {
                missed++;
            }
            int week = (int) (ChronoUnit.DAYS.between(start, r.date()) / 7) + 1;
            var guide = "learn".equals(r.slot()) ? guides.get(r.topicSlug()) : null;
            List<Row> items = assigned.getOrDefault(r.id(), List.of()).stream().map(i -> new Row(i, prog.get(i.key()), notes.get(i.key()))).toList();
            byWeek.computeIfAbsent(week, k -> new LinkedHashMap<>()).computeIfAbsent(r.date(), k -> new ArrayList<>())
                    .add(new ScheduleTask(r.id(), r.slot(), r.topicSlug(), r.topicTitle(), unitOf.getOrDefault(r.topicSlug(), ""), r.minutes(),
                            r.xp(), r.status(), guide == null ? null : guide.focus(), items));
        }
        List<ScheduleWeek> weeks = new ArrayList<>();
        byWeek.forEach((weekNo, days) -> {
            List<ScheduleDay> dayList = new ArrayList<>();
            Map<String, WeekTopic> topics = new LinkedHashMap<>();
            int minutes = 0;
            int minutesDone = 0;
            for (var e : days.entrySet()) {
                int dayMinutes = e.getValue().stream().mapToInt(ScheduleTask::minutes).sum();
                minutes += dayMinutes;
                minutesDone += e.getValue().stream().filter(t -> "done".equals(t.status())).mapToInt(ScheduleTask::minutes).sum();
                e.getValue().stream().filter(t -> !"revise".equals(t.slot()))
                        .forEach(t -> topics.putIfAbsent(t.topicSlug(), new WeekTopic(t.topicSlug(), t.topicTitle(), t.unit())));
                dayList.add(new ScheduleDay(e.getKey(), (int) ChronoUnit.DAYS.between(start, e.getKey()) + 1, e.getKey().equals(today),
                        e.getKey().isBefore(today), dayMinutes, e.getValue()));
            }
            List<WeekTopic> list = List.copyOf(topics.values());
            String headline = list.isEmpty() ? "Revision"
                    : list.stream().limit(2).map(WeekTopic::title).collect(Collectors.joining(" · "))
                            + (list.size() > 2 ? " +" + (list.size() - 2) + " more" : "");
            weeks.add(new ScheduleWeek(weekNo, start.plusDays((weekNo - 1) * 7L), headline, list, minutes, minutesDone, dayList));
        });
        return new PlanSchedule(today, start, rows.getLast().date(), rows.size(), done, missed, weeks);
    }

    public record CountBy(String key, int count) {
    }

    public record TopicTrack(String slug, String title, String unit, int total, int solved, int revise, int attempted, int dueCount) {
    }

    public record HeatDay(LocalDate date, int count) {
    }

    public record Tracker(int total, int solved, int mastered, int revise, int attempted, int notStarted, int problemsSolved,
                          int questionsSolved, List<CountBy> solvedByDifficulty, List<CountBy> solvedByKind, int minutesSpent,
                          int activeDays, List<TopicTrack> topics, List<HeatDay> heatmap, List<DueItem> due, ProgressService.Stats stats) {
    }

    @GetMapping("/tracker")
    public Tracker tracker(@AuthenticationPrincipal SwitchosPrincipal me) {
        UUID userId = me.userId();
        PlanService.ActivePlan active = plans.activePlan(userId).orElseThrow(() -> ApiProblem.notFound("Plan"));
        LocalDate today = Ist.today(clock);
        List<PlannedTopic> planned = active.result().topics().stream().filter(t -> !t.cut()).toList();
        List<String> slugs = planned.stream().map(PlannedTopic::slug).toList();
        Map<String, List<Item>> catalogue = practice.catalogue(active.releaseId(), slugs);
        Map<String, ItemProgress> prog = practice.progress(userId, slugs);
        int total = 0, solved = 0, mastered = 0, revise = 0, attempted = 0, problems = 0, questions = 0, minutes = 0;
        Map<String, Integer> byDifficulty = new LinkedHashMap<>();
        Map<String, Integer> byKind = new LinkedHashMap<>();
        List<TopicTrack> topics = new ArrayList<>();
        for (PlannedTopic t : planned) {
            int tTotal = 0, tSolved = 0, tRevise = 0, tAttempted = 0, tDue = 0;
            for (Item i : catalogue.getOrDefault(t.slug(), List.of())) {
                tTotal++;
                ItemProgress p = prog.get(i.key());
                if (p == null) {
                    continue;
                }
                minutes += p.minutesSpent();
                if (p.nextReviewOn() != null && !p.nextReviewOn().isAfter(today)) {
                    tDue++;
                }
                switch (p.status()) {
                    case "solved", "mastered" -> {
                        tSolved++;
                        if ("mastered".equals(p.status())) {
                            mastered++;
                        } else {
                            solved++;
                        }
                        if ("problem".equals(i.kind())) {
                            problems++;
                        } else {
                            questions++;
                        }
                        byDifficulty.merge(i.difficulty() == null ? "medium" : i.difficulty(), 1, Integer::sum);
                        byKind.merge(i.kind(), 1, Integer::sum);
                    }
                    case "revise" -> tRevise++;
                    default -> tAttempted++;
                }
            }
            total += tTotal;
            revise += tRevise;
            attempted += tAttempted;
            if (tTotal > 0) {
                topics.add(new TopicTrack(t.slug(), t.title(), t.unit(), tTotal, tSolved, tRevise, tAttempted, tDue));
            }
        }
        LocalDate from = today.minusDays(181);
        List<HeatDay> heat = jdbc.sql("""
                        select event_date, count(*) from practice_event where user_id = ? and event_date >= ?
                        group by event_date order by event_date
                        """)
                .params(userId, Date.valueOf(from))
                .query((rs, n) -> new HeatDay(rs.getDate(1).toLocalDate(), rs.getInt(2))).list();
        List<CountBy> diff = new ArrayList<>();
        for (String d : List.of("easy", "medium", "hard")) {
            diff.add(new CountBy(d, byDifficulty.getOrDefault(d, 0)));
        }
        List<CountBy> kinds = byKind.entrySet().stream().map(e -> new CountBy(e.getKey(), e.getValue())).toList();
        int tracked = solved + mastered + revise + attempted;
        return new Tracker(total, solved, mastered, revise, attempted, Math.max(0, total - tracked), problems, questions, diff, kinds,
                minutes, heat.size(), topics, heat, practice.due(userId), progressService.stats(userId));
    }
}
