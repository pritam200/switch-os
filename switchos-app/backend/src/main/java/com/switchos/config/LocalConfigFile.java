package com.switchos.config;

public final class LocalConfigFile {

    public static final String VARIABLE = "SWITCHOS_CONFIG_FILE";
    public static final String DEFAULT_PATH = "config/local.yaml";

    private LocalConfigFile() {
    }

    public static void apply() {
        if (System.getProperty("spring.config.additional-location") != null) {
            return;
        }
        String path = System.getProperty(VARIABLE);
        if (path == null || path.isBlank()) {
            path = System.getenv(VARIABLE);
        }
        if (path == null || path.isBlank()) {
            path = DEFAULT_PATH;
        }
        System.setProperty("spring.config.additional-location", "optional:file:" + path);
    }
}
