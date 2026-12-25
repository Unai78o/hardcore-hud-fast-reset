package com.hardcoreduohud.client;

import com.hardcoreduohud.config.ModConfig;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;

public final class HardcoreDuoHudClient {

    public static final KeyMapping OPEN_CHECKLIST_KEY = new KeyMapping(
            "key.hardcoreduohud.open_checklist",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F8,
            "key.categories.hardcoreduohud"
    );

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

    private HardcoreDuoHudClient() {}

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener(HardcoreDuoHudClient::onRegisterKeyMappings);
        modEventBus.addListener(HardcoreDuoHudClient::onRegisterGuiOverlays);

        ModLoadingContext.get().registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new HardcoreBookScreen(parent))
        );

        MinecraftForge.EVENT_BUS.addListener(HardcoreDuoHudClient::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(HardcoreDuoHudClient::onClientLogout);
    }

    private static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_CHECKLIST_KEY);
        event.register(TOGGLE_HUD_KEY);
        event.register(CYCLE_ANCHOR_KEY);
    }

    private static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("hardcore_duo_hud", (gui, guiGraphics, partialTick, screenWidth, screenHeight) ->
                HardcoreDuoHudOverlay.render(guiGraphics, partialTick));
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        ClientWorldResetHandler.onClientTick(mc);

        if (mc.player == null) return;

        while (OPEN_CHECKLIST_KEY.consumeClick()) {
            mc.setScreen(new HardcoreBookScreen(mc.screen));
        }

        while (TOGGLE_HUD_KEY.consumeClick()) {
            boolean next = !ModConfig.CLIENT.hudEnabled.get();
            ModConfig.CLIENT.hudEnabled.set(next);
            ModConfig.saveClient();
            mc.player.displayClientMessage(
                    Component.translatable(next ? "message.hardcoreduohud.hud_shown" : "message.hardcoreduohud.hud_hidden"),
                    true
            );
        }

        while (CYCLE_ANCHOR_KEY.consumeClick()) {
            ModConfig.HudAnchor current = ModConfig.CLIENT.hudAnchor.get();
            ModConfig.HudAnchor next = switch (current) {
                case TOP_LEFT -> ModConfig.HudAnchor.TOP_RIGHT;
                case TOP_RIGHT -> ModConfig.HudAnchor.BOTTOM_RIGHT;
                case BOTTOM_RIGHT -> ModConfig.HudAnchor.BOTTOM_LEFT;
                case BOTTOM_LEFT -> ModConfig.HudAnchor.TOP_LEFT;
            };
            ModConfig.CLIENT.hudAnchor.set(next);
            ModConfig.saveClient();
            mc.player.displayClientMessage(
                    Component.translatable("message.hardcoreduohud.anchor_changed", next.name()),
                    true
            );
        }
    }

    private static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientHudState.reset();
        HardcoreDuoHudOverlay.clearCache();
    }

    public static void openConfigScreen(Screen parent) {
        Path configDir = FMLPaths.CONFIGDIR.get();
        Path clientToml = configDir.resolve("hardcoreduohud-client.toml");
        if (Files.exists(clientToml)) {
            Util.getPlatform().openFile(clientToml.toFile());
        } else {
            Util.getPlatform().openFile(configDir.toFile());
        }
    }
}
