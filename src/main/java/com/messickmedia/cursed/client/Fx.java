package com.messickmedia.cursed.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.Gamble;
import com.messickmedia.cursed.Kit;
import com.messickmedia.cursed.Limitless;
import com.messickmedia.cursed.Net;
import com.messickmedia.cursed.Shrine;

/** Everything the client is showing. Times are game ticks, so it slows and pauses with the game. */
public final class Fx {
    private Fx() {}

    record Slash(float start, Vec3 at, float angle, float len, float yaw, int life, int color) {}
    record Ring(float start, Vec3 at, float size, int life, int color) {}
    record Cube(float start, Vec3 at, Vec3 v, float size, int color, float floor, float spin, float life) {}
    record Spark(float start, Vec3 at, float size, Vec3 dir, int style, int color, int seed) {}
    record Cut(float start, Vec3 at, Vec3 axis, Vec3 v, float len, float width, int life, int color) {}
    record Web(float start, Vec3 at, float size, float yaw, int life, int color) {}
    record Bolt(int id, float start, Vec3 at, Vec3 v, int life) {}
    record Blast(float start, Vec3 at, float size, int life, int color, int seed) {}
    record Flash(float start, Vec3 at, Vec3 dir, int seed) {}

    static final List<Slash> SLASHES = new ArrayList<>();
    static final List<Ring> RINGS = new ArrayList<>();
    static final List<Cube> CUBES = new ArrayList<>();
    static final List<Spark> SPARKS = new ArrayList<>();
    static final List<Flash> FLASHES = new ArrayList<>();
    static final List<Cut> CUTS = new ArrayList<>();
    static final List<Web> WEBS = new ArrayList<>();
    static final List<Bolt> BOLTS = new ArrayList<>();
    static final List<Blast> BLASTS = new ArrayList<>();
    record Lens(int kind, float start, Vec3 at, Vec3 face, float size, int life, int seed) {}

    /** Blue, Red or Purple on its way. */
    static final class Orb {
        int kind, over = -1;
        float born, size, sizeO;
        Vec3 at, atO, v = Vec3.ZERO;
    }

    /** Too fast to be seen, until that tick. */
    private static final Map<Integer, Integer> GONE = new HashMap<>();

    static boolean gone(int id) { return GONE.getOrDefault(id, -1) > ticks; }

    /** What he has thrown, whether a chain hangs on it, and until when. */
    record Chain(int entity, boolean links, int until) {}

    static final Map<Integer, Chain> CHAINS = new HashMap<>();

    public static boolean thrown(int id) { return CHAINS.containsKey(id); }

    static final Map<Integer, Orb> ORBS = new HashMap<>();
    static final List<Lens> LENSES = new ArrayList<>();
    private static final Net.Tech NONE = new Net.Tech(-1, new int[Kit.COUNT], new int[Kit.COUNT], 0, 0, 0, false, 0, 0, 0);
    static Net.Tech tech = NONE;
    private static final Net.Way NOWHERE = new Net.Way(true, -1, 0, new int[com.messickmedia.cursed.Path.FEATS], new int[0], new int[0]);
    static Net.Way way = NOWHERE;

    public static void way(Net.Way q) { way = q; }

    static float techAt;
    // the domain
    static float domainStart = -9999;
    static Vec3 centre = Vec3.ZERO;
    static float yaw;
    static int caster;
    /** Which one: the shrine, Unlimited Void, or Idle Death Gamble, which ends when it wants to. */
    static boolean hollow, gamble, palms, beach, garden, swords, flowers;

    /** All but the shrine have a wall round them. */
    static boolean closed() { return hollow || gamble || palms || beach || garden || swords || flowers; }
    /** One of those that open with him alone in the dark for a moment. */
    static boolean sealed() { return palms || beach || garden || swords || flowers; }

    private static int closing = -1;

    static int burst() { return swords || flowers ? com.messickmedia.cursed.Realm.BURST : garden ? com.messickmedia.cursed.Shadows.BURST : beach ? com.messickmedia.cursed.Tides.BURST : palms ? com.messickmedia.cursed.Idle.P_BURST : gamble ? Gamble.BURST : hollow ? Limitless.V_BURST : Shrine.BURST; }
    static int fade() { return swords || flowers ? com.messickmedia.cursed.Realm.FADE : garden ? com.messickmedia.cursed.Shadows.FADE : beach ? com.messickmedia.cursed.Tides.FADE : palms ? com.messickmedia.cursed.Idle.P_FADE : gamble ? closing < 0 ? 1 << 20 : closing : hollow ? Limitless.V_FADE : Shrine.FADE; }
    static int end() { return swords || flowers ? com.messickmedia.cursed.Realm.END : garden ? com.messickmedia.cursed.Shadows.END : beach ? com.messickmedia.cursed.Tides.END : palms ? com.messickmedia.cursed.Idle.P_END : gamble ? fade() + 24 : hollow ? Limitless.V_END : Shrine.END; }

    // ---- the machine
    static Net.Reel reel;
    static int reelAt;
    /** Where the reels are, in symbols, and how fast they go. */
    static final float[] SPIN = new float[3], SPINO = new float[3], FROM = new float[3], TO = new float[3];
    private static final int[] STOPS = new int[3], SINCE = new int[3];
    static float heat, heatO;

    public static void reel(Net.Reel q) {
        if (q.phase() != 0) {
            reelAt = ticks;
            for (int i = 0; i < 3; i++) {
                if (q.phase() == Gamble.SPIN) STOPS[i] = 0;
                else if (STOPS[i] == 0) {                                                       // from wherever it is, on to where it has to be
                    STOPS[i] = q.phase() == Gamble.SCENE && i == 2 ? q.ticks() - 2 : 7 + i * 7;
                    FROM[i] = SPIN[i];
                    SINCE[i] = ticks;
                    float turns = q.phase() == Gamble.SCENE && i == 2 ? 28 : 7;
                    TO[i] = (float) Math.floor(SPIN[i] / 7) * 7 + 7 + turns + q.digits()[i];
                }
            }
            reel = q;
        } else if (reel != null) reel = new Net.Reel(reel.phase(), reel.digits(), reel.ticks(), q.color(), reel.scene(), reel.win(), reel.left(), reel.boost());
    }

    private static void turn() {
        heatO = heat;
        float hot = reel == null ? 0 : switch (reel.phase()) { case Gamble.SCENE -> 0.35F + 0.65F * (ticks - reelAt) / Gamble.RUN; case Gamble.WON -> 1; case Gamble.LOST, Gamble.MISS -> 0; default -> 0.15F; };
        heat += (hot - heat) * 0.2F;
        for (int i = 0; i < 3; i++) {
            SPINO[i] = SPIN[i];
            if (reel == null) continue;
            if (STOPS[i] == 0) SPIN[i] += 0.62F + 0.05F * i;
            else {
                float k = Mth.clamp((ticks - SINCE[i]) / (float) STOPS[i], 0, 1);
                k = 1 - (float) Math.pow(1 - k, i == 2 && reel.phase() != Gamble.MISS ? 2.6 : 2);
                SPIN[i] = Mth.lerp(k, FROM[i], TO[i]);
            }
        }
    }

    /** The color of the chance right now. */
    static Vec3 lamp() {
        int c = reel == null || reel.color() == 0 ? 0xA8C4F0 : reel.color() == Gamble.RAINBOW || reel.phase() == Gamble.WON ? Mth.hsvToRgb(now() * 0.018F % 1, 0.72F, 1) : Gamble.LAMP[reel.color()];
        float dim = reel != null && (reel.phase() == Gamble.LOST || reel.phase() == Gamble.MISS) ? 0.35F : 1;
        return new Vec3((c >> 16 & 255) / 255F, (c >> 8 & 255) / 255F, (c & 255) / 255F).scale(dim);
    }

    /** How far the train is, or -1 without one. It gets there or it stops just short. */
    static float race() {
        if (reel == null || reel.scene() == 0 || reel.phase() < Gamble.SCENE || reel.phase() == Gamble.MISS) return -1;
        float k = reel.phase() == Gamble.SCENE ? Mth.clamp((now() - reelAt) / Gamble.RUN, 0, 1) : 1;
        float e = k < 0.6F ? k / 0.6F * 0.78F : 0.78F + (1 - (float) Math.pow(1 - (k - 0.6F) / 0.4F, 2)) * (reel.win() ? 0.23F : 0.15F);
        return e;
    }

    // ---- souls
    /** A body that has lost hold of its shape. */
    record Warp(float start, float much, boolean own, int life) {}
    record River(float start, Vec3 at, float yaw, float pitch, float len, int life, boolean horde) {}

    static final Map<Integer, Warp> WARPS = new HashMap<>();
    static final List<River> RIVERS = new ArrayList<>();

    // ---- doors
    record Door(float start, Vec3 at, float yaw, int mode, float size, int life, int color) {}

    static final List<Door> DOORS = new ArrayList<>();
    private static CameraType before;
    static final Map<Integer, Net.Look> LOOKS = new HashMap<>();
    static Net.Self self = new Net.Self(1, 0, 0, 0, 0, 0, 100, 0, 0x66AAFF, 0);
    static float energyO = 100, energy = 100;
    static int ticks;
    static float trauma, frameUntil = -99, kick, side, sideO;
    static int frame;
    private static final java.util.Random RND = new java.util.Random();

    static float now() { return ticks + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false); }

    /** A little over the shoulder while fighting, so he never hides what he hits. */
    public static float shoulder() {
        if (Settings.shoulder()) return 0;                                       // another mod already carries the camera: two of them fight over it
        return Mth.lerp(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), sideO, side);
    }

    static boolean active() { return !SLASHES.isEmpty() || !RINGS.isEmpty() || !CUBES.isEmpty() || !SPARKS.isEmpty() || !FLASHES.isEmpty() || !CUTS.isEmpty() || !WEBS.isEmpty() || !BOLTS.isEmpty() || !BLASTS.isEmpty() || !ORBS.isEmpty() || !LENSES.isEmpty() || !CHAINS.isEmpty() || !DOORS.isEmpty() || domainTime() >= 0 || now() < frameUntil || kick > 0.01F; }

    static float domainTime() {
        float t = now() - domainStart;
        return t >= 0 && t < end() ? t : -1;
    }

    /** The film looks at his domain as somebody else would. */
    static boolean stranger;

    static boolean mine() { return !stranger && Minecraft.getInstance().player != null && Minecraft.getInstance().player.getId() == caster; }

    /** The opening, seen from in front of him: only he exists. */
    static boolean cutIn() {
        float t = domainTime();
        return t >= 0 && !gamble && t < burst() && mine();
    }

    /** Ticks until a move is ready again. */
    static float left(int slot) { return Math.max(0, tech.left()[slot] - (now() - techAt)); }

    public static void tech(Net.Tech q) {
        tech = q;
        techAt = ticks;
    }

    public static void orb(Net.Orb q) {
        Orb o = ORBS.computeIfAbsent(q.id(), i -> new Orb());
        Vec3 at = new Vec3(q.x(), q.y(), q.z());
        if (o.at == null) {
            o.at = at;
            o.born = ticks;
            o.sizeO = 0;
        } else o.sizeO = o.size;
        o.atO = o.at;
        o.at = at;
        o.v = o.at.subtract(o.atO);
        o.kind = q.kind();
        o.size = q.size();
        if (q.over()) o.over = ticks;
        fresh.add(q.id());
    }

    /** Heard of since the last tick. Without news a sphere stands still. */
    private static final java.util.Set<Integer> fresh = new java.util.HashSet<>();

    public static void cut(Net.Cut q) {
        double y = Math.toRadians(q.yaw());
        Vec3 axis = new Vec3(-Math.cos(y), 0, -Math.sin(y)).scale(Math.cos(q.roll())).add(0, Math.sin(q.roll()), 0);
        CUTS.add(new Cut(ticks, new Vec3(q.x(), q.y(), q.z()), axis, Vec3.directionFromRotation(q.pitch(), q.yaw()).scale(q.speed()), q.len(), q.width(), q.life(), q.color()));
    }

    public static void bolt(Net.Bolt q) { BOLTS.add(new Bolt(q.id(), ticks, new Vec3(q.x(), q.y(), q.z()), new Vec3(q.vx(), q.vy(), q.vz()), q.life())); }

    private static void restoreCamera() {
        if (before != null) Minecraft.getInstance().options.setCameraType(before);
        before = null;
    }

    public static void pose(Net.Pose q) { Poses.start(q.id(), q.move()); }

    public static void look(Net.Look q) { LOOKS.put(q.id(), q); }

    public static void self(Net.Self q) { self = q; }

    /** Somebody without a drop of energy: there is nothing of him to see. */
    static boolean empty(int id) { return LOOKS.get(id) instanceof Net.Look l && l.empty(); }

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
                if (at.distanceTo(mc.player.position()) < 40) {
                    frameUntil = ticks + q.a();
                    frame = q.n() == 1 ? 3 : q.n() == 2 ? 5 : q.n() == 3 ? 4 : q.n() == 4 ? 6 : q.n() == 5 ? 7 : 2;
                }
            }
            case Net.WEB -> WEBS.add(new Web(ticks, at, q.a(), q.b(), q.n(), q.color()));
            case Net.BLAST -> {
                BOLTS.removeIf(b -> b.id() == q.id());
                BLASTS.add(new Blast(ticks, at, q.a(), q.n(), q.color(), RND.nextInt(50)));
            }
            case Net.DOMAIN -> {
                if (q.n() == -2) {
                    if (gamble && caster == q.id() && domainTime() >= 0) closing = (int) (ticks - domainStart);
                    return;
                }
                if (q.n() < 0) {
                    domainStart = -9999;
                    restoreCamera();
                    return;
                }
                domainStart = ticks;
                hollow = q.n() == 1;
                gamble = q.n() == 2;
                palms = q.n() == 3;
                beach = q.n() == 4;
                garden = q.n() == 5;
                swords = q.n() == 6;
                flowers = q.n() == 7;
                closing = -1;
                if (gamble) {
                    reel = null;
                    heat = 0;
                }
                centre = at;
                yaw = q.a();
                caster = q.id();
                if (mine() && !gamble) {
                    before = mc.options.getCameraType();
                    mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                    mc.player.setXRot(-3);
                    mc.player.setYRot(yaw);
                    mc.player.yHeadRot = mc.player.yBodyRot = yaw;
                }
            }
            case Net.RIPPLE -> {
                if (LENSES.size() < 24) LENSES.add(new Lens(4, ticks, at, new Vec3(q.a(), q.b(), q.c()), 0.55F, q.n(), RND.nextInt(50)));
            }
            case Net.BLINK -> LENSES.add(new Lens(5, ticks, at, null, 0.62F, q.n(), RND.nextInt(50)));
            case Net.WARP -> WARPS.put(q.id(), new Warp(ticks, q.a(), q.b() > 0, q.n()));
            case Net.REPEL -> RIVERS.add(new River(ticks, at, q.a(), q.b(), q.c(), q.n(), q.color() == com.messickmedia.cursed.Manipulation.C_HORDE));
            case Net.GATE, Net.SWARM, Net.SERPENT, Net.RELIC, Net.EAT, Net.VORTEX, Net.WAVE, Net.JET, Net.SHELL, Net.TOW, Net.SURGE, Net.BEAST, Net.BOLTS, Net.SPIKES -> Beasts.cue(q, at, ticks);
            case Net.DOOR -> DOORS.add(new Door(ticks, at, q.a(), (int) q.b(), q.c(), q.n(), q.color()));
            case Net.VANISH -> GONE.put(q.id(), ticks + q.n());
            case Net.CHAIN -> CHAINS.put(q.id(), new Chain((int) q.a(), q.b() > 0, ticks + q.n()));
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

    /** Blood thrown up along the front of the shrine. */
    private static void splash(int n) {
        Vec3 f = Vec3.directionFromRotation(0, yaw), side = new Vec3(-f.z, 0, f.x);
        if (Settings.low()) n /= 3;
        for (int i = 0; i < n && CUBES.size() < 500; i++) CUBES.add(new Cube(ticks + RND.nextFloat() * 3, centre.add(f.scale(21 + RND.nextDouble() * 12)).add(side.scale((RND.nextDouble() - 0.5) * 40)), side.scale((RND.nextDouble() - 0.5) * 0.4).add(f.scale(-RND.nextDouble() * 0.35)).add(0, 0.5 + RND.nextDouble() * 0.75, 0),
                0.15F + RND.nextFloat() * RND.nextFloat() * 0.6F, 0xB01020, (float) centre.y - 1.5F, RND.nextFloat() * 30 - 15, 30 + RND.nextInt(14)));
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
        CUTS.removeIf(s -> ticks - s.start() > s.life() + 6);
        WEBS.removeIf(s -> ticks - s.start() > s.life());
        BOLTS.removeIf(s -> ticks - s.start() > s.life() + 2);
        BLASTS.removeIf(s -> ticks - s.start() > s.life());
        float t = domainTime();
        if (t >= burst() && before != null) {
            restoreCamera();
            me.setXRot(-9);
        }
        if (t >= 0 && !closed() && centre.distanceTo(me.position()) < 90) {
            for (float land : Temple.landings()) if ((int) land == (int) t) {                    // each part lands with its own thud
                trauma = Math.max(trauma, 0.5F * (float) Settings.shake());
                splash(16);
            }
            if ((int) t == Shrine.RISE + 3) splash(50);
            if (t > Shrine.RISE && t < Shrine.RISE + 40) trauma = Math.max(trauma, 0.26F * (float) Settings.shake());
        }
        WARPS.values().removeIf(w -> ticks - w.start() > w.life());
        RIVERS.removeIf(w -> ticks - w.start() > w.life());
        Beasts.tick(ticks);
        DOORS.removeIf(d -> ticks - d.start() > d.life() + 8);
        turn();
        if (tech.air() < 0 && me != null && !me.onGround() && !me.isInWater()) {              // down like a leaf, and he may steer it
            Vec3 v = me.getDeltaMovement();
            if (v.y < -0.13) me.setDeltaMovement(v.x, v.y + (-0.13 - v.y) * 0.5, v.z);
            if (me.zza > 0) me.setDeltaMovement(me.getDeltaMovement().add(Vec3.directionFromRotation(0, me.getYRot()).scale(0.022)));
        }
        if (ticks % 10 == 0) Song.look();
        GONE.values().removeIf(u -> u <= ticks);
        CHAINS.values().removeIf(c -> c.until() <= ticks || c.until() - ticks < 30 && ticks > c.until() - 4 && Minecraft.getInstance().level.getEntity(c.entity()) == null);
        ORBS.entrySet().removeIf(e -> {
            Orb o = e.getValue();
            if (!fresh.contains(e.getKey())) {
                o.atO = o.at;
                o.sizeO = o.size;
            }
            return o.over >= 0 && ticks - o.over > 6 || ticks - o.born > 400;
        });
        fresh.clear();
        LENSES.removeIf(s -> ticks - s.start() > s.life());
        Poses.tick();
        if (ticks % 200 == 0) LOOKS.keySet().removeIf(i -> Minecraft.getInstance().level.getEntity(i) == null);
    }

    static void reset() {
        SLASHES.clear();
        RINGS.clear();
        CUBES.clear();
        SPARKS.clear();
        FLASHES.clear();
        CUTS.clear();
        WEBS.clear();
        BOLTS.clear();
        BLASTS.clear();
        domainStart = -9999;
        before = null;
        DOORS.clear();
        WARPS.clear();
        RIVERS.clear();
        Beasts.clear();
        reel = null;
        Song.clear();
        GONE.clear();
        CHAINS.clear();
        ORBS.clear();
        LENSES.clear();
        tech = NONE;
        way = NOWHERE;
        LOOKS.clear();
        Poses.TRACKS.clear();
        trauma = kick = 0;
    }
}
