package com.hardcoreduohud.client;

import com.hardcoreduohud.network.HudNet;

import java.util.List;

public final class ClientHudState {

    private static boolean hasReceivedSync = false;
    private static int attempts = 1;
    private static long elapsedTicks = 0;
    private static boolean timerRunning = false;
    private static List<HudNet.PlayerEntry> players = List.of();
    private static String timeLabel = "Tiempo";
    private static String attemptsLabel = "Intentos";
    private static List<HudNet.BossEntry> hudBosses = List.of();
    private static List<HudNet.BossEntry> extraBosses = List.of();

    private ClientHudState() {}

    public static void applySync(HudNet.HudSyncData payload) {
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
    public static List<HudNet.PlayerEntry> getPlayers() { return players; }
    public static String getTimeLabel() { return timeLabel; }
    public static String getAttemptsLabel() { return attemptsLabel; }
    public static List<HudNet.BossEntry> getHudBosses() { return hudBosses; }
    public static List<HudNet.BossEntry> getExtraBosses() { return extraBosses; }
}
