package com.messickmedia.cursed;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.Tech.State;
import com.messickmedia.cursed.curse.Curse;
import com.messickmedia.cursed.curse.Ray;

/**
 * The technique Cursed Spirit Manipulation: he beats a curse, rolls it into a black orb and swallows it, and from then on it is his. He can let
 * them out to fight for him, or press all of them into one blow and never see them again.
 */
public final class Manipulation {
    private Manipulation() {}

    public static final String ID = "cursed_spirit_manipulation";
    public static final int SWARM = 0, WORM = 1, ABSORB = 2, RELEASE = 3, RAY = 4, DRAGON = 5, UZUMAKI = 6;
    public static final int MOST = 40, NEEDS = 3, C_HORDE = 0x7A4BD8, WIND = 32;
    /** What each kind is worth when it is thrown away, and its grade. */
    private static final float[] WORTH = {1, 3.2F, 8.5F};
    private static final int[] GRADE = {4, 2, 1};
    private static final int OUT_FOR = 1200;

    private record Remains(int key, int kind, ServerLevel level, Vec3 at, long until, UUID by) {}

    private static final List<Remains> LEFT = new ArrayList<>();
    private static final Map<UUID, List<Curse>> OUT = new HashMap<>();
    private static int keys;

    public static boolean has(ServerPlayer p) { return ID.equals(Fight.data(p).technique); }
    private static float power(ServerPlayer p) { return Fight.data(p).power(); }
    private static void busy(ServerPlayer p, State st, int ticks) { st.busy = p.level().getGameTime() + ticks; }
    static int count(Sorcerer s) { return s.curses[0] + s.curses[1] + s.curses[2]; }
    /** For the picture: how many of each, and whether there is a technique waiting that he pulled out of one. */
    static int packed(Sorcerer s) { return s.curses[0] | s.curses[1] << 8 | s.curses[2] << 16 | (s.drawn ? 1 << 24 : 0); }

    private static List<Curse> out(ServerPlayer p) {
        List<Curse> l = OUT.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
        l.removeIf(c -> c.isRemoved() || !c.isAlive());
        return l;
    }

    /** In creative there is always one of each to play with. */
    private static int[] held(ServerPlayer p) {
        int[] c = Fight.data(p).curses.clone();
        if (p.isCreative()) for (int i = 0; i < 3; i++) c[i] = Math.max(1, c[i]);
        return c;
    }

    static int shut(ServerPlayer p) { return p.isCreative() ? 0 : (count(Fight.data(p)) == 0 && out(p).isEmpty() ? 1 << RELEASE : 0) | (count(Fight.data(p)) < NEEDS ? 1 << UZUMAKI : 0); }

    static void cast(ServerPlayer p, State st, int slot) {
        switch (slot) {
            case SWARM -> { if (Fight.data(p).drawn) drawn(p, st); else swarm(p, st); }
            case WORM -> worm(p, st);
            case ABSORB -> absorb(p, st);
            case RELEASE -> release(p, st);
            case RAY -> ray(p, st);
            case DRAGON -> dragon(p, st);
            default -> uzumaki(p, st);
        }
    }

    // ---------------------------------------------------------------- eating them
    /** Whoever he exorcises stays behind for a moment, as something he can pick up. */
    static void died(ServerPlayer p, LivingEntity t) {
        if (!has(p) || !(t instanceof Curse c) || c.owner() != null) return;
        Vec3 at = t.position().add(0, 0.9, 0);
        Remains r = new Remains(++keys, c.kind(), p.serverLevel(), at, p.level().getGameTime() + 400, p.getUUID());
        LEFT.add(r);
        Net.cue(r.level, Net.RELIC, r.key, at, 0, 0, 0, 400, 0);
    }

    private static void absorb(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        Sorcerer s = Fight.data(p);
        if (count(s) + out(p).size() >= MOST) {
            Tech.no(p, "full");
            Tech.again(p, ABSORB);
            return;
        }
        Remains rest = LEFT.stream().filter(r -> r.level == l && r.by.equals(p.getUUID()) && r.at.distanceTo(p.position()) < 12).min(java.util.Comparator.comparingDouble(r -> r.at.distanceToSqr(p.position()))).orElse(null);
        Vec3 f = p.getLookAngle();
        Curse live = l.getEntitiesOfClass(Curse.class, p.getBoundingBox().inflate(9), c -> c.isAlive() && c.owner() == null && c.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize().dot(f) > 0.8 && p.hasLineOfSight(c))
                .stream().max(java.util.Comparator.comparingDouble(c -> c.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize().dot(f))).orElse(null);
        boolean ripe = live != null && (live.getHealth() <= live.getMaxHealth() * 0.35F || GRADE[live.kind()] - s.grade() >= 2);       // two grades under him: it cannot even refuse
        if (rest == null && !ripe) {
            Tech.no(p, live == null ? "nothing" : "strong");
            Tech.again(p, ABSORB);
            return;
        }
        busy(p, st, 34);
        Net.pose(p, "consume");
        Fight.snd(l, p.position(), "gate", 0.7, 1.4);
        int kind;
        Vec3 from;
        if (ripe) {
            kind = live.kind();
            from = live.getBoundingBox().getCenter();
            Fight.freeze(live, 8);
            Net.cue(l, Net.WARP, live.getId(), from, 1, 1, 0, 9, C_HORDE);
            Fight.in(5, () -> {
                Net.cue(l, Net.SPARK, 0, from, 1.8, 0, 0, 2, C_HORDE);
                live.discard();
            });
        } else {
            kind = rest.kind;
            from = rest.at;
            LEFT.remove(rest);
            Net.cue(l, Net.RELIC, rest.key, from, 0, 0, 0, 0, 0);
        }
        Net.cue(l, Net.EAT, p.getId(), from, ripe ? 4 : 0, 0, 0, 26, 0);
        Fight.in(23, () -> {
            if (!p.isAlive()) return;
            s.curses[kind]++;
            Tech.refresh(p);
            Fight.snd(l, p.position(), "gulp", 1.1, 1);
            Net.cue(l, Net.SPARK, 0, p.getEyePosition().add(p.getLookAngle().scale(0.4)).add(0, -0.3, 0), 0.7, 0, 0, 2, C_HORDE);
            p.displayClientMessage(Component.translatable("cursedflow.say.absorbed", Component.translatable("cursedflow.curse." + kind)).withColor(0xB89AF0), true);
        });
    }

    // ---------------------------------------------------------------- using them
    private static void gate(ServerLevel l, Vec3 at, float yaw, float pitch, double size, int life) { Net.cue(l, Net.GATE, 0, at, yaw, pitch, size, life, 0); }

    static void pool(ServerLevel l, Vec3 at, double size, int life) { Net.cue(l, Net.GATE, 1, at.add(0, 0.07, 0), 0, -90, size, life, 0); }

    /** Six small ones, straight at whoever he looks at. */
    private static void swarm(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 14);
        Net.pose(p, "scatter");
        Vec3 f = p.getLookAngle(), side = Tech.flat(p.getYRot()).cross(new Vec3(0, 1, 0));
        LivingEntity t = Heaven.target(p, 22, 0.94);
        Vec3 far = p.getEyePosition().add(f.scale(20));
        for (int g = -1; g <= 1; g += 2) gate(l, p.position().add(0, 2.0, 0).add(side.scale(g * 1.25)).subtract(f.multiply(0.5, 0, 0.5)), p.getYRot(), p.getXRot() * 0.5F, 1.7, 16);
        Fight.snd(l, p.position(), "swarm", 1, 1);
        for (int i = 0; i < 6; i++) {
            int n = i;
            Fight.in(3 + i, () -> {
                Vec3 from = p.position().add(0, 2.0, 0).add(side.scale(n % 2 == 0 ? 1.25 : -1.25));
                Vec3 to = t != null && t.isAlive() ? t.getBoundingBox().getCenter() : l.clip(new ClipContext(p.getEyePosition(), far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
                int life = Mth.clamp((int) (from.distanceTo(to) / 1.35), 4, 16);
                Net.cue(l, Net.SWARM, t == null ? 0 : t.getId(), from, to.x - from.x, to.y - from.y, to.z - from.z, life, l.random.nextInt(999));
                for (int j = 0; j < 2; j++) Net.cue(l, Net.SWARM, t == null ? 0 : t.getId(), from, to.x - from.x, to.y - from.y, to.z - from.z, life + 1 + j, l.random.nextInt(999));                // the rest of the cloud, for the eye
                Fight.in(life, () -> {
                    LivingEntity q = t != null && t.isAlive() ? t : l.getEntitiesOfClass(LivingEntity.class, new AABB(to, to).inflate(1.3), e -> Fight.foe(p, e)).stream().findFirst().orElse(null);
                    if (q == null) return;
                    Fight.hold(q, 2, f.multiply(0.16, 0, 0.16).add(0, 0.05, 0));
                    Fight.deal(p, q, 1.6F * power(p), p.damageSources().playerAttack(p));
                    Net.cue(l, Net.SPARK, q.getId(), q.getBoundingBox().getCenter().add(l.random.nextGaussian() * 0.25, l.random.nextGaussian() * 0.3, l.random.nextGaussian() * 0.25), 0.9, f.x, f.z, 0, 0xD8E0D0);
                    if (n % 2 == 0) Fight.snd(l, q.position(), "bite", 0.6, 1.3 + n * 0.05);
                });
            });
        }
    }

    /**
     * Where the front of a long one is after so many blocks. The server hits along this line and the picture is drawn along it.
     * Kind 0, the worm: b is the pitch. Kind 1, the dragon: b is how far it dives.
     */
    public static Vec3 path(int kind, Vec3 at, float yaw, float b, float len, double s) {
        Vec3 f = Tech.flat(yaw), side = new Vec3(-f.z, 0, f.x);
        double u = s / len, in = Mth.clamp(u, 0, 1);
        if (kind == 3) return at.add(f.scale(s * 0.62)).add(0, 6.2 * Math.sin(Math.PI * in) - 0.4 * in, 0).add(side.scale(0.7 * Math.sin(2 * Math.PI * in)));                                     // the great serpent: up, and over
        if (kind == 2) return at.add(f.scale(s)).add(0, 4.4 * Math.sin(Math.PI * in) * (1 - 0.45 * in) + b * in, 0).add(side.scale(0.9 * Math.sin(2.5 * Math.PI * in)));                 // the eel: out of the floor, over, and in again
        if (kind == 0) return at.add(Vec3.directionFromRotation(b, yaw).scale(s)).add(0, 1.5 * Math.sin(Math.PI * in), 0).add(side.scale(0.55 * Math.sin(2 * Math.PI * in)));
        double down = Mth.clamp(u / 0.40, 0, 1), up = Mth.clamp((u - 0.62) / 0.38, 0, 1);
        return at.add(f.scale(s)).add(0, -b * down * down * (3 - 2 * down) + 7.5 * up * up, 0).add(side.scale(1.9 * Math.sin((u - 0.5) * 11) * Math.sin(Math.PI * in)));
    }

    public static float speed(int kind) { return kind == 0 ? 1.55F : kind == 1 ? 1.30F : kind == 2 ? 1.45F : 1.0F; }
    public static float body(int kind) { return kind == 0 ? 5.6F : kind == 1 ? 16.5F : kind == 2 ? 9.5F : 8.5F; }

    static void serpent(ServerPlayer p, int kind, Vec3 at, float yaw, float b, float len, float bite, float graze) {
        ServerLevel l = p.serverLevel();
        int life = (int) Math.ceil((len + body(kind)) / speed(kind));
        Net.cue(l, Net.SERPENT, kind, at, yaw, b, len, life, 0);
        Vec3 end = path(kind, at, yaw, b, len, len), before = path(kind, at, yaw, b, len, len - 0.5), d = end.subtract(before);
        if (kind == 3) Shadows.pool(l, at, 4.2, life);
        else if (kind == 2) pool(l, at, 3.4, life);
        else gate(l, at, yaw, kind == 0 ? b * 0.5F : 12, kind == 0 ? 1.7 : 3.4, life);
        if (kind == 3) Fight.in((int) (len / speed(kind)) - 4, () -> Shadows.pool(l, end, 4.2, (int) (body(kind) / speed(kind)) + 8));
        else if (kind == 2) Fight.in((int) (len / speed(kind)) - 4, () -> pool(l, end, 3.4, (int) (body(kind) / speed(kind)) + 8));
        else Fight.in((int) (len / speed(kind)) - 4, () -> gate(l, end, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())), kind == 0 ? 1.7 : 3.4, (int) (body(kind) / speed(kind)) + 8));
        Map<LivingEntity, Integer> done = new HashMap<>();
        double wide = kind == 0 ? 1.25 : kind == 1 ? 2.1 : kind == 2 ? 1.6 : 2.0;
        int light = kind == 3 ? Shadows.C_SHADE : kind == 2 ? Tides.C_SEA : C_HORDE;
        for (int i = 1; i <= life; i++) {
            int t = i;
            Fight.in(i, () -> {
                double head = t * speed(kind), tail = Math.max(0, head - body(kind));
                Vec3 h = path(kind, at, yaw, b, len, Math.min(len, head)), back = path(kind, at, yaw, b, len, Math.min(len, tail));
                for (LivingEntity q : l.getEntitiesOfClass(LivingEntity.class, new AABB(h, back).inflate(wide + 2), q -> Fight.foe(p, q))) {
                    Vec3 c = q.getBoundingBox().getCenter();
                    double best = 99, where = 0;
                    for (double s = Math.min(len, head); s >= tail; s -= 0.8) {
                        double far = path(kind, at, yaw, b, len, s).distanceTo(c);
                        if (far < best) { best = far; where = s; }
                    }
                    if (best > wide + q.getBbWidth() / 2 + q.getBbHeight() * 0.2) continue;
                    Integer last = done.get(q);
                    boolean first = last == null;
                    if (!first && (kind != 1 || t - last < 4 || t - last > 30)) continue;
                    done.put(q, t);
                    Vec3 on = path(kind, at, yaw, b, len, where + 0.5).subtract(path(kind, at, yaw, b, len, where)).normalize();
                    Fight.hold(q, first ? 5 : 4, on.scale(kind == 0 ? 0.9 : 0.75).add(0, kind == 0 ? 0.3 : 0.34, 0));
                    Fight.deal(p, q, (first ? bite : graze) * power(p), p.damageSources().playerAttack(p));
                    Net.cue(l, Net.SPARK, q.getId(), c, first ? kind == 0 ? 2 : 2.8 : 1.4, on.x, on.z, first ? 1 : 0, first ? light : 0xFFFFFF);
                    if (first) {
                        Net.cue(l, Net.SHAKE, 0, c, kind == 0 ? 0.4 : 0.7, 0, 0, 0, 0);
                        Fight.snd(l, c, "bite", 1.3, kind == 0 ? 1 : 0.7);
                    }
                }
                Vec3 g = Tech.ground(l, h);
                if (kind == 1 && t % 2 == 0 && head < len && h.y - g.y < 2.6) Fight.ground(l, g, 12, 1.1);
            });
        }
    }

    /** Something with too many legs, out of the air beside him and through whoever stands there. */
    private static void worm(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 20);
        Net.pose(p, "sic");
        Fight.in(5, () -> {
            Vec3 f = Tech.flat(p.getYRot()), at = p.position().add(new Vec3(-f.z, 0, f.x).scale(1.5)).add(f.scale(0.2)).add(0, 1.35, 0);
            LivingEntity t = Heaven.target(p, 13, 0.86);
            Vec3 to = t != null ? t.getBoundingBox().getCenter() : p.getEyePosition().add(p.getLookAngle().scale(9)), d = to.subtract(at);
            float len = (float) Mth.clamp(d.length() * 1.0 + 4, 8, 17);
            // it arcs, so it is aimed a little low
            double drop = 1.5 * Math.sin(Math.PI * Mth.clamp(d.length() / len, 0, 1));
            serpent(p, 0, at, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) -Math.toDegrees(Math.atan2(d.y - drop, d.horizontalDistance())), len, 9.8F, 0);
            Fight.snd(l, at, "gate", 0.9, 0.9);
            Fight.snd(l, at, "curse_roar", 0.6, 1.5);
        });
    }

    /** The biggest thing he keeps. It comes down from behind him, takes everybody along and leaves through the sky. */
    private static void dragon(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 30);
        Net.pose(p, "command");
        Tech.say(p, "dragon", 0xDDEBFF);
        Fight.snd(l, p.position(), "gate", 1.3, 0.6);
        Fight.in(12, () -> {
            Vec3 f = Tech.flat(p.getYRot());
            LivingEntity t = Heaven.target(p, 20, 0.86);
            Vec3 at = p.position().subtract(f.scale(3)).add(0, 6.5, 0), to = t != null ? t.position() : Tech.ground(l, p.position().add(f.scale(11))), d = to.subtract(at);
            float len = (float) Mth.clamp(d.horizontalDistance() * 2, 24, 44);
            serpent(p, 1, at, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), (float) (at.y - to.y - 1.5), len, 12.5F, 3.1F);
            Fight.snd(l, at, "dragon", 2.4, 1);
            Net.cue(l, Net.SHAKE, 0, p.position(), 0.6, 0, 0, 0, 0);
        });
    }

    /** Up to three of those he has swallowed, the strongest first. Pressed again, whatever still stands comes back. */
    private static void release(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        Sorcerer s = Fight.data(p);
        List<Curse> out = out(p);
        busy(p, st, 16);
        if (!out.isEmpty()) {
            Net.pose(p, "scatter");
            for (Curse c : List.copyOf(out)) back(p, c);
            Tech.say(p, "back", 0xB89AF0);
            return;
        }
        Net.pose(p, "release");
        Fight.snd(l, p.position(), "gate", 1.1, 0.8);
        Vec3 f = Tech.flat(p.getYRot()), side = new Vec3(-f.z, 0, f.x);
        int n = 0;
        int[] have = held(p);
        for (int k = 2; k >= 0; k--) while (have[k] > 0 && n < 3) {
            int kind = k, i = n++;
            have[k]--;
            if (!p.isCreative()) s.curses[k]--;
            Vec3 at = Tech.ground(l, p.position().add(f.scale(1.6)).add(side.scale(i == 0 ? 0 : i == 1 ? 2.6 : -2.6)));
            double tall = kind == 0 ? 1.4 : kind == 1 ? 3 : 2.9;
            gate(l, at.add(0, tall / 2, 0).subtract(f.scale(0.4)), p.getYRot(), 0, tall, 22);
            Fight.in(8 + i * 2, () -> {
                Curse c = (kind == 0 ? CursedFlow.WRETCH : kind == 1 ? CursedFlow.GAUNT : CursedFlow.BELLOWS).get().create(l);
                c.moveTo(at.x, at.y, at.z, p.getYRot(), 0);
                c.yBodyRot = c.yHeadRot = p.getYRot();
                c.own(p, OUT_FOR);
                c.setDeltaMovement(f.scale(0.35).add(0, 0.12, 0));
                l.addFreshEntity(c);
                out(p).add(c);
                Fight.snd(l, at, "curse_roar", 0.6, kind == 0 ? 1.6 : kind == 1 ? 1.2 : 0.8);
            });
        }
        Tech.refresh(p);
    }

    /** Returns to where he keeps them, if there is somebody to return to. */
    public static void back(ServerPlayer p, Curse c) {
        if (c.isRemoved() || !c.isAlive()) return;
        Sorcerer s = Fight.data(p);
        s.curses[c.kind()] = Math.min(MOST, s.curses[c.kind()] + (p.isCreative() ? 0 : 1));
        Tech.refresh(p);
        ServerLevel l = (ServerLevel) c.level();
        Net.cue(l, Net.EAT, p.getId(), c.getBoundingBox().getCenter(), 0, 1, 0, 12, 0);
        Net.cue(l, Net.SPARK, 0, c.getBoundingBox().getCenter(), 1.6, 0, 0, 2, C_HORDE);
        Fight.snd(l, c.position(), "gate", 0.6, 1.5);
        c.discard();
    }

    private static void ray(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 6);
        if (p.getVehicle() instanceof Ray r) {
            r.leave();
            return;
        }
        if (p.isPassenger()) p.stopRiding();
        Vec3 f = Tech.flat(p.getYRot());
        Ray r = CursedFlow.RAY.get().create(l);
        r.moveTo(p.getX(), p.getY() + 0.3, p.getZ(), p.getYRot(), 0);
        r.yBodyRot = r.yHeadRot = p.getYRot();
        r.begin(p);
        l.addFreshEntity(r);
        p.startRiding(r, true);
        r.setDeltaMovement(f.scale(0.3).add(0, 0.55, 0));
        r.hurtMarked = true;
        gate(l, p.position().add(0, 0.06, 0), p.getYRot(), -90, 3.4, 16);
        Fight.snd(l, p.position(), "gate", 1, 1);
        Fight.snd(l, p.position(), "wings", 1, 1);
    }

    // ---------------------------------------------------------------- Maximum: Uzumaki
    private static void uzumaki(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        Sorcerer s = Fight.data(p);
        busy(p, st, WIND + 20);
        st.guarded = Math.max(st.guarded, l.getGameTime() + WIND);
        float worth = 0;
        for (int i = 0; i < 3; i++) worth += WORTH[i] * held(p)[i];
        boolean strong = held(p)[2] > 0;                                                          // from semi-grade 1 up, what it could do stays in his hand
        if (!p.isCreative()) java.util.Arrays.fill(s.curses, 0);
        Tech.refresh(p);
        Net.pose(p, "uzumaki");
        Tech.say(p, "uzumaki", 0xC7A4FF);
        Net.cue(l, Net.VORTEX, p.getId(), p.position(), 0, 0, 0, WIND + 1, 0);
        Fight.snd(l, p.position(), "uzumaki", 1.7, 1);
        float damage = 23 + 30 * worth / (worth + 22);
        Fight.in(WIND, () -> {
            if (!p.isAlive()) return;
            Vec3 d = p.getLookAngle(), a = p.getEyePosition().add(d.scale(1.6));
            var wall = l.clip(new ClipContext(a, a.add(d.scale(28)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            double far = Math.max(3, wall.getLocation().distanceTo(a));
            Net.cue(l, Net.REPEL, p.getId(), a, p.getYRot(), p.getXRot(), far, 40, C_HORDE);
            Net.cue(l, Net.FRAME, 0, a, 2, 0, 0, 0, 0);
            Net.cue(l, Net.SHAKE, 0, a, 1, 0, 0, 0, 0);
            Fight.snd(l, a, "uzumaki_go", 2.4, 1);
            Set<LivingEntity> done = new HashSet<>();
            for (int i = 1; i <= 12; i++) {
                double k = far * (1 - Math.pow(1 - i / 12.0, 1.8));
                int n = i;
                Fight.in(i, () -> {
                    Vec3 head = a.add(d.scale(k));
                    for (LivingEntity q : l.getEntitiesOfClass(LivingEntity.class, new AABB(a, head).inflate(3), q -> Fight.foe(p, q) && !done.contains(q))) {
                        Vec3 r = q.getBoundingBox().getCenter().subtract(a);
                        if (r.subtract(d.scale(Mth.clamp(r.dot(d), 0, k))).length() > 2.6 + q.getBbWidth() / 2) continue;
                        done.add(q);
                        Fight.hold(q, 8, d.scale(2.2).add(0, 0.55, 0));
                        Fight.deal(p, q, damage * power(p), p.damageSources().playerAttack(p));
                        Net.cue(l, Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), 3, d.x, d.z, 1, C_HORDE);
                    }
                    Vec3 g = Tech.ground(l, head);
                    if (head.y - g.y < 4) Fight.ground(l, g, n == 12 ? 60 : 12, n == 12 ? 2 : 1.2);
                    if (n < 12) return;
                    Net.cue(l, Net.SHAKE, 0, head, 1, 0, 0, 0, 0);
                    Fight.snd(l, head, "slam", 2.2, 0.6);
                    if (wall.getType() == HitResult.Type.BLOCK) for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(head).offset(-4, -3, -4), BlockPos.containing(head).offset(4, 4, 4))) if (b.distToCenterSqr(head) < 14) Tech.carve(p, b.immutable(), 2);
                });
            }
            if (!strong) return;
            s.drawn = true;
            Tech.refresh(p);
            Fight.in(24, () -> Tech.say(p, "drawn", 0xC7A4FF));
        });
    }

    /** One use of what the strongest of them could do: the roar that runs along the floor. */
    private static void drawn(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        Fight.data(p).drawn = false;
        Tech.refresh(p);
        busy(p, st, 26);
        Net.pose(p, "slam");
        Tech.say(p, "roar", 0xC7E89A);
        Fight.in(7, () -> {
            Fight.snd(l, p.position(), "curse_roar", 1.8, 0.8);
            Fight.snd(l, p.position(), "slam", 1.6, 0.8);
            Net.cue(l, Net.SHAKE, 0, p.position(), 0.9, 0, 0, 0, 0);
            Vec3 c = p.position();
            Set<LivingEntity> done = new HashSet<>();
            for (int i = 1; i <= 7; i++) {
                double r = i * 1.35;
                Fight.in(i, () -> {
                    for (int a = 0; a < 6; a++) {
                        double w = a * Math.PI / 3 + r;
                        Fight.ground(l, Tech.ground(l, c.add(Math.cos(w) * r, 0, Math.sin(w) * r)), 7, 1.2);
                    }
                    for (LivingEntity q : Tech.foes(p, c, r, 2.2)) {
                        if (!done.add(q)) continue;
                        Vec3 d = q.position().subtract(c).multiply(1, 0, 1).normalize();
                        Fight.hold(q, 4, d.scale(0.9).add(0, 0.75, 0));
                        Fight.deal(p, q, 13 * power(p), p.damageSources().playerAttack(p));
                        Net.cue(l, Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), 2, d.x, d.z, 1, C_HORDE);
                    }
                });
            }
        });
    }

    // ---------------------------------------------------------------- time
    static void tick() {
        if (LEFT.isEmpty()) return;
        LEFT.removeIf(r -> r.level.getGameTime() > r.until);
    }

    static void tick(ServerPlayer p, State st) {
        if (!has(p) && OUT.containsKey(p.getUUID())) leave(p);
        if (has(p) && p.tickCount % 20 == 0 && OUT.containsKey(p.getUUID())) st.dirty = true;      // somebody may have fallen
    }

    /** Whoever is still outside comes home, if home still stands. */
    static void leave(ServerPlayer p) {
        List<Curse> l = OUT.remove(p.getUUID());
        if (l != null) for (Curse c : l) back(p, c);
        if (p.getVehicle() instanceof Ray r) r.leave();
        LEFT.removeIf(r -> r.by.equals(p.getUUID()));
    }

    static void clear() {
        LEFT.clear();
        OUT.clear();
    }

    /** For the test film: how many are out, and how many orbs lie about. */
    public static int film(ServerPlayer p, int what) { return what == 0 ? out(p).size() : what == 1 ? LEFT.size() : count(Fight.data(p)); }
}
