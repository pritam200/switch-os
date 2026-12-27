package com.switchos.content;

import com.switchos.common.ApiProblem;
import com.switchos.engine.EngineModel.Competency;
import com.switchos.engine.EngineModel.Synonym;
import com.switchos.engine.EngineModel.Topic;
import com.switchos.engine.EngineModel.TrackGraph;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class ContentRepository {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public ContentRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public record TrackSummary(String slug, String name, String status) {
    }

    public record LearnResource(String role, String id, String title, String url, String provider, String type, boolean free) {
    }

    public record Problem(String platform, String problemId, String title, String url, String difficulty, boolean premium, String role) {
    }

    public record Question(String stem, List<String> options, int answer, String explanation) {
    }

    public record Company(String slug, String name, String type, List<String> rounds, Map<String, Integer> topicFrequencies, int sourceCount) {
    }

    public long latestRelease() {
        return jdbc.sql("select max(id) from content_release where status = 'published'").query(Long.class).optional()
                .orElseThrow(() -> new ApiProblem(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "No content release is loaded yet"));
    }

    public List<TrackSummary> tracks(long release) {
        return jdbc.sql("select slug, name, status from track where release_id = ? order by name")
                .param(release).query(TrackSummary.class).list();
    }

    public TrackGraph graph(long release, String trackSlug) {
        var track = jdbc.sql("select name from track where release_id = ? and slug = ?").params(release, trackSlug)
                .query(String.class).optional().orElseThrow(() -> ApiProblem.notFound("Track " + trackSlug));
        List<Competency> competencies = jdbc.sql("""
                        select slug, name, base_weight, variant_weights::text as vw from competency
                        where release_id = ? and track_slug = ? order by slug
                        """)
                .params(release, trackSlug)
                .query((rs, n) -> new Competency(rs.getString("slug"), rs.getString("name"), rs.getDouble("base_weight"),
                        json.readValue(rs.getString("vw"), new TypeReference<Map<String, Double>>() { })))
                .list();
        Map<String, List<String>> requires = new HashMap<>();
        jdbc.sql("select topic_slug, requires_slug from topic_prereq where release_id = ?").param(release)
                .query((rs, n) -> requires.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(rs.getString(2)))
                .list();
        List<Topic> topics = jdbc.sql("""
                        select t.slug, t.title, tt.unit, tt.competency_slug, t.hours, t.importance, tt.must_cover, tt.position
                        from track_topic tt join topic t on t.release_id = tt.release_id and t.slug = tt.topic_slug
                        where tt.release_id = ? and tt.track_slug = ? order by tt.position
                        """)
                .params(release, trackSlug)
                .query((rs, n) -> new Topic(rs.getString("slug"), rs.getString("title"), rs.getString("unit"),
                        rs.getString("competency_slug"), rs.getDouble("hours"), rs.getInt("importance"), rs.getBoolean("must_cover"),
                        requires.getOrDefault(rs.getString("slug"), List.of()), rs.getInt("position")))
                .list();
        return new TrackGraph(trackSlug, track, competencies, topics);
    }

    public List<Synonym> synonyms(long release) {
        return jdbc.sql("select term, topic_slug, competency_slug, weight from synonym where release_id = ?").param(release)
                .query((rs, n) -> new Synonym(rs.getString(1), rs.getString(2), rs.getString(3), rs.getDouble(4))).list();
    }

    public List<LearnResource> learnResources(long release, String topic) {
        return jdbc.sql("""
                        select s.role, r.id, r.title, r.url, r.provider, r.type, r.free from topic_slot s
                        join resource r on r.release_id = s.release_id and r.id = s.resource_id
                        where s.release_id = ? and s.topic_slug = ? and s.slot = 'learn' order by s.position
                        """)
                .params(release, topic).query(LearnResource.class).list();
    }

    public List<Problem> problems(long release, String topic) {
        return jdbc.sql("""
                        select p.platform, p.problem_id, p.title, p.url, p.difficulty, p.premium, tp.role from topic_problem tp
                        join problem p on p.release_id = tp.release_id and p.platform = tp.platform and p.problem_id = tp.problem_id
                        where tp.release_id = ? and tp.topic_slug = ? order by tp.position
                        """)
                .params(release, topic).query(Problem.class).list();
    }

    public record BankQuestion(String topicSlug, String questionId, int position, String kind, String difficulty, String prompt,
                               List<String> keyPoints) {
    }

    public record LearnGuide(String focus, Integer minutes) {
    }

    public record TopicProblem(String topicSlug, String platform, String problemId, String title, String url, String difficulty,
                               boolean premium, String role, int position) {
    }

    public List<BankQuestion> questions(long release, java.util.Collection<String> topics) {
        if (topics.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("""
                        select topic_slug, question_id, position, kind, difficulty, prompt, key_points::text from topic_question
                        where release_id = :release and topic_slug in (:topics) order by topic_slug, position
                        """)
                .param("release", release).param("topics", topics)
                .query((rs, n) -> new BankQuestion(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getString(4), rs.getString(5),
                        rs.getString(6), json.readValue(rs.getString(7), new TypeReference<List<String>>() { })))
                .list();
    }

    public List<TopicProblem> topicProblems(long release, java.util.Collection<String> topics) {
        if (topics.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("""
                        select tp.topic_slug, p.platform, p.problem_id, p.title, p.url, p.difficulty, p.premium, tp.role, tp.position
                        from topic_problem tp
                        join problem p on p.release_id = tp.release_id and p.platform = tp.platform and p.problem_id = tp.problem_id
                        where tp.release_id = :release and tp.topic_slug in (:topics) order by tp.topic_slug, tp.position
                        """)
                .param("release", release).param("topics", topics)
                .query(TopicProblem.class).list();
    }

    public Map<String, LearnGuide> learnGuides(long release) {
        Map<String, LearnGuide> out = new HashMap<>();
        jdbc.sql("select topic_slug, focus, minutes from topic_learn_guide where release_id = ?").param(release)
                .query((rs, n) -> {
                    out.put(rs.getString(1), new LearnGuide(rs.getString(2), (Integer) rs.getObject(3)));
                    return null;
                }).list();
        return out;
    }

    public Optional<LearnGuide> learnGuide(long release, String topic) {
        return jdbc.sql("select focus, minutes from topic_learn_guide where release_id = ? and topic_slug = ?")
                .params(release, topic).query(LearnGuide.class).optional();
    }

    public java.util.Set<String> checkpointTopics(long release) {
        return new java.util.HashSet<>(jdbc.sql("select topic_slug from checkpoint where release_id = ?").param(release).query(String.class).list());
    }

    public Optional<List<Question>> checkpoint(long release, String topic) {
        return jdbc.sql("select questions::text from checkpoint where release_id = ? and topic_slug = ?").params(release, topic)
                .query(String.class).optional()
                .map(text -> json.readValue(text, new TypeReference<List<Question>>() { }));
    }

    public List<Company> companies(long release) {
        return jdbc.sql("select slug, name, type, rounds::text, topic_frequencies::text, source_count from company where release_id = ? order by name")
                .param(release)
                .query((rs, n) -> new Company(rs.getString(1), rs.getString(2), rs.getString(3),
                        json.readValue(rs.getString(4), new TypeReference<List<String>>() { }),
                        json.readValue(rs.getString(5), new TypeReference<Map<String, Integer>>() { }), rs.getInt(6)))
                .list();
    }

    public Optional<Company> company(long release, String slug) {
        return companies(release).stream().filter(c -> c.slug().equals(slug)).findFirst();
    }
}
