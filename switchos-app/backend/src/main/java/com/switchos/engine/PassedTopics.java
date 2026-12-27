package com.switchos.engine;

import com.switchos.engine.EngineModel.PlanResult;
import com.switchos.engine.EngineModel.PlannedTopic;
import com.switchos.engine.EngineModel.Topic;
import com.switchos.engine.EngineModel.TrackGraph;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** The engine plans no study time for passed topics; this keeps them visible in the plan, next to the rest of their unit. */
public final class PassedTopics {

    public static final String REASON = "You passed this checkpoint, so it needs no more study time.";

    private PassedTopics() {
    }

    public static PlanResult merge(PlanResult plan, TrackGraph graph, Set<String> passed) {
        List<PlannedTopic> kept = new ArrayList<>();
        List<PlannedTopic> cut = new ArrayList<>();
        for (PlannedTopic t : plan.topics()) {
            if (!t.cut()) {
                kept.add(t);
            } else if (!passed.contains(t.slug())) {
                cut.add(t);
            }
        }
        Set<String> present = new HashSet<>();
        kept.forEach(t -> present.add(t.slug()));
        Map<String, Integer> position = new HashMap<>();
        graph.topics().forEach(t -> position.put(t.slug(), t.position()));
        graph.topics().stream()
                .filter(t -> passed.contains(t.slug()) && !present.contains(t.slug()))
                .sorted(Comparator.comparingInt(Topic::position))
                .forEach(t -> kept.add(indexFor(t, kept, position), new PlannedTopic(t.slug(), t.title(), t.unit(), t.competency(),
                        t.hours(), 0, t.must(), false, REASON)));
        int cutIndex = kept.size();
        kept.addAll(cut);
        return new PlanResult(plan.trackSlug(), List.copyOf(kept), cutIndex, plan.feasibility(), plan.gaps(), plan.readinessPercent(),
                plan.jdMatched(), plan.jdNotCovered(), plan.testedOutCount(), plan.inputsHash());
    }

    private static int indexFor(Topic topic, List<PlannedTopic> kept, Map<String, Integer> position) {
        int afterUnit = -1;
        int beforeLater = -1;
        for (int i = 0; i < kept.size(); i++) {
            boolean later = position.getOrDefault(kept.get(i).slug(), Integer.MAX_VALUE) > topic.position();
            if (Objects.equals(kept.get(i).unit(), topic.unit())) {
                if (later) {
                    return i;
                }
                afterUnit = i + 1;
            }
            if (later && beforeLater < 0) {
                beforeLater = i;
            }
        }
        return afterUnit >= 0 ? afterUnit : beforeLater >= 0 ? beforeLater : kept.size();
    }
}
