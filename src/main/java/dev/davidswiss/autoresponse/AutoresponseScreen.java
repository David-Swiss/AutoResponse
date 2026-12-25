package dev.davidswiss.autoresponse;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class AutoresponseScreen extends Screen {
    private final Screen parent;
    private Button toggleButton;
    private Button minimumValueButton;
    private Button maximumValueButton;

    public AutoresponseScreen(Screen parent) {
        super(Component.literal("Autoresponse"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int center = this.width / 2;
        int top = Math.max(42, this.height / 2 - 92);
        AutoresponseConfig config = AutoresponseClient.config();

        this.toggleButton = this.addRenderableWidget(Button.builder(toggleLabel(config), button -> {
            AutoresponseConfig current = AutoresponseClient.config();
            apply(!current.enabled(), current.minimumDelayMillis(), current.maximumDelayMillis());
            refreshLabels();
        }).bounds(center - 105, top, 210, 24).build());

        this.addRenderableWidget(Button.builder(Component.literal("Minimum -100 ms"), button -> adjustMinimum(-100))
                .bounds(center - 105, top + 34, 100, 22).build());
        this.minimumValueButton = this.addRenderableWidget(Button.builder(minimumLabel(config), button -> {})
                .bounds(center + 5, top + 34, 100, 22).build());

        this.addRenderableWidget(Button.builder(Component.literal("Maximum -100 ms"), button -> adjustMaximum(-100))
                .bounds(center - 105, top + 62, 100, 22).build());
        this.maximumValueButton = this.addRenderableWidget(Button.builder(maximumLabel(config), button -> {})
                .bounds(center + 5, top + 62, 100, 22).build());

        this.addRenderableWidget(Button.builder(Component.literal("Minimum +100 ms"), button -> adjustMinimum(100))
                .bounds(center - 105, top + 90, 100, 22).build());
        this.addRenderableWidget(Button.builder(Component.literal("Maximum +100 ms"), button -> adjustMaximum(100))
                .bounds(center + 5, top + 90, 100, 22).build());

        this.addRenderableWidget(Button.builder(Component.literal("Schließen"), button -> onClose())
                .bounds(center - 105, top + 126, 210, 24).build());
    }

    private void adjustMinimum(long amount) {
        AutoresponseConfig current = AutoresponseClient.config();
        long minimum = Math.max(0L, Math.min(60_000L, current.minimumDelayMillis() + amount));
        long maximum = Math.max(current.maximumDelayMillis(), minimum);
        apply(current.enabled(), minimum, maximum);
        refreshLabels();
    }

    private void adjustMaximum(long amount) {
        AutoresponseConfig current = AutoresponseClient.config();
        long maximum = Math.max(current.minimumDelayMillis(),
                Math.min(120_000L, current.maximumDelayMillis() + amount));
        apply(current.enabled(), current.minimumDelayMillis(), maximum);
        refreshLabels();
    }

    private void apply(boolean enabled, long minimum, long maximum) {
        AutoresponseClient.updateConfig(new AutoresponseConfig(enabled, minimum, maximum));
    }

    private void refreshLabels() {
        AutoresponseConfig config = AutoresponseClient.config();
        toggleButton.setMessage(toggleLabel(config));
        minimumValueButton.setMessage(minimumLabel(config));
        maximumValueButton.setMessage(maximumLabel(config));
    }

    private static Component toggleLabel(AutoresponseConfig config) {
        return Component.literal("Schreibverzögerung: " + (config.enabled() ? "AN" : "AUS"));
    }

    private static Component minimumLabel(AutoresponseConfig config) {
        return Component.literal(config.minimumDelayMillis() + " ms");
    }

    private static Component maximumLabel(AutoresponseConfig config) {
        return Component.literal(config.maximumDelayMillis() + " ms");
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }
}
