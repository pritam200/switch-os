package com.switchos.practice;

import com.switchos.common.ApiProblem;
import com.switchos.common.Ist;
import com.switchos.content.ContentRepository;
import com.switchos.content.ContentRepository.BankQuestion;
import com.switchos.content.ContentRepository.TopicProblem;
import com.switchos.engine.EngineModel.PlannedTopic;
import com.switchos.plan.PlanService;
import com.switchos.progress.ProgressService;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PracticeService {

    static final int[] INTERVALS = {3, 7, 21, 45};
    static final Set<String> STATUSES = Set.of("todo", "attempted", "solved", "revise", "mastered");

    private final JdbcClient jdbc;
    private final Clock clock;
    private final ContentRepository content;
    private final PlanService plans;
    private final ProgressService progress;

    public PracticeService(JdbcClient jdbc, Clock clock, ContentRepository content, PlanService plans, ProgressService progress) {
        this.jdbc = jdbc;
        this.clock = clock;
        this.content = content;
        this.plans = plans;
        this.progress = progress;
    }

    public record Item(String key, String topicSlug, String kind, String title, String difficulty, String url, boolean premium,
                       List<String> keyPoints, int minutes) {
    }

    public record ItemProgress(String key, String status, int attempts, int minutesSpent, String note, LocalDate nextReviewOn,
                               LocalDate firstSolvedOn) {
    }

    public record DueItem(Item item, ItemProgress progress, boolean overdue) {
    }

    public record Update(String key, String topic, String status, Integer minutes, String note) {
    }

    public record UpdateResult(ItemProgress progress, int xpAwarded, ProgressService.Stats stats) {
    }

    public static String questionKey(String topic, String id) {
        return "q:" + topic + ":" + id;
    }

    public static String problemKey(String platform, String id) {
        return "p:" + platform + ":" + id;
    }

    static int estimateMinutes(String kind, String difficulty) {
        if ("problem".equals(kind)) {
            return switch (difficulty == null ? "medium" : difficulty) {
                case "easy" -> 20;
                case "hard" -> 45;
                default -> 30;
            };
        }
        return switch (kind) {
            case "hands_on" -> 30;
            case "design" -> 15;
            default -> 8;
        };
    }

    public Map<String, List<Item>> catalogue(long release, Collection<String> topics) {
        Map<String, List<Item>> byTopic = new LinkedHashMap<>();
        topics.forEach(t -> byTopic.put(t, new ArrayList<>()));
        for (TopicProblem p : content.topicProblems(release, topics)) {
            byTopic.get(p.topicSlug()).add(new Item(problemKey(p.platform(), p.problemId()), p.topicSlug(), "problem", p.title(), p.difficulty(),
                    p.url(), p.premium(), List.of(), estimateMinutes("problem", p.difficulty())));
        }
        for (BankQuestion q : content.questions(release, topics)) {
            byTopic.get(q.topicSlug()).add(new Item(questionKey(q.topicSlug(), q.questionId()), q.topicSlug(), q.kind(), q.prompt(),
                    q.difficulty(), null, false, q.keyPoints(), estimateMinutes(q.kind(), q.difficulty())));
        }
        return byTopic;
    }

    public Map<String, ItemProgress> progress(UUID userId, Collection<String> topics) {
        if (topics.isEmpty()) {
            return Map.of();
        }
        return jdbc.sql("""
                        select p.item_key, p.status, p.attempts, p.minutes_spent, n.body, p.next_review_on, p.first_solved_on
                        from practice_progress p left join note n on n.user_id = p.user_id and n.item_key = p.item_key
                        where p.user_id = :user and p.topic_slug in (:topics)
                        """)
                .param("user", userId).param("topics", topics)
                .query((rs, n) -> new ItemProgress(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getInt(4), rs.getString(5),
                        rs.getDate(6) == null ? null : rs.getDate(6).toLocalDate(), rs.getDate(7) == null ? null : rs.getDate(7).toLocalDate()))
                .list().stream().collect(Collectors.toMap(ItemProgress::key, p -> p));
    }

    public record NoteRow(String key, String topicSlug, String body, Instant updatedAt) {
    }

    public Map<String, String> notes(UUID userId, Collection<String> topics) {
        if (topics.isEmpty()) {
            return Map.of();
        }
        return jdbc.sql("select item_key, body from note where user_id = :user and topic_slug in (:topics)")
                .param("user", userId).param("topics", topics)
                .query((rs, n) -> Map.entry(rs.getString(1), rs.getString(2))).list().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    public List<NoteRow> allNotes(UUID userId) {
        return jdbc.sql("select item_key, topic_slug, body, updated_at from note where user_id = ? order by updated_at desc")
                .param(userId)
                .query((rs, n) -> new NoteRow(rs.getString(1), rs.getString(2), rs.getString(3), rs.getTimestamp(4).toInstant())).list();
    }

    @Transactional
    public NoteRow saveNote(UUID userId, String key, String topic, String body) {
        if (key == null || key.length() > 200 || !(key.startsWith("q:") || key.startsWith("p:") || key.startsWith("t:"))) {
            throw ApiProblem.badRequest("Unknown note target");
        }
        if (topic == null || topic.isBlank() || topic.length() > 120) {
            throw ApiProblem.badRequest("Topic is required");
        }
        boolean inPlan = plans.activePlan(userId).map(a -> a.result().topics().stream().anyMatch(t -> t.slug().equals(topic))).orElse(false);
        if (!inPlan) {
            throw ApiProblem.notFound("Topic");
        }
        String text = body == null ? "" : body.strip();
        if (text.length() > 4000) {
            throw ApiProblem.badRequest("Notes can be at most 4000 characters");
        }
        Instant now = clock.instant();
        if (text.isEmpty()) {
            jdbc.sql("delete from note where user_id = ? and item_key = ?").params(userId, key).update();
            return new NoteRow(key, topic, "", now);
        }
        jdbc.sql("""
                        insert into note (user_id, item_key, topic_slug, body, created_at, updated_at) values (?, ?, ?, ?, ?, ?)
                        on conflict (user_id, item_key) do update set body = excluded.body, topic_slug = excluded.topic_slug,
                            updated_at = excluded.updated_at
                        """)
                .params(userId, key, topic, text, Timestamp.from(now), Timestamp.from(now)).update();
        return new NoteRow(key, topic, text, now);
    }

    static boolean finished(ItemProgress p) {
        return p != null && ("solved".equals(p.status()) || "mastered".equals(p.status()));
    }

    @Transactional
    public UpdateResult update(UUID userId, Update u) {
        if (u.key() == null || !(u.key().startsWith("q:") || u.key().startsWith("p:")) || u.key().length() > 200) {
            throw ApiProblem.badRequest("Unknown question");
        }
        if (!STATUSES.contains(u.status())) {
            throw ApiProblem.badRequest("Status must be one of " + STATUSES);
        }
        PlanService.ActivePlan active = plans.activePlan(userId).orElseThrow(() -> ApiProblem.notFound("Plan"));
        boolean inPlan = active.result().topics().stream().anyMatch(t -> t.slug().equals(u.topic()));
        if (!inPlan || catalogue(active.releaseId(), List.of(u.topic())).get(u.topic()).stream().noneMatch(i -> i.key().equals(u.key()))) {
            throw ApiProblem.notFound("Question");
        }
        LocalDate today = Ist.today(clock);
        Timestamp now = Timestamp.from(clock.instant());
        if ("todo".equals(u.status())) {
            jdbc.sql("delete from practice_progress where user_id = ? and item_key = ?").params(userId, u.key()).update();
            return new UpdateResult(new ItemProgress(u.key(), "todo", 0, 0, null, null, null), 0, progress.stats(userId));
        }
        var existing = jdbc.sql("select status, review_step, next_review_on, first_solved_on from practice_progress where user_id = ? and item_key = ?")
                .params(userId, u.key())
                .query((rs, n) -> new Object[] {rs.getString(1), rs.getInt(2), rs.getDate(3), rs.getDate(4)})
                .optional();
        String previous = existing.map(e -> (String) e[0]).orElse(null);
        int step = existing.map(e -> (Integer) e[1]).orElse(0);
        LocalDate dueOn = existing.map(e -> e[2] == null ? null : ((Date) e[2]).toLocalDate()).orElse(null);
        LocalDate firstSolved = existing.map(e -> e[3] == null ? null : ((Date) e[3]).toLocalDate()).orElse(null);
        boolean wasFinished = "solved".equals(previous) || "mastered".equals(previous);
        boolean isReview = wasFinished && dueOn != null && !dueOn.isAfter(today);
        LocalDate next;
        switch (u.status()) {
            case "attempted" -> next = today.plusDays(2);
            case "revise" -> {
                step = 0;
                next = today.plusDays(1);
            }
            case "solved" -> {
                step = wasFinished ? Math.min(step + 1, INTERVALS.length - 1) : 0;
                next = today.plusDays(INTERVALS[step]);
            }
            default -> {
                step = wasFinished ? step + 1 : INTERVALS.length - 1;
                next = step >= INTERVALS.length ? null : today.plusDays(INTERVALS[Math.min(step, INTERVALS.length - 1)]);
                step = Math.min(step, INTERVALS.length);
            }
        }
        boolean nowFinished = "solved".equals(u.status()) || "mastered".equals(u.status());
        if (nowFinished && firstSolved == null) {
            firstSolved = today;
        }
        int minutes = u.minutes() == null ? 0 : Math.max(0, Math.min(600, u.minutes()));
        if (u.note() != null && !u.note().isBlank()) {
            saveNote(userId, u.key(), u.topic(), u.note());
        }
        jdbc.sql("""
                        insert into practice_progress (user_id, item_key, topic_slug, status, attempts, minutes_spent, note, review_step,
                                                       next_review_on, first_solved_on, updated_at)
                        values (?, ?, ?, ?, 1, ?, ?, ?, ?, ?, ?)
                        on conflict (user_id, item_key) do update set status = excluded.status,
                            attempts = practice_progress.attempts + 1,
                            minutes_spent = practice_progress.minutes_spent + excluded.minutes_spent,
                            note = coalesce(excluded.note, practice_progress.note),
                            review_step = excluded.review_step, next_review_on = excluded.next_review_on,
                            first_solved_on = excluded.first_solved_on, updated_at = excluded.updated_at
                        """)
                .params(userId, u.key(), u.topic(), u.status(), minutes, null, step, next == null ? null : Date.valueOf(next),
                        firstSolved == null ? null : Date.valueOf(firstSolved), now)
                .update();
        jdbc.sql("insert into practice_event (user_id, item_key, status, event_date, created_at) values (?, ?, ?, ?, ?)")
                .params(userId, u.key(), u.status(), Date.valueOf(today), now).update();
        int xp = 0;
        if (nowFinished && !wasFinished && countSource(userId, "practice:" + u.key()) == 0) {
            xp = u.key().startsWith("p:") ? 15 : 10;
            progress.award(userId, "practice:" + u.key(), xp);
        } else if (isReview && countSource(userId, "review:" + u.key() + ":" + today) == 0) {
            xp = 5;
            progress.award(userId, "review:" + u.key() + ":" + today, xp);
        }
        if (xp > 0) {
            progress.grantBadges(userId);
        }
        ItemProgress saved = progress(userId, List.of(u.topic())).get(u.key());
        return new UpdateResult(saved, xp, progress.stats(userId));
    }

    private int countSource(UUID userId, String source) {
        return jdbc.sql("select count(*) from xp_event where user_id = ? and source = ?").params(userId, source).query(Integer.class).single();
    }

    public List<DueItem> due(UUID userId) {
        PlanService.ActivePlan active = plans.activePlan(userId).orElse(null);
        if (active == null) {
            return List.of();
        }
        LocalDate today = Ist.today(clock);
        List<String> topics = active.result().topics().stream().map(PlannedTopic::slug).toList();
        Map<String, ItemProgress> prog = progress(userId, topics);
        List<String> dueTopics = jdbc.sql("""
                        select distinct topic_slug from practice_progress
                        where user_id = :user and next_review_on <= :today and topic_slug in (:topics)
                        """)
                .param("user", userId).param("today", Date.valueOf(today)).param("topics", topics)
                .query(String.class).list();
        if (dueTopics.isEmpty()) {
            return List.of();
        }
        List<DueItem> out = new ArrayList<>();
        catalogue(active.releaseId(), dueTopics).values().forEach(items -> items.forEach(i -> {
            ItemProgress p = prog.get(i.key());
            if (p != null && p.nextReviewOn() != null && !p.nextReviewOn().isAfter(today)) {
                out.add(new DueItem(i, p, p.nextReviewOn().isBefore(today)));
            }
        }));
        out.sort((a, b) -> a.progress().nextReviewOn().compareTo(b.progress().nextReviewOn()));
        return out;
    }


    public Map<Long, List<Item>> assignPractice(UUID userId, long release, List<ScheduledPractice> tasks) {
        Map<Long, List<Item>> out = new HashMap<>();
        if (tasks.isEmpty()) {
            return out;
        }
        List<String> topics = tasks.stream().map(ScheduledPractice::topicSlug).distinct().toList();
        Map<String, List<Item>> catalogue = catalogue(release, topics);
        Map<String, ItemProgress> prog = progress(userId, topics);
        Map<String, Integer> cursor = new HashMap<>();
        for (ScheduledPractice t : tasks) {
            List<Item> open = catalogue.getOrDefault(t.topicSlug(), List.of()).stream().filter(i -> !finished(prog.get(i.key()))).toList();
            int from = cursor.getOrDefault(t.topicSlug(), 0);
            List<Item> picked = new ArrayList<>();
            int used = 0;
            int i = from;
            while (i < open.size() && (picked.isEmpty() || used + open.get(i).minutes() <= t.minutes())) {
                picked.add(open.get(i));
                used += open.get(i).minutes();
                i++;
            }
            if (picked.isEmpty() && !open.isEmpty()) {
                picked.add(open.get((from) % open.size()));
            }
            cursor.put(t.topicSlug(), i);
            out.put(t.taskId(), picked);
        }
        return out;
    }

    public record ScheduledPractice(long taskId, String topicSlug, int minutes) {
    }
}
