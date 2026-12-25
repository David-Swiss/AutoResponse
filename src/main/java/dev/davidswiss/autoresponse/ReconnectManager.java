package dev.davidswiss.autoresponse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerAddress;
import net.minecraft.client.multiplayer.ServerData;

/** Reconnects to the last server with bounded retries and backoff. */
public final class ReconnectManager {
    private ServerData lastServer;
    private long nextAttemptAt;
    private int attempts;
    private boolean waitingForDisconnectScreen;

    public void rememberServer(Minecraft client) {
        if (client.getCurrentServer() != null) lastServer = client.getCurrentServer();
    }

    public void onDisconnect(Minecraft client) {
        rememberServer(client);
        if (lastServer == null) return;
        waitingForDisconnectScreen = true;
        attempts = 0;
        nextAttemptAt = System.currentTimeMillis() + 5_000L;
    }

    public void tick(Minecraft client, boolean enabled) {
        if (client.getConnection() != null) {
            rememberServer(client);
            waitingForDisconnectScreen = false;
            attempts = 0;
            return;
        }
        if (!enabled || !waitingForDisconnectScreen || lastServer == null || attempts >= 3) return;
        if (!(client.screen instanceof DisconnectedScreen) || System.currentTimeMillis() < nextAttemptAt) return;

        attempts++;
        nextAttemptAt = System.currentTimeMillis() + (5_000L * attempts);
        AutoresponseClient.LOGGER.info("Reconnect-Versuch " + attempts + "/3");
        ConnectScreen.startConnecting(client.screen, client, ServerAddress.parseString(lastServer.ip),
                lastServer, false, null);
    }
}
