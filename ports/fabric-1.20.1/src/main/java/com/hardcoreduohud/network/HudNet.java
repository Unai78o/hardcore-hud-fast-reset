package com.hardcoreduohud.network;

import com.hardcoreduohud.HardcoreDuoHudMod;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public final class HudNet {

    public static final ResourceLocation HUD_SYNC_ID = new ResourceLocation(HardcoreDuoHudMod.MOD_ID, "hud_sync");
    public static final ResourceLocation WORLD_RESET_ID = new ResourceLocation(HardcoreDuoHudMod.MOD_ID, "world_reset");
    public static final ResourceLocation FAST_RECONNECT_ID = new ResourceLocation(HardcoreDuoHudMod.MOD_ID, "fast_reconnect");
    public static final ResourceLocation TOGGLE_BOSS_ID = new ResourceLocation(HardcoreDuoHudMod.MOD_ID, "toggle_boss");

    public record PlayerEntry(String name, String uuid, int deaths, int bossesKilled, int mobsKilled, long timePlayedTicks, long bestRunTicks) {}
    public record BossEntry(String entityId, boolean defeated, float scaleOverride, float yOffsetOverride) {}

    public record HudSyncData(
            int attempts,
            long elapsedTicks,
            boolean timerRunning,
            List<PlayerEntry> players,
            String timeLabel,
            String attemptsLabel,
            List<BossEntry> hudBosses,
            List<BossEntry> extraBosses
    ) {}

    public record WorldResetData(String deadPlayerName, int nextAttemptNumber, boolean deleteOldWorld, int autoOpenLanPort) {}
    public record FastReconnectData(String deadPlayerName, int nextAttemptNumber, int reconnectDelaySeconds) {}
    public record ToggleBossData(String entityId, boolean defeated) {}

    private HudNet() {}

    public static FriendlyByteBuf encodeHudSync(HudSyncData data) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(data.attempts());
        buf.writeVarLong(data.elapsedTicks());
        buf.writeBoolean(data.timerRunning());

        buf.writeVarInt(data.players().size());
        for (PlayerEntry p : data.players()) {
            buf.writeUtf(p.name());
            buf.writeUtf(p.uuid());
            buf.writeVarInt(p.deaths());
            buf.writeVarInt(p.bossesKilled());
            buf.writeVarInt(p.mobsKilled());
            buf.writeVarLong(p.timePlayedTicks());
            buf.writeVarLong(p.bestRunTicks());
        }

        buf.writeUtf(data.timeLabel());
        buf.writeUtf(data.attemptsLabel());

        buf.writeVarInt(data.hudBosses().size());
        for (BossEntry b : data.hudBosses()) {
            buf.writeUtf(b.entityId());
            buf.writeBoolean(b.defeated());
            buf.writeFloat(b.scaleOverride());
            buf.writeFloat(b.yOffsetOverride());
        }

        buf.writeVarInt(data.extraBosses().size());
        for (BossEntry b : data.extraBosses()) {
            buf.writeUtf(b.entityId());
            buf.writeBoolean(b.defeated());
            buf.writeFloat(b.scaleOverride());
            buf.writeFloat(b.yOffsetOverride());
        }
        return buf;
    }

    public static HudSyncData decodeHudSync(FriendlyByteBuf buf) {
        int attempts = buf.readVarInt();
        long elapsedTicks = buf.readVarLong();
        boolean timerRunning = buf.readBoolean();

        int pCount = buf.readVarInt();
        List<PlayerEntry> players = new ArrayList<>(Math.max(0, pCount));
        for (int i = 0; i < pCount; i++) {
            players.add(new PlayerEntry(
                    buf.readUtf(), buf.readUtf(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarLong(), buf.readVarLong()
            ));
        }

        String timeLabel = buf.readUtf();
        String attemptsLabel = buf.readUtf();

        int hbCount = buf.readVarInt();
        List<BossEntry> hudBosses = new ArrayList<>(Math.max(0, hbCount));
        for (int i = 0; i < hbCount; i++) {
            hudBosses.add(new BossEntry(buf.readUtf(), buf.readBoolean(), buf.readFloat(), buf.readFloat()));
        }

        int ebCount = buf.readVarInt();
        List<BossEntry> extraBosses = new ArrayList<>(Math.max(0, ebCount));
        for (int i = 0; i < ebCount; i++) {
            extraBosses.add(new BossEntry(buf.readUtf(), buf.readBoolean(), buf.readFloat(), buf.readFloat()));
        }
        return new HudSyncData(attempts, elapsedTicks, timerRunning, players, timeLabel, attemptsLabel, hudBosses, extraBosses);
    }

    public static FriendlyByteBuf encodeWorldReset(WorldResetData d) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeUtf(d.deadPlayerName());
        buf.writeVarInt(d.nextAttemptNumber());
        buf.writeBoolean(d.deleteOldWorld());
        buf.writeVarInt(d.autoOpenLanPort());
        return buf;
    }

    public static WorldResetData decodeWorldReset(FriendlyByteBuf buf) {
        return new WorldResetData(buf.readUtf(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt());
    }

    public static FriendlyByteBuf encodeFastReconnect(FastReconnectData d) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeUtf(d.deadPlayerName());
        buf.writeVarInt(d.nextAttemptNumber());
        buf.writeVarInt(d.reconnectDelaySeconds());
        return buf;
    }

    public static FastReconnectData decodeFastReconnect(FriendlyByteBuf buf) {
        return new FastReconnectData(buf.readUtf(), buf.readVarInt(), buf.readVarInt());
    }

    public static FriendlyByteBuf encodeToggleBoss(ToggleBossData d) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeUtf(d.entityId());
        buf.writeBoolean(d.defeated());
        return buf;
    }

    public static ToggleBossData decodeToggleBoss(FriendlyByteBuf buf) {
        return new ToggleBossData(buf.readUtf(), buf.readBoolean());
    }
}
