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
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.Tech.State;
import com.messickmedia.cursed.curse.Shade;

/**
 * The Ten Shadows Technique. His hands make the shape of an animal and his shadow lets it out. With shift held he reaches the deeper ones,
 * and at the very bottom the one that nobody has ever tamed.
 */
public final class Shadows {
    private Shadows() {}

    public static final String ID = "ten_shadows";
    public static final int DOGS = 0, NUE = 1, TOAD = 2, SERPENT = 3, RABBITS = 4, ELEPHANT = 5, GARDEN = 6;
    public static final int DEER = 0, OX = 1, DIVE = 2, TIGER = 3, STORAGE = 4, TOTALITY = 5, GENERAL = 6;
    /** What the picture shows: which animal, and how long it stays. */
    public static final int B_OWL = 0, B_OX = 1, B_ELEPHANT = 2, B_TOAD = 3, B_DEER = 4, B_RABBITS = 5;
    public static final int C_SHADE = 0x6C82D8, BURST = 30, HUSH = 226, FADE = 232, END = 256, RITUAL = 48;
    private static final double RADIUS = 17;

    private static final class Garden {
        ServerPlayer caster;
        ServerLevel level;
        Vec3 centre;
        int t;
        final Set<LivingEntity> in = new HashSet<>();
    }

    private static final Map<UUID, Garden> GARDENS = new HashMap<>();
    private static final Map<UUID, List<Shade>> OUT = new HashMap<>();
    private static final Map<UUID, Long> SUNK = new HashMap<>();

    public static boolean has(ServerPlayer p) { return ID.equals(Fight.data(p).technique); }
    public static boolean inDomain(ServerPlayer p) { return GARDENS.containsKey(p.getUUID()); }
    private static float power(ServerPlayer p) { return Fight.data(p).power(); }
    private static void busy(ServerPlayer p, State st, int ticks) { st.busy = p.level().getGameTime() + ticks; }
    private static DamageSource his(ServerPlayer p) { return p.damageSources().playerAttack(p); }

    private static List<Shade> out(ServerPlayer p) {
        List<Shade> l = OUT.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
        l.removeIf(s -> s.isRemoved() || !s.isAlive());
        return l;
    }

    static void cast(ServerPlayer p, State st, boolean deep, int slot) {
        if (deep) switch (slot) {
            case DEER -> deer(p, st);
            case OX -> ox(p, st);
            case DIVE -> dive(p, st);
            case TIGER -> call(p, st, "signlow", 24, 520, Shade.TIGER);
            case STORAGE -> storage(p);
            case TOTALITY -> call(p, st, "signdog", 24, 600, Shade.TOTALITY);
            default -> ritual(p, st);
        } else switch (slot) {
            case DOGS -> call(p, st, "signdog", 20, 900, Shade.WHITE, Shade.BLACK);
            case NUE -> owl(p, st);
            case TOAD -> toad(p, st);
            case SERPENT -> serpent(p, st);
            case RABBITS -> rabbits(p, st);
            case ELEPHANT -> elephant(p, st);
            default -> open(p, st);
        }
        if (GARDENS.get(p.getUUID()) instanceof Garden g && g.t > BURST && g.t < HUSH && slot != 6) {     // in the garden they come as fast as he can think of them
            int k = (deep ? Kit.TEN_SHADOWS_DEEP : Kit.TEN_SHADOWS).ordinal();
            st.full[k][slot] = Math.max(16, st.full[k][slot] / 5);
            st.ready[k][slot] = p.level().getGameTime() + st.full[k][slot];
            st.dirty = true;
        }
    }

    static void pool(ServerLevel l, Vec3 at, double size, int life) { Net.cue(l, Net.GATE, 2, at.add(0, 0.05, 0), 0, -90, size, life, 0); }
    private static void beast(ServerLevel l, int kind, Vec3 at, float yaw, double b, double c, int life) { Net.cue(l, Net.BEAST, kind, at, yaw, b, c, life, l.random.nextInt(9999)); }
    private static float yaw(Vec3 d) { return (float) Math.toDegrees(Math.atan2(-d.x, d.z)); }

    // ---------------------------------------------------------------- those that stay and fight
    /** Lets them out, or, if they are out already, takes them back. */
    private static void call(ServerPlayer p, State st, String sign, int ticks, int life, int... kinds) {
        ServerLevel l = p.serverLevel();
        busy(p, st, ticks);
        List<Shade> here = out(p).stream().filter(s -> java.util.Arrays.stream(kinds).anyMatch(k -> k == s.kind())).toList();
        if (!here.isEmpty()) {
            here.forEach(Shade::sink);
            Tech.say(p, "sunk", C_SHADE);
            return;
        }
        Net.pose(p, sign);
        Vec3 f = Tech.flat(p.getYRot()), side = new Vec3(-f.z, 0, f.x);
        Fight.snd(l, p.position(), "shade", 1.1, 1);
        for (int i = 0; i < kinds.length; i++) {
            int kind = kinds[i];
            Vec3 at = Tech.ground(l, p.position().add(f.scale(2)).add(side.scale(kinds.length == 1 ? 0 : i * 2.6 - 1.3)));
            pool(l, at, kind == Shade.WHITE || kind == Shade.BLACK ? 2.4 : 3.8, 30);
            Fight.in(6 + i * 2, () -> {
                if (!p.isAlive()) return;
                Shade s = CursedFlow.SHADE.get().create(l);
                s.moveTo(at.x, at.y, at.z, p.getYRot(), 0);
                s.yBodyRot = s.yHeadRot = p.getYRot();
                s.begin(p, kind, life, false);
                l.addFreshEntity(s);
                out(p).add(s);
                Fight.snd(l, at, kind == Shade.TIGER ? "curse_roar" : "dogs", 1.1, kind == Shade.TOTALITY ? 0.65 : kind == Shade.TIGER ? 1.3 : 1);
            });
        }
    }

    // ---------------------------------------------------------------- those that come for one thing
    /** Where the storm bird is after t ticks: ahead, up. It rises behind him, turns over and comes down. */
    public static double[] owlAt(double t, double far, double drop) {
        if (t < 10) { double u = t / 10; return new double[]{-2 + 2.5 * u * u, -1.5 + 7.5 * (1 - (1 - u) * (1 - u))}; }
        if (t < 18) { double u = (t - 10) / 8, e = u * u; return new double[]{Mth.lerp(e, 0.5, far), Mth.lerp(e, 6, 1.2 + drop)}; }
        double u = t - 18;
        return new double[]{far + u * 0.85, 1.2 + drop + 0.055 * u * u};
    }

    private static void owl(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 22);
        Net.pose(p, "signbird");
        Fight.snd(l, p.position(), "shade", 0.9, 1.3);
        LivingEntity t = Heaven.target(p, 22, 0.86);
        Vec3 at = p.position(), to = t != null ? t.position() : Tech.ground(l, at.add(Tech.flat(p.getYRot()).scale(11))), d = to.subtract(at);
        float far = (float) d.horizontalDistance(), yaw = far < 0.5 ? p.getYRot() : yaw(d);
        pool(l, at.subtract(Tech.flat(p.getYRot()).scale(1.8)), 3.2, 24);
        beast(l, B_OWL, at, yaw, far, d.y, 38);
        Fight.in(5, () -> Fight.snd(l, p.position(), "owl", 1.3, 1));
        Fight.in(18, () -> {
            Vec3 c = t != null && t.isAlive() && t.position().distanceTo(to) < 5 ? t.position() : to;
            Fight.snd(l, c, "thunder", 1.6, 1.1);
            Net.cue(l, Net.BOLTS, 0, c, 9, 3.2, 0, 12, C_SHADE);
            Net.cue(l, Net.SHAKE, 0, c, 0.6, 0, 0, 0, 0);
            Fight.ground(l, c, 18, 1);
            for (LivingEntity q : Tech.foes(p, c, 3.2, 3)) {
                Fight.hold(q, 14, new Vec3(0, 0.3, 0));                                             // the current holds them for a moment
                Fight.deal(p, q, 9.4F * power(p), his(p));
                Net.cue(l, Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), 2, 0, 0, 1, C_SHADE);
            }
        });
    }

    private static void toad(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 22);
        Net.pose(p, "signlow");
        Vec3 f = Tech.flat(p.getYRot()), at = Tech.ground(l, p.position().add(new Vec3(-f.z, 0, f.x).scale(1.8)).add(f.scale(0.6)));
        LivingEntity t = Heaven.target(p, 15, 0.84);
        Vec3 to = t != null ? t.getBoundingBox().getCenter() : p.getEyePosition().add(p.getLookAngle().scale(10)), d = to.subtract(at.add(0, 0.9, 0));
        pool(l, at, 2.8, 40);
        beast(l, B_TOAD, at, yaw(d), d.horizontalDistance(), d.y, 40);
        Fight.snd(l, at, "shade", 0.9, 1.1);
        Fight.in(8, () -> Fight.snd(l, at, "toad", 1.2, 1));
        if (t == null) return;
        Fight.in(13, () -> {
            if (!t.isAlive() || t.position().distanceTo(p.position()) > 20) return;
            Fight.deal(p, t, 5.6F * power(p), his(p));
            Fight.snd(l, t.position(), "hit_heavy", 1, 1.2);
            Net.cue(l, Net.SPARK, t.getId(), t.getBoundingBox().getCenter(), 1.5, 0, 0, 0, C_SHADE);
        });
        for (int i = 14; i < 21; i++) Fight.in(i, () -> {                                            // reeled in, right in front of his fists
            if (!t.isAlive()) return;
            Vec3 w = p.position().add(Tech.flat(p.getYRot()).scale(2)).subtract(t.position());
            double n = w.length();
            if (n > 0.4 && n < 22) t.setDeltaMovement(w.scale(Math.min(1, 2.4 / n) * 0.72));
            else t.setDeltaMovement(0, 0, 0);
            t.hurtMarked = true;
        });
        Fight.in(21, () -> { if (t.isAlive()) Fight.hold(t, 16, Vec3.ZERO); });
    }

    /** Straight up out of the ground under them. */
    private static void serpent(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 24);
        Net.pose(p, "signlow");
        Fight.snd(l, p.position(), "shade", 1.2, 0.8);
        Fight.in(9, () -> {
            LivingEntity t = Heaven.target(p, 16, 0.84);
            Vec3 f = Tech.flat(p.getYRot()), to = t != null ? t.position() : Tech.ground(l, p.position().add(f.scale(8)));
            Vec3 at = Tech.ground(l, to.subtract(f.scale(2.2)));
            Manipulation.serpent(p, 3, at, p.getYRot(), 0, 9.5F, 12.4F, 0);
            Fight.snd(l, at, "curse_roar", 1, 0.9);
            Fight.ground(l, at, 26, 1.4);
        });
    }

    /** So many that nobody can say where he is. He is somewhere else. */
    private static void rabbits(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 8);
        Net.pose(p, "release");
        beast(l, B_RABBITS, p.position(), p.getYRot(), 0, 0, 70);
        pool(l, p.position(), 3.6, 20);
        Fight.snd(l, p.position(), "shade", 1, 1.6);
        st.guarded = Math.max(st.guarded, l.getGameTime() + 24);
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 2, false, false));
        Net.cue(l, Net.VANISH, p.getId(), p.position(), 0, 0, 0, 24, 0);
        for (int i = 4; i <= 44; i += 8) Fight.in(i, () -> {
            for (LivingEntity q : Tech.foes(p, p.position(), 6.5, 2)) {
                Vec3 d = q.position().subtract(p.position()).multiply(1, 0, 1).normalize();
                q.setDeltaMovement(d.scale(0.32).add(0, 0.14, 0));
                q.hurtMarked = true;
                Fight.deal(p, q, 0.7F * power(p), his(p));
                q.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2, false, false));
                if (q instanceof net.minecraft.world.entity.Mob m && !(m instanceof Shade)) m.setTarget(null);
                if (q instanceof Player) q.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false));
            }
        });
    }

    private static void elephant(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 28);
        Net.pose(p, "signbird");
        Tech.say(p, "elephant", C_SHADE);
        LivingEntity t = Heaven.target(p, 18, 0.84);
        Vec3 f = Tech.flat(p.getYRot()), to = t != null ? t.position() : Tech.ground(l, p.position().add(f.scale(8)));
        Vec3 c = Tech.ground(l, to);
        float yaw = p.getYRot();
        Net.cue(l, Net.GATE, 2, c.add(0, 11, 0), 0, 90, 7, 24, 0);
        Fight.snd(l, p.position(), "shade", 1.4, 0.6);
        Fight.in(10, () -> beast(l, B_ELEPHANT, c, yaw, 0, 0, 58));
        Fight.in(19, () -> {
            Fight.snd(l, c, "slam", 2.4, 0.6);
            Net.cue(l, Net.SHAKE, 0, c, 1, 0, 0, 0, 0);
            Fight.ground(l, c, 60, 2);
            for (LivingEntity q : Tech.foes(p, c, 4.6, 3)) {
                Vec3 d = q.position().subtract(c).multiply(1, 0, 1).normalize();
                Fight.hold(q, 8, d.scale(0.5).add(0, 0.45, 0));
                Fight.deal(p, q, 13.8F * power(p), his(p));
                Net.cue(l, Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), 2.6, d.x, d.z, 1, C_SHADE);
            }
        });
        Fight.in(28, () -> { Fight.snd(l, c, "elephant", 1.8, 1); Fight.snd(l, c, "jet", 1.5, 0.7); });
        for (int i = 32; i < 48; i += 4) Fight.in(i, () -> {                                        // everything it has in its trunk
            for (LivingEntity q : Tech.foes(p, c, 12, 4)) {
                Vec3 d = q.position().subtract(c).multiply(1, 0, 1);
                if (d.normalize().dot(Tech.flat(yaw)) < 0.72 && d.length() > 2) continue;
                q.setDeltaMovement(Tech.flat(yaw).scale(0.95).add(0, 0.16, 0));
                q.hurtMarked = true;
                q.clearFire();
                Fight.deal(p, q, 1.9F * power(p), his(p));
            }
        });
    }

    /** It mends whoever stands with him, and unravels what others have put on themselves. */
    private static void deer(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 20);
        Net.pose(p, "release");
        Vec3 f = Tech.flat(p.getYRot()), at = Tech.ground(l, p.position().subtract(new Vec3(-f.z, 0, f.x).scale(1.8)).add(f.scale(0.4)));
        pool(l, at, 3, 34);
        beast(l, B_DEER, at, p.getYRot(), 0, 0, 170);
        Fight.snd(l, at, "shade", 0.9, 1.2);
        for (int i = 16; i <= 156; i += 10) {
            int n = i;
            Fight.in(i, () -> {
                if (n % 40 == 16) Fight.snd(l, at, "heal", 0.8, 1);
                for (ServerPlayer q : l.getEntitiesOfClass(ServerPlayer.class, new AABB(at, at).inflate(6, 3, 6), q -> q == p || !Fight.foe(p, q))) {
                    q.heal(q.getMaxHealth() * 0.032F);
                    for (var e : List.copyOf(q.getActiveEffects())) if (!e.getEffect().value().isBeneficial()) q.removeEffect(e.getEffect());
                }
                for (Shade s : out(p)) if (s.position().distanceTo(at) < 7) s.heal(3);
                for (LivingEntity q : Tech.foes(p, at, 7, 3)) {
                    for (var e : List.copyOf(q.getActiveEffects())) if (e.getEffect().value().isBeneficial()) q.removeEffect(e.getEffect());
                    if (n == 16 && q instanceof ServerPlayer o) Tech.seal(o, 80);
                }
            });
        }
    }

    /** How far the ox has run. It only knows straight ahead, and it gets faster. */
    public static double oxAt(double t) { return t < 10 ? 0 : 0.75 * (t - 10) + 0.030 * (t - 10) * (t - 10); }
    public static final double OX_FAR = 34;

    private static void ox(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 24);
        Net.pose(p, "signdog");
        Vec3 f = Tech.flat(p.getYRot()), at = Tech.ground(l, p.position().add(f.scale(2)));
        pool(l, at, 4, 28);
        beast(l, B_OX, at, p.getYRot(), 0, 0, 44);
        Fight.snd(l, at, "shade", 1, 0.9);
        Fight.in(10, () -> Fight.snd(l, at, "hooves", 1.6, 1));
        Set<LivingEntity> done = new HashSet<>();
        for (int i = 11; i <= 40; i++) {
            double x = oxAt(i);
            if (x > OX_FAR) break;
            Fight.in(i, () -> {
                Vec3 c = at.add(f.scale(x));
                for (LivingEntity q : l.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(3.4), q -> Fight.foe(p, q) && !done.contains(q))) {
                    Vec3 d = q.position().subtract(at);
                    double a = d.dot(f);
                    if (Math.abs(a - x) > 1.9 + q.getBbWidth() / 2 || d.subtract(f.scale(a)).horizontalDistance() > 1.6 + q.getBbWidth() / 2) continue;
                    done.add(q);
                    float run = (float) Math.min(1, x / 20);                                       // the longer the run, the harder it hits
                    Fight.hold(q, 5, f.scale(1.1 + run).add(0, 0.5, 0));
                    Fight.deal(p, q, (7 + 11 * run) * power(p), his(p));
                    Net.cue(l, Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), 1.8 + 1.4 * run, f.x, f.z, 1, C_SHADE);
                    Net.cue(l, Net.SHAKE, 0, c, 0.4 + 0.5 * run, 0, 0, 0, 0);
                    Fight.snd(l, c, "slam", 1.3, 0.9);
                }
                if (((int) x & 1) == 0) Fight.ground(l, Tech.ground(l, c), 8, 1);
            });
        }
    }

    /** Down into his own shadow, and up out of somebody else's. */
    private static void dive(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 20);
        LivingEntity t = Heaven.target(p, 18, 0.86);
        Vec3 from = p.position(), f = p.getLookAngle(), to;
        if (t != null) to = t.position().subtract(Tech.flat(t.getYRot()).scale(1.3 + t.getBbWidth() / 2));
        else {
            Vec3 e = p.getEyePosition();
            to = l.clip(new ClipContext(e, e.add(f.scale(12)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation().subtract(f.scale(0.6));
        }
        Vec3 at = Tech.ground(l, to);
        if (!l.noCollision(p, p.getBoundingBox().move(at.subtract(from)).deflate(0.05))) at = t != null ? Tech.ground(l, t.position().add(t.position().subtract(from).multiply(1, 0, 1).normalize().scale(-1.6))) : from;
        Vec3 end = at;
        st.guarded = Math.max(st.guarded, l.getGameTime() + 16);
        SUNK.put(p.getUUID(), l.getGameTime() + 9);
        pool(l, from, 2.6, 20);
        pool(l, end, 2.6, 26);
        Net.cue(l, Net.VANISH, p.getId(), from, 0, 0, 0, 9, 0);
        Fight.snd(l, from, "shade", 1, 1.4);
        Fight.in(8, () -> {
            if (!p.isAlive()) return;
            float turn = t != null && t.isAlive() ? yaw(t.position().subtract(end)) : p.getYRot();
            p.connection.teleport(end.x, end.y, end.z, turn, p.getXRot());
            p.setDeltaMovement(0, 0.24, 0);
            p.hurtMarked = true;
            p.fallDistance = 0;
            Net.pose(p, "launch");
            Fight.snd(l, end, "shade", 1, 1.7);
        });
        if (t != null) Fight.in(14, () -> {
            if (!t.isAlive() || t.distanceTo(p) > 4.5) return;
            Fight.hold(t, 6, Tech.flat(p.getYRot()).scale(0.4).add(0, 0.55, 0));
            Fight.deal(p, t, 6.2F * power(p), his(p));
            Net.cue(l, Net.SPARK, t.getId(), t.getBoundingBox().getCenter(), 1.7, 0, 0, 1, C_SHADE);
            Fight.snd(l, t.position(), "hit_heavy", 1, 1);
        });
    }

    /** What he puts into his shadow stays there. */
    private static void storage(ServerPlayer p) {
        pool(p.serverLevel(), p.position(), 2.6, 30);
        Fight.snd(p.serverLevel(), p.position(), "shade", 0.8, 1.2);
        Sorcerer s = Fight.data(p);
        SimpleContainer c = new SimpleContainer(27) {
            @Override
            public void setChanged() {
                super.setChanged();
                for (int i = 0; i < 27; i++) s.shadow.set(i, getItem(i));
            }
        };
        for (int i = 0; i < 27; i++) c.setItem(i, s.shadow.get(i));
        p.openMenu(new SimpleMenuProvider((id, inv, q) -> ChestMenu.threeRows(id, inv, c), Component.translatable("cursedflow.shadow")));
    }

    // ---------------------------------------------------------------- the Divine General
    /** The words, and then it is there. If he has never beaten it, it is nobody's, and it starts with him. */
    private static void ritual(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        List<Shade> here = out(p).stream().filter(s -> s.kind() == Shade.GENERAL).toList();
        if (!here.isEmpty()) {
            here.forEach(Shade::sink);
            Tech.say(p, "sunk", C_SHADE);
            return;
        }
        boolean mine = Fight.data(p).tamed;
        busy(p, st, 80);
        st.guarded = Math.max(st.guarded, l.getGameTime() + 78);
        Net.pose(p, "treasure");
        Tech.say(p, "treasure", 0xC9D4FF);
        Vec3 f = Tech.flat(p.getYRot()), at = Tech.ground(l, p.position().subtract(f.scale(4.2)));
        float yaw = p.getYRot();
        Fight.snd(l, p.position(), "still", 1.6, 0.7);
        Fight.in(16, () -> { pool(l, at, 11, 92); Fight.snd(l, at, "shade", 1.8, 0.5); });
        for (int i = 0; i < 4; i++) Fight.in(20 + i * 7, () -> { Net.cue(l, Net.SHAKE, 0, at, 0.35, 0, 0, 0, 0); Fight.snd(l, at, "wheel", 0.8, 0.7); });
        Fight.in(RITUAL, () -> {
            if (!p.isAlive()) return;
            Shade s = CursedFlow.SHADE.get().create(l);
            s.moveTo(at.x, at.y, at.z, yaw, 0);
            s.yBodyRot = s.yHeadRot = yaw;
            s.begin(p, Shade.GENERAL, mine ? 700 : 3600, !mine);
            l.addFreshEntity(s);
            if (mine) out(p).add(s);
            Tech.say(p, mine ? "general" : "general.wild", mine ? 0xFFD83A : 0xFF6A5A);
            Fight.snd(l, at, "general", 3, 1);
            Net.cue(l, Net.FRAME, 0, at, 2, 0, 0, 0, 0);
            Net.cue(l, Net.SHAKE, 0, at, 1, 0, 0, 0, 0);
            Fight.ground(l, at, 70, 2);
        });
    }

    /** Beaten by the one who called it, and by nobody else: now it answers to him. */
    static void died(ServerPlayer p, LivingEntity t) {
        if (!(t instanceof Shade s) || s.kind() != Shade.GENERAL || !s.wild() || s.caller() != p) return;
        Fight.data(p).tamed = true;
        Tech.say(p, "tamed", 0xFFD83A);
        Fight.snd(p.serverLevel(), p.position(), "wheel", 2, 0.6);
        Fight.snd(p.serverLevel(), p.position(), "level", 1, 0.8);
        Fight.data(p).gain(400);
        Fight.body(p, Fight.data(p));
    }

    // ---------------------------------------------------------------- Chimera Shadow Garden
    private static void open(ServerPlayer p, State st) {
        Garden v = new Garden();
        v.caster = p;
        v.level = p.serverLevel();
        v.centre = Tech.ground(v.level, p.position());
        if (p.getY() - v.centre.y > 4) v.centre = p.position();
        GARDENS.put(p.getUUID(), v);
        busy(p, st, BURST + 12);
        Net.cue(v.level, Net.DOMAIN, p.getId(), v.centre, p.getYRot(), RADIUS, 0, 5, C_SHADE);
        Net.pose(p, "garden");
        Fight.snd(v.level, v.centre, "still", 1.4, 0.8);
        for (LivingEntity t : Tech.foes(p, v.centre, RADIUS, RADIUS)) if (!Heaven.unseen(t)) Fight.freeze(t, BURST + 4);
    }

    private static boolean tick(Garden v) {
        ServerPlayer p = v.caster;
        ServerLevel l = v.level;
        int t = ++v.t;
        boolean gone = !p.isAlive() || p.hasDisconnected() || p.level() != l;
        if (gone || t >= END) {
            Tech.burn(p, 300);
            if (gone) Net.cue(l, Net.DOMAIN, p.getId(), v.centre, 0, 0, 0, -1, C_SHADE);
            return false;
        }
        if (t < BURST) p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
        if (t == 10) Tech.say(p, "garden", C_SHADE);
        if (t == BURST) {
            Net.cue(l, Net.SURGE, 1, v.centre, 0, 0, RADIUS, 34, C_SHADE);
            Fight.snd(l, v.centre, "shade", 2.4, 0.5);
            Fight.snd(l, v.centre, "wave", 1.4, 0.6);
            Net.cue(l, Net.SHAKE, 0, v.centre, 0.9, 0, 0, 0, 0);
            v.in.addAll(Tech.foes(p, v.centre, RADIUS, RADIUS));
        }
        if (t <= BURST || t >= HUSH) return true;
        Limitless.wall(l, v.centre, RADIUS, p, v.in);
        for (LivingEntity e : v.in) if (e.isAlive() && t % 10 == 0 && !Heaven.unseen(e)) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 14, 2, false, false));      // up to the knees in it
        if ((t - BURST) % 14 != 0) return true;
        int beat = (t - BURST) / 14;
        for (LivingEntity e : List.copyOf(v.in)) if (e.isAlive() && !Heaven.unseen(e)) {
            Vec3 c = Tech.ground(l, e.position());
            float yaw = l.random.nextFloat() * 360;
            switch (beat % 4) {
                case 0 -> Manipulation.serpent(p, 3, c.subtract(Tech.flat(yaw).scale(2.2)), yaw, 0, 9.5F, 0.01F, 0);
                case 2 -> { beast(l, B_OWL, c.subtract(Tech.flat(yaw).scale(6)), yaw, 6, 0, 38); Fight.in(18, () -> { Net.cue(l, Net.BOLTS, 0, e.position(), 9, 2, 0, 10, C_SHADE); Fight.snd(l, e.position(), "thunder", 0.8, 1.3); }); }
                default -> { }
            }
            Fight.in(beat % 4 == 0 ? 4 : beat % 4 == 2 ? 18 : 3, () -> {
                if (!e.isAlive()) return;
                Net.cue(l, Net.SPIKES, 0, Tech.ground(l, e.position()), 0, 0, 0, 18, C_SHADE);
                Fight.dealSure(p, e, 4.6F * power(p), his(p));
                Fight.snd(l, e.position(), "cut", 0.8, 0.7);
                Net.cue(l, Net.SPARK, e.getId(), e.getBoundingBox().getCenter(), 1.4, 0, 0, 0, C_SHADE);
            });
        }
        return true;
    }

    // ---------------------------------------------------------------- time
    static void tick() { GARDENS.values().removeIf(v -> !tick(v)); }

    static void tick(ServerPlayer p, State st) { if (!has(p) && OUT.containsKey(p.getUUID())) leave(p); }

    static float hurt(ServerPlayer p) { return GARDENS.get(p.getUUID()) instanceof Garden v ? v.t < BURST + 14 ? 0 : 0.6F : SUNK.getOrDefault(p.getUUID(), 0L) > p.level().getGameTime() ? 0 : 1; }

    static void leave(ServerPlayer p) {
        List<Shade> l = OUT.remove(p.getUUID());
        if (l != null) l.forEach(Shade::sink);
        SUNK.remove(p.getUUID());
        Garden v = GARDENS.remove(p.getUUID());
        if (v != null) Net.cue(v.level, Net.DOMAIN, p.getId(), v.centre, 0, 0, 0, -1, C_SHADE);
    }

    static void clear() {
        GARDENS.clear();
        OUT.clear();
        SUNK.clear();
    }

    /** For the test film. */
    public static List<Shade> film(ServerPlayer p) { return out(p); }
}
