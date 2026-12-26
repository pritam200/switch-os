package com.switchos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SwitchosApplication {

    public static void main(String[] args) {
        SpringApplication.run(SwitchosApplication.class, args);
    }
}
