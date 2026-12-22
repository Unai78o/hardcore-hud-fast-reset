package com.hardcoreduohud.network;

import com.hardcoreduohud.HardcoreDuoHudMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent by a dedicated server right before performing a fast in-place world regeneration,
 * instructing clients to disconnect cleanly and automatically reconnect after a short delay.
 */
public record FastReconnectPayload(
        String deadPlayerName,
        int nextAttemptNumber,
        int reconnectDelaySeconds
) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<FastReconnectPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HardcoreDuoHudMod.MOD_ID, "fast_reconnect"));

    public static final StreamCodec<ByteBuf, FastReconnectPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, FastReconnectPayload::deadPlayerName,
            ByteBufCodecs.VAR_INT, FastReconnectPayload::nextAttemptNumber,
            ByteBufCodecs.VAR_INT, FastReconnectPayload::reconnectDelaySeconds,
            FastReconnectPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
