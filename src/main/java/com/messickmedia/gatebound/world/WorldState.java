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
    /** Nearest village to spawn, where the first town is built. */
    public BlockPos village;
    public final java.util.List<BlockPos> towns = new java.util.ArrayList<>();
    /** slot -> Temple.HIDDEN / OPEN / DONE, for double dungeons only */
    public final Map<Integer, Integer> temples = new HashMap<>();
    /** slot -> game time when a cleared dungeon closes */
    public final Map<Integer, Long> closing = new HashMap<>();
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
        if (tag.contains("village")) s.village = BlockPos.of(tag.getLong("village"));
        for (long l : tag.getLongArray("towns")) s.towns.add(BlockPos.of(l));
        CompoundTag t = tag.getCompound("temples"), c = tag.getCompound("closing");
        for (String k : t.getAllKeys()) s.temples.put(Integer.parseInt(k), t.getInt(k));
        for (String k : c.getAllKeys()) s.closing.put(Integer.parseInt(k), c.getLong(k));
        s.nextSlot = tag.getInt("nextSlot");
        CompoundTag r = tag.getCompound("remaining");
        for (String k : r.getAllKeys()) s.remaining.put(Integer.parseInt(k), r.getInt(k));
        for (int i : tag.getIntArray("closed")) s.closed.add(i);
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (village != null) tag.putLong("village", village.asLong());
        tag.putLongArray("towns", towns.stream().mapToLong(BlockPos::asLong).toArray());
        CompoundTag t = new CompoundTag(), c = new CompoundTag();
        temples.forEach((k, v) -> t.putInt(Integer.toString(k), v));
        closing.forEach((k, v) -> c.putLong(Integer.toString(k), v));
        tag.put("temples", t);
        tag.put("closing", c);
        tag.putInt("nextSlot", nextSlot);
        CompoundTag r = new CompoundTag();
        remaining.forEach((k, v) -> r.putInt(Integer.toString(k), v));
        tag.put("remaining", r);
        tag.putIntArray("closed", closed.stream().mapToInt(Integer::intValue).toArray());
        return tag;
    }
}
