package com.switchos.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.switchos.support.EmbeddedDatabase;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

class ContentLoaderTest {

    @BeforeAll
    static void migrate() {
        Flyway.configure().dataSource(EmbeddedDatabase.dataSource()).load().migrate();
    }

    @Test
    void loadsFixtureIntoOneRelease() {
        var read = new ContentReader().read(Path.of("src/test/resources/content-fixture"));
        var issues = new ArrayList<>(read.issues());
        issues.addAll(new ContentValidator().validate(read.bundle()));

        long releaseId = new ContentLoader(EmbeddedDatabase.dataSource()).load(read.bundle(), issues, "abc123");

        JdbcClient jdbc = JdbcClient.create(EmbeddedDatabase.dataSource());
        assertThat(count(jdbc, "track_topic", releaseId)).isEqualTo(3);
        assertThat(count(jdbc, "topic_prereq", releaseId)).isEqualTo(1);
        assertThat(count(jdbc, "topic_slot", releaseId)).isEqualTo(1);
        assertThat(count(jdbc, "topic_problem", releaseId)).isEqualTo(2);
        assertThat(count(jdbc, "competency", releaseId)).isEqualTo(2);
        String variantWeights = jdbc.sql("select variant_weights::text from competency where release_id = ? and slug = 'dsa'")
                .param(releaseId).query(String.class).single();
        assertThat(variantWeights).contains("\"product\": 65");
    }

    @Test
    void refusesContentWithErrors() {
        var read = new ContentReader().read(Path.of("src/test/resources/content-fixture"));
        var issues = List.of(ContentIssue.error("x", "broken"));
        var loader = new ContentLoader(EmbeddedDatabase.dataSource());
        assertThatThrownBy(() -> loader.load(read.bundle(), issues, "bad")).isInstanceOf(IllegalArgumentException.class);
    }

    private static int count(JdbcClient jdbc, String table, long releaseId) {
        return jdbc.sql("select count(*) from " + table + " where release_id = ?").param(releaseId).query(Integer.class).single();
    }
}
