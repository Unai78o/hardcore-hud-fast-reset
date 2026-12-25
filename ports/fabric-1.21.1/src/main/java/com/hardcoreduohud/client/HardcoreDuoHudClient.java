package com.hardcoreduohud.client;

import com.hardcoreduohud.config.ModConfig;
import com.hardcoreduohud.network.FastReconnectPayload;
import com.hardcoreduohud.network.HudSyncPayload;
import com.hardcoreduohud.network.WorldResetPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class HardcoreDuoHudClient implements ClientModInitializer {

    public static KeyMapping TOGGLE_HUD_KEY;
    public static KeyMapping CYCLE_ANCHOR_KEY;
    public static KeyMapping OPEN_CHECKLIST_KEY;

    @Override
    public void onInitializeClient() {
        ModConfig.loadClient();

        TOGGLE_HUD_KEY = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.hardcoreduohud.toggle_hud", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F9, "key.categories.hardcoreduohud"
        ));
        CYCLE_ANCHOR_KEY = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.hardcoreduohud.cycle_anchor", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F10, "key.categories.hardcoreduohud"
        ));
        OPEN_CHECKLIST_KEY = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.hardcoreduohud.open_checklist", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F8, "key.categories.hardcoreduohud"
        ));

        ClientPlayNetworking.registerGlobalReceiver(HudSyncPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientHudState.applySync(payload)));
        ClientPlayNetworking.registerGlobalReceiver(WorldResetPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientWorldResetHandler.onWorldResetReceived(payload)));
        ClientPlayNetworking.registerGlobalReceiver(FastReconnectPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientWorldResetHandler.onFastReconnectReceived(payload)));

        HudRenderCallback.EVENT.register(HardcoreDuoHudOverlay::render);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (TOGGLE_HUD_KEY.consumeClick()) toggleHudEnabled(mc);
            while (CYCLE_ANCHOR_KEY.consumeClick()) cycleHudAnchor(mc);
            while (OPEN_CHECKLIST_KEY.consumeClick()) {
                if (mc.screen == null && mc.level != null) {
                    mc.setScreen(new HardcoreBookScreen(null));
                }
            }
            ClientWorldResetHandler.onClientTick(mc);
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientHudState.reset();
            HardcoreDuoHudOverlay.clearCache();
        });
    }

    public static void openConfigScreen(Screen parent) {
        Util.getPlatform().openPath(ModConfig.getConfigDir());
    }

    public static void toggleHudEnabled(Minecraft mc) {
        ModConfig.CLIENT.hudEnabled = !ModConfig.CLIENT.hudEnabled;
        ModConfig.saveClient();
        if (mc.player != null) {
            mc.player.displayClientMessage(
                    Component.translatable(ModConfig.CLIENT.hudEnabled
                            ? "message.hardcoreduohud.hud_shown"
                            : "message.hardcoreduohud.hud_hidden"),
                    true
            );
        }
    }

    private static void cycleHudAnchor(Minecraft mc) {
        ModConfig.HudAnchor next = switch (ModConfig.CLIENT.hudAnchor) {
            case TOP_LEFT -> ModConfig.HudAnchor.TOP_RIGHT;
            case TOP_RIGHT -> ModConfig.HudAnchor.BOTTOM_RIGHT;
            case BOTTOM_RIGHT -> ModConfig.HudAnchor.BOTTOM_LEFT;
            case BOTTOM_LEFT -> ModConfig.HudAnchor.TOP_LEFT;
        };
        ModConfig.CLIENT.hudAnchor = next;
        ModConfig.saveClient();
        if (mc.player != null) {
            mc.player.displayClientMessage(
                    Component.translatable("message.hardcoreduohud.anchor_changed", next.name()),
                    true
            );
        }
    }
}
