package com.hardcoreduohud.client;

import com.hardcoreduohud.network.HudSyncPayload;

import java.util.List;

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

    private ClientHudState() {}

    public static void applySync(HudSyncPayload payload) {
        hasReceivedSync = true;
        attempts = payload.attempts();
        elapsedTicks = payload.elapsedTicks();
        timerRunning = payload.timerRunning();
        players = payload.players();
        timeLabel = payload.timeLabel();
        attemptsLabel = payload.attemptsLabel();
        hudBosses = payload.hudBosses();
        extraBosses = payload.extraBosses();
    }

    public static void reset() {
        hasReceivedSync = false;
        players = List.of();
        hudBosses = List.of();
        extraBosses = List.of();
    }

    public static boolean hasReceivedSync() { return hasReceivedSync; }
    public static int getAttempts() { return attempts; }
    public static long getElapsedTicks() { return elapsedTicks; }
    public static boolean isTimerRunning() { return timerRunning; }
    public static List<HudSyncPayload.PlayerEntry> getPlayers() { return players; }
    public static String getTimeLabel() { return timeLabel; }
    public static String getAttemptsLabel() { return attemptsLabel; }
    public static List<HudSyncPayload.BossEntry> getHudBosses() { return hudBosses; }
    public static List<HudSyncPayload.BossEntry> getExtraBosses() { return extraBosses; }
}
