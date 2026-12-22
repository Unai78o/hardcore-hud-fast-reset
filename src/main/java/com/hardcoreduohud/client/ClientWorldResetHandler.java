package com.hardcoreduohud.client;

import com.hardcoreduohud.HardcoreDuoHudMod;
import com.hardcoreduohud.config.ModConfig;
import com.hardcoreduohud.network.FastReconnectPayload;
import com.hardcoreduohud.network.WorldResetPayload;
import net.minecraft.FileUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.WorldData;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

public final class ClientWorldResetHandler {

    private record PendingReset(
            int nextAttemptNumber,
            LevelSettings newSettings,
            WorldOptions newOptions,
            Path oldWorldDir,
            boolean deleteOldWorld,
            int autoOpenLanPort
    ) {}

    private static PendingReset pendingReset = null;
    private static int waitTicksAfterDisconnect = 0;
    private static int pendingAutoLanPort = 0;

    private static ServerData pendingReconnectServer = null;
    private static int reconnectCountdownTicks = 0;
    private static int reconnectAttemptNumber = 1;
    private static boolean pendingMapWipe = false;

    private ClientWorldResetHandler() {}

    public static void onFastReconnectReceived(FastReconnectPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        ServerData currentServer = mc.getCurrentServer();
        if (currentServer == null || mc.hasSingleplayerServer()) {
            return;
        }
        pendingReconnectServer = currentServer;
        reconnectCountdownTicks = Math.max(40, payload.reconnectDelaySeconds() * 20);
        reconnectAttemptNumber = payload.nextAttemptNumber();
        pendingMapWipe = ModConfig.CLIENT.clearMinimapOnReset.get();

        HardcoreDuoHudMod.LOGGER.info(
                "Server is regenerating world for Attempt #{}. Auto-reconnecting to {} in {}s...",
                payload.nextAttemptNumber(), currentServer.ip, payload.reconnectDelaySeconds()
        );

        if (mc.level != null) {
            mc.level.disconnect();
        }
        mc.disconnect(new GenericMessageScreen(
                Component.literal("¡" + payload.deadPlayerName() + " ha muerto! Generando Intento #" + payload.nextAttemptNumber() + "...")
        ));
    }

    public static void onWorldResetReceived(WorldResetPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.hasSingleplayerServer() || mc.getSingleplayerServer() == null) {
            // Remote player on a LAN/Essential/Dedicated server: the host/server handles the reset.
            return;
        }
        if (pendingReset != null) {
            return;
        }

        IntegratedServer server = mc.getSingleplayerServer();
        WorldData worldData = server.getWorldData();
        LevelSettings oldSettings = worldData.getLevelSettings();
        WorldOptions oldOptions = worldData.worldGenOptions();
        Path oldWorldDir = server.getWorldPath(LevelResource.ROOT).normalize();

        LevelSettings newSettings = new LevelSettings(
                "Hardcore Duo #" + payload.nextAttemptNumber(),
                oldSettings.gameType(),
                oldSettings.hardcore(),
                oldSettings.difficulty(),
                oldSettings.allowCommands(),
                oldSettings.gameRules().copy(),
                oldSettings.getDataConfiguration()
        );

        WorldOptions newOptions = new WorldOptions(
                WorldOptions.randomSeed(),
                oldOptions.generateStructures(),
                oldOptions.generateBonusChest()
        );

        pendingReset = new PendingReset(
                payload.nextAttemptNumber(),
                newSettings,
                newOptions,
                oldWorldDir,
                payload.deleteOldWorld(),
                payload.autoOpenLanPort()
        );
        waitTicksAfterDisconnect = 6;

        HardcoreDuoHudMod.LOGGER.info("Disconnecting integrated server to auto-create Attempt #{}", payload.nextAttemptNumber());
        if (mc.level != null) {
            mc.level.disconnect();
        }
        mc.disconnect(new GenericMessageScreen(
                Component.literal("Reiniciando mundo (Intento #" + payload.nextAttemptNumber() + ")...")
        ));
    }

    public static void onClientTick(Minecraft mc) {
        if (pendingReconnectServer != null) {
            if (mc.level != null) {
                return;
            }
            if (pendingMapWipe) {
                pendingMapWipe = false;
                wipeMultiplayerMapCaches(mc, pendingReconnectServer.ip);
            }
            if (reconnectCountdownTicks > 0) {
                reconnectCountdownTicks--;
                return;
            }
            ServerData serverData = pendingReconnectServer;
            pendingReconnectServer = null;
            HardcoreDuoHudMod.LOGGER.info("Auto-reconnecting to {} for Attempt #{}", serverData.ip, reconnectAttemptNumber);
            ConnectScreen.startConnecting(
                    new TitleScreen(),
                    mc,
                    ServerAddress.parseString(serverData.ip),
                    serverData,
                    false,
                    null
            );
            return;
        }

        if (pendingReset != null) {
            if (mc.getSingleplayerServer() != null || mc.level != null) {
                return;
            }
            if (waitTicksAfterDisconnect > 0) {
                waitTicksAfterDisconnect--;
                return;
            }

            PendingReset reset = pendingReset;
            pendingReset = null;

            if (reset.deleteOldWorld() && reset.oldWorldDir() != null) {
                deleteDirectorySafely(mc.getLevelSource().getBaseDir().normalize(), reset.oldWorldDir());
            }

            try {
                Path savesDir = mc.getLevelSource().getBaseDir();
                String folderName = FileUtil.findAvailableName(savesDir, "HardcoreDuo_" + reset.nextAttemptNumber(), "");
                if (reset.autoOpenLanPort() > 0) {
                    pendingAutoLanPort = reset.autoOpenLanPort();
                }
                HardcoreDuoHudMod.LOGGER.info("Creating fresh world '{}' for Attempt #{}", folderName, reset.nextAttemptNumber());
                mc.createWorldOpenFlows().createFreshLevel(
                        folderName,
                        reset.newSettings(),
                        reset.newOptions(),
                        WorldPresets::createNormalWorldDimensions,
                        new TitleScreen()
                );
            } catch (Exception e) {
                HardcoreDuoHudMod.LOGGER.error("Failed to create fresh world after Hardcore Duo death", e);
                mc.setScreen(new TitleScreen());
            }
            return;
        }

        if (pendingAutoLanPort > 0 && mc.hasSingleplayerServer() && mc.level != null) {
            IntegratedServer server = mc.getSingleplayerServer();
            if (server != null && !server.isPublished()) {
                int port = pendingAutoLanPort;
                pendingAutoLanPort = 0;
                boolean published = server.publishServer(GameType.SURVIVAL, false, port);
                if (published && mc.player != null) {
                    mc.player.displayClientMessage(
                            Component.literal("[Hardcore HUD] Mundo abierto en LAN automáticamente en el puerto " + port),
                            false
                    );
                }
            }
        }
    }

    private static void wipeMultiplayerMapCaches(Minecraft mc, String serverIp) {
        if (serverIp == null || serverIp.isBlank()) {
            return;
        }
        try {
            ServerAddress parsed = ServerAddress.parseString(serverIp);
            String host = parsed.getHost().toLowerCase();
            if (host.isBlank()) {
                return;
            }
            Path gameDir = mc.gameDirectory.toPath().toAbsolutePath().normalize();
            Path[] mapRoots = new Path[]{
                    gameDir.resolve("xaero").resolve("world-map"),
                    gameDir.resolve("xaero").resolve("minimap"),
                    gameDir.resolve("XaeroWorldMap"),
                    gameDir.resolve("XaeroWaypoints"),
                    gameDir.resolve("journeymap").resolve("data").resolve("mp")
            };

            for (Path root : mapRoots) {
                if (!Files.isDirectory(root)) continue;
                try (Stream<Path> children = Files.list(root)) {
                    children.forEach(entry -> {
                        String name = entry.getFileName().toString().toLowerCase();
                        if (name.contains(host)) {
                            deleteDirectorySafely(root, entry);
                        }
                    });
                } catch (IOException e) {
                    HardcoreDuoHudMod.LOGGER.warn("Could not scan map cache directory {}", root, e);
                }
            }
            HardcoreDuoHudMod.LOGGER.info("Cleared minimap/worldmap cache for server host '{}'.", host);
        } catch (Exception e) {
            HardcoreDuoHudMod.LOGGER.warn("Error clearing minimap/worldmap caches for {}", serverIp, e);
        }
    }

    private static void deleteDirectorySafely(Path allowedParentDir, Path targetDir) {
        try {
            Path normalizedTarget = targetDir.toAbsolutePath().normalize();
            Path normalizedParent = allowedParentDir.toAbsolutePath().normalize();
            if (!normalizedTarget.startsWith(normalizedParent) || normalizedTarget.equals(normalizedParent)) {
                HardcoreDuoHudMod.LOGGER.warn("Refusing to delete world directory outside saves folder: {}", normalizedTarget);
                return;
            }
            if (!Files.exists(normalizedTarget)) {
                return;
            }
            try (Stream<Path> walk = Files.walk(normalizedTarget)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException e) {
                        HardcoreDuoHudMod.LOGGER.warn("Could not delete {}", path, e);
                    }
                });
            }
            HardcoreDuoHudMod.LOGGER.info("Deleted previous attempt world folder: {}", normalizedTarget);
        } catch (Exception e) {
            HardcoreDuoHudMod.LOGGER.error("Error deleting old world directory {}", targetDir, e);
        }
    }
}
