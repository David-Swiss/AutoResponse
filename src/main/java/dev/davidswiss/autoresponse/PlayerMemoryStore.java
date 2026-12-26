package dev.davidswiss.autoresponse;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.Pattern;

/** Stores compact local profiles, never complete chat transcripts. */
public final class PlayerMemoryStore {
    private static final int MAX_PROFILES = 200;
    private static final Pattern FRIENDLY = Pattern.compile("\\b(gg|nice|thanks|thank you|please|hello|hey|hi)\\b");
    private static final Pattern TOXIC = Pattern.compile("\\b(ez|noob|trash|bad|cope|stupid|idiot)\\b");
    private static final Pattern COMPETITIVE = Pattern.compile("\\b(duel|fight|rank|win|lose|queue|combo)\\b");
    private static final Pattern BUILDING = Pattern.compile("\\b(build|base|house|farm|redstone)\\b");
    private static final Pattern EXPLORING = Pattern.compile("\\b(map|biome|explore|cave|village)\\b");

    private final Path path;
    private final Properties profiles = new Properties();

    public PlayerMemoryStore(Path path) {
        this.path = path;
    }

    public synchronized void load() throws IOException {
        if (Files.exists(path)) {
            try (InputStream in = Files.newInputStream(path)) {
                profiles.load(in);
            }
        } else if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        pruneOldProfiles();
    }

    public synchronized String observe(String player, String message) {
        String key = encode(player);
        int count = Math.max(0, parseInt(profiles.getProperty(key + ".count", "0"))) + 1;
        String oldStyle = profiles.getProperty(key + ".style", "neutral");
        String style = classify(message, oldStyle);
        String topic = detectTopic(message);

        profiles.setProperty(key + ".name", player);
        profiles.setProperty(key + ".count", Integer.toString(count));
        profiles.setProperty(key + ".style", style);
        profiles.setProperty(key + ".last_seen", Long.toString(System.currentTimeMillis()));
        if (!"general".equals(topic)) profiles.setProperty(key + ".topic", topic);

        pruneOldProfiles();
        save();
        String rememberedTopic = profiles.getProperty(key + ".topic", "unbekannt");
        return "style=" + style + ", previous interactions=" + Math.max(0, count - 1)
                + ", remembered topic=" + rememberedTopic;
    }

    public synchronized int playerCount() {
        return (int) profiles.stringPropertyNames().stream().filter(k -> k.endsWith(".count")).count();
    }

    public synchronized void clear() {
        profiles.clear();
        save();
    }

    private void pruneOldProfiles() {
        java.util.List<String> keys = profiles.stringPropertyNames().stream()
                .filter(k -> k.endsWith(".count"))
                .sorted((a, b) -> Long.compare(
                        parseLong(profiles.getProperty(b.substring(0, b.length() - 6) + ".last_seen", "0")),
                        parseLong(profiles.getProperty(a.substring(0, a.length() - 6) + ".last_seen", "0"))))
                .toList();
        for (int i = MAX_PROFILES; i < keys.size(); i++) {
            String base = keys.get(i).substring(0, keys.get(i).length() - 6);
            profiles.remove(base + ".count");
            profiles.remove(base + ".style");
            profiles.remove(base + ".last_seen");
            profiles.remove(base + ".name");
            profiles.remove(base + ".topic");
        }
    }

    private void save() {
        try {
            if (path.getParent() != null) Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) {
                profiles.store(out, "AutoResponse - lokale Profile; maximal 200, keine Chatverlaeufe");
            }
        } catch (IOException exception) {
            AutoresponseClient.LOGGER.warning("Spielerprofil konnte nicht gespeichert werden: " + exception.getMessage());
        }
    }

    private static String classify(String text, String previous) {
        String s = text.toLowerCase(Locale.ROOT);
        if (FRIENDLY.matcher(s).find()) return "friendly";
        if (TOXIC.matcher(s).find()) return "toxic";
        if (COMPETITIVE.matcher(s).find()) return "competitive";
        if (s.contains("?") || Pattern.compile("\\b(how|what|why|when|where)\\b").matcher(s).find()) return "curious";
        return previous == null ? "neutral" : previous;
    }

    private static String detectTopic(String text) {
        String s = text.toLowerCase(Locale.ROOT);
        if (COMPETITIVE.matcher(s).find()) return "Minecraft PvP";
        if (BUILDING.matcher(s).find()) return "Minecraft bauen";
        if (EXPLORING.matcher(s).find()) return "Minecraft erkunden";
        if (s.contains("minecraft") || s.contains("server")) return "Minecraft allgemein";
        return "general";
    }

    private static int parseInt(String value) {
        try { return Integer.parseInt(value); }
        catch (NumberFormatException ignored) { return 0; }
    }

    private static long parseLong(String value) {
        try { return Long.parseLong(value); }
        catch (NumberFormatException ignored) { return 0L; }
    }

    private static String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
