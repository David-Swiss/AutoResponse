package dev.davidswiss.autoresponse;

import com.google.gson.JsonObject;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Starts an already-installed Ollama runtime, waits for its local API and pulls
 * the configured model if it is missing. Ollama itself is never downloaded or installed.
 */
public final class OllamaManager {
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Autoresponse-Ollama");
        thread.setDaemon(true);
        return thread;
    });
    private volatile String status = "Ollama wird vorbereitet";
    private volatile Process process;
    private CompletableFuture<Void> startup;
    private String startupKey;

    public synchronized CompletableFuture<Void> ensureReady(String endpoint, String model) {
        String key = String.valueOf(endpoint) + "\u0000" + String.valueOf(model);
        if (startup != null && key.equals(startupKey)) {
            if (!startup.isCompletedExceptionally() && !startup.isCancelled()) return startup;
            startup = null;
        }
        startupKey = key;
        status = "Ollama wird vorbereitet";
        CompletableFuture<Void> attempt = CompletableFuture.runAsync(() -> prepare(endpoint, model), worker);
        startup = attempt;
        attempt.whenComplete((ignored, error) -> {
            if (error != null) {
                status = "Ollama nicht bereit: " + rootMessage(error);
                AutoresponseClient.LOGGER.warning(status);
                synchronized (OllamaManager.this) {
                    if (startup == attempt) startup = null;
                }
            }
        });
        return attempt;
    }

    public String status() { return status; }

    private void prepare(String chatEndpoint, String model) {
        URI chatUri = validateLocalEndpoint(chatEndpoint);
        String base = chatUri.getScheme() + "://" + chatUri.getRawAuthority();
        URI tagsUri = URI.create(base + "/api/tags");
        if (!apiAvailable(tagsUri)) {
            status = "Ollama wird gestartet";
            startInstalledOllama();
            waitForApi(tagsUri);
        }

        status = "Prüfe KI-Modell " + model;
        if (!modelExists(tagsUri, model)) {
            status = "Lade KI-Modell " + model + " herunter";
            pullModel(base, model);
        }
        if (!modelExists(tagsUri, model)) {
            throw new IllegalStateException("Ollama meldet das Modell nach dem Download nicht als installiert.");
        }
        status = "Ollama bereit · " + model;
        AutoresponseClient.LOGGER.info(status);
    }

    private static URI validateLocalEndpoint(String endpoint) {
        URI uri = URI.create(endpoint);
        String host = uri.getHost();
        boolean local = "127.0.0.1".equals(host) || "localhost".equalsIgnoreCase(host)
                || "::1".equals(host) || "[::1]".equals(host);
        if (!"http".equalsIgnoreCase(uri.getScheme()) || !local
                || uri.getUserInfo() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("Ollama darf nur über localhost/127.0.0.1 angesprochen werden.");
        }
        return uri;
    }

    private boolean apiAvailable(URI tagsUri) {
        try {
            HttpRequest request = HttpRequest.newBuilder(tagsUri).timeout(Duration.ofSeconds(2)).GET().build();
            HttpResponse<Void> response = http.send(request, HttpResponse.BodyHandlers.discarding());
            return response.statusCode() == 200;
        } catch (Exception ignored) {
            return false;
        }
    }

    private void waitForApi(URI tagsUri) {
        long deadline = System.nanoTime() + Duration.ofSeconds(45).toNanos();
        while (System.nanoTime() < deadline) {
            if (apiAvailable(tagsUri)) return;
            if (process != null && !process.isAlive()) {
                throw new IllegalStateException("Der Ollama-Prozess wurde direkt nach dem Start beendet. Ist Ollama installiert?");
            }
            try {
                Thread.sleep(500);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Ollama-Start wurde unterbrochen.", interrupted);
            }
        }
        throw new IllegalStateException("Ollama-API wurde innerhalb von 45 Sekunden nicht erreichbar.");
    }

    private boolean modelExists(URI tagsUri, String model) {
        try {
            HttpRequest request = HttpRequest.newBuilder(tagsUri).timeout(Duration.ofSeconds(5)).GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) return false;
            var models = com.google.gson.JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonArray("models");
            if (models == null) return false;
            for (var item : models) {
                var nameElement = item.getAsJsonObject().get("name");
                if (nameElement == null || nameElement.isJsonNull()) continue;
                String name = nameElement.getAsString();
                if (name.equals(model) || name.equals(model + ":latest")) return true;
            }
            return false;
        } catch (Exception ignored) {
            return false;
        }
    }

    private void pullModel(String base, String model) {
        JsonObject body = new JsonObject();
        body.addProperty("name", model);
        body.addProperty("stream", false);
        HttpRequest request = HttpRequest.newBuilder(URI.create(base + "/api/pull"))
                .timeout(Duration.ofMinutes(45))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Modell-Download fehlgeschlagen (HTTP " + response.statusCode() + ").");
            }
            var json = com.google.gson.JsonParser.parseString(response.body()).getAsJsonObject();
            if (json.has("error")) throw new IllegalStateException(json.get("error").getAsString());
        } catch (IOException exception) {
            throw new IllegalStateException("Modell-Download fehlgeschlagen: " + exception.getMessage(), exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Modell-Download wurde unterbrochen.", exception);
        }
    }

    private void startInstalledOllama() {
        List<List<String>> candidates = new ArrayList<>();
        candidates.add(List.of("ollama", "serve"));
        String local = System.getenv("LOCALAPPDATA");
        if (local != null) candidates.add(List.of(Path.of(local, "Programs", "Ollama", "ollama.exe").toString(), "serve"));
        String programFiles = System.getenv("ProgramFiles");
        if (programFiles != null) candidates.add(List.of(Path.of(programFiles, "Ollama", "ollama.exe").toString(), "serve"));
        candidates.add(List.of("/usr/local/bin/ollama", "serve"));
        candidates.add(List.of("/usr/bin/ollama", "serve"));
        candidates.add(List.of("/Applications/Ollama.app/Contents/Resources/ollama", "serve"));

        for (List<String> command : candidates) {
            try {
                if (command.get(0).contains("/") || command.get(0).contains("\\")) {
                    if (!Files.isRegularFile(Path.of(command.get(0)))) continue;
                }
                process = new ProcessBuilder(command)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .redirectError(ProcessBuilder.Redirect.DISCARD)
                        .start();
                return;
            } catch (IOException | SecurityException ignored) {
                // Try the next standard installation location.
            }
        }
        throw new IllegalStateException("Ollama ist nicht installiert oder nicht im PATH. Installiere Ollama einmal und starte Minecraft erneut.");
    }

    private static String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) cause = cause.getCause();
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
