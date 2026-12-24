package com.messickmedia.cursed.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.Net;

/** Everything the client is showing. Times are game ticks, so it slows and pauses with the game. */
public final class Fx {
    private Fx() {}

    record Slash(float start, Vec3 at, float angle, float len, float yaw, int life, int color) {}
    record Ring(float start, Vec3 at, float size, int life, int color) {}
    record Cube(float start, Vec3 at, Vec3 v, float size, int color, float floor, float spin, float life) {}
    record Spark(float start, Vec3 at, float size, Vec3 dir, int style, int color, int seed) {}
    record Flash(float start, Vec3 at, Vec3 dir, int seed) {}

    static final List<Slash> SLASHES = new ArrayList<>();
    static final List<Ring> RINGS = new ArrayList<>();
    static final List<Cube> CUBES = new ArrayList<>();
    static final List<Spark> SPARKS = new ArrayList<>();
    static final List<Flash> FLASHES = new ArrayList<>();
    static final Map<Integer, Net.Look> LOOKS = new HashMap<>();
    static Net.Self self = new Net.Self(1, 0, 0, 0, 0, 0, 100, 0, 0x66AAFF, 0);
    static float energyO = 100, energy = 100;
    static int ticks;
    static float trauma, frameUntil = -99, kick, side, sideO;
    static boolean frameRed;
    private static final java.util.Random RND = new java.util.Random();

    static float now() { return ticks + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false); }

    /** A little over the shoulder while fighting, so he never hides what he hits. */
    public static float shoulder() { return Mth.lerp(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), sideO, side); }

    static boolean active() { return !SLASHES.isEmpty() || !RINGS.isEmpty() || !CUBES.isEmpty() || !SPARKS.isEmpty() || !FLASHES.isEmpty() || now() < frameUntil || kick > 0.01F; }

    public static void pose(Net.Pose q) { Poses.start(q.id(), q.move()); }

    public static void look(Net.Look q) { LOOKS.put(q.id(), q); }

    public static void self(Net.Self q) { self = q; }

    static int flow(int id) { return LOOKS.get(id) instanceof Net.Look l ? l.flow() : 0; }

    public static void cue(Net.Cue q) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Vec3 at = new Vec3(q.x(), q.y(), q.z());
        switch (q.kind()) {
            case Net.SLASH -> SLASHES.add(new Slash(ticks, at, q.a(), q.b(), q.c(), q.n(), q.color()));
            case Net.RING -> RINGS.add(new Ring(ticks, at, q.a(), q.n(), q.color()));
            case Net.SPARK -> SPARKS.add(new Spark(ticks, at, q.a(), new Vec3(q.b(), 0, q.c()), q.n(), q.color(), RND.nextInt(9999)));
            case Net.FLASH -> {
                FLASHES.add(new Flash(ticks, at, new Vec3(q.b(), 0, q.c()), q.n()));
                kick = 1;
            }
            case Net.SHAKE -> {
                double near = Mth.clamp(1.2 - at.distanceTo(mc.player.position()) / 26, 0, 1) * Settings.shake();
                trauma = Math.min(1, Math.max(trauma, (float) (q.a() * near)));
                kick = Math.max(kick, (float) (q.a() * near));
            }
            case Net.BURST -> burst(at, q.n(), q.a());
            case Net.FRAME -> {
                if (at.distanceTo(mc.player.position()) < 24) {
                    frameUntil = ticks + q.a();
                    frameRed = q.n() == 1;
                }
            }
            case Net.STOP -> Poses.stop(q.id(), q.n());
            default -> {}
        }
    }

    static void burst(Vec3 at, int n, float power) {
        var level = Minecraft.getInstance().level;
        BlockPos b = BlockPos.containing(at.x, at.y - 0.2, at.z);
        var state = level.getBlockState(b);
        if (state.isAir()) return;
        int top = Hud.mix(state.getMapColor(level, b).col, 0, state.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK) ? 0.42F : 0.15F), under = 0x6B4A2E;
        if (Settings.low()) n /= 2;
        for (int i = 0; i < n && CUBES.size() < 400; i++) {
            double a = RND.nextDouble() * Math.PI * 2, r = 0.4 + RND.nextDouble() * 1.6;
            CUBES.add(new Cube(ticks + RND.nextFloat(), at.add(Math.cos(a) * r * 0.4, 0.05, Math.sin(a) * r * 0.4), new Vec3(Math.cos(a) * 0.13 * r * power, (0.22 + RND.nextDouble() * 0.42) * power, Math.sin(a) * 0.13 * r * power),
                    0.07F + RND.nextFloat() * RND.nextFloat() * 0.34F * power, RND.nextInt(3) == 0 ? top : under, (float) at.y, RND.nextFloat() * 30 - 15, 22 + RND.nextInt(14)));
        }
    }

    static void tick() {
        ticks++;
        sideO = side;
        energyO = energy;
        energy += (self.energy() - energy) * 0.35F;
        var me = Minecraft.getInstance().player;
        side += ((Poses.TRACKS.containsKey(me.getId()) || self.flow() != 0 ? 1 : 0) - side) * 0.12F;
        trauma = Math.max(0, trauma * 0.88F - 0.02F);
        kick *= 0.60F;
        SLASHES.removeIf(s -> ticks - s.start() > s.life() + 6);
        RINGS.removeIf(s -> ticks - s.start() > s.life());
        CUBES.removeIf(s -> ticks - s.start() > s.life());
        SPARKS.removeIf(s -> ticks - s.start() > 9);
        FLASHES.removeIf(s -> ticks - s.start() > 17);
        Poses.tick();
        if (ticks % 200 == 0) LOOKS.keySet().removeIf(i -> Minecraft.getInstance().level.getEntity(i) == null);
    }

    static void reset() {
        SLASHES.clear();
        RINGS.clear();
        CUBES.clear();
        SPARKS.clear();
        FLASHES.clear();
        LOOKS.clear();
        Poses.TRACKS.clear();
        trauma = kick = 0;
    }
}
