package com.hardcoreduohud.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

public class WorldMarkerSavedData extends SavedData {

    private static final String DATA_NAME = "hardcoreduohud_world_marker";
    private final String worldInstanceId;

    private WorldMarkerSavedData(String worldInstanceId) {
        this.worldInstanceId = worldInstanceId;
    }

    public static WorldMarkerSavedData getOrCreate(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(
                WorldMarkerSavedData::load,
                () -> {
                    WorldMarkerSavedData created = new WorldMarkerSavedData(UUID.randomUUID().toString());
                    created.setDirty();
                    return created;
                },
                DATA_NAME
        );
    }

    private static WorldMarkerSavedData load(CompoundTag tag) {
        String id = tag.getString("worldInstanceId");
        if (id.isEmpty()) id = UUID.randomUUID().toString();
        return new WorldMarkerSavedData(id);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putString("worldInstanceId", this.worldInstanceId);
        return tag;
    }

    public String getWorldInstanceId() {
        return worldInstanceId;
    }
}
