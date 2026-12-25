package com.messickmedia.cursed;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.Tech.State;
import com.messickmedia.cursed.curse.Curse;
import com.messickmedia.cursed.curse.Shade;

/**
 * Copy. A sword, more energy than anybody else, and Rika. What she has eaten a piece of, he can do; but only while all of her is there,
 * or where his own domain stands, with a sword in the ground for every technique he ever took.
 */
public final class Vow {
    private Vow() {}

    public static final String ID = "copy";
    public static final int SWORD = 0, GRASP = 1, DEVOUR = 2, MEND = 3, SHELTER = 4, MANIFEST = 5, DOMAIN = 6;
    public static final int SPEECH = 0, ICE = 1, COPIED = 2, RUSH = 4, BEAM = 5;
    /** What the picture shows. */
    public static final int B_HAND = 6, B_MAW = 7, B_SHELTER = 8, B_WORD = 9, B_ICE = 10, B_BEAM = 11, B_LADDER = 12, B_SWORD = 13, B_FIELD = 14, B_MEND = 15, B_TRAIL = 16, B_FOLD = 17, B_FUSE = 18;
    public static final int C_VOW = 0xC9A6FF, GRAB = 12, LIFT = 22, SLAM = 27, BITE = 13, CHARGE = 26, SHELTER_FOR = 70, RIKA_FOR = 1200;
    public static final double BEAM_FAR = 34;

    /** What can be copied, and the move that comes with it. */
    static final Map<String, Object[]> LENT = new LinkedHashMap<>();
    static {
        LENT.put(Shrine.ID, new Object[]{Kit.SHRINE, Shrine.DISMANTLE});
        LENT.put(Limitless.ID, new Object[]{Kit.LIMITLESS, Limitless.FIST});
        LENT.put(Gamble.ID, new Object[]{Kit.LOVE_TRAIN, Gamble.SLAM});
        LENT.put(Idle.ID, new Object[]{Kit.IDLE, Idle.BLADE});
        LENT.put(Manipulation.ID, new Object[]{Kit.MANIPULATION, Manipulation.WORM});
        LENT.put(Tides.ID, new Object[]{Kit.TIDES, Tides.EEL});
        LENT.put(Shadows.ID, new Object[]{Kit.TEN_SHADOWS, Shadows.NUE});
        LENT.put(Plants.ID, new Object[]{Kit.PLANTS, Plants.ROOTS});
    }

    private static final Map<UUID, Shade> RIKA = new HashMap<>();
    private static final Map<UUID, Long> SHELTERED = new HashMap<>();
    private static final Map<UUID, long[]> WORDS = new HashMap<>();

    public static boolean has(ServerPlayer p) { return ID.equals(Fight.data(p).technique); }
    static Shade rika(ServerPlayer p) { return RIKA.get(p.getUUID()) instanceof Shade s && s.isAlive() && !s.isRemoved() && s.sinking() == 0 ? s : null; }
    /** Everything he has ever copied is within reach. */
    static boolean whole(ServerPlayer p) { return rika(p) != null || Realm.in(p); }
    private static float power(ServerPlayer p) { return Fight.data(p).power(); }
    private static void busy(ServerPlayer p, State st, int ticks) { st.busy = p.level().getGameTime() + ticks; }
    private static DamageSource his(ServerPlayer p) { return p.damageSources().playerAttack(p); }
    private static float yaw(Vec3 d) { return (float) Math.toDegrees(Math.atan2(-d.x, d.z)); }
    static void act(ServerLevel l, int kind, Vec3 at, double a, double b, double c, int life, int id) { Net.cue(l, Net.BEAST, kind, at, a, b, c, life, id); }
    private static void spark(ServerPlayer p, LivingEntity q, double size, int style) { Vec3 f = Tech.flat(p.getYRot()); Net.cue(p.serverLevel(), Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), size, f.x, f.z, style, C_VOW); }

    static void cast(ServerPlayer p, State st, boolean whole, int slot) {
        if (slot == MEND) mend(p, st);
        else if (slot == DOMAIN) domain(p, st);
        else if (whole) switch (slot) {
            case SPEECH -> speech(p, st);
            case ICE -> ice(p, st);
            case COPIED -> copied(p, st);
            case RUSH -> { if (rika(p) != null) rush(p, st); else grasp(p, st); }
            default -> beam(p, st);
        } else switch (slot) {
            case SWORD -> sword(p, st);
            case GRASP -> grasp(p, st);
            case DEVOUR -> devour(p, st);
            case SHELTER -> shelter(p, st);
            default -> manifest(p, st);
        }
        if (Realm.open(p) && slot != DOMAIN) {                                                       // here every sword is one he may pick up
            int k = Kit.COPY_WHOLE.ordinal();
            st.full[k][slot] = Math.max(14, st.full[k][slot] / 5);
            st.ready[k][slot] = p.level().getGameTime() + st.full[k][slot];
            st.dirty = true;
        }
    }

    /** What the keys show: which technique is chosen, how many there are, the next word, how long she stays. */
    static int packed(ServerPlayer p) {
        Sorcerer s = Fight.data(p);
        int i = s.copied.isEmpty() ? 0 : List.copyOf(LENT.keySet()).indexOf(s.copied.get(Math.floorMod(s.pick, s.copied.size()))) + 1;
        return i | Math.min(15, s.copied.size()) << 4 | word(p) << 8 | (rika(p) instanceof Shade r ? Math.min(1023, r.left() / 20 + 1) : 0) << 12 | (Realm.open(p) ? 1 << 24 : 0);
    }

    // ---------------------------------------------------------------- himself
    /** Three cuts, each with more in it than most have altogether. */
    private static void sword(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 24);
        Net.pose(p, "vowcut");
        Set<LivingEntity> hit = new HashSet<>();
        double[] roll = {0.5, -0.45, 1.5};
        int[] at = {5, 11, 19};
        for (int i = 0; i < 3; i++) {
            int n = i;
            Fight.in(at[i] - 2, () -> {
                if (!p.isAlive()) return;
                p.setDeltaMovement(Tech.flat(p.getYRot()).scale(n == 2 ? 0.75 : 0.42).add(0, Math.min(0, p.getDeltaMovement().y), 0));
                p.hurtMarked = true;
                Fight.snd(l, p.position(), n == 2 ? "whoosh_heavy" : "whoosh", 1, 1.2);
            });
            Fight.in(at[i], () -> {
                if (!p.isAlive()) return;
                Vec3 f = Tech.flat(p.getYRot());
                Heaven.line(l, p.position().add(f.scale(2.1)).add(0, 1.15, 0), p.getYRot(), roll[n], n == 2 ? 5.4 : 4.4, n == 2 ? 0.34 : 0.22, 5);
                Net.cue(l, Net.SLASH, 0, p.position().add(f.scale(1.7)).add(0, 1.1, 0), roll[n], n == 2 ? 3.4 : 2.8, p.getYRot(), 6, C_VOW);
                for (LivingEntity q : Tech.foes(p, p.position(), n == 2 ? 4.6 : 3.8, 2.6)) {
                    Vec3 d = q.position().subtract(p.position()).multiply(1, 0, 1);
                    if (d.length() > 1.4 && d.normalize().dot(f) < 0.2) continue;
                    hit.add(q);
                    Fight.hold(q, n == 2 ? 5 : 6, f.scale(n == 2 ? 1.0 : 0.12).add(0, n == 2 ? 0.34 : 0.04, 0));
                    Fight.deal(p, q, (n == 2 ? 4.4F : 2.3F) * power(p), his(p));
                    spark(p, q, n == 2 ? 2.2 : 1.4, n == 2 ? 1 : 0);
                    Fight.snd(l, q.position(), n == 2 ? "cleave" : "cut", 1, 1.1);
                }
                if (n == 2 && !hit.isEmpty()) Net.cue(l, Net.SHAKE, 0, p.position(), 0.4, 0, 0, 0, 0);
            });
        }
    }

    /** The one thing hardly anybody can do for somebody else. */
    private static void mend(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 18);
        Net.pose(p, "release");
        Fight.snd(l, p.position(), "heal", 1.1, 1.1);
        act(l, B_MEND, p.position(), 0, 5, 0, 46, p.getId());
        for (int i = 8; i <= 38; i += 5) Fight.in(i, () -> {
            if (!p.isAlive()) return;
            for (ServerPlayer q : l.getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(5, 2, 5), q -> q == p || !Fight.foe(p, q))) {
                q.heal(q.getMaxHealth() * (q == p ? 0.050F : 0.042F));
                q.clearFire();
                for (var e : List.copyOf(q.getActiveEffects())) if (!e.getEffect().value().isBeneficial()) q.removeEffect(e.getEffect());
            }
            if (rika(p) instanceof Shade r) r.heal(5);
        });
    }

    // ---------------------------------------------------------------- a part of her
    /** Only her arm: it takes hold of somebody, lifts him, and puts him down again. */
    private static void grasp(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 26);
        Net.pose(p, "grasp");
        LivingEntity t = Heaven.target(p, 15, 0.82);
        Vec3 f = Tech.flat(p.getYRot()), from = p.position().add(new Vec3(f.z, 0, -f.x).scale(1.5)).subtract(f.scale(0.9)).add(0, 2.5, 0);
        Vec3 to = t != null ? t.position().add(0, t.getBbHeight() * 0.55, 0) : Tech.ground(l, p.position().add(f.scale(8))).add(0, 0.6, 0), d = to.subtract(from);
        act(l, B_HAND, from, yaw(d), d.horizontalDistance(), d.y, 44, t == null ? 0 : t.getId());
        Fight.snd(l, from, "vow", 1.1, 1);
        if (t == null) {
            Fight.in(SLAM, () -> down(p, Tech.ground(l, to), 6.2F));
            return;
        }
        Vec3 stood = t.position();
        Fight.in(GRAB - 1, () -> Fight.snd(l, t.position(), "hit_heavy", 1, 0.8));
        Fight.in(GRAB, () -> { if (t.isAlive() && t.distanceTo(p) < 20) { Fight.deal(p, t, 3.0F * power(p), his(p)); spark(p, t, 1.5, 0); } });
        for (int i = GRAB; i < SLAM; i++) {
            int n = i;
            Fight.in(i, () -> {
                if (!t.isAlive() || t.position().distanceTo(stood) > 9) return;
                double up = n < LIFT ? 3.6 * Math.sin((n + 1 - GRAB) / (double) (LIFT - GRAB) * Math.PI / 2) : 3.6 * (1 - (n + 1 - LIFT) / (double) (SLAM - LIFT));
                Vec3 v = stood.add(0, up, 0).subtract(t.position());
                t.setDeltaMovement(v.scale(Math.min(1, 1.6 / Math.max(0.01, v.length()))));
                t.hurtMarked = true;
                t.fallDistance = 0;
            });
        }
        Fight.in(SLAM, () -> down(p, Tech.ground(l, t.isAlive() ? t.position() : stood), 7.6F));
    }

    private static void down(ServerPlayer p, Vec3 c, float damage) {
        ServerLevel l = p.serverLevel();
        Fight.snd(l, c, "slam", 1.6, 0.8);
        Fight.ground(l, c, 34, 1.5);
        Net.cue(l, Net.SHAKE, 0, c, 0.7, 0, 0, 0, 0);
        for (LivingEntity q : Tech.foes(p, c, 2.6, 2.6)) {
            Fight.hold(q, 8, new Vec3(0, 0.3, 0));
            Fight.deal(p, q, damage * power(p), his(p));
            spark(p, q, 2.2, 1);
        }
    }

    /** Which technique it has in it, if any. Weak curses have none. */
    static String carries(LivingEntity t) {
        if (t instanceof ServerPlayer q) return LENT.containsKey(Fight.data(q).technique) ? Fight.data(q).technique : null;
        if (t instanceof Shade s) return s.kind() == Shade.GENERAL ? Shadows.ID : null;
        if (!(t instanceof Curse c)) return null;
        int h = Math.floorMod(t.getUUID().hashCode(), 9973);
        return t.getType() == CursedFlow.BELLOWS.get() || t.getType() == CursedFlow.GAUNT.get() && h % 4 == 0 ? List.copyOf(LENT.keySet()).get(h / 4 % LENT.size()) : null;
    }

    static void learn(ServerPlayer p, LivingEntity from) {
        String what = carries(from);
        Sorcerer s = Fight.data(p);
        if (what == null || s.copied.contains(what)) return;
        s.copied.add(what);
        s.pick = s.copied.size() - 1;
        s.dirty = true;
        Tech.refresh(p);
        p.displayClientMessage(Component.translatable("cursedflow.say.copied", Component.translatable("cursedflow.kit." + what)).withColor(C_VOW), true);
        Fight.snd(p.serverLevel(), p.position(), "gulp", 1.2, 0.8);
        Fight.snd(p.serverLevel(), p.position(), "level", 0.6, 1.3);
    }

    /** She only needs a piece. */
    private static void devour(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        LivingEntity t = Heaven.target(p, 7.5, 0.7);
        if (t == null) {
            Tech.no(p, "bite");
            Tech.again(p, DEVOUR);
            return;
        }
        busy(p, st, 24);
        Net.pose(p, "sic");
        Fight.freeze(t, BITE);
        Vec3 d = t.position().subtract(p.position());
        act(l, B_MAW, p.position(), yaw(d), d.horizontalDistance(), d.y, 34, t.getId());
        Fight.snd(l, p.position(), "rika", 1.3, 1);
        Fight.in(BITE, () -> {
            if (!t.isAlive() || t.distanceTo(p) > 11) return;
            Fight.snd(l, t.position(), "bite", 1.8, 0.6);
            Net.cue(l, Net.SHAKE, 0, t.position(), 0.6, 0, 0, 0, 0);
            learn(p, t);
            Fight.hold(t, 7, d.multiply(1, 0, 1).normalize().scale(0.7).add(0, 0.3, 0));
            Fight.deal(p, t, 8.2F * power(p), his(p));
            spark(p, t, 2.6, 1);
            Sorcerer s = Fight.data(p);
            s.energy = Math.min(s.max(), s.energy + s.max() * 0.16F);
            s.dirty = true;
        });
    }

    /** Both hands round him, and nothing gets through her fingers. */
    private static void shelter(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 8);
        Net.pose(p, "shelter");
        SHELTERED.put(p.getUUID(), l.getGameTime() + SHELTER_FOR);
        act(l, B_SHELTER, p.position(), p.getYRot(), 0, 0, SHELTER_FOR, p.getId());
        Fight.snd(l, p.position(), "vow", 1, 0.8);
        for (LivingEntity q : Tech.foes(p, p.position(), 3.2, 2)) {
            Fight.hold(q, 3, q.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.9).add(0, 0.3, 0));
            Fight.deal(p, q, 2 * power(p), his(p));
        }
    }

    private static boolean sheltered(ServerPlayer p) { return SHELTERED.getOrDefault(p.getUUID(), 0L) > p.level().getGameTime(); }

    static float hurt(ServerPlayer p) { return sheltered(p) && !Fight.sure ? 0.12F : 1; }

    // ---------------------------------------------------------------- all of her
    private static void manifest(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 34);
        st.guarded = Math.max(st.guarded, l.getGameTime() + 34);
        Net.pose(p, "vowring");
        Vec3 f = Tech.flat(p.getYRot()), at = Tech.ground(l, p.position().subtract(f.scale(0.9)).add(new Vec3(f.z, 0, -f.x).scale(2.8)));
        Fight.snd(l, p.position(), "vow", 1.4, 0.7);
        Fight.in(12, () -> {
            if (!p.isAlive()) return;
            Shade s = CursedFlow.SHADE.get().create(l);
            s.moveTo(at.x, at.y, at.z, p.getYRot(), 0);
            s.yBodyRot = s.yHeadRot = p.getYRot();
            s.begin(p, Shade.RIKA, RIKA_FOR, false);
            l.addFreshEntity(s);
            RIKA.put(p.getUUID(), s);
            Tech.say(p, "rika", C_VOW);
            Fight.snd(l, at, "rika", 2, 0.8);
            Net.cue(l, Net.FRAME, 0, at, 2, 0, 0, 0, 0);
            Net.cue(l, Net.SHAKE, 0, at, 0.8, 0, 0, 0, 0);
            Fight.ground(l, at, 40, 1.6);
            Sorcerer d = Fight.data(p);                                                              // what she kept for him
            d.energy = d.max();
            d.dirty = true;
            st.dirty = true;
        });
    }

    /** Whoever she brings down, she finishes. */
    static void died(ServerPlayer p, LivingEntity t) { if (has(p) && rika(p) instanceof Shade r && r.distanceTo(t) < 12) learn(p, t); }

    private static void rush(ServerPlayer p, State st) {
        LivingEntity t = Heaven.target(p, 26, 0.8);
        Shade r = rika(p);
        if (t == null) t = r.getTarget();
        if (t == null) {
            Tech.no(p, "target");
            Tech.again(p, RUSH);
            return;
        }
        busy(p, st, 14);
        Net.pose(p, "sic");
        Fight.snd(p.serverLevel(), r.position(), "rika", 1.8, 1.1);
        r.rush(t);
    }

    // ---------------------------------------------------------------- what others could do
    private static int word(ServerPlayer p) { return WORDS.get(p.getUUID()) instanceof long[] w && w[1] > p.level().getGameTime() ? (int) w[0] : 0; }

    /** Don't move. Get crushed. Be blown away. */
    private static void speech(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        int w = word(p);
        WORDS.put(p.getUUID(), new long[]{(w + 1) % 3, l.getGameTime() + 260});
        busy(p, st, 16);
        Net.pose(p, "speech");
        Fight.snd(l, p.position(), "word", 1.4, 1.1 - 0.12 * w);
        Fight.in(6, () -> {
            if (!p.isAlive()) return;
            Vec3 f = p.getLookAngle(), a = p.getEyePosition().add(0, -0.1, 0);
            Tech.say(p, "word." + w, C_VOW);
            act(l, B_WORD, a.add(f.scale(0.5)), p.getYRot(), p.getXRot(), 13, 16, w);
            Net.cue(l, Net.RIPPLE, p.getId(), a.add(f.scale(1.2)), f.x, f.y, f.z, 10, 0xFFFFFF);
            for (LivingEntity q : Tech.foes(p, p.position(), 13, 6)) {
                Vec3 d = q.getBoundingBox().getCenter().subtract(a);
                if (d.length() > 1.6 && d.normalize().dot(f) < 0.62) continue;
                Fight.in((int) (d.length() / 1.8), () -> {
                    if (!q.isAlive()) return;
                    if (w == 0) {
                        Fight.freeze(q, q instanceof ServerPlayer ? 24 : 46);
                        Fight.deal(p, q, 1.2F * power(p), his(p));
                    } else if (w == 1) {
                        Fight.hold(q, 12, new Vec3(0, -0.6, 0));
                        Fight.deal(p, q, 8.8F * power(p), his(p));
                        Fight.ground(l, Tech.ground(l, q.position()), 26, 1.1);
                        Fight.snd(l, q.position(), "slam", 1.2, 0.9);
                        Net.cue(l, Net.SHAKE, 0, q.position(), 0.5, 0, 0, 0, 0);
                    } else {
                        Fight.hold(q, 3, f.multiply(1, 0, 1).normalize().scale(2.1).add(0, 0.65, 0));
                        Fight.deal(p, q, 6.4F * power(p), his(p));
                    }
                    spark(p, q, w == 0 ? 1.2 : 2.2, w == 0 ? 0 : 1);
                });
            }
        });
    }

    /** He takes hold of the sky itself, and hits it. */
    private static void ice(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 24);
        Net.pose(p, "icebreak");
        Fight.in(6, () -> {
            p.setDeltaMovement(Tech.flat(p.getYRot()).scale(0.95).add(0, 0.05, 0));
            p.hurtMarked = true;
            Fight.snd(l, p.position(), "dash", 0.9, 1.3);
        });
        Fight.in(10, () -> {
            if (!p.isAlive()) return;
            Vec3 f = p.getLookAngle(), c = p.getEyePosition().add(0, -0.3, 0).add(f.scale(1.9));
            act(l, B_ICE, c, p.getYRot(), p.getXRot(), 0, 22, l.random.nextInt(9999));
            Net.cue(l, Net.RIPPLE, p.getId(), c, f.x, f.y, f.z, 12, 0xFFFFFF);
            Net.cue(l, Net.SHAKE, 0, c, 0.8, 0, 0, 0, 0);
            Fight.snd(l, c, "ice", 1.8, 1);
            Vec3 h = Tech.flat(p.getYRot());
            for (LivingEntity q : Tech.foes(p, p.position(), 6.2, 3.4)) {
                Vec3 d = q.position().subtract(p.position()).multiply(1, 0, 1);
                if (d.length() > 1.5 && d.normalize().dot(h) < 0.45) continue;
                Fight.hold(q, 9, h.scale(1.5).add(0, 0.4, 0));
                Fight.dealSure(p, q, 13.4F * power(p), his(p));                                      // there is no guarding against the place one stands in
                spark(p, q, 2.8, 1);
            }
        });
    }

    /** One of those she has a piece of. Crouching turns to the next; in the domain it is whichever sword is nearest. */
    private static void copied(ServerPlayer p, State st) {
        Sorcerer s = Fight.data(p);
        if (Realm.open(p)) {
            List<String> all = new ArrayList<>(LENT.keySet());
            int n = p.getRandom().nextInt(all.size() + 1);
            Fight.snd(p.serverLevel(), p.position(), "swap", 1, 1.2);
            if (n == all.size()) ladder(p, st);
            else lend(p, st, all.get(n));
            return;
        }
        if (s.copied.isEmpty()) {
            Tech.no(p, "copied");
            Tech.again(p, COPIED);
            return;
        }
        if (p.isShiftKeyDown()) {
            s.pick = (s.pick + 1) % s.copied.size();
            Tech.again(p, COPIED);
            p.displayClientMessage(Component.translatable("cursedflow.say.picked", Component.translatable("cursedflow.kit." + s.copied.get(s.pick))).withColor(C_VOW), true);
            return;
        }
        lend(p, st, s.copied.get(Math.floorMod(s.pick, s.copied.size())));
    }

    static void lend(ServerPlayer p, State st, String what) {
        int slot = (int) LENT.get(what)[1];
        p.displayClientMessage(Component.translatable("cursedflow.move." + ((Kit) LENT.get(what)[0]).id() + "." + slot).withColor(C_VOW), true);
        switch (what) {
            case Shrine.ID -> Shrine.cast(p, st, slot);
            case Limitless.ID -> Limitless.cast(p, st, Kit.LIMITLESS, slot);
            case Gamble.ID -> Gamble.cast(p, st, slot);
            case Idle.ID -> Idle.cast(p, st, slot);
            case Manipulation.ID -> Manipulation.cast(p, st, slot);
            case Tides.ID -> Tides.cast(p, st, slot);
            case Shadows.ID -> Shadows.cast(p, st, false, slot);
            default -> Plants.cast(p, st, slot);
        }
    }

    /** A light that takes a technique apart. */
    private static void ladder(ServerPlayer p, State st) {
        busy(p, st, 18);
        Net.pose(p, "command");
        Tech.say(p, "ladder", 0xFFF2C0);
        LivingEntity t = Heaven.target(p, 24, 0.7);
        column(p, t, t != null ? t.position() : Tech.ground(p.serverLevel(), p.position().add(Tech.flat(p.getYRot()).scale(8))), 9.4F);
    }

    private static void column(ServerPlayer p, LivingEntity t, Vec3 at, float damage) {
        ServerLevel l = p.serverLevel();
        act(l, B_LADDER, Tech.ground(l, at), 0, 1.5, 0, 30, 0);
        Fight.snd(l, at, "ladder", 1.4, 1);
        Fight.in(10, () -> {
            for (LivingEntity q : t != null && t.isAlive() ? List.of(t) : Tech.foes(p, at, 2, 4)) {
                for (var e : List.copyOf(q.getActiveEffects())) if (e.getEffect().value().isBeneficial()) q.removeEffect(e.getEffect());
                Fight.dealSure(p, q, damage * power(p), his(p));
                if (q instanceof ServerPlayer o) Tech.seal(o, 60);
                Net.cue(l, Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), 2.2, 0, 0, 1, 0xFFE9A8);
            }
        });
    }

    /** All that they have, out of both of them at once. */
    private static void beam(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 52);
        st.guarded = Math.max(st.guarded, l.getGameTime() + CHARGE);
        Net.pose(p, "lovebeam");
        Tech.say(p, "love", C_VOW);
        Fight.snd(l, p.position(), "beam_charge", 1.6, 1);
        act(l, B_BEAM, p.position(), 0, 0, 0, 58, p.getId());
        if (rika(p) instanceof Shade r) r.spend(360);
        Fight.in(CHARGE, () -> { Fight.snd(l, p.position(), "beam", 2.4, 1); Net.cue(l, Net.SHAKE, 0, p.position(), 1, 0, 0, 0, 0); });
        for (int i = CHARGE + 2; i <= CHARGE + 20; i += 4) {
            boolean last = i > CHARGE + 16;
            Fight.in(i, () -> {
                if (!p.isAlive()) return;
                Vec3 d = p.getLookAngle(), a = p.getEyePosition().add(0, -0.3, 0), end = l.clip(new ClipContext(a, a.add(d.scale(BEAM_FAR)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
                double far = end.distanceTo(a);
                p.setDeltaMovement(d.multiply(-0.10, 0, -0.10).add(0, Math.min(0, p.getDeltaMovement().y), 0));
                p.hurtMarked = true;
                Fight.ground(l, end, 10, 1.2);
                for (LivingEntity q : l.getEntitiesOfClass(LivingEntity.class, new AABB(a, end).inflate(2.4), q -> Fight.foe(p, q))) {
                    Vec3 r = q.getBoundingBox().getCenter().subtract(a);
                    if (r.subtract(d.scale(Mth.clamp(r.dot(d), 0, far + 1.5))).length() > 1.7 + q.getBbWidth() / 2 + q.getBbHeight() * 0.25) continue;
                    Fight.hold(q, last ? 4 : 5, d.multiply(1, 0, 1).normalize().scale(last ? 1.7 : 0.1).add(0, last ? 0.5 : 0, 0));
                    Fight.deal(p, q, 6.2F * power(p), his(p));
                    spark(p, q, 1.8, last ? 1 : 0);
                }
            });
        }
    }

    // ---------------------------------------------------------------- Authentic Mutual Love
    private static void domain(ServerPlayer p, State st) {
        Realm.begin(p, st, 6, C_VOW, "vowseal", "mutual", 13, r -> {
            act(r.level, B_FIELD, r.centre, p.getYRot(), Realm.RADIUS, 0, Realm.HUSH - Realm.BURST + 10, 7);
            Fight.snd(r.level, r.centre, "swords", 2, 1);
        }, (r, e, n) -> {
            if (n % 4 == 0) {
                column(p, e, e.position(), 5.0F);
                return;
            }
            Vec3 c = e.getBoundingBox().getCenter();
            double w = r.level.random.nextDouble() * Math.PI * 2;
            Vec3 from = Tech.ground(r.level, c.add(Math.cos(w) * 4.5, 0, Math.sin(w) * 4.5)), d = c.subtract(from);
            act(r.level, B_SWORD, from, yaw(d), d.horizontalDistance(), d.y, 16, e.getId());
            Fight.in(7, () -> {
                if (!e.isAlive()) return;
                Fight.hold(e, 3, d.normalize().scale(0.16));
                Fight.dealSure(p, e, 4.1F * power(p), his(p));
                Fight.snd(r.level, e.position(), "slice", 0.9, 1.2);
                spark(p, e, 1.5, 0);
            });
        });
    }

    // ---------------------------------------------------------------- time
    static void tick(ServerPlayer p, State st) {
        if (!has(p)) {
            if (RIKA.containsKey(p.getUUID())) leave(p);
            return;
        }
        if (RIKA.containsKey(p.getUUID())) {
            if (p.tickCount % 20 == 0) st.dirty = true;
            if (rika(p) == null) {
                RIKA.remove(p.getUUID());
                st.dirty = true;
                Tech.say(p, "rika.gone", C_VOW);
            }
        }
        if (!sheltered(p)) return;
        for (Projectile q : p.serverLevel().getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(2.4), q -> q.getOwner() != p && q.getDeltaMovement().lengthSqr() > 0.02)) {
            q.setDeltaMovement(q.getDeltaMovement().scale(0.05));
            q.hurtMarked = true;
        }
    }

    static void leave(ServerPlayer p) {
        if (RIKA.remove(p.getUUID()) instanceof Shade s) s.sink();
        SHELTERED.remove(p.getUUID());
        WORDS.remove(p.getUUID());
    }

    static void clear() {
        RIKA.clear();
        SHELTERED.clear();
        WORDS.clear();
    }

    /** For the test film. */
    public static Shade film(ServerPlayer p) { return rika(p); }
    public static void film(ServerPlayer p, String what) { lend(p, Tech.state(p), what); }
    public static java.util.Set<String> film() { return LENT.keySet(); }
}
