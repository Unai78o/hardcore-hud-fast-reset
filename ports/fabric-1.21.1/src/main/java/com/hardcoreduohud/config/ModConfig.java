package com.hardcoreduohud.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.hardcoreduohud.HardcoreDuoHudMod;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ModConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String COMMON_FILE = "hardcoreduohud-common.json";
    private static final String CLIENT_FILE = "hardcoreduohud-client.json";

    public static Common COMMON = new Common();
    public static Client CLIENT = new Client();

    public enum HudAnchor {
        TOP_LEFT,
        TOP_RIGHT,
        BOTTOM_LEFT,
        BOTTOM_RIGHT
    }

    public enum DedicatedResetMode {
        FAST_INPLACE,
        RESTART_SERVER
    }

    public static class Common {
        public List<String> trackedBosses = new ArrayList<>(List.of(
                "minecraft:wither",
                "minecraft:warden",
                "minecraft:elder_guardian",
                "minecraft:ender_dragon"
        ));
        public List<String> extraBosses = new ArrayList<>(List.of(
                "twilightforest:naga",
                "twilightforest:lich",
                "twilightforest:minoshroom",
                "twilightforest:hydra",
                "twilightforest:knight_phantom",
                "twilightforest:ur_ghast",
                "twilightforest:alpha_yeti",
                "twilightforest:snow_queen",
                "aether:slider",
                "aether:valkyrie_queen",
                "aether:sun_spirit",
                "cataclysm:netherite_monstrosity",
                "cataclysm:ender_guardian",
                "cataclysm:ignis",
                "cataclysm:the_harbinger",
                "cataclysm:the_leviathan",
                "cataclysm:ancient_remnant",
                "cataclysm:maledictus",
                "deeperdarker:stalker",
                "bosses_of_mass_destruction:lich",
                "bosses_of_mass_destruction:obsidilith",
                "bosses_of_mass_destruction:gauntlet",
                "bosses_of_mass_destruction:void_blossom",
                "mowziesmobs:ferrous_wroughtnaut",
                "mowziesmobs:umvuthi",
                "mowziesmobs:frostmaw",
                "eternal_starlight:the_gatekeeper",
                "eternal_starlight:starlight_golem",
                "eternal_starlight:lunar_monstrosity"
        ));
        public boolean onlyShowInstalledExtraBosses = true;
        public boolean autoIncrementAttemptOnNewWorld = true;
        public boolean autoResetWorldOnDeath = true;
        public int resetCountdownSeconds = 5;
        public boolean deleteOldWorldOnReset = true;
        public DedicatedResetMode dedicatedResetMode = DedicatedResetMode.FAST_INPLACE;
        public int dedicatedResetExitCode = 1;
        public int autoOpenLanPort = 0;
        public boolean pauseTimerOnPlayerDeath = true;
        public boolean playThunderOnDeath = true;
        public boolean joinProtectionUntilMove = true;
        public boolean showHealthBelowNameAndTab = true;
        public boolean onlyTickTimerWhenPlayersOnline = true;
        public String timeLabel = "Tiempo";
        public String attemptsLabel = "Intentos";
        public int commandPermissionLevel = 0;
    }

    public static class Client {
        public boolean hudEnabled = true;
        public HudAnchor hudAnchor = HudAnchor.TOP_LEFT;
        public int hudOffsetX = 8;
        public int hudOffsetY = 8;
        public double hudScale = 0.85;
        public boolean autoScaleToWindow = true;
        public double timerTextScale = 1.35;
        public double triesTextScale = 1.25;
        public boolean compactStatStyle = true;
        public String triesPrefix = "TRY: ";
        public boolean showPlayerDeaths = false;
        public boolean clearMinimapOnReset = true;
        public boolean showDefeatedBorder = false;
    }

    public static Path getConfigDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    public static void loadCommon() {
        Path path = getConfigDir().resolve(COMMON_FILE);
        if (Files.exists(path)) {
            try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                Common loaded = GSON.fromJson(r, Common.class);
                if (loaded != null) {
                    if (loaded.trackedBosses == null) loaded.trackedBosses = new Common().trackedBosses;
                    if (loaded.extraBosses == null) loaded.extraBosses = new Common().extraBosses;
                    if (loaded.dedicatedResetMode == null) loaded.dedicatedResetMode = DedicatedResetMode.FAST_INPLACE;
                    if (loaded.timeLabel == null) loaded.timeLabel = "Tiempo";
                    if (loaded.attemptsLabel == null) loaded.attemptsLabel = "Intentos";
                    COMMON = loaded;
                }
            } catch (Exception e) {
                HardcoreDuoHudMod.LOGGER.error("Failed loading {}", path, e);
            }
        }
        saveCommon();
    }

    public static void saveCommon() {
        Path path = getConfigDir().resolve(COMMON_FILE);
        try {
            Files.createDirectories(path.getParent());
            try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(COMMON, w);
            }
        } catch (IOException e) {
            HardcoreDuoHudMod.LOGGER.error("Failed saving {}", path, e);
        }
    }

    public static void loadClient() {
        Path path = getConfigDir().resolve(CLIENT_FILE);
        if (Files.exists(path)) {
            try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                Client loaded = GSON.fromJson(r, Client.class);
                if (loaded != null) {
                    if (loaded.hudAnchor == null) loaded.hudAnchor = HudAnchor.TOP_LEFT;
                    if (loaded.triesPrefix == null) loaded.triesPrefix = "TRY: ";
                    CLIENT = loaded;
                }
            } catch (Exception e) {
                HardcoreDuoHudMod.LOGGER.error("Failed loading {}", path, e);
            }
        }
        saveClient();
    }

    public static void saveClient() {
        Path path = getConfigDir().resolve(CLIENT_FILE);
        try {
            Files.createDirectories(path.getParent());
            try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(CLIENT, w);
            }
        } catch (IOException e) {
            HardcoreDuoHudMod.LOGGER.error("Failed saving {}", path, e);
        }
    }
}
