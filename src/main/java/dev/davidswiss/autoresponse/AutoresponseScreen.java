package dev.davidswiss.autoresponse;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class AutoresponseScreen extends Screen {
    private final Screen parent;
    private Button delayButton, aiButton, allMessagesButton, reconnectButton, requeueButton;
    private Button minValue, maxValue;

    public AutoresponseScreen(Screen parent) {
        super(Component.literal("Autoresponse"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int c = width / 2;
        int top = Math.max(22, height / 2 - 116);
        AutoresponseConfig cfg = AutoresponseClient.config();

        delayButton = addRenderableWidget(Button.builder(label("Schreibverzögerung", cfg.delayEnabled()), b -> {
            AutoresponseConfig x = AutoresponseClient.config();
            apply(!x.delayEnabled(), x.minimumDelayMillis(), x.maximumDelayMillis(), x.aiEnabled(),
                    x.respondToEveryMessage(), x.reconnectEnabled(), x.autoRequeue());
            refresh();
        }).bounds(c - 112, top, 224, 22).build());

        aiButton = addRenderableWidget(Button.builder(label("Lokale KI", cfg.aiEnabled()), b -> {
            AutoresponseConfig x = AutoresponseClient.config();
            apply(x.delayEnabled(), x.minimumDelayMillis(), x.maximumDelayMillis(), !x.aiEnabled(),
                    x.respondToEveryMessage(), x.reconnectEnabled(), x.autoRequeue());
            refresh();
        }).bounds(c - 112, top + 28, 224, 22).build());

        allMessagesButton = addRenderableWidget(Button.builder(label("Auf jede Nachricht reagieren", cfg.respondToEveryMessage()), b -> {
            AutoresponseConfig x = AutoresponseClient.config();
            apply(x.delayEnabled(), x.minimumDelayMillis(), x.maximumDelayMillis(), x.aiEnabled(),
                    !x.respondToEveryMessage(), x.reconnectEnabled(), x.autoRequeue());
            refresh();
        }).bounds(c - 112, top + 56, 224, 22).build());

        reconnectButton = addRenderableWidget(Button.builder(label("Wiederverbinden", cfg.reconnectEnabled()), b -> {
            AutoresponseConfig x = AutoresponseClient.config();
            apply(x.delayEnabled(), x.minimumDelayMillis(), x.maximumDelayMillis(), x.aiEnabled(),
                    x.respondToEveryMessage(), !x.reconnectEnabled(), x.autoRequeue());
            refresh();
        }).bounds(c - 112, top + 84, 224, 22).build());

        addRenderableWidget(Button.builder(Component.literal("Minimum −100 ms"), b -> adjust(-100, true))
                .bounds(c - 112, top + 114, 108, 20).build());
        minValue = addRenderableWidget(Button.builder(Component.literal(cfg.minimumDelayMillis() + " ms"), b -> {})
                .bounds(c + 4, top + 114, 108, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Maximum −100 ms"), b -> adjust(-100, false))
                .bounds(c - 112, top + 138, 108, 20).build());
        maxValue = addRenderableWidget(Button.builder(Component.literal(cfg.maximumDelayMillis() + " ms"), b -> {})
                .bounds(c + 4, top + 138, 108, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Minimum +100 ms"), b -> adjust(100, true))
                .bounds(c - 112, top + 162, 108, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Maximum +100 ms"), b -> adjust(100, false))
                .bounds(c + 4, top + 162, 108, 20).build());
        requeueButton = addRenderableWidget(Button.builder(label("Nach Duell neu einreihen", cfg.autoRequeue()), b -> {
            AutoresponseConfig x = AutoresponseClient.config();
            apply(x.delayEnabled(), x.minimumDelayMillis(), x.maximumDelayMillis(), x.aiEnabled(),
                    x.respondToEveryMessage(), x.reconnectEnabled(), !x.autoRequeue());
            refresh();
        }).bounds(c - 112, top + 190, 224, 22).build());

        addRenderableWidget(Button.builder(Component.literal("Schließen"), b -> onClose())
                .bounds(c - 112, top + 218, 224, 22).build());
    }

    private void adjust(long amount, boolean minimumValue) {
        AutoresponseConfig x = AutoresponseClient.config();
        long min = x.minimumDelayMillis(), max = x.maximumDelayMillis();
        if (minimumValue) { min = Math.max(0, Math.min(60_000, min + amount)); max = Math.max(max, min); }
        else { max = Math.max(min, Math.min(120_000, max + amount)); }
        apply(x.delayEnabled(), min, max, x.aiEnabled(), x.respondToEveryMessage(), x.reconnectEnabled());
        refresh();
    }

    private void apply(boolean delay, long min, long max, boolean ai, boolean all, boolean reconnect, boolean requeue) {
        AutoresponseConfig x = AutoresponseClient.config();
        AutoresponseClient.updateConfig(new AutoresponseConfig(delay, min, max, ai, all, reconnect, requeue,
                x.requeueCommand(), x.aiEndpoint(), x.aiModel()));
    }

    private void refresh() {
        AutoresponseConfig x = AutoresponseClient.config();
        delayButton.setMessage(label("Schreibverzögerung", x.delayEnabled()));
        aiButton.setMessage(label("Lokale KI", x.aiEnabled()));
        allMessagesButton.setMessage(label("Auf jede Nachricht reagieren", x.respondToEveryMessage()));
        reconnectButton.setMessage(label("Wiederverbinden", x.reconnectEnabled()));
        requeueButton.setMessage(label("Nach Duell neu einreihen", x.autoRequeue()));
        minValue.setMessage(Component.literal(x.minimumDelayMillis() + " ms"));
        maxValue.setMessage(Component.literal(x.maximumDelayMillis() + " ms"));
    }

    private static Component label(String name, boolean enabled) {
        return Component.literal(name + ": " + (enabled ? "AN" : "AUS"));
    }

    @Override public void onClose() { minecraft.setScreen(parent); }
}
