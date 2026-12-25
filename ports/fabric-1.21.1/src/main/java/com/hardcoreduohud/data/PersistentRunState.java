package com.hardcoreduohud.data;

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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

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
    public Set<String> defeatedBosses = new LinkedHashSet<>();

    public static Path getStateFilePath() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    public static PersistentRunState load() {
        Path path = getStateFilePath();
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                PersistentRunState loaded = GSON.fromJson(reader, PersistentRunState.class);
                if (loaded != null) {
                    if (loaded.defeatedBosses == null) loaded.defeatedBosses = new LinkedHashSet<>();
                    if (loaded.attempts < 1) loaded.attempts = 1;
                    if (loaded.lastWorldId == null) loaded.lastWorldId = "";
                    if (loaded.players == null) loaded.players = new ArrayList<>();
                    if (loaded.players.size() > MAX_PLAYERS) {
                        loaded.players = new ArrayList<>(loaded.players.subList(0, MAX_PLAYERS));
                    }
                    return loaded;
                }
            } catch (Exception e) {
                HardcoreDuoHudMod.LOGGER.error("Failed to load {}, starting fresh", path, e);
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
