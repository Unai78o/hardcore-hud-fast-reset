package com.hardcoreduohud.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.hardcoreduohud.HardcoreDuoHudMod;
import net.minecraftforge.fml.loading.FMLPaths;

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

public class PersistentRunState {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "hardcoreduohud_state.json";
    public static final int MAX_PLAYERS = 4;

    public static class PlayerSlot {
        public String name = "";
        public String uuid = "";
        public int deaths = 0;
        public int bossesKilled = 0;
        public int mobsKilled = 0;
        public long timePlayedTicks = 0L;
        public long bestRunTicks = 0L;

        public PlayerSlot() {}

        public PlayerSlot(String name, String uuid) {
            this.name = name;
            this.uuid = uuid;
        }
    }

    public int attempts = 1;
    public long elapsedTicks = 0L;
    public boolean timerRunning = true;
    public String lastWorldId = "";
    public List<PlayerSlot> players = new ArrayList<>();
    public Set<String> defeatedBosses = new LinkedHashSet<>();

    // Legacy v1.0.x migration fields
    public String player1Name = null;
    public String player1Uuid = null;
    public String player2Name = null;
    public String player2Uuid = null;

    public static Path getStateFilePath() {
        return FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
    }

    public static PersistentRunState load() {
        Path path = getStateFilePath();
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                PersistentRunState loaded = GSON.fromJson(reader, PersistentRunState.class);
                if (loaded != null) {
                    if (loaded.defeatedBosses == null) loaded.defeatedBosses = new LinkedHashSet<>();
                    if (loaded.players == null) loaded.players = new ArrayList<>();
                    if (loaded.players.isEmpty()) {
                        if (loaded.player1Name != null && !loaded.player1Name.isBlank()) {
                            loaded.players.add(new PlayerSlot(loaded.player1Name, loaded.player1Uuid == null ? "" : loaded.player1Uuid));
                        }
                        if (loaded.player2Name != null && !loaded.player2Name.isBlank()) {
                            loaded.players.add(new PlayerSlot(loaded.player2Name, loaded.player2Uuid == null ? "" : loaded.player2Uuid));
                        }
                    }
                    loaded.player1Name = null;
                    loaded.player1Uuid = null;
                    loaded.player2Name = null;
                    loaded.player2Uuid = null;
                    if (loaded.players.size() > MAX_PLAYERS) {
                        loaded.players = new ArrayList<>(loaded.players.subList(0, MAX_PLAYERS));
                    }
                    if (loaded.lastWorldId == null) loaded.lastWorldId = "";
                    if (loaded.attempts < 1) loaded.attempts = 1;
                    return loaded;
                }
            } catch (Exception e) {
                HardcoreDuoHudMod.LOGGER.error("Failed to load persistent state from {}", path, e);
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
            HardcoreDuoHudMod.LOGGER.error("Failed to save persistent state to {}", path, e);
        }
    }
}
