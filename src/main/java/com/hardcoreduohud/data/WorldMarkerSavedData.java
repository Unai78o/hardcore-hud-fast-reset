package com.hardcoreduohud.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/**
 * Tiny SavedData stored inside the world folder solely to identify whether
 * a loaded world is an existing run being resumed or a brand-new world created after a reset.
 */
public class WorldMarkerSavedData extends SavedData {

    private static final String DATA_NAME = "hardcoreduohud_world_marker";
    private final String worldInstanceId;
    private final boolean newlyCreated;

    private WorldMarkerSavedData(String worldInstanceId, boolean newlyCreated) {
        this.worldInstanceId = worldInstanceId;
        this.newlyCreated = newlyCreated;
    }

    public static WorldMarkerSavedData getOrCreate(ServerLevel overworld) {
        SavedData.Factory<WorldMarkerSavedData> factory = new SavedData.Factory<>(
                () -> {
                    WorldMarkerSavedData created = new WorldMarkerSavedData(UUID.randomUUID().toString(), true);
                    created.setDirty();
                    return created;
                },
                WorldMarkerSavedData::load,
                null
        );
        return overworld.getDataStorage().computeIfAbsent(factory, DATA_NAME);
    }

    private static WorldMarkerSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        String id = tag.getString("worldInstanceId");
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
        }
        return new WorldMarkerSavedData(id, false);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putString("worldInstanceId", this.worldInstanceId);
        return tag;
    }

    public String getWorldInstanceId() {
        return worldInstanceId;
    }

    public boolean isNewlyCreated() {
        return newlyCreated;
    }
}
