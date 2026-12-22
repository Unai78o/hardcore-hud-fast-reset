package com.hardcoreduohud.network;

import com.hardcoreduohud.HardcoreDuoHudMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent from client -> server when a player checks/unchecks a boss in the in-game Boss Checklist UI.
 */
public record ToggleBossPayload(String entityId, boolean defeated) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ToggleBossPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HardcoreDuoHudMod.MOD_ID, "toggle_boss"));

    public static final StreamCodec<ByteBuf, ToggleBossPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ToggleBossPayload::entityId,
            ByteBufCodecs.BOOL, ToggleBossPayload::defeated,
            ToggleBossPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
