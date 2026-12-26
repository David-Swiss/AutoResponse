package dev.davidswiss.autoresponse;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Comparator;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipFile;

public final class AutoUpdater {
    private static final String RELEASE_API = "https://api.github.com/repos/David-Swiss/AutoResponse/releases/latest";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private static final AtomicBoolean CHECKING = new AtomicBoolean();
    private static volatile String status = "Update wird beim Start geprüft";
    private static volatile String latestVersion = "";

    private AutoUpdater() {}

    public static String status() { return status; }
    public static String latestVersion() { return latestVersion; }

    public static void checkForUpdates() {
        if (!CHECKING.compareAndSet(false, true)) return;
        status = "Suche nach Updates ...";
        CompletableFuture.runAsync(() -> {
            try {
                String current = currentVersion();
                HttpRequest request = HttpRequest.newBuilder(URI.create(RELEASE_API))
                        .timeout(Duration.ofSeconds(20))
                        .header("Accept", "application/vnd.github+json")
                        .header("User-Agent", "AutoResponse-Minecraft-Mod")
                        .GET().build();
                HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (response.statusCode() == 404) {
                    status = "Noch kein Release veröffentlicht";
                    return;
                }
                if (response.statusCode() != 200) throw new IOException("GitHub antwortet mit HTTP " + response.statusCode());
                JsonObject release = JsonParser.parseString(response.body()).getAsJsonObject();
                String tag = release.get("tag_name").getAsString();
                String version = tag.startsWith("v") ? tag.substring(1) : tag;
                latestVersion = version;
                if (compareVersions(version, current) <= 0) {
                    status = "Aktuell · v" + current;
                    return;
                }
                JsonArray assets = release.getAsJsonArray("assets");
                String downloadUrl = null;
                for (int i = 0; i < assets.size(); i++) {
                    JsonObject asset = assets.get(i).getAsJsonObject();
                    if (("autoresponse-" + version + ".jar").equals(asset.get("name").getAsString())) {
                        downloadUrl = asset.get("browser_download_url").getAsString();
                        break;
                    }
                }
                if (downloadUrl == null) throw new IOException("Release enthält kein passendes Mod-JAR");
                downloadAndSchedule(downloadUrl, version);
            } catch (Exception exception) {
                status = "Update-Check fehlgeschlagen";
                AutoresponseClient.LOGGER.warning("Auto-updater: " + exception.getMessage());
            } finally {
                CHECKING.set(false);
            }
        });
    }

    private static void downloadAndSchedule(String url, String version) throws Exception {
        URI uri = URI.create(url);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || !"github.com".equalsIgnoreCase(uri.getHost())) {
            throw new IOException("Unsichere Download-Adresse");
        }
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(90))
                .header("User-Agent", "AutoResponse-Minecraft-Mod").GET().build();
        HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
        String host = response.uri().getHost();
        if (response.statusCode() != 200 || host == null
                || !(host.equalsIgnoreCase("github.com") || host.endsWith(".githubusercontent.com"))) {
            throw new IOException("JAR-Download fehlgeschlagen");
        }
        byte[] bytes = response.body();
        if (bytes.length < 10_000 || bytes.length > 100_000_000) throw new IOException("Ungültige JAR-Größe");
        Path target = installedJar().orElseThrow(() -> new IOException("Installierte Mod-JAR nicht gefunden"));
        Path staged = target.resolveSibling(target.getFileName() + ".update");
        Files.write(staged, bytes);
        if (!isValidModJar(staged)) {
            Files.deleteIfExists(staged);
            throw new IOException("Download ist keine gültige AutoResponse-Mod-JAR");
        }
        if (!scheduleReplacement(staged, target)) {
            status = "v" + version + " geladen · manuell neu installieren";
            return;
        }
        status = "v" + version + " geladen · wird beim Schließen installiert";
        AutoresponseClient.LOGGER.info("AutoResponse v" + version + " wurde geladen und für den nächsten Start vorgemerkt.");
    }

    private static Optional<Path> installedJar() {
        Optional<ModContainer> container = FabricLoader.getInstance().getModContainer(AutoresponseClient.MOD_ID);
        if (container.isEmpty()) return Optional.empty();
        return container.get().getOrigin().getPaths().stream()
                .filter(Files::isRegularFile)
                .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".jar"))
                .filter(p -> p.getFileName().toString().toLowerCase().contains("autoresponse"))
                .filter(p -> !p.getFileName().toString().toLowerCase().contains("sources"))
                .min(Comparator.comparing(Path::toString));
    }

    private static boolean isValidModJar(Path jar) {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            var entry = zip.getEntry("fabric.mod.json");
            if (entry == null) return false;
            try (var in = zip.getInputStream(entry)) {
                JsonObject metadata = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                return metadata.has("id") && AutoresponseClient.MOD_ID.equals(metadata.get("id").getAsString());
            }
        } catch (Exception ignored) {
            return false;
        }
    }

    private static boolean scheduleReplacement(Path staged, Path target) throws IOException {
        long pid = ProcessHandle.current().pid();
        Path script = FabricLoader.getInstance().getConfigDir().resolve("autoresponse-install-update"
                + (isWindows() ? ".ps1" : ".sh"));
        if (isWindows()) {
            String content = """
                    param([long]$GamePid, [string]$Source, [string]$Target)
                    while (Get-Process -Id $GamePid -ErrorAction SilentlyContinue) { Start-Sleep -Seconds 2 }
                    $Backup = "$Target.bak"
                    try {
                      if (Test-Path $Target) { Move-Item -LiteralPath $Target -Destination $Backup -Force }
                      Move-Item -LiteralPath $Source -Destination $Target -Force
                      if (Test-Path $Backup) { Remove-Item -LiteralPath $Backup -Force }
                    } catch {
                      if ((Test-Path $Backup) -and -not (Test-Path $Target)) { Move-Item -LiteralPath $Backup -Destination $Target -Force }
                    }
                    """;
            Files.writeString(script, content, StandardCharsets.UTF_8);
            new ProcessBuilder("powershell.exe", "-NoProfile", "-WindowStyle", "Hidden",
                    "-ExecutionPolicy", "Bypass", "-File", script.toString(),
                    Long.toString(pid), staged.toString(), target.toString()).start();
        } else {
            String content = """
                    #!/bin/sh
                    GAME_PID="$1"; SOURCE="$2"; TARGET="$3"
                    while kill -0 "$GAME_PID" 2>/dev/null; do sleep 2; done
                    BACKUP="$TARGET.bak"
                    [ -f "$TARGET" ] && mv -f "$TARGET" "$BACKUP"
                    if mv -f "$SOURCE" "$TARGET"; then rm -f "$BACKUP"; else
                      [ -f "$BACKUP" ] && [ ! -f "$TARGET" ] && mv -f "$BACKUP" "$TARGET"
                    fi
                    """;
            Files.writeString(script, content, StandardCharsets.UTF_8);
            script.toFile().setExecutable(true);
            new ProcessBuilder("sh", script.toString(), Long.toString(pid), staged.toString(), target.toString())
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        }
        return true;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    private static String currentVersion() {
        return FabricLoader.getInstance().getModContainer(AutoresponseClient.MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("0.0.0");
    }

    private static int compareVersions(String left, String right) {
        String[] a = left.split("[^0-9]+"), b = right.split("[^0-9]+");
        int length = Math.max(a.length, b.length);
        for (int i = 0; i < length; i++) {
            long x = i < a.length && !a[i].isEmpty() ? Long.parseLong(a[i]) : 0;
            long y = i < b.length && !b[i].isEmpty() ? Long.parseLong(b[i]) : 0;
            int result = Long.compare(x, y);
            if (result != 0) return result;
        }
        return 0;
    }
}
