package dev.davidswiss.autoresponse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerAddress;
import net.minecraft.client.multiplayer.ServerData;

public final class ReconnectManager {
    private ServerData lastServer;
    private long nextAttemptAt;
    private int attempts;
    private boolean waitingForDisconnectScreen;

    public void onDisconnect(Minecraft client) {
        if (client.getCurrentServer() != null) lastServer = client.getCurrentServer();
        if (lastServer == null) return;
        waitingForDisconnectScreen = true;
        nextAttemptAt = System.currentTimeMillis() + 5_000L;
        attempts = 0;
    }

    public void tick(Minecraft client, boolean enabled) {
        if (client.getConnection() != null) {
            if (client.getCurrentServer() != null) lastServer = client.getCurrentServer();
            waitingForDisconnectScreen = false;
            attempts = 0;
            return;
        }
        if (!enabled || !waitingForDisconnectScreen || lastServer == null || attempts >= 3) return;
        if (!(client.screen instanceof DisconnectedScreen) || System.currentTimeMillis() < nextAttemptAt) return;

        attempts++;
        waitingForDisconnectScreen = false;
        AutoresponseClient.LOGGER.info("Reconnect attempt " + attempts + "/3");
        ConnectScreen.startConnecting(client.screen, client, ServerAddress.parseString(lastServer.ip),
                lastServer, false, null);
    }
}
