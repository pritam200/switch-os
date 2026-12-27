package com.switchos.engine;

import com.switchos.engine.EngineModel.PlannedTopic;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public final class Scheduler {

    public enum Slot { REVISE, LEARN, PRACTICE, CHECK }

    public static final int[] REVISE_OFFSETS = {1, 3, 7, 21};
    static final int MAX_CHUNK = 45;
    static final int MIN_CHUNK = 15;
    static final int REVISE_MINUTES = 10;
    static final int FIRST_DAY_MINUTES = 60;

    public record Window(String label, LocalTime start, int minutes) {
        public LocalTime end() {
            return start.plusMinutes(minutes);
        }
    }

    public record Availability(Map<DayOfWeek, List<Window>> windows, Set<LocalDate> switchDays, DayOfWeek catchUpDay) {
    }

    public record WorkItem(String topicSlug, String topicTitle, Slot slot, int minutes) {
    }

    public record Task(LocalDate date, String windowLabel, Slot slot, String topicSlug, String topicTitle, int minutes, int xp) {
    }

    private Scheduler() {
    }

    /** What the user has already done, so a rebuilt schedule neither repeats it nor overfills today. */
    public record Progress(Map<String, LocalDate> learnFinishedOn, Map<String, LocalDate> lastRevisedOn, Map<String, String> titles,
                           int minutesDoneToday, boolean firstStudyDay) {
    }

    public static List<Window> windowsForShift(LocalTime wake, LocalTime shiftStart) {
        return windowsForShift(wake, shiftStart, Integer.MAX_VALUE);
    }

    /** From an hour after waking to two hours before the shift (which may start after midnight), at most {@code maxMinutes}. */
    public static List<Window> windowsForShift(LocalTime wake, LocalTime shiftStart, int maxMinutes) {
        int awake = Math.floorMod((int) Duration.between(wake, shiftStart).toMinutes(), 24 * 60);
        int minutes = Math.min(maxMinutes, awake - 180);
        if (minutes < MIN_CHUNK) {
            return List.of();
        }
        return List.of(new Window("After waking", wake.plusHours(1), minutes));
    }

    public static int xp(Slot slot) {
        return switch (slot) {
            case REVISE -> 10;
            case LEARN -> 20;
            case PRACTICE -> 25;
            case CHECK -> 30;
        };
    }

    public static List<WorkItem> workFor(List<PlannedTopic> topics, Map<String, Map<Slot, Integer>> doneMinutes) {
        return workFor(topics, doneMinutes, slug -> true);
    }

    public static List<WorkItem> workFor(List<PlannedTopic> topics, Map<String, Map<Slot, Integer>> doneMinutes,
                                         java.util.function.Predicate<String> hasCheckpoint) {
        List<WorkItem> items = new ArrayList<>();
        for (PlannedTopic t : topics) {
            if (t.cut()) {
                continue;
            }
            int total = (int) Math.round(t.hours() * 60);
            Map<Slot, Integer> done = doneMinutes.getOrDefault(t.slug(), Map.of());
            List<WorkItem> learn = new ArrayList<>();
            List<WorkItem> practice = new ArrayList<>();
            addChunks(learn, t, Slot.LEARN, (int) Math.round(total * 0.4) - done.getOrDefault(Slot.LEARN, 0));
            boolean checkpoint = hasCheckpoint.test(t.slug());
            addChunks(practice, t, Slot.PRACTICE, (int) Math.round(total * (checkpoint ? 0.5 : 0.6)) - done.getOrDefault(Slot.PRACTICE, 0));
            for (int i = 0; i < Math.max(learn.size(), practice.size()); i++) {
                if (i < learn.size()) {
                    items.add(learn.get(i));
                }
                if (i < practice.size()) {
                    items.add(practice.get(i));
                }
            }
            int check = Math.max(MIN_CHUNK, (int) Math.round(total * 0.1));
            if (checkpoint && done.getOrDefault(Slot.CHECK, 0) == 0) {
                items.add(new WorkItem(t.slug(), t.title(), Slot.CHECK, check));
            }
        }
        return items;
    }

    private static void addChunks(List<WorkItem> items, PlannedTopic t, Slot slot, int minutes) {
        while (minutes > 0) {
            int chunk = Math.min(MAX_CHUNK, Math.max(MIN_CHUNK, minutes));
            items.add(new WorkItem(t.slug(), t.title(), slot, chunk));
            minutes -= chunk;
        }
    }

    public static List<Task> schedule(List<WorkItem> work, List<WorkItem> missed, Map<String, LocalDate> learnFinishedOn,
                                      Availability availability, LocalDate from, int days) {
        return schedule(work, missed, new Progress(learnFinishedOn, Map.of(), Map.of(), 0, learnFinishedOn.isEmpty() && missed.isEmpty()),
                availability, from, days);
    }

    public static List<Task> schedule(List<WorkItem> work, List<WorkItem> missed, Progress progress,
                                      Availability availability, LocalDate from, int days) {
        Deque<WorkItem> queue = new ArrayDeque<>(work);
        Deque<WorkItem> catchUp = new ArrayDeque<>(missed);
        Map<String, Integer> learnLeft = new HashMap<>();
        Map<String, String> titles = new HashMap<>(progress.titles());
        for (WorkItem w : work) {
            titles.put(w.topicSlug(), w.topicTitle());
            if (w.slot() == Slot.LEARN) {
                learnLeft.merge(w.topicSlug(), 1, Integer::sum);
            }
        }
        TreeMap<LocalDate, List<String>> reviseDue = new TreeMap<>();
        progress.learnFinishedOn().forEach((topic, day) -> addRevisions(reviseDue, topic, day));
        Set<String> revise = new LinkedHashSet<>();
        for (LocalDate d = from.minusDays(1); !d.isBefore(from.minusDays(7)) && !hasWindow(availability, d); d = d.minusDays(1)) {
            addDue(revise, reviseDue, d, progress);
        }

        List<Task> tasks = new ArrayList<>();
        boolean firstDay = true;
        for (int i = 0; i < days; i++) {
            LocalDate date = from.plusDays(i);
            List<Window> windows = availability.windows().getOrDefault(date.getDayOfWeek(), List.of());
            addDue(revise, reviseDue, date, progress);
            if (windows.isEmpty()) {
                continue;
            }
            boolean revisionOnly = availability.switchDays().contains(date);
            int[] left = windows.stream().mapToInt(Window::minutes).toArray();
            if (firstDay && progress.firstStudyDay()) {
                int budget = FIRST_DAY_MINUTES;
                for (int w = 0; w < left.length; w++) {
                    left[w] = Math.min(left[w], budget);
                    budget -= left[w];
                }
            }
            firstDay = false;
            if (i == 0) {
                int used = progress.minutesDoneToday();
                for (int w = 0; w < left.length; w++) {
                    int taken = Math.min(left[w], used);
                    left[w] -= taken;
                    used -= taken;
                }
            }
            boolean catchUpDay = date.getDayOfWeek() == availability.catchUpDay();

            // A revision that finds no room today stays due for the next study day.
            revise.removeIf(topic -> place(tasks, date, windows, left,
                    new WorkItem(topic, titles.getOrDefault(topic, topic), Slot.REVISE, REVISE_MINUTES)));
            if (revisionOnly) {
                continue;
            }
            if (catchUpDay) {
                while (!catchUp.isEmpty() && place(tasks, date, windows, left, catchUp.peek())) {
                    catchUp.poll();
                }
            }
            while (!queue.isEmpty()) {
                if (place(tasks, date, windows, left, queue.peek())) {
                    WorkItem done = queue.poll();
                    if (done.slot() == Slot.LEARN && learnLeft.merge(done.topicSlug(), -1, Integer::sum) == 0) {
                        addRevisions(reviseDue, done.topicSlug(), date);
                    }
                    continue;
                }
                WorkItem head = queue.peek();
                int w = widest(left);
                if ((head.slot() == Slot.LEARN || head.slot() == Slot.PRACTICE) && left[w] >= MIN_CHUNK && head.minutes() - left[w] >= MIN_CHUNK) {
                    int part = left[w];
                    left[w] = 0;
                    tasks.add(new Task(date, windows.get(w).label(), head.slot(), head.topicSlug(), head.topicTitle(), part, xp(head.slot())));
                    queue.poll();
                    queue.push(new WorkItem(head.topicSlug(), head.topicTitle(), head.slot(), head.minutes() - part));
                    continue;
                }
                break;
            }
        }
        return tasks;
    }

    private static boolean hasWindow(Availability availability, LocalDate date) {
        return !availability.windows().getOrDefault(date.getDayOfWeek(), List.of()).isEmpty();
    }

    private static void addDue(Set<String> revise, Map<LocalDate, List<String>> reviseDue, LocalDate date, Progress progress) {
        for (String topic : reviseDue.getOrDefault(date, List.of())) {
            LocalDate revised = progress.lastRevisedOn().get(topic);
            if (revised == null || revised.isBefore(date)) {
                revise.add(topic);
            }
        }
    }

    private static int widest(int[] left) {
        int best = 0;
        for (int i = 1; i < left.length; i++) {
            if (left[i] > left[best]) {
                best = i;
            }
        }
        return best;
    }

    private static void addRevisions(TreeMap<LocalDate, List<String>> reviseDue, String topic, LocalDate learnDay) {
        for (int offset : REVISE_OFFSETS) {
            reviseDue.computeIfAbsent(learnDay.plusDays(offset), k -> new ArrayList<>()).add(topic);
        }
    }

    private static boolean place(List<Task> tasks, LocalDate date, List<Window> windows, int[] left, WorkItem item) {
        for (int w = 0; w < windows.size(); w++) {
            int allowance = (int) Math.floor(windows.get(w).minutes() * 0.15);
            if (item.minutes() <= left[w] || (left[w] > 0 && item.minutes() <= left[w] + allowance && left[w] >= MIN_CHUNK)) {
                left[w] -= item.minutes();
                tasks.add(new Task(date, windows.get(w).label(), item.slot(), item.topicSlug(), item.topicTitle(), item.minutes(), xp(item.slot())));
                return true;
            }
        }
        return false;
    }

    public static Map<DayOfWeek, List<Window>> sameEveryDay(List<Window> windows, Set<DayOfWeek> days) {
        Map<DayOfWeek, List<Window>> map = new EnumMap<>(DayOfWeek.class);
        days.forEach(d -> map.put(d, windows));
        return map;
    }
}
