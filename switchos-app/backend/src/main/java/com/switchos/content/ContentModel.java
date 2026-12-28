package com.switchos.content;

import java.util.List;
import java.util.Map;

public final class ContentModel {

    private ContentModel() {
    }

    public record TrackFile(String slug, String name, String status, List<String> variants, List<CompetencyDef> competencies) {
    }

    public record CompetencyDef(String slug, String name, Double weight, Map<String, Double> variantWeights, Map<String, String> targetDepth) {
    }

    public record TopicsFile(List<TopicDef> topics) {
    }

    public record TopicDef(String slug, String title, String unit, String competency, Double hours, Integer importance,
                           Boolean must, List<String> requires, LearnDef learn, PracticeDef practice) {

        public List<String> requiresOrEmpty() {
            return requires == null ? List.of() : requires;
        }
    }

    public record LearnDef(String primary, List<String> alternates, String focus, Integer minutes) {

        public LearnDef(String primary, List<String> alternates) {
            this(primary, alternates, null, null);
        }

        public List<String> alternatesOrEmpty() {
            return alternates == null ? List.of() : alternates;
        }
    }

    public record PracticeDef(List<String> core, List<String> stretch) {

        public List<String> coreOrEmpty() {
            return core == null ? List.of() : core;
        }

        public List<String> stretchOrEmpty() {
            return stretch == null ? List.of() : stretch;
        }
    }

    public record ResourcesFile(List<ResourceDef> resources) {
    }

    public record ResourceDef(String id, String title, String url, String provider, String type, String language,
                              Boolean free, Integer priceInr, Integer recordedYear, String versionTag, Boolean verified) {
    }

    public record ProblemsFile(List<ProblemDef> problems) {
    }

    public record ProblemDef(String platform, String id, String title, String url, String difficulty, Boolean premium,
                             Boolean verified) {

        public String key() {
            return platform + ":" + id;
        }
    }

    public record SynonymsFile(List<SynonymDef> synonyms) {
    }

    public record SynonymDef(String term, String topic, String competency, Double weight) {
    }

    public record CompanyDef(String slug, String name, String type, List<String> rounds, Map<String, Integer> topicFrequencies,
                             Integer sourceCount) {
    }

    public record CheckpointDef(String topic, List<QuestionDef> questions) {
    }

    public record QuestionDef(String stem, List<String> options, Integer answer, String explanation) {
    }

    public record QuestionBankDef(String topic, List<BankQuestionDef> questions) {
    }

    public record BankQuestionDef(String id, String kind, String difficulty, String prompt, List<String> keyPoints) {
    }

    public record Track(TrackFile track, List<TopicDef> topics, List<CheckpointDef> checkpoints, List<QuestionBankDef> questionBanks) {

        public Track(TrackFile track, List<TopicDef> topics) {
            this(track, topics, List.of(), List.of());
        }

        public Track(TrackFile track, List<TopicDef> topics, List<CheckpointDef> checkpoints) {
            this(track, topics, checkpoints, List.of());
        }
    }

    public record ExperiencesFile(List<ExperienceDef> experiences) {
    }

    public record ExperienceDef(String id, String company, String role, String track, String interviewed, String dateBasis,
                                String outcome, Integer experienceYears, List<String> rounds, List<String> topics,
                                String summary, String source, String url) {
    }

    public record Bundle(List<Track> tracks, List<ResourceDef> resources, List<ProblemDef> problems,
                         List<SynonymDef> synonyms, List<CompanyDef> companies, List<ExperienceDef> experiences) {

        public Bundle(List<Track> tracks, List<ResourceDef> resources, List<ProblemDef> problems) {
            this(tracks, resources, problems, List.of(), List.of(), List.of());
        }

        public Bundle(List<Track> tracks, List<ResourceDef> resources, List<ProblemDef> problems,
                      List<SynonymDef> synonyms, List<CompanyDef> companies) {
            this(tracks, resources, problems, synonyms, companies, List.of());
        }
    }
}
