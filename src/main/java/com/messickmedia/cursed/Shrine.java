package com.messickmedia.cursed;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import com.messickmedia.cursed.Tech.State;

/** The technique Shrine. Dismantle flies, Cleave needs a touch and fits itself to what it cuts, the web runs through the ground, the fire opens only after both. */
public final class Shrine {
    private Shrine() {}

    public static final String ID = "shrine";
    public static final int DISMANTLE = 0, NET = 1, CLEAVE = 2, WEB = 3, ARROW = 4, WORLD = 5, DOMAIN = 6;
        public static final int RED = 0xFF141E, FIRE = 0xFF7A22;
    /** The domain's clock, in ticks. The client plays the same numbers. */
    public static final int BURST = 46, RISE = 74, TOLL = 112, STORM = 126, HUSH = 250, LAST = 266, FALL = 280, FADE = 300, END = 326;
    private static final ResourceKey<DamageType> CLEAVING = ResourceKey.create(Registries.DAMAGE_TYPE, CursedFlow.id("cleave")), WORLDLY = ResourceKey.create(Registries.DAMAGE_TYPE, CursedFlow.id("world"));

    private static final class Domain {
        ServerPlayer caster;
        ServerLevel level;
        Vec3 centre;
        float yaw;
        int t;
        double radius;
    }

    private static final Map<UUID, Domain> DOMAINS = new HashMap<>();

    public static boolean inDomain(ServerPlayer p) { return DOMAINS.containsKey(p.getUUID()); }

    static boolean open(ServerPlayer p) {
        State st = Tech.state(p);
        long now = p.level().getGameTime();
        return now - st.cut < 600 && now - st.cleft < 600;
    }

    static void cast(ServerPlayer p, State st, int slot) {
        switch (slot) {
            case DISMANTLE -> dismantle(p, st);
            case NET -> net(p, st);
            case CLEAVE -> cleave(p, st);
            case WEB -> web(p, st);
            case ARROW -> arrow(p, st);
            case WORLD -> world(p, st);
            default -> domain(p, st);
        }
    }

    // ---------------------------------------------------------------- helpers
    private static DamageSource by(ServerPlayer p, ResourceKey<DamageType> k) { return p.damageSources().source(k, p); }

    private static float power(ServerPlayer p) { return Fight.data(p).power(); }

    /** Cleave fits its cut to the one it touches: the tougher he is, the deeper it goes. */
    private static float fitted(ServerPlayer p, LivingEntity t, float base, float share) { return base * power(p) + Math.min(t.getMaxHealth() * share, base * 2.2F * power(p)); }

    /** One straight cut hanging in the air, or flying if it has speed. */
    static void line(ServerLevel l, Vec3 at, float yaw, double roll, double len, double width, double speed, int life) { line(l, at, yaw, 0, roll, len, width, speed, life); }

    private static void line(ServerLevel l, Vec3 at, float yaw, double pitch, double roll, double len, double width, double speed, int life) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(l, null, at.x, at.y, at.z, 96, new Net.Cut(at.x, at.y, at.z, yaw, (float) pitch, (float) roll, (float) len, (float) width, (float) speed, life, RED));
    }

    // ---------------------------------------------------------------- Dismantle
    private static void fly(ServerPlayer p, State st, Vec3 from, Vec3 dir, double roll, double width, float damage) {
        ServerLevel l = p.serverLevel();
        float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        Set<LivingEntity> done = new HashSet<>();
        double speed = 3.2;
        Vec3 side = new Vec3(-Mth.cos(yaw * Mth.DEG_TO_RAD), 0, -Mth.sin(yaw * Mth.DEG_TO_RAD)).scale(Math.cos(roll)).add(0, Math.sin(roll), 0);
        line(l, from, yaw, Math.toDegrees(-Math.asin(dir.y)), roll, width, 0.30, speed, 9);
        boolean[] stopped = {false};
        for (int i = 0; i < 9; i++) {
            int n = i;
            Fight.in(i + 1, () -> {
                if (stopped[0]) return;
                Vec3 a = from.add(dir.scale(n * speed)), b = a.add(dir.scale(speed));
                HitResult wall = l.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
                for (LivingEntity t : l.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(width / 2, width / 2, width / 2), q -> Fight.foe(p, q))) {
                    if (done.contains(t)) continue;
                    Vec3 c = t.getBoundingBox().getCenter(), d = c.subtract(from);
                    double off = d.subtract(dir.scale(d.dot(dir))).subtract(side.scale(d.dot(side))).length();      // how far beside the plane of the cut
                    if (off > t.getBbHeight() * 0.6 + 0.3 || Math.abs(d.dot(side)) > width / 2 + t.getBbWidth() / 2 || d.dot(dir) < -0.5) continue;
                    done.add(t);
                    Fight.hold(t, 5, dir.multiply(0.35, 0, 0.35).add(0, 0.16, 0));
                    Fight.deal(p, t, damage * power(p), p.damageSources().playerAttack(p));
                    st.cut = l.getGameTime();
                    st.dirty = true;
                    line(l, c, yaw + 180, roll + (l.random.nextDouble() - 0.5) * 0.3, 3.4 + t.getBbWidth(), 0.26, 0, 9);
                    Net.cue(l, Net.SPARK, t.getId(), c, 0.9, dir.x, dir.z, 0, RED);
                    Fight.snd(l, c, "slice", 1, 0.95 + l.random.nextFloat() * 0.15);
                    Net.cue(l, Net.SHAKE, 0, c, 0.28, 0, 0, 0, 0);
                }
                for (double w = -width / 2; w <= width / 2; w += 0.8) for (double s = 0; s < speed; s += 0.8) Tech.carve(p, BlockPos.containing(a.add(dir.scale(s)).add(side.scale(w))), 2);
                if (wall.getType() == HitResult.Type.BLOCK && !Tech.soft(l, BlockPos.containing(wall.getLocation().add(dir.scale(0.1))), 2)) {
                    stopped[0] = true;
                    line(l, wall.getLocation().subtract(dir.scale(0.12)), yaw, roll, width * 0.9, 0.12, 0, 26);              // the mark it leaves
                    Fight.ground(l, wall.getLocation(), 6, 0.5);
                }
            });
        }
    }

    private static void dismantle(ServerPlayer p, State st) {
        st.busy = p.level().getGameTime() + 8;
        Net.pose(p, "dismantle");
        double roll = (p.getRandom().nextDouble() - 0.5) * 1.1;
        Fight.in(3, () -> {
            if (!p.isAlive()) return;
            Vec3 d = p.getLookAngle();
            Fight.snd(p.serverLevel(), p.position(), "whoosh", 0.9, 1.5);
            fly(p, st, p.getEyePosition().add(0, -0.25, 0).add(d.scale(1.2)), d, roll, 6.4, 5.5F);
            Fight.ground(p.serverLevel(), p.position().add(Tech.flat(p.getYRot()).scale(1.6)), 7, 0.6);
        });
    }

    /** Many at once, crossing: nothing gets between them. */
    private static void net(ServerPlayer p, State st) {
        st.busy = p.level().getGameTime() + 18;
        Net.pose(p, "net");
        for (int i = 0; i < 6; i++) {
            int n = i;
            Fight.in(4 + i * 2 - i / 3, () -> {
                if (!p.isAlive()) return;
                Vec3 d = p.getLookAngle(), side = new Vec3(-d.z, 0, d.x).normalize();
                double k = n % 3 - 1;
                if (n % 2 == 0) Fight.snd(p.serverLevel(), p.position(), "whoosh", 0.9, 1.35 + n * 0.05);
                fly(p, st, p.getEyePosition().add(0, -0.25, 0).add(d.scale(1.2)).add(n < 3 ? new Vec3(0, k * 0.85, 0) : side.scale(k * 1.1)), d, n < 3 ? 0.42 : 1.95, 5.2, 2.7F);
            });
        }
    }

    // ---------------------------------------------------------------- Cleave
    /** He goes through them with an open hand. The cuts open a breath later. */
    private static void cleave(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        st.busy = l.getGameTime() + 24;
        Net.pose(p, "cleave");
        Fight.snd(l, p.position(), "windup", 0.6, 1.6);
        Fight.in(4, () -> {
            if (!p.isAlive()) return;
            Vec3 look = Tech.flat(p.getYRot()), f = look, from = p.position(), end = from;
            LivingEntity first = Tech.foes(p, from.add(look.scale(3)), 3.4, 2.5).stream().filter(t -> t.position().subtract(from).normalize().dot(look) > 0.6).min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
            double go = first == null ? 5 : Math.min(8.5, first.position().subtract(from).horizontalDistance() + 2.6);
            if (first != null) f = first.position().subtract(from).multiply(1, 0, 1).normalize();
            for (double d = 0.5; d <= go; d += 0.5) {
                Vec3 g = Tech.ground(l, from.add(f.scale(d)));
                if (g.y - end.y > 1.3 || g.y - end.y < -3 || !l.noCollision(p, p.getBoundingBox().move(g.subtract(p.position()).add(0, 0.05, 0)))) break;
                end = g.add(0, 0.02, 0);
            }
            Vec3 to = end;
            float yaw = (float) Math.toDegrees(Math.atan2(-f.x, f.z));
            List<LivingEntity> hits = l.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1.7, 1.6, 1.7), t -> Fight.foe(p, t));
            if (first != null && !hits.contains(first)) hits.add(first);                  // no way past it: the hand is enough
            p.teleportTo(l, to.x, to.y, to.z, yaw, 4);
            Fight.snd(l, to, "dash", 1.1, 1);
            Net.cue(l, Net.SHAKE, 0, to, 0.35, 0, 0, 0, 0);
            Fight.ground(l, from, 10, 0.7);
            for (LivingEntity t : hits) Fight.hold(t, 17, new Vec3(0, 0.36, 0));
            Fight.in(12, () -> {
                for (LivingEntity t : hits) {
                    Vec3 c = t.getBoundingBox().getCenter();
                    double z = 2.4 + t.getBbWidth() + t.getBbHeight() * 0.5;
                    for (int i = 0; i < 5; i++) {
                        double a = i * 0.68 + l.random.nextDouble() * 0.5;
                        Fight.in(1 + i / 2, () -> line(l, c, p.getYRot(), a, z, 0.24, 0, 10));
                    }
                }
                Fight.snd(l, to, "slice", 1.1, 0.8);
                if (hits.isEmpty()) return;
                Fight.in(4, () -> {
                    Fight.snd(l, hits.get(0).position(), "cleave", 1.4, 1);
                    Net.cue(l, Net.SHAKE, 0, to, 0.7, 0, 0, 0, 0);
                    Net.cue(l, Net.FRAME, 0, to, 1.4, 0, 0, 2, 0);
                    for (LivingEntity t : hits) {
                        Fight.deal(p, t, fitted(p, t, 7, 0.16F), by(p, CLEAVING));
                        Net.cue(l, Net.SPARK, t.getId(), t.getBoundingBox().getCenter(), 1.7, 0, 0, 1, RED);
                        Fight.ground(l, t.position(), 14, 0.9);
                    }
                    st.cleft = l.getGameTime();
                    st.dirty = true;
                });
            });
        });
    }

    // ---------------------------------------------------------------- Spiderweb
    /** Cleave given to the ground. Everything standing on it is touched. */
    private static void web(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        st.busy = l.getGameTime() + 26;
        Net.pose(p, "web");
        Fight.snd(l, p.position(), "windup", 0.9, 0.8);
        Fight.in(10, () -> {
            if (!p.isAlive()) return;
            Vec3 f = Tech.flat(p.getYRot()), hand = Tech.ground(l, p.position().add(f.scale(1.1)));
            double r = 8;
            Net.cue(l, Net.WEB, 0, hand.add(0, 0.06, 0), r, p.getYRot(), 0, 46, RED);
            Fight.snd(l, hand, "slam", 1.3, 0.9);
            Fight.snd(l, hand, "web", 1.4, 1);
            Net.cue(l, Net.SHAKE, 0, hand, 0.85, 0, 0, 0, 0);
            for (int i = 0; i < 4; i++) {
                double at = i * 2.1, a0 = l.random.nextDouble() * 6.28;
                Fight.in(1 + i, () -> {
                    int n = 3 + (int) at;
                    for (int j = 0; j < n; j++) {
                        double a = a0 + j * 6.283 / n;
                        Vec3 g = Tech.ground(l, hand.add(Math.cos(a) * at, 0, Math.sin(a) * at));
                        if (Math.abs(g.y - hand.y) < 3) Fight.ground(l, g, 4, 0.9);
                    }
                });
            }
            for (LivingEntity t : Tech.foes(p, hand, r, 3)) {
                if (!t.onGround() && t.getY() - hand.y > 1.4) continue;                    // it needs the ground
                int wait = 2 + (int) (t.position().distanceTo(hand) * 0.5);
                Fight.in(wait, () -> {
                    if (!t.isAlive()) return;
                    Fight.hold(t, 6, new Vec3(0, 0.78, 0));
                    for (int i = 0; i < 3; i++) line(l, t.position().add(0, 0.9, 0), p.getYRot(), 1.2 + i * 0.4, 4.4, 0.26, 0, 10);
                    Fight.deal(p, t, fitted(p, t, 5.5F, 0.10F), by(p, CLEAVING));
                    Net.cue(l, Net.SPARK, t.getId(), t.getBoundingBox().getCenter(), 1.3, 0, 0, 0, RED);
                    st.cleft = l.getGameTime();
                    st.dirty = true;
                });
            }
        });
    }

    // ---------------------------------------------------------------- the fire
    private static void arrow(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        st.busy = l.getGameTime() + 36;
        st.cut = st.cleft = -9999;                                                      // it has to be earned again
        Net.pose(p, "arrow");
        Fight.snd(l, p.position(), "fire_draw", 1.3, 1);
        Tech.say(p, "arrow", FIRE);
        Fight.in(28, () -> {
            if (!p.isAlive()) return;
            Vec3 d = p.getLookAngle(), from = p.getEyePosition().add(0, -0.2, 0).add(d.scale(1.3));
            boolean inside = DOMAINS.values().stream().anyMatch(q -> q.caster == p && q.t > TOLL);
            Fight.snd(l, from, "fire_loose", 1.6, 1);
            Net.cue(l, Net.SHAKE, 0, from, 0.55, 0, 0, 0, 0);
            double speed = 2.8;
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(l, null, from.x, from.y, from.z, 128, new Net.Bolt(p.getId(), from.x, from.y, from.z, (float) (d.x * speed), (float) (d.y * speed), (float) (d.z * speed), 26));
            boolean[] over = {false};
            for (int i = 0; i < 26; i++) {
                int n = i;
                Fight.in(i + 1, () -> {
                    if (over[0]) return;
                    Vec3 a = from.add(d.scale(n * speed)), b = a.add(d.scale(speed));
                    HitResult wall = l.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
                    Vec3 stop = wall.getType() == HitResult.Type.BLOCK ? wall.getLocation() : null;
                    LivingEntity hit = l.getEntitiesOfClass(LivingEntity.class, new AABB(a, stop == null ? b : stop).inflate(0.7), t -> Fight.foe(p, t)).stream().min(java.util.Comparator.comparingDouble(t -> t.position().distanceToSqr(a))).orElse(null);
                    if (hit != null) stop = hit.getBoundingBox().getCenter();
                    if (stop == null && n < 25) return;
                    over[0] = true;
                    blast(p, stop == null ? b : stop, inside ? 13 : 7);
                });
            }
        });
    }

    private static void blast(ServerPlayer p, Vec3 at, double r) {
        ServerLevel l = p.serverLevel();
        Vec3 g = Tech.ground(l, at);
        if (at.y - g.y > 6) g = at;
        Net.cue(l, Net.BLAST, p.getId(), g, r, 0, 0, 34, FIRE);
        Net.cue(l, Net.FRAME, 0, g, 2.2, 0, 0, 3, 0);
        Net.cue(l, Net.SHAKE, 0, g, 1, 0, 0, 0, 0);
        Net.cue(l, Net.RING, 0, g.add(0, 0.15, 0), r * 1.9, 0, 0, 14, FIRE);
        Fight.snd(l, g, "fire_blast", 2.6, 1);
        Fight.ground(l, g, 40, 1.6);
        Vec3 c = g;
        for (LivingEntity t : Tech.foes(p, c, r, r * 0.8)) {
            double k = 1 - 0.55 * Math.min(1, t.position().distanceTo(c) / r);
            Vec3 away = t.position().subtract(c).multiply(1, 0, 1).normalize();
            Fight.hold(t, 5, away.scale(0.9 * k).add(0, 0.75 * k, 0));
            t.igniteForSeconds(6);
            Fight.deal(p, t, (float) (17 * k * power(p)), p.damageSources().playerAttack(p));
        }
        int n = (int) Math.min(5, r / 2);
        for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(c).offset(-n, -1, -n), BlockPos.containing(c).offset(n, n, n))) if (b.distToCenterSqr(c) < n * n) Tech.carve(p, b.immutable(), 0.9F);
    }

    // ---------------------------------------------------------------- the cut through the world
    /** A chant, a sign, an aimed hand. Break his stance and it is lost. Nothing stops the cut itself. */
    private static void world(ServerPlayer p, State st) {
        Net.pose(p, "world");
        Fight.snd(p.serverLevel(), p.position(), "chant", 1.3, 1);
        Tech.chant(st, t -> {
            if (t == 4 || t == 22 || t == 40) Tech.say(p, "world." + t / 18, RED);
            if (t == 2) Vow.act(p.serverLevel(), Vow.B_FOLD, p.position(), 0, 0, 0, 66, p.getId());
            if (t > 26 && t % 9 == 0) Net.cue(p.serverLevel(), Net.SHAKE, 0, p.position(), 0.10 + t * 0.004, 0, 0, 0, 0);
            if (t < 62) return false;
            sever(p, st);
            return true;
        });
    }

    private static void sever(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        st.busy = l.getGameTime() + 18;
        Vec3 d = p.getLookAngle(), from = p.getEyePosition().add(0, -0.3, 0);
        float yaw = p.getYRot();
        double roll = 0.10, wide = 26;
        Vec3 side = new Vec3(-Mth.cos(yaw * Mth.DEG_TO_RAD), 0, -Mth.sin(yaw * Mth.DEG_TO_RAD)).scale(Math.cos(roll)).add(0, Math.sin(roll), 0);
        Net.cue(l, Net.FRAME, 0, from, 3, 0, 0, 2, 0);
        Net.cue(l, Net.SHAKE, 0, from, 1, 0, 0, 0, 0);
        Fight.snd(l, from, "world", 2.6, 1);
        for (int i = 0; i < 4; i++) line(l, from.add(d.scale(4 + i * 11)), yaw, roll, wide + i * 8, 0.75 - i * 0.1, 0, 24 + i * 3);
        for (LivingEntity t : l.getEntitiesOfClass(LivingEntity.class, new AABB(from, from.add(d.scale(46))).inflate(wide / 2, 8, wide / 2), q -> Fight.foe(p, q))) {
            Vec3 c = t.getBoundingBox().getCenter(), q = c.subtract(from);
            double ahead = q.dot(d), across = q.dot(side), off = q.subtract(d.scale(ahead)).subtract(side.scale(across)).length();
            if (ahead < 0 || ahead > 46 || Math.abs(across) > wide / 2 || off > t.getBbHeight() * 0.65 + 0.4) continue;
            Fight.hold(t, 14, d.multiply(0.3, 0, 0.3).add(0, 0.3, 0));
            Fight.in(12, () -> {
                if (!t.isAlive()) return;
                Fight.deal(p, t, 25 * power(p), by(p, WORLDLY));
                Net.cue(l, Net.SPARK, t.getId(), t.getBoundingBox().getCenter(), 2.4, 0, 0, 1, RED);
            });
        }
        for (int i = 0; i < 9; i++) {                                                             // the ground gives way along it, further and further off
            Vec3 at = from.add(d.scale(3 + i * 4));
            Fight.in(1 + i / 2, () -> { for (int j = -1; j <= 1; j++) Fight.ground(l, Tech.ground(l, at.add(side.scale(j * 5.5))), 7, 1.3); });
        }
        Fight.in(12, () -> { for (int i = 0; i < 3; i++) line(l, from.add(d.scale(5 + i * 12)), yaw, roll + (i - 1) * 0.03, wide * 1.2, 0.16, 0, 34); });          // it does not close at once
        for (double s = 2; s < 40; s += 0.8) for (double w = -wide / 2; w <= wide / 2; w += 0.8) Tech.carve(p, BlockPos.containing(from.add(d.scale(s)).add(side.scale(w))), 60);
    }

    // ---------------------------------------------------------------- Malevolent Shrine
    private static void domain(ServerPlayer p, State st) {
        Domain d = new Domain();
        d.caster = p;
        d.level = p.serverLevel();
        d.centre = Tech.ground(d.level, p.position());
        d.yaw = p.getYRot();
        d.radius = 24 + 0.4 * Fight.data(p).level;
        DOMAINS.put(p.getUUID(), d);
        st.busy = p.level().getGameTime() + TOLL;
        Net.cue(d.level, Net.DOMAIN, p.getId(), d.centre, d.yaw, 0, 0, 0, RED);
        Net.pose(p, "domain");
        Fight.snd(d.level, d.centre, "still", 1.4, 1);
        for (LivingEntity t : Tech.foes(p, d.centre, d.radius, 14)) Fight.hold(t, BURST + 10, Vec3.ZERO);
    }

    /** No barrier: it reaches as far as it reaches, and whoever gets out of that is out. Cleave for what lives, Dismantle for the rest. */
    private static boolean tick(Domain d) {
        ServerPlayer p = d.caster;
        ServerLevel l = d.level;
        int t = ++d.t;
        boolean gone = !p.isAlive() || p.hasDisconnected() || p.level() != l;
        if (gone || t >= END) {
            Tech.burn(p, 300);                                                          // nobody has his technique right after one
            if (gone) Net.cue(l, Net.DOMAIN, p.getId(), d.centre, d.yaw, 0, 0, -1, RED);
            return false;
        }
        Vec3 f = Tech.flat(d.yaw), gate = d.centre.add(f.scale(18));
        if (t < TOLL - 6) p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
        if (t == 14) Tech.say(p, "domain", RED);
        if (t == 16) Fight.snd(l, d.centre, "orb", 1.2, 1);
        if (t == BURST) {
            Fight.snd(l, d.centre, "ring", 2, 1);
            Net.cue(l, Net.SHAKE, 0, d.centre, 1, 0, 0, 0, 0);
            Fight.ground(l, d.centre.add(f.scale(1.5)), 40, 1.5);
        }
        if (t == BURST + 14) Fight.snd(l, d.centre, "drone", 1.1, 1);
        if (t == RISE) Fight.snd(l, gate, "rise", 2, 1);
        if (t == TOLL) {
            Fight.snd(l, gate, "bell", 2.4, 1);
            Net.cue(l, Net.SHAKE, 0, d.centre, 0.55, 0, 0, 0, 0);
        }
        if (t >= STORM && t < HUSH) {
            List<LivingEntity> in = Tech.foes(p, d.centre, d.radius, 24);
            in.removeIf(Heaven::unseen);
            double k = (t - STORM) / (double) (HUSH - STORM);
            for (int i = 0; i < 1 + (int) (k * 2.4); i++) {
                LivingEntity e = in.isEmpty() || l.random.nextInt(4) == 0 ? null : in.get(l.random.nextInt(in.size()));
                Vec3 at = e != null ? e.getBoundingBox().getCenter() : Tech.ground(l, d.centre.add((l.random.nextDouble() - 0.5) * d.radius * 1.5, 0, (l.random.nextDouble() - 0.5) * d.radius * 1.5)).add(0, 1 + l.random.nextDouble() * 5, 0);
                boolean big = l.random.nextInt(7) == 0;
                line(l, at, l.random.nextFloat() * 360, l.random.nextDouble() * Math.PI, big ? 24 : 6 + l.random.nextDouble() * 8, big ? 0.55 : 0.2 + l.random.nextDouble() * 0.12, 0, big ? 12 : 8);
                if (big) {
                    Net.cue(l, Net.SHAKE, 0, d.centre, 0.3, 0, 0, 0, 0);
                    Fight.ground(l, at.with(Direction.Axis.Y, d.centre.y), 12, 1.2);
                }
                if (e == null) for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(at).offset(-2, -2, -2), BlockPos.containing(at).offset(2, 3, 2))) if (l.random.nextInt(3) == 0) Tech.carve(p, b.immutable(), 2);
            }
            if (t % 4 == 0) Fight.snd(l, d.centre.add(f.scale(6)), "storm", 0.8 + k * 0.5, 0.85 + l.random.nextDouble() * 0.4);
            if (t % 8 == 0) for (LivingEntity e : in) {
                Fight.dealSure(p, e, fitted(p, e, 1.5F, 0.02F), by(p, CLEAVING));
                Net.cue(l, Net.SPARK, e.getId(), e.getBoundingBox().getCenter(), 0.7, 0, 0, 0, RED);
                Tech.state(p).cut = Tech.state(p).cleft = l.getGameTime();                              // both of them land in here, so the fire is open
                Tech.state(p).dirty = true;
            }
        }
        if (t == HUSH) Fight.snd(l, d.centre, "silence", 1.2, 1);
        if (t == HUSH + 12 && !Tech.busy(p)) Net.pose(p, "dismantle");
        if (t == LAST) {
            line(l, d.centre.add(f.scale(9)).add(0, 2, 0), d.yaw, 0.05, 110, 1.3, 0, 26);
            Fight.snd(l, d.centre, "last", 2.2, 1);
            Net.cue(l, Net.FRAME, 0, d.centre, 3, 0, 0, 2, 0);
            for (LivingEntity e : Tech.foes(p, d.centre, d.radius, 24)) if (!Heaven.unseen(e)) Fight.hold(e, FALL - LAST, new Vec3(f.x * 0.5, 0.45, f.z * 0.5));
        }
        if (t == FALL) {
            Fight.snd(l, d.centre, "slam", 2, 0.8);
            Net.cue(l, Net.SHAKE, 0, d.centre, 1, 0, 0, 0, 0);
            for (LivingEntity e : Tech.foes(p, d.centre, d.radius, 24)) {
                if (Heaven.unseen(e)) continue;
                line(l, e.getBoundingBox().getCenter(), p.getYRot(), 0.05, 7, 0.4, 0, 10);
                Fight.dealSure(p, e, fitted(p, e, 11, 0.12F), by(p, CLEAVING));
                Net.cue(l, Net.SPARK, e.getId(), e.getBoundingBox().getCenter(), 2, 0, 0, 1, RED);
                Fight.ground(l, e.position(), 16, 1.2);
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- time
    static void tick() { DOMAINS.values().removeIf(d -> !tick(d)); }

    static float hurt(ServerPlayer p) { return DOMAINS.get(p.getUUID()) instanceof Domain d ? d.t < RISE ? 0 : 0.6F : 1; }

    static void leave(ServerPlayer p) {
        Domain d = DOMAINS.remove(p.getUUID());
        if (d != null) Net.cue(d.level, Net.DOMAIN, p.getId(), d.centre, d.yaw, 0, 0, -1, RED);
    }

    static void clear() { DOMAINS.clear(); }
}
