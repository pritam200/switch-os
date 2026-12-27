package com.switchos.support;

import com.switchos.SwitchosApplication;
import com.switchos.config.LocalConfigFile;
import java.nio.file.Path;
import org.springframework.boot.SpringApplication;

public final class LocalDevApplication {

    private LocalDevApplication() {
    }

    public static void main(String[] args) {
        LocalConfigFile.apply();
        System.setProperty("spring.datasource.url", EmbeddedDatabase.persistent(Path.of(System.getProperty("switchos.devdb", ".devdb"))));
        System.setProperty("spring.datasource.username", "postgres");
        System.setProperty("spring.datasource.password", "");
        SpringApplication app = new SpringApplication(SwitchosApplication.class);
        app.setAdditionalProfiles("dev");
        app.run(args);
    }
}
