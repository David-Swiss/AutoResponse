package dev.davidswiss.autoresponse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class AutoresponseScreen extends Screen {
    private static final int BUTTON_HEIGHT = 20;
    private static final int ROW_STEP = 24;
    private static final int VIEW_TOP = 38;
    private static final int VIEW_BOTTOM_MARGIN = 110;\n    private static final int MAX_VIEWPORT_HEIGHT = 360;

    private final Screen parent;
    private final List<Button> scrollButtons = new ArrayList<>();
    private Button delayButton, aiButton, allMessagesButton, reconnectButton, startButton;
    private Button minValue, maxValue, testAiButton, profilesButton, statusButton, pollStatsButton, pollTimeButton, pollAnswersButton, updaterButton;
    private long lastStatusRefresh;
    private int scrollOffset;
    private int maxScroll;

    public AutoresponseScreen(Screen parent) {
        super(Component.literal("AutoResponse"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        scrollButtons.clear();
        clearWidgets();
        int center = width / 2;
        int wideLeft = center - 112;
        int halfGap = 4;
        AutoresponseConfig cfg = AutoresponseClient.config();

        delayButton = addScrollButton(Button.builder(label("Schreibverzögerung", cfg.delayEnabled()), b -> {
            AutoresponseConfig x = AutoresponseClient.config();
            apply(!x.delayEnabled(), x.minimumDelayMillis(), x.maximumDelayMillis(), x.aiEnabled(),
                    x.respondToEveryMessage(), x.reconnectEnabled());
            refresh();
        }).bounds(wideLeft, 0, 224, BUTTON_HEIGHT).build());

        aiButton = addScrollButton(Button.builder(label("Lokale KI", cfg.aiEnabled()), b -> {
            AutoresponseConfig x = AutoresponseClient.config();
            apply(x.delayEnabled(), x.minimumDelayMillis(), x.maximumDelayMillis(), !x.aiEnabled(),
                    x.respondToEveryMessage(), x.reconnectEnabled());
            refresh();
        }).bounds(wideLeft, 0, 224, BUTTON_HEIGHT).build());

        allMessagesButton = addScrollButton(Button.builder(label("Auf jede Nachricht reagieren", cfg.respondToEveryMessage()), b -> {
            AutoresponseConfig x = AutoresponseClient.config();
            apply(x.delayEnabled(), x.minimumDelayMillis(), x.maximumDelayMillis(), x.aiEnabled(),
                    !x.respondToEveryMessage(), x.reconnectEnabled());
            refresh();
        }).bounds(wideLeft, 0, 224, BUTTON_HEIGHT).build());

        reconnectButton = addScrollButton(Button.builder(label("Wiederverbinden", cfg.reconnectEnabled()), b -> {
            AutoresponseConfig x = AutoresponseClient.config();
            apply(x.delayEnabled(), x.minimumDelayMillis(), x.maximumDelayMillis(), x.aiEnabled(),
                    x.respondToEveryMessage(), !x.reconnectEnabled());
            refresh();
        }).bounds(wideLeft, 0, 224, BUTTON_HEIGHT).build());

        addScrollButton(Button.builder(Component.literal("Minimum −100 ms"), b -> adjust(-100, true))
                .bounds(wideLeft, 0, 108, BUTTON_HEIGHT).build());
        minValue = addScrollButton(Button.builder(Component.literal(cfg.minimumDelayMillis() + " ms"), b -> {})
                .bounds(center + halfGap, 0, 108, BUTTON_HEIGHT).build());
        addScrollButton(Button.builder(Component.literal("Maximum −100 ms"), b -> adjust(-100, false))
                .bounds(wideLeft, 0, 108, BUTTON_HEIGHT).build());
        maxValue = addScrollButton(Button.builder(Component.literal(cfg.maximumDelayMillis() + " ms"), b -> {})
                .bounds(center + halfGap, 0, 108, BUTTON_HEIGHT).build());
        addScrollButton(Button.builder(Component.literal("Minimum +100 ms"), b -> adjust(100, true))
                .bounds(wideLeft, 0, 108, BUTTON_HEIGHT).build());
        addScrollButton(Button.builder(Component.literal("Maximum +100 ms"), b -> adjust(100, false))
                .bounds(center + halfGap, 0, 108, BUTTON_HEIGHT).build());

        testAiButton = addScrollButton(Button.builder(Component.literal("KI-Verbindung testen"), b -> testAi())
                .bounds(wideLeft, 0, 224, BUTTON_HEIGHT).build());
        profilesButton = addScrollButton(Button.builder(profileQueueText(), b -> {
            AutoresponseClient.clearPlayerProfiles();
            refreshStatus();
        }).bounds(wideLeft, 0, 224, BUTTON_HEIGHT).build());
        statusButton = addScrollButton(Button.builder(statusText(), b -> {})
                .bounds(wideLeft, 0, 224, BUTTON_HEIGHT).build());
        startButton = addScrollButton(Button.builder(startText(), b -> {
            if (AutoresponseClient.assistantRunning()) {
                AutoresponseClient.stopAssistant();
            } else if (!AutoresponseClient.startAssistant()) {
                startButton.setMessage(Component.literal("Zuerst Server verbinden"));
            }
            refreshStatus();
        }).bounds(wideLeft, 0, 224, BUTTON_HEIGHT).build());
        pollStatsButton = addScrollButton(Button.builder(pollStatsText(), b -> {
            PollManager polls = AutoresponseClient.pollManager();
            if (polls != null) b.setMessage(Component.literal(polls.statistics()));
        }).bounds(wideLeft, 0, 224, BUTTON_HEIGHT).build());
        pollTimeButton = addScrollButton(Button.builder(pollTimeText(), b -> {})
                .bounds(wideLeft, 0, 224, BUTTON_HEIGHT).build());
        pollAnswersButton = addScrollButton(Button.builder(pollAnswersText(), b -> {})
                .bounds(wideLeft, 0, 224, BUTTON_HEIGHT).build());
        updaterButton = addScrollButton(Button.builder(updaterText(), b -> AutoresponseClient.checkForUpdates())
                .bounds(wideLeft, 0, 224, BUTTON_HEIGHT).build());
        addScrollButton(Button.builder(Component.literal("Schließen"), b -> onClose())
                .bounds(wideLeft, 0, 224, BUTTON_HEIGHT).build());

        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));
        updateScrollLayout();
        lastStatusRefresh = System.currentTimeMillis();
    }

    private Button addScrollButton(Button button) {
        scrollButtons.add(button);
        return addRenderableWidget(button);
    }

    private int viewportBottom() {
        return VIEW_TOP + Math.max(0, Math.min(MAX_VIEWPORT_HEIGHT, height - VIEW_TOP - VIEW_BOTTOM_MARGIN));
    }

    private void updateScrollLayout() {
        int viewportHeight = Math.max(0, viewportBottom() - VIEW_TOP);
        int contentHeight = scrollButtons.size() * ROW_STEP - (ROW_STEP - BUTTON_HEIGHT);
        maxScroll = Math.max(0, contentHeight - viewportHeight);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        for (int i = 0; i < scrollButtons.size(); i++) {
            Button button = scrollButtons.get(i);
            int y = VIEW_TOP + i * ROW_STEP - scrollOffset;
            boolean fullyVisible = y >= VIEW_TOP && y + BUTTON_HEIGHT <= viewportBottom();
            button.setY(fullyVisible ? y : -100);
            button.active = fullyVisible;
            button.visible = fullyVisible;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (maxScroll > 0 && verticalAmount != 0
                && mouseX >= 0 && mouseX <= width
                && mouseY >= VIEW_TOP && mouseY <= viewportBottom()) {
            int direction = verticalAmount > 0 ? -1 : 1;
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset + direction * ROW_STEP * 2));
            updateScrollLayout();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (maxScroll > 0) {
            int trackX = width - 12;
            int trackTop = VIEW_TOP;
            int trackBottom = VIEW_TOP + Math.max(0, Math.min(MAX_VIEWPORT_HEIGHT, height - VIEW_TOP - VIEW_BOTTOM_MARGIN));
            int trackHeight = Math.max(1, trackBottom - trackTop);
            int thumbHeight = Math.max(18, trackHeight * trackHeight / (trackHeight + maxScroll));
            int thumbY = trackTop + (trackHeight - thumbHeight) * scrollOffset / maxScroll;
            graphics.fill(trackX, trackTop, trackX + 3, trackBottom, 0x80404040);
            graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbHeight, 0xFFE0E0E0);
        }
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
        if (pollAnswersButton != null) pollAnswersButton.setMessage(pollAnswersText());
        if (startButton != null) startButton.setMessage(startText());
        if (updaterButton != null) updaterButton.setMessage(updaterText());
    }

    private static Component statusText() {
        String ai = AutoresponseClient.ollamaStatus();
        if (ai.startsWith("Ollama bereit")) ai = "bereit";
        else if (ai.contains("Modell")) ai = "Modell lädt";
        else if (ai.contains("gestartet") || ai.contains("vorbereitet")) ai = "startet";
        else if (ai.contains("nicht bereit")) ai = "Fehler";
        else ai = "wartet";
        String chat = AutoresponseClient.chatAssistantStatus();
        if (chat.length() > 42) chat = chat.substring(0, 39) + "...";
        return Component.literal("Ollama: " + ai + " · " + chat);
    }

    private static Component pollStatsText() {
        PollManager manager = AutoresponseClient.pollManager();
        if (manager == null) return Component.literal("Feedback: nicht bereit");
        int total = manager.totalVotes();
        int yes = total == 0 ? 0 : Math.round(manager.yesCount() * 100f / total);
        return Component.literal("Yes " + yes + "% · No "
                + (total == 0 ? 0 : 100 - yes) + "% · " + total + " votes");
    }

    private static Component pollTimeText() {
        PollManager manager = AutoresponseClient.pollManager();
        return Component.literal(manager == null ? "Poll: unavailable"
                : manager.pollStatus() + " · Last: " + manager.lastVoteTime());
    }

    private static Component pollAnswersText() {
        PollManager manager = AutoresponseClient.pollManager();
        return Component.literal("Recent answers: " + (manager == null ? "—" : manager.recentVotesSummary()));
    }

    private static Component updaterText() {
        return Component.literal("Auto-updater: " + AutoresponseClient.updaterStatus());
    }

    private static Component startText() {
        return Component.literal(AutoresponseClient.assistantStarting() ? "KI STARTET ..." : AutoresponseClient.assistantRunning() ? "KI STOPPEN" : "KI STARTEN");
    }

    private static Component profileQueueText() {
        return Component.literal("Profile: " + AutoresponseClient.playerProfileCount()
                + " · Queue: " + AutoresponseClient.pendingChatCount() + " · Löschen");
    }

    private static Component label(String name, boolean enabled) {
        return Component.literal(name + ": " + (enabled ? "AN" : "AUS"));
    }

    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        updateScrollLayout();
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(parent);
    }
}
