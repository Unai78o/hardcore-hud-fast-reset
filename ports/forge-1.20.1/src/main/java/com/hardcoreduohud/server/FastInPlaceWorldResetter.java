package com.hardcoreduohud.server;

import com.hardcoreduohud.HardcoreDuoHudMod;
import com.hardcoreduohud.data.PersistentRunState;
import com.hardcoreduohud.data.WorldMarkerSavedData;
import com.mojang.serialization.Lifecycle;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.level.storage.WorldData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.LevelEvent;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public final class FastInPlaceWorldResetter {

    private static final Set<String> PRESERVED_ENTRIES = Set.of(
            "session.lock",
            "datapacks",
            "serverconfig"
    );

    private FastInPlaceWorldResetter() {}

    public static boolean performInPlaceReset(MinecraftServer server) {
        long startMs = System.currentTimeMillis();
        try {
            HardcoreDuoHudMod.LOGGER.info("[Hardcore HUD] Starting fast in-place world regeneration...");

            WorldData oldWorldData = server.getWorldData();
            LevelSettings oldSettings = oldWorldData.getLevelSettings();
            WorldOptions oldOptions = oldWorldData.worldGenOptions();

            LevelSettings freshSettings = new LevelSettings(
                    oldSettings.levelName(),
                    oldSettings.gameType(),
                    oldSettings.hardcore(),
                    oldSettings.difficulty(),
                    oldSettings.allowCommands(),
                    oldSettings.gameRules().copy(),
                    oldSettings.getDataConfiguration()
            );

            long newSeed = WorldOptions.randomSeed();
            WorldOptions freshOptions = new WorldOptions(
                    newSeed,
                    oldOptions.generateStructures(),
                    oldOptions.generateBonusChest()
            );

            server.getPlayerList().advancements.clear();
            server.getPlayerList().stats.clear();

            List<ServerLevel> existingLevels = new ArrayList<>(server.levels.values());
            for (ServerLevel level : existingLevels) {
                try {
                    MinecraftForge.EVENT_BUS.post(new LevelEvent.Unload(level));
                    level.close();
                } catch (Exception e) {
                    HardcoreDuoHudMod.LOGGER.warn("Error closing level {} during fast reset", level.dimension().location(), e);
                }
            }
            server.levels.clear();

            Path worldRoot = server.getWorldPath(LevelResource.ROOT).normalize();
            wipeWorldContents(worldRoot);

            Files.createDirectories(worldRoot.resolve("playerdata"));
            Files.createDirectories(worldRoot.resolve("advancements"));
            Files.createDirectories(worldRoot.resolve("stats"));
            Files.createDirectories(worldRoot.resolve("data"));

            PrimaryLevelData freshWorldData = new PrimaryLevelData(
                    freshSettings,
                    freshOptions,
                    PrimaryLevelData.SpecialWorldProperty.NONE,
                    Lifecycle.stable()
            );
            server.worldData = freshWorldData;
            server.storageSource.saveDataTag(server.registryAccess(), freshWorldData);

            ChunkProgressListener progressListener = server.progressListenerFactory.create(11);
            server.createLevels(progressListener);
            server.prepareLevels(progressListener);

            PersistentRunState state = RunTracker.getState();
            state.attempts += 1;
            state.elapsedTicks = 0;
            state.defeatedBosses.clear();
            state.timerRunning = true;

            ServerLevel newOverworld = server.overworld();
            if (newOverworld != null) {
                WorldMarkerSavedData marker = WorldMarkerSavedData.getOrCreate(newOverworld);
                state.lastWorldId = marker.getWorldInstanceId();
            }
            state.save();

            RunTracker.setupHealthScoreboards(server);

            long elapsedMs = System.currentTimeMillis() - startMs;
            HardcoreDuoHudMod.LOGGER.info(
                    "[Hardcore HUD] Fast in-place world reset completed in {} ms! Attempt #{} ready (seed: {}).",
                    elapsedMs, state.attempts, newSeed
            );
            return true;
        } catch (Throwable t) {
            HardcoreDuoHudMod.LOGGER.error(
                    "[Hardcore HUD] Fast in-place world reset failed; falling back to server restart mode.", t
            );
            return false;
        }
    }

    private static void wipeWorldContents(Path worldRoot) throws IOException {
        if (!Files.exists(worldRoot)) return;
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(worldRoot)) {
            for (Path entry : entries) {
                if (PRESERVED_ENTRIES.contains(entry.getFileName().toString())) continue;
                deleteRecursive(entry);
            }
        }
    }

    private static void deleteRecursive(Path target) {
        if (!Files.exists(target)) return;
        try (Stream<Path> walk = Files.walk(target)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException e) {
                    HardcoreDuoHudMod.LOGGER.warn("Could not delete {} during fast reset", path, e);
                }
            });
        } catch (IOException e) {
            HardcoreDuoHudMod.LOGGER.warn("Failed walking {} during fast reset", target, e);
        }
    }
}
