package com.hardcoreduohud.client;

import com.hardcoreduohud.HardcoreDuoHudMod;
import com.hardcoreduohud.config.ModConfig;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value = HardcoreDuoHudMod.MOD_ID, dist = Dist.CLIENT)
public class HardcoreDuoHudClient {

    public static final KeyMapping TOGGLE_HUD_KEY = new KeyMapping(
            "key.hardcoreduohud.toggle_hud",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F9,
            "key.categories.hardcoreduohud"
    );

    public static final KeyMapping CYCLE_ANCHOR_KEY = new KeyMapping(
            "key.hardcoreduohud.cycle_anchor",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F10,
            "key.categories.hardcoreduohud"
    );

    public static final KeyMapping OPEN_CHECKLIST_KEY = new KeyMapping(
            "key.hardcoreduohud.open_checklist",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F8,
            "key.categories.hardcoreduohud"
    );

    private static ModContainer clientModContainer;

    public HardcoreDuoHudClient(IEventBus modEventBus, ModContainer modContainer) {
        clientModContainer = modContainer;
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        ClientHudState.setWorldResetCallback(ClientWorldResetHandler::onWorldResetReceived);
        ClientHudState.setFastReconnectCallback(ClientWorldResetHandler::onFastReconnectReceived);
        modEventBus.addListener(this::onRegisterGuiLayers);
        modEventBus.addListener(this::onRegisterKeyMappings);
        NeoForge.EVENT_BUS.register(this);
    }

    public static void openConfigScreen(Screen parent) {
        if (clientModContainer != null) {
            Minecraft.getInstance().setScreen(new ConfigurationScreen(clientModContainer, parent));
        }
    }

    private void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(HardcoreDuoHudMod.MOD_ID, "duo_hud"),
                HardcoreDuoHudOverlay::render
        );
    }

    private void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_HUD_KEY);
        event.register(CYCLE_ANCHOR_KEY);
        event.register(OPEN_CHECKLIST_KEY);
    }

    @SubscribeEvent
    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (TOGGLE_HUD_KEY.consumeClick()) {
            toggleHudEnabled(mc);
        }
        while (CYCLE_ANCHOR_KEY.consumeClick()) {
            cycleHudAnchor(mc);
        }
        while (OPEN_CHECKLIST_KEY.consumeClick()) {
            if (mc.screen == null && mc.level != null) {
                mc.setScreen(new HardcoreBookScreen(null));
            }
        }
        ClientWorldResetHandler.onClientTick(mc);
    }

    public static void toggleHudEnabled(Minecraft mc) {
        boolean next = !ModConfig.CLIENT.hudEnabled.get();
        ModConfig.CLIENT.hudEnabled.set(next);
        ModConfig.CLIENT_SPEC.save();
        if (mc.player != null) {
            mc.player.displayClientMessage(
                    Component.translatable(next ? "message.hardcoreduohud.hud_shown" : "message.hardcoreduohud.hud_hidden"),
                    true
            );
        }
    }

    private static void cycleHudAnchor(Minecraft mc) {
        ModConfig.HudAnchor current = ModConfig.CLIENT.hudAnchor.get();
        ModConfig.HudAnchor next = switch (current) {
            case TOP_LEFT -> ModConfig.HudAnchor.TOP_RIGHT;
            case TOP_RIGHT -> ModConfig.HudAnchor.BOTTOM_RIGHT;
            case BOTTOM_RIGHT -> ModConfig.HudAnchor.BOTTOM_LEFT;
            case BOTTOM_LEFT -> ModConfig.HudAnchor.TOP_LEFT;
        };
        ModConfig.CLIENT.hudAnchor.set(next);
        ModConfig.CLIENT_SPEC.save();
        if (mc.player != null) {
            mc.player.displayClientMessage(
                    Component.translatable("message.hardcoreduohud.anchor_changed", next.name()),
                    true
            );
        }
    }

    @SubscribeEvent
    public void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientHudState.reset();
        HardcoreDuoHudOverlay.clearCache();
    }
}
