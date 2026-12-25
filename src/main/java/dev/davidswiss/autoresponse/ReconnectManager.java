package dev.davidswiss.autoresponse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** Reconnects to the last server after an unexpected disconnect, with bounded retries. */
public final class ReconnectManager {
    private ServerData lastServer;
    private long nextAttemptAt;
    private int attempts;
    private boolean waitingForDisconnect;

    public void rememberServer(Minecraft client) {
        if (client.getCurrentServer() != null) lastServer = client.getCurrentServer();
    }

    public void onDisconnect(Minecraft client) {
        rememberServer(client);
        if (lastServer == null) return;
        waitingForDisconnect = true;
        attempts = 0;
        nextAttemptAt = System.currentTimeMillis() + 5_000L;
    }

    public void tick(Minecraft client, boolean enabled) {
        if (client.getConnection() != null) {
            rememberServer(client);
            waitingForDisconnect = false;
            attempts = 0;
            return;
        }
        if (!enabled || !waitingForDisconnect || lastServer == null || attempts >= 3
                || System.currentTimeMillis() < nextAttemptAt) return;

        attempts++;
        nextAttemptAt = System.currentTimeMillis() + 5_000L * attempts;
        AutoresponseClient.LOGGER.info("Reconnect-Versuch " + attempts + "/3");
        ConnectScreen.startConnecting(null, client, ServerAddress.parseString(lastServer.ip),
                lastServer, false, null);
    }
}
