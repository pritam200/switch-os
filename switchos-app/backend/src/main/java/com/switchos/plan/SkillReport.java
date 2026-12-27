package com.switchos.plan;

import com.switchos.engine.EngineModel.CompetencyGap;
import com.switchos.engine.EngineModel.Feasibility;
import com.switchos.engine.EngineModel.PlanResult;
import com.switchos.engine.EngineModel.PlannedTopic;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

public record SkillReport(String trackSlug, String trackName, int readinessPercent, List<CompetencyGap> gaps,
                          Feasibility feasibility, List<String> firstTopics, int plannedTopics, int cutTopics,
                          List<String> jdMatched, List<String> jdNotCovered, List<TimelineOption> timeline,
                          LocalDate startDate, LocalDate finishDate, LocalDate deadline, int scheduledWeeks, double weeklyHours,
                          String paceStatus, List<String> options) {

    public record TimelineOption(double weeklyHours, int weeks) {
    }

    public static SkillReport from(PlanResult r, String trackName, LocalDate start, LocalDate finish, LocalDate deadline, double weeklyHours) {
        LocalDate end = finish == null ? start.plusWeeks(r.feasibility().weeks()) : finish;
        int weeks = (int) Math.max(1, Math.ceil((ChronoUnit.DAYS.between(start, end) + 1) / 7.0));
        double weekly = Math.max(0.5, weeklyHours);
        List<TimelineOption> timeline = List.of(weekly, weekly + 3, weekly + 6).stream()
                .map(h -> new TimelineOption(Math.round(h * 10) / 10.0, (int) Math.ceil(weeks * weekly / h)))
                .toList();
        String pace = deadline == null ? "default_weeks"
                : !end.isAfter(deadline.minusDays(7)) ? "on_track"
                : !end.isAfter(deadline) ? "tight" : "late";
        List<String> options = new ArrayList<>(r.feasibility().options());
        if ("late".equals(pace)) {
            long weeksToDeadline = Math.max(1, ChronoUnit.DAYS.between(start, deadline) / 7);
            options.add("Study about " + Math.round(Math.ceil(weekly * weeks / weeksToDeadline)) + " h/week instead of "
                    + Math.round(weekly) + " to finish by " + deadline);
            options.add("Or move your target date to " + end);
        } else if ("tight".equals(pace)) {
            options.add("You finish less than a week before your target date, so a missed week means re-planning");
        }
        return new SkillReport(r.trackSlug(), trackName, r.readinessPercent(), r.gaps(), r.feasibility(),
                r.topics().stream().filter(t -> !t.cut()).limit(8).map(PlannedTopic::title).toList(),
                r.cutIndex(), r.topics().size() - r.cutIndex(), r.jdMatched(), r.jdNotCovered(), timeline,
                start, end, deadline, weeks, weekly, pace, List.copyOf(options));
    }
}
