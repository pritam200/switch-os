package com.switchos.content;

import com.switchos.config.SwitchosProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
@Profile("dev")
class DevContentLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevContentLoader.class);

    private final DataSource dataSource;
    private final SwitchosProperties properties;

    DevContentLoader(DataSource dataSource, SwitchosProperties properties) {
        this.dataSource = dataSource;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        String path = properties.content() == null ? null : properties.content().devLoadPath();
        if (path == null || path.isBlank()) {
            return;
        }
        Path root = Path.of(path).toAbsolutePath().normalize();
        if (!Files.isDirectory(root)) {
            log.warn("Dev content folder {} not found; skipping content load", root);
            return;
        }
        String fingerprint = "dev-" + fingerprint(root);
        var latest = JdbcClient.create(dataSource).sql("select git_commit from content_release order by id desc limit 1")
                .query(String.class).optional();
        if (latest.filter(fingerprint::equals).isPresent()) {
            log.info("Dev content unchanged since the last load; keeping release {}", fingerprint);
            return;
        }
        var read = new ContentReader().read(root);
        var issues = new ArrayList<>(read.issues());
        issues.addAll(new ContentValidator().validate(read.bundle()));
        long id = new ContentLoader(dataSource).load(read.bundle(), issues, fingerprint);
        log.info("Loaded dev content release {} from {}", id, root);
    }

    private static String fingerprint(Path root) {
        try (Stream<Path> files = Files.walk(root)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (Path file : files.filter(f -> Files.isRegularFile(f) && f.toString().endsWith(".yaml")).sorted().toList()) {
                digest.update(root.relativize(file).toString().getBytes(StandardCharsets.UTF_8));
                digest.update(Files.readAllBytes(file));
            }
            return HexFormat.of().formatHex(digest.digest()).substring(0, 12);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read dev content in " + root, e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
