package com.switchos.engine;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class EngineModel {

    private EngineModel() {
    }

    public record Competency(String slug, String name, double weight, Map<String, Double> variantWeights) {
    }

    public record Topic(String slug, String title, String unit, String competency, double hours, int importance,
                        boolean must, List<String> requires, int position) {
    }

    public record TrackGraph(String slug, String name, List<Competency> competencies, List<Topic> topics) {
    }

    public record Synonym(String term, String topicSlug, String competencySlug, double weight) {
    }

    public record Profile(int years, String variant, String companyType, double weeklyHours, LocalDate startDate,
                          LocalDate deadline, Map<String, Integer> selfRatings, Set<String> testedOut, String jdText,
                          double capacityFactor) {
        public Profile(int years, String variant, String companyType, double weeklyHours, LocalDate startDate,
                       LocalDate deadline, Map<String, Integer> selfRatings, Set<String> testedOut, String jdText) {
            this(years, variant, companyType, weeklyHours, startDate, deadline, selfRatings, testedOut, jdText, 1.0);
        }
    }

    public record CompetencyGap(String slug, String name, int current, int target, double gap, double weight) {
    }

    public record PlannedTopic(String slug, String title, String unit, String competency, double hours, double priority,
                               boolean must, boolean cut, String reason) {
    }

    public enum Status { GREEN, AMBER, RED }

    public record Feasibility(Status status, double mustHours, double plannedHours, double availableHours, int weeks,
                              List<String> options) {
    }

    public record PlanResult(String trackSlug, List<PlannedTopic> topics, int cutIndex, Feasibility feasibility,
                             List<CompetencyGap> gaps, int readinessPercent, List<String> jdMatched,
                             List<String> jdNotCovered, int testedOutCount, String inputsHash) {
    }
}
