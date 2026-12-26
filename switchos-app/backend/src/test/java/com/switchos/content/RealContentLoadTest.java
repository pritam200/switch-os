package com.switchos.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.switchos.support.EmbeddedDatabase;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

class RealContentLoadTest {

    private static final Path CONTENT = Path.of(System.getProperty("switchos.content.dir", "../../switchos-content"));

    @Test
    void sideBySideContentRepoValidatesAndLoads() {
        assumeTrue(Files.isDirectory(CONTENT.resolve("tracks")), "switchos-content is not checked out next to switchos-app");
        Flyway.configure().dataSource(EmbeddedDatabase.dataSource()).load().migrate();
        var read = new ContentReader().read(CONTENT);
        var issues = new ArrayList<>(read.issues());
        issues.addAll(new ContentValidator().validate(read.bundle()));
        assertThat(issues).noneMatch(i -> i.level() == ContentIssue.Level.ERROR);

        long releaseId = new ContentLoader(EmbeddedDatabase.dataSource()).load(read.bundle(), issues, "local");

        JdbcClient jdbc = JdbcClient.create(EmbeddedDatabase.dataSource());
        int topics = jdbc.sql("select count(*) from track_topic where release_id = ? and track_slug = 'java-backend'")
                .param(releaseId).query(Integer.class).single();
        assertThat(topics).isEqualTo(read.bundle().tracks().stream()
                .filter(t -> t.track().slug().equals("java-backend")).findFirst().orElseThrow().topics().size());
    }
}
