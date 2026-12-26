package com.switchos;

import com.switchos.config.LocalConfigFile;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SwitchosApplication {

    public static void main(String[] args) {
        LocalConfigFile.apply();
        SpringApplication.run(SwitchosApplication.class, args);
    }
}
