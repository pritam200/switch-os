package com.switchos.plan;

import com.switchos.engine.EngineModel.CompetencyGap;
import com.switchos.engine.EngineModel.Feasibility;
import com.switchos.engine.EngineModel.PlanResult;
import com.switchos.engine.EngineModel.PlannedTopic;
import java.util.List;

public record SkillReport(String trackSlug, String trackName, int readinessPercent, List<CompetencyGap> gaps,
                          Feasibility feasibility, List<String> firstTopics, int plannedTopics, int cutTopics,
                          List<String> jdMatched, List<String> jdNotCovered, List<TimelineOption> timeline) {

    public record TimelineOption(double weeklyHours, int weeks) {
    }

    public static SkillReport from(PlanResult r, String trackName) {
        double must = r.feasibility().mustHours();
        double weekly = r.feasibility().availableHours() / Math.max(1, r.feasibility().weeks()) / 0.9;
        List<TimelineOption> timeline = List.of(weekly, weekly + 3, weekly + 6).stream()
                .map(h -> new TimelineOption(Math.round(h * 10) / 10.0, (int) Math.ceil(must / (h * 0.9))))
                .toList();
        return new SkillReport(r.trackSlug(), trackName, r.readinessPercent(), r.gaps(), r.feasibility(),
                r.topics().stream().filter(t -> !t.cut()).limit(8).map(PlannedTopic::title).toList(),
                r.cutIndex(), r.topics().size() - r.cutIndex(), r.jdMatched(), r.jdNotCovered(), timeline);
    }
}
