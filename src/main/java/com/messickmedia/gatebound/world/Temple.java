package com.messickmedia.gatebound.world;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.gatebound.Combat;
import com.messickmedia.gatebound.Net;
import com.messickmedia.gatebound.Progress;
import com.messickmedia.gatebound.Reg;
import com.messickmedia.gatebound.Scheduler;
import com.messickmedia.gatebound.Skills;
import com.messickmedia.gatebound.entity.Arbiter;
import com.messickmedia.gatebound.entity.Sentinel;

/**
 * The second dungeon hidden behind a double dungeon's boss chamber. The god inside enforces three laws:
 * lower yourself (crouch), offer praise (stand by a cantor), prove your faith (hold the altar while the statues come).
 * The door opens for the last law. Whoever leaves lives, unchanged. Whoever stays to the last flame dies there,
 * and is asked whether they want to become a Player.
 */
public final class Temple {
    private Temple() {}

    public static final int ALTAR_Z = 20, HIDDEN = 0, OPEN = 1, DONE = 2, Z = Dungeon.BOSS_Z + 26;
    private static final int[] STATUE_Z = {6, 11, 17, 23, 28};
    private static final int FLAMES = 24, LAST_LAW = 600;

    private static final class Trial {
        int phase, t, alone;
        final Set<UUID> offered = new HashSet<>();
    }

    private static final Map<Integer, Trial> TRIALS = new HashMap<>();

    static BlockPos floor(int slot) {
        return Dungeon.origin(slot).offset(0, 0, Z);
    }

    public static Vec3 altar(int slot) {
        BlockPos f = floor(slot);
        return new Vec3(f.getX() + 1.0, f.getY() + 1, f.getZ() + ALTAR_Z + 0.5);
    }

    /** The boss is dead: the wall behind it gives way. */
    static void reveal(ServerLevel level, int slot) {
        WorldState state = WorldState.get(level.getServer());
        if (state.temples.getOrDefault(slot, DONE) != HIDDEN) return;
        state.temples.put(slot, OPEN);
        state.setDirty();
        Scheduler.in(90, () -> {
            Dungeon.corridor(level, Dungeon.origin(slot), Dungeon.BOSS_Z + 12, Z - 1);
            BlockPos at = Dungeon.origin(slot).offset(0, 2, Dungeon.BOSS_Z + 15);
            level.playSound(null, at, Reg.sound("slam"), SoundSource.HOSTILE, 3.0F, 0.6F);
            level.sendParticles(ParticleTypes.EXPLOSION, at.getX(), at.getY(), at.getZ(), 10, 2, 1.5, 1, 0);
            Net.shake(level, at.getCenter(), 40);
            Dungeon.inSlot(level, slot).forEach(p -> Net.notice(p, Net.QUEST, "A SECOND PASSAGE", "There is another dungeon inside this one."));
        });
    }

    public static int phase(int slot) {
        return TRIALS.containsKey(slot) ? TRIALS.get(slot).phase : 0;
    }

    public static void clear() {
        TRIALS.clear();
    }

    private static void door(ServerLevel level, int slot, boolean shut) {
        BlockPos f = floor(slot);
        Build.fill(level, f.offset(-1, 1, 0), f.offset(2, 4, 0), (shut ? Blocks.CHISELED_DEEPSLATE : Blocks.AIR).defaultBlockState());
        level.playSound(null, f, Reg.sound("slam"), SoundSource.BLOCKS, 2.5F, shut ? 0.7F : 1.2F);
    }

    private static <T extends net.minecraft.world.entity.Entity> List<T> find(ServerLevel level, int slot, Class<T> type) {
        BlockPos f = floor(slot);
        return level.getEntitiesOfClass(type, new AABB(f.getX() - 16, f.getY() - 2, f.getZ() - 2, f.getX() + 18, f.getY() + 24, f.getZ() + 48));
    }

    private static void god(ServerLevel level, int slot, int pose) {
        find(level, slot, Arbiter.class).forEach(g -> g.setState(pose));
    }

    public static void tick(MinecraftServer server) {
        ServerLevel level = Dungeon.level(server);
        if (level == null || level.players().isEmpty()) return;
        WorldState state = WorldState.get(server);
        Set<Integer> slots = new HashSet<>();
        level.players().forEach(p -> slots.add(Dungeon.slotAt(p.getX())));
        for (int slot : slots) {
            if (state.temples.getOrDefault(slot, DONE) == OPEN) tick(level, slot, state);
        }
    }

    private static void tick(ServerLevel level, int slot, WorldState state) {
        BlockPos f = floor(slot);
        List<ServerPlayer> inside = Dungeon.inSlot(level, slot).stream()
                .filter(p -> p.isAlive() && !p.isSpectator() && p.getZ() > f.getZ() + 1.2).toList();
        Trial tr = TRIALS.computeIfAbsent(slot, k -> new Trial());
        if (tr.phase == 0) {
            if (inside.stream().noneMatch(p -> p.getZ() > f.getZ() + 5)) return;
            tr.phase = 1;
            tr.t = 0;
            door(level, slot, true);
            Net.shake(level, f.getCenter(), 60);
            say(inside, "FIRST LAW", "Lower yourself before the god.");
            return;
        }
        if (inside.isEmpty()) { // everyone died or left: the temple goes back to sleep
            if (tr.phase < 3) door(level, slot, false);
            god(level, slot, Arbiter.DORMANT);
            find(level, slot, Sentinel.class).forEach(s -> {
                s.setActive(false);
                s.turn(s.home, s.homeYaw);
            });
            TRIALS.remove(slot);
            return;
        }
        tr.t++;
        switch (tr.phase) {
            case 1 -> {
                if (tr.t == 30) {
                    god(level, slot, Arbiter.WAKE);
                    level.playSound(null, f.offset(0, 6, 36), Reg.sound("roar"), SoundSource.HOSTILE, 4.0F, 0.5F);
                }
                gaze(level, slot, tr.t - 80, 2, inside, ServerPlayer::isShiftKeyDown);
                if (tr.t == 80 + 2 * 70) next(tr, 2, inside, "SECOND LAW", "Praise the god. Stand with the cantors.", level, slot);
            }
            case 2 -> {
                List<Sentinel> cantors = find(level, slot, Sentinel.class).stream().filter(Sentinel::cantor).toList();
                if (tr.t == 1) cantors.forEach(c -> c.setActive(true));
                if (tr.t % 6 == 0) {
                    cantors.forEach(c -> level.sendParticles(ParticleTypes.NOTE, c.getX(), c.getY() + 4.4, c.getZ(), 1, 0.4, 0.2, 0.4, 1));
                    cantors.forEach(c -> ring(level, c.position(), 3.2, 0xECC868));
                }
                if (tr.t % 20 == 0) cantors.forEach(c -> level.playSound(null, c.blockPosition(), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HARP.value(),
                        SoundSource.RECORDS, 0.8F, 0.6F + 0.12F * (tr.t / 20 % 6)));
                gaze(level, slot, tr.t - 90, 3, inside, p -> cantors.stream().anyMatch(c -> flat(c.position(), p.position()) < 3.2));
                if (tr.t == 90 + 3 * 70) {
                    cantors.forEach(c -> c.setActive(false));
                    next(tr, 3, inside, "THIRD LAW", "Prove your faith at the altar. The door is open.", level, slot);
                    door(level, slot, false);
                }
            }
            case 3 -> faith(level, slot, tr, inside, state);
            default -> {}
        }
    }

    private static void next(Trial tr, int phase, List<ServerPlayer> inside, String law, String text, ServerLevel level, int slot) {
        tr.phase = phase;
        tr.t = 0;
        god(level, slot, Arbiter.WAKE);
        say(inside, law, text);
    }

    private static void say(List<ServerPlayer> to, String law, String text) {
        to.forEach(p -> Net.notice(p, Net.QUEST, law, text));
    }

    private static double flat(Vec3 a, Vec3 b) {
        return a.subtract(b).multiply(1, 0, 1).length();
    }

    private static void ring(ServerLevel level, Vec3 c, double r, int color) {
        for (int i = 0; i < 28; i++) {
            double a = Math.PI * 2 * i / 28;
            level.sendParticles(Skills.dust(color, 1.1F), c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    /** Every 70 ticks the god raises its hand and strikes everyone who is breaking the law. */
    private static void gaze(ServerLevel level, int slot, int t, int strikes, List<ServerPlayer> inside, java.util.function.Predicate<ServerPlayer> obeys) {
        if (t < 0 || t >= strikes * 70) return;
        int k = t % 70;
        if (k == 0) god(level, slot, Arbiter.JUDGE);
        if (k == 66) god(level, slot, Arbiter.WAKE);
        BlockPos f = floor(slot);
        Vec3 eye = new Vec3(f.getX() + 1, f.getY() + 10.6, f.getZ() + 36.5);
        if (k > 4 && k < 27 && k % 3 == 0) {
            for (ServerPlayer p : inside) if (!obeys.test(p)) ring(level, p.position(), 1.3, 0xFF2A20);
        }
        if (k != 27) return;
        level.playSound(null, f.offset(0, 2, 26), Reg.sound("slam"), SoundSource.HOSTILE, 3.0F, 0.8F);
        Net.shake(level, eye, 60);
        for (ServerPlayer p : inside) {
            if (obeys.test(p)) continue;
            Vec3 to = p.position().add(0, 1, 0);
            for (int i = 0; i <= 60; i++) {
                Vec3 q = eye.lerp(to, i / 60.0);
                level.sendParticles(Skills.dust(0xFF3A28, 2.2F), q.x, q.y, q.z, 2, 0.08, 0.08, 0.08, 0);
            }
            level.sendParticles(ParticleTypes.EXPLOSION, to.x, to.y, to.z, 2, 0.4, 0.3, 0.4, 0);
            wound(p, 0.55F, false);
            p.setDeltaMovement(0, 0.4, -0.8);
            p.hurtMarked = true;
        }
    }

    /** The god does not care about rank: wounds are a share of your health. */
    private static void wound(ServerPlayer p, float share, boolean spare) {
        if (p.isCreative() || Combat.immune(p)) return;
        float left = p.getHealth() - p.getMaxHealth() * share;
        if (left <= 0 && !spare) p.hurt(p.damageSources().magic(), Float.MAX_VALUE);
        else {
            p.hurt(p.damageSources().magic(), 0.01F);
            p.setHealth(Math.max(1, left));
        }
    }

    private static boolean watched(ServerLevel level, Sentinel s, List<ServerPlayer> inside) {
        for (ServerPlayer p : inside) {
            Vec3 to = s.position().add(0, 2, 0).subtract(p.getEyePosition());
            if (to.normalize().dot(p.getLookAngle()) > 0.62 && p.hasLineOfSight(s)) return true;
        }
        return false;
    }

    private static void faith(ServerLevel level, int slot, Trial tr, List<ServerPlayer> inside, WorldState state) {
        Vec3 altar = altar(slot);
        List<ServerPlayer> faithful = inside.stream().filter(p -> flat(p.position(), altar) < 4.2).toList();
        int burning = FLAMES - Math.max(0, tr.t - 100) * FLAMES / LAST_LAW;
        if (tr.t % 3 == 0) {
            for (int i = 0; i < burning; i++) {
                double a = Math.PI * 2 * i / FLAMES;
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, altar.x + Math.cos(a) * 4.4, altar.y + 0.3, altar.z + Math.sin(a) * 4.4, 1, 0.02, 0.1, 0.02, 0.005);
            }
        }
        if (tr.t < 100) return; // time to choose
        tr.alone = faithful.isEmpty() ? tr.alone + 1 : 0;
        List<Sentinel> statues = find(level, slot, Sentinel.class).stream().filter(s -> !s.cantor()).toList();
        if (tr.alone > 200) { // nobody would stay
            state.temples.put(slot, DONE);
            state.setDirty();
            god(level, slot, Arbiter.DORMANT);
            statues.forEach(s -> s.setActive(false));
            say(inside, "THE GOD CLOSES ITS EYE", "Nobody proved their faith.");
            TRIALS.remove(slot);
            return;
        }
        for (Sentinel s : statues) {
            ServerPlayer target = inside.stream().min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(s))).orElse(null);
            boolean still = target == null || watched(level, s, inside);
            s.setActive(!still);
            if (still) continue;
            Vec3 d = target.position().subtract(s.position()).multiply(1, 0, 1);
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            double gap = d.length();
            Vec3 at = gap > 2.2 ? s.position().add(d.normalize().scale(0.13)) : s.position();
            s.turn(at, yaw);
            if (tr.t % 12 == 0) level.playSound(null, s.blockPosition(), net.minecraft.sounds.SoundEvents.DEEPSLATE_STEP, SoundSource.HOSTILE, 1.4F, 0.5F);
            if (gap < 2.8 && s.tickCount >= s.strikeAt) {
                s.strikeAt = s.tickCount + 45;
                s.triggerAnim("act", "strike");
                boolean spare = faithful.contains(target);
                Scheduler.in(11, () -> {
                    if (!target.isAlive() || flat(target.position(), s.position()) > 3.4) return;
                    level.playSound(null, target.blockPosition(), Reg.sound("hit"), SoundSource.HOSTILE, 1.4F, 0.6F);
                    wound(target, 0.22F, spare);
                });
            }
        }
        if (tr.t < 100 + LAST_LAW) return;
        // the last flame goes out
        tr.phase = 4;
        state.temples.put(slot, DONE);
        state.setDirty();
        statues.forEach(s -> s.setActive(false));
        god(level, slot, Arbiter.JUDGE);
        for (ServerPlayer p : faithful) {
            Combat.protect(p, 700);
            p.setHealth(1);
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600, 6, false, false));
        }
        Scheduler.in(27, () -> {
            level.playSound(null, BlockPos.containing(altar), Reg.sound("slam"), SoundSource.HOSTILE, 4.0F, 0.5F);
            Net.shake(level, altar, 60);
            for (ServerPlayer p : faithful) {
                if (!p.isAlive()) continue;
                if (Progress.of(p).player) {
                    release(p);
                    Progress.addXp(p, 300);
                } else {
                    OFFERS.put(p.getUUID(), slot);
                    Net.notice(p, Net.OFFER, "", "");
                    Progress.sound(p, "chime");
                    Scheduler.in(600, () -> reply(p, false)); // your heart will not wait
                }
            }
        });
        TRIALS.remove(slot);
    }

    private static final Map<UUID, Integer> OFFERS = new HashMap<>();

    private static void release(ServerPlayer p) {
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        Combat.protect(p, 60);
        Dungeon.leave(p);
        p.setHealth(p.getMaxHealth());
    }

    /** The answer to "will you become a Player?" Refusing is dying. */
    public static void reply(ServerPlayer p, boolean yes) {
        if (OFFERS.remove(p.getUUID()) == null) return;
        if (yes) {
            release(p);
            Scheduler.in(20, () -> Progress.becomePlayer(p));
            return;
        }
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        Combat.protect(p, 0);
        p.kill();
    }

    /** A nave 18 blocks high. floor = the first floor block inside the door. */
    static void build(ServerLevel level, BlockPos floor) {
        BlockState tile = Blocks.DEEPSLATE_TILES.defaultBlockState(), brick = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(floor.offset(-14, 0, 0), floor.offset(15, 20, 44))) {
            int x = p.getX() - floor.getX(), y = p.getY() - floor.getY(), z = p.getZ() - floor.getZ();
            boolean shell = x == -14 || x == 15 || z == 0 || z == 44 || y == 0 || y >= 19;
            int n = Build.noise(p, 5);
            Build.set(level, p, !shell ? Blocks.AIR.defaultBlockState() : n < 12 ? Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState()
                    : y == 0 || n < 60 ? tile : brick);
        }
        Build.fill(level, floor.offset(-1, 1, 0), floor.offset(2, 4, 0), Blocks.AIR.defaultBlockState());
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
        for (int i = 0; i < 5; i++) { // the congregation, facing the nave
            for (int side = -1; side <= 1; side += 2) {
                Sentinel st = Reg.SENTINEL.get().create(level);
                if (st == null) continue;
                BlockPos at = floor.offset(side < 0 ? -7 : 8, 1, STATUE_Z[i]);
                st.place(new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5), side < 0 ? -90 : 90, i % 2 == 1);
                level.addFreshEntity(st);
            }
        }
        // the tablet with the three laws
        Build.fill(level, floor.offset(6, 1, 1), floor.offset(8, 3, 1), Blocks.CHISELED_DEEPSLATE.defaultBlockState());
        Build.fill(level, floor.offset(7, 1, 1), floor.offset(7, 3, 1), Blocks.GILDED_BLACKSTONE.defaultBlockState());
    }

}
