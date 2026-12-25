package com.messickmedia.cursed;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.Tech.State;
import com.messickmedia.cursed.curse.Shade;

/** Disaster Plants. Wood out of nothing, seeds that eat cursed energy, and a field of flowers that makes one forget what the fight was about. */
public final class Plants {
    private Plants() {}

    public static final String ID = "disaster_plants";
    public static final int BALL = 0, BUDS = 1, ROOTS = 2, FIELD = 3, RIDE = 4, BLOOM = 5, DOMAIN = 6;
    public static final int B_BALL = 20, B_ROOTS = 21, B_FLOWERS = 22, B_RIDE = 23, B_BLOOM = 24, B_LATCH = 25, B_SEA = 26, B_SPIKE = 27;
    public static final int C_WOOD = 0xA8D672, LOOSE = 8, RIDE_FOR = 17, GATHER = 28, FIELD_FOR = 150, LATCH_FOR = 200;
    public static final double ROOTS_FAR = 17, BLOOM_FAR = 24, FIELD_R = 7;

    private static final class Bud { ServerPlayer owner; long until, next; int many; }

    private static final Map<LivingEntity, Bud> LATCHED = new WeakHashMap<>();
    private static final Map<Mob, Long> CALM = new WeakHashMap<>();
    private static final Map<UUID, Long> HIDDEN = new HashMap<>();

    public static boolean has(ServerPlayer p) { return ID.equals(Fight.data(p).technique); }
    private static float power(ServerPlayer p) { return Fight.data(p).power(); }
    private static void busy(ServerPlayer p, State st, int ticks) { st.busy = p.level().getGameTime() + ticks; }
    private static DamageSource his(ServerPlayer p) { return p.damageSources().playerAttack(p); }
    private static float yaw(Vec3 d) { return (float) Math.toDegrees(Math.atan2(-d.x, d.z)); }
    private static void spark(ServerPlayer p, LivingEntity q, double size, int style) { Vec3 f = Tech.flat(p.getYRot()); Net.cue(p.serverLevel(), Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), size, f.x, f.z, style, C_WOOD); }

    static void cast(ServerPlayer p, State st, int slot) {
        switch (slot) {
            case BALL -> ball(p, st);
            case BUDS -> buds(p, st);
            case ROOTS -> roots(p, st);
            case FIELD -> field(p, st);
            case RIDE -> ride(p, st);
            case BLOOM -> bloom(p, st);
            default -> domain(p, st);
        }
        if (Realm.open(p) && has(p) && slot != DOMAIN) {                                             // everything here grows for him
            int k = Kit.PLANTS.ordinal();
            st.full[k][slot] = Math.max(14, st.full[k][slot] / 4);
            st.ready[k][slot] = p.level().getGameTime() + st.full[k][slot];
            st.dirty = true;
        }
    }

    /** How far the ball has flown after so many ticks. */
    public static double flown(double t) { return Math.max(0, t - LOOSE) * 1.25; }

    /** Woven wood, as big as a man. Where it stops it bursts into thorns. */
    private static void ball(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 16);
        Net.pose(p, "woodball");
        Fight.snd(l, p.position(), "wood", 1, 1.2);
        Fight.in(3, () -> {
            LivingEntity t = Heaven.target(p, 20, 0.90);
            Vec3 a = p.getEyePosition().add(0, 0.5, 0).add(Tech.flat(p.getYRot()).scale(1.0));
            Vec3 to = t != null ? t.getBoundingBox().getCenter() : l.clip(new ClipContext(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(19)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation(), d = to.subtract(a);
            int land = LOOSE + (int) Math.ceil(d.length() / 1.25);
            Vow.act(l, B_BALL, a, yaw(d), d.horizontalDistance(), d.y, land + 26, p.getId());
            Fight.in(LOOSE, () -> Fight.snd(l, a, "whoosh_heavy", 1.1, 0.9));
            Fight.in(land, () -> {
                Fight.snd(l, to, "wood", 1.7, 0.8);
                Fight.snd(l, to, "slam", 1, 1.2);
                Net.cue(l, Net.SHAKE, 0, to, 0.4, 0, 0, 0, 0);
                for (LivingEntity q : l.getEntitiesOfClass(LivingEntity.class, new AABB(to, to).inflate(3), q -> Fight.foe(p, q) && q.getBoundingBox().getCenter().distanceTo(to) < 2.9 + q.getBbWidth() / 2)) {
                    Vec3 w = q.position().subtract(to).multiply(1, 0, 1).normalize();
                    Fight.hold(q, 13, w.scale(0.35).add(0, 0.12, 0));                              // on the thorns for a moment
                    Fight.deal(p, q, 6.0F * power(p), his(p));
                    spark(p, q, 1.9, 1);
                }
            });
        });
    }

    // ---------------------------------------------------------------- what eats energy
    private static void buds(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 16);
        Net.pose(p, "scatter");
        LivingEntity t = Heaven.target(p, 20, 0.88);
        Vec3 f = Tech.flat(p.getYRot()), side = new Vec3(-f.z, 0, f.x);
        for (int i = 0; i < 5; i++) {
            int n = i;
            Fight.in(4 + i * 2, () -> {
                Vec3 from = p.getEyePosition().add(f.scale(0.7)).add(side.scale((n - 2) * 0.35)).add(0, 0.2, 0), to = t != null && t.isAlive() ? t.getBoundingBox().getCenter() : from.add(p.getLookAngle().scale(16));
                int life = Mth.clamp((int) (from.distanceTo(to) / 1.35), 4, 15);
                Net.cue(l, Net.SWARM, t == null ? 0 : t.getId(), from, to.x - from.x, to.y - from.y, to.z - from.z, life, 3000 + l.random.nextInt(999));
                Fight.snd(l, from, "bud", 0.8, 0.9 + 0.08 * n);
                Fight.in(life, () -> {
                    LivingEntity q = t != null && t.isAlive() ? t : l.getEntitiesOfClass(LivingEntity.class, new AABB(to, to).inflate(1.4), e -> Fight.foe(p, e)).stream().findFirst().orElse(null);
                    if (q == null) return;
                    Fight.deal(p, q, 0.9F * power(p), his(p));
                    spark(p, q, 0.8, 0);
                    latch(p, q);
                });
            });
        }
    }

    static void latch(ServerPlayer p, LivingEntity q) {
        Bud b = LATCHED.computeIfAbsent(q, k -> new Bud());
        long now = q.level().getGameTime();
        if (b.until < now) b.many = 0;
        if (b.many == 0) Vow.act(p.serverLevel(), B_LATCH, q.position(), 0, q.getBbHeight(), q.getBbWidth(), LATCH_FOR, q.getId());
        b.owner = p;
        b.until = now + LATCH_FOR;
        b.many = Math.min(6, b.many + 1);
    }

    /** The more he uses, the deeper they go. */
    static void used(LivingEntity q) {
        Bud b = LATCHED.get(q);
        long now = q.level().getGameTime();
        if (b == null || b.until < now || b.next > now || !b.owner.isAlive() || b.owner.level() != q.level()) return;
        b.next = now + 14;
        Fight.in(1, () -> {
            if (!q.isAlive()) return;
            Fight.dealSure(b.owner, q, 0.75F * b.many * power(b.owner), his(b.owner));
            Fight.snd((ServerLevel) q.level(), q.position(), "bud", 1.2, 0.6);
            spark(b.owner, q, 1.4, 0);
        });
    }

    private static void feed(LivingEntity q, Bud b) {
        ServerPlayer p = b.owner;
        if (q instanceof ServerPlayer o && !o.isCreative()) {
            Sorcerer s = Fight.data(o);
            s.energy = Math.max(0, s.energy - 2.2F * b.many);
            s.dirty = true;
        }
        Fight.deal(p, q, 0.16F * b.many * power(p), his(p));
        Sorcerer s = Fight.data(p);
        s.energy = Math.min(s.max(), s.energy + 0.9F * b.many);
        s.dirty = true;
    }

    // ---------------------------------------------------------------- wood
    /** They run under the ground, and come up wherever somebody stands. */
    private static void roots(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 24);
        Net.pose(p, "rootcall");
        Fight.in(8, () -> {
            Vec3 f = Tech.flat(p.getYRot()), at = Tech.ground(l, p.position().add(f.scale(1.4)));
            Vow.act(l, B_ROOTS, at, p.getYRot(), ROOTS_FAR, 0, 46, l.random.nextInt(9999));
            Fight.snd(l, at, "wood", 1.8, 0.7);
            Net.cue(l, Net.SHAKE, 0, at, 0.5, 0, 0, 0, 0);
            Set<LivingEntity> hit = new HashSet<>();
            for (int i = 0; i <= ROOTS_FAR; i++) {
                double x = i;
                Fight.in(1 + (int) (x / 1.3), () -> {
                    Vec3 c = Tech.ground(l, at.add(f.scale(x)));
                    if ((int) x % 3 == 0) Fight.ground(l, c, 9, 1);
                    for (LivingEntity q : Tech.foes(p, c, 1.7, 3)) {
                        if (!hit.add(q)) continue;
                        Fight.hold(q, 7, f.scale(0.45).add(0, 0.85, 0));
                        Fight.deal(p, q, 8.4F * power(p), his(p));
                        spark(p, q, 2.1, 1);
                        Fight.snd(l, q.position(), "hit_heavy", 0.9, 0.9);
                    }
                });
            }
        });
    }

    /** Nobody in it wants to hurt anybody any more. */
    private static void field(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 18);
        Net.pose(p, "release");
        LivingEntity t = Heaven.target(p, 14, 0.8);
        Vec3 at = Tech.ground(l, t != null ? t.position() : p.position().add(Tech.flat(p.getYRot()).scale(5)));
        Vow.act(l, B_FLOWERS, at, 0, FIELD_R, 0, FIELD_FOR, l.random.nextInt(9999));
        Fight.snd(l, at, "bloom", 1.4, 1);
        for (int i = 10; i < FIELD_FOR - 10; i += 10) Fight.in(i, () -> calm(p, at, FIELD_R));
    }

    static void calm(ServerPlayer p, Vec3 at, double r) {
        for (LivingEntity q : Tech.foes(p, at, r, 4)) {
            if (q instanceof Shade s && s.kind() >= Shade.GENERAL) continue;                          // there is nothing in it to calm
            q.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 24, 1, false, false));
            q.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 24, 2, false, false));
            if (q instanceof Mob m) {
                CALM.put(m, m.level().getGameTime() + 24);
                m.setTarget(null);
                m.getNavigation().stop();
            }
        }
    }

    /** Where the root carries him: ahead and up, as a part of the whole way. The picture uses the same. */
    public static double[] way(double u, double far, double dy) { return new double[]{far * u, dy * u + 3.1 * Math.sin(Math.PI * Mth.clamp(u, 0, 1))}; }

    private static void ride(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, RIDE_FOR + 2);
        Net.pose(p, "rootride");
        Vec3 f = Tech.flat(p.getYRot()), at = p.position(), e = p.getEyePosition();
        double far = Math.max(1, Math.min(13, l.clip(new ClipContext(e, e.add(f.scale(14)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation().distanceTo(e) - 0.8));
        Vec3 end = Tech.ground(l, at.add(f.scale(far)));
        double dy = Mth.clamp(end.y - at.y, -6, 3);
        st.guarded = Math.max(st.guarded, l.getGameTime() + RIDE_FOR);
        HIDDEN.put(p.getUUID(), l.getGameTime() + 60);
        Vow.act(l, B_RIDE, at, p.getYRot(), far, dy, 48, p.getId());
        Fight.snd(l, at, "wood", 1.2, 1.1);
        for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), m -> m.getTarget() == p)) m.setTarget(null);
        for (int i = 1; i <= RIDE_FOR; i++) {
            double u = i / (double) RIDE_FOR;
            Fight.in(i, () -> {
                double[] w = way(u, far, dy);
                Vec3 v = at.add(f.scale(w[0])).add(0, w[1], 0).subtract(p.position());
                p.setDeltaMovement(v.scale(Math.min(1, 1.9 / Math.max(0.01, v.length()))));
                p.hurtMarked = true;
                p.fallDistance = 0;
            });
        }
        Fight.in(RIDE_FOR + 1, () -> {
            p.fallDistance = 0;
            Vec3 c = p.position();
            Fight.snd(l, c, "slam", 1, 1.1);
            Fight.ground(l, c, 18, 1.2);
            for (LivingEntity q : Tech.foes(p, c, 3, 2)) {
                Fight.hold(q, 4, q.position().subtract(c).multiply(1, 0, 1).normalize().scale(0.7).add(0, 0.4, 0));
                Fight.deal(p, q, 4.4F * power(p), his(p));
                spark(p, q, 1.6, 0);
            }
        });
    }

    /** What lives around him gives itself up to the flower, and the flower looks at somebody. */
    private static void bloom(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, GATHER + 24);
        Net.pose(p, "bloombeam");
        Tech.say(p, "bloom", C_WOOD);
        Fight.snd(l, p.position(), "bloom", 1.6, 0.8);
        int green = 0;
        BlockPos o = p.blockPosition();
        for (BlockPos b : BlockPos.betweenClosed(o.offset(-7, -3, -7), o.offset(7, 5, 7))) {
            var s = l.getBlockState(b);
            if (s.is(BlockTags.LEAVES) || s.getBlock() instanceof BushBlock || s.getBlock() instanceof LeavesBlock || s.getBlock() instanceof BonemealableBlock && !s.isAir()) green++;
        }
        float much = 1 + 0.45F * Mth.clamp((Realm.open(p) ? 400 : green) / 200F, 0, 1);
        Vow.act(l, B_BLOOM, p.position(), much, 0, 0, GATHER + 26, p.getId());
        Fight.in(GATHER, () -> { Fight.snd(l, p.position(), "beam", 2, 1.25); Net.cue(l, Net.SHAKE, 0, p.position(), 0.7, 0, 0, 0, 0); });
        for (int i = GATHER + 1; i <= GATHER + 16; i += 5) Fight.in(i, () -> {
            if (!p.isAlive()) return;
            Vec3 d = p.getLookAngle(), a = p.getEyePosition().add(0, -0.3, 0), end = l.clip(new ClipContext(a, a.add(d.scale(BLOOM_FAR)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
            double far = end.distanceTo(a);
            for (LivingEntity q : l.getEntitiesOfClass(LivingEntity.class, new AABB(a, end).inflate(2), q -> Fight.foe(p, q))) {
                Vec3 r = q.getBoundingBox().getCenter().subtract(a);
                if (r.subtract(d.scale(Mth.clamp(r.dot(d), 0, far + 1))).length() > 1.3 + q.getBbWidth() / 2 + q.getBbHeight() * 0.25) continue;
                Fight.hold(q, 5, d.multiply(0.8, 0, 0.8).add(0, 0.2, 0));
                Fight.deal(p, q, 5.0F * much * power(p), his(p));
                spark(p, q, 1.8, 1);
            }
        });
    }

    // ---------------------------------------------------------------- Ceremonial Sea of Light
    private static void domain(ServerPlayer p, State st) {
        Realm.begin(p, st, 7, 0xD8F0A0, "grove", "sea", 13, r -> {
            Vow.act(r.level, B_SEA, r.centre, p.getYRot(), Realm.RADIUS, 0, Realm.HUSH - Realm.BURST + 10, 5);
            Fight.snd(r.level, r.centre, "bloom", 2.2, 0.8);
            Fight.snd(r.level, r.centre, "wood", 1.6, 0.6);
        }, (r, e, n) -> {
            Vec3 c = Tech.ground(r.level, e.position());
            Vow.act(r.level, B_SPIKE, c, r.level.random.nextFloat() * 360, 0, 0, 30, r.level.random.nextInt(9999));
            Fight.in(3, () -> {
                if (!e.isAlive()) return;
                Fight.hold(e, 5, new Vec3(0, n % 4 == 0 ? 0.5 : 0.12, 0));
                Fight.dealSure(p, e, 4.3F * power(p), his(p));
                latch(p, e);
                Fight.snd(r.level, e.position(), "wood", 0.9, 1.2);
                spark(p, e, 1.5, n % 4 == 0 ? 1 : 0);
            });
            if (n % 3 == 0 && e instanceof Mob m) m.setTarget(null);
            p.heal(p.getMaxHealth() * 0.01F);
        });
    }

    // ---------------------------------------------------------------- time
    static void tick() {
        LATCHED.entrySet().removeIf(q -> {
            LivingEntity e = q.getKey();
            Bud b = q.getValue();
            long now = e.level().getGameTime();
            if (!e.isAlive() || b.until < now || b.owner.hasDisconnected() || b.owner.level() != e.level()) return true;
            if (now % 20 == 0) feed(e, b);
            return false;
        });
    }

    static void tick(ServerPlayer p, State st) {
        if (!has(p)) return;
        if (p.tickCount % 60 == 0 && p.onGround() && p.serverLevel().getBlockState(p.getOnPos()).is(BlockTags.DIRT)) p.heal(p.getMaxHealth() * 0.02F);      // it is where he comes from
        if (HIDDEN.getOrDefault(p.getUUID(), 0L) > p.level().getGameTime() && p.tickCount % 5 == 0) for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), m -> m.getTarget() == p && m.distanceTo(p) > 6)) m.setTarget(null);
    }

    /** Hard as old wood, and it burns like it. */
    static float feels(ServerPlayer p, DamageSource by) { return !has(p) ? 1 : by.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) ? 1.45F : 0.84F; }

    /** It has forgotten who it was after. */
    static boolean calmed(LivingEntity m) { return CALM.getOrDefault(m, 0L) > m.level().getGameTime(); }

    static void leave(ServerPlayer p) {
        HIDDEN.remove(p.getUUID());
        LATCHED.values().removeIf(b -> b.owner == p);
    }

    static void clear() {
        LATCHED.clear();
        CALM.clear();
        HIDDEN.clear();
    }

    public static boolean film(LivingEntity e) { return LATCHED.containsKey(e); }
}
