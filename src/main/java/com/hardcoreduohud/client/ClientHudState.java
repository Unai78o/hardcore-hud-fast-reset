package com.hardcoreduohud.client;

import com.hardcoreduohud.network.FastReconnectPayload;
import com.hardcoreduohud.network.HudSyncPayload;
import com.hardcoreduohud.network.WorldResetPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.function.Consumer;

public final class ClientHudState {

    private static boolean hasReceivedSync = false;
    private static int attempts = 1;
    private static long elapsedTicks = 0;
    private static boolean timerRunning = false;
    private static List<HudSyncPayload.PlayerEntry> players = List.of();
    private static String timeLabel = "Tiempo";
    private static String attemptsLabel = "Intentos";
    private static List<HudSyncPayload.BossEntry> hudBosses = List.of();
    private static List<HudSyncPayload.BossEntry> extraBosses = List.of();
    private static boolean runtimeVisible = true;
    private static Consumer<WorldResetPayload> worldResetCallback = null;
    private static Consumer<FastReconnectPayload> fastReconnectCallback = null;

    private ClientHudState() {}

    public static void setWorldResetCallback(Consumer<WorldResetPayload> callback) {
        worldResetCallback = callback;
    }

    public static void setFastReconnectCallback(Consumer<FastReconnectPayload> callback) {
        fastReconnectCallback = callback;
    }

    public static void handleWorldReset(WorldResetPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (worldResetCallback != null) {
                worldResetCallback.accept(payload);
            }
        });
    }

    public static void handleFastReconnect(FastReconnectPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (fastReconnectCallback != null) {
                fastReconnectCallback.accept(payload);
            }
        });
    }

    public static void handleSync(HudSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            hasReceivedSync = true;
            attempts = payload.attempts();
            elapsedTicks = payload.elapsedTicks();
            timerRunning = payload.timerRunning();
            players = payload.players();
            timeLabel = payload.timeLabel();
            attemptsLabel = payload.attemptsLabel();
            hudBosses = payload.hudBosses();
            extraBosses = payload.extraBosses();
        });
    }

    public static void reset() {
        hasReceivedSync = false;
        players = List.of();
        hudBosses = List.of();
        extraBosses = List.of();
    }

    public static boolean hasReceivedSync() {
        return hasReceivedSync;
    }

    public static int getAttempts() {
        return attempts;
    }

    public static long getElapsedTicks() {
        return elapsedTicks;
    }

    public static boolean isTimerRunning() {
        return timerRunning;
    }

    public static List<HudSyncPayload.PlayerEntry> getPlayers() {
        return players;
    }

    public static String getTimeLabel() {
        return timeLabel;
    }

    public static String getAttemptsLabel() {
        return attemptsLabel;
    }

    public static List<HudSyncPayload.BossEntry> getHudBosses() {
        return hudBosses;
    }

    public static List<HudSyncPayload.BossEntry> getExtraBosses() {
        return extraBosses;
    }

    public static boolean isRuntimeVisible() {
        return runtimeVisible;
    }

    public static void toggleRuntimeVisible() {
        runtimeVisible = !runtimeVisible;
    }
}
