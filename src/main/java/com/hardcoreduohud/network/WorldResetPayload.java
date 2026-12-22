package com.hardcoreduohud.network;

import com.hardcoreduohud.HardcoreDuoHudMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record WorldResetPayload(
        String deadPlayerName,
        int nextAttemptNumber,
        boolean deleteOldWorld,
        int autoOpenLanPort
) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<WorldResetPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HardcoreDuoHudMod.MOD_ID, "world_reset"));

    public static final StreamCodec<ByteBuf, WorldResetPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, WorldResetPayload::deadPlayerName,
            ByteBufCodecs.VAR_INT, WorldResetPayload::nextAttemptNumber,
            ByteBufCodecs.BOOL, WorldResetPayload::deleteOldWorld,
            ByteBufCodecs.VAR_INT, WorldResetPayload::autoOpenLanPort,
            WorldResetPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
