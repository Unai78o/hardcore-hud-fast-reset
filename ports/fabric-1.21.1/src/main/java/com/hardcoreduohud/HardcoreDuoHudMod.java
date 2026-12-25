package com.hardcoreduohud;

import com.hardcoreduohud.config.ModConfig;
import com.hardcoreduohud.network.FastReconnectPayload;
import com.hardcoreduohud.network.HudSyncPayload;
import com.hardcoreduohud.network.ToggleBossPayload;
import com.hardcoreduohud.network.WorldResetPayload;
import com.hardcoreduohud.server.HudCommands;
import com.hardcoreduohud.server.RunTracker;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HardcoreDuoHudMod implements ModInitializer {

    public static final String MOD_ID = "hardcoreduohud";
    public static final Logger LOGGER = LoggerFactory.getLogger("HardcoreHUD");

    @Override
    public void onInitialize() {
        ModConfig.loadCommon();

        PayloadTypeRegistry.playS2C().register(HudSyncPayload.TYPE, HudSyncPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(WorldResetPayload.TYPE, WorldResetPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(FastReconnectPayload.TYPE, FastReconnectPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(ToggleBossPayload.TYPE, ToggleBossPayload.STREAM_CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ToggleBossPayload.TYPE, (payload, context) ->
                context.server().execute(() -> RunTracker.handleToggleBoss(context.player(), payload)));

        ServerLifecycleEvents.SERVER_STARTED.register(RunTracker::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(RunTracker::onServerStopping);
        ServerLifecycleEvents.SERVER_STOPPED.register(RunTracker::onServerStopped);
        ServerTickEvents.END_SERVER_TICK.register(RunTracker::onServerTick);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                RunTracker.onPlayerLoggedIn(server, handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                RunTracker.onPlayerLoggedOut(handler.player));

        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                RunTracker.allowDamage(entity));
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) ->
                RunTracker.allowDeath(entity, source));
        ServerLivingEntityEvents.AFTER_DEATH.register(RunTracker::afterDeath);

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClientSide() && player instanceof ServerPlayer sp) {
                RunTracker.clearJoinProtection(sp);
            }
            return InteractionResult.PASS;
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                HudCommands.register(dispatcher));
    }
}
