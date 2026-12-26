package com.switchos.content;

import com.switchos.config.SwitchosProperties;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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
        int existing = JdbcClient.create(dataSource).sql("select count(*) from content_release").query(Integer.class).single();
        if (existing > 0) {
            return;
        }
        var read = new ContentReader().read(root);
        var issues = new ArrayList<>(read.issues());
        issues.addAll(new ContentValidator().validate(read.bundle()));
        long id = new ContentLoader(dataSource).load(read.bundle(), issues, "dev-working-copy");
        log.info("Loaded dev content release {} from {}", id, root);
    }
}
