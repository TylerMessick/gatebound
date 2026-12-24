package com.messickmedia.cursed;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.network.PacketDistributor;

import com.messickmedia.cursed.Tech.State;

/**
 * The technique Private Pure Love Train: doors, balls, and a machine that pays out or does not.
 * Everything he throws comes up in a color, and the color is how much it is worth. Inside his domain the same
 * colors are the omens that turn an empty spin into a scenario, and three of a kind into four minutes and eleven seconds.
 */
public final class Gamble {
    private Gamble() {}

    public static final String ID = "love_train";
    public static final int BALL = 0, ROUGH = 1, GUARD = 2, SLAM = 3, KICK = 4, FEVER = 5, DOMAIN = 6;
    public static final int STEEL = 0, GREEN = 1, RED = 2, GOLD = 3, RAINBOW = 4;
    public static final int[] LAMP = {0xC9D8F0, 0x27F07A, 0xFF2A22, 0xFFB52E, 0xFF6AD5};
    private static final float[] WORTH = {0.85F, 1, 1.25F, 1.6F, 2.4F};
    /** What the machine is showing. */
    public static final int SPIN = 1, SCENE = 2, MISS = 3, LOST = 4, WON = 5;
    /** 4:11, in ticks. */
    public static final int JACKPOT = 5020;
    public static final int BURST = 8, CHANCES = 3, RUN = 84;
    /** How often each scenario pays: Transit Card, Seat Struggle, Potty Emergency, Friday Night Final Train. */
    private static final float[] ODDS = {0, 0.18F, 0.32F, 0.38F, 0.80F};
    private static final double RADIUS = 17;

    private static final class Machine {
        ServerPlayer caster;
        ServerLevel level;
        Vec3 centre;
        int t, phase, left = CHANCES, at, next, best = -1, count, streak, lastKind = -1, lastColor = -1, boost;
        int[] digits = new int[3];
        boolean sure, win;
        final Set<LivingEntity> in = new HashSet<>();
    }

    private static final Map<UUID, Machine> MACHINES = new HashMap<>();
    private static final Map<UUID, Integer> BOOST = new HashMap<>();
    private static int force = -1;

    public static boolean has(ServerPlayer p) { return ID.equals(Fight.data(p).technique); }
    public static boolean inDomain(ServerPlayer p) { return MACHINES.containsKey(p.getUUID()); }
    private static float power(ServerPlayer p) { return Fight.data(p).power(); }

    static int color(RandomSource r) {
        float f = r.nextFloat();
        return f < 0.12F ? STEEL : f < 0.56F ? GREEN : f < 0.85F ? RED : f < 0.985F ? GOLD : RAINBOW;
    }

    static void cast(ServerPlayer p, State st, int slot) {
        switch (slot) {
            case BALL -> ball(p, st);
            case ROUGH -> rough(p, st);
            case GUARD -> guard(p, st);
            case SLAM -> slam(p, st);
            case KICK -> kick(p, st);
            case FEVER -> fever(p, st);
            default -> open(p, st);
        }
    }

    private static void busy(ServerPlayer p, State st, int ticks) { st.busy = p.level().getGameTime() + ticks; }

    // ---------------------------------------------------------------- balls
    private static void launch(ServerPlayer p, Vec3 from, Vec3 v, int color, double size, float damage, int bounces, double pull) {
        ServerLevel l = p.serverLevel();
        Limitless.ORBS.add(new Limitless.Orb(p, 6 + color * 8, from, size) {
            Vec3 go = v;
            int left = bounces;
            LivingEntity last;
            int since;

            @Override
            boolean tick() {
                go = go.add(0, -pull, 0);
                since++;
                Vec3 a = at, b = a.add(go);
                var wall = l.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
                LivingEntity hit = null;
                double best = 99;
                for (LivingEntity t : l.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(size + 0.25), t -> Fight.foe(p, t) && (t != last || since > 6))) {
                    if (t.distanceToSqr(a) < best) {
                        best = t.distanceToSqr(a);
                        hit = t;
                    }
                }
                if (hit != null) {
                    at = hit.getBoundingBox().getCenter().subtract(go.normalize().scale(hit.getBbWidth() / 2));
                    Vec3 f = go.multiply(1, 0, 1).normalize();
                    Fight.hold(hit, 3, f.scale(0.55).add(0, 0.22, 0));
                    Fight.deal(p, hit, damage * WORTH[color] * power(p), p.damageSources().playerAttack(p));
                    Net.cue(l, Net.SPARK, hit.getId(), at, 0.9 + 0.35 * color, f.x, f.z, 1, LAMP[color]);
                    Net.cue(l, Net.SHAKE, 0, at, 0.22 + 0.08 * color, 0, 0, 0, 0);
                    Fight.snd(l, at, "ball_hit", 1, 0.9 + l.random.nextFloat() * 0.2);
                    last = hit;
                    since = 0;
                    LivingEntity to = Tech.foes(p, at, 9, 5).stream().filter(t -> t != last).min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(at))).orElse(null);
                    double fast = Math.max(0.9, go.length() * 0.88);
                    go = to != null ? to.getBoundingBox().getCenter().subtract(at).normalize().scale(fast).add(0, pull * 3, 0) : new Vec3(-go.x * 0.35, 0.42, -go.z * 0.35);
                    return --left > 0;
                }
                if (wall.getType() == HitResult.Type.BLOCK) {
                    var d = wall.getDirection();
                    at = wall.getLocation().add(Vec3.atLowerCornerOf(d.getNormal()).scale(size));
                    go = new Vec3(d.getStepX() != 0 ? -go.x : go.x, d.getStepY() != 0 ? -go.y * 0.72 : go.y, d.getStepZ() != 0 ? -go.z : go.z).scale(0.90);
                    if (go.length() > 0.25) Fight.snd(l, at, "ball", 0.5, 0.95 + l.random.nextFloat() * 0.2);
                    if (--left <= 0) return false;
                } else at = b;
                return age < 70 && go.length() > 0.12;
            }
        });
    }

    private static void ball(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 11);
        Net.pose(p, "ballshot");
        Fight.in(4, () -> {
            if (!p.isAlive()) return;
            int c = omen(p, 0);
            Vec3 d = p.getLookAngle();
            Fight.snd(l, p.position(), "ball_shot", 1, 0.9 + 0.08 * c);
            launch(p, p.getEyePosition().add(0, -0.35, 0).add(d.scale(0.9)), d.scale(1.75).add(0, 0.03, 0), c, 0.27, 5.4F, 5, 0.022);
        });
    }

    private static void fever(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 26);
        Net.pose(p, "fever");
        Fight.snd(l, p.position(), "payout", 1, 1);
        Vec3 a = p.getEyePosition(), b = a.add(p.getLookAngle().scale(13));
        var hit = l.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 c = Tech.ground(l, hit.getLocation());
        for (int i = 0; i < 12; i++) {
            boolean first = i % 3 == 0;
            Fight.in(8 + i * 2, () -> {
                int k = first ? omen(p, 0) : color(l.random);
                double q = l.random.nextDouble() * Math.PI * 2, r = Math.sqrt(l.random.nextDouble()) * 3.4;
                launch(p, c.add(Math.cos(q) * r, 9 + l.random.nextDouble() * 2, Math.sin(q) * r), new Vec3((l.random.nextDouble() - 0.5) * 0.2, -1.1, (l.random.nextDouble() - 0.5) * 0.2), k, 0.30, 3.7F, 4, 0.05);
                Fight.snd(l, c, "ball_shot", 0.5, 0.8 + l.random.nextFloat() * 0.5);
            });
        }
    }

    // ---------------------------------------------------------------- hands
    /** Energy like coarse sandpaper: every blow takes something with it. */
    private static void rough(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 30);
        Net.pose(p, "rough");
        int[] at = {4, 8, 12, 16, 22};
        for (int i = 0; i < 5; i++) {
            boolean last = i == 4;
            Fight.in(at[i], () -> {
                Vec3 f = Tech.flat(p.getYRot());
                p.setDeltaMovement(f.scale(last ? 0.45 : 0.22).add(0, Math.min(0, p.getDeltaMovement().y), 0));
                p.hurtMarked = true;
                Fight.snd(l, p.position(), last ? "whoosh_heavy" : "whoosh", 0.7, 1);
                List<LivingEntity> in = Tech.foes(p, p.position().add(f.scale(1.7)), 2.1, 2.2);
                for (LivingEntity q : in.subList(0, Math.min(4, in.size()))) {
                    Vec3 c = q.getBoundingBox().getCenter().subtract(f.scale(0.3));
                    Fight.hold(q, last ? 8 : 5, last ? f.scale(1.25).add(0, 0.45, 0) : Vec3.ZERO);
                    Fight.deal(p, q, (last ? 5.2F : 2F) * power(p), p.damageSources().playerAttack(p));
                    Net.cue(l, Net.SPARK, q.getId(), c, last ? 2.1 : 1.15, f.x, f.z, last ? 1 : 0, Fight.data(p).color);
                    Fight.in(3, () -> {                                                            // the edge of it, dragged across
                        if (!q.isAlive()) return;
                        Fight.deal(p, q, (last ? 1.6F : 0.7F) * power(p), p.damageSources().playerAttack(p));
                        PacketDistributor.sendToPlayersNear(l, null, c.x, c.y, c.z, 96, new Net.Cut(c.x, c.y, c.z, p.getYRot(), 0, (l.random.nextFloat() - 0.5F) * 2.6F, last ? 3.2F : 1.9F, 0.13F, 0, 7, Fight.data(p).color));
                        Fight.snd(l, c, "scrape", 0.6, 0.9 + l.random.nextFloat() * 0.3);
                    });
                }
                if (in.isEmpty()) return;
                Net.cue(l, Net.SHAKE, 0, p.position(), last ? 0.65 : 0.3, 0, 0, 0, 0);
                Net.cue(l, Net.STOP, p.getId(), p.position(), 0, 0, 0, last ? 6 : 2, 0);
                Fight.snd(l, p.position(), last ? "hit_heavy" : "hit", 1, 0.9 + l.random.nextFloat() * 0.15);
            });
        }
    }

    // ---------------------------------------------------------------- doors
    /** a pair of doors standing at that place, facing that way. mode 0: they run shut on whoever is between; 1: they stay as a wall. */
    private static void doors(ServerLevel l, Vec3 at, float yaw, int mode, double size, int life, int color) { Net.cue(l, Net.DOOR, 0, at, yaw, mode, size, life, color); }

    private static void guard(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 9);
        Net.pose(p, "doorguard");
        int c = omen(p, 1);
        float yaw = p.getYRot();
        Vec3 f = Tech.flat(yaw), at = Tech.ground(l, p.position().add(f.scale(1.9)));
        if (Math.abs(at.y - p.getY()) > 2) at = p.position().add(f.scale(1.9));
        Vec3 stand = at;
        int life = 54 + 10 * c;
        doors(l, stand, yaw, 1, 1.5, life, c);
        Fight.snd(l, stand, "door", 1.1, 0.9);
        for (int i = 3; i < life; i++) Fight.in(i, () -> {
            for (var e : l.getEntities(p, new AABB(stand, stand).inflate(3.4, 4.4, 3.4), e -> e instanceof Projectile q && q.getOwner() != p || e instanceof LivingEntity t && Fight.foe(p, t))) {
                Vec3 d = e.position().subtract(stand);
                double out = d.dot(f), side = Math.abs(d.x * -f.z + d.z * f.x), deep = e instanceof Projectile ? 0.4 + Math.abs(e.getDeltaMovement().dot(f)) : 0.45 + e.getBbWidth() / 2;
                if (side > 2.3 || out > deep || out < -0.5 || d.y > 3.9) continue;                // only from the far side
                if (e.getDeltaMovement().dot(f) > 0.05) continue;
                if (e instanceof Projectile) {
                    if (e.getDeltaMovement().lengthSqr() < 0.05) continue;
                    e.setDeltaMovement(e.getDeltaMovement().scale(-0.25));
                    Fight.snd(l, e.position(), "door_hit", 0.8, 1.2);
                    Net.cue(l, Net.SPARK, 0, e.position(), 0.8, 0, 0, 0, LAMP[c]);
                } else e.setDeltaMovement(f.scale(0.30).add(0, Math.min(0, e.getDeltaMovement().y), 0));
                e.hurtMarked = true;
            }
        });
        st.shield = l.getGameTime() + life;
        st.shieldAt = stand;
        st.shieldWay = f;
    }

    /** Behind his doors nothing from the other side gets to him. */
    static boolean covered(ServerPlayer p, State st, Vec3 from) {
        if (st.shield <= p.level().getGameTime() || from == null || st.shieldAt == null) return false;
        Vec3 me = p.position().subtract(st.shieldAt), it = from.subtract(st.shieldAt), f = st.shieldWay;
        if (me.dot(f) > 0.3 || me.horizontalDistance() > 4 || it.dot(f) < 0.1) return false;
        double k = -me.dot(f) / Math.max(0.01, it.dot(f) - me.dot(f)), side = Math.abs((me.x + (it.x - me.x) * k) * -f.z + (me.z + (it.z - me.z) * k) * f.x);
        if (side > 2.5) return false;
        Fight.snd(p.serverLevel(), st.shieldAt, "door_hit", 1, 0.9 + p.getRandom().nextFloat() * 0.2);
        Net.cue(p.serverLevel(), Net.SHAKE, 0, st.shieldAt, 0.25, 0, 0, 0, 0);
        return true;
    }

    private static void slam(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        LivingEntity t = Heaven.target(p, 15, 0.88);
        busy(p, st, 14);
        Net.pose(p, "doorslam");
        int c = omen(p, 1);
        float yaw = p.getYRot();
        Vec3 at = t != null ? t.position() : Tech.ground(l, p.position().add(Tech.flat(yaw).scale(5)));
        double size = t == null ? 1 : Math.max(1, Math.min(2.2, t.getBbHeight() / 2.3));
        doors(l, at, yaw, 0, size, 40, c);
        Fight.snd(l, at, "door", 1.2, 1.1);
        if (t != null) Fight.freeze(t, 8);
        Fight.in(5, () -> {
            Net.cue(l, Net.SHAKE, 0, at, 0.65, 0, 0, 0, 0);
            Fight.snd(l, at, "door_slam", 1.5, 1);
            for (LivingEntity q : Tech.foes(p, at, 1.5 * size, 3)) {
                Fight.freeze(q, 26);
                Fight.deal(p, q, 8 * WORTH[c] * power(p), p.damageSources().playerAttack(p));
                Net.cue(l, Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), 1.7, 0, 0, 0, LAMP[c]);
            }
        });
    }

    /** From the far end of the platform, with both feet off the ground. */
    private static void kick(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        LivingEntity t = Heaven.target(p, 14, 0.85);
        busy(p, st, 24);
        Net.pose(p, "flykick");
        Vec3 d = t != null ? t.getBoundingBox().getCenter().subtract(p.position().add(0, 0.9, 0)) : p.getLookAngle().multiply(1, 0.3, 1).normalize().scale(9);
        double far = Math.max(0.5, d.length() - 1.1);
        Fight.snd(l, p.position(), "dash", 1, 0.95);
        Fight.ground(l, p.position(), 12, 0.9);
        p.setDeltaMovement(new Vec3(d.x, 0, d.z).normalize().scale(-0.1).add(0, 0.42, 0));
        p.hurtMarked = true;
        for (int i = 5; i < 10; i++) Fight.in(i, () -> {
            p.setDeltaMovement(d.normalize().scale(far / 5 * 1.04));
            p.hurtMarked = true;
            p.fallDistance = 0;
        });
        Fight.in(10, () -> {
            Vec3 f = Tech.flat(p.getYRot());
            p.setDeltaMovement(f.scale(-0.12).add(0, 0.25, 0));
            p.hurtMarked = true;
            boolean any = false;
            for (LivingEntity q : Tech.foes(p, p.position().add(f.scale(1.2)), 2.2, 2.6)) {
                boolean caught = Fight.held(q);                                                    // still between the doors
                Fight.hold(q, 9, f.scale(2.2).add(0, 0.5, 0));
                Fight.deal(p, q, (caught ? 14.5F : 10.5F) * power(p), p.damageSources().playerAttack(p));
                Net.cue(l, Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), caught ? 2.9 : 2.2, f.x, f.z, 1, Fight.data(p).color);
                Net.cue(l, Net.RIPPLE, 0, q.getBoundingBox().getCenter(), f.x, 0.01, f.z, 14, 0xFFFFFF);
                if (caught) Net.cue(l, Net.FRAME, 0, q.position(), 1.4, 0, 0, 0, 0);
                any = true;
            }
            if (!any) return;
            Net.cue(l, Net.STOP, p.getId(), p.position(), 0, 0, 0, 8, 0);
            Net.cue(l, Net.SHAKE, 0, p.position(), 0.85, 0, 0, 0, 0);
            Fight.snd(l, p.position(), "hit_heavy", 1.4, 0.95);
        });
    }

    // ---------------------------------------------------------------- Idle Death Gamble
    /** Something shows its color. Inside the machine that counts. Kind: 0 balls, 1 doors. */
    private static int omen(ServerPlayer p, int kind) {
        int c = force >= 0 ? force : color(p.getRandom());
        Machine m = MACHINES.get(p.getUUID());
        if (m == null || m.phase != SPIN && m.phase != SCENE) return c;
        m.count++;
        m.best = Math.max(m.best, c);
        m.streak = kind == m.lastKind && c == m.lastColor ? m.streak + 1 : 1;
        m.lastKind = kind;
        m.lastColor = c;
        if (m.phase == SPIN && (c == RAINBOW || m.streak >= 4)) m.sure = true;                    // the rainbow never lies; neither do four alike
        show(m, m.phase == SPIN ? 0 : m.phase);
        return c;
    }

    private static void show(Machine m, int phase) {
        var q = new Net.Reel(phase, m.digits.clone(), m.next - m.t, Math.max(0, m.sure ? RAINBOW : m.best), m.at, m.win, m.left, m.boost);
        PacketDistributor.sendToPlayersNear(m.level, null, m.centre.x, m.centre.y, m.centre.z, 96, q);
    }

    private static void open(ServerPlayer p, State st) {
        Machine m = new Machine();
        m.caster = p;
        m.level = p.serverLevel();
        m.centre = Tech.ground(m.level, p.position());
        if (p.getY() - m.centre.y > 4) m.centre = p.position();
        m.boost = BOOST.getOrDefault(p.getUUID(), 0);
        BOOST.remove(p.getUUID());
        MACHINES.put(p.getUUID(), m);
        busy(p, st, 12);
        st.guarded = Math.max(st.guarded, p.level().getGameTime() + 14);
        Net.cue(m.level, Net.DOMAIN, p.getId(), m.centre, p.getYRot(), RADIUS, 0, 2, LAMP[GOLD]);
        Net.pose(p, "gamble");
        Tech.say(p, "gamble", LAMP[GOLD]);
        Fight.snd(m.level, m.centre, "machine", 1.6, 1);
    }

    private static void spin(Machine m) {
        m.phase = SPIN;
        m.next = m.t + (m.boost == 2 ? 26 : 52);
        m.best = m.lastKind = m.lastColor = -1;
        m.count = m.streak = m.at = 0;
        m.sure = m.win = false;
        show(m, SPIN);
        Fight.snd(m.level, m.centre, "reels", 1, m.boost == 2 ? 1.25 : 1);
    }

    private static boolean tick(Machine m) {
        ServerPlayer p = m.caster;
        ServerLevel l = m.level;
        RandomSource r = l.random;
        m.t++;
        if (!p.isAlive() || p.hasDisconnected() || p.level() != l) {
            Net.cue(l, Net.DOMAIN, p.getId(), m.centre, 0, 0, 0, -1, 0);
            return false;
        }
        if (m.t == BURST) {
            m.in.addAll(Tech.foes(p, m.centre, RADIUS, RADIUS));
            // the sure hit of this one: everybody in it knows the rules. That is all it does.
            for (LivingEntity e : m.in) if (e instanceof ServerPlayer q && !Heaven.unseen(q)) for (int i = 0; i < 4; i++) q.sendSystemMessage(Component.translatable("cursedflow.rules." + i).withColor(LAMP[i]));
            Net.cue(l, Net.SHAKE, 0, m.centre, 0.5, 0, 0, 0, 0);
        }
        if (m.t == BURST + 10) spin(m);
        if (m.t > BURST) Limitless.wall(l, m.centre, RADIUS, p, m.in);
        if (m.phase == 0 || m.t < m.next) {
            if (m.phase == SCENE && (m.next - m.t) % 12 == 0) Fight.snd(l, m.centre, "tension", 0.8, 1 + 0.5 * (1 - (m.next - m.t) / (double) RUN));
            return true;
        }
        switch (m.phase) {
            case SPIN -> {
                boolean sure = m.sure || r.nextInt(239) == 0;
                if (m.count == 0 && m.boost != 1 && !sure) {                                       // nothing shown, nothing won
                    m.phase = MISS;
                    m.digits = new int[]{r.nextInt(7), r.nextInt(7), 0};
                    m.digits[2] = (m.digits[1] + 1 + r.nextInt(6)) % 7;
                    if (m.digits[0] == m.digits[1]) m.digits[1] = (m.digits[1] + 3) % 7;
                    m.next = m.t + 30;
                    m.left--;
                    show(m, MISS);
                    return true;
                }
                float f = r.nextFloat();
                m.at = sure ? 4 : switch (Math.max(0, m.best)) { case STEEL -> 1; case GREEN -> f < 0.7F ? 1 : 2; case RED -> f < 0.25F ? 1 : f < 0.6F ? 2 : f < 0.93F ? 3 : 4; default -> f < 0.45F ? 3 : 4; };
                float odds = ODDS[m.at] + Math.min(0.12F, 0.03F * (m.count - 1));
                if (m.boost == 1) odds = Math.max(odds, 0.75F);
                m.win = sure || r.nextFloat() < odds;
                int d = r.nextInt(7);
                if (m.at == 4 && r.nextInt(3) == 0) d = 6;
                m.digits = new int[]{d, d, m.win ? d : (d + (r.nextBoolean() ? 1 : 6)) % 7};              // it misses by one. It always misses by one.
                m.phase = SCENE;
                m.next = m.t + RUN;
                show(m, SCENE);
                for (LivingEntity e : m.in) if (e instanceof ServerPlayer q) q.displayClientMessage(Component.translatable("cursedflow.scene." + m.at).withColor(LAMP[Math.max(0, m.best)]), true);
                Tech.say(p, "scene." + m.at, LAMP[m.sure ? RAINBOW : Math.max(0, m.best)]);
                Fight.snd(l, m.centre, "riichi", 1.3, 0.9 + 0.08 * m.at);
            }
            case SCENE -> {
                if (!m.win) {
                    m.phase = LOST;
                    m.left--;
                    m.next = m.t + 26;
                    show(m, LOST);
                    Fight.snd(l, m.centre, "fail", 1.2, 1);
                    return true;
                }
                m.phase = WON;
                m.next = m.t + 34;
                show(m, WON);
                jackpot(p, m.digits[0] + 1);
            }
            case WON -> {
                close(m);
                return false;
            }
            default -> {
                if (m.left > 0) {
                    spin(m);
                    return true;
                }
                close(m);
                Tech.burn(p, 260);
                return false;
            }
        }
        return true;
    }

    private static void close(Machine m) { Net.cue(m.level, Net.DOMAIN, m.caster.getId(), m.centre, 0, 0, 0, -2, 0); }

    /** Three of a kind: more energy than his body can hold for as long as the song lasts. */
    static void jackpot(ServerPlayer p, int digit) {
        ServerLevel l = p.serverLevel();
        Sorcerer s = Fight.data(p);
        State st = Tech.state(p);
        s.jackpot = JACKPOT;
        s.lucky = digit;
        s.energy = s.max();
        s.dirty = true;
        st.dirty = true;
        st.guarded = Math.max(st.guarded, l.getGameTime() + 24);
        Net.pose(p, "jackpot");
        Tech.say(p, "jackpot", LAMP[GOLD]);
        Fight.snd(l, p.position(), "jackpot", 1.8, 1);
        Net.cue(l, Net.FRAME, 0, p.position(), 2.4, 0, 0, 5, 0);
        Net.cue(l, Net.SHAKE, 0, p.position(), 0.9, 0, 0, 0, 0);
        Net.cue(l, Net.SPARK, 0, p.position().add(0, 1.1, 0), 4.2, 0, 0, 1, LAMP[GOLD]);
        Fight.ground(l, p.position(), 26, 1.2);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, Net.look(p, s));
    }

    static void tick(ServerPlayer p, State st) {
        Sorcerer s = Fight.data(p);
        if (s.jackpot <= 0) return;
        s.jackpot--;
        if (!has(p) || !p.isAlive()) s.jackpot = 0;
        s.energy = s.max();                                                                     // there is always more
        if (s.jackpot % 5 == 0) {
            if (p.getHealth() < p.getMaxHealth()) p.heal(p.getMaxHealth() * 0.025F);            // his body mends itself before it knows it was hurt
            s.dirty = true;
        }
        if (s.jackpot % 40 == 0) for (var e : List.copyOf(p.getActiveEffects())) if (!e.getEffect().value().isBeneficial()) p.removeEffect(e.getEffect());
        if (s.jackpot > 0) return;
        if (!has(p) || !p.isAlive()) return;
        // the music stops, and the doors are open again
        BOOST.put(p.getUUID(), s.lucky % 2 == 1 ? 1 : 2);
        st.ready[Kit.LOVE_TRAIN.ordinal()][DOMAIN] = 0;
        st.dirty = true;
        Tech.say(p, s.lucky % 2 == 1 ? "odd" : "even", LAMP[GOLD]);
        Fight.snd(p.serverLevel(), p.position(), "door", 1, 1);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, Net.look(p, s));
    }

    // ---------------------------------------------------------------- time
    static void tick() { MACHINES.values().removeIf(m -> !tick(m)); }

    static void leave(ServerPlayer p) {
        Machine m = MACHINES.remove(p.getUUID());
        if (m != null) Net.cue(m.level, Net.DOMAIN, p.getId(), m.centre, 0, 0, 0, -1, 0);
        BOOST.remove(p.getUUID());
    }

    static void clear() {
        MACHINES.clear();
        BOOST.clear();
    }

    /** For the test film: which color comes up, -1 = chance. */
    public static void film(int color) { force = color; }
    public static int boost(ServerPlayer p) { return BOOST.getOrDefault(p.getUUID(), 0); }
}
