package com.messickmedia.gatebound.world;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import com.messickmedia.gatebound.Combat;
import com.messickmedia.gatebound.Net;
import com.messickmedia.gatebound.Progress;
import com.messickmedia.gatebound.Reg;
import com.messickmedia.gatebound.Scheduler;
import com.messickmedia.gatebound.entity.Arbiter;
import com.messickmedia.gatebound.entity.GateEntity;

/**
 * The sealed shrine: a cracked outcrop near spawn, stairs down, and a stone god sitting in the dark behind an altar.
 * Walking up to the altar wakes it. Its palm strike nearly kills you and tears the first gate open: the awakening.
 */
public final class Shrine {
    private Shrine() {}

    private static final Map<UUID, Boolean> BUSY = new HashMap<>();
    public static final int DEPTH = 24, ALTAR_Z = 20;

    /** Places the shrine once per world, about 70 blocks from spawn. `shrine` stores the surface crack. */
    public static BlockPos ensure(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        if (state.shrine != null) return state.shrine;
        ServerLevel level = server.overworld();
        BlockPos spawn = level.getSharedSpawnPos();
        int x = spawn.getX() + 70, z = spawn.getZ(), y = spawn.getY();
        for (int tries = 0; tries < 24; tries++) { // look for dry land
            double a = level.random.nextDouble() * Math.PI * 2;
            double d = 60 + tries * 3;
            x = spawn.getX() + (int) (Math.cos(a) * d);
            z = spawn.getZ() + (int) (Math.sin(a) * d);
            level.getChunk(x >> 4, z >> 4);
            y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty()) break;
        }
        y = Math.max(level.getMinBuildHeight() + DEPTH + 4, Math.min(y, level.getMaxBuildHeight() - 16));
        BlockPos crack = new BlockPos(x, y, z);
        build(level, crack);
        state.shrine = crack;
        state.setDirty();
        return crack;
    }

    /** Where the altar is, relative to the surface crack. */
    public static BlockPos altar(BlockPos crack) {
        return crack.offset(0, -DEPTH, DEPTH + 1 + ALTAR_Z);
    }

    public static void build(ServerLevel level, BlockPos crack) {
        // outcrop with a crack two blocks wide
        for (BlockPos p : BlockPos.betweenClosed(crack.offset(-6, 0, -3), crack.offset(6, 7, 3))) {
            double dx = (p.getX() - crack.getX()) / 6.0, dy = (p.getY() - crack.getY()) / 7.0, dz = (p.getZ() - crack.getZ()) / 3.5;
            int n = Build.noise(p, 11);
            if (dx * dx + dy * dy + dz * dz + (n - 50) / 300.0 > 1) continue;
            boolean gap = (p.getX() == crack.getX() || p.getX() == crack.getX() + 1) && p.getY() < crack.getY() + 3 + (n % 2);
            Build.set(level, p, gap ? Blocks.AIR.defaultBlockState()
                    : (n < 45 ? Blocks.STONE : n < 70 ? Blocks.ANDESITE : n < 90 ? Blocks.COBBLESTONE : Blocks.MOSSY_COBBLESTONE)
                            .defaultBlockState());
        }
        Build.set(level, crack.offset(-1, 1, -3), Blocks.SOUL_LANTERN.defaultBlockState());
        Build.set(level, crack.offset(2, 1, -3), Blocks.SOUL_LANTERN.defaultBlockState());
        // stairs down, heading +Z
        for (int i = 0; i <= DEPTH; i++) {
            BlockPos s = crack.offset(0, -i - 1, i);
            Build.fill(level, s.offset(-1, 0, 0), s.offset(2, 5, 0), Blocks.DEEPSLATE_BRICKS.defaultBlockState());
            Build.fill(level, s.offset(0, 1, 0), s.offset(1, 4, 0), Blocks.AIR.defaultBlockState());
            Build.fill(level, s, s.offset(1, 0, 0), Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
            if (i % 5 == 2) Build.set(level, s.offset(0, 4, 0), Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        hall(level, crack.offset(0, -DEPTH - 1, DEPTH + 1));
    }

    /** A nave 18 blocks high. floor = the first floor block inside the door. */
    private static void hall(ServerLevel level, BlockPos floor) {
        BlockState tile = Blocks.DEEPSLATE_TILES.defaultBlockState(), brick = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(floor.offset(-14, 0, 0), floor.offset(15, 20, 44))) {
            int x = p.getX() - floor.getX(), y = p.getY() - floor.getY(), z = p.getZ() - floor.getZ();
            boolean shell = x == -14 || x == 15 || z == 0 || z == 44 || y == 0 || y >= 19;
            int n = Build.noise(p, 5);
            Build.set(level, p, !shell ? Blocks.AIR.defaultBlockState() : n < 12 ? Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState()
                    : y == 0 || n < 60 ? tile : brick);
        }
        Build.fill(level, floor.offset(0, 1, 0), floor.offset(1, 4, 0), Blocks.AIR.defaultBlockState());
        for (int z = 1; z < 28; z++) { // the approach, edged in gold
            Build.fill(level, floor.offset(-1, 0, z), floor.offset(2, 0, z), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            BlockState rim = (z % 3 == 0 ? Blocks.GILDED_BLACKSTONE : Blocks.CHISELED_POLISHED_BLACKSTONE).defaultBlockState();
            Build.set(level, floor.offset(-2, 0, z), rim);
            Build.set(level, floor.offset(3, 0, z), rim);
        }
        for (int z = 5; z <= 35; z += 6) {
            for (int s = -1; s <= 1; s += 2) {
                BlockPos c = floor.offset(s < 0 ? -11 : 11, 0, z);
                Build.fill(level, c.offset(0, 1, 0), c.offset(1, 18, 1), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                Build.fill(level, c.offset(-1, 1, -1), c.offset(2, 1, 2), Blocks.CHISELED_DEEPSLATE.defaultBlockState());
                Build.fill(level, c.offset(-1, 18, -1), c.offset(2, 18, 2), Blocks.CHISELED_DEEPSLATE.defaultBlockState());
                Build.fill(level, c.offset(0, 9, 0), c.offset(1, 9, 1), Blocks.GILDED_BLACKSTONE.defaultBlockState());
                BlockPos lamp = c.offset(s < 0 ? 2 : -1, 5, 0);
                Build.set(level, lamp, Blocks.CHISELED_DEEPSLATE.defaultBlockState());
                Build.set(level, lamp.above(), Blocks.SOUL_LANTERN.defaultBlockState());
            }
        }
        // stepped dais, altar and the god
        Build.fill(level, floor.offset(-8, 1, 30), floor.offset(9, 1, 43), Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        Build.fill(level, floor.offset(-8, 1, 30), floor.offset(9, 1, 30), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
        for (int x = -8; x <= 9; x += 17) Build.set(level, floor.offset(x, 2, 30), Blocks.SOUL_LANTERN.defaultBlockState());
        Build.fill(level, floor.offset(0, 1, ALTAR_Z), floor.offset(1, 1, ALTAR_Z), Blocks.CHISELED_DEEPSLATE.defaultBlockState());
        for (int x = -10; x <= 11; x += 7) { // even fill light; also keeps vanilla monsters from spawning here
            for (int z = 3; z <= 42; z += 6) {
                for (int y = 4; y <= 16; y += 6) {
                    BlockPos p = floor.offset(x, y, z);
                    if (level.getBlockState(p).isAir()) Build.set(level, p, Build.light(z > 24 ? 15 : 13));
                }
            }
        }
        BlockPos seat = floor.offset(0, 2, 37);
        for (BlockPos p : BlockPos.betweenClosed(seat.offset(-1, 0, -1), seat.offset(2, 9, 2))) {
            Build.set(level, p, Blocks.BARRIER.defaultBlockState());
        }
        Arbiter god = Reg.ARBITER.get().create(level);
        if (god != null) {
            god.moveTo(seat.getX() + 1.0, seat.getY(), seat.getZ() + 0.5, 180, 0);
            god.setYBodyRot(180);
            god.setYHeadRot(180);
            god.setNoAi(true);
            level.addFreshEntity(god);
        }
    }

    /** Starts the trial for anyone unawakened who walks up to the altar. */
    public static void tick(ServerPlayer p) {
        WorldState state = WorldState.get(p.server);
        if (state.shrine == null || p.level() != p.server.overworld() || Progress.of(p).awakened() || p.isSpectator()
                || BUSY.getOrDefault(p.getUUID(), false)) return;
        BlockPos altar = altar(state.shrine);
        if (p.blockPosition().distSqr(altar) > 8 * 8) return;
        trial(p, altar);
    }

    /** 0s it wakes, 2.5s it raises its hand, 3.85s the palm lands, 6.9s you awaken. */
    public static void trial(ServerPlayer p, BlockPos altar) {
        ServerLevel level = p.serverLevel();
        BlockPos gateAt = altar.offset(0, 0, 6);
        List<Arbiter> found = level.getEntitiesOfClass(Arbiter.class, new AABB(altar).inflate(30));
        Arbiter god = found.isEmpty() ? null : found.get(0);
        BUSY.put(p.getUUID(), true);
        Combat.protect(p, 160);
        if (god != null) god.setState(Arbiter.WAKE);
        level.playSound(null, altar, Reg.sound("gate_hum"), SoundSource.HOSTILE, 4.0F, 0.5F);
        Net.shake(level, altar.getCenter(), 40);
        Net.notice(p, Net.INFO, "...", "The god has opened its eye.");
        Scheduler.in(26, () -> level.playSound(null, altar, Reg.sound("roar"), SoundSource.HOSTILE, 4.0F, 0.5F));
        Scheduler.in(50, () -> {
            if (god != null) god.setState(Arbiter.JUDGE);
        });
        Scheduler.in(77, () -> {
            Net.shake(level, altar.getCenter(), 40);
            level.playSound(null, gateAt, Reg.sound("slam"), SoundSource.HOSTILE, 4.0F, 0.7F);
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, gateAt.getX() + 1, gateAt.getY() + 1, gateAt.getZ() + 2, 2, 1.5, 0.3, 0.5, 0);
            for (int i = 0; i < 64; i++) {
                double a = Math.PI * 2 * i / 64;
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, gateAt.getX() + 1, gateAt.getY() + 0.2, gateAt.getZ() + 1, 0,
                        Math.cos(a), 0.05, Math.sin(a), 0.7);
            }
            if (level.getEntitiesOfClass(GateEntity.class, new AABB(gateAt).inflate(4)).isEmpty()) {
                GateEntity gate = new GateEntity(Reg.GATE.get(), level);
                gate.setPos(gateAt.getX() + 1.0, gateAt.getY(), gateAt.getZ() + 0.5);
                level.addFreshEntity(gate);
            }
            if (gone(p, level)) return;
            p.setHealth(1.0F);
            p.setDeltaMovement(0, 0.45, -1.1);
            p.hurtMarked = true;
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3, false, false));
        });
        Scheduler.in(137, () -> {
            BUSY.remove(p.getUUID());
            if (gone(p, level)) return;
            Progress.awaken(p);
            p.setHealth(p.getMaxHealth());
        });
        Scheduler.in(240, () -> {
            if (god != null) god.setState(Arbiter.DORMANT);
        });
    }

    private static boolean gone(ServerPlayer p, ServerLevel level) {
        return !p.isAlive() || p.hasDisconnected() || p.level() != level || Progress.of(p).awakened();
    }

    public static GateEntity openGate(ServerLevel level, BlockPos at) {
        GateEntity gate = new GateEntity(Reg.GATE.get(), level);
        gate.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        level.addFreshEntity(gate);
        return gate;
    }

    public static void clear() {
        BUSY.clear();
    }
}
