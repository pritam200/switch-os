package com.switchos.engine;

import com.switchos.engine.EngineModel.Competency;
import com.switchos.engine.EngineModel.CompetencyGap;
import com.switchos.engine.EngineModel.Feasibility;
import com.switchos.engine.EngineModel.PlanResult;
import com.switchos.engine.EngineModel.PlannedTopic;
import com.switchos.engine.EngineModel.Profile;
import com.switchos.engine.EngineModel.Status;
import com.switchos.engine.EngineModel.Synonym;
import com.switchos.engine.EngineModel.Topic;
import com.switchos.engine.EngineModel.TrackGraph;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

public final class RoadmapEngine {

    static final double REAL_LIFE = 0.9;
    public static final int MAX_WEEKS = 16;
    static final double MIN_DEPTH = 0.6;
    static final double MAX_COMPANY_SHIFT = 0.2;

    private static final Map<String, Map<String, Double>> COMPANY_MODIFIERS = Map.of(
            "product", Map.of("dsa", 1.15, "hld", 1.1, "lld", 1.1),
            "service", Map.of("java-spring", 1.15, "dsa", 0.95),
            "startup", Map.of("hld", 1.1, "project", 1.2, "java-spring", 1.05),
            "gcc", Map.of("java-spring", 1.1, "hld", 1.05));

    private static final List<String> KNOWN_SKILLS = List.of(
            "kubernetes", "docker", "aws", "gcp", "azure", "kafka", "redis", "react", "angular", "golang", "python",
            "node.js", "typescript", "graphql", "grpc", "terraform", "spark", "elasticsearch", "mongodb", "cassandra",
            "microservices", "spring boot", "hibernate", "postgresql", "mysql", "jenkins", "rabbitmq", "system design");

    private RoadmapEngine() {
    }

    public static PlanResult build(TrackGraph graph, Profile profile, List<Synonym> synonyms, long releaseId) {
        int target = targetDepth(profile.years());
        Map<String, Competency> competencies = new LinkedHashMap<>();
        graph.competencies().forEach(c -> competencies.put(c.slug(), c));
        Map<String, Double> weights = weights(graph, profile.variant());
        Map<String, CompetencyGap> gaps = new LinkedHashMap<>();
        for (Competency c : graph.competencies()) {
            int current = Math.max(0, Math.min(5, profile.selfRatings().getOrDefault(c.slug(), 0)));
            double gap = Math.max(0.1, (double) Math.max(0, target - current) / target);
            gaps.put(c.slug(), new CompetencyGap(c.slug(), c.name(), current, target, round2(gap), round2(weights.get(c.slug()))));
        }

        String jd = profile.jdText() == null ? "" : profile.jdText().toLowerCase(Locale.ROOT);
        Map<String, Double> topicJd = new HashMap<>();
        Map<String, String> topicJdTerm = new HashMap<>();
        Map<String, Double> competencyJd = new HashMap<>();
        Set<String> matchedTerms = new TreeSet<>();
        for (Synonym s : synonyms) {
            if (!jd.isEmpty() && contains(jd, s.term())) {
                matchedTerms.add(s.term());
                if (s.topicSlug() != null && topicJd.getOrDefault(s.topicSlug(), 1.0) < s.weight()) {
                    topicJd.put(s.topicSlug(), s.weight());
                    topicJdTerm.put(s.topicSlug(), s.term());
                }
                if (s.competencySlug() != null) {
                    competencyJd.merge(s.competencySlug(), s.weight(), Math::max);
                }
            }
        }
        List<String> notCovered = KNOWN_SKILLS.stream()
                .filter(k -> !jd.isEmpty() && contains(jd, k) && matchedTerms.stream().noneMatch(m -> m.equals(k)))
                .toList();

        Map<String, Double> companyMods = COMPANY_MODIFIERS.getOrDefault(
                profile.companyType() == null ? "" : profile.companyType(), Map.of());
        Map<String, Topic> topics = new LinkedHashMap<>();
        graph.topics().forEach(t -> topics.put(t.slug(), t));
        Set<String> testedOut = new HashSet<>(profile.testedOut());

        Map<String, Double> score = new HashMap<>();
        Map<String, Double> effectiveHours = new HashMap<>();
        Map<String, Double> companyTime = companyTimeFactors(graph, weights, companyMods, gaps);
        Set<String> extraTime = new HashSet<>();
        for (Topic t : graph.topics()) {
            CompetencyGap g = gaps.get(t.competency());
            double w = weights.getOrDefault(t.competency(), 0.0);
            double jdMod = topicJd.getOrDefault(t.slug(), 1.0) * competencyJd.getOrDefault(t.competency(), 1.0);
            double s = w * g.gap() * (t.importance() / 5.0) * jdMod * companyMods.getOrDefault(t.competency(), 1.0);
            score.put(t.slug(), round2(s * 100));
            double base = gapHours(t, g);
            double hours = roundHalf(Math.max(0.5, base * companyTime.getOrDefault(t.competency(), 1.0)));
            effectiveHours.put(t.slug(), hours);
            if (hours > roundHalf(Math.max(0.5, base))) {
                extraTime.add(t.slug());
            }
        }

        List<Topic> ordered = curriculumOrder(graph.topics(), testedOut, effectiveHours);
        Map<String, Integer> dependents = dependentCounts(graph.topics());

        LocalDate start = profile.startDate();
        Set<String> keep = new HashSet<>();
        for (Topic t : ordered) {
            if (t.must()) {
                keep.add(t.slug());
                keep.addAll(ancestors(t, topics, testedOut));
            }
        }
        double mustHours = keep.stream().mapToDouble(effectiveHours::get).sum();
        int weeks = profile.deadline() == null ? MAX_WEEKS
                : (int) Math.max(1, Math.min(MAX_WEEKS, ChronoUnit.DAYS.between(start, profile.deadline()) / 7));
        double capacity = profile.weeklyHours() * profile.capacityFactor();
        double available = round1(capacity * weeks * REAL_LIFE);
        double depth = 1;
        Set<String> trimmed = new LinkedHashSet<>();
        Map<String, Integer> pathIndex = new HashMap<>();
        for (int i = 0; i < ordered.size(); i++) {
            pathIndex.put(ordered.get(i).slug(), i);
        }
        Set<String> jdBoosted = new HashSet<>();
        for (Topic t : graph.topics()) {
            if (topicJd.getOrDefault(t.slug(), 1.0) * competencyJd.getOrDefault(t.competency(), 1.0) > 1.0) {
                jdBoosted.add(t.slug());
            }
        }
        if (mustHours > available) {
            depth = Math.max(MIN_DEPTH, available / mustHours);
            for (Map.Entry<String, Double> e : effectiveHours.entrySet()) {
                e.setValue(roundHalf(Math.max(0.5, e.getValue() * depth)));
            }
            double kept = keep.stream().mapToDouble(effectiveHours::get).sum();
            Map<String, Double> keptByArea = new HashMap<>();
            for (String slug : keep) {
                keptByArea.merge(topics.get(slug).competency(), effectiveHours.get(slug), Double::sum);
            }
            while (kept > available) {
                Topic victim = null;
                double worst = -1;
                for (Map.Entry<String, Double> area : keptByArea.entrySet()) {
                    if ("behavioural".equals(area.getKey())) {
                        continue;
                    }
                    Topic candidate = ordered.stream()
                            .filter(t -> keep.contains(t.slug()) && t.competency().equals(area.getKey()))
                            .filter(t -> keep.stream().map(topics::get).noneMatch(o -> o.requires().contains(t.slug())))
                            .min(Comparator.comparingInt((Topic t) -> trimRank(t, jdBoosted))
                                    .thenComparingInt(t -> -pathIndex.get(t.slug())))
                            .orElse(null);
                    if (candidate == null) {
                        continue;
                    }
                    double overShare = area.getValue() / Math.max(0.01,
                            weights.getOrDefault(area.getKey(), 0.0) * companyMods.getOrDefault(area.getKey(), 1.0));
                    if (overShare > worst) {
                        worst = overShare;
                        victim = candidate;
                    }
                }
                if (victim == null) {
                    break;
                }
                keep.remove(victim.slug());
                trimmed.add(victim.slug());
                kept -= effectiveHours.get(victim.slug());
                keptByArea.merge(victim.competency(), -effectiveHours.get(victim.slug()), Double::sum);
            }
        }
        double keptHours = keep.stream().mapToDouble(effectiveHours::get).sum();
        List<Topic> niceByPriority = ordered.stream().filter(t -> !keep.contains(t.slug()))
                .sorted(Comparator.comparing((Topic t) -> !t.must())
                        .thenComparingDouble(t -> -score.get(t.slug())).thenComparingInt(Topic::position))
                .toList();
        for (Topic t : niceByPriority) {
            if (!t.must() && trimmed.stream().anyMatch(slug -> !keep.contains(slug))) {
                continue;
            }
            Set<String> needed = new LinkedHashSet<>(ancestors(t, topics, testedOut));
            needed.add(t.slug());
            needed.removeAll(keep);
            double extra = needed.stream().mapToDouble(effectiveHours::get).sum();
            if (keptHours + extra <= available) {
                keep.addAll(needed);
                keptHours += extra;
            }
        }

        trimmed.removeIf(keep::contains);
        List<PlannedTopic> planned = new ArrayList<>();
        List<PlannedTopic> cut = new ArrayList<>();
        for (Topic t : ordered) {
            boolean kept = keep.contains(t.slug());
            String reason = kept
                    ? reason(t, gaps.get(t.competency()), topicJdTerm.get(t.slug()), extraTime.contains(t.slug()), profile, dependents.getOrDefault(t.slug(), 0))
                    : trimmed.contains(t.slug())
                    ? "Lower priority for you; moved to optional to fit " + weeks + " weeks at " + fmt(profile.weeklyHours())
                            + " h/week. Do it if you finish early or study more each week"
                    : "Nice-to-have; left out to fit " + weeks + " weeks at " + fmt(profile.weeklyHours()) + " h/week";
            PlannedTopic p = new PlannedTopic(t.slug(), t.title(), t.unit(), t.competency(), effectiveHours.get(t.slug()),
                    score.get(t.slug()), t.must(), !kept, reason);
            (kept ? planned : cut).add(p);
        }
        int cutIndex = planned.size();
        planned.addAll(cut);

        List<String> trimmedTitles = ordered.stream().filter(t -> trimmed.contains(t.slug())).map(Topic::title).toList();
        Feasibility feasibility = feasibility(round1(mustHours), round1(keptHours), available, weeks, profile, depth, trimmedTitles);
        double weightedGap = 0;
        double weightTotal = 0;
        for (CompetencyGap g : gaps.values()) {
            weightedGap += g.weight() * ((double) Math.max(0, g.target() - g.current()) / g.target());
            weightTotal += g.weight();
        }
        int readiness = weightTotal == 0 ? 0 : (int) Math.round(100 * (1 - weightedGap / weightTotal));

        return new PlanResult(graph.slug(), List.copyOf(planned), cutIndex, feasibility, List.copyOf(gaps.values()), readiness,
                List.copyOf(matchedTerms), notCovered, (int) graph.topics().stream().filter(t -> testedOut.contains(t.slug())).count(),
                hash(graph, profile, synonyms, releaseId));
    }

    static int targetDepth(int years) {
        return years < 3 ? 3 : years < 6 ? 4 : 5;
    }

    static String band(int years) {
        return years < 3 ? "1-3" : years < 6 ? "3-6" : "6+";
    }

    private static Map<String, Double> weights(TrackGraph graph, String variant) {
        Map<String, Double> raw = new LinkedHashMap<>();
        for (Competency c : graph.competencies()) {
            Double v = variant == null || c.variantWeights() == null ? null : c.variantWeights().get(variant);
            raw.put(c.slug(), v != null ? v : c.weight());
        }
        double total = raw.values().stream().mapToDouble(Double::doubleValue).sum();
        Map<String, Double> normalized = new LinkedHashMap<>();
        raw.forEach((k, v) -> normalized.put(k, total == 0 ? 0 : v / total));
        return normalized;
    }

    private static double gapHours(Topic t, CompetencyGap g) {
        return t.hours() * (0.35 + 0.65 * g.gap());
    }

    /**
     * How much a company type stretches or shrinks study time per competency: the track's own variant weights win over the defaults.
     * Scaled so time moves between competencies while the must-cover total stays the same.
     */
    private static Map<String, Double> companyTimeFactors(TrackGraph graph, Map<String, Double> weights, Map<String, Double> companyMods,
                                                          Map<String, CompetencyGap> gaps) {
        Map<String, Double> base = weights(graph, null);
        Map<String, Double> factors = new HashMap<>();
        for (Competency c : graph.competencies()) {
            boolean ownWeights = c.variantWeights() != null && !c.variantWeights().isEmpty() && base.get(c.slug()) > 0;
            double factor = ownWeights ? weights.get(c.slug()) / base.get(c.slug()) : companyMods.getOrDefault(c.slug(), 1.0);
            factors.put(c.slug(), Math.max(1 - MAX_COMPANY_SHIFT, Math.min(1 + MAX_COMPANY_SHIFT, factor)));
        }
        double before = 0;
        double after = 0;
        for (Topic t : graph.topics()) {
            if (t.must()) {
                double hours = gapHours(t, gaps.get(t.competency()));
                before += hours;
                after += hours * factors.getOrDefault(t.competency(), 1.0);
            }
        }
        double scale = after == 0 ? 1 : before / after;
        factors.replaceAll((competency, factor) -> factor * scale);
        return factors;
    }

    static boolean sideLane(Topic t) {
        return t.unit() != null && t.unit().toLowerCase(Locale.ROOT).contains("dsa");
    }

    private static List<Topic> curriculumOrder(List<Topic> all, Set<String> testedOut, Map<String, Double> hours) {
        Map<String, Topic> bySlug = new LinkedHashMap<>();
        all.forEach(t -> bySlug.put(t.slug(), t));
        List<Topic> active = all.stream().filter(t -> !testedOut.contains(t.slug())).toList();
        double[] laneTotal = new double[2];
        for (Topic t : active) {
            laneTotal[sideLane(t) ? 1 : 0] += hours.getOrDefault(t.slug(), t.hours());
        }
        double total = laneTotal[0] + laneTotal[1];
        boolean split = laneTotal[1] > 0 && laneTotal[0] > 0 && laneTotal[1] <= total / 2;
        Map<String, Integer> pending = new HashMap<>();
        Map<String, List<String>> next = new HashMap<>();
        for (Topic t : active) {
            int count = 0;
            for (String r : t.requires()) {
                if (bySlug.containsKey(r) && !testedOut.contains(r)) {
                    count++;
                    next.computeIfAbsent(r, k -> new ArrayList<>()).add(t.slug());
                }
            }
            pending.put(t.slug(), count);
        }
        List<PriorityQueue<Topic>> ready = List.of(
                new PriorityQueue<>(Comparator.comparingInt(Topic::position)),
                new PriorityQueue<>(Comparator.comparingInt(Topic::position)));
        java.util.function.ToIntFunction<Topic> lane = t -> split && sideLane(t) ? 1 : 0;
        active.stream().filter(t -> pending.get(t.slug()) == 0).forEach(t -> ready.get(lane.applyAsInt(t)).add(t));
        double[] done = new double[2];
        List<Topic> out = new ArrayList<>();
        while (!ready.get(0).isEmpty() || !ready.get(1).isEmpty()) {
            int pick;
            if (ready.get(1).isEmpty()) {
                pick = 0;
            } else if (ready.get(0).isEmpty()) {
                pick = 1;
            } else {
                pick = done[1] / laneTotal[1] < done[0] / laneTotal[0] ? 1 : 0;
            }
            Topic t = ready.get(pick).poll();
            out.add(t);
            done[pick] += hours.getOrDefault(t.slug(), t.hours());
            for (String n : next.getOrDefault(t.slug(), List.of())) {
                if (pending.merge(n, -1, Integer::sum) == 0) {
                    Topic nt = bySlug.get(n);
                    ready.get(lane.applyAsInt(nt)).add(nt);
                }
            }
        }
        if (out.size() != active.size()) {
            throw new IllegalArgumentException("Topic graph has a prerequisite cycle");
        }
        return out;
    }

    private static Set<String> ancestors(Topic t, Map<String, Topic> topics, Set<String> testedOut) {
        Set<String> seen = new LinkedHashSet<>();
        List<String> stack = new ArrayList<>(t.requires());
        while (!stack.isEmpty()) {
            String s = stack.remove(stack.size() - 1);
            Topic p = topics.get(s);
            if (p != null && !testedOut.contains(s) && seen.add(s)) {
                stack.addAll(p.requires());
            }
        }
        return seen;
    }

    private static Map<String, Integer> dependentCounts(List<Topic> all) {
        Map<String, Integer> counts = new HashMap<>();
        for (Topic t : all) {
            for (String r : t.requires()) {
                counts.merge(r, 1, Integer::sum);
            }
        }
        return counts;
    }

    private static String reason(Topic t, CompetencyGap g, String jdTerm, boolean extraTime, Profile profile, int dependents) {
        StringBuilder sb = new StringBuilder();
        if (jdTerm != null) {
            sb.append("Your job description asks for ").append(jdTerm).append(". ");
        }
        sb.append(g.name()).append(": you rated yourself ").append(g.current()).append("/5; target for ")
                .append(band(profile.years())).append(" years is ").append(g.target()).append("/5.");
        if (extraTime && profile.companyType() != null) {
            sb.append(" Gets extra time for ").append("gcc".equals(profile.companyType()) ? "GCC" : profile.companyType()).append(" companies.");
        }
        if (dependents > 0) {
            sb.append(" Needed before ").append(dependents).append(dependents == 1 ? " later topic." : " later topics.");
        }
        if (!t.must()) {
            sb.append(" Nice-to-have that fits your time.");
        }
        return sb.toString();
    }

    private static int trimRank(Topic t, Set<String> jdBoosted) {
        return t.importance() + (jdBoosted.contains(t.slug()) ? 1 : 0);
    }

    private static Feasibility feasibility(double mustHours, double plannedHours, double available, int weeks, Profile profile,
                                           double depth, List<String> trimmed) {
        Status status = !trimmed.isEmpty() ? Status.RED : depth < 1 || plannedHours > available * 0.85 ? Status.AMBER : Status.GREEN;
        List<String> options = new ArrayList<>();
        if (status != Status.GREEN) {
            double neededWeekly = Math.ceil(mustHours / (weeks * REAL_LIFE * Math.max(0.1, profile.capacityFactor())));
            if (neededWeekly > profile.weeklyHours()) {
                options.add("Study " + fmt(neededWeekly) + " h/week instead of " + fmt(profile.weeklyHours())
                        + " to cover every must-cover topic at full depth in " + weeks + " weeks");
            }
            if (depth < 1) {
                options.add("Time per topic is trimmed to about " + Math.round(depth * 100) + "% so the plan fits " + weeks + " weeks");
            }
            if (!trimmed.isEmpty()) {
                options.add(trimmed.size() + " lower-priority topic" + (trimmed.size() == 1 ? "" : "s") + " moved to optional: "
                        + String.join("; ", trimmed.subList(0, Math.min(4, trimmed.size()))) + (trimmed.size() > 4 ? "; …" : ""));
            }
        }
        return new Feasibility(status, mustHours, plannedHours, available, weeks, List.copyOf(options));
    }

    private static boolean contains(String haystack, String term) {
        return Pattern.compile("(?<![a-z0-9])" + Pattern.quote(term.toLowerCase(Locale.ROOT)) + "(?![a-z0-9])").matcher(haystack).find();
    }

    private static String hash(TrackGraph graph, Profile profile, List<Synonym> synonyms, long releaseId) {
        String canonical = String.join("|", graph.slug(), Long.toString(releaseId), Integer.toString(profile.years()),
                String.valueOf(profile.variant()), String.valueOf(profile.companyType()), Double.toString(profile.weeklyHours()),
                String.valueOf(profile.startDate()), String.valueOf(profile.deadline()), new TreeMap<>(profile.selfRatings()).toString(),
                new TreeSet<>(profile.testedOut()).toString(), String.valueOf(profile.jdText()), Integer.toString(synonyms.size()));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    static double round2(double v) {
        return Math.round(v * 100) / 100.0;
    }

    static double roundHalf(double v) {
        return Math.round(v * 2) / 2.0;
    }

    static String fmt(double v) {
        return v == Math.rint(v) ? Long.toString((long) v) : Double.toString(v);
    }
}
