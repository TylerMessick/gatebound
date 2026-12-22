package com.messickmedia.gatebound.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Small block-placing helpers. */
final class Build {
    private Build() {}

    static void fill(ServerLevel level, BlockPos a, BlockPos b, BlockState state) {
        for (BlockPos p : BlockPos.betweenClosed(a, b)) level.setBlock(p, state, 2);
    }

    static void set(ServerLevel level, BlockPos p, BlockState state) {
        level.setBlock(p, state, 2);
    }

    static BlockState light(int strength) {
        return net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LightBlock.LEVEL, strength);
    }

    /** Stable per-position noise in 0..99. */
    static int noise(BlockPos p, int salt) {
        long h = p.asLong() * 0x9E3779B97F4A7C15L + salt * 0x2545F4914F6CDD1DL;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (int) Math.floorMod(h, 100L);
    }
}
