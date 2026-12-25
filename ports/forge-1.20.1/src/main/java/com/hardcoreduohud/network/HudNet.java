package com.hardcoreduohud.network;

import com.hardcoreduohud.HardcoreDuoHudMod;
import com.hardcoreduohud.client.ClientHudState;
import com.hardcoreduohud.client.ClientWorldResetHandler;
import com.hardcoreduohud.server.RunTracker;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public final class HudNet {

    private static final String PROTOCOL = "1.2";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(HardcoreDuoHudMod.MOD_ID, "main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals
    );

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

    public static void register() {
        int id = 0;

        CHANNEL.registerMessage(
                id++,
                HudSyncData.class,
                HudNet::encodeHudSync,
                HudNet::decodeHudSync,
                HudNet::handleHudSync,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );

        CHANNEL.registerMessage(
                id++,
                WorldResetData.class,
                HudNet::encodeWorldReset,
                HudNet::decodeWorldReset,
                HudNet::handleWorldReset,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );

        CHANNEL.registerMessage(
                id++,
                FastReconnectData.class,
                HudNet::encodeFastReconnect,
                HudNet::decodeFastReconnect,
                HudNet::handleFastReconnect,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );

        CHANNEL.registerMessage(
                id++,
                ToggleBossData.class,
                HudNet::encodeToggleBoss,
                HudNet::decodeToggleBoss,
                HudNet::handleToggleBoss,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
    }

    public static void sendToPlayer(ServerPlayer player, Object packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void sendToAllPlayers(Object packet) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), packet);
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    private static void encodeHudSync(HudSyncData data, FriendlyByteBuf buf) {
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
    }

    private static HudSyncData decodeHudSync(FriendlyByteBuf buf) {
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

    private static void handleHudSync(HudSyncData msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHudState.applySync(msg)));
        ctx.setPacketHandled(true);
    }

    private static void encodeWorldReset(WorldResetData d, FriendlyByteBuf buf) {
        buf.writeUtf(d.deadPlayerName());
        buf.writeVarInt(d.nextAttemptNumber());
        buf.writeBoolean(d.deleteOldWorld());
        buf.writeVarInt(d.autoOpenLanPort());
    }

    private static WorldResetData decodeWorldReset(FriendlyByteBuf buf) {
        return new WorldResetData(buf.readUtf(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt());
    }

    private static void handleWorldReset(WorldResetData msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientWorldResetHandler.onWorldResetReceived(msg)));
        ctx.setPacketHandled(true);
    }

    private static void encodeFastReconnect(FastReconnectData d, FriendlyByteBuf buf) {
        buf.writeUtf(d.deadPlayerName());
        buf.writeVarInt(d.nextAttemptNumber());
        buf.writeVarInt(d.reconnectDelaySeconds());
    }

    private static FastReconnectData decodeFastReconnect(FriendlyByteBuf buf) {
        return new FastReconnectData(buf.readUtf(), buf.readVarInt(), buf.readVarInt());
    }

    private static void handleFastReconnect(FastReconnectData msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientWorldResetHandler.onFastReconnectReceived(msg)));
        ctx.setPacketHandled(true);
    }

    private static void encodeToggleBoss(ToggleBossData d, FriendlyByteBuf buf) {
        buf.writeUtf(d.entityId());
        buf.writeBoolean(d.defeated());
    }

    private static ToggleBossData decodeToggleBoss(FriendlyByteBuf buf) {
        return new ToggleBossData(buf.readUtf(), buf.readBoolean());
    }

    private static void handleToggleBoss(ToggleBossData msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender != null) {
                RunTracker.handleToggleBoss(msg, sender);
            }
        });
        ctx.setPacketHandled(true);
    }
}
