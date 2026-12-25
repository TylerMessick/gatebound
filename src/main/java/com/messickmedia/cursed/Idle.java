package com.messickmedia.cursed;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import com.messickmedia.cursed.Tech.State;
import com.messickmedia.cursed.curse.Remade;

/**
 * The technique Idle Transfiguration: he touches the soul, and the body follows. His own is clay to him, others' he keeps
 * in his pocket. Only what reaches the soul really hurts him.
 */
public final class Idle {
    private Idle() {}

    public static final String ID = "idle_transfiguration";
    public static final int TOUCH = 0, BLADE = 1, RESHAPE = 2, SOULS = 3, REPEL = 4, ISOMER = 5, DOMAIN = 6;
    /** What a move uses up of the souls he carries. */
    public static final int[] NEEDS = {0, 0, 0, 1, 3, 2, 0};
    public static final int MOST = 10, C_SOUL = 0x86A4FF;
    public static final int P_BURST = 30, P_HUSH = 190, P_FADE = 196, P_END = 220, FORM = 800;
    private static final double RADIUS = 17;
    private static final ResourceKey<DamageType> TOUCHED = ResourceKey.create(Registries.DAMAGE_TYPE, CursedFlow.id("transfigured"));

    private static final class Mark { int count; long until; }

    private static final class Palms {
        ServerPlayer caster;
        ServerLevel level;
        Vec3 centre;
        int t;
        final Set<LivingEntity> in = new HashSet<>();
    }

    private static final Map<LivingEntity, Mark> MARKS = new HashMap<>();
    private static final Map<UUID, Palms> PALMS = new HashMap<>();

    public static boolean has(ServerPlayer p) { return ID.equals(Fight.data(p).technique); }
    public static boolean inDomain(ServerPlayer p) { return PALMS.containsKey(p.getUUID()); }
    private static float power(ServerPlayer p) { return Fight.data(p).power(); }
    private static void busy(ServerPlayer p, State st, int ticks) { st.busy = p.level().getGameTime() + ticks; }

    /** Which moves he has too few souls for. */
    static int shut(Sorcerer s) {
        int m = 0;
        for (int i = 0; i < NEEDS.length; i++) if (s.souls < NEEDS[i]) m |= 1 << i;
        return m;
    }

    private static void spend(ServerPlayer p, int n) {
        if (p.isCreative()) return;
        Sorcerer s = Fight.data(p);
        s.souls = Math.max(0, s.souls - n);
        Tech.refresh(p);
    }

    static void cast(ServerPlayer p, State st, int slot) {
        switch (slot) {
            case TOUCH -> touch(p, st);
            case BLADE -> blade(p, st);
            case RESHAPE -> { if (Fight.data(p).zone > 0 && Fight.data(p).form <= 0) form(p, st); else reshape(p, st); }
            case SOULS -> souls(p, st);
            case REPEL -> repel(p, st);
            case ISOMER -> isomer(p, st);
            default -> open(p, st);
        }
    }

    // ---------------------------------------------------------------- the soul
    /** Hands on the soul. The third time, the body cannot remember what it was. */
    private static void soul(ServerPlayer p, LivingEntity t, float damage, int marks, boolean sure) {
        if (Heaven.unseen(t) && sure) return;
        ServerLevel l = p.serverLevel();
        long now = l.getGameTime();
        Mark m = MARKS.computeIfAbsent(t, k -> new Mark());
        if (m.until < now) m.count = 0;
        m.count += marks;
        m.until = now + 200;
        boolean over = m.count >= 3;
        if (over) m.count = 0;
        Vec3 c = t.getBoundingBox().getCenter();
        float d = damage * power(p) + (over ? Math.min(t.getMaxHealth() * 0.10F, 9 * power(p)) : 0);
        DamageSource by = p.damageSources().source(TOUCHED, p);
        if (sure) Fight.dealSure(p, t, d, by);
        else Fight.deal(p, t, d, by);
        Net.cue(l, Net.WARP, t.getId(), c, over ? 1 : 0.35 + 0.2 * m.count, 0, 0, over ? 34 : 22, C_SOUL);
        Net.cue(l, Net.SPARK, t.getId(), c, over ? 2.8 : 1.4, 0, 0, 1, C_SOUL);
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, over ? 60 : 24, over ? 3 : 1, false, false));
        if (!over) return;
        Fight.hold(t, 16, new Vec3(0, 0.3, 0));
        Net.cue(l, Net.SHAKE, 0, c, 0.6, 0, 0, 0, 0);
        Net.cue(l, Net.RIPPLE, 0, c, 0.01, 1, 0.01, 16, C_SOUL);
        Fight.snd(l, c, "soul_break", 1.3, 1);
    }

    private static void touch(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        LivingEntity t = Heaven.target(p, 6.5, 0.75);
        busy(p, st, 16);
        Net.pose(p, "soultouch");
        Fight.snd(l, p.position(), "whoosh", 0.7, 0.8);
        Vec3 f = Tech.flat(p.getYRot());
        if (t != null) {
            Vec3 d = t.position().subtract(p.position()).multiply(1, 0, 1);
            double far = Math.max(0, d.length() - 1.5 - t.getBbWidth() / 2);
            for (int i = 2; i < 6; i++) Fight.in(i, () -> {
                p.setDeltaMovement(d.normalize().scale(far / 4).add(0, Math.min(0.02, p.getDeltaMovement().y), 0));
                p.hurtMarked = true;
            });
        }
        Fight.in(6, () -> {
            LivingEntity q = t != null && t.isAlive() && t.distanceTo(p) < 3.6 + t.getBbWidth() ? t : Heaven.target(p, 3.4, 0.6);
            if (q == null) return;
            Fight.hold(q, 9, f.scale(0.35).add(0, 0.12, 0));
            Fight.snd(l, q.position(), "soul_touch", 1.1, 1);
            Net.cue(l, Net.STOP, p.getId(), p.position(), 0, 0, 0, 6, 0);
            soul(p, q, 6.2F, 1, false);
        });
    }

    // ---------------------------------------------------------------- his own body
    private static void blade(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 20);
        Net.pose(p, "armblade");
        Fight.snd(l, p.position(), "flesh", 1, 1.1);
        Fight.in(8, () -> {
            Vec3 f = Tech.flat(p.getYRot()), at = p.position().add(f.scale(1.4)).add(0, 1.2, 0);
            Net.cue(l, Net.SLASH, 0, at, 0.16, 5.2, p.getYRot(), 10, 0xE8EEF6);
            Fight.snd(l, at, "cleave", 0.7, 1.35);
            for (LivingEntity q : Tech.foes(p, p.position(), 5.8, 2.4)) {
                Vec3 d = q.position().subtract(p.position()).multiply(1, 0, 1);
                if (d.length() > 1.4 && d.normalize().dot(f) < 0.15) continue;
                Fight.hold(q, 7, f.scale(0.7).add(0, 0.28, 0));
                Fight.deal(p, q, 8.6F * power(p), p.damageSources().playerAttack(p));
                Vec3 c = q.getBoundingBox().getCenter();
                PacketDistributor.sendToPlayersNear(l, null, c.x, c.y, c.z, 96, new Net.Cut(c.x, c.y, c.z, p.getYRot(), 0, 0.2F, 3.6F, 0.24F, 0, 8, 0xD8E2F0));
                Net.cue(l, Net.SHAKE, 0, c, 0.4, 0, 0, 0, 0);
            }
        });
    }

    private static void reshape(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 18);
        st.guarded = Math.max(st.guarded, l.getGameTime() + 16);                                  // for a moment there is hardly anything of him to hit
        Net.pose(p, "reshape");
        Net.cue(l, Net.WARP, p.getId(), p.position(), 1, 1, 0, 22, C_SOUL);
        Fight.snd(l, p.position(), "flesh", 1.1, 0.8);
        for (int i = 1; i <= 8; i++) Fight.in(i * 2, () -> p.heal(p.getMaxHealth() * 0.035F));
        for (var e : List.copyOf(p.getActiveEffects())) if (!e.getEffect().value().isBeneficial()) p.removeEffect(e.getEffect());
    }

    /** What he saw in the black sparks: the shape his soul had all along. */
    private static void form(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        Sorcerer s = Fight.data(p);
        busy(p, st, 26);
        st.guarded = Math.max(st.guarded, l.getGameTime() + 28);
        s.form = FORM;
        s.dirty = true;
        Net.pose(p, "jackpot");
        Tech.say(p, "form", C_SOUL);
        Net.cue(l, Net.WARP, p.getId(), p.position(), 1, 1, 0, 18, C_SOUL);
        Fight.snd(l, p.position(), "soul_break", 1.6, 0.7);
        Fight.snd(l, p.position(), "curse_roar", 0.8, 1.3);
        Net.cue(l, Net.FRAME, 0, p.position(), 2, 0, 0, 0, 0);
        Net.cue(l, Net.SHAKE, 0, p.position(), 0.9, 0, 0, 0, 0);
        Net.cue(l, Net.SPARK, 0, p.position().add(0, 1, 0), 3.4, 0, 0, 1, C_SOUL);
        Fight.ground(l, p.position(), 30, 1.3);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, Net.look(p, s));
    }

    /** How much of a hit he feels: a body like that forgives nearly everything, a soul nothing. */
    static float feels(ServerPlayer p, DamageSource by) {
        if (!has(p)) return 1;
        boolean deep = Fight.sure || by.is(DamageTypeTags.BYPASSES_ARMOR) && by.getEntity() != null || by.getEntity() instanceof ServerPlayer q && Heaven.tool(q.getMainHandItem()) && !q.getMainHandItem().is(CursedFlow.KATANA.get()) && !q.getMainHandItem().is(CursedFlow.CLOUD.get());
        return deep ? 1.2F : Fight.data(p).form > 0 ? 0.45F : 0.74F;
    }

    // ---------------------------------------------------------------- others
    private static Remade make(ServerPlayer p, Vec3 at, Vec3 v, int kind, int life) {
        ServerLevel l = p.serverLevel();
        List<Remade> old = l.getEntitiesOfClass(Remade.class, p.getBoundingBox().inflate(64), r -> r.owner() == p);
        if (old.size() >= 5) old.get(0).fall();
        Remade r = CursedFlow.REMADE.get().create(l);
        r.moveTo(at.x, at.y, at.z, p.getYRot(), 0);
        r.yBodyRot = r.yHeadRot = p.getYRot();
        r.begin(p, kind, life);
        r.setDeltaMovement(v);
        l.addFreshEntity(r);
        return r;
    }

    private static void souls(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 14);
        Net.pose(p, "scatter");
        int n = p.isCreative() ? 3 : Math.min(3, Fight.data(p).souls);
        spend(p, n);
        Fight.snd(l, p.position(), "whoosh", 0.8, 1.2);
        Fight.in(5, () -> {
            Vec3 f = p.getLookAngle().multiply(1, 0.4, 1).normalize(), r = new Vec3(-f.z, 0, f.x);
            for (int i = 0; i < n; i++) {
                double side = n == 1 ? 0 : i - (n - 1) / 2.0;
                make(p, p.getEyePosition().add(f.scale(0.8)).add(r.scale(side * 0.4)).add(0, -0.5, 0), f.scale(0.75).add(r.scale(side * 0.28)).add(0, 0.34, 0), l.random.nextInt(2), 300);
            }
            Fight.snd(l, p.position(), "flesh", 1, 1.4);
        });
    }

    private static void isomer(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 24);
        spend(p, 2);
        Net.pose(p, "fuse");
        Tech.say(p, "isomer", C_SOUL);
        Fight.snd(l, p.position(), "soul_break", 0.8, 1.5);
        Vow.act(l, Vow.B_FUSE, p.position(), 0, 0, 0, 14, p.getId());
        Fight.in(12, () -> {
            Vec3 f = Tech.flat(p.getYRot()), at = Tech.ground(l, p.position().add(f.scale(2.2)));
            make(p, at, f.scale(0.2).add(0, 0.25, 0), 2, 200);
            Net.cue(l, Net.SPARK, 0, at.add(0, 1.2, 0), 2.6, 0, 0, 1, C_SOUL);
            Net.cue(l, Net.SHAKE, 0, at, 0.7, 0, 0, 0, 0);
            Net.cue(l, Net.RING, 0, at.add(0, 0.1, 0), 5, 0, 0, 12, C_SOUL);
            Fight.ground(l, at, 30, 1.4);
            Fight.snd(l, at, "flesh", 1.4, 0.7);
        });
    }

    /** Souls that will not have each other, pressed together until they burst out of his hands. */
    private static void repel(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 36);
        spend(p, 3);
        Net.pose(p, "repel");
        Tech.say(p, "repel", C_SOUL);
        Fight.snd(l, p.position(), "repel_wind", 1.2, 1);
        Fight.in(14, () -> {
            if (!p.isAlive()) return;
            Vec3 d = p.getLookAngle(), a = p.getEyePosition().add(0, -0.45, 0).add(d.scale(0.8));
            var wall = l.clip(new ClipContext(a, a.add(d.scale(17)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            double far = wall.getLocation().distanceTo(a);
            Net.cue(l, Net.REPEL, p.getId(), a, p.getYRot(), p.getXRot(), far, 30, C_SOUL);
            Fight.snd(l, a, "repel", 1.9, 1);
            Net.cue(l, Net.SHAKE, 0, a, 0.8, 0, 0, 0, 0);
            Set<LivingEntity> done = new HashSet<>();
            for (int i = 1; i <= 8; i++) {
                double k = 1 - Math.pow(1 - i / 8.0, 2);
                boolean end = i == 8;
                Fight.in(i, () -> {
                    Vec3 head = a.add(d.scale(far * k));
                    for (LivingEntity q : l.getEntitiesOfClass(LivingEntity.class, new AABB(a, head).inflate(1.7), q -> Fight.foe(p, q) && !done.contains(q))) {
                        Vec3 r = q.getBoundingBox().getCenter().subtract(a);
                        if (r.subtract(d.scale(Math.max(0, Math.min(far * k, r.dot(d))))).length() > 1.9 + q.getBbWidth() / 2) continue;
                        done.add(q);
                        Fight.hold(q, 5, d.scale(1.7).add(0, 0.35, 0));
                        Fight.deal(p, q, 15.5F * power(p), p.damageSources().playerAttack(p));
                        soul(p, q, 0.5F, 1, false);
                        Net.cue(l, Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), 2.2, d.x, d.z, 1, C_SOUL);
                    }
                    Vec3 g = Tech.ground(l, head);
                    if (head.y - g.y < 3) Fight.ground(l, g, end ? 40 : 9, end ? 1.6 : 1);
                    if (!end) return;
                    Net.cue(l, Net.SHAKE, 0, head, 0.9, 0, 0, 0, 0);
                    Fight.snd(l, head, "slam", 1.6, 0.8);
                    if (wall.getType() == HitResult.Type.BLOCK) for (var b : net.minecraft.core.BlockPos.betweenClosed(net.minecraft.core.BlockPos.containing(head).offset(-2, -2, -2), net.minecraft.core.BlockPos.containing(head).offset(2, 2, 2))) if (b.distToCenterSqr(head) < 6) Tech.carve(p, b.immutable(), 2);
                });
            }
        });
    }

    // ---------------------------------------------------------------- Self-Embodiment of Perfection
    private static void open(ServerPlayer p, State st) {
        Palms v = new Palms();
        v.caster = p;
        v.level = p.serverLevel();
        v.centre = Tech.ground(v.level, p.position());
        if (p.getY() - v.centre.y > 4) v.centre = p.position();
        PALMS.put(p.getUUID(), v);
        busy(p, st, P_BURST + 12);
        Net.cue(v.level, Net.DOMAIN, p.getId(), v.centre, p.getYRot(), RADIUS, 0, 3, C_SOUL);
        Net.pose(p, "palms");
        Fight.snd(v.level, v.centre, "still", 1.4, 1.1);
        for (LivingEntity t : Tech.foes(p, v.centre, RADIUS, RADIUS)) if (!Heaven.unseen(t)) Fight.freeze(t, P_BURST + 4);
    }

    private static boolean tick(Palms v) {
        ServerPlayer p = v.caster;
        ServerLevel l = v.level;
        int t = ++v.t;
        boolean gone = !p.isAlive() || p.hasDisconnected() || p.level() != l;
        if (gone || t >= P_END) {
            Tech.burn(p, 300);
            if (gone) Net.cue(l, Net.DOMAIN, p.getId(), v.centre, 0, 0, 0, -1, C_SOUL);
            return false;
        }
        if (t < P_BURST) p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
        if (t == 10) Tech.say(p, "palms", C_SOUL);
        if (t == P_BURST) {
            Fight.snd(l, v.centre, "palms", 2.2, 1);
            Net.cue(l, Net.SHAKE, 0, v.centre, 0.8, 0, 0, 0, 0);
            v.in.addAll(Tech.foes(p, v.centre, RADIUS, RADIUS));
        }
        if (t <= P_BURST || t >= P_HUSH) return true;
        Limitless.wall(l, v.centre, RADIUS, p, v.in);
        if (t % 16 == 0) Fight.snd(l, v.centre, "heart", 1.1, 1 + 0.3 * (t - P_BURST) / (double) (P_HUSH - P_BURST));
        if ((t - P_BURST) % 32 != 0) return true;
        for (LivingEntity e : v.in) if (e.isAlive() && !Heaven.unseen(e)) {                       // everybody in here is already in his hands
            soul(p, e, 5.4F, 1, true);
            Fight.snd(l, e.position(), "soul_touch", 0.9, 0.9 + l.random.nextFloat() * 0.2);
        }
        return true;
    }

    // ---------------------------------------------------------------- time
    static void tick() {
        PALMS.values().removeIf(v -> !tick(v));
        if (!MARKS.isEmpty()) MARKS.entrySet().removeIf(e -> !e.getKey().isAlive() || e.getKey().isRemoved() || e.getValue().until < e.getKey().level().getGameTime());
    }

    static void tick(ServerPlayer p, State st) {
        Sorcerer s = Fight.data(p);
        if (s.form > 0) {
            if (!has(p) || !p.isAlive()) s.form = 1;
            if (--s.form == 0) {
                Net.cue(p.serverLevel(), Net.WARP, p.getId(), p.position(), 0.7, 1, 0, 16, C_SOUL);
                Fight.snd(p.serverLevel(), p.position(), "flesh", 0.8, 0.9);
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, Net.look(p, s));
            }
        }
        if (has(p) && s.souls < 3 && p.tickCount % 300 == 0) {
            s.souls++;
            st.dirty = true;
        }
    }

    /** Whoever dies near him does not get away. */
    static void took(ServerPlayer p, LivingEntity t) {
        Sorcerer s = Fight.data(p);
        if (!has(p) || t instanceof Remade || s.souls >= MOST) return;
        s.souls++;
        Tech.refresh(p);
        Net.cue(p.serverLevel(), Net.SPARK, 0, t.getBoundingBox().getCenter(), 1.2, 0, 0, 0, C_SOUL);
    }

    static float hurt(ServerPlayer p) { return PALMS.get(p.getUUID()) instanceof Palms v ? v.t < P_BURST + 14 ? 0 : 0.6F : 1; }

    static void leave(ServerPlayer p) {
        Palms v = PALMS.remove(p.getUUID());
        if (v != null) Net.cue(v.level, Net.DOMAIN, p.getId(), v.centre, 0, 0, 0, -1, C_SOUL);
    }

    static void clear() {
        PALMS.clear();
        MARKS.clear();
    }
}
