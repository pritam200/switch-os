package com.switchos.plan;

import com.switchos.auth.SwitchosPrincipal;
import com.switchos.billing.AccessService;
import com.switchos.common.ApiProblem;
import com.switchos.content.ContentRepository;
import com.switchos.engine.EngineModel.PlanResult;
import com.switchos.engine.EngineModel.PlannedTopic;
import com.switchos.web.RateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/v1")
public class PlanController {

    private final PlanService plans;
    private final AccessService access;
    private final ContentRepository content;
    private final RateLimiter limiter;
    private final JdbcClient jdbc;
    private final JsonMapper json;

    public PlanController(PlanService plans, AccessService access, ContentRepository content, RateLimiter limiter, JdbcClient jdbc,
                          JsonMapper json) {
        this.plans = plans;
        this.access = access;
        this.content = content;
        this.limiter = limiter;
        this.jdbc = jdbc;
        this.json = json;
    }

    public record TrackView(String slug, String name, String status) {
    }

    @GetMapping("/tracks")
    public List<TrackView> tracks() {
        return content.tracks(content.latestRelease()).stream().map(t -> new TrackView(t.slug(), t.name(), t.status())).toList();
    }

    @PostMapping(path = "/preview", consumes = MediaType.APPLICATION_JSON_VALUE)
    public SkillReport preview(@Valid @RequestBody OnboardingInput input, HttpServletRequest request) {
        limiter.check("preview", request.getRemoteAddr(), 20, Duration.ofMinutes(10));
        PlanResult result = plans.preview(input);
        return plans.skillReport(result, input, trackName(input.track()));
    }

    @GetMapping("/onboarding")
    public OnboardingInput onboarding(@AuthenticationPrincipal SwitchosPrincipal me) {
        return plans.onboarding(me.userId()).orElseThrow(() -> ApiProblem.notFound("Onboarding"));
    }

    @PutMapping(path = "/onboarding", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PlanView saveOnboarding(@AuthenticationPrincipal SwitchosPrincipal me, @Valid @RequestBody OnboardingInput input) {
        access.requireAccess(me.userId());
        plans.saveOnboarding(me.userId(), input);
        return plan(me);
    }

    public record TopicProgress(String slug, String title, String unit, String competency, double hours, boolean must, boolean cut,
                                String reason, int minutesDone, boolean checkpointPassed, boolean hasCheckpoint) {
    }

    public record PlanView(String trackSlug, int versionNo, String createdBy, boolean canUndo, PlanResult summary,
                           List<TopicProgress> topics) {
    }

    @GetMapping("/plan")
    public PlanView plan(@AuthenticationPrincipal SwitchosPrincipal me) {
        PlanService.ActivePlan active = plans.activePlan(me.userId()).orElseThrow(() -> ApiProblem.notFound("Plan"));
        Map<String, Integer> minutes = new HashMap<>();
        jdbc.sql("select topic_slug, sum(minutes) from scheduled_task where user_id = ? and status = 'done' group by topic_slug")
                .param(me.userId()).query((rs, n) -> minutes.put(rs.getString(1), rs.getInt(2))).list();
        Set<String> passed = new HashSet<>(jdbc.sql("select distinct topic_slug from checkpoint_attempt where user_id = ? and score >= 4")
                .param(me.userId()).query(String.class).list());
        Set<String> withCheckpoint = new HashSet<>(jdbc.sql("select topic_slug from checkpoint where release_id = ?")
                .param(active.releaseId()).query(String.class).list());
        List<TopicProgress> topics = active.result().topics().stream()
                .map(t -> new TopicProgress(t.slug(), t.title(), t.unit(), t.competency(), t.hours(), t.must(), t.cut(), t.reason(),
                        minutes.getOrDefault(t.slug(), 0), passed.contains(t.slug()), withCheckpoint.contains(t.slug())))
                .toList();
        PlanResult r = active.result();
        PlanResult summary = new PlanResult(r.trackSlug(), List.of(), r.cutIndex(), r.feasibility(), r.gaps(), r.readinessPercent(),
                r.jdMatched(), r.jdNotCovered(), r.testedOutCount(), r.inputsHash());
        return new PlanView(r.trackSlug(), active.versionNo(), active.createdBy(), plans.canUndo(active.versionId()), summary, topics);
    }

    @PostMapping(path = "/plan/replan", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PlanView replan(@AuthenticationPrincipal SwitchosPrincipal me, @RequestBody(required = false) Map<String, Object> ignored) {
        access.requireAccess(me.userId());
        plans.build(me.userId(), "replan");
        return plan(me);
    }

    @PostMapping(path = "/plan/undo", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PlanView undo(@AuthenticationPrincipal SwitchosPrincipal me, @RequestBody(required = false) Map<String, Object> ignored) {
        access.requireAccess(me.userId());
        plans.undo(me.userId());
        return plan(me);
    }

    @PostMapping(path = "/plan/reschedule", consumes = MediaType.APPLICATION_JSON_VALUE)
    public PlanView reschedule(@AuthenticationPrincipal SwitchosPrincipal me, @RequestBody(required = false) Map<String, Object> ignored) {
        access.requireAccess(me.userId());
        plans.reschedule(me.userId());
        return plan(me);
    }

    public record SkillReportView(String id, boolean shared, SkillReport report) {
    }

    @GetMapping("/skill-report")
    public SkillReportView skillReport(@AuthenticationPrincipal SwitchosPrincipal me) {
        return jdbc.sql("select id, shared, report::text from skill_report where user_id = ? order by created_at desc limit 1")
                .param(me.userId())
                .query((rs, n) -> new SkillReportView(rs.getString(1), rs.getBoolean(2), readReport(rs.getString(3))))
                .optional().orElseThrow(() -> ApiProblem.notFound("Skill report"));
    }

    private SkillReport readReport(String text) {
        return json.readerFor(SkillReport.class)
                .without(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .without(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .readValue(text);
    }

    public record ShareRequest(boolean shared) {
    }

    @PostMapping(path = "/skill-report/share", consumes = MediaType.APPLICATION_JSON_VALUE)
    public SkillReportView share(@AuthenticationPrincipal SwitchosPrincipal me, @RequestBody ShareRequest body) {
        SkillReportView latest = skillReport(me);
        if (body.shared()) {
            jdbc.sql("update skill_report set shared = false where user_id = ? and id <> ?::uuid").params(me.userId(), latest.id()).update();
            jdbc.sql("update skill_report set shared = true where id = ?::uuid and user_id = ?").params(latest.id(), me.userId()).update();
        } else {
            jdbc.sql("update skill_report set shared = false where user_id = ?").param(me.userId()).update();
        }
        return new SkillReportView(latest.id(), body.shared(), latest.report());
    }

    public record PublicSkillReport(String trackName, int readinessPercent, List<com.switchos.engine.EngineModel.CompetencyGap> gaps,
                                    List<String> firstTopics) {
    }

    @GetMapping("/public/skill-reports/{id}")
    public PublicSkillReport publicReport(@PathVariable UUID id) {
        SkillReport r = jdbc.sql("select report::text from skill_report where id = ? and shared").param(id).query(String.class).optional()
                .map(this::readReport)
                .orElseThrow(() -> ApiProblem.notFound("Skill report"));
        return new PublicSkillReport(r.trackName(), r.readinessPercent(), r.gaps(), r.firstTopics());
    }

    public record TopicDetail(String slug, String title, String reason, List<ContentRepository.LearnResource> resources,
                              List<ContentRepository.Problem> problems, boolean hasCheckpoint) {
    }

    @GetMapping("/topics/{slug}")
    public TopicDetail topic(@AuthenticationPrincipal SwitchosPrincipal me, @PathVariable String slug) {
        PlanService.ActivePlan active = plans.activePlan(me.userId()).orElseThrow(() -> ApiProblem.notFound("Plan"));
        PlannedTopic t = active.result().topics().stream().filter(x -> x.slug().equals(slug)).findFirst()
                .orElseThrow(() -> ApiProblem.notFound("Topic"));
        return new TopicDetail(t.slug(), t.title(), t.reason(), content.learnResources(active.releaseId(), slug),
                content.problems(active.releaseId(), slug), content.checkpoint(active.releaseId(), slug).isPresent());
    }

    private String trackName(String slug) {
        return tracks().stream().filter(t -> t.slug().equals(slug)).map(TrackView::name).findFirst()
                .orElseThrow(() -> ApiProblem.notFound("Track " + slug));
    }
}
