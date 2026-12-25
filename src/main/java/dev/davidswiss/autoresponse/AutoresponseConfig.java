package dev.davidswiss.autoresponse;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public record AutoresponseConfig(long minimumDelayMillis, long maximumDelayMillis) {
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

        long minimum = readLong(properties, "schreibverzoegerung.minimum_ms", DEFAULT_MINIMUM);
        long maximum = readLong(properties, "schreibverzoegerung.maximum_ms", DEFAULT_MAXIMUM);
        minimum = Math.max(0L, Math.min(minimum, 60_000L));
        maximum = Math.max(minimum, Math.min(maximum, 120_000L));

        properties.setProperty("schreibverzoegerung.minimum_ms", Long.toString(minimum));
        properties.setProperty("schreibverzoegerung.maximum_ms", Long.toString(maximum));
        properties.setProperty("hinweis", "Werte sind Millisekunden. Änderungen werden beim nächsten Spielstart geladen.");
        try (OutputStream output = Files.newOutputStream(path)) {
            properties.store(output, "Autoresponse - Einstellungen");
        }
        return new AutoresponseConfig(minimum, maximum);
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
