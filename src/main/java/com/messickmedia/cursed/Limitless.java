package com.messickmedia.cursed;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.network.PacketDistributor;

import com.messickmedia.cursed.Tech.State;

/**
 * The technique Limitless: Infinity that nothing crosses, Blue that pulls, Red that throws, and Purple where the two meet.
 * Without the Six Eyes it eats its owner alive, so he has the small set. With them it costs next to nothing and he has the other one.
 */
public final class Limitless {
    private Limitless() {}

    public static final String ID = "limitless";
    /** The small set. */
    public static final int BLUE = 0, FIST = 1, INFINITY = 2, RED = 3, BLINK = 4, MAX = 5, PURPLE = 6;
    /** With the Six Eyes. INFINITY sits on the same key. */
    public static final int E_RED = 0, E_MAX = 1, E_TELEPORT = 3, E_PURPLE = 4, E_FULL = 5, E_VOID = 6;
    public static final int C_BLUE = 0x3E8BFF, C_RED = 0xFF2B2B, C_PURPLE = 0xB04CFF, C_ICE = 0xBFE6FF;
    /** The clock of the domain: the sign, the opening, the end of the flood, the end. */
    /** 25 seconds in the air, and then he comes down slowly. */
    public static final int AIR = 500;
    public static final int V_BURST = 40, V_HUSH = 220, V_FADE = 226, V_END = 250;
    private static final double V_RADIUS = 17;
    private static final ResourceKey<DamageType> ERASED = ResourceKey.create(Registries.DAMAGE_TYPE, CursedFlow.id("erased")), FLOODED = ResourceKey.create(Registries.DAMAGE_TYPE, CursedFlow.id("flooded"));
    private static int nextId = 1;

    abstract static class Orb {
        final int id = nextId++;
        final ServerPlayer p;
        final ServerLevel l;
        final int kind;
        Vec3 at;
        double size;
        int age;

        Orb(ServerPlayer p, int kind, Vec3 at, double size) {
            this.p = p;
            this.l = p.serverLevel();
            this.kind = kind;
            this.at = at;
            this.size = size;
        }

        /** False when it is over. */
        abstract boolean tick();

        void show(boolean over) { PacketDistributor.sendToPlayersNear(l, null, at.x, at.y, at.z, 128, new Net.Orb(id, kind, at.x, at.y, at.z, (float) size, over)); }
    }

    private static final class Void {
        ServerPlayer caster;
        ServerLevel level;
        Vec3 centre;
        int t;
        final Set<LivingEntity> in = new HashSet<>();
    }

    static final List<Orb> ORBS = new ArrayList<>();
    private static final Map<UUID, Void> VOIDS = new HashMap<>();

    public static boolean inDomain(ServerPlayer p) { return VOIDS.containsKey(p.getUUID()); }
    private static float power(ServerPlayer p) { return Fight.data(p).power(); }
    private static DamageSource by(ServerPlayer p, ResourceKey<DamageType> k) { return p.damageSources().source(k, p); }

    static void cast(ServerPlayer p, State st, Kit k, int slot) {
        boolean eyes = k == Kit.SIX_EYES;
        if (slot == INFINITY) infinity(p, st, true);
        else if (eyes) switch (slot) {
            case E_RED -> red(p, st, 5, 12);
            case E_MAX -> max(p, st);
            case E_TELEPORT -> blink(p, st, 36, true);
            case E_PURPLE -> purple(p, st);
            case E_FULL -> full(p, st);
            default -> domain(p, st);
        }
        else switch (slot) {
            case BLUE -> blue(p, st);
            case FIST -> fist(p, st);
            case RED -> red(p, st, 10, 11);
            case BLINK -> blink(p, st, 10, false);
            case MAX -> max(p, st);
            default -> purple(p, st);
        }
    }

    // ---------------------------------------------------------------- Infinity
    static void infinity(ServerPlayer p, State st, boolean on) {
        boolean eyes = Fight.data(p).eyes;
        st.infinity = on;
        if (on) st.infinityLeft = eyes ? Integer.MAX_VALUE : 90;                                   // nobody holds it for long without the eyes
        st.dirty = true;
        if (on) {
            Net.pose(p, "infinity");
            Net.cue(p.serverLevel(), Net.BLINK, p.getId(), p.position().add(0, 1, 0), 0, 0, 0, 14, C_ICE);
        } else if (!eyes) {
            st.full[Kit.LIMITLESS.ordinal()][INFINITY] = 240;
            st.ready[Kit.LIMITLESS.ordinal()][INFINITY] = p.level().getGameTime() + 240;
        }
        Fight.snd(p.serverLevel(), p.position(), on ? "infinity" : "fade", 0.9, on ? 1 : 1.4);
        if (on) {
            if (st.air > 40) fly(p, st, true);
        } else if (!eyes && st.infinityLeft <= 0 && st.aloft) {
            // the wall is gone, but the space under his feet still holds
        } else fly(p, st, false);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, Net.look(p, Fight.data(p)));
    }

    /** Standing on the space under his feet. When that ends he does not drop, he glides. */
    private static void fly(ServerPlayer p, State st, boolean on) {
        var i = p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (i == null) return;
        if (st.aloft && !on && !p.onGround()) st.gliding = true;
        if (on) st.gliding = false;
        st.aloft = on;
        st.dirty = true;
        i.removeModifier(CursedFlow.id("standing"));
        if (on) {
            i.addTransientModifier(new AttributeModifier(CursedFlow.id("standing"), 1, AttributeModifier.Operation.ADD_VALUE));
            if (!p.onGround()) p.getAbilities().flying = true;                                  // caught in mid-fall
        } else if (!p.isCreative() && !p.isSpectator()) p.getAbilities().flying = false;
        p.onUpdateAbilities();
    }

    private static void air(ServerPlayer p, State st, Kit k) {
        boolean his = k == Kit.LIMITLESS || k == Kit.SIX_EYES;
        if (st.aloft) {
            if (!his || !p.isAlive() || Fight.data(p).energy <= 0 && !p.isCreative()) fly(p, st, false);
            else if (p.getAbilities().flying && !p.isCreative()) {
                if (--st.air <= 0) {
                    fly(p, st, false);
                    Fight.snd(p.serverLevel(), p.position(), "fade", 0.7, 1.2);
                } else if (st.air == 100) Tech.no(p, "air");
            } else if (p.onGround() && !st.infinity) fly(p, st, false);
        } else if (his && st.infinity && st.air >= AIR / 2 && p.onGround()) fly(p, st, true);      // rested, and it carries him again
        if (p.onGround()) st.air = Math.min(AIR, st.air + 4);
        if (st.gliding && (p.onGround() || p.isInWater() || !p.isAlive())) {
            st.gliding = false;
            st.dirty = true;
        }
        if (st.gliding) {
            p.fallDistance = 0;
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 8, 0, false, false, false));
        }
    }

    /** Whatever comes at him slows down and never arrives, unless it is one of the few things that do not cross space at all. */
    static boolean stops(ServerPlayer p, DamageSource by, float amount) {
        State st = Tech.state(p);
        if (!st.infinity || Fight.sure || by.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || by.is(DamageTypeTags.BYPASSES_RESISTANCE)) return false;
        if (by.getSourcePosition() == null && by.getDirectEntity() == null) return false;            // hunger, drowning, falling: nothing is coming
        Sorcerer s = Fight.data(p);
        s.energy = Math.max(0, s.energy - amount * 2.6F);
        s.dirty = true;
        Vec3 from = by.getSourcePosition() == null ? by.getDirectEntity().position() : by.getSourcePosition(), c = p.position().add(0, 1.1, 0), d = from.add(0, 1, 0).subtract(c).multiply(1, 0.4, 1).normalize();
        Net.cue(p.serverLevel(), Net.RIPPLE, p.getId(), c.add(d.scale(1.05)), d.x, d.y, d.z, 14, C_ICE);
        Fight.snd(p.serverLevel(), c, "ripple", 0.8, 0.95 + p.getRandom().nextFloat() * 0.15);
        return true;
    }

    static void tick(ServerPlayer p, State st, Kit k) {
        air(p, st, k);
        if (!st.infinity) return;
        Sorcerer s = Fight.data(p);
        if (k != Kit.LIMITLESS && k != Kit.SIX_EYES || !p.isAlive() || --st.infinityLeft <= 0 || s.energy <= 0 && !p.isCreative()) {
            infinity(p, st, false);
            return;
        }
        if (!p.isCreative()) s.energy = Math.max(0, s.energy - (s.eyes ? 0.075F : 0.45F));
        Vec3 c = p.position().add(0, 1, 0);
        for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(3.6), t -> t instanceof Projectile || t instanceof LivingEntity q && Fight.foe(p, q))) {
            if (e instanceof Projectile q && q.getOwner() == p || Fight.held(e)) continue;
            Vec3 d = c.subtract(e.position().add(0, e.getBbHeight() / 2, 0));
            double far = d.multiply(1, e instanceof Projectile ? 1 : 0, 1).length() - e.getBbWidth() / 2, in = e.getDeltaMovement().dot(d.normalize());
            if (!(e instanceof Projectile) && far < 1.35) {                                 // and nobody stands closer than this
                Vec3 away = d.multiply(-1, 0, -1);
                away = away.lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, p.getYRot()) : away.normalize();                       // right under him counts as in front
                e.setDeltaMovement(away.scale(0.14 + 0.42 * (1.35 - far)).add(0, Math.min(0, e.getDeltaMovement().y), 0));
                e.hurtMarked = true;
                continue;
            }
            if (in <= 0) continue;
            double left = Math.max(0, Math.min(1, (far - (e instanceof Projectile ? 0.75 : 1.35)) / 2));                              // half the way, half of the rest, half of that
            e.setDeltaMovement(e.getDeltaMovement().subtract(d.normalize().scale(in * (1 - left * left))));
            e.hurtMarked = true;
            if (e instanceof Projectile && in > 0.4) Net.cue(p.serverLevel(), Net.RIPPLE, p.getId(), e.position(), -d.normalize().x, -d.normalize().y, -d.normalize().z, 14, C_ICE);
        }
    }

    // ---------------------------------------------------------------- Blue
    private static void pull(ServerPlayer p, Vec3 at, double r, double force) {
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r), q -> Fight.foe(p, q))) {
            Vec3 d = at.subtract(t.getBoundingBox().getCenter());
            double far = d.length();
            if (far > r || far < 0.2) continue;
            double heavy = 1 - t.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE) * 0.5;
            Vec3 want = d.normalize().scale(Math.min(far * 0.45, force * heavy * (1.6 - far / r)));
            t.setDeltaMovement(t.getDeltaMovement().scale(0.55).add(want));
            t.fallDistance = 0;
            t.hurtMarked = true;
        }
        for (Entity e : p.serverLevel().getEntities(p, new AABB(at, at).inflate(r), q -> q instanceof net.minecraft.world.entity.item.ItemEntity || q instanceof Projectile)) {
            Vec3 d = at.subtract(e.position());
            if (d.length() > r || d.length() < 0.3) continue;
            e.setDeltaMovement(e.getDeltaMovement().scale(0.7).add(d.normalize().scale(force * 0.6)));
            e.hurtMarked = true;
        }
    }

    private static Vec3 reach(ServerPlayer p, double far) {
        Vec3 a = p.getEyePosition(), b = a.add(p.getLookAngle().scale(far));
        var hit = p.serverLevel().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? b : hit.getLocation().subtract(p.getLookAngle().scale(0.8));
    }

    private static void crush(Orb o, double r, float damage) {
        for (LivingEntity t : Tech.foes(o.p, o.at, r, r)) {
            Fight.hold(t, 5, new Vec3(0, 0.25, 0));
            Fight.deal(o.p, t, damage * power(o.p), o.p.damageSources().playerAttack(o.p));
            Net.cue(o.l, Net.SPARK, t.getId(), t.getBoundingBox().getCenter(), 1.2, 0, 0, 0, C_BLUE);
        }
        Net.cue(o.l, Net.SHAKE, 0, o.at, 0.5, 0, 0, 0, 0);
        Fight.snd(o.l, o.at, "blue_end", 1.2, 1);
    }

    /** A point where space is missing. Everything near falls into it. */
    private static void blue(ServerPlayer p, State st) {
        st.busy = p.level().getGameTime() + 16;
        Net.pose(p, "blue");
        Fight.in(5, () -> {
            if (!p.isAlive()) return;
            Vec3 at = reach(p, 9);
            Fight.snd(p.serverLevel(), at, "blue", 1.3, 1);
            ORBS.add(new Orb(p, 0, at, 0.62) {
                @Override
                boolean tick() {
                    pull(p, at, 7, 0.34);
                    if (age % 7 == 6) for (LivingEntity t : Tech.foes(p, at, 1.9, 1.9)) Fight.deal(p, t, 1.1F * power(p), p.damageSources().playerAttack(p));
                    if (age < 36) return true;
                    crush(this, 2.6, 4.5F);
                    return false;
                }
            });
        });
    }

    /** Blue in the palm: they are pulled into the punch. */
    private static void fist(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        st.busy = l.getGameTime() + 22;
        Net.pose(p, "bluefist");
        Fight.snd(l, p.position(), "blue", 0.8, 1.5);
        Vec3 f = p.getLookAngle();
        LivingEntity t = Tech.foes(p, p.position(), 13, 5).stream().filter(q -> q.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize().dot(f) > 0.88 && p.hasLineOfSight(q)).min(java.util.Comparator.comparingDouble(q -> q.distanceToSqr(p))).orElse(null);
        if (t == null) return;
        Vec3 to = p.position().add(Tech.flat(p.getYRot()).scale(1.5 + t.getBbWidth() / 2)), d = to.subtract(t.position());
        for (int i = 1; i < 9; i++) {
            int n = i;
            Fight.in(i, () -> {
                if (!t.isAlive()) return;
                Vec3 left = to.subtract(t.position());
                Fight.hold(t, 2, left.scale(1.0 / (9 - n)));
                t.setDeltaMovement(left.scale(1.0 / (9 - n)));
                t.hurtMarked = true;
            });
        }
        Fight.in(10, () -> {
            if (!t.isAlive() || t.distanceTo(p) > 4.5) return;
            Vec3 at = t.getBoundingBox().getCenter(), go = Tech.flat(p.getYRot());
            Fight.hold(t, 8, go.scale(1.5).add(0, 0.4, 0));
            Fight.deal(p, t, 8 * power(p), p.damageSources().playerAttack(p));
            Net.cue(l, Net.SPARK, t.getId(), at, 1.9, go.x, go.z, 1, C_BLUE);
            Net.cue(l, Net.STOP, p.getId(), at, 0, 0, 0, 7, 0);
            Net.cue(l, Net.SHAKE, 0, at, 0.7, 0, 0, 0, 0);
            Fight.snd(l, at, "hit_heavy", 1.2, 1);
        });
    }

    /** Blue at full output, led by the eyes: it goes where he looks and takes everything along. */
    private static void max(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        st.busy = l.getGameTime() + 74;
        Net.pose(p, "maxblue");
        Tech.say(p, "maxblue", C_BLUE);
        Fight.in(7, () -> {
            if (!p.isAlive()) return;
            Fight.snd(l, p.position(), "blue_max", 1.8, 1);
            ORBS.add(new Orb(p, 0, reach(p, 6), 1.35) {
                @Override
                boolean tick() {
                    at = at.add(reach(p, 8.5).subtract(at).scale(0.24));
                    pull(p, at, 11, 0.55);
                    if (age % 6 == 5) for (LivingEntity t : Tech.foes(p, at, 2.8, 2.8)) {
                        Fight.deal(p, t, 2 * power(p), p.damageSources().playerAttack(p));
                        Net.cue(l, Net.SPARK, t.getId(), t.getBoundingBox().getCenter(), 0.8, 0, 0, 0, C_BLUE);
                    }
                    if (age % 3 == 0) {
                        Vec3 g = Tech.ground(l, at);
                        if (at.y - g.y < 4) Fight.ground(l, g, 5, 0.9);
                        for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(at).offset(-2, -2, -2), BlockPos.containing(at).offset(2, 2, 2))) if (b.distToCenterSqr(at) < 6) Tech.carve(p, b.immutable(), 2);
                    }
                    if (age % 12 == 0) Net.cue(l, Net.SHAKE, 0, at, 0.3, 0, 0, 0, 0);
                    if (age < 66 && p.isAlive()) return true;
                    crush(this, 4, 8);
                    return false;
                }
            });
        });
    }

    // ---------------------------------------------------------------- Red
    /** The reverse of it: twice the force, and outward. */
    private static void red(ServerPlayer p, State st, int wait, float damage) {
        ServerLevel l = p.serverLevel();
        st.busy = l.getGameTime() + wait + 8;
        Net.pose(p, wait < 8 ? "redfast" : "red");
        Fight.snd(l, p.position(), "red_charge", 1, wait < 8 ? 1.5 : 1);
        Fight.in(wait, () -> {
            if (!p.isAlive()) return;
            Vec3 d = p.getLookAngle(), from = p.getEyePosition().add(0, -0.2, 0).add(d.scale(1.2));
            Fight.snd(l, from, "red", 1.6, 1);
            Net.cue(l, Net.SHAKE, 0, from, 0.4, 0, 0, 0, 0);
            ORBS.add(new Orb(p, 1, from, 0.42) {
                @Override
                boolean tick() {
                    Vec3 a = at, b = a.add(d.scale(2.6));
                    var wall = l.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
                    LivingEntity hit = l.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(0.6), t -> Fight.foe(p, t)).stream().min(java.util.Comparator.comparingDouble(t -> t.position().distanceToSqr(a))).orElse(null);
                    at = hit != null ? hit.getBoundingBox().getCenter() : wall.getType() == HitResult.Type.BLOCK ? wall.getLocation() : b;
                    if (hit == null && wall.getType() == HitResult.Type.MISS && age < 18) return true;
                    burst(p, at, 5.5, damage);
                    return false;
                }
            });
        });
    }

    private static void burst(ServerPlayer p, Vec3 at, double r, float damage) {
        ServerLevel l = p.serverLevel();
        Vec3 g = Tech.ground(l, at);
        for (LivingEntity t : Tech.foes(p, at, r, r)) {
            Vec3 d = t.getBoundingBox().getCenter().subtract(at);
            Vec3 out = d.multiply(1, 0, 1).length() < 0.4 ? t.position().subtract(p.position()).multiply(1, 0, 1).normalize() : d.multiply(1, 0, 1).normalize();
            double k = 1 - 0.5 * Math.min(1, d.length() / r), heavy = 1 - t.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE) * 0.6;
            Fight.hold(t, 6, out.scale(2.9 * k * heavy).add(0, 0.55 * k, 0));
            Fight.deal(p, t, (float) (damage * k * power(p)), p.damageSources().playerAttack(p));
        }
        Net.cue(l, Net.SPARK, 0, at, 3.4, 0, 0, 1, C_RED);
        Net.cue(l, Net.SHAKE, 0, at, 0.85, 0, 0, 0, 0);
        Net.cue(l, Net.FRAME, 0, at, 1.4, 0, 0, 2, 0);
        Fight.snd(l, at, "red_blast", 2, 1);
        if (at.y - g.y < 3) Fight.ground(l, g, 30, 1.5);
        for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(at).offset(-3, -2, -3), BlockPos.containing(at).offset(3, 3, 3))) if (b.distToCenterSqr(at) < 9) Tech.carve(p, b.immutable(), 2);
    }

    // ---------------------------------------------------------------- moving
    /** Blue on himself: he is there before the sound is. With the eyes he goes behind whoever he looks at. */
    private static void blink(ServerPlayer p, State st, double far, boolean eyes) {
        ServerLevel l = p.serverLevel();
        st.busy = l.getGameTime() + 5;
        Vec3 from = p.position(), look = p.getLookAngle(), a = p.getEyePosition();
        float yaw = p.getYRot(), pitch = p.getXRot();
        Vec3 to = null;
        if (eyes) {
            LivingEntity t = l.getEntitiesOfClass(LivingEntity.class, new AABB(a, a.add(look.scale(far))).inflate(1.5), q -> Fight.foe(p, q) && q.getBoundingBox().getCenter().subtract(a).normalize().dot(look) > 0.985 && p.hasLineOfSight(q)).stream().min(java.util.Comparator.comparingDouble(q -> q.distanceToSqr(p))).orElse(null);
            if (t != null) {
                Vec3 d = t.position().subtract(from).multiply(1, 0, 1).normalize();
                to = room(p, t.position().add(d.scale(1.4 + t.getBbWidth() / 2)));
                if (to != null) {
                    yaw = (float) Math.toDegrees(Math.atan2(d.x, -d.z));                          // turned round to face him
                    pitch = 5;
                }
            }
        }
        for (double d = far; to == null && d >= 1; d -= 0.5) {
            var hit = l.clip(new ClipContext(a, a.add(look.scale(d)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() == HitResult.Type.MISS) to = room(p, a.add(look.scale(d)).subtract(0, p.getEyeHeight() * (pitch > 5 ? 1 : 0.6), 0));
            else d = Math.min(d, hit.getLocation().distanceTo(a));
        }
        if (to == null) return;
        Net.cue(l, Net.BLINK, p.getId(), from.add(0, 1, 0), 0, 0, 0, 9, eyes ? C_ICE : C_BLUE);
        p.teleportTo(l, to.x, to.y, to.z, yaw, pitch);
        p.fallDistance = 0;
        Net.cue(l, Net.BLINK, p.getId(), to.add(0, 1, 0), 1, 0, 0, 9, eyes ? C_ICE : C_BLUE);
        Net.pose(p, "blink");
        Fight.snd(l, to, "blink", 1, eyes ? 1.15 : 0.95);
    }

    /** Somewhere to stand at or a little above that place. */
    private static Vec3 room(ServerPlayer p, Vec3 at) {
        for (double y = 0; y <= 1.5; y += 0.5) {
            Vec3 q = at.add(0, y, 0);
            if (p.level().noCollision(p, p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(q))) return q;
        }
        return null;
    }

    // ---------------------------------------------------------------- Purple
    private static void purple(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        boolean eyes = Fight.data(p).eyes;
        st.busy = l.getGameTime() + 48;
        Net.pose(p, "purple");
        Fight.snd(l, p.position(), "purple_charge", 1.5, 1);
        Tech.say(p, "purple", C_PURPLE);
        Fight.in(33, () -> {
            if (!p.isAlive()) return;
            loose(p, 1.7, 1.9, 30, 27);
            if (!eyes) Tech.burn(p, 240);                                                   // it takes everything he has
        });
    }

    /** All of it, spoken out and shown: twice the size of what it should be. */
    private static void full(ServerPlayer p, State st) {
        Net.pose(p, "purplefull");
        ServerLevel l = p.serverLevel();
        Fight.snd(l, p.position(), "chant", 1.3, 1.15);
        Tech.chant(st, t -> {
            if (t == 4 || t == 22 || t == 40) Tech.say(p, "full." + t / 18, C_PURPLE);
            if (t == 44) Fight.snd(l, p.position(), "purple_charge", 1.8, 0.8);
            if (t < 76) return false;
            st.busy = l.getGameTime() + 22;
            loose(p, 3.6, 2.1, 38, 46);
            return true;
        });
    }

    /** What has no mass, thrown. Where it was there is nothing left. */
    private static void loose(ServerPlayer p, double size, double speed, int life, float damage) {
        ServerLevel l = p.serverLevel();
        Vec3 d = p.getLookAngle(), from = p.getEyePosition().add(0, -0.3, 0).add(d.scale(1.5 + size));
        Fight.snd(l, from, "purple", 2.6, size > 3 ? 0.8 : 1);
        Net.cue(l, Net.FRAME, 0, from, 2.4, 0, 0, 4, 0);
        Net.cue(l, Net.SHAKE, 0, from, 1, 0, 0, 0, 0);
        Fight.ground(l, Tech.ground(l, from), 26, 1.4);
        Set<LivingEntity> done = new HashSet<>();
        ORBS.add(new Orb(p, 2, from, size) {
            @Override
            boolean tick() {
                Vec3 a = at;
                at = a.add(d.scale(speed));
                for (LivingEntity t : l.getEntitiesOfClass(LivingEntity.class, new AABB(a, at).inflate(size + 0.6), t -> Fight.foe(p, t) && !done.contains(t))) {
                    if (t.getBoundingBox().getCenter().distanceTo(a.add(at).scale(0.5)) > size + 1.4 + t.getBbWidth()) continue;
                    done.add(t);
                    Fight.hold(t, 8, d.scale(0.8).add(0, 0.3, 0));
                    Fight.deal(p, t, damage * power(p), by(p, ERASED));
                    Net.cue(l, Net.SPARK, t.getId(), t.getBoundingBox().getCenter(), 2.2, d.x, d.z, 1, C_PURPLE);
                }
                int n = (int) Math.ceil(size + 1);
                for (BlockPos b : BlockPos.betweenClosed(BlockPos.containing(at).offset(-n, -n, -n), BlockPos.containing(at).offset(n, n, n))) if (b.distToCenterSqr(at) < (size + 1) * (size + 1)) Tech.carve(p, b.immutable(), 60);
                if (age % 3 == 0) {
                    Net.cue(l, Net.SHAKE, 0, at, 0.5, 0, 0, 0, 0);
                    Vec3 g = Tech.ground(l, at);
                    if (at.y - g.y < size + 2) Fight.ground(l, g, 8, 1.3);
                }
                return age < life;
            }
        });
    }

    // ---------------------------------------------------------------- Unlimited Void
    /** A closed place where everything is known at once. Whoever is in it takes it all in and can do nothing. */
    private static void domain(ServerPlayer p, State st) {
        Void v = new Void();
        v.caster = p;
        v.level = p.serverLevel();
        v.centre = Tech.ground(v.level, p.position());
        if (p.position().y - v.centre.y > 4) v.centre = p.position();
        VOIDS.put(p.getUUID(), v);
        st.busy = p.level().getGameTime() + V_BURST + 16;
        Net.cue(v.level, Net.DOMAIN, p.getId(), v.centre, p.getYRot(), V_RADIUS, 0, 1, C_BLUE);
        Net.pose(p, "void");
        Fight.snd(v.level, v.centre, "still", 1.4, 1.25);
        for (LivingEntity t : Tech.foes(p, v.centre, V_RADIUS, V_RADIUS)) if (!Heaven.unseen(t)) Fight.freeze(t, V_BURST + 4);
    }

    /** The wall of a closed domain holds from both sides. */
    static void wall(ServerLevel l, Vec3 c, double r, ServerPlayer p, Set<LivingEntity> in) {
        for (Entity e : l.getEntities((Entity) null, new AABB(c, c).inflate(r + 2), q -> q instanceof LivingEntity && !q.isSpectator())) {
            Vec3 d = e.position().add(0, 1, 0).subtract(c);
            if (Heaven.unseen((LivingEntity) e)) continue;                                      // for him there is no wall either
            boolean inside = e == p || in.contains(e);
            if (inside ? d.length() > r - 1 : d.length() < r + 1 && d.length() > r - 2) {
                e.setDeltaMovement(d.normalize().scale(inside ? -0.5 : 0.5));
                e.hurtMarked = true;
            }
        }
    }

    private static boolean tick(Void v) {
        ServerPlayer p = v.caster;
        ServerLevel l = v.level;
        int t = ++v.t;
        boolean gone = !p.isAlive() || p.hasDisconnected() || p.level() != l;
        if (gone || t >= V_END) {
            Tech.burn(p, 300);
            if (gone) Net.cue(l, Net.DOMAIN, p.getId(), v.centre, 0, 0, 0, -1, C_BLUE);
            return false;
        }
        if (t < V_BURST) p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
        if (t == 12) Tech.say(p, "void", C_ICE);
        if (t == V_BURST) {
            Fight.snd(l, v.centre, "void", 2.4, 1);
            Net.cue(l, Net.SHAKE, 0, v.centre, 0.8, 0, 0, 0, 0);
            v.in.addAll(Tech.foes(p, v.centre, V_RADIUS, V_RADIUS));
        }
        if (t == V_BURST + 10) Fight.snd(l, v.centre, "void_hum", 1.2, 1);
        if (t > V_BURST && t < V_HUSH) {
            for (LivingEntity e : v.in) {
                if (!e.isAlive() || Heaven.unseen(e)) continue;                                // a body without energy is not there for it
                Fight.freeze(e, 3);
                if ((t - V_BURST) % 12 == 0) {
                    float k = (t - V_BURST) / (float) (V_HUSH - V_BURST);
                    Fight.dealSure(p, e, (0.6F + 1.5F * k) * power(p) + Math.min(e.getMaxHealth() * 0.012F, 2 * power(p)), by(p, FLOODED));
                    Net.cue(l, Net.SPARK, e.getId(), e.getEyePosition(), 0.5 + 0.5 * k, 0, 0, 0, C_ICE);
                }
            }
            wall(l, v.centre, V_RADIUS, p, v.in);
        }
        if (t == V_HUSH) {
            Fight.snd(l, v.centre, "silence", 1.2, 1.2);
            for (LivingEntity e : v.in) if (e.isAlive() && !Heaven.unseen(e)) {                 // it takes a while to come back from that
                e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 100, 3, false, false));
                e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 100, 1, false, false));
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- time
    static void tick() {
        List<Orb> now = List.copyOf(ORBS);
        for (Orb o : now) {
            boolean on = o.p.level() == o.l && !o.p.hasDisconnected() && o.tick();
            o.age++;
            o.show(!on);
            if (!on) ORBS.remove(o);
        }
        VOIDS.values().removeIf(v -> !tick(v));
    }

    static float hurt(ServerPlayer p) { return VOIDS.get(p.getUUID()) instanceof Void v ? v.t < V_BURST + 20 ? 0 : 0.6F : 1; }

    static void leave(ServerPlayer p) {
        Void v = VOIDS.remove(p.getUUID());
        if (v != null) Net.cue(v.level, Net.DOMAIN, p.getId(), v.centre, 0, 0, 0, -1, C_BLUE);
    }

    static void clear() {
        ORBS.clear();
        VOIDS.clear();
    }
}
