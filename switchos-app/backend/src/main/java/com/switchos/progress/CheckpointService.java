package com.switchos.progress;

import com.switchos.common.ApiProblem;
import com.switchos.content.ContentRepository;
import com.switchos.content.ContentRepository.Question;
import com.switchos.plan.PlanService;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class CheckpointService {

    public static final int PASS_SCORE = 4;
    public static final int PASS_XP = 30;

    private final JdbcClient jdbc;
    private final ContentRepository content;
    private final PlanService plans;
    private final ProgressService progress;
    private final JsonMapper json;

    public CheckpointService(JdbcClient jdbc, ContentRepository content, PlanService plans, ProgressService progress, JsonMapper json) {
        this.jdbc = jdbc;
        this.content = content;
        this.plans = plans;
        this.progress = progress;
        this.json = json;
    }

    public record PublicQuestion(int number, String stem, List<String> options) {
    }

    public record QuestionResult(int number, boolean correct, int correctAnswer, String explanation) {
    }

    public record Attempt(String topic, int score, boolean passed, List<QuestionResult> results, int xpAwarded) {
    }

    public List<PublicQuestion> questions(UUID userId, String topic) {
        List<Question> qs = load(userId, topic);
        List<PublicQuestion> out = new ArrayList<>();
        for (int i = 0; i < qs.size(); i++) {
            out.add(new PublicQuestion(i + 1, qs.get(i).stem(), qs.get(i).options()));
        }
        return out;
    }

    @Transactional
    public Attempt attempt(UUID userId, String topic, List<Integer> answers) {
        List<Question> qs = load(userId, topic);
        if (answers == null || answers.size() != qs.size()) {
            throw ApiProblem.badRequest("Answer all " + qs.size() + " questions");
        }
        int score = 0;
        List<QuestionResult> results = new ArrayList<>();
        for (int i = 0; i < qs.size(); i++) {
            boolean correct = answers.get(i) != null && answers.get(i) == qs.get(i).answer();
            score += correct ? 1 : 0;
            results.add(new QuestionResult(i + 1, correct, qs.get(i).answer(), qs.get(i).explanation()));
        }
        Optional<PlanService.ActivePlan> plan = plans.activePlan(userId);
        long release = plan.map(PlanService.ActivePlan::releaseId).orElseGet(content::latestRelease);
        boolean inPlan = plan.map(a -> a.result().topics().stream().anyMatch(t -> t.slug().equals(topic) && !t.cut())).orElse(false);
        boolean passedBefore = jdbc.sql("select exists (select 1 from checkpoint_attempt where user_id = ? and topic_slug = ? and score >= ?)")
                .params(userId, topic, PASS_SCORE).query(Boolean.class).single();
        jdbc.sql("insert into checkpoint_attempt (user_id, release_id, topic_slug, score, answers) values (?, ?, ?, ?, ?::jsonb)")
                .params(userId, release, topic, score, json.writeValueAsString(answers)).update();
        boolean passed = score >= PASS_SCORE;
        int xp = 0;
        if (passed && !passedBefore) {
            xp = PASS_XP;
            progress.award(userId, "checkpoint:" + topic, xp);
            jdbc.sql("insert into user_badge (user_id, badge) values (?, 'first-checkpoint') on conflict do nothing").param(userId).update();
            jdbc.sql("update scheduled_task set status = 'done', xp = 0, updated_at = now() where user_id = ? and topic_slug = ? and slot = 'check' and status = 'pending'")
                    .params(userId, topic).update();
            progress.grantBadges(userId);
            if (inPlan) {
                plans.build(userId, "replan");
            }
        }
        // Retakes use the same questions, so which ones were wrong and the answers stay hidden until the topic is passed.
        return new Attempt(topic, score, passed, passed || passedBefore ? results : List.of(), xp);
    }

    private List<Question> load(UUID userId, String topic) {
        long release = plans.activePlan(userId).map(PlanService.ActivePlan::releaseId).orElseGet(content::latestRelease);
        return content.checkpoint(release, topic).orElseThrow(() -> ApiProblem.notFound("Checkpoint for " + topic));
    }
}
