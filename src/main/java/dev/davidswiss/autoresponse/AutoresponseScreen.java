package dev.davidswiss.autoresponse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class AutoresponseScreen extends Screen {
    private final Screen parent;
    private Button delayButton, aiButton, allMessagesButton, reconnectButton, startButton;
    private Button minValue, maxValue, testAiButton, profilesButton, statusButton, pollStatsButton, pollTimeButton;
    private long lastStatusRefresh;

    public AutoresponseScreen(Screen parent) {
        super(Component.literal("Autoresponse"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int c = width / 2;
        int top = Math.max(8, Math.min(height - 340, height / 2 - 170));
        AutoresponseConfig cfg = AutoresponseClient.config();

        delayButton = addRenderableWidget(Button.builder(label("Schreibverzögerung", cfg.delayEnabled()), b -> {
            AutoresponseConfig x = AutoresponseClient.config();
            apply(!x.delayEnabled(), x.minimumDelayMillis(), x.maximumDelayMillis(), x.aiEnabled(),
                    x.respondToEveryMessage(), x.reconnectEnabled());
            refresh();
        }).bounds(c - 112, top, 224, 20).build());

        aiButton = addRenderableWidget(Button.builder(label("Lokale KI", cfg.aiEnabled()), b -> {
            AutoresponseConfig x = AutoresponseClient.config();
            apply(x.delayEnabled(), x.minimumDelayMillis(), x.maximumDelayMillis(), !x.aiEnabled(),
                    x.respondToEveryMessage(), x.reconnectEnabled());
            refresh();
        }).bounds(c - 112, top + 24, 224, 20).build());

        allMessagesButton = addRenderableWidget(Button.builder(label("Auf jede Nachricht reagieren", cfg.respondToEveryMessage()), b -> {
            AutoresponseConfig x = AutoresponseClient.config();
            apply(x.delayEnabled(), x.minimumDelayMillis(), x.maximumDelayMillis(), x.aiEnabled(),
                    !x.respondToEveryMessage(), x.reconnectEnabled());
            refresh();
        }).bounds(c - 112, top + 48, 224, 20).build());

        reconnectButton = addRenderableWidget(Button.builder(label("Wiederverbinden", cfg.reconnectEnabled()), b -> {
            AutoresponseConfig x = AutoresponseClient.config();
            apply(x.delayEnabled(), x.minimumDelayMillis(), x.maximumDelayMillis(), x.aiEnabled(),
                    x.respondToEveryMessage(), !x.reconnectEnabled());
            refresh();
        }).bounds(c - 112, top + 72, 224, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Minimum −100 ms"), b -> adjust(-100, true))
                .bounds(c - 112, top + 100, 108, 20).build());
        minValue = addRenderableWidget(Button.builder(Component.literal(cfg.minimumDelayMillis() + " ms"), b -> {})
                .bounds(c + 4, top + 100, 108, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Maximum −100 ms"), b -> adjust(-100, false))
                .bounds(c - 112, top + 124, 108, 20).build());
        maxValue = addRenderableWidget(Button.builder(Component.literal(cfg.maximumDelayMillis() + " ms"), b -> {})
                .bounds(c + 4, top + 124, 108, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Minimum +100 ms"), b -> adjust(100, true))
                .bounds(c - 112, top + 148, 108, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Maximum +100 ms"), b -> adjust(100, false))
                .bounds(c + 4, top + 148, 108, 20).build());

        testAiButton = addRenderableWidget(Button.builder(Component.literal("KI-Verbindung testen"), b -> testAi())
                .bounds(c - 112, top + 176, 224, 20).build());
        profilesButton = addRenderableWidget(Button.builder(profileQueueText(), b -> {
            AutoresponseClient.clearPlayerProfiles();
            refresh();
        }).bounds(c - 112, top + 200, 224, 20).build());
        statusButton = addRenderableWidget(Button.builder(statusText(), b -> {})
                .bounds(c - 112, top + 224, 224, 20).build());
        startButton = addRenderableWidget(Button.builder(startText(), b -> {
            if (AutoresponseClient.assistantRunning()) {
                AutoresponseClient.stopAssistant();
            } else if (!AutoresponseClient.startAssistant()) {
                startButton.setMessage(Component.literal("Zuerst Server verbinden"));
            }
            refreshStatus();
        }).bounds(c - 112, top + 248, 224, 20).build());
        pollStatsButton = addRenderableWidget(Button.builder(pollStatsText(), b -> {})
                .bounds(c - 112, top + 272, 224, 20).build());
        pollTimeButton = addRenderableWidget(Button.builder(pollTimeText(), b -> {})
                .bounds(c - 112, top + 296, 224, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Schließen"), b -> onClose())
                .bounds(c - 112, top + 320, 224, 20).build());
        lastStatusRefresh = System.currentTimeMillis();
    }

    @Override
    public void tick() {
        super.tick();
        long now = System.currentTimeMillis();
        if (now - lastStatusRefresh >= 1_000L) {
            refreshStatus();
            lastStatusRefresh = now;
        }
    }

    private void testAi() {
        testAiButton.setMessage(Component.literal("KI wird getestet ..."));
        testAiButton.active = false;
        AutoresponseClient.testAiConnection().whenComplete((reply, error) -> Minecraft.getInstance().execute(() -> {
            if (testAiButton == null) return;
            testAiButton.active = true;
            testAiButton.setMessage(Component.literal(error == null
                    ? "KI erreichbar: " + reply
                    : "KI nicht erreichbar (Konsole prüfen)"));
        }));
    }

    private void adjust(long amount, boolean minimumValue) {
        AutoresponseConfig x = AutoresponseClient.config();
        long min = x.minimumDelayMillis(), max = x.maximumDelayMillis();
        if (minimumValue) {
            min = Math.max(0, Math.min(60_000, min + amount));
            max = Math.max(max, min);
        } else {
            max = Math.max(min, Math.min(120_000, max + amount));
        }
        apply(x.delayEnabled(), min, max, x.aiEnabled(), x.respondToEveryMessage(), x.reconnectEnabled());
        refresh();
    }

    private void apply(boolean delay, long min, long max, boolean ai, boolean all, boolean reconnect) {
        AutoresponseConfig x = AutoresponseClient.config();
        AutoresponseClient.updateConfig(new AutoresponseConfig(delay, min, max, ai, all, reconnect,
                x.aiEndpoint(), x.aiModel()));
    }

    private void refresh() {
        AutoresponseConfig x = AutoresponseClient.config();
        delayButton.setMessage(label("Schreibverzögerung", x.delayEnabled()));
        aiButton.setMessage(label("Lokale KI", x.aiEnabled()));
        allMessagesButton.setMessage(label("Auf jede Nachricht reagieren", x.respondToEveryMessage()));
        reconnectButton.setMessage(label("Wiederverbinden", x.reconnectEnabled()));
        minValue.setMessage(Component.literal(x.minimumDelayMillis() + " ms"));
        maxValue.setMessage(Component.literal(x.maximumDelayMillis() + " ms"));
        refreshStatus();
    }

    private void refreshStatus() {
        if (statusButton != null) statusButton.setMessage(statusText());
        if (profilesButton != null) profilesButton.setMessage(profileQueueText());
        if (pollStatsButton != null) pollStatsButton.setMessage(pollStatsText());
        if (pollTimeButton != null) pollTimeButton.setMessage(pollTimeText());
        if (startButton != null) startButton.setMessage(startText());
    }

    private static Component statusText() {
        String ai = AutoresponseClient.ollamaStatus();
        if (ai.startsWith("Ollama bereit")) ai = "bereit";
        else if (ai.contains("Modell")) ai = "Modell lädt";
        else if (ai.contains("gestartet") || ai.contains("vorbereitet")) ai = "startet";
        else if (ai.contains("nicht bereit")) ai = "Fehler";
        else ai = "wartet";
        DuelManager manager = AutoresponseClient.duelManager();
        String duel = manager == null ? "nicht bereit" : manager.status();
        return Component.literal("KI: " + ai + " · " + compact(duel, 25));
    }

    private static Component pollStatsText() {
        PollManager manager = AutoresponseClient.pollManager();
        if (manager == null) return Component.literal("Feedback: nicht bereit");
        int total = manager.totalVotes();
        int yes = total == 0 ? 0 : Math.round(manager.yesCount() * 100f / total);
        return Component.literal("Yes " + yes + "% (" + manager.yesCount() + ") · No "
                + (total == 0 ? 0 : 100 - yes) + "% (" + manager.noCount() + ")");
    }

    private static Component pollTimeText() {
        PollManager manager = AutoresponseClient.pollManager();
        return Component.literal("Letzte Antwort: " + (manager == null ? "—" : manager.lastVoteTime()));
    }

    private static Component startText() {
        return Component.literal(AutoresponseClient.assistantRunning() ? "KI STOPPEN" : "KI STARTEN");
    }

    private static Component profileQueueText() {
        return Component.literal("Profile: " + AutoresponseClient.playerProfileCount()
                + " · Queue: " + AutoresponseClient.pendingChatCount() + " · Löschen");
    }

    private static String compact(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }

    private static Component label(String name, boolean enabled) {
        return Component.literal(name + ": " + (enabled ? "AN" : "AUS"));
    }

    @Override public void onClose() { Minecraft.getInstance().gui.setScreen(parent); }
}
