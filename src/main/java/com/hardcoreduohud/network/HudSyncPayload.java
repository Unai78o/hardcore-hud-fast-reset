package com.hardcoreduohud.network;

import com.hardcoreduohud.HardcoreDuoHudMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public record HudSyncPayload(
        int attempts,
        long elapsedTicks,
        boolean timerRunning,
        List<PlayerEntry> players,
        String timeLabel,
        String attemptsLabel,
        List<BossEntry> hudBosses,
        List<BossEntry> extraBosses
) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<HudSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HardcoreDuoHudMod.MOD_ID, "hud_sync"));

    public record PlayerEntry(
            String name,
            String uuid,
            int deaths,
            int bossesKilled,
            int mobsKilled,
            long timePlayedTicks,
            long bestRunTicks
    ) {
        public static final StreamCodec<ByteBuf, PlayerEntry> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public PlayerEntry decode(ByteBuf buf) {
                return new PlayerEntry(
                        ByteBufCodecs.STRING_UTF8.decode(buf),
                        ByteBufCodecs.STRING_UTF8.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_LONG.decode(buf),
                        ByteBufCodecs.VAR_LONG.decode(buf)
                );
            }

            @Override
            public void encode(ByteBuf buf, PlayerEntry p) {
                ByteBufCodecs.STRING_UTF8.encode(buf, p.name());
                ByteBufCodecs.STRING_UTF8.encode(buf, p.uuid());
                ByteBufCodecs.VAR_INT.encode(buf, p.deaths());
                ByteBufCodecs.VAR_INT.encode(buf, p.bossesKilled());
                ByteBufCodecs.VAR_INT.encode(buf, p.mobsKilled());
                ByteBufCodecs.VAR_LONG.encode(buf, p.timePlayedTicks());
                ByteBufCodecs.VAR_LONG.encode(buf, p.bestRunTicks());
            }
        };
    }

    public record BossEntry(String entityId, boolean defeated, float scaleOverride, float yOffsetOverride) {
        public static final StreamCodec<ByteBuf, BossEntry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, BossEntry::entityId,
                ByteBufCodecs.BOOL, BossEntry::defeated,
                ByteBufCodecs.FLOAT, BossEntry::scaleOverride,
                ByteBufCodecs.FLOAT, BossEntry::yOffsetOverride,
                BossEntry::new
        );
    }

    public static final StreamCodec<ByteBuf, HudSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public HudSyncPayload decode(ByteBuf buf) {
            int attempts = ByteBufCodecs.VAR_INT.decode(buf);
            long elapsedTicks = ByteBufCodecs.VAR_LONG.decode(buf);
            boolean timerRunning = ByteBufCodecs.BOOL.decode(buf);

            int playerCount = ByteBufCodecs.VAR_INT.decode(buf);
            List<PlayerEntry> players = new ArrayList<>(Math.max(0, playerCount));
            for (int i = 0; i < playerCount; i++) {
                players.add(PlayerEntry.STREAM_CODEC.decode(buf));
            }

            String timeLabel = ByteBufCodecs.STRING_UTF8.decode(buf);
            String attemptsLabel = ByteBufCodecs.STRING_UTF8.decode(buf);

            int hudBossCount = ByteBufCodecs.VAR_INT.decode(buf);
            List<BossEntry> hudBosses = new ArrayList<>(Math.max(0, hudBossCount));
            for (int i = 0; i < hudBossCount; i++) {
                hudBosses.add(BossEntry.STREAM_CODEC.decode(buf));
            }

            int extraBossCount = ByteBufCodecs.VAR_INT.decode(buf);
            List<BossEntry> extraBosses = new ArrayList<>(Math.max(0, extraBossCount));
            for (int i = 0; i < extraBossCount; i++) {
                extraBosses.add(BossEntry.STREAM_CODEC.decode(buf));
            }

            return new HudSyncPayload(attempts, elapsedTicks, timerRunning, players, timeLabel, attemptsLabel, hudBosses, extraBosses);
        }

        @Override
        public void encode(ByteBuf buf, HudSyncPayload payload) {
            ByteBufCodecs.VAR_INT.encode(buf, payload.attempts());
            ByteBufCodecs.VAR_LONG.encode(buf, payload.elapsedTicks());
            ByteBufCodecs.BOOL.encode(buf, payload.timerRunning());

            ByteBufCodecs.VAR_INT.encode(buf, payload.players().size());
            for (PlayerEntry p : payload.players()) {
                PlayerEntry.STREAM_CODEC.encode(buf, p);
            }

            ByteBufCodecs.STRING_UTF8.encode(buf, payload.timeLabel());
            ByteBufCodecs.STRING_UTF8.encode(buf, payload.attemptsLabel());

            ByteBufCodecs.VAR_INT.encode(buf, payload.hudBosses().size());
            for (BossEntry boss : payload.hudBosses()) {
                BossEntry.STREAM_CODEC.encode(buf, boss);
            }

            ByteBufCodecs.VAR_INT.encode(buf, payload.extraBosses().size());
            for (BossEntry boss : payload.extraBosses()) {
                BossEntry.STREAM_CODEC.encode(buf, boss);
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
