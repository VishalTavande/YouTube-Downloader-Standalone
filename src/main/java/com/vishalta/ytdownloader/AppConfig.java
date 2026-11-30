package com.vishalta.ytdownloader;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Loads application defaults from src/main/resources/app.properties.
 * System properties and environment variables may override resource values.
 *
 * @author Vishal Tavande
 */
public final class AppConfig {

    private static final String RESOURCE_NAME = "/app.properties";

    private final Properties properties = new Properties();

    public AppConfig() {
        load();
    }

    private void load() {
        try (InputStream input = AppConfig.class.getResourceAsStream(RESOURCE_NAME)) {
            if (input != null) {
                properties.load(input);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load " + RESOURCE_NAME, exception);
        }
    }

    public String get(String key, String defaultValue) {
        String systemValue = System.getProperty(key);
        if (systemValue != null && !systemValue.isBlank()) {
            return systemValue.trim();
        }

        String environmentKey = key.toUpperCase().replace('.', '_').replace('-', '_');
        String environmentValue = System.getenv(environmentKey);
        if (environmentValue != null && !environmentValue.isBlank()) {
            return environmentValue.trim();
        }

        String resourceValue = properties.getProperty(key);
        return resourceValue == null || resourceValue.isBlank()
                ? defaultValue
                : resourceValue.trim();
    }

    public int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(get(key, Integer.toString(defaultValue)));
        } catch (NumberFormatException exception) {
            return defaultValue;
        }
    }
}

