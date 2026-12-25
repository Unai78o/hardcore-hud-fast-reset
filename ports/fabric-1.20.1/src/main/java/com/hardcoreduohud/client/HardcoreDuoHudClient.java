package com.hardcoreduohud.client;

import com.hardcoreduohud.config.ModConfig;
import com.hardcoreduohud.network.HudNet;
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

        ClientPlayNetworking.registerGlobalReceiver(HudNet.HUD_SYNC_ID, (client, handler, buf, responseSender) -> {
            HudNet.HudSyncData data = HudNet.decodeHudSync(buf);
            client.execute(() -> ClientHudState.applySync(data));
        });
        ClientPlayNetworking.registerGlobalReceiver(HudNet.WORLD_RESET_ID, (client, handler, buf, responseSender) -> {
            HudNet.WorldResetData data = HudNet.decodeWorldReset(buf);
            client.execute(() -> ClientWorldResetHandler.onWorldResetReceived(data));
        });
        ClientPlayNetworking.registerGlobalReceiver(HudNet.FAST_RECONNECT_ID, (client, handler, buf, responseSender) -> {
            HudNet.FastReconnectData data = HudNet.decodeFastReconnect(buf);
            client.execute(() -> ClientWorldResetHandler.onFastReconnectReceived(data));
        });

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
        Util.getPlatform().openFile(ModConfig.getConfigDir().toFile());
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
