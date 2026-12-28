package com.switchos.content;

import com.switchos.content.ContentModel.Bundle;
import com.switchos.content.ContentModel.CompetencyDef;
import com.switchos.content.ContentModel.ProblemDef;
import com.switchos.content.ContentModel.ResourceDef;
import com.switchos.content.ContentModel.TopicDef;
import com.switchos.content.ContentModel.Track;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;

public final class ContentValidator {

    private static final Pattern SLUG = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");
    private static final Set<String> TRACK_STATUSES = Set.of("complete", "early_access", "coming_soon", "draft");
    private static final Set<String> RESOURCE_TYPES = Set.of("video", "playlist", "article", "docs", "course", "book", "problem_set", "lab", "repo");
    private static final Set<String> RECORDED_TYPES = Set.of("video", "playlist", "course");
    private static final Set<String> DIFFICULTIES = Set.of("easy", "medium", "hard");

    public List<ContentIssue> validate(Bundle bundle) {
        List<ContentIssue> issues = new ArrayList<>();
        Map<String, ResourceDef> resources = checkResources(bundle.resources(), issues);
        Map<String, ProblemDef> problems = checkProblems(bundle.problems(), issues);
        Map<String, TopicDef> topicsAcrossTracks = new HashMap<>();
        Set<String> trackSlugs = new HashSet<>();
        for (Track track : bundle.tracks()) {
            String slug = track.track().slug();
            if (!trackSlugs.add(slug)) {
                issues.add(ContentIssue.error("tracks/" + slug, "duplicate track slug"));
            }
            checkTrack(track, resources, problems, topicsAcrossTracks, issues);
            checkCheckpoints(track, issues);
            checkQuestionBanks(track, issues);
        }
        Set<String> competencySlugs = new HashSet<>();
        bundle.tracks().forEach(t -> (t.track().competencies() == null ? List.<CompetencyDef>of() : t.track().competencies())
                .forEach(c -> competencySlugs.add(c.slug())));
        Set<String> terms = new HashSet<>();
        for (ContentModel.SynonymDef s : bundle.synonyms()) {
            String w = "shared/synonyms.yaml#" + s.term();
            if (blank(s.term()) || !s.term().equals(s.term().toLowerCase(java.util.Locale.ROOT))) {
                issues.add(ContentIssue.error(w, "term must be lowercase and not empty"));
            } else if (!terms.add(s.term())) {
                issues.add(ContentIssue.error(w, "duplicate term"));
            }
            if (s.topic() == null && s.competency() == null) {
                issues.add(ContentIssue.error(w, "needs a topic or a competency"));
            }
            if (s.topic() != null && !topicsAcrossTracks.containsKey(s.topic())) {
                issues.add(ContentIssue.error(w, "topic '" + s.topic() + "' does not exist"));
            }
            if (s.competency() != null && !competencySlugs.contains(s.competency())) {
                issues.add(ContentIssue.error(w, "competency '" + s.competency() + "' does not exist"));
            }
            if (s.weight() == null || s.weight() < 0.5 || s.weight() > 2.0) {
                issues.add(ContentIssue.error(w, "weight must be between 0.5 and 2.0"));
            }
        }
        Set<String> companySlugs = new HashSet<>();
        for (ContentModel.CompanyDef c : bundle.companies()) {
            String w = "companies/" + c.slug() + ".yaml";
            requireSlug(c.slug(), w, "company slug", issues);
            if (!companySlugs.add(c.slug())) {
                issues.add(ContentIssue.error(w, "duplicate company"));
            }
            if (blank(c.name()) || !Set.of("service", "product", "gcc", "startup").contains(c.type())) {
                issues.add(ContentIssue.error(w, "name is required and type must be service, product, gcc or startup"));
            }
            if (c.sourceCount() == null || c.sourceCount() < 1) {
                issues.add(ContentIssue.error(w, "source_count must say how many moderated reports this profile is based on"));
            }
            (c.topicFrequencies() == null ? Map.<String, Integer>of() : c.topicFrequencies()).forEach((topic, count) -> {
                if (!topicsAcrossTracks.containsKey(topic)) {
                    issues.add(ContentIssue.error(w, "topic '" + topic + "' does not exist"));
                }
                if (count == null || count < 0 || (c.sourceCount() != null && count > c.sourceCount())) {
                    issues.add(ContentIssue.error(w, "frequency for '" + topic + "' must be between 0 and source_count"));
                }
            });
        }
        checkExperiences(bundle.experiences(), trackSlugs, issues);
        return issues;
    }

    private static final Pattern MONTH = Pattern.compile("20\\d{2}-(0[1-9]|1[0-2])");
    private static final Set<String> OUTCOMES = Set.of("offer", "rejected", "pending", "unknown");
    private static final Set<String> BLOCKED_SOURCES = Set.of("glassdoor.", "ambitionbox.");

    private void checkExperiences(List<ContentModel.ExperienceDef> experiences, Set<String> trackSlugs, List<ContentIssue> issues) {
        Set<String> ids = new HashSet<>();
        Set<String> urls = new HashSet<>();
        for (ContentModel.ExperienceDef e : experiences) {
            String w = "shared/experiences.yaml#" + e.id();
            requireSlug(e.id(), w, "experience id", issues);
            if (e.id() != null && !ids.add(e.id())) {
                issues.add(ContentIssue.error(w, "duplicate id"));
            }
            if (blank(e.company()) || blank(e.role()) || blank(e.source())) {
                issues.add(ContentIssue.error(w, "company, role and source are required"));
            }
            if (e.track() != null && !trackSlugs.contains(e.track())) {
                issues.add(ContentIssue.error(w, "track '" + e.track() + "' does not exist"));
            }
            if (e.interviewed() == null || !MONTH.matcher(e.interviewed()).matches()) {
                issues.add(ContentIssue.error(w, "interviewed must be YYYY-MM"));
            }
            if (e.dateBasis() != null && !Set.of("interviewed", "posted").contains(e.dateBasis())) {
                issues.add(ContentIssue.error(w, "date_basis must be interviewed or posted"));
            }
            if (e.outcome() == null || !OUTCOMES.contains(e.outcome())) {
                issues.add(ContentIssue.error(w, "outcome must be offer, rejected, pending or unknown"));
            }
            if (e.url() == null || !e.url().startsWith("https://")) {
                issues.add(ContentIssue.error(w, "url must be https"));
            } else {
                if (BLOCKED_SOURCES.stream().anyMatch(e.url()::contains)) {
                    issues.add(ContentIssue.error(w, "links to sites whose terms forbid reuse are not allowed"));
                }
                if (!urls.add(e.url())) {
                    issues.add(ContentIssue.error(w, "duplicate url"));
                }
            }
            if (e.summary() == null || e.summary().isBlank() || e.summary().length() > 200) {
                issues.add(ContentIssue.error(w, "summary is required, in our own words, at most 200 characters"));
            }
            if (e.rounds() != null && e.rounds().size() > 10 || e.topics() != null && e.topics().size() > 10) {
                issues.add(ContentIssue.error(w, "at most 10 rounds and 10 topics"));
            }
        }
    }

    private void checkCheckpoints(Track track, List<ContentIssue> issues) {
        Set<String> topicSlugs = new HashSet<>();
        track.topics().forEach(t -> topicSlugs.add(t.slug()));
        Set<String> seen = new HashSet<>();
        for (ContentModel.CheckpointDef c : track.checkpoints()) {
            String w = "tracks/" + track.track().slug() + "/checkpoints/" + c.topic() + ".yaml";
            if (!topicSlugs.contains(c.topic())) {
                issues.add(ContentIssue.error(w, "topic '" + c.topic() + "' is not in this track"));
            }
            if (!seen.add(String.valueOf(c.topic()))) {
                issues.add(ContentIssue.error(w, "duplicate checkpoint for this topic"));
            }
            List<ContentModel.QuestionDef> qs = c.questions() == null ? List.of() : c.questions();
            if (qs.size() != 5) {
                issues.add(ContentIssue.error(w, "a checkpoint has exactly 5 questions, found " + qs.size()));
            }
            for (int i = 0; i < qs.size(); i++) {
                var q = qs.get(i);
                int options = q.options() == null ? 0 : q.options().size();
                if (blank(q.stem()) || options < 2 || q.answer() == null || q.answer() < 0 || q.answer() >= options || blank(q.explanation())) {
                    issues.add(ContentIssue.error(w, "question " + (i + 1) + " needs a stem, 2+ options, a valid answer index and an explanation"));
                }
            }
        }
    }

    static final Set<String> QUESTION_KINDS = Set.of("concept", "scenario", "design", "debugging", "hands_on", "output");
    private static final java.util.regex.Pattern QUESTION_ID = java.util.regex.Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    private void checkQuestionBanks(Track track, List<ContentIssue> issues) {
        Set<String> topicSlugs = new HashSet<>();
        track.topics().forEach(t -> topicSlugs.add(t.slug()));
        Set<String> seen = new HashSet<>();
        for (ContentModel.QuestionBankDef bank : track.questionBanks()) {
            String w = "tracks/" + track.track().slug() + "/questions/" + bank.topic() + ".yaml";
            if (!topicSlugs.contains(bank.topic())) {
                issues.add(ContentIssue.error(w, "topic '" + bank.topic() + "' is not in this track"));
            }
            if (!seen.add(String.valueOf(bank.topic()))) {
                issues.add(ContentIssue.error(w, "duplicate question bank for this topic"));
            }
            List<ContentModel.BankQuestionDef> qs = bank.questions() == null ? List.of() : bank.questions();
            if (qs.size() < 3 || qs.size() > 20) {
                issues.add(ContentIssue.error(w, "a question bank has 3 to 20 questions, found " + qs.size()));
            }
            Set<String> ids = new HashSet<>();
            for (int i = 0; i < qs.size(); i++) {
                var q = qs.get(i);
                String at = "question " + (i + 1);
                if (q.id() == null || !QUESTION_ID.matcher(q.id()).matches() || q.id().length() > 60) {
                    issues.add(ContentIssue.error(w, at + ": id must be kebab-case, at most 60 characters"));
                } else if (!ids.add(q.id())) {
                    issues.add(ContentIssue.error(w, at + ": duplicate id '" + q.id() + "'"));
                }
                if (!QUESTION_KINDS.contains(q.kind())) {
                    issues.add(ContentIssue.error(w, at + ": kind must be one of " + QUESTION_KINDS));
                }
                if (!DIFFICULTIES.contains(q.difficulty())) {
                    issues.add(ContentIssue.error(w, at + ": difficulty must be easy, medium or hard"));
                }
                if (blank(q.prompt()) || q.prompt().length() > 600) {
                    issues.add(ContentIssue.error(w, at + ": prompt is required and at most 600 characters"));
                }
                int points = q.keyPoints() == null ? 0 : q.keyPoints().size();
                if (points < 2 || points > 8 || q.keyPoints().stream().anyMatch(ContentValidator::blank)) {
                    issues.add(ContentIssue.error(w, at + ": needs 2 to 8 non-empty key_points"));
                }
            }
        }
    }

    private void checkTrack(Track track, Map<String, ResourceDef> resources, Map<String, ProblemDef> problems,
                            Map<String, TopicDef> topicsAcrossTracks, List<ContentIssue> issues) {
        var file = track.track();
        String where = "tracks/" + file.slug();
        requireSlug(file.slug(), where + "/track.yaml", "slug", issues);
        if (blank(file.name())) {
            issues.add(ContentIssue.error(where + "/track.yaml", "name is required"));
        }
        if (!TRACK_STATUSES.contains(file.status())) {
            issues.add(ContentIssue.error(where + "/track.yaml", "status must be one of " + TRACK_STATUSES));
        }
        boolean strict = "complete".equals(file.status());
        BiConsumer<String, String> curation = (w, message) ->
                issues.add(strict ? ContentIssue.error(w, message) : ContentIssue.warning(w, message));

        Set<String> competencies = new HashSet<>();
        double weightSum = 0;
        for (CompetencyDef c : file.competencies() == null ? List.<CompetencyDef>of() : file.competencies()) {
            requireSlug(c.slug(), where + "/track.yaml", "competency slug", issues);
            if (!competencies.add(c.slug())) {
                issues.add(ContentIssue.error(where + "/track.yaml", "duplicate competency " + c.slug()));
            }
            if (c.weight() == null || c.weight() < 0) {
                issues.add(ContentIssue.error(where + "/track.yaml", "competency " + c.slug() + " needs a weight of 0 or more"));
            } else {
                weightSum += c.weight();
            }
        }
        if (competencies.isEmpty()) {
            issues.add(ContentIssue.error(where + "/track.yaml", "at least one competency is required"));
        } else if (Math.abs(weightSum - 100.0) > 0.5) {
            issues.add(ContentIssue.error(where + "/track.yaml", "competency weights add up to " + weightSum + ", expected 100"));
        }

        Map<String, TopicDef> topics = new LinkedHashMap<>();
        for (TopicDef t : track.topics()) {
            String tw = where + "/topics.yaml#" + t.slug();
            requireSlug(t.slug(), tw, "topic slug", issues);
            if (topics.put(t.slug(), t) != null) {
                issues.add(ContentIssue.error(tw, "duplicate topic slug in this track"));
            }
            if (blank(t.title())) {
                issues.add(ContentIssue.error(tw, "title is required"));
            }
            if (blank(t.unit())) {
                issues.add(ContentIssue.error(tw, "unit is required"));
            }
            if (t.competency() == null || !competencies.contains(t.competency())) {
                issues.add(ContentIssue.error(tw, "competency '" + t.competency() + "' is not defined in track.yaml"));
            }
            if (t.hours() == null || t.hours() <= 0) {
                issues.add(ContentIssue.error(tw, "hours must be more than 0"));
            }
            if (t.importance() == null || t.importance() < 1 || t.importance() > 5) {
                issues.add(ContentIssue.error(tw, "importance must be 1 to 5"));
            }
            if (t.must() == null) {
                issues.add(ContentIssue.error(tw, "must (true or false) is required"));
            }
            TopicDef seen = topicsAcrossTracks.putIfAbsent(t.slug(), t);
            if (seen != null && seen != t && !sameShared(seen, t)) {
                issues.add(ContentIssue.error(tw, "topic is shared with another track but its title, hours, importance or prerequisites differ"));
            }
            checkLearn(t, tw, resources, curation, issues);
            checkPractice(t, tw, problems, issues);
        }
        for (TopicDef t : topics.values()) {
            for (String req : t.requiresOrEmpty()) {
                if (!topics.containsKey(req)) {
                    issues.add(ContentIssue.error(where + "/topics.yaml#" + t.slug(), "prerequisite '" + req + "' is not a topic in this track"));
                } else if (req.equals(t.slug())) {
                    issues.add(ContentIssue.error(where + "/topics.yaml#" + t.slug(), "topic cannot require itself"));
                }
            }
        }
        findCycle(topics).ifPresent(cycle ->
                issues.add(ContentIssue.error(where + "/topics.yaml", "prerequisite cycle: " + String.join(" -> ", cycle))));
        double total = topics.values().stream().map(TopicDef::hours).filter(Objects::nonNull).mapToDouble(Double::doubleValue).sum();
        double must = topics.values().stream().filter(t -> Boolean.TRUE.equals(t.must()) && t.hours() != null).mapToDouble(TopicDef::hours).sum();
        if (topics.isEmpty()) {
            curation.accept(where + "/topics.yaml", "track has no topics");
        } else if (must > total) {
            issues.add(ContentIssue.error(where + "/topics.yaml", "must-cover hours exceed total hours"));
        }
    }

    private void checkLearn(TopicDef t, String tw, Map<String, ResourceDef> resources, BiConsumer<String, String> curation,
                            List<ContentIssue> issues) {
        if (t.learn() == null || blank(t.learn().primary())) {
            curation.accept(tw, "no primary Learn resource yet");
            return;
        }
        if (t.learn().focus() != null && (blank(t.learn().focus()) || t.learn().focus().length() > 400)) {
            issues.add(ContentIssue.error(tw, "learn.focus must be 1 to 400 characters"));
        }
        if (t.learn().minutes() != null && (t.learn().minutes() < 5 || t.learn().minutes() > 2400)) {
            issues.add(ContentIssue.error(tw, "learn.minutes must be 5 to 2400"));
        }
        ResourceDef primary = resources.get(t.learn().primary());
        if (primary == null) {
            issues.add(ContentIssue.error(tw, "learn.primary '" + t.learn().primary() + "' is not in shared/resources.yaml"));
        } else {
            if (!Boolean.TRUE.equals(primary.free())) {
                curation.accept(tw, "primary Learn resource '" + primary.id() + "' must be free");
            }
            if (!Boolean.TRUE.equals(primary.verified())) {
                curation.accept(tw, "primary Learn resource '" + primary.id() + "' is not verified yet");
            }
        }
        for (String alt : t.learn().alternatesOrEmpty()) {
            if (!resources.containsKey(alt)) {
                issues.add(ContentIssue.error(tw, "learn.alternates '" + alt + "' is not in shared/resources.yaml"));
            }
        }
    }

    private void checkPractice(TopicDef t, String tw, Map<String, ProblemDef> problems, List<ContentIssue> issues) {
        if (t.practice() == null) {
            return;
        }
        Set<String> seen = new HashSet<>();
        for (String key : concat(t.practice().coreOrEmpty(), t.practice().stretchOrEmpty())) {
            if (!problems.containsKey(key)) {
                issues.add(ContentIssue.error(tw, "practice problem '" + key + "' is not in shared/problems.yaml"));
            }
            if (!seen.add(key)) {
                issues.add(ContentIssue.error(tw, "practice problem '" + key + "' is listed twice"));
            }
        }
    }

    private Map<String, ResourceDef> checkResources(List<ResourceDef> list, List<ContentIssue> issues) {
        Map<String, ResourceDef> byId = new HashMap<>();
        for (ResourceDef r : list) {
            String w = "shared/resources.yaml#" + r.id();
            requireSlug(r.id(), w, "resource id", issues);
            if (byId.put(r.id(), r) != null) {
                issues.add(ContentIssue.error(w, "duplicate resource id"));
            }
            if (blank(r.title()) || blank(r.provider())) {
                issues.add(ContentIssue.error(w, "title and provider are required"));
            }
            if (r.url() == null || !r.url().startsWith("https://")) {
                issues.add(ContentIssue.error(w, "url must start with https://"));
            }
            if (!RESOURCE_TYPES.contains(r.type())) {
                issues.add(ContentIssue.error(w, "type must be one of " + RESOURCE_TYPES));
            }
            if (r.free() == null) {
                issues.add(ContentIssue.error(w, "free (true or false) is required"));
            } else if (r.free() && r.priceInr() != null && r.priceInr() > 0) {
                issues.add(ContentIssue.error(w, "a free resource cannot have a price"));
            } else if (!r.free() && r.priceInr() == null) {
                issues.add(ContentIssue.warning(w, "paid resource has no price_inr yet"));
            }
            if (r.priceInr() != null && r.priceInr() < 0) {
                issues.add(ContentIssue.error(w, "price_inr cannot be negative"));
            }
            if (RECORDED_TYPES.contains(r.type()) && r.recordedYear() == null) {
                issues.add(ContentIssue.error(w, "videos, playlists and courses need recorded_year"));
            }
        }
        return byId;
    }

    private Map<String, ProblemDef> checkProblems(List<ProblemDef> list, List<ContentIssue> issues) {
        Map<String, ProblemDef> byKey = new HashMap<>();
        for (ProblemDef p : list) {
            String w = "shared/problems.yaml#" + p.key();
            if (blank(p.platform()) || blank(p.id()) || blank(p.title()) || blank(p.url())) {
                issues.add(ContentIssue.error(w, "platform, id, title and url are all required"));
            }
            if (p.url() != null && !p.url().startsWith("https://")) {
                issues.add(ContentIssue.error(w, "url must start with https://"));
            }
            if (p.difficulty() != null && !DIFFICULTIES.contains(p.difficulty())) {
                issues.add(ContentIssue.error(w, "difficulty must be easy, medium or hard"));
            }
            if (byKey.put(p.key(), p) != null) {
                issues.add(ContentIssue.error(w, "duplicate problem"));
            }
        }
        return byKey;
    }

    static java.util.Optional<List<String>> findCycle(Map<String, TopicDef> topics) {
        Map<String, Integer> state = new HashMap<>();
        List<String> path = new ArrayList<>();
        for (String start : topics.keySet()) {
            List<String> cycle = visit(start, topics, state, path);
            if (cycle != null) {
                return java.util.Optional.of(cycle);
            }
        }
        return java.util.Optional.empty();
    }

    private static List<String> visit(String node, Map<String, TopicDef> topics, Map<String, Integer> state, List<String> path) {
        Integer s = state.get(node);
        if (s != null && s == 2) {
            return null;
        }
        if (s != null && s == 1) {
            List<String> cycle = new ArrayList<>(path.subList(path.indexOf(node), path.size()));
            cycle.add(node);
            return cycle;
        }
        state.put(node, 1);
        path.add(node);
        TopicDef t = topics.get(node);
        if (t != null) {
            for (String req : t.requiresOrEmpty()) {
                if (topics.containsKey(req)) {
                    List<String> cycle = visit(req, topics, state, path);
                    if (cycle != null) {
                        return cycle;
                    }
                }
            }
        }
        path.remove(path.size() - 1);
        state.put(node, 2);
        return null;
    }

    private static boolean sameShared(TopicDef a, TopicDef b) {
        return Objects.equals(a.title(), b.title()) && Objects.equals(a.hours(), b.hours())
                && Objects.equals(a.importance(), b.importance())
                && Objects.equals(new HashSet<>(a.requiresOrEmpty()), new HashSet<>(b.requiresOrEmpty()));
    }

    private static void requireSlug(String value, String where, String what, List<ContentIssue> issues) {
        if (value == null || !SLUG.matcher(value).matches()) {
            issues.add(ContentIssue.error(where, what + " '" + value + "' must be lowercase words joined by hyphens"));
        }
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static List<String> concat(List<String> a, List<String> b) {
        List<String> all = new ArrayList<>(a);
        all.addAll(b);
        return all;
    }
}
