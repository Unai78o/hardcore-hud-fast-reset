package com.hardcoreduohud;

import com.hardcoreduohud.client.ClientHudState;
import com.hardcoreduohud.config.ModConfig;
import com.hardcoreduohud.network.FastReconnectPayload;
import com.hardcoreduohud.network.HudSyncPayload;
import com.hardcoreduohud.network.ToggleBossPayload;
import com.hardcoreduohud.network.WorldResetPayload;
import com.hardcoreduohud.server.HudCommands;
import com.hardcoreduohud.server.RunTracker;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;

@Mod(HardcoreDuoHudMod.MOD_ID)
public class HardcoreDuoHudMod {

    public static final String MOD_ID = "hardcoreduohud";
    public static final Logger LOGGER = LogUtils.getLogger();

    public HardcoreDuoHudMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, ModConfig.COMMON_SPEC);
        modContainer.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, ModConfig.CLIENT_SPEC);

        modEventBus.addListener(this::registerPayloads);

        NeoForge.EVENT_BUS.register(new RunTracker());
        NeoForge.EVENT_BUS.register(new HudCommands());
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(
                HudSyncPayload.TYPE,
                HudSyncPayload.STREAM_CODEC,
                ClientHudState::handleSync
        );
        registrar.playToClient(
                WorldResetPayload.TYPE,
                WorldResetPayload.STREAM_CODEC,
                ClientHudState::handleWorldReset
        );
        registrar.playToClient(
                FastReconnectPayload.TYPE,
                FastReconnectPayload.STREAM_CODEC,
                ClientHudState::handleFastReconnect
        );
        registrar.playToServer(
                ToggleBossPayload.TYPE,
                ToggleBossPayload.STREAM_CODEC,
                RunTracker::handleToggleBoss
        );
    }
}
