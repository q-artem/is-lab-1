package ru.ifmo.is.config;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class AppConfig {

    private static final Properties PROPS = load();

    private AppConfig() {
    }

    private static Properties load() {
        Properties props = new Properties();
        try (InputStream in = AppConfig.class.getResourceAsStream("/app.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load app.properties", e);
        }
        return props;
    }

    public static String get(String key, String envKey, String fallback) {
        String env = System.getenv(envKey);
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        String sys = System.getProperty(envKey);
        if (sys != null && !sys.isBlank()) {
            return sys.trim();
        }
        return PROPS.getProperty(key, fallback).trim();
    }

    public static int getInt(String key, String envKey, int fallback) {
        return Integer.parseInt(get(key, envKey, String.valueOf(fallback)));
    }

    public static long getLong(String key, String envKey, long fallback) {
        return Long.parseLong(get(key, envKey, String.valueOf(fallback)));
    }

    public static boolean getBool(String key, String envKey, boolean fallback) {
        return Boolean.parseBoolean(get(key, envKey, String.valueOf(fallback)));
    }
}
