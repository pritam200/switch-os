package com.switchos.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.switchos.engine.EngineModel.Competency;
import com.switchos.engine.EngineModel.PlanResult;
import com.switchos.engine.EngineModel.PlannedTopic;
import com.switchos.engine.EngineModel.Profile;
import com.switchos.engine.EngineModel.Status;
import com.switchos.engine.EngineModel.Synonym;
import com.switchos.engine.EngineModel.Topic;
import com.switchos.engine.EngineModel.TrackGraph;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RoadmapEngineTest {

    static final LocalDate START = LocalDate.of(2027, 1, 4);

    static final TrackGraph GRAPH = new TrackGraph("mini", "Mini", List.of(
            new Competency("dsa", "DSA", 50, Map.of("product", 60.0)),
            new Competency("frontend", "Frontend", 50, Map.of())),
            List.of(
                    new Topic("arrays", "Arrays", "DSA", "dsa", 8, 5, true, List.of(), 0),
                    new Topic("graphs", "Graphs", "DSA", "dsa", 8, 5, true, List.of("arrays"), 1),
                    new Topic("react", "React internals", "FE", "frontend", 6, 4, true, List.of(), 2),
                    new Topic("perf", "Web performance", "FE", "frontend", 4, 3, false, List.of("react"), 3),
                    new Topic("a11y", "Accessibility", "FE", "frontend", 3, 2, false, List.of(), 4)));

    static Profile profile(int years, Map<String, Integer> ratings, double weekly, LocalDate deadline, Set<String> testedOut, String jd) {
        return new Profile(years, "product", "startup", weekly, START, deadline, ratings, testedOut, jd);
    }

    @Test
    void frontendDeveloperWithWeakDsaGetsDsaFirst() {
        var p = profile(3, Map.of("dsa", 1, "frontend", 5), 10, START.plusWeeks(12), Set.of(), null);
        PlanResult r = RoadmapEngine.build(GRAPH, p, List.of(), 1);
        assertThat(r.topics().get(0).slug()).isEqualTo("arrays");
        PlannedTopic react = r.topics().stream().filter(t -> t.slug().equals("react")).findFirst().orElseThrow();
        assertThat(react.hours()).isLessThan(6.0);
        assertThat(r.feasibility().status()).isEqualTo(Status.GREEN);
    }

    @Test
    void prerequisitesAlwaysComeFirst() {
        var p = profile(3, Map.of("dsa", 1, "frontend", 1), 10, null, Set.of(), null);
        PlanResult r = RoadmapEngine.build(GRAPH, p, List.of(), 1);
        Set<String> seen = new HashSet<>();
        Map<String, List<String>> requires = Map.of("graphs", List.of("arrays"), "perf", List.of("react"));
        for (PlannedTopic t : r.topics()) {
            assertThat(seen).containsAll(requires.getOrDefault(t.slug(), List.of()));
            seen.add(t.slug());
        }
    }

    @Test
    void cutsNiceToHaveTopicsWhenTimeIsShortAndOffersOptionsWhenMustDoesNotFit() {
        var tight = profile(1, Map.of("dsa", 0, "frontend", 0), 3, START.plusWeeks(6), Set.of(), null);
        PlanResult r = RoadmapEngine.build(GRAPH, tight, List.of(), 1);
        assertThat(r.feasibility().status()).isEqualTo(Status.RED);
        assertThat(r.feasibility().options()).anyMatch(o -> o.startsWith("Study ")).anyMatch(o -> o.contains("moved to optional"));
        List<PlannedTopic> cut = r.topics().subList(r.cutIndex(), r.topics().size());
        assertThat(cut).isNotEmpty().allMatch(PlannedTopic::cut);
        assertThat(cut).allMatch(t -> t.must() ? t.reason().contains("moved to optional") : t.reason().startsWith("Nice-to-have; left out"));
        Set<String> kept = new HashSet<>();
        r.topics().subList(0, r.cutIndex()).forEach(t -> kept.add(t.slug()));
        assertThat(kept).doesNotContain("perf");
        assertThat(r.feasibility().plannedHours()).isLessThanOrEqualTo(r.feasibility().availableHours());
    }

    @Test
    void testedOutTopicsAreSkippedWithoutBlockingDependents() {
        var p = profile(3, Map.of(), 10, null, Set.of("arrays"), null);
        PlanResult r = RoadmapEngine.build(GRAPH, p, List.of(), 1);
        assertThat(r.topics()).extracting(PlannedTopic::slug).doesNotContain("arrays").contains("graphs");
        assertThat(r.testedOutCount()).isEqualTo(1);
    }

    @Test
    void jobDescriptionRaisesMatchingTopicsAndListsUncoveredSkills() {
        var syn = List.of(new Synonym("graph algorithms", "graphs", null, 1.5));
        var p = profile(3, Map.of("dsa", 2, "frontend", 2), 10, null, Set.of(), "We need graph algorithms and Kubernetes.");
        PlanResult withJd = RoadmapEngine.build(GRAPH, p, syn, 1);
        PlanResult without = RoadmapEngine.build(GRAPH, profile(3, Map.of("dsa", 2, "frontend", 2), 10, null, Set.of(), null), syn, 1);
        double withScore = withJd.topics().stream().filter(t -> t.slug().equals("graphs")).findFirst().orElseThrow().priority();
        double baseScore = without.topics().stream().filter(t -> t.slug().equals("graphs")).findFirst().orElseThrow().priority();
        assertThat(withScore).isGreaterThan(baseScore);
        assertThat(withJd.jdMatched()).containsExactly("graph algorithms");
        assertThat(withJd.jdNotCovered()).containsExactly("kubernetes");
        assertThat(withJd.topics().stream().filter(t -> t.slug().equals("graphs")).findFirst().orElseThrow().reason())
                .startsWith("Your job description asks for graph algorithms");
    }

    @Test
    void sameInputsGiveSamePlanAndHash() {
        var p = profile(4, Map.of("dsa", 2), 12, START.plusWeeks(10), Set.of(), "graph");
        PlanResult a = RoadmapEngine.build(GRAPH, p, List.of(), 7);
        PlanResult b = RoadmapEngine.build(GRAPH, p, List.of(), 7);
        assertThat(a).isEqualTo(b);
        assertThat(RoadmapEngine.build(GRAPH, p, List.of(), 8).inputsHash()).isNotEqualTo(a.inputsHash());
    }
}
