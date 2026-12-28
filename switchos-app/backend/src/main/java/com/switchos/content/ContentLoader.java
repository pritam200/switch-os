package com.switchos.content;

import com.switchos.content.ContentModel.Bundle;
import com.switchos.content.ContentModel.CompetencyDef;
import com.switchos.content.ContentModel.ProblemDef;
import com.switchos.content.ContentModel.ResourceDef;
import com.switchos.content.ContentModel.TopicDef;
import com.switchos.content.ContentModel.Track;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

public final class ContentLoader {

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final JsonMapper json = JsonMapper.builder().build();

    public ContentLoader(DataSource dataSource) {
        this.jdbc = JdbcClient.create(dataSource);
        this.tx = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    public long load(Bundle bundle, List<ContentIssue> issues, String gitCommit) {
        List<ContentIssue> errors = issues.stream().filter(i -> i.level() == ContentIssue.Level.ERROR).toList();
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("Content has " + errors.size() + " errors; first: " + errors.get(0));
        }
        Long id = tx.execute(status -> insertAll(bundle, gitCommit));
        return id == null ? -1 : id;
    }

    private long insertAll(Bundle bundle, String gitCommit) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("tracks", bundle.tracks().size());
        summary.put("topics", bundle.tracks().stream().mapToInt(t -> t.topics().size()).sum());
        summary.put("resources", bundle.resources().size());
        summary.put("problems", bundle.problems().size());
        long releaseId = jdbc.sql("insert into content_release (git_commit, summary) values (?, ?::jsonb) returning id")
                .params(gitCommit, json.writeValueAsString(summary))
                .query(Long.class)
                .single();

        for (ResourceDef r : bundle.resources()) {
            jdbc.sql("""
                            insert into resource (release_id, id, title, url, provider, type, language, free, price_inr,
                                                  recorded_year, version_tag, verified)
                            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """)
                    .params(releaseId, r.id(), r.title(), r.url(), r.provider(), r.type(),
                            r.language() == null ? "en" : r.language(), r.free(), r.priceInr(),
                            r.recordedYear() == null ? null : r.recordedYear().shortValue(), r.versionTag(),
                            Boolean.TRUE.equals(r.verified()))
                    .update();
        }
        for (ProblemDef p : bundle.problems()) {
            jdbc.sql("""
                            insert into problem (release_id, platform, problem_id, title, url, difficulty, premium, verified)
                            values (?, ?, ?, ?, ?, ?, ?, ?)
                            """)
                    .params(releaseId, p.platform(), p.id(), p.title(), p.url(), p.difficulty(),
                            Boolean.TRUE.equals(p.premium()), Boolean.TRUE.equals(p.verified()))
                    .update();
        }
        for (Track track : bundle.tracks()) {
            insertTrack(releaseId, track);
        }
        for (ContentModel.SynonymDef syn : bundle.synonyms()) {
            jdbc.sql("insert into synonym (release_id, term, topic_slug, competency_slug, weight) values (?, ?, ?, ?, ?)")
                    .params(releaseId, syn.term(), syn.topic(), syn.competency(), syn.weight())
                    .update();
        }
        for (ContentModel.CompanyDef c : bundle.companies()) {
            jdbc.sql("""
                            insert into company (release_id, slug, name, type, rounds, topic_frequencies, source_count)
                            values (?, ?, ?, ?, ?::jsonb, ?::jsonb, ?)
                            """)
                    .params(releaseId, c.slug(), c.name(), c.type(),
                            json.writeValueAsString(c.rounds() == null ? List.of() : c.rounds()),
                            json.writeValueAsString(c.topicFrequencies() == null ? Map.of() : c.topicFrequencies()),
                            c.sourceCount())
                    .update();
        }
        for (ContentModel.ExperienceDef e : bundle.experiences()) {
            jdbc.sql("""
                            insert into linked_experience (release_id, id, company, role, track_slug, interviewed_month, date_basis,
                                                           outcome, experience_years, rounds, topics, summary, source, url)
                            values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?, ?, ?)
                            """)
                    .params(releaseId, e.id(), e.company().trim(), e.role().trim(), e.track(),
                            java.sql.Date.valueOf(e.interviewed() + "-01"), e.dateBasis() == null ? "interviewed" : e.dateBasis(),
                            e.outcome(), e.experienceYears(),
                            json.writeValueAsString(e.rounds() == null ? List.of() : e.rounds()),
                            json.writeValueAsString(e.topics() == null ? List.of() : e.topics()),
                            e.summary().trim(), e.source().trim(), e.url())
                    .update();
        }
        return releaseId;
    }

    private void insertTrack(long releaseId, Track track) {
        var file = track.track();
        jdbc.sql("insert into track (release_id, slug, name, status, variants) values (?, ?, ?, ?, ?::jsonb)")
                .params(releaseId, file.slug(), file.name(), file.status(),
                        json.writeValueAsString(file.variants() == null ? List.of() : file.variants()))
                .update();
        for (CompetencyDef c : file.competencies()) {
            jdbc.sql("""
                            insert into competency (release_id, track_slug, slug, name, base_weight, variant_weights, target_depth)
                            values (?, ?, ?, ?, ?, ?::jsonb, ?::jsonb)
                            """)
                    .params(releaseId, file.slug(), c.slug(), c.name(), c.weight(),
                            json.writeValueAsString(c.variantWeights() == null ? Map.of() : c.variantWeights()),
                            json.writeValueAsString(c.targetDepth() == null ? Map.of() : c.targetDepth()))
                    .update();
        }
        int position = 0;
        for (TopicDef t : track.topics()) {
            jdbc.sql("""
                            insert into topic (release_id, slug, title, hours, importance) values (?, ?, ?, ?, ?)
                            on conflict (release_id, slug) do nothing
                            """)
                    .params(releaseId, t.slug(), t.title(), t.hours(), t.importance().shortValue())
                    .update();
            jdbc.sql("""
                            insert into track_topic (release_id, track_slug, topic_slug, competency_slug, unit, must_cover, position)
                            values (?, ?, ?, ?, ?, ?, ?)
                            """)
                    .params(releaseId, file.slug(), t.slug(), t.competency(), t.unit(), t.must(), position++)
                    .update();
        }
        insertCheckpoints(releaseId, track);
        insertQuestionBanks(releaseId, track);
        for (TopicDef t : track.topics()) {
            for (String req : t.requiresOrEmpty()) {
                jdbc.sql("""
                                insert into topic_prereq (release_id, topic_slug, requires_slug) values (?, ?, ?)
                                on conflict do nothing
                                """)
                        .params(releaseId, t.slug(), req)
                        .update();
            }
            if (t.learn() != null && (t.learn().focus() != null || t.learn().minutes() != null)) {
                jdbc.sql("insert into topic_learn_guide (release_id, topic_slug, focus, minutes) values (?, ?, ?, ?) on conflict do nothing")
                        .params(releaseId, t.slug(), t.learn().focus(), t.learn().minutes())
                        .update();
            }
            if (t.learn() != null && t.learn().primary() != null) {
                insertSlot(releaseId, t.slug(), "primary", t.learn().primary(), 0);
                int i = 1;
                for (String alt : t.learn().alternatesOrEmpty()) {
                    insertSlot(releaseId, t.slug(), "alternate", alt, i++);
                }
            }
            if (t.practice() != null) {
                int i = 0;
                for (String key : t.practice().coreOrEmpty()) {
                    insertProblem(releaseId, t.slug(), key, "core", i++);
                }
                for (String key : t.practice().stretchOrEmpty()) {
                    insertProblem(releaseId, t.slug(), key, "stretch", i++);
                }
            }
        }
    }

    private void insertCheckpoints(long releaseId, Track track) {
        for (ContentModel.CheckpointDef c : track.checkpoints()) {
            jdbc.sql("insert into checkpoint (release_id, topic_slug, questions) values (?, ?, ?::jsonb) on conflict do nothing")
                    .params(releaseId, c.topic(), json.writeValueAsString(c.questions()))
                    .update();
        }
    }

    private void insertQuestionBanks(long releaseId, Track track) {
        for (ContentModel.QuestionBankDef bank : track.questionBanks()) {
            int position = 0;
            for (ContentModel.BankQuestionDef q : bank.questions()) {
                jdbc.sql("""
                                insert into topic_question (release_id, topic_slug, question_id, position, kind, difficulty, prompt, key_points)
                                values (?, ?, ?, ?, ?, ?, ?, ?::jsonb) on conflict do nothing
                                """)
                        .params(releaseId, bank.topic(), q.id(), position++, q.kind(), q.difficulty(), q.prompt(),
                                json.writeValueAsString(q.keyPoints()))
                        .update();
            }
        }
    }

    private void insertSlot(long releaseId, String topic, String role, String resourceId, int position) {
        jdbc.sql("""
                        insert into topic_slot (release_id, topic_slug, slot, role, resource_id, position)
                        values (?, ?, 'learn', ?, ?, ?) on conflict do nothing
                        """)
                .params(releaseId, topic, role, resourceId, position)
                .update();
    }

    private void insertProblem(long releaseId, String topic, String key, String role, int position) {
        int colon = key.indexOf(':');
        jdbc.sql("""
                        insert into topic_problem (release_id, topic_slug, platform, problem_id, role, position)
                        values (?, ?, ?, ?, ?, ?) on conflict do nothing
                        """)
                .params(releaseId, topic, key.substring(0, colon), key.substring(colon + 1), role, position)
                .update();
    }
}
