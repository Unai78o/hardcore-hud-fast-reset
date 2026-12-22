package com.hardcoreduohud.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.hardcoreduohud.HardcoreDuoHudMod;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Persistent run state stored OUTSIDE the world folder (in config/hardcoreduohud_state.json)
 * so that Attempts and tracked players (up to 4) survive automatic world resets.
 */
public class PersistentRunState {

    public static final int MAX_PLAYERS = 4;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "hardcoreduohud_state.json";

    public static class PlayerSlot {
        public String name = "";
        public String uuid = "";
        public int deaths = 0;
        public int bossesKilled = 0;
        public int mobsKilled = 0;
        public long timePlayedTicks = 0;
        public long bestRunTicks = 0;

        public PlayerSlot() {}

        public PlayerSlot(String name, String uuid) {
            this.name = name == null ? "" : name;
            this.uuid = uuid == null ? "" : uuid;
        }
    }

    public int attempts = 1;
    public long elapsedTicks = 0;
    public boolean timerRunning = true;
    public String lastWorldId = "";

    public List<PlayerSlot> players = new ArrayList<>();

    // Legacy fields kept for backward-compatible migration from older state files
    public String player1Name = "";
    public String player1Uuid = "";
    public String player2Name = "";
    public String player2Uuid = "";

    public Set<String> defeatedBosses = new LinkedHashSet<>();

    public static Path getStateFilePath() {
        return FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
    }

    public static PersistentRunState load() {
        Path path = getStateFilePath();
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                PersistentRunState loaded = GSON.fromJson(reader, PersistentRunState.class);
                if (loaded != null) {
                    if (loaded.defeatedBosses == null) {
                        loaded.defeatedBosses = new LinkedHashSet<>();
                    }
                    if (loaded.attempts < 1) {
                        loaded.attempts = 1;
                    }
                    if (loaded.lastWorldId == null) loaded.lastWorldId = "";
                    if (loaded.players == null) {
                        loaded.players = new ArrayList<>();
                    }
                    // Migrate legacy player1/player2 fields if players list is empty
                    if (loaded.players.isEmpty()) {
                        if ((loaded.player1Name != null && !loaded.player1Name.isBlank())
                                || (loaded.player1Uuid != null && !loaded.player1Uuid.isBlank())) {
                            loaded.players.add(new PlayerSlot(loaded.player1Name, loaded.player1Uuid));
                        }
                        if ((loaded.player2Name != null && !loaded.player2Name.isBlank())
                                || (loaded.player2Uuid != null && !loaded.player2Uuid.isBlank())) {
                            loaded.players.add(new PlayerSlot(loaded.player2Name, loaded.player2Uuid));
                        }
                    }
                    if (loaded.players.size() > MAX_PLAYERS) {
                        loaded.players = new ArrayList<>(loaded.players.subList(0, MAX_PLAYERS));
                    }
                    return loaded;
                }
            } catch (Exception e) {
                HardcoreDuoHudMod.LOGGER.error("Failed to load {}, starting with fresh state", path, e);
            }
        }
        return new PersistentRunState();
    }

    public void save() {
        Path path = getStateFilePath();
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(this, writer);
            }
        } catch (IOException e) {
            HardcoreDuoHudMod.LOGGER.error("Failed to save {}", path, e);
        }
    }
}
