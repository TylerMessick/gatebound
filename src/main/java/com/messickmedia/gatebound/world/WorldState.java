package com.messickmedia.gatebound.world;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

public class WorldState extends SavedData {
    public UUID firstPlayer;
    public BlockPos shrine;
    public int nextSlot;
    /** slot -> creatures still alive outside the boss chamber */
    public final Map<Integer, Integer> remaining = new HashMap<>();

    /** Dungeons that are cleared or abandoned; their entrance gates vanish as soon as they load. */
    public final Set<Integer> closed = new HashSet<>();

    public static WorldState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(WorldState::new, WorldState::load), "gatebound");
    }

    private static WorldState load(CompoundTag tag, HolderLookup.Provider registries) {
        WorldState s = new WorldState();
        if (tag.hasUUID("first")) s.firstPlayer = tag.getUUID("first");
        if (tag.contains("shrine")) s.shrine = BlockPos.of(tag.getLong("shrine"));
        s.nextSlot = tag.getInt("nextSlot");
        CompoundTag r = tag.getCompound("remaining");
        for (String k : r.getAllKeys()) s.remaining.put(Integer.parseInt(k), r.getInt(k));
        for (int i : tag.getIntArray("closed")) s.closed.add(i);
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (firstPlayer != null) tag.putUUID("first", firstPlayer);
        if (shrine != null) tag.putLong("shrine", shrine.asLong());
        tag.putInt("nextSlot", nextSlot);
        CompoundTag r = new CompoundTag();
        remaining.forEach((k, v) -> r.putInt(Integer.toString(k), v));
        tag.put("remaining", r);
        tag.putIntArray("closed", closed.stream().mapToInt(Integer::intValue).toArray());
        return tag;
    }
}
