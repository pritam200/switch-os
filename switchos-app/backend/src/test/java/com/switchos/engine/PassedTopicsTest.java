package com.switchos.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.switchos.engine.EngineModel.PlanResult;
import com.switchos.engine.EngineModel.PlannedTopic;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PassedTopicsTest {

    @Test
    void passedTopicsReturnBesideTheirUnitAndCutOnesMoveIntoThePlan() {
        Set<String> passed = Set.of("arrays", "a11y", "topic-of-another-track");
        var profile = RoadmapEngineTest.profile(3, Map.of("dsa", 1, "frontend", 1), 10, null, Set.of("arrays"), null);
        PlanResult built = RoadmapEngine.build(RoadmapEngineTest.GRAPH, profile, java.util.List.of(), 1);
        assertThat(built.topics()).extracting(PlannedTopic::slug).doesNotContain("arrays");

        PlanResult merged = PassedTopics.merge(built, RoadmapEngineTest.GRAPH, passed);
        var slugs = merged.topics().stream().map(PlannedTopic::slug).toList();
        assertThat(slugs).doesNotHaveDuplicates().contains("arrays", "a11y").doesNotContain("topic-of-another-track");
        assertThat(slugs.indexOf("arrays")).isEqualTo(slugs.indexOf("graphs") - 1);
        assertThat(merged.topics().subList(0, merged.cutIndex())).noneMatch(PlannedTopic::cut).extracting(PlannedTopic::slug).contains("arrays", "a11y");
        assertThat(merged.topics().subList(merged.cutIndex(), merged.topics().size())).allMatch(PlannedTopic::cut);
        assertThat(PassedTopics.merge(merged, RoadmapEngineTest.GRAPH, passed)).isEqualTo(merged);
    }
}
