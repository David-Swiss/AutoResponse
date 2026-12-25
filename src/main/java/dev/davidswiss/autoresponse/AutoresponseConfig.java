package dev.davidswiss.autoresponse;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public record AutoresponseConfig(boolean enabled, long minimumDelayMillis, long maximumDelayMillis) {
    private static final long DEFAULT_MINIMUM = 900L;
    private static final long DEFAULT_MAXIMUM = 2200L;

    public AutoresponseConfig {
        if (minimumDelayMillis < 0 || maximumDelayMillis < minimumDelayMillis) {
            throw new IllegalArgumentException("Ungültiger Schreibverzögerungsbereich");
        }
    }

    public static AutoresponseConfig load(Path path) throws IOException {
        Properties properties = new Properties();
        if (Files.exists(path)) {
            try (InputStream input = Files.newInputStream(path)) {
                properties.load(input);
            }
        } else {
            Files.createDirectories(path.getParent());
        }

        boolean enabled = Boolean.parseBoolean(properties.getProperty("schreibverzoegerung.aktiv", "true"));
        long minimum = clamp(readLong(properties, "schreibverzoegerung.minimum_ms", DEFAULT_MINIMUM), 0L, 60_000L);
        long maximum = clamp(readLong(properties, "schreibverzoegerung.maximum_ms", DEFAULT_MAXIMUM), minimum, 120_000L);
        AutoresponseConfig config = new AutoresponseConfig(enabled, minimum, maximum);
        config.save(path);
        return config;
    }

    public void save(Path path) throws IOException {
        Properties properties = new Properties();
        properties.setProperty("schreibverzoegerung.aktiv", Boolean.toString(enabled));
        properties.setProperty("schreibverzoegerung.minimum_ms", Long.toString(minimumDelayMillis));
        properties.setProperty("schreibverzoegerung.maximum_ms", Long.toString(maximumDelayMillis));
        properties.setProperty("hinweis", "Alle Zeitangaben sind Millisekunden. Änderungen werden sofort übernommen.");
        try (OutputStream output = Files.newOutputStream(path)) {
            properties.store(output, "Autoresponse - Einstellungen");
        }
    }

    private static long clamp(long value, long min, long max) {
        return Math.max(min, Math.min(value, max));
    }

    private static long readLong(Properties properties, String key, long fallback) {
        String value = properties.getProperty(key);
        if (value == null) return fallback;
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
