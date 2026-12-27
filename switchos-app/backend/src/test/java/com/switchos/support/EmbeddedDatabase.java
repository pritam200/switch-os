package com.switchos.support;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sql.DataSource;

public final class EmbeddedDatabase {

    private static EmbeddedPostgres postgres;

    private EmbeddedDatabase() {
    }

    public static synchronized EmbeddedPostgres instance() {
        if (postgres == null) {
            try {
                postgres = EmbeddedPostgres.builder().start();
            } catch (IOException e) {
                throw new UncheckedIOException("Could not start embedded Postgres", e);
            }
        }
        return postgres;
    }

    public static synchronized String persistent(Path dataDirectory) {
        if (postgres == null) {
            try {
                Files.createDirectories(dataDirectory);
                postgres = EmbeddedPostgres.builder()
                        .setDataDirectory(dataDirectory.toAbsolutePath())
                        .setCleanDataDirectory(false)
                        .setPort(Integer.getInteger("switchos.devdb.port", 54329))
                        .start();
            } catch (IOException e) {
                throw new UncheckedIOException("Could not start embedded Postgres in " + dataDirectory, e);
            }
        }
        return jdbcUrl();
    }

    public static DataSource dataSource() {
        return instance().getPostgresDatabase();
    }

    public static String jdbcUrl() {
        return instance().getJdbcUrl("postgres", "postgres");
    }
}
