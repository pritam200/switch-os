package com.switchos.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.switchos.engine.EngineModel.PlannedTopic;
import com.switchos.engine.Scheduler.Availability;
import com.switchos.engine.Scheduler.Progress;
import com.switchos.engine.Scheduler.Slot;
import com.switchos.engine.Scheduler.Task;
import com.switchos.engine.Scheduler.Window;
import com.switchos.engine.Scheduler.WorkItem;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class SchedulerTest {

    static final LocalDate MONDAY = LocalDate.of(2027, 1, 4);
    static final List<PlannedTopic> TOPICS = List.of(
            new PlannedTopic("arrays", "Arrays", "DSA", "dsa", 3, 10, true, false, "r"),
            new PlannedTopic("graphs", "Graphs", "DSA", "dsa", 4, 9, true, false, "r"),
            new PlannedTopic("cut", "Cut", "DSA", "dsa", 4, 1, false, true, "r"));

    @Test
    void nightShiftWindowsAvoidSleepAndTheTwoHoursBeforeShift() {
        List<Window> windows = Scheduler.windowsForShift(LocalTime.of(15, 0), LocalTime.of(21, 0));
        assertThat(windows).hasSize(1);
        assertThat(windows.get(0).start()).isEqualTo(LocalTime.of(16, 0));
        assertThat(windows.get(0).end()).isEqualTo(LocalTime.of(19, 0));

        var availability = new Availability(Scheduler.sameEveryDay(windows, EnumSet.allOf(DayOfWeek.class)),
                Set.of(MONDAY.plusDays(2)), DayOfWeek.SUNDAY);
        List<Task> tasks = Scheduler.schedule(Scheduler.workFor(TOPICS, Map.of()), List.of(), Map.of(), availability, MONDAY, 14);
        assertThat(tasks).allMatch(t -> t.windowLabel().equals("After waking"));
        assertThat(tasks).filteredOn(t -> t.date().equals(MONDAY.plusDays(2))).allMatch(t -> t.slot() == Slot.REVISE);
    }

    @Test
    void respectsDailyCapAndOrderWithinTopic() {
        var availability = weekdayEvenings(90);
        List<Task> tasks = Scheduler.schedule(Scheduler.workFor(TOPICS, Map.of()), List.of(), Map.of(), availability, MONDAY, 21);
        Map<LocalDate, Integer> perDay = tasks.stream().collect(Collectors.groupingBy(Task::date, Collectors.summingInt(Task::minutes)));
        assertThat(perDay.values()).allMatch(m -> m <= 90 * 1.15);
        assertThat(tasks).noneMatch(t -> t.topicSlug().equals("cut"));

        int firstLearn = firstIndex(tasks, "arrays", Slot.LEARN);
        int firstPractice = firstIndex(tasks, "arrays", Slot.PRACTICE);
        int check = firstIndex(tasks, "arrays", Slot.CHECK);
        assertThat(firstLearn).isLessThan(firstPractice);
        assertThat(firstPractice).isLessThan(lastIndex(tasks, "arrays", Slot.LEARN));
        assertThat(lastIndex(tasks, "arrays", Slot.PRACTICE)).isLessThan(check);
    }

    @Test
    void newUsersFirstDayIsShort() {
        List<Task> tasks = Scheduler.schedule(Scheduler.workFor(TOPICS, Map.of()), List.of(), Map.of(), weekdayEvenings(180), MONDAY, 3);
        int dayOne = tasks.stream().filter(t -> t.date().equals(MONDAY)).mapToInt(Task::minutes).sum();
        int dayTwo = tasks.stream().filter(t -> t.date().equals(MONDAY.plusDays(1))).mapToInt(Task::minutes).sum();
        assertThat(dayOne).isBetween(1, 60);
        assertThat(dayTwo).isGreaterThan(60);
        assertThat(tasks.stream().filter(t -> t.date().equals(MONDAY)).findFirst().orElseThrow().slot()).isEqualTo(Slot.LEARN);
    }

    @Test
    void schedulesSpacedRevisionAfterLearning() {
        var availability = new Availability(Scheduler.sameEveryDay(List.of(new Window("Evening", LocalTime.of(20, 0), 60)),
                EnumSet.allOf(DayOfWeek.class)), Set.of(), DayOfWeek.SUNDAY);
        List<Task> tasks = Scheduler.schedule(Scheduler.workFor(TOPICS.subList(0, 1), Map.of()), List.of(), Map.of(), availability, MONDAY, 30);
        LocalDate learnDone = tasks.get(lastIndex(tasks, "arrays", Slot.LEARN)).date();
        List<LocalDate> revisions = tasks.stream().filter(t -> t.slot() == Slot.REVISE).map(Task::date).toList();
        assertThat(revisions).containsExactly(learnDone.plusDays(1), learnDone.plusDays(3), learnDone.plusDays(7), learnDone.plusDays(21));
    }

    @Test
    void missedTasksGoToTheCatchUpDayFirst() {
        var availability = weekdayEvenings(60);
        var missed = List.of(new WorkItem("old", "Old topic", Slot.PRACTICE, 30));
        List<Task> tasks = Scheduler.schedule(Scheduler.workFor(TOPICS, Map.of()), missed, Map.of(), availability, MONDAY, 7);
        Task first = tasks.stream().filter(t -> t.topicSlug().equals("old")).findFirst().orElseThrow();
        assertThat(first.date().getDayOfWeek()).isEqualTo(DayOfWeek.SUNDAY);
        assertThat(tasks.stream().filter(t -> t.date().equals(first.date()) && t.slot() != Slot.REVISE).findFirst().orElseThrow())
                .isEqualTo(first);
    }

    @Test
    void completedWorkIsNotScheduledAgain() {
        var done = Map.of("arrays", Map.of(Slot.LEARN, 72, Slot.PRACTICE, 90, Slot.CHECK, 18));
        List<WorkItem> work = Scheduler.workFor(TOPICS, new HashMap<>(done));
        assertThat(work).noneMatch(w -> w.topicSlug().equals("arrays"));
    }

    @Test
    void shiftWindowIsCappedAndWorksWhenTheShiftStartsAfterMidnight() {
        assertThat(Scheduler.windowsForShift(LocalTime.of(13, 0), LocalTime.of(21, 0), 90))
                .containsExactly(new Window("After waking", LocalTime.of(14, 0), 90));
        assertThat(Scheduler.windowsForShift(LocalTime.of(20, 0), LocalTime.of(2, 0), 240))
                .containsExactly(new Window("After waking", LocalTime.of(21, 0), 180));
        assertThat(Scheduler.windowsForShift(LocalTime.of(19, 30), LocalTime.of(21, 0), 90)).isEmpty();
    }

    @Test
    void minutesAlreadyDoneTodayAreNotPlannedAgain() {
        var work = Scheduler.workFor(TOPICS, Map.of());
        var finished = new Progress(Map.of(), Map.of(), Map.of(), 60, false);
        List<Task> tasks = Scheduler.schedule(work, List.of(), finished, weekdayEvenings(60), MONDAY, 3);
        assertThat(tasks).isNotEmpty().noneMatch(t -> t.date().equals(MONDAY));

        var partOfFirstDay = new Progress(Map.of(), Map.of(), Map.of(), 45, true);
        int left = Scheduler.schedule(work, List.of(), partOfFirstDay, weekdayEvenings(180), MONDAY, 1).stream().mapToInt(Task::minutes).sum();
        assertThat(left).isLessThanOrEqualTo(15);
    }

    @Test
    void revisionDueOnADayWithoutStudyTimeMovesToTheNextStudyDay() {
        var weekdays = new Availability(Scheduler.sameEveryDay(List.of(new Window("Evening", LocalTime.of(21, 0), 60)),
                EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)), Set.of(), DayOfWeek.SUNDAY);
        LocalDate friday = MONDAY.plusDays(4);
        LocalDate nextMonday = MONDAY.plusDays(7);
        var progress = new Progress(Map.of("arrays", friday), Map.of(), Map.of("arrays", "Arrays"), 0, false);

        for (LocalDate rebuiltOn : List.of(friday.plusDays(1), nextMonday)) {
            List<Task> tasks = Scheduler.schedule(List.of(), List.of(), progress, weekdays, rebuiltOn, 7);
            assertThat(tasks).first().satisfies(t -> {
                assertThat(t.date()).isEqualTo(nextMonday);
                assertThat(t.topicTitle()).isEqualTo("Arrays");
            });
            assertThat(tasks).filteredOn(t -> t.date().equals(nextMonday)).hasSize(1);
        }

        var thursday = new Progress(Map.of("arrays", MONDAY.plusDays(3)), Map.of("arrays", friday), Map.of(), 0, false);
        assertThat(Scheduler.schedule(List.of(), List.of(), thursday, weekdays, nextMonday, 1))
                .as("the +3 revision fell on Sunday").hasSize(1);
    }

    @Test
    void aRevisionDoneTodayIsNotScheduledAgainOnRebuild() {
        var progress = new Progress(Map.of("arrays", MONDAY.minusDays(1)), Map.of("arrays", MONDAY), Map.of(), 10, false);
        assertThat(Scheduler.schedule(List.of(), List.of(), progress, weekdayEvenings(60), MONDAY, 1)).isEmpty();
    }

    static Availability weekdayEvenings(int minutes) {
        Map<DayOfWeek, List<Window>> windows = Scheduler.sameEveryDay(List.of(new Window("Evening", LocalTime.of(21, 0), minutes)),
                EnumSet.allOf(DayOfWeek.class));
        return new Availability(windows, Set.of(), DayOfWeek.SUNDAY);
    }

    static int firstIndex(List<Task> tasks, String topic, Slot slot) {
        for (int i = 0; i < tasks.size(); i++) {
            if (tasks.get(i).topicSlug().equals(topic) && tasks.get(i).slot() == slot) {
                return i;
            }
        }
        return -1;
    }

    static int lastIndex(List<Task> tasks, String topic, Slot slot) {
        int last = -1;
        for (int i = 0; i < tasks.size(); i++) {
            if (tasks.get(i).topicSlug().equals(topic) && tasks.get(i).slot() == slot) {
                last = i;
            }
        }
        return last;
    }
}
