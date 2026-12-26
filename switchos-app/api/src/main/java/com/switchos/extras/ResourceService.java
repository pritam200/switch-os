package com.switchos.extras;

import com.switchos.common.ApiProblem;
import com.switchos.engine.EngineModel.PlanResult;
import com.switchos.engine.EngineModel.PlannedTopic;
import com.switchos.plan.PlanService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ResourceService {

    private static final Set<String> STOP = Set.of("and", "the", "with", "for", "from", "into", "your", "part", "chapter", "section",
            "introduction", "basics", "advanced", "using", "how", "what", "why", "a", "an", "of", "to", "in", "on");

    private final JdbcClient jdbc;
    private final PlanService plans;
    private final JsonMapper json;

    public ResourceService(JdbcClient jdbc, PlanService plans, JsonMapper json) {
        this.jdbc = jdbc;
        this.plans = plans;
        this.json = json;
    }

    public record Suggestion(String section, String topicSlug, String topicTitle, double score) {
    }

    public record Mapping(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 200) String section,
                          @jakarta.validation.constraints.Size(max = 80) String topicSlug) {
    }

    public record UserResource(String id, String title, String url, List<Mapping> sections, boolean applied) {
    }

    public List<Suggestion> preview(UUID userId, List<String> sections) {
        PlanResult plan = plans.activePlan(userId).orElseThrow(() -> ApiProblem.notFound("Plan")).result();
        List<Suggestion> out = new ArrayList<>();
        for (String section : sections) {
            Set<String> words = tokens(section);
            PlannedTopic best = null;
            double bestScore = 0;
            for (PlannedTopic t : plan.topics()) {
                Set<String> topicWords = tokens(t.title() + " " + t.slug().replace('-', ' '));
                long overlap = words.stream().filter(topicWords::contains).count();
                double score = words.isEmpty() ? 0 : overlap / (double) Math.min(words.size(), topicWords.size());
                if (score > bestScore) {
                    bestScore = score;
                    best = t;
                }
            }
            out.add(best == null || bestScore < 0.34
                    ? new Suggestion(section, null, null, 0)
                    : new Suggestion(section, best.slug(), best.title(), Math.round(bestScore * 100) / 100.0));
        }
        return out;
    }

    @Transactional
    public UserResource apply(UUID userId, String title, String url, List<Mapping> mappings) {
        PlanService.ActivePlan active = plans.activePlan(userId).orElseThrow(() -> ApiProblem.notFound("Plan"));
        Set<String> planTopics = active.result().topics().stream().map(PlannedTopic::slug).collect(Collectors.toSet());
        List<Mapping> valid = mappings.stream().filter(m -> m.topicSlug() != null && planTopics.contains(m.topicSlug())).toList();
        if (valid.isEmpty()) {
            throw ApiProblem.badRequest("Map at least one section to a topic in your plan");
        }
        Map<String, List<String>> byTopic = new HashMap<>();
        valid.forEach(m -> byTopic.computeIfAbsent(m.topicSlug(), k -> new ArrayList<>()).add(m.section()));
        PlanResult r = active.result();
        List<PlannedTopic> topics = r.topics().stream().map(t -> byTopic.containsKey(t.slug())
                ? new PlannedTopic(t.slug(), t.title(), t.unit(), t.competency(), t.hours(), t.priority(), t.must(), t.cut(),
                        t.reason() + " Using your resource \"" + title + "\" (" + String.join(", ", byTopic.get(t.slug())) + ").")
                : t).toList();
        plans.saveVersion(userId, new PlanResult(r.trackSlug(), topics, r.cutIndex(), r.feasibility(), r.gaps(), r.readinessPercent(),
                r.jdMatched(), r.jdNotCovered(), r.testedOutCount(), r.inputsHash()), "add_resource");
        UUID versionId = plans.activePlan(userId).orElseThrow().versionId();
        String id = jdbc.sql("insert into user_resource (user_id, title, url, sections, applied_version_id) values (?, ?, ?, ?::jsonb, ?) returning id::text")
                .params(userId, title, url, json.writeValueAsString(valid), versionId).query(String.class).single();
        return new UserResource(id, title, url, valid, true);
    }

    public List<UserResource> list(UUID userId) {
        return jdbc.sql("select id::text, title, url, sections::text, applied_version_id is not null from user_resource where user_id = ? order by created_at desc")
                .param(userId)
                .query((rs, n) -> new UserResource(rs.getString(1), rs.getString(2), rs.getString(3),
                        Arrays.asList(json.readValue(rs.getString(4), Mapping[].class)), rs.getBoolean(5)))
                .list();
    }

    static Set<String> tokens(String text) {
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^a-z0-9+#]+"))
                .filter(w -> w.length() >= 2 && !STOP.contains(w))
                .map(w -> w.length() > 4 && w.endsWith("s") ? w.substring(0, w.length() - 1) : w)
                .collect(Collectors.toSet());
    }
}
