package com.hardcoreduohud.server;

import com.hardcoreduohud.HardcoreDuoHudMod;
import com.hardcoreduohud.config.ModConfig;
import com.hardcoreduohud.data.PersistentRunState;
import com.hardcoreduohud.data.WorldMarkerSavedData;
import com.hardcoreduohud.network.FastReconnectPayload;
import com.hardcoreduohud.network.HudSyncPayload;
import com.hardcoreduohud.network.ToggleBossPayload;
import com.hardcoreduohud.network.WorldResetPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public class RunTracker {

    private static PersistentRunState state = new PersistentRunState();
    private static int tickCounter = 0;

    private static boolean resetPending = false;
    private static int resetCountdownTicks = 0;
    private static String resetReasonPlayer = "";
    private static boolean pendingInPlaceExecution = false;
    private static int inPlaceDelayTicks = 0;
    private static Path pendingDedicatedWorldDelete = null;
    private static Path pendingDedicatedServerDir = null;
    private static boolean pendingDedicatedReset = false;

    private static final Map<UUID, Vec3> joinProtectedPlayers = new ConcurrentHashMap<>();

    public static PersistentRunState getState() {
        return state;
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        state = PersistentRunState.load();
        tickCounter = 0;
        resetPending = false;
        resetCountdownTicks = 0;
        resetReasonPlayer = "";
        pendingInPlaceExecution = false;
        inPlaceDelayTicks = 0;
        pendingDedicatedWorldDelete = null;
        pendingDedicatedServerDir = null;
        pendingDedicatedReset = false;
        joinProtectedPlayers.clear();

        ServerLevel overworld = server.overworld();
        if (overworld != null) {
            WorldMarkerSavedData marker = WorldMarkerSavedData.getOrCreate(overworld);
            String currentWorldId = marker.getWorldInstanceId();

            if (!currentWorldId.equals(state.lastWorldId)) {
                boolean hadPreviousWorld = state.lastWorldId != null && !state.lastWorldId.isEmpty();
                if (hadPreviousWorld && ModConfig.COMMON.autoIncrementAttemptOnNewWorld.get()) {
                    state.attempts += 1;
                    state.elapsedTicks = 0;
                    state.defeatedBosses.clear();
                    state.timerRunning = true;
                    HardcoreDuoHudMod.LOGGER.info(
                            "New world detected ({}). Auto-incremented Hardcore Duo attempt to #{}",
                            currentWorldId, state.attempts
                    );
                } else if (!hadPreviousWorld) {
                    if (state.attempts < 1) state.attempts = 1;
                    state.timerRunning = true;
                }
                state.lastWorldId = currentWorldId;
                state.save();
            }
        }

        setupHealthScoreboards(server);
    }

    public static void setupHealthScoreboards(MinecraftServer server) {
        if (server == null || !ModConfig.COMMON.showHealthBelowNameAndTab.get()) {
            return;
        }
        Scoreboard scoreboard = server.getScoreboard();

        Objective belowNameObj = scoreboard.getObjective("hdh_hp_name");
        if (belowNameObj == null) {
            belowNameObj = scoreboard.addObjective(
                    "hdh_hp_name",
                    ObjectiveCriteria.HEALTH,
                    Component.literal("\u2764").withStyle(ChatFormatting.RED),
                    ObjectiveCriteria.RenderType.INTEGER,
                    false,
                    null
            );
        }
        scoreboard.setDisplayObjective(DisplaySlot.BELOW_NAME, belowNameObj);

        Objective tabObj = scoreboard.getObjective("hdh_hp_tab");
        if (tabObj == null) {
            tabObj = scoreboard.addObjective(
                    "hdh_hp_tab",
                    ObjectiveCriteria.HEALTH,
                    Component.literal("HP"),
                    ObjectiveCriteria.RenderType.HEARTS,
                    false,
                    null
            );
        }
        scoreboard.setDisplayObjective(DisplaySlot.LIST, tabObj);
    }

    private static void syncPlayerHealthScore(MinecraftServer server, ServerPlayer player) {
        if (server == null || !ModConfig.COMMON.showHealthBelowNameAndTab.get()) {
            return;
        }
        try {
            Scoreboard scoreboard = server.getScoreboard();
            int hp = Math.max(0, Math.round(player.getHealth() + player.getAbsorptionAmount()));
            Objective belowNameObj = scoreboard.getObjective("hdh_hp_name");
            if (belowNameObj != null) {
                scoreboard.getOrCreatePlayerScore(player, belowNameObj, true).set(hp);
            }
            Objective tabObj = scoreboard.getObjective("hdh_hp_tab");
            if (tabObj != null) {
                scoreboard.getOrCreatePlayerScore(player, tabObj, true).set(hp);
            }
        } catch (Exception e) {
            HardcoreDuoHudMod.LOGGER.warn("Could not initialize health scoreboard score for {}", player.getScoreboardName(), e);
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        state.save();
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        if (pendingDedicatedReset) {
            Path worldToDelete = pendingDedicatedWorldDelete;
            Path serverDir = pendingDedicatedServerDir;
            pendingDedicatedWorldDelete = null;
            pendingDedicatedServerDir = null;
            pendingDedicatedReset = false;

            if (worldToDelete != null) {
                deleteDedicatedWorldDirectory(worldToDelete);
            }
            if (serverDir != null) {
                clearServerPropertiesSeed(serverDir.resolve("server.properties"));
            }
            int exitCode = ModConfig.COMMON.dedicatedResetExitCode.get();
            HardcoreDuoHudMod.LOGGER.info(
                    "Dedicated server world reset complete for Attempt #{}. Exiting with code {} to trigger panel auto-restart.",
                    state.attempts + 1, exitCode
            );
            if (exitCode != 0) {
                System.exit(exitCode);
            }
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }

        setupHealthScoreboards(server);
        syncPlayerHealthScore(server, player);

        if (ModConfig.COMMON.joinProtectionUntilMove.get() && !resetPending) {
            joinProtectedPlayers.put(player.getUUID(), player.position());
            player.setInvulnerable(true);
            player.displayClientMessage(
                    Component.translatable("message.hardcoreduohud.join_protection_active")
                            .withStyle(ChatFormatting.AQUA),
                    true
            );
        }

        boolean changed = assignPlayerSlotIfNeeded(player);
        if (changed) {
            state.save();
            broadcastState(server);
        } else {
            PacketDistributor.sendToPlayer(player, buildPayload());
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (joinProtectedPlayers.remove(player.getUUID()) != null) {
                player.setInvulnerable(false);
            }
        }
    }

    @SubscribeEvent
    public void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && joinProtectedPlayers.containsKey(player.getUUID())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onLivingChangeTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer player
                && joinProtectedPlayers.containsKey(player.getUUID())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onPlayerAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clearJoinProtection(player);
        }
    }

    private static void clearJoinProtection(ServerPlayer player) {
        if (joinProtectedPlayers.remove(player.getUUID()) != null) {
            player.setInvulnerable(false);
            player.displayClientMessage(
                    Component.translatable("message.hardcoreduohud.join_protection_ended")
                            .withStyle(ChatFormatting.GREEN),
                    true
            );
        }
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        boolean hasPlayers = !server.getPlayerList().getPlayers().isEmpty();

        if (pendingInPlaceExecution) {
            if (inPlaceDelayTicks > 0) {
                inPlaceDelayTicks--;
                return;
            }
            pendingInPlaceExecution = false;
            boolean ok = FastInPlaceWorldResetter.performInPlaceReset(server);
            if (!ok) {
                // Fallback safely to restart mode if an incompatible mod prevented hot-reloading levels
                triggerDedicatedRestartFallback(server);
            }
            return;
        }

        if (resetPending) {
            if (resetCountdownTicks > 0) {
                if (resetCountdownTicks % 20 == 0) {
                    int secLeft = resetCountdownTicks / 20;
                    Component countdownMsg = Component.literal("[Hardcore HUD] ")
                            .withStyle(ChatFormatting.RED)
                            .append(Component.literal("Reiniciando mundo en " + secLeft + "...")
                                    .withStyle(ChatFormatting.YELLOW));
                    server.getPlayerList().broadcastSystemMessage(countdownMsg, false);
                }
                resetCountdownTicks--;
            } else {
                resetPending = false;
                executeWorldReset(server, resetReasonPlayer);
            }
            return;
        }

        if (state.timerRunning && (hasPlayers || !ModConfig.COMMON.onlyTickTimerWhenPlayersOnline.get())) {
            state.elapsedTicks++;
            for (ServerPlayer online : server.getPlayerList().getPlayers()) {
                PersistentRunState.PlayerSlot slot = findPlayerSlot(online);
                if (slot != null) {
                    slot.timePlayedTicks++;
                    if (state.elapsedTicks > slot.bestRunTicks) {
                        slot.bestRunTicks = state.elapsedTicks;
                    }
                }
            }
        }

        tickCounter++;

        // Check join-protected players for movement (infinite protection until they move)
        if (!joinProtectedPlayers.isEmpty()) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                Vec3 joinPos = joinProtectedPlayers.get(player.getUUID());
                if (joinPos != null) {
                    if (player.position().distanceToSqr(joinPos) > 0.04) {
                        clearJoinProtection(player);
                    } else if (tickCounter % 20 == 0) {
                        player.setInvulnerable(true);
                        player.displayClientMessage(
                                Component.translatable("message.hardcoreduohud.join_protection_active")
                                        .withStyle(ChatFormatting.AQUA),
                                true
                        );
                    }
                }
            }
        }

        if (tickCounter % 20 == 0 && hasPlayers) {
            broadcastState(server);
        }
        if (tickCounter % 600 == 0) {
            state.save();
        }
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) {
            return;
        }
        MinecraftServer server = entity.getServer();
        if (server == null) {
            return;
        }

        if (entity instanceof ServerPlayer deadPlayer) {
            boolean firstDeathInAttempt = !resetPending;
            if (firstDeathInAttempt) {
                incrementPlayerDeaths(deadPlayer);
            }

            if (ModConfig.COMMON.pauseTimerOnPlayerDeath.get() && state.timerRunning) {
                state.timerRunning = false;
                state.save();
                broadcastState(server);
                HardcoreDuoHudMod.LOGGER.info("Paused Hardcore Duo timer after {} died.", deadPlayer.getScoreboardName());
            } else if (firstDeathInAttempt) {
                state.save();
                broadcastState(server);
            }

            if (firstDeathInAttempt && ModConfig.COMMON.playThunderOnDeath.get()) {
                playDeathThunderForAll(server);
            }

            if (ModConfig.COMMON.autoResetWorldOnDeath.get()) {
                // Cancel the red "You Died" screen and switch everyone into Spectator mode during the countdown
                event.setCanceled(true);
                deadPlayer.setHealth(deadPlayer.getMaxHealth());
                deadPlayer.clearFire();
                deadPlayer.removeAllEffects();
                joinProtectedPlayers.remove(deadPlayer.getUUID());
                deadPlayer.setInvulnerable(false);

                if (firstDeathInAttempt) {
                    Component deathCause = deadPlayer.getCombatTracker().getDeathMessage();
                    server.getPlayerList().broadcastSystemMessage(deathCause, false);
                }

                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    joinProtectedPlayers.remove(p.getUUID());
                    p.setInvulnerable(false);
                    p.setGameMode(GameType.SPECTATOR);
                    if (!p.getUUID().equals(deadPlayer.getUUID())) {
                        p.teleportTo(
                                deadPlayer.serverLevel(),
                                deadPlayer.getX(),
                                deadPlayer.getY() + 1.5,
                                deadPlayer.getZ(),
                                deadPlayer.getYRot(),
                                deadPlayer.getXRot()
                        );
                    }
                }

                scheduleWorldReset(server, deadPlayer.getGameProfile().getName());
            }
            return;
        }

        // Track mob & boss kills for the killer player
        ServerPlayer killer = null;
        if (event.getSource().getEntity() instanceof ServerPlayer sp) {
            killer = sp;
        } else if (entity.getKillCredit() instanceof ServerPlayer sp) {
            killer = sp;
        }
        if (killer != null) {
            PersistentRunState.PlayerSlot killerSlot = findPlayerSlot(killer);
            if (killerSlot != null) {
                killerSlot.mobsKilled++;
            }
        }

        ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (key == null) {
            return;
        }
        String entityId = key.toString().toLowerCase(Locale.ROOT);

        boolean tracked = false;
        for (ParsedBossConfig boss : getConfiguredHudBosses()) {
            if (boss.entityId().equals(entityId)) {
                tracked = true;
                break;
            }
        }
        if (!tracked) {
            for (ParsedBossConfig boss : getConfiguredExtraBosses()) {
                if (boss.entityId().equals(entityId)) {
                    tracked = true;
                    break;
                }
            }
        }

        if (tracked && state.defeatedBosses.add(entityId)) {
            if (killer != null) {
                PersistentRunState.PlayerSlot killerSlot = findPlayerSlot(killer);
                if (killerSlot != null) {
                    killerSlot.bossesKilled++;
                }
            }
            state.save();
            broadcastState(server);
            Component msg = Component.literal("[Hardcore HUD] ")
                    .withStyle(ChatFormatting.GOLD)
                    .append(Component.literal("¡Jefe derrotado: ")
                            .withStyle(ChatFormatting.GREEN))
                    .append(entity.getDisplayName().copy().withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal("!").withStyle(ChatFormatting.GREEN));
            server.getPlayerList().broadcastSystemMessage(msg, false);
        }
    }

    public static void handleToggleBoss(ToggleBossPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!player.hasPermissions(ModConfig.COMMON.commandPermissionLevel.get())) {
                return;
            }
            String id = payload.entityId().trim().toLowerCase(Locale.ROOT);
            if (id.isEmpty()) {
                return;
            }
            if (payload.defeated()) {
                state.defeatedBosses.add(id);
            } else {
                state.defeatedBosses.remove(id);
            }
            state.save();
            broadcastState(player.getServer());
        });
    }

    public static void scheduleWorldReset(MinecraftServer server, String deadPlayerName) {
        if (resetPending || pendingInPlaceExecution) {
            return;
        }
        resetPending = true;
        resetReasonPlayer = deadPlayerName;
        int seconds = ModConfig.COMMON.resetCountdownSeconds.get();
        resetCountdownTicks = Math.max(0, seconds * 20);

        state.timerRunning = false;
        state.save();
        broadcastState(server);

        Component title = Component.literal("¡" + deadPlayerName + " HA MUERTO!")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        Component subtitle = Component.literal("Reiniciando mundo para el Intento #" + (state.attempts + 1) + "...")
                .withStyle(ChatFormatting.YELLOW);

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(5, Math.max(40, resetCountdownTicks), 10));
            player.connection.send(new ClientboundSetTitleTextPacket(title));
            player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        }

        Component chatNotice = Component.literal("[Hardcore HUD] ")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                .append(Component.literal(deadPlayerName + " ha muerto. Reiniciando el mundo automáticamente...")
                        .withStyle(ChatFormatting.RED));
        server.getPlayerList().broadcastSystemMessage(chatNotice, false);
    }

    private static void executeWorldReset(MinecraftServer server, String deadPlayerName) {
        int nextAttempt = state.attempts + 1;
        state.save();

        if (server.isDedicatedServer()) {
            ModConfig.DedicatedResetMode mode = ModConfig.COMMON.dedicatedResetMode.get();

            if (mode == ModConfig.DedicatedResetMode.FAST_INPLACE) {
                // Tell clients with our mod to disconnect cleanly and auto-reconnect in 5 seconds
                PacketDistributor.sendToAllPlayers(new FastReconnectPayload(deadPlayerName, nextAttempt, 5));

                Component kickMsg = Component.literal("¡" + deadPlayerName + " ha muerto!\n")
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                        .append(Component.literal("Regenerando mundo para el Intento #" + nextAttempt + "...\nVuelve a entrar en unos segundos.")
                                .withStyle(ChatFormatting.YELLOW));

                List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
                for (ServerPlayer player : players) {
                    player.connection.disconnect(kickMsg);
                }

                // Wait 3 ticks so PlayerList finishes flushing & removing all players before wiping world files
                pendingInPlaceExecution = true;
                inPlaceDelayTicks = 3;
            } else {
                Component kickMsg = Component.literal("¡" + deadPlayerName + " ha muerto!\n")
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                        .append(Component.literal("Reiniciando mundo para el Intento #" + nextAttempt + "...\nVuelve a entrar en unos segundos.")
                                .withStyle(ChatFormatting.YELLOW));

                List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
                for (ServerPlayer player : players) {
                    player.connection.disconnect(kickMsg);
                }

                triggerDedicatedRestartFallback(server);
            }
        } else {
            WorldResetPayload payload = new WorldResetPayload(
                    deadPlayerName,
                    nextAttempt,
                    ModConfig.COMMON.deleteOldWorldOnReset.get(),
                    ModConfig.COMMON.autoOpenLanPort.get()
            );
            PacketDistributor.sendToAllPlayers(payload);
        }
    }

    private static void triggerDedicatedRestartFallback(MinecraftServer server) {
        pendingDedicatedReset = true;
        if (ModConfig.COMMON.deleteOldWorldOnReset.get()) {
            pendingDedicatedWorldDelete = server.getWorldPath(LevelResource.ROOT).normalize();
            pendingDedicatedServerDir = server.getServerDirectory().normalize();
        }
        HardcoreDuoHudMod.LOGGER.info("Stopping dedicated server to regenerate world for Attempt #{}", state.attempts + 1);
        server.halt(false);
    }

    private static void deleteDedicatedWorldDirectory(Path worldDir) {
        try {
            if (worldDir == null || !Files.exists(worldDir)) {
                return;
            }
            try (Stream<Path> walk = Files.walk(worldDir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException e) {
                        HardcoreDuoHudMod.LOGGER.warn("Could not delete {}", path, e);
                    }
                });
            }
            HardcoreDuoHudMod.LOGGER.info("Deleted dedicated server world directory: {}", worldDir);
        } catch (Exception e) {
            HardcoreDuoHudMod.LOGGER.error("Failed to delete dedicated server world directory {}", worldDir, e);
        }
    }

    private static void clearServerPropertiesSeed(Path serverPropertiesPath) {
        try {
            if (!Files.exists(serverPropertiesPath)) {
                return;
            }
            List<String> lines = Files.readAllLines(serverPropertiesPath, StandardCharsets.UTF_8);
            boolean modified = false;
            List<String> updated = new ArrayList<>(lines.size());
            for (String line : lines) {
                if (line.startsWith("level-seed=") && line.length() > "level-seed=".length()) {
                    updated.add("level-seed=");
                    modified = true;
                } else {
                    updated.add(line);
                }
            }
            if (modified) {
                Files.write(serverPropertiesPath, updated, StandardCharsets.UTF_8);
                HardcoreDuoHudMod.LOGGER.info("Cleared static level-seed in server.properties so the next attempt uses a random seed.");
            }
        } catch (Exception e) {
            HardcoreDuoHudMod.LOGGER.warn("Could not update server.properties seed", e);
        }
    }

    private static void playDeathThunderForAll(MinecraftServer server) {
        long seed = server.overworld() != null ? server.overworld().getRandom().nextLong() : 0L;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSoundPacket(
                    BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.LIGHTNING_BOLT_THUNDER),
                    SoundSource.WEATHER,
                    p.getX(), p.getY(), p.getZ(),
                    1.0f, 0.9f, seed
            ));
            p.connection.send(new ClientboundSoundPacket(
                    BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.LIGHTNING_BOLT_IMPACT),
                    SoundSource.WEATHER,
                    p.getX(), p.getY(), p.getZ(),
                    0.65f, 1.0f, seed
            ));
        }
    }

    private static PersistentRunState.PlayerSlot findPlayerSlot(ServerPlayer player) {
        String uuid = player.getUUID().toString();
        String name = player.getGameProfile().getName();
        for (PersistentRunState.PlayerSlot slot : state.players) {
            if (uuid.equals(slot.uuid) || name.equalsIgnoreCase(slot.name)) {
                return slot;
            }
        }
        return null;
    }

    private static void incrementPlayerDeaths(ServerPlayer player) {
        String uuid = player.getUUID().toString();
        String name = player.getGameProfile().getName();
        for (PersistentRunState.PlayerSlot slot : state.players) {
            if (uuid.equals(slot.uuid) || name.equalsIgnoreCase(slot.name)) {
                slot.deaths += 1;
                return;
            }
        }
        if (state.players.size() < PersistentRunState.MAX_PLAYERS) {
            PersistentRunState.PlayerSlot created = new PersistentRunState.PlayerSlot(name, uuid);
            created.deaths = 1;
            state.players.add(created);
        }
    }

    private static boolean assignPlayerSlotIfNeeded(ServerPlayer player) {
        String uuid = player.getUUID().toString();
        String name = player.getGameProfile().getName();

        for (PersistentRunState.PlayerSlot slot : state.players) {
            if (uuid.equals(slot.uuid)) {
                if (!name.equals(slot.name)) {
                    slot.name = name;
                    return true;
                }
                return false;
            }
        }
        if (state.players.size() < PersistentRunState.MAX_PLAYERS) {
            state.players.add(new PersistentRunState.PlayerSlot(name, uuid));
            return true;
        }
        return false;
    }

    public record ParsedBossConfig(String entityId, float scaleOverride, float yOffsetOverride) {}

    public static List<ParsedBossConfig> getConfiguredHudBosses() {
        return parseBossList(ModConfig.COMMON.trackedBosses.get(), false, 4);
    }

    public static List<ParsedBossConfig> getConfiguredExtraBosses() {
        boolean filterInstalled = ModConfig.COMMON.onlyShowInstalledExtraBosses.get();
        return parseBossList(ModConfig.COMMON.extraBosses.get(), filterInstalled, Integer.MAX_VALUE);
    }

    public static List<ParsedBossConfig> getAllConfiguredBosses() {
        List<ParsedBossConfig> all = new ArrayList<>(getConfiguredHudBosses());
        all.addAll(getConfiguredExtraBosses());
        return all;
    }

    private static List<ParsedBossConfig> parseBossList(List<? extends String> rawList, boolean onlyInstalled, int maxCount) {
        List<ParsedBossConfig> result = new ArrayList<>();
        for (String raw : rawList) {
            if (result.size() >= maxCount) break;
            if (raw == null || raw.isBlank()) continue;
            String[] parts = raw.trim().split("\\|");
            String id = parts[0].trim().toLowerCase(Locale.ROOT);
            if (id.isEmpty()) continue;

            if (onlyInstalled) {
                ResourceLocation rl = ResourceLocation.tryParse(id);
                if (rl == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) {
                    continue;
                }
            }

            float scale = 0f;
            float yOffset = 0f;
            if (parts.length >= 2) {
                try {
                    scale = Float.parseFloat(parts[1].trim());
                } catch (NumberFormatException ignored) {}
            }
            if (parts.length >= 3) {
                try {
                    yOffset = Float.parseFloat(parts[2].trim());
                } catch (NumberFormatException ignored) {}
            }
            result.add(new ParsedBossConfig(id, scale, yOffset));
        }
        return result;
    }

    public static HudSyncPayload buildPayload() {
        List<HudSyncPayload.PlayerEntry> playerEntries = new ArrayList<>();
        for (PersistentRunState.PlayerSlot slot : state.players) {
            playerEntries.add(new HudSyncPayload.PlayerEntry(
                    slot.name,
                    slot.uuid,
                    slot.deaths,
                    slot.bossesKilled,
                    slot.mobsKilled,
                    slot.timePlayedTicks,
                    slot.bestRunTicks
            ));
        }

        List<HudSyncPayload.BossEntry> hudBosses = new ArrayList<>();
        for (ParsedBossConfig cfg : getConfiguredHudBosses()) {
            boolean defeated = state.defeatedBosses.contains(cfg.entityId());
            hudBosses.add(new HudSyncPayload.BossEntry(cfg.entityId(), defeated, cfg.scaleOverride(), cfg.yOffsetOverride()));
        }

        List<HudSyncPayload.BossEntry> extraBosses = new ArrayList<>();
        for (ParsedBossConfig cfg : getConfiguredExtraBosses()) {
            boolean defeated = state.defeatedBosses.contains(cfg.entityId());
            extraBosses.add(new HudSyncPayload.BossEntry(cfg.entityId(), defeated, cfg.scaleOverride(), cfg.yOffsetOverride()));
        }

        return new HudSyncPayload(
                state.attempts,
                state.elapsedTicks,
                state.timerRunning,
                playerEntries,
                ModConfig.COMMON.timeLabel.get(),
                ModConfig.COMMON.attemptsLabel.get(),
                hudBosses,
                extraBosses
        );
    }

    public static void broadcastState(MinecraftServer server) {
        if (server == null) return;
        HudSyncPayload payload = buildPayload();
        PacketDistributor.sendToAllPlayers(payload);
    }
}
