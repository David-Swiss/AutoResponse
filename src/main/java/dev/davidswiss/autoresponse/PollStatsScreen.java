package dev.davidswiss.autoresponse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Dedicated, readable feedback statistics view. */
public final class PollStatsScreen extends Screen {
    private final Screen parent;

    public PollStatsScreen(Screen parent) {
        super(Component.literal("Feedback-Statistik"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.literal("Zurück"), button ->
                Minecraft.getInstance().setScreenAndShow(parent))
                .bounds(width / 2 - 100, height - 42, 200, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        PollManager polls = AutoresponseClient.pollManager();
        int yes = polls == null ? 0 : polls.yesCount();
        int no = polls == null ? 0 : polls.noCount();
        int total = yes + no;
        int yesPercent = total == 0 ? 0 : Math.round(yes * 100f / total);
        int noPercent = total == 0 ? 0 : 100 - yesPercent;

        graphics.centeredText(font, title, width / 2, 42, 0xFFFFFFFF);
        graphics.centeredText(font, Component.literal("Gesamtstimmen: " + total), width / 2, 82, 0xFFFFFFFF);
        graphics.centeredText(font, Component.literal("Ja: " + yesPercent + "%  (" + yes + ")"), width / 2, 112, 0xFF55DD88);
        graphics.centeredText(font, Component.literal("Nein: " + noPercent + "%  (" + no + ")"), width / 2, 136, 0xFFFF7777);
        graphics.centeredText(font, Component.literal("Letzte Stimme: "
                + (polls == null || total == 0 ? "Noch keine Stimmen" : polls.lastVoteTime())),
                width / 2, 176, 0xFFCCCCCC);
        graphics.centeredText(font, Component.literal("Eine Stimme pro Spieler und Umfrage"),
                width / 2, 202, 0xFFAAAAAA);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreenAndShow(parent);
    }
}
