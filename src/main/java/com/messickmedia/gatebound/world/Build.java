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

    /** Slowly changing noise in 0..1, about `size` blocks per blob. */
    static double blobs(BlockPos p, int salt, double size) {
        double x = p.getX() / size, y = p.getY() / size, z = p.getZ() / size;
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        double fx = x - ix, fy = y - iy, fz = z - iz;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        fz = fz * fz * (3 - 2 * fz);
        double sum = 0;
        for (int c = 0; c < 8; c++) {
            int dx = c & 1, dy = c >> 1 & 1, dz = c >> 2;
            double w = (dx == 1 ? fx : 1 - fx) * (dy == 1 ? fy : 1 - fy) * (dz == 1 ? fz : 1 - fz);
            sum += w * noise(new BlockPos(ix + dx, iy + dy, iz + dz), salt) / 99.0;
        }
        return sum;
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
