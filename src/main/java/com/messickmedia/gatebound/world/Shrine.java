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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import com.messickmedia.gatebound.Net;
import com.messickmedia.gatebound.Progress;
import com.messickmedia.gatebound.Reg;
import com.messickmedia.gatebound.Scheduler;
import com.messickmedia.gatebound.entity.GateEntity;
import com.messickmedia.gatebound.entity.Warden;

/**
 * The sealed shrine: a cracked outcrop near spawn, stairs down, and the Gatewarden kneeling behind an altar.
 * Walking up to it nearly kills you, and that is the awakening.
 */
public final class Shrine {
    private Shrine() {}

    private static final Map<UUID, Boolean> BUSY = new HashMap<>();
    public static final int DEPTH = 14;

    /** Places the shrine once per world, about 70 blocks from spawn. `shrine` stores the surface crack. */
    public static BlockPos ensure(MinecraftServer server) {
        WorldState state = WorldState.get(server);
        if (state.shrine != null) return state.shrine;
        ServerLevel level = server.overworld();
        BlockPos spawn = level.getSharedSpawnPos();
        double a = level.random.nextDouble() * Math.PI * 2;
        int x = spawn.getX() + (int) (Math.cos(a) * 70), z = spawn.getZ() + (int) (Math.sin(a) * 70);
        level.getChunk(x >> 4, z >> 4);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        y = Math.max(level.getMinBuildHeight() + DEPTH + 4, Math.min(y, level.getMaxBuildHeight() - 16));
        BlockPos crack = new BlockPos(x, y, z);
        build(level, crack);
        state.shrine = crack;
        state.setDirty();
        return crack;
    }

    /** Where the altar is, relative to the surface crack. */
    public static BlockPos altar(BlockPos crack) {
        return crack.offset(0, -DEPTH, DEPTH + 18);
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
        // the hall
        BlockPos floor = crack.offset(0, -DEPTH - 1, DEPTH + 1);
        Build.fill(level, floor.offset(-10, 0, 0), floor.offset(11, 12, 27), Blocks.DEEPSLATE_TILES.defaultBlockState());
        Build.fill(level, floor.offset(-9, 1, 1), floor.offset(10, 11, 26), Blocks.AIR.defaultBlockState());
        Build.fill(level, floor.offset(0, 1, 0), floor.offset(1, 4, 0), Blocks.AIR.defaultBlockState());
        Build.fill(level, floor.offset(-1, 0, 1), floor.offset(2, 0, 20), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
        for (int z = 4; z <= 22; z += 6) {
            for (int x : new int[]{-7, 8}) {
                Build.fill(level, floor.offset(x, 1, z), floor.offset(x, 11, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                Build.set(level, floor.offset(x + (x < 0 ? 1 : -1), 4, z), Blocks.SOUL_LANTERN.defaultBlockState());
                Build.set(level, floor.offset(x + (x < 0 ? 1 : -1), 3, z), Blocks.CHISELED_DEEPSLATE.defaultBlockState());
            }
        }
        Build.fill(level, floor.offset(-3, 1, 21), floor.offset(4, 1, 26), Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        Build.fill(level, floor.offset(0, 1, 17), floor.offset(1, 1, 17), Blocks.CHISELED_DEEPSLATE.defaultBlockState());
        Build.set(level, floor.offset(-1, 2, 21), Blocks.SOUL_LANTERN.defaultBlockState());
        Build.set(level, floor.offset(2, 2, 21), Blocks.SOUL_LANTERN.defaultBlockState());
        Warden warden = Reg.WARDEN.get().create(level);
        if (warden != null) {
            warden.moveTo(floor.getX() + 1.0, floor.getY() + 2, floor.getZ() + 23.5, 180, 0);
            warden.setYBodyRot(180);
            warden.setYHeadRot(180);
            warden.setNoAi(true);
            level.addFreshEntity(warden);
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

    public static void trial(ServerPlayer p, BlockPos altar) {
        ServerLevel level = p.serverLevel();
        List<Warden> wardens = level.getEntitiesOfClass(Warden.class, new AABB(altar).inflate(14));
        Warden w = wardens.isEmpty() ? null : wardens.get(0);
        BUSY.put(p.getUUID(), true);
        if (w != null) w.setState(Warden.RISE);
        level.playSound(null, altar, Reg.sound("gate_hum"), SoundSource.HOSTILE, 3.0F, 0.5F);
        Net.notice(p, Net.INFO, "...", "Something in the dark is moving.");
        Scheduler.in(50, () -> {
            if (w != null) w.setState(Warden.SLAM);
        });
        Scheduler.in(77, () -> {
            BUSY.remove(p.getUUID());
            if (!p.isAlive() || p.hasDisconnected()) return;
            level.playSound(null, p.blockPosition(), Reg.sound("slam"), SoundSource.HOSTILE, 3.0F, 0.8F);
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.getX(), p.getY(), p.getZ() + 2, 1, 0, 0, 0, 0);
            p.setHealth(1.0F);
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 70, 0, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 3, false, false));
            Scheduler.in(60, () -> {
                if (!p.isAlive() || p.hasDisconnected()) return;
                Progress.awaken(p);
                p.setHealth(p.getMaxHealth());
                openGate(level, altar.offset(0, -1, -9));
                Net.notice(p, Net.QUEST, "QUEST: THE FIRST GATE", "A blue gate has opened in the shrine.");
            });
        });
        Scheduler.in(160, () -> {
            if (w != null) w.setState(Warden.DORMANT);
        });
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
