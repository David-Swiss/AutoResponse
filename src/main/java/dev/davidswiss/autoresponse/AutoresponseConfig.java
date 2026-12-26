package dev.davidswiss.autoresponse;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public record AutoresponseConfig(
        boolean delayEnabled,
        long minimumDelayMillis,
        long maximumDelayMillis,
        boolean aiEnabled,
        boolean respondToEveryMessage,
        boolean reconnectEnabled,
        String aiEndpoint,
        String aiModel
) {
    public AutoresponseConfig {
        if (minimumDelayMillis < 0 || maximumDelayMillis < minimumDelayMillis) {
            throw new IllegalArgumentException("Ungültiger Schreibverzögerungsbereich");
        }
        aiEndpoint = aiEndpoint == null || aiEndpoint.isBlank()
                ? "http://127.0.0.1:11434/api/chat" : aiEndpoint.trim();
        aiModel = aiModel == null || aiModel.isBlank() ? "qwen2.5:3b" : aiModel.trim();
    }

    public static AutoresponseConfig load(Path path) throws IOException {
        Properties p = new Properties();
        if (Files.exists(path)) {
            try (InputStream in = Files.newInputStream(path)) { p.load(in); }
        } else {
            Files.createDirectories(path.getParent());
        }

        // Give existing installations the improved pause once, without overriding
        // any delay values the user changes afterwards in the GUI.
        if (!p.containsKey("chat.typing_delay.migrated")) {
            p.setProperty("schreibverzoegerung.aktiv", "true");
            p.setProperty("schreibverzoegerung.minimum_ms", "2200");
            p.setProperty("schreibverzoegerung.maximum_ms", "3800");
            p.setProperty("chat.typing_delay.migrated", "true");
        }

        long min = clamp(readLong(p, "schreibverzoegerung.minimum_ms", 2200), 0, 60_000);
        long max = clamp(readLong(p, "schreibverzoegerung.maximum_ms", 3800), min, 120_000);

        if (!p.containsKey("ollama.autostart.migrated")) {
            p.setProperty("ki.aktiv", "true");
            p.setProperty("ollama.autostart.migrated", "true");
        }
        // Older versions only answered when explicitly mentioned. Migrate once to
        // automatic replies, while preserving a later user choice in the GUI.
        if (!p.containsKey("chat.auto_reply.migrated")) {
            p.setProperty("ki.alle_nachrichten", "true");
            p.setProperty("chat.auto_reply.migrated", "true");
        }

        AutoresponseConfig config = new AutoresponseConfig(
                Boolean.parseBoolean(p.getProperty("schreibverzoegerung.aktiv", "true")),
                min, max,
                Boolean.parseBoolean(p.getProperty("ki.aktiv", "true")),
                Boolean.parseBoolean(p.getProperty("ki.alle_nachrichten", "true")),
                Boolean.parseBoolean(p.getProperty("verbindung.automatisch_wiederherstellen", "false")),
                p.getProperty("ki.endpoint", "http://127.0.0.1:11434/api/chat"),
                p.getProperty("ki.modell", "qwen2.5:3b")
        );
        config.save(path);
        return config;
    }

    public void save(Path path) throws IOException {
        Properties p = new Properties();
        p.setProperty("schreibverzoegerung.aktiv", Boolean.toString(delayEnabled));
        p.setProperty("schreibverzoegerung.minimum_ms", Long.toString(minimumDelayMillis));
        p.setProperty("schreibverzoegerung.maximum_ms", Long.toString(maximumDelayMillis));
        p.setProperty("ki.aktiv", Boolean.toString(aiEnabled));
        p.setProperty("ollama.autostart.migrated", "true");
        p.setProperty("chat.auto_reply.migrated", "true");
        p.setProperty("chat.typing_delay.migrated", "true");
        p.setProperty("ki.alle_nachrichten", Boolean.toString(respondToEveryMessage));
        p.setProperty("ki.endpoint", aiEndpoint);
        p.setProperty("ki.modell", aiModel);
        p.setProperty("verbindung.automatisch_wiederherstellen", Boolean.toString(reconnectEnabled));
        p.setProperty("hinweis", "Die KI nutzt standardmaessig nur den lokalen Dienst. Spielerprofile bleiben lokal.");
        try (OutputStream out = Files.newOutputStream(path)) { p.store(out, "Autoresponse - Einstellungen"); }
    }

    private static long clamp(long value, long min, long max) { return Math.max(min, Math.min(value, max)); }
    private static long readLong(Properties p, String key, long fallback) {
        try { return Long.parseLong(p.getProperty(key, Long.toString(fallback)).trim()); }
        catch (RuntimeException ignored) { return fallback; }
    }
}
