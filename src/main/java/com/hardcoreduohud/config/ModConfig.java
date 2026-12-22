package com.hardcoreduohud.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public final class ModConfig {

    public static final ModConfigSpec COMMON_SPEC;
    public static final Common COMMON;

    public static final ModConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        ModConfigSpec.Builder commonBuilder = new ModConfigSpec.Builder();
        COMMON = new Common(commonBuilder);
        COMMON_SPEC = commonBuilder.build();

        ModConfigSpec.Builder clientBuilder = new ModConfigSpec.Builder();
        CLIENT = new Client(clientBuilder);
        CLIENT_SPEC = clientBuilder.build();
    }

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

    public static final class Common {
        public final ModConfigSpec.ConfigValue<List<? extends String>> trackedBosses;
        public final ModConfigSpec.ConfigValue<List<? extends String>> extraBosses;
        public final ModConfigSpec.BooleanValue onlyShowInstalledExtraBosses;
        public final ModConfigSpec.BooleanValue autoIncrementAttemptOnNewWorld;
        public final ModConfigSpec.BooleanValue autoResetWorldOnDeath;
        public final ModConfigSpec.IntValue resetCountdownSeconds;
        public final ModConfigSpec.BooleanValue deleteOldWorldOnReset;
        public final ModConfigSpec.EnumValue<DedicatedResetMode> dedicatedResetMode;
        public final ModConfigSpec.IntValue dedicatedResetExitCode;
        public final ModConfigSpec.IntValue autoOpenLanPort;
        public final ModConfigSpec.BooleanValue pauseTimerOnPlayerDeath;
        public final ModConfigSpec.BooleanValue playThunderOnDeath;
        public final ModConfigSpec.BooleanValue joinProtectionUntilMove;
        public final ModConfigSpec.BooleanValue showHealthBelowNameAndTab;
        public final ModConfigSpec.BooleanValue onlyTickTimerWhenPlayersOnline;
        public final ModConfigSpec.ConfigValue<String> timeLabel;
        public final ModConfigSpec.ConfigValue<String> attemptsLabel;
        public final ModConfigSpec.IntValue commandPermissionLevel;

        private Common(ModConfigSpec.Builder builder) {
            builder.comment("Hardcore Duo HUD - Server / Common Configuration").push("general");

            trackedBosses = builder
                    .comment(
                            "The 4 main boss entity IDs displayed in the bottom 3D slots of the HUD.",
                            "Default: the 4 classic vanilla bosses (Wither, Warden, Elder Guardian, Ender Dragon).",
                            "Optional rendering overrides can be appended as \"namespace:id|scale|yOffset\"."
                    )
                    .defineListAllowEmpty(
                            "trackedBosses",
                            List.of(
                                    "minecraft:wither",
                                    "minecraft:warden",
                                    "minecraft:elder_guardian",
                                    "minecraft:ender_dragon"
                            ),
                            () -> "minecraft:wither",
                            obj -> obj instanceof String s && !s.isBlank()
                    );

            extraBosses = builder
                    .comment(
                            "Additional modded / BetterMC boss entity IDs shown in the in-game Boss Checklist screen (press F8).",
                            "They auto-check when killed and can also be checked/unchecked manually from the checklist.",
                            "Pre-populated with popular BetterMC / NeoForge bosses; any boss not installed in your modpack is hidden automatically when onlyShowInstalledExtraBosses is true."
                    )
                    .defineListAllowEmpty(
                            "extraBosses",
                            List.of(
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
                            ),
                            () -> "twilightforest:naga",
                            obj -> obj instanceof String s && !s.isBlank()
                    );

            onlyShowInstalledExtraBosses = builder
                    .comment("If true, extraBosses entries whose mod/entity is not installed are hidden automatically.")
                    .define("onlyShowInstalledExtraBosses", true);

            autoIncrementAttemptOnNewWorld = builder
                    .comment("Automatically increment the Attempts counter and reset timer/bosses when a brand new world is loaded.")
                    .define("autoIncrementAttemptOnNewWorld", true);

            autoResetWorldOnDeath = builder
                    .comment("Automatically reset the world whenever ANY player dies.")
                    .define("autoResetWorldOnDeath", true);

            resetCountdownSeconds = builder
                    .comment("Seconds to wait after a player dies before triggering the automatic world reset (so everyone sees who died).")
                    .defineInRange("resetCountdownSeconds", 5, 0, 30);

            deleteOldWorldOnReset = builder
                    .comment("Delete the previous attempt's world folder when auto-resetting so disk space does not fill up.")
                    .define("deleteOldWorldOnReset", true);

            dedicatedResetMode = builder
                    .comment(
                            "Dedicated server reset mode when a player dies:",
                            "  FAST_INPLACE (Recommended) = Regenerates all dimensions with a new random seed in-place (~5 seconds, no server restart, auto-reconnects clients).",
                            "  RESTART_SERVER = Deletes world folder on shutdown and exits with dedicatedResetExitCode so panels like AMP/Pterodactyl restart the server."
                    )
                    .defineEnum("dedicatedResetMode", DedicatedResetMode.FAST_INPLACE);

            dedicatedResetExitCode = builder
                    .comment(
                            "Dedicated server only: JVM exit code used after deleting the old world on reset.",
                            "Default 1 triggers automatic restart in panels like CubeCoders AMP / Pterodactyl.",
                            "Set to 0 for a normal exit code (if your panel/script restarts on exit 0)."
                    )
                    .defineInRange("dedicatedResetExitCode", 1, 0, 255);

            autoOpenLanPort = builder
                    .comment("Singleplayer/LAN host only: if > 0 (e.g. 25565), automatically opens the newly generated world to LAN on this port after a reset. Set 0 to disable.")
                    .defineInRange("autoOpenLanPort", 0, 0, 65535);

            pauseTimerOnPlayerDeath = builder
                    .comment("Automatically pause the timer when any player dies.")
                    .define("pauseTimerOnPlayerDeath", true);

            playThunderOnDeath = builder
                    .comment("Play a dramatic thunder sound for all players whenever someone dies.")
                    .define("playThunderOnDeath", true);

            joinProtectionUntilMove = builder
                    .comment("Grant infinite spawn/join invulnerability (and prevent mob aggro) until the player moves or attacks.")
                    .define("joinProtectionUntilMove", true);

            showHealthBelowNameAndTab = builder
                    .comment("Automatically show player health below nameplates (20 ❤) and hearts in the Tab player list.")
                    .define("showHealthBelowNameAndTab", true);

            onlyTickTimerWhenPlayersOnline = builder
                    .comment("Only advance the timer while at least one player is connected.")
                    .define("onlyTickTimerWhenPlayersOnline", true);

            timeLabel = builder
                    .comment("Header text for the timer box.")
                    .define("timeLabel", "Tiempo");

            attemptsLabel = builder
                    .comment("Header text for the attempts box.")
                    .define("attemptsLabel", "Intentos");

            commandPermissionLevel = builder
                    .comment("Permission level required to run /hardcorehud commands (0 = anyone, 2 = operators).")
                    .defineInRange("commandPermissionLevel", 0, 0, 4);

            builder.pop();
        }
    }

    public static final class Client {
        public final ModConfigSpec.BooleanValue hudEnabled;
        public final ModConfigSpec.EnumValue<HudAnchor> hudAnchor;
        public final ModConfigSpec.IntValue hudOffsetX;
        public final ModConfigSpec.IntValue hudOffsetY;
        public final ModConfigSpec.DoubleValue hudScale;
        public final ModConfigSpec.BooleanValue autoScaleToWindow;
        public final ModConfigSpec.DoubleValue timerTextScale;
        public final ModConfigSpec.DoubleValue triesTextScale;
        public final ModConfigSpec.BooleanValue compactStatStyle;
        public final ModConfigSpec.ConfigValue<String> triesPrefix;
        public final ModConfigSpec.BooleanValue showPlayerDeaths;
        public final ModConfigSpec.BooleanValue clearMinimapOnReset;
        public final ModConfigSpec.BooleanValue showDefeatedBorder;

        private Client(ModConfigSpec.Builder builder) {
            builder.comment("Hardcore Duo HUD - Client Display Configuration").push("hud");

            hudEnabled = builder
                    .comment("Show or hide the Hardcore Duo HUD (can also be toggled in-game with F9).")
                    .define("hudEnabled", true);

            hudAnchor = builder
                    .comment("Screen corner anchor for the HUD.")
                    .defineEnum("hudAnchor", HudAnchor.TOP_LEFT);

            hudOffsetX = builder
                    .comment("Horizontal pixel margin from the anchored screen edge.")
                    .defineInRange("hudOffsetX", 8, 0, 2000);

            hudOffsetY = builder
                    .comment("Vertical pixel margin from the anchored screen edge.")
                    .defineInRange("hudOffsetY", 8, 0, 2000);

            hudScale = builder
                    .comment("Overall scale multiplier for the HUD panel.")
                    .defineInRange("hudScale", 0.85, 0.3, 3.0);

            autoScaleToWindow = builder
                    .comment("Automatically scales down the HUD on smaller windows so it never takes over the screen or overlaps the hotbar.")
                    .define("autoScaleToWindow", true);

            timerTextScale = builder
                    .comment("Font scale multiplier for the timer text (e.g. 52:21).")
                    .defineInRange("timerTextScale", 1.35, 0.5, 2.5);

            triesTextScale = builder
                    .comment("Font scale multiplier for the tries/attempts text (e.g. TRY: 8).")
                    .defineInRange("triesTextScale", 1.25, 0.5, 2.5);

            compactStatStyle = builder
                    .comment("If true, renders single-line centered stats (52:21 and TRY: 8). If false, renders two-line stats with white headers above.")
                    .define("compactStatStyle", true);

            triesPrefix = builder
                    .comment("Prefix used before the attempt number in compact style (default: \"TRY: \").")
                    .define("triesPrefix", "TRY: ");

            showPlayerDeaths = builder
                    .comment("Display each player's total death count underneath their head in the HUD (false by default since full stats are shown in the F8 Book).")
                    .define("showPlayerDeaths", false);

            clearMinimapOnReset = builder
                    .comment("Automatically clear Xaero's WorldMap / Minimap and JourneyMap cached map data for the current server on world reset.")
                    .define("clearMinimapOnReset", true);

            showDefeatedBorder = builder
                    .comment("If true, draws a subtle green highlight inside defeated boss slots in addition to full color.")
                    .define("showDefeatedBorder", false);

            builder.pop();
        }
    }
}
