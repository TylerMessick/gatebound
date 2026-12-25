package com.messickmedia.cursed;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.Tech.State;

/** The technique Disaster Tides: water without end out of nothing, and everything with teeth that lives in it. */
public final class Tides {
    private Tides() {}

    public static final String ID = "disaster_tides";
    public static final int SHOAL = 0, JET = 1, SHELL = 2, EEL = 3, TOW = 4, WAVE = 5, DOMAIN = 6;
    public static final int C_SEA = 0x49AED8, BURST = 30, HUSH = 206, FADE = 212, END = 236, SHELL_FOR = 60;
    private static final double RADIUS = 17;

    private static final class Beach {
        ServerPlayer caster;
        ServerLevel level;
        Vec3 centre;
        int t;
        final Set<LivingEntity> in = new HashSet<>();
    }

    private static final Map<UUID, Beach> BEACHES = new HashMap<>();
    private static final Map<UUID, Long> SHELLS = new HashMap<>();

    public static boolean has(ServerPlayer p) { return ID.equals(Fight.data(p).technique); }
    public static boolean inDomain(ServerPlayer p) { return BEACHES.containsKey(p.getUUID()); }
    /** The beach is there and everything on it is his. */
    static boolean open(ServerPlayer p) { return BEACHES.get(p.getUUID()) instanceof Beach v && v.t > BURST && v.t < HUSH; }
    private static float power(ServerPlayer p) { return Fight.data(p).power(); }
    private static void busy(ServerPlayer p, State st, int ticks) { st.busy = p.level().getGameTime() + ticks; }
    private static DamageSource his(ServerPlayer p) { return p.damageSources().playerAttack(p); }

    static void cast(ServerPlayer p, State st, int slot) {
        switch (slot) {
            case SHOAL -> { if (open(p)) swarm(p, st, BEACHES.get(p.getUUID())); else shoal(p, st); }
            case JET -> jet(p, st);
            case SHELL -> shell(p, st);
            case EEL -> eel(p, st);
            case TOW -> tow(p, st);
            case WAVE -> wave(p, st);
            default -> begin(p, st);
        }
    }

    private static void fish(ServerPlayer p, Vec3 from, LivingEntity t, Vec3 to, int life, boolean shark, float damage, boolean sure) {
        ServerLevel l = p.serverLevel();
        Net.cue(l, Net.SWARM, t == null ? 0 : t.getId(), from, to.x - from.x, to.y - from.y, to.z - from.z, life, (shark ? 2000 : 1000) + l.random.nextInt(999));
        Fight.in(life, () -> {
            LivingEntity q = t != null && t.isAlive() ? t : sure ? null : l.getEntitiesOfClass(LivingEntity.class, new AABB(to, to).inflate(1.3), e -> Fight.foe(p, e)).stream().findFirst().orElse(null);
            if (q == null) return;
            Vec3 d = q.getBoundingBox().getCenter().subtract(from).normalize(), c = q.getBoundingBox().getCenter();
            Fight.hold(q, shark ? 5 : 2, d.multiply(shark ? 0.6 : 0.14, 0, shark ? 0.6 : 0.14).add(0, shark ? 0.3 : 0.05, 0));
            if (sure) Fight.dealSure(p, q, damage * power(p), his(p));
            else Fight.deal(p, q, damage * power(p), his(p));
            Net.cue(l, Net.SPARK, q.getId(), c.add(l.random.nextGaussian() * 0.25, l.random.nextGaussian() * 0.3, l.random.nextGaussian() * 0.25), shark ? 2.2 : 0.9, d.x, d.z, shark ? 1 : 0, C_SEA);
            if (shark || l.random.nextInt(2) == 0) Fight.snd(l, c, "bite", shark ? 1.3 : 0.6, shark ? 0.8 : 1.35);
        });
    }

    // ---------------------------------------------------------------- his moves
    private static void shoal(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 14);
        Net.pose(p, "scatter");
        LivingEntity t = Heaven.target(p, 20, 0.92);
        Vec3 f = p.getLookAngle(), side = Tech.flat(p.getYRot()).cross(new Vec3(0, 1, 0));
        Vec3 to = t != null ? t.getBoundingBox().getCenter() : l.clip(new ClipContext(p.getEyePosition(), p.getEyePosition().add(f.scale(18)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        Manipulation.pool(l, Tech.ground(l, p.position().add(Tech.flat(p.getYRot()).scale(1.7))), 2.6, 18);
        Fight.snd(l, p.position(), "splash", 0.8, 1.2);
        for (int i = 0; i < 7; i++) {
            int n = i;
            Fight.in(3 + i, () -> {
                Vec3 from = Tech.ground(l, p.position().add(Tech.flat(p.getYRot()).scale(1.7)).add(side.scale((n % 3 - 1) * 0.8))).add(0, 0.2, 0), at = t != null && t.isAlive() ? t.getBoundingBox().getCenter() : to;
                int life = Mth.clamp((int) (from.distanceTo(at) / 1.3), 5, 16);
                fish(p, from, t, at, life, n == 6, n == 6 ? 3.4F : 1.15F, false);
                if (n < 6) for (int j = 0; j < 2; j++) Net.cue(l, Net.SWARM, t == null ? 0 : t.getId(), from, at.x - from.x, at.y - from.y, at.z - from.z, life + j, 1000 + l.random.nextInt(999));   // the rest of the shoal, for the eye
            });
        }
    }

    /** Thin and hard, straight out of his hands. */
    private static void jet(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 24);
        Net.pose(p, "jet");
        Fight.in(7, () -> {
            Net.cue(l, Net.JET, p.getId(), p.position(), 0, 0, 16, 14, C_SEA);
            Fight.snd(l, p.position(), "jet", 1.3, 1);
        });
        for (int i = 0; i < 4; i++) Fight.in(9 + i * 3, () -> {
            if (!p.isAlive()) return;
            Vec3 d = p.getLookAngle(), a = p.getEyePosition().add(0, -0.4, 0), end = l.clip(new ClipContext(a, a.add(d.scale(16)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
            double far = end.distanceTo(a);
            for (LivingEntity q : l.getEntitiesOfClass(LivingEntity.class, new AABB(a, end).inflate(1), q -> Fight.foe(p, q))) {
                Vec3 r = q.getBoundingBox().getCenter().subtract(a);
                if (r.subtract(d.scale(Mth.clamp(r.dot(d), 0, far))).length() > 0.8 + q.getBbWidth() / 2 + q.getBbHeight() * 0.2) continue;
                Fight.hold(q, 2, d.multiply(0.55, 0, 0.55).add(0, 0.08, 0));
                Fight.deal(p, q, 2.6F * power(p), his(p));
                q.clearFire();
                Net.cue(l, Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), 1.3, d.x, d.z, 0, C_SEA);
            }
        });
    }

    /** Water all round him. Little gets through it, and nothing that was shot. */
    private static void shell(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 10);
        Net.pose(p, "release");
        SHELLS.put(p.getUUID(), l.getGameTime() + SHELL_FOR);
        p.clearFire();
        Net.cue(l, Net.SHELL, p.getId(), p.position(), 0, 0, 0, SHELL_FOR, C_SEA);
        Fight.snd(l, p.position(), "splash", 1.1, 0.8);
        for (LivingEntity q : Tech.foes(p, p.position(), 3, 2)) Fight.hold(q, 3, q.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.8).add(0, 0.3, 0));
    }

    private static boolean shelled(ServerPlayer p) { return SHELLS.getOrDefault(p.getUUID(), 0L) > p.level().getGameTime(); }

    static float hurt(ServerPlayer p) {
        if (BEACHES.get(p.getUUID()) instanceof Beach v && v.t < BURST + 14) return 0;
        return shelled(p) && !Fight.sure ? 0.25F : inDomain(p) ? 0.6F : 1;
    }

    private static void eel(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 20);
        Net.pose(p, "sic");
        Fight.in(5, () -> {
            Vec3 f = Tech.flat(p.getYRot()), at = Tech.ground(l, p.position().add(f.scale(2.2)));
            LivingEntity t = Heaven.target(p, 13, 0.84);
            Vec3 to = t != null ? t.position() : at.add(f.scale(7)), d = to.subtract(at).multiply(1, 0, 1);
            float len = (float) Mth.clamp(d.length() / 0.80, 7, 17);                                  // it comes down on him
            Vec3 way = d.lengthSqr() < 0.01 ? f : d.normalize(), end = Tech.ground(l, at.add(way.scale(len)));
            Manipulation.serpent(p, 2, at, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) (end.y - at.y), len, 11.5F, 0);
            Fight.snd(l, at, "splash", 1.4, 0.7);
            Fight.snd(l, at, "curse_roar", 0.7, 1.1);
        });
    }

    /** The water runs back to him, with everybody in it, and closes. */
    private static void tow(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 26);
        Net.pose(p, "haul");
        Vec3 f = Tech.flat(p.getYRot()), at = p.position();
        Net.cue(l, Net.TOW, p.getId(), at, p.getYRot(), 0, 13, 22, C_SEA);
        Fight.snd(l, at, "undertow", 1.4, 1);
        Set<LivingEntity> in = new HashSet<>();
        for (int i = 4; i <= 19; i++) Fight.in(i, () -> {
            for (LivingEntity q : Tech.foes(p, p.position(), 13, 3)) {
                Vec3 d = q.position().subtract(at).multiply(1, 0, 1);
                if (!in.contains(q) && d.normalize().dot(f) < 0.55) continue;
                in.add(q);
                Vec3 to = at.add(f.scale(1.9)).subtract(q.position()).multiply(1, 0, 1);
                q.setDeltaMovement(to.scale(Math.min(1, 0.95 / Math.max(0.1, to.length())) * 0.75).add(0, q.onGround() ? 0 : -0.1, 0));
                q.hurtMarked = true;
            }
        });
        Fight.in(21, () -> {
            Vec3 c = at.add(f.scale(1.9)).add(0, 0.9, 0);
            Net.cue(l, Net.SHAKE, 0, c, 0.6, 0, 0, 0, 0);
            Fight.snd(l, c, "splash", 1.5, 0.7);
            for (LivingEntity q : in) {
                if (!q.isAlive() || q.position().distanceTo(c) > 4.4) continue;
                Fight.hold(q, 8, new Vec3(0, 0.45, 0));
                Fight.deal(p, q, 9.6F * power(p), his(p));
                p.heal(p.getMaxHealth() * 0.05F);                                                    // he drinks some of it
                Net.cue(l, Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), 2.2, 0, 0, 1, C_SEA);
            }
        });
    }

    /** As high as a house and as wide as a street. */
    private static void wave(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 40);
        Net.pose(p, "tide");
        Tech.say(p, "wave", C_SEA);
        Fight.snd(l, p.position(), "wave", 2.2, 1);
        Fight.in(12, () -> {
            Vec3 f = Tech.flat(p.getYRot()), side = new Vec3(-f.z, 0, f.x), at = Tech.ground(l, p.position().add(f.scale(1.6)));
            float yaw = p.getYRot();
            Net.cue(l, Net.WAVE, 0, at, yaw, 24, 0, 42, C_SEA);
            Map<LivingEntity, Integer> hit = new HashMap<>();
            for (int i = 1; i <= 34; i++) {
                int t = i;
                Fight.in(i, () -> {
                    double front = reach(t), high = tall(t);
                    Vec3 c = at.add(f.scale(front));
                    if (t % 5 == 0 && t < 30) Net.cue(l, Net.SHAKE, 0, c, 0.5, 0, 0, 0, 0);
                    for (LivingEntity q : l.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(11, 6, 11), q -> Fight.foe(p, q))) {
                        Vec3 d = q.position().subtract(at);
                        double a = d.dot(f), s = Math.abs(d.dot(side));
                        if (a > front + 0.8 || a < front - 3.4 || s > 5.2 + front * 0.09 || d.y > high + 0.5 || d.y < -4) continue;
                        if (hit.putIfAbsent(q, t) == null) {
                            Fight.deal(p, q, 17.5F * power(p), his(p));
                            Net.cue(l, Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), 2.6, f.x, f.z, 1, C_SEA);
                            Fight.snd(l, q.position(), "splash", 1.2, 0.9);
                        } else if ((t - hit.get(q)) % 7 == 0) Fight.deal(p, q, 1.5F * power(p), his(p));
                        q.clearFire();
                        q.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1, false, false));
                        q.setDeltaMovement(f.scale(0.78).add(0, d.y < high * 0.5 ? 0.16 : 0, 0));                  // carried along
                        q.hurtMarked = true;
                    }
                });
            }
        });
    }

    /** How far the wave has run after so many ticks, and how high it stands there. The picture uses the same two. */
    public static double reach(double t) { return 24 * (1 - Math.pow(1 - Mth.clamp(t / 34, 0, 1), 1.35)); }
    public static double tall(double t) { return 5.2 * Mth.clamp(t / 7, 0, 1) * (1 - Math.pow(Mth.clamp((t - 14) / 26, 0, 1), 1.6)); }

    // ---------------------------------------------------------------- Horizon of the Captivating Skandha
    private static void begin(ServerPlayer p, State st) {
        Beach v = new Beach();
        v.caster = p;
        v.level = p.serverLevel();
        v.centre = Tech.ground(v.level, p.position());
        if (p.getY() - v.centre.y > 4) v.centre = p.position();
        BEACHES.put(p.getUUID(), v);
        busy(p, st, BURST + 12);
        Net.cue(v.level, Net.DOMAIN, p.getId(), v.centre, p.getYRot(), RADIUS, 0, 4, C_SEA);
        Net.pose(p, "reef");
        Fight.snd(v.level, v.centre, "still", 1.4, 1.2);
        for (LivingEntity t : Tech.foes(p, v.centre, RADIUS, RADIUS)) if (!Heaven.unseen(t)) Fight.freeze(t, BURST + 4);
    }

    private static Vec3 round(Beach v, LivingEntity e, double r) {
        double a = v.level.random.nextDouble() * Math.PI * 2;
        return e.getBoundingBox().getCenter().add(Math.cos(a) * r, -0.6 + v.level.random.nextDouble() * 3.2, Math.sin(a) * r);
    }

    private static boolean tick(Beach v) {
        ServerPlayer p = v.caster;
        ServerLevel l = v.level;
        int t = ++v.t;
        boolean gone = !p.isAlive() || p.hasDisconnected() || p.level() != l;
        if (gone || t >= END) {
            Tech.burn(p, 300);
            if (gone) Net.cue(l, Net.DOMAIN, p.getId(), v.centre, 0, 0, 0, -1, C_SEA);
            return false;
        }
        if (t < BURST) p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
        if (t == 10) Tech.say(p, "beach", C_SEA);
        if (t == 12) Fight.snd(l, v.centre, "undertow", 1.6, 0.8);
        if (t == BURST) {
            Net.cue(l, Net.SURGE, 0, v.centre, 0, 0, RADIUS, 34, C_SEA);
            Fight.snd(l, v.centre, "wave", 2, 1.2);
            Net.cue(l, Net.SHAKE, 0, v.centre, 0.7, 0, 0, 0, 0);
            v.in.addAll(Tech.foes(p, v.centre, RADIUS, RADIUS));
        }
        if (t == BURST + 1 || t == HUSH) Tech.refresh(p);
        if (t <= BURST || t >= HUSH) return true;
        Limitless.wall(l, v.centre, RADIUS, p, v.in);
        if (t % 46 == 40) Fight.snd(l, v.centre, "surf", 1.4, 0.95 + l.random.nextFloat() * 0.1);
        if ((t - BURST) % 9 != 0) return true;
        int beat = (t - BURST) / 9;
        for (LivingEntity e : List.copyOf(v.in)) if (e.isAlive() && !Heaven.unseen(e)) {          // they are simply already there
            boolean shark = beat % 5 == 0;
            for (int i = 0; i < (shark ? 1 : 2); i++) fish(p, round(v, e, shark ? 6 : 4), e, e.getBoundingBox().getCenter(), shark ? 7 : 5, shark, shark ? 4.4F : 0.95F, true);
        }
        return true;
    }

    /** More of them than anybody could count. */
    private static void swarm(ServerPlayer p, State st, Beach v) {
        ServerLevel l = v.level;
        busy(p, st, 16);
        st.full[Kit.TIDES.ordinal()][SHOAL] = 70;
        st.ready[Kit.TIDES.ordinal()][SHOAL] = l.getGameTime() + 70;
        Net.pose(p, "command");
        Tech.say(p, "swarm", C_SEA);
        Fight.snd(l, p.position(), "splash", 1.5, 0.8);
        Fight.snd(l, p.position(), "swarm", 1.2, 0.7);
        for (LivingEntity e : List.copyOf(v.in)) if (e.isAlive() && !Heaven.unseen(e)) for (int i = 0; i < 12; i++) {
            int n = i;
            Fight.in(8 + i, () -> { if (e.isAlive()) fish(p, round(v, e, n % 6 == 5 ? 7 : 5), e, e.getBoundingBox().getCenter(), 6, n % 6 == 5, n % 6 == 5 ? 2.6F : 0.55F, true); });
        }
    }

    // ---------------------------------------------------------------- time
    static void tick() { BEACHES.values().removeIf(v -> !tick(v)); }

    static void tick(ServerPlayer p, State st) {
        if (!has(p)) return;
        if (p.isInWater()) {                                                                         // it is his element
            p.setAirSupply(p.getMaxAirSupply());
            if (p.tickCount % 40 == 0) p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, false));
        }
        if (!shelled(p)) return;
        for (Projectile q : p.serverLevel().getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(2.2), q -> q.getOwner() != p && q.getDeltaMovement().lengthSqr() > 0.02)) {
            q.setDeltaMovement(q.getDeltaMovement().scale(0.05));
            q.hurtMarked = true;
        }
    }

    static void leave(ServerPlayer p) {
        SHELLS.remove(p.getUUID());
        Beach v = BEACHES.remove(p.getUUID());
        if (v != null) Net.cue(v.level, Net.DOMAIN, p.getId(), v.centre, 0, 0, 0, -1, C_SEA);
    }

    static void clear() {
        BEACHES.clear();
        SHELLS.clear();
    }
}
