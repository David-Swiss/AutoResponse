package dev.davidswiss.autoresponse;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;
import java.util.Properties;

public final class PlayerMemoryStore {
    private final Path path;
    private final Properties profiles = new Properties();

    public PlayerMemoryStore(Path path) { this.path = path; }

    public synchronized void load() throws IOException {
        if (Files.exists(path)) {
            try (InputStream in = Files.newInputStream(path)) { profiles.load(in); }
        } else {
            Files.createDirectories(path.getParent());
        }
    }

    public synchronized String observe(String player, String message) {
        String key = encode(player);
        int count = parseInt(profiles.getProperty(key + ".count", "0")) + 1;
        String oldStyle = profiles.getProperty(key + ".style", "neutral");
        String style = classify(message, oldStyle);
        profiles.setProperty(key + ".count", Integer.toString(count));
        profiles.setProperty(key + ".style", style);
        profiles.setProperty(key + ".last_seen", Long.toString(System.currentTimeMillis()));
        save();
        return "style=" + style + ", previous interactions=" + Math.max(0, count - 1);
    }

    public synchronized int playerCount() {
        return (int) profiles.stringPropertyNames().stream().filter(k -> k.endsWith(".count")).count();
    }

    private void save() {
        try (OutputStream out = Files.newOutputStream(path)) {
            profiles.store(out, "Autoresponse - lokale Spielerprofile; keine Chatverlaeufe");
        } catch (IOException exception) {
            AutoresponseClient.LOGGER.warning("Spielerprofil konnte nicht gespeichert werden: " + exception.getMessage());
        }
    }

    private static String classify(String text, String previous) {
        String s = text.toLowerCase(Locale.ROOT);
        if (containsAny(s, "gg", "nice", "thanks", "thank you", "please", "hello", "hey", "hi ")) return "friendly";
        if (containsAny(s, "ez", "noob", "trash", "bad", "L", "cope", "stupid")) return "toxic";
        if (containsAny(s, "duel", "fight", "rank", "win", "lose", "queue", "combo")) return "competitive";
        if (containsAny(s, "?", "how", "what", "why", "when", "where")) return "curious";
        return previous == null ? "neutral" : previous;
    }

    private static boolean containsAny(String text, String... words) {
        for (String word : words) if (text.contains(word)) return true;
        return false;
    }

    private static int parseInt(String value) {
        try { return Integer.parseInt(value); } catch (NumberFormatException ignored) { return 0; }
    }

    private static String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
