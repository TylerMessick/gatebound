package com.messickmedia.drownedmoon.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.drownedmoon.Net;
import com.messickmedia.drownedmoon.Power;

/** Everything the client is currently showing. Times are in game ticks, so it slows and pauses with the game. */
public final class Fx {
    private Fx() {}

    record Slash(float start, Vec3 at, float angle, float len, float width, int life) {}

    record Ring(float start, Vec3 at, float size, int life) {}

    record Cube(float start, Vec3 at, Vec3 v, float size, int color, float floor, float spin, float life) {}

    record Pose(int pose, float start) {}

    static final List<Slash> SLASHES = new ArrayList<>();
    static final List<Ring> RINGS = new ArrayList<>();
    static final List<Cube> CUBES = new ArrayList<>();
    static final Map<Integer, Pose> POSES = new HashMap<>();
    static final long[] READY = new long[4], FULL = new long[4];
    static int ticks;
    static float trauma, frameUntil = -99, kick;
    static boolean frameDark;
    // the finisher
    static float domainStart = -9999;
    static Vec3 centre = Vec3.ZERO;
    static float yaw;
    static int caster;
    private static CameraType before;
    private static final java.util.Random RND = new java.util.Random();

    static float now() {
        return ticks + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
    }

    static float domainTime() {
        float t = now() - domainStart;
        return t >= 0 && t < Power.END ? t : -1;
    }

    static boolean mine() {
        var p = Minecraft.getInstance().player;
        return p != null && p.getId() == caster;
    }

    /** Over-the-shoulder offset in third person, so the caster never hides what is being hit. */
    public static float shoulder() {
        Minecraft mc = Minecraft.getInstance();
        return Mth.lerp(mc.getTimer().getGameTimeDeltaPartialTick(false), sideO, side);
    }

    static float side, sideO;

    static boolean cutIn() {
        float t = domainTime();
        return t >= 0 && t < Power.BURST && mine();
    }

    static boolean active() {
        return domainTime() >= 0 || !SLASHES.isEmpty() || !RINGS.isEmpty() || !CUBES.isEmpty() || now() < frameUntil;
    }

    public static void cue(Net.Cue q) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Vec3 at = new Vec3(q.x(), q.y(), q.z());
        switch (q.kind()) {
            case Net.SLASH -> SLASHES.add(new Slash(ticks, at, q.a(), q.b(), q.c(), q.n()));
            case Net.RING -> RINGS.add(new Ring(ticks, at, q.a(), q.n()));
            case Net.SHAKE -> {
                double near = Mth.clamp(1.25 - at.distanceTo(mc.player.position()) / 40, 0, 1);
                trauma = Math.min(1, Math.max(trauma, 0) + (float) (q.a() * near));
                kick = Math.max(kick, (float) (q.a() * near));
            }
            case Net.POSE -> POSES.put(q.id(), new Pose(q.n(), ticks));
            case Net.BURST -> burst(at, q.n(), q.a());
            case Net.FRAME -> {
                if (at.distanceTo(mc.player.position()) < 40) {
                    frameUntil = ticks + q.a();
                    frameDark = q.n() == 1;
                }
            }
            case Net.COOLDOWN -> {
                READY[q.n()] = ticks + (long) q.a();
                FULL[q.n()] = (long) q.a();
            }
            case Net.DOMAIN -> {
                if (q.n() < 0) {
                    domainStart = -9999;
                    restoreCamera();
                    return;
                }
                domainStart = ticks;
                centre = at;
                yaw = q.a();
                caster = q.id();
                POSES.put(q.id(), new Pose(6, ticks));
                if (mine()) {
                    before = mc.options.getCameraType();
                    mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                    mc.player.setXRot(-3);
                    mc.player.setYRot(yaw);
                    mc.player.yHeadRot = yaw;
                    mc.player.yBodyRot = yaw;
                }
            }
            default -> {}
        }
    }

    private static void restoreCamera() {
        if (before != null) Minecraft.getInstance().options.setCameraType(before);
        before = null;
    }

    static void burst(Vec3 at, int n, float power) {
        var level = Minecraft.getInstance().level;
        BlockPos b = BlockPos.containing(at.x, at.y - 0.2, at.z);
        var state = level.getBlockState(b);
        int top = state.getMapColor(level, b).col, under = 0x6B4A2E;
        if (state.isAir()) top = under;
        for (int i = 0; i < n && CUBES.size() < 700; i++) {
            double a = RND.nextDouble() * Math.PI * 2, r = 0.4 + RND.nextDouble() * 1.6;
            double up = (0.22 + RND.nextDouble() * 0.42) * power;
            CUBES.add(new Cube(ticks + RND.nextFloat(), at.add(Math.cos(a) * r * 0.4, 0.05, Math.sin(a) * r * 0.4), new Vec3(Math.cos(a) * 0.13 * r * power, up, Math.sin(a) * 0.13 * r * power),
                    0.07F + RND.nextFloat() * RND.nextFloat() * 0.38F * power, RND.nextInt(3) == 0 ? top : under, (float) at.y, RND.nextFloat() * 30 - 15, 24 + RND.nextInt(16)));
        }
    }

    /** Water thrown up along the front of the shrine. */
    private static void splash(int n) {
        Vec3 f = Vec3.directionFromRotation(0, yaw), side = new Vec3(-f.z, 0, f.x);
        for (int i = 0; i < n && CUBES.size() < 900; i++) {
            double s = (RND.nextDouble() - 0.5) * 40, a = 21 + RND.nextDouble() * 12;
            CUBES.add(new Cube(ticks + RND.nextFloat() * 3, centre.add(f.scale(a)).add(side.scale(s)), side.scale((RND.nextDouble() - 0.5) * 0.4).add(f.scale(-RND.nextDouble() * 0.35)).add(0, 0.5 + RND.nextDouble() * 0.75, 0),
                    0.15F + RND.nextFloat() * RND.nextFloat() * 0.6F, 0xE8F6FF, (float) centre.y - 1.5F, RND.nextFloat() * 30 - 15, 30 + RND.nextInt(14)));
        }
    }

    static void tick() {
        ticks++;
        sideO = side;
        var me = Minecraft.getInstance().player;
        boolean aim = POSES.containsKey(me.getId()) || domainTime() >= 0 && mine() || FilmClient.ON;
        side += ((aim ? 1 : 0) - side) * 0.25F;
        trauma = Math.max(0, trauma * 0.90F - 0.018F);
        kick *= 0.62F;
        SLASHES.removeIf(s -> ticks - s.start() > s.life() + 8);
        RINGS.removeIf(s -> ticks - s.start() > s.life());
        CUBES.removeIf(s -> ticks - s.start() > s.life());
        POSES.values().removeIf(p -> ticks - p.start() > Poses.length(p.pose()));
        float t = domainTime();
        if (t >= Power.BURST && before != null) {
            Minecraft mc = Minecraft.getInstance();
            CameraType b = before;
            restoreCamera();
            mc.options.setCameraType(b);
            mc.player.setXRot(-9);
        }
        if (t >= 0) {
            // weight: each part of the shrine lands with its own thud
            for (float land : Shrine.landings()) if ((int) land == (int) t) {
                trauma = Math.min(1, trauma + 0.30F);
                kick = Math.max(kick, 0.22F);
                splash(26);
            }
            if ((int) t == Power.RISE + 3) splash(70);
            if (t > Power.RISE && t < Power.RISE + 40) trauma = Math.max(trauma, 0.28F);
        }
    }

    static void reset() {
        SLASHES.clear();
        RINGS.clear();
        CUBES.clear();
        POSES.clear();
        domainStart = -9999;
        trauma = 0;
        before = null;
        java.util.Arrays.fill(READY, 0);
    }
}
