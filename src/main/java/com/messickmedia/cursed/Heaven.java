package com.messickmedia.cursed;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.Tech.State;

/**
 * Heavenly Restriction: born without a drop of cursed energy, and with a body to make up for it.
 * Bare hands have one set of moves, a cursed tool in the hand another. Curses do not notice him, and what hits
 * everybody in a domain does not find him.
 */
public final class Heaven {
    private Heaven() {}

    public static final String ID = "heavenly";
    /** Bare-handed. */
    public static final int RUSH = 0, BARRAGE = 1, THROW = 2, QUAKE = 3, BOULDER = 4, AIR = 5, OVERWHELM = 6;
    /** With a tool in the hand. */
    public static final int DRAW = 0, FLURRY = 1, CHAIN = 2, PLUNGE = 3, NEXT = 4, BLIND = 5, CARNAGE = 6;
    private static final ResourceKey<DamageType> SOUL = ResourceKey.create(Registries.DAMAGE_TYPE, CursedFlow.id("soul"));
    /** Cut in the soul: does not heal until then. */
    private static final Map<LivingEntity, Long> WOUNDS = new HashMap<>();

    private abstract static class Flying {
        final ServerPlayer p;
        final Entity shown;
        int age;

        Flying(ServerPlayer p, Entity shown) {
            this.p = p;
            this.shown = shown;
        }

        abstract boolean tick();
    }

    private static final List<Flying> FLYING = new ArrayList<>();

    public static boolean has(Player p) { return ID.equals(Fight.data(p).technique); }

    /** What looks for energy does not find him: curses, and the sure hit of a domain. */
    public static boolean unseen(LivingEntity e) { return e instanceof Player p && has(p); }

    public static boolean wounded(LivingEntity t) { return WOUNDS.getOrDefault(t, 0L) > t.level().getGameTime(); }

    // ---------------------------------------------------------------- the tools, in anybody's hand
    public static boolean tool(ItemStack s) { return s.is(CursedFlow.KATANA.get()) || s.is(CursedFlow.CLOUD.get()) || s.is(CursedFlow.SOUL.get()) || s.is(CursedFlow.SPEAR.get()); }

    /** One hit with what he holds, and what that thing does to whoever it touches. */
    static void hit(ServerPlayer p, LivingEntity t, float damage, Vec3 fly, int stop) {
        ItemStack s = p.getMainHandItem();
        ServerLevel l = p.serverLevel();
        boolean strong = has(p);
        if (!tool(s)) {                                                                     // plain hands: the force is there, but nothing in it that a curse has to fear
            Fight.hold(t, stop, fly);
            Fight.blunt(p, t, damage);
            return;
        }
        Vec3 at = t.getBoundingBox().getCenter();
        if (s.is(CursedFlow.CLOUD.get())) {                                                // nothing in it but the arm that swings it
            damage *= strong ? 1.28F : 0.85F;
            fly = fly.scale(strong ? 1.7 : 1.2);
            Net.cue(l, Net.SHAKE, 0, at, 0.35, 0, 0, 0, 0);
            Net.cue(l, Net.RIPPLE, 0, at, fly.x, fly.y + 0.01, fly.z, 9, 0xFFFFFF);
            Fight.snd(l, at, "staff", 0.9, 0.92 + l.random.nextFloat() * 0.16);
        }
        Fight.hold(t, stop, fly);
        if (s.is(CursedFlow.SPEAR.get())) {
            damage *= 0.88F;
            if (t instanceof ServerPlayer q) Tech.seal(q, 100);
            else {
                t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 80, 1, false, false));
                t.removeEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
                t.removeEffect(net.minecraft.world.effect.MobEffects.REGENERATION);
            }
            Net.cue(l, Net.BLINK, 0, at, 0, 0, 0, 8, 0xFFFFFF);
            Fight.snd(l, at, "undo", 0.7, 0.95 + l.random.nextFloat() * 0.1);
            Fight.dealSure(p, t, damage, p.damageSources().playerAttack(p));
        } else if (s.is(CursedFlow.SOUL.get())) {
            WOUNDS.put(t, l.getGameTime() + 120);
            Fight.deal(p, t, damage * 0.9F, new DamageSource(l.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SOUL), p));
        } else Fight.deal(p, t, damage, p.damageSources().playerAttack(p));
        if (!p.isCreative() && l.random.nextInt(3) == 0) s.hurtAndBreak(1, p, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
    }

    // ---------------------------------------------------------------- casting
    static void cast(ServerPlayer p, State st, Kit k, int slot) {
        if (k == Kit.HEAVENLY) switch (slot) {
            case RUSH -> rush(p, st);
            case BARRAGE -> barrage(p, st);
            case THROW -> hurl(p, st);
            case QUAKE -> quake(p, st);
            case BOULDER -> boulder(p, st);
            case AIR -> air(p, st);
            default -> overwhelm(p, st);
        }
        else switch (slot) {
            case DRAW -> draw(p, st);
            case FLURRY -> flurry(p, st);
            case CHAIN -> chain(p, st);
            case PLUNGE -> plunge(p, st);
            case NEXT -> next(p, st);
            case BLIND -> blind(p, st);
            default -> carnage(p, st);
        }
    }

    private static float power(ServerPlayer p) { return Fight.data(p).power(); }
    private static void busy(ServerPlayer p, State st, int ticks) { st.busy = p.level().getGameTime() + ticks; }

    private static void push(ServerPlayer p, Vec3 v) {
        p.setDeltaMovement(v);
        p.hurtMarked = true;
        p.fallDistance = 0;
    }

    /** Whoever he looks at, near the middle of his view first. */
    static LivingEntity target(ServerPlayer p, double far, double least) {
        Vec3 a = p.getEyePosition(), f = p.getLookAngle();
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(far), t -> {
            Vec3 d = t.getBoundingBox().getCenter().subtract(a);
            return Fight.foe(p, t) && d.length() < far + t.getBbWidth() && (d.length() < 1.6 || d.normalize().dot(f) > least) && p.hasLineOfSight(t);
        }).stream().min(Comparator.comparingDouble(t -> t.distanceTo(p) * (2.2 - t.getBoundingBox().getCenter().subtract(a).normalize().dot(f)))).orElse(null);
    }

    private static List<LivingEntity> front(ServerPlayer p, double r, double least) {
        Vec3 f = Tech.flat(p.getYRot());
        List<LivingEntity> l = Tech.foes(p, p.position(), r, 2.4);
        l.removeIf(t -> t.distanceTo(p) > 1.5 && t.position().subtract(p.position()).multiply(1, 0, 1).normalize().dot(f) < least);
        return l;
    }

    private static void spark(ServerPlayer p, LivingEntity t, double size) {
        Vec3 f = Tech.flat(p.getYRot());
        Net.cue(p.serverLevel(), Net.SPARK, t.getId(), t.getBoundingBox().getCenter(), size, f.x, f.z, 0, 0xFFFFFF);
    }

    /** The air breaking in front of him. */
    private static void sonic(ServerPlayer p, Vec3 at, Vec3 d, int life) { Net.cue(p.serverLevel(), Net.RIPPLE, p.getId(), at, d.x, d.y, d.z, life, 0xFFFFFF); }

    /** The air he has gone through, drawn out into threads. */
    private static void trail(ServerPlayer p, Vec3 at, Vec3 d, double far) { Vow.act(p.serverLevel(), Vow.B_TRAIL, at, Math.toDegrees(Math.atan2(-d.x, d.z)), Math.toDegrees(-Math.asin(Math.max(-1, Math.min(1, d.y)))), far, 13, 0); }

    /** A cut in the air: black, with white lips. */
    static void line(ServerLevel l, Vec3 at, float yaw, double roll, double len, double width, int life) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(l, null, at.x, at.y, at.z, 96, new Net.Cut(at.x, at.y, at.z, yaw, 0, (float) roll, (float) len, (float) width, 0, life, 0xD8E2F0));
    }

    // ---------------------------------------------------------------- bare hands
    private static void rush(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        LivingEntity t = target(p, 10, 0.8);
        Vec3 d = t != null ? t.position().subtract(p.position()) : p.getLookAngle().multiply(1, 0.2, 1).normalize().scale(7);
        double far = Math.max(0, d.length() - 1.7);
        busy(p, st, 15);
        Net.pose(p, "rush");
        Fight.snd(l, p.position(), "dash", 1, 1.15);
        Fight.ground(l, p.position(), 14, 0.9);
        sonic(p, p.position().add(0, 1, 0), d.normalize(), 10);
        trail(p, p.position().add(0, 1, 0), d.normalize(), far + 1.5);
        for (int i = 1; i <= 4; i++) Fight.in(i, () -> push(p, d.normalize().scale(far / 4 * 1.05).add(0, 0.03, 0)));
        Fight.in(6, () -> {
            push(p, p.getDeltaMovement().scale(0.2));
            Vec3 f = Tech.flat(p.getYRot());
            boolean any = false;
            for (LivingEntity q : front(p, 3.6, 0.45)) {
                hit(p, q, 8.5F * power(p), f.scale(1.9).add(0, 0.4, 0), 8);
                spark(p, q, 1.9);
                sonic(p, q.getBoundingBox().getCenter(), f, 14);
                any = true;
            }
            if (!any) return;
            Net.cue(l, Net.STOP, p.getId(), p.position(), 0, 0, 0, 7, 0);
            Net.cue(l, Net.SHAKE, 0, p.position(), 0.75, 0, 0, 0, 0);
            Fight.snd(l, p.position(), "hit_heavy", 1.3, 0.9);
        });
    }

    private static void barrage(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 30);
        Net.pose(p, "barrage");
        for (int i = 0; i < 9; i++) {
            boolean last = i == 8;
            Fight.in(last ? 23 : 3 + i * 2, () -> {
                Vec3 f = Tech.flat(p.getYRot());
                push(p, f.scale(0.14).add(0, Math.min(0, p.getDeltaMovement().y), 0));
                Fight.snd(l, p.position(), last ? "whoosh_heavy" : "whoosh", 0.6, 1.2 + l.random.nextFloat() * 0.3);
                List<LivingEntity> in = front(p, 3.8, 0.5);
                for (LivingEntity q : in.subList(0, Math.min(3, in.size()))) {
                    hit(p, q, (last ? 5 : 1.35F) * power(p), last ? f.scale(1.7).add(0, 0.45, 0) : Vec3.ZERO, last ? 8 : 4);
                    Vec3 at = q.getBoundingBox().getCenter().add((l.random.nextDouble() - 0.5) * 0.7, (l.random.nextDouble() - 0.3) * 0.9, (l.random.nextDouble() - 0.5) * 0.7).subtract(f.scale(0.4));
                    Net.cue(l, Net.SPARK, q.getId(), at, last ? 1.9 : 0.8, f.x, f.z, 0, 0xFFFFFF);
                    if (last) sonic(p, at, f, 13);
                }
                if (in.isEmpty()) return;
                Net.cue(l, Net.SHAKE, 0, p.position(), last ? 0.7 : 0.26, 0, 0, 0, 0);
                Fight.snd(l, p.position(), last ? "hit_heavy" : "hit", 1, last ? 1 : 1 + l.random.nextFloat() * 0.25);
                if (last) Net.cue(l, Net.STOP, p.getId(), p.position(), 0, 0, 0, 6, 0);
            });
        }
    }

    /** Taken by whatever there is to take, turned once, and let go. */
    private static void hurl(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 24);
        Net.pose(p, "throw");
        Fight.snd(l, p.position(), "whoosh", 0.8, 0.8);
        Fight.in(4, () -> {
            LivingEntity t = target(p, 4.4, 0.4);
            if (t == null) return;
            Fight.snd(l, t.position(), "hit", 0.8, 0.8);
            for (int i = 0; i < 10; i++) {
                int n = i;
                Fight.in(i + 1, () -> {
                    if (!t.isAlive()) return;
                    double a = Math.toRadians(p.getYRot()) + (n / 9.0) * Math.PI * 2;                 // once round him
                    Vec3 at = p.position().add(-Math.sin(a) * 1.9, 0.5 + 0.7 * Math.sin(n / 9.0 * Math.PI), Math.cos(a) * 1.9);
                    Fight.hold(t, 3, Vec3.ZERO);
                    t.teleportTo(at.x, at.y, at.z);
                });
            }
            Fight.in(12, () -> {
                if (!t.isAlive()) return;
                Vec3 d = p.getLookAngle().add(0, 0.12, 0).normalize();
                double heavy = 1 - t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * 0.45;
                hit(p, t, 5 * power(p), d.scale(2.6 * heavy), 1);
                sonic(p, t.getBoundingBox().getCenter(), d, 14);
                Net.cue(l, Net.SHAKE, 0, p.position(), 0.5, 0, 0, 0, 0);
                Fight.snd(l, p.position(), "whoosh_heavy", 1.2, 1);
                boolean[] done = {false};
                for (int i = 2; i < 20; i++) Fight.in(i, () -> {                                      // into a wall or into somebody else
                    if (done[0] || !t.isAlive()) return;
                    LivingEntity other = Tech.foes(p, t.position(), 1.5, 1.6).stream().filter(q -> q != t).findFirst().orElse(null);
                    if (!t.horizontalCollision && !t.verticalCollision && other == null) return;
                    done[0] = true;
                    Vec3 at = t.position();
                    Fight.ground(l, Tech.ground(l, at), 26, 1.2);
                    Net.cue(l, Net.SHAKE, 0, at, 0.7, 0, 0, 0, 0);
                    Fight.snd(l, at, "slam", 1.2, 1);
                    hit(p, t, 6 * power(p), new Vec3(0, 0.35, 0), 5);
                    for (LivingEntity q : Tech.foes(p, at, 2.6, 2)) if (q != t) {
                        hit(p, q, 6 * power(p), d.scale(0.9).add(0, 0.5, 0), 5);
                        spark(p, q, 1.5);
                    }
                });
            });
        });
    }

    private static void quake(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 24);
        Net.pose(p, "quake");
        Fight.snd(l, p.position(), "windup", 0.8, 1.2);
        Fight.in(9, () -> {
            if (!p.isAlive()) return;
            push(p, new Vec3(0, -1, 0));
            Vec3 c = Tech.ground(l, p.position().add(Tech.flat(p.getYRot()).scale(0.7)));
            Fight.snd(l, c, "slam", 1.7, 0.8);
            Net.cue(l, Net.SHAKE, 0, c, 1, 0, 0, 0, 0);
            Fight.ground(l, c, 40, 1.5);
            Net.cue(l, Net.STOP, p.getId(), c, 0, 0, 0, 6, 0);
            for (int i = 1; i <= 3; i++) {                                                      // the wave runs outward
                double r = i * 2.2;
                Fight.in(i * 2, () -> {
                    for (int j = 0; j < 7; j++) {
                        double a = (j + 0.5 * (r % 2)) / 7.0 * Math.PI * 2;
                        Fight.ground(l, Tech.ground(l, c.add(Math.cos(a) * r, 0, Math.sin(a) * r)), 5, 0.95);
                    }
                    for (LivingEntity q : Tech.foes(p, c, r + 0.8, 2.2)) {
                        double far = q.position().subtract(c).horizontalDistance();
                        if (far < r - 1.5 && r > 2.3) continue;
                        Vec3 d = q.position().subtract(c).multiply(1, 0, 1).normalize();
                        hit(p, q, 8.5F * power(p), d.scale(0.35).add(0, 0.95, 0), 5);
                        spark(p, q, 1.4);
                    }
                });
            }
        });
    }

    private static Entity block(ServerLevel l, BlockState s, Vec3 at, float size) {
        CompoundTag t = new CompoundTag(), m = new CompoundTag();
        t.putString("id", "minecraft:block_display");
        t.put("block_state", NbtUtils.writeBlockState(s));
        t.putInt("teleport_duration", 1);
        m.put("translation", floats(-size / 2, -size / 2, -size / 2));
        m.put("scale", floats(size, size, size));
        m.put("left_rotation", floats(0, 0, 0, 1));
        m.put("right_rotation", floats(0, 0, 0, 1));
        t.put("transformation", m);
        return EntityType.loadEntityRecursive(t, l, e -> {
            e.moveTo(at.x, at.y, at.z, 0, 0);
            return e;
        });
    }

    private static ListTag floats(float... f) {
        ListTag l = new ListTag();
        for (float v : f) l.add(FloatTag.valueOf(v));
        return l;
    }

    /** Stamps a piece of the ground loose and kicks it. */
    private static void boulder(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 22);
        Net.pose(p, "boulder");
        Vec3 f = Tech.flat(p.getYRot()), from = Tech.ground(l, p.position().add(f.scale(1.5)));
        BlockState s = l.getBlockState(BlockPos.containing(from.x, from.y - 0.3, from.z));
        if (s.isAir() || !s.getFluidState().isEmpty()) s = Blocks.STONE.defaultBlockState();
        if (s.is(Blocks.GRASS_BLOCK)) s = Blocks.COARSE_DIRT.defaultBlockState();
        Entity e = block(l, s, from.add(0, -0.4, 0), 1.35F);
        if (e == null) return;
        Fight.in(3, () -> {
            Fight.snd(l, from, "slam", 0.9, 1.3);
            Fight.ground(l, from, 18, 1);
            l.addFreshEntity(e);
        });
        FLYING.add(new Flying(p, e) {
            Vec3 at = from.add(0, -0.4, 0), v = Vec3.ZERO;

            @Override
            boolean tick() {
                if (age < 3) return true;
                if (age < 10) at = from.add(0, -0.4 + 1.6 * Math.sin((age - 2) / 8.0 * Math.PI / 2), 0);
                else {
                    if (age == 10) {
                        v = p.getLookAngle().add(0, 0.05, 0).normalize().scale(1.75);
                        Fight.snd(l, at, "hit_heavy", 1.2, 1.15);
                        sonic(p, at, v, 13);
                        Net.cue(l, Net.SHAKE, 0, at, 0.5, 0, 0, 0, 0);
                    }
                    var wall = l.clip(new ClipContext(at, at.add(v), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                    boolean hit = wall.getType() == HitResult.Type.BLOCK || l.getEntitiesOfClass(LivingEntity.class, new AABB(at, at.add(v)).inflate(0.8), t -> Fight.foe(p, t)).size() > 0;
                    at = hit && wall.getType() == HitResult.Type.BLOCK ? wall.getLocation() : at.add(v);
                    v = v.add(0, -0.035, 0);
                    if (hit || age > 50) {
                        Fight.ground(l, Tech.ground(l, at), 40, 1.5);
                        Net.cue(l, Net.SHAKE, 0, at, 0.8, 0, 0, 0, 0);
                        Fight.snd(l, at, "slam", 1.5, 0.95);
                        for (LivingEntity q : Tech.foes(p, at, 3.2, 3)) {
                            Heaven.hit(p, q, 9.5F * power(p), q.position().subtract(at).multiply(1, 0, 1).normalize().scale(0.6).add(v.multiply(0.5, 0, 0.5)).add(0, 0.5, 0), 6);
                            spark(p, q, 1.8);
                        }
                        return false;
                    }
                }
                shown.moveTo(at.x, at.y, at.z, age * (age < 10 ? 2 : 24), age < 10 ? 0 : age * 17);
                return true;
            }
        });
    }

    /** So fast that the air holds him. */
    private static void air(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        Vec3 d = p.getLookAngle();
        busy(p, st, 4);
        push(p, d.scale(1.75).add(0, d.y > -0.2 ? 0.18 : 0, 0));
        Net.pose(p, "stepf");
        Fight.snd(l, p.position(), "dash", 0.8, 1.5);
        sonic(p, p.position().add(0, 0.7, 0), d, 13);
        if (p.onGround()) Fight.ground(l, p.position(), 10, 0.8);
    }

    /** Up, around him in the air from every side, and down. */
    private static void overwhelm(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        LivingEntity t = target(p, 9, 0.75);
        busy(p, st, t == null ? 14 : 62);
        Net.pose(p, "launch");
        Fight.snd(l, p.position(), "dash", 1, 1);
        if (t == null) return;
        st.guarded = l.getGameTime() + 60;
        Vec3 f = Tech.flat(p.getYRot());
        double base = t.getY(), wide = 1.35 + t.getBbWidth() / 2;
        push(p, t.position().subtract(f.scale(wide)).subtract(p.position()).scale(0.2));
        String[] moves = {"cross", "kick", "hook", "backkick", "jab", "body", "kick", "cross"};
        Fight.in(8, () -> {
            if (!t.isAlive()) return;
            hit(p, t, 3 * power(p), Vec3.ZERO, 60);
            spark(p, t, 1.7);
            Fight.ground(l, t.position(), 24, 1.3);
            Fight.snd(l, t.position(), "hit_heavy", 1.2, 1.1);
            sonic(p, t.getBoundingBox().getCenter(), new Vec3(0, 1, 0.01), 14);
            Net.cue(l, Net.SHAKE, 0, t.position(), 0.6, 0, 0, 0, 0);
        });
        for (int i = 0; i < 46; i++) {
            int n = i;
            Fight.in(9 + i, () -> {                                                             // both of them hang where he wants them
                if (!t.isAlive() || !p.isAlive() || t.level() != p.level()) return;
                double up = base + 4.6 * (1 - Math.pow(1 - Math.min(1, n / 12.0), 3));
                if (n >= 42) up = base + 4.6 * (1 - (n - 41) / 4.0);
                Fight.hold(t, 4, Vec3.ZERO);
                t.teleportTo(t.getX(), Math.max(base, up), t.getZ());
                Vec3 side = new Vec3(-f.z, 0, f.x).scale(n < 6 || n > 38 ? 0 : (n / 4 % 2 == 0 ? 0.9 : -0.9)), to = new Vec3(t.getX(), Math.max(base, up + (n > 38 ? 1.1 : -0.1)), t.getZ()).subtract(f.scale(wide)).add(side);
                push(p, to.subtract(p.position()).scale(0.62));
            });
        }
        for (int i = 0; i < moves.length; i++) {
            int n = i;
            Fight.in(14 + i * 4, () -> {
                if (!t.isAlive()) return;
                Net.pose(p, moves[n]);
                Fight.in(3, () -> {
                    if (!t.isAlive()) return;
                    hit(p, t, 1.7F * power(p), Vec3.ZERO, 30);
                    Vec3 at = t.getBoundingBox().getCenter().add((l.random.nextDouble() - 0.5) * 0.6, (l.random.nextDouble() - 0.5) * 0.8, 0);
                    Net.cue(l, Net.SPARK, t.getId(), at, 1.25, f.x, f.z, 0, 0xFFFFFF);
                    sonic(p, at, f, 9);
                    Net.cue(l, Net.SHAKE, 0, at, 0.34, 0, 0, 0, 0);
                    Fight.snd(l, at, "hit", 1.1, 0.9 + n * 0.05);
                });
            });
        }
        Fight.in(46, () -> Net.pose(p, "slam"));
        Fight.in(55, () -> {
            if (!t.isAlive()) return;
            Vec3 g = Tech.ground(l, t.position());
            t.teleportTo(g.x, g.y, g.z);
            hit(p, t, 13 * power(p), new Vec3(0, 0.5, 0), 12);
            for (LivingEntity q : Tech.foes(p, g, 4, 2)) if (q != t) hit(p, q, 6 * power(p), q.position().subtract(g).normalize().scale(0.8).add(0, 0.6, 0), 6);
            Net.cue(l, Net.FRAME, 0, g, 1.8, 0, 0, 0, 0);
            Net.cue(l, Net.SHAKE, 0, g, 1, 0, 0, 0, 0);
            Net.cue(l, Net.SPARK, t.getId(), g.add(0, 0.6, 0), 3.2, f.x, f.z, 0, 0xFFFFFF);
            Fight.ground(l, g, 60, 1.9);
            Fight.snd(l, g, "slam", 2, 0.7);
            Fight.snd(l, g, "hit_heavy", 1.6, 0.8);
        });
    }

    // ---------------------------------------------------------------- with a tool
    /** Past them, and then they are cut. */
    private static void draw(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 20);
        Net.pose(p, "draw");
        Fight.snd(l, p.position(), "windup", 0.6, 1.5);
        Fight.in(6, () -> {
            Vec3 d = p.getLookAngle().multiply(1, 0.4, 1).normalize(), a = p.position().add(0, 1, 0);
            var wall = l.clip(new ClipContext(a, a.add(d.scale(9)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            double far = Math.max(0, wall.getLocation().distanceTo(a) - 0.6);
            float yaw = p.getYRot();
            Fight.snd(l, a, "dash", 0.9, 1.6);
            Net.cue(l, Net.VANISH, p.getId(), a, 0, 0, 0, 3, 0);
            sonic(p, a, d, 10);
            trail(p, a, d, far + 1);
            for (int i = 0; i < 3; i++) Fight.in(i, () -> push(p, d.scale(far / 3)));
            Fight.in(3, () -> push(p, d.scale(0.12)));
            List<LivingEntity> in = l.getEntitiesOfClass(LivingEntity.class, new AABB(a, a.add(d.scale(far + 1))).inflate(1.7), q -> Fight.foe(p, q) && off(a, d, q.getBoundingBox().getCenter()) < 1.6 + q.getBbWidth() / 2);
            for (LivingEntity q : in) Fight.hold(q, 8, Vec3.ZERO);
            Fight.in(5, () -> {
                for (LivingEntity q : in) {
                    if (!q.isAlive()) continue;
                    line(l, q.getBoundingBox().getCenter(), yaw, 0.35, 5.2, 0.32, 9);
                    hit(p, q, 9.5F * power(p), d.multiply(1, 0, 1).scale(0.5).add(0, 0.25, 0), 9);
                    Net.cue(l, Net.SPARK, q.getId(), q.getBoundingBox().getCenter(), 1.3, 0, 0, 1, 0xFFFFFF);
                }
                Fight.snd(l, p.position(), "slice", 1.2, in.isEmpty() ? 1.3 : 1);
                if (!in.isEmpty()) Net.cue(l, Net.SHAKE, 0, p.position(), 0.5, 0, 0, 0, 0);
            });
        });
    }

    private static double off(Vec3 a, Vec3 d, Vec3 q) {
        Vec3 r = q.subtract(a);
        return r.subtract(d.scale(r.dot(d))).length();
    }

    private static void flurry(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 32);
        Net.pose(p, "flurry");
        double[] roll = {2.7, 0.4, 2.2, 0.9, 3.0, 1.45};
        for (int i = 0; i < 6; i++) {
            int n = i;
            boolean last = i == 5;
            Fight.in(last ? 24 : 4 + i * 4, () -> {
                Vec3 f = Tech.flat(p.getYRot()), at = p.position().add(f.scale(1.3)).add(0, 1.2, 0);
                push(p, f.scale(last ? 0.4 : 0.16).add(0, Math.min(0, p.getDeltaMovement().y), 0));
                Net.cue(l, Net.SLASH, 0, at, roll[n], last ? 3.3 : 2.6, p.getYRot(), last ? 9 : 7, 0xE8EEF6);
                Fight.snd(l, at, "cut", 0.9, 0.95 + n * 0.05);
                for (LivingEntity q : front(p, 4.3, 0.3)) {
                    hit(p, q, (last ? 5.5F : 1.9F) * power(p), last ? f.scale(1.1).add(0, 0.45, 0) : Vec3.ZERO, last ? 8 : 5);
                    line(l, q.getBoundingBox().getCenter(), p.getYRot(), roll[n], last ? 3.6 : 2.2, last ? 0.26 : 0.14, 7);
                    Net.cue(l, Net.SHAKE, 0, at, last ? 0.55 : 0.2, 0, 0, 0, 0);
                }
            });
        }
    }

    /** With the chain on him it does not end. Without it he has to throw it by hand. */
    private static void chain(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        boolean links = p.getInventory().contains(s -> s.is(CursedFlow.CHAIN.get()));
        double reach = links ? 26 : 11;
        ItemStack held = p.getMainHandItem().copyWithCount(1);
        busy(p, st, 26);
        Net.pose(p, "chain");
        Fight.snd(l, p.position(), links ? "links" : "whoosh", 1.1, 1);
        CompoundTag t = new CompoundTag();
        t.putString("id", "minecraft:item_display");
        t.put("item", held.save(l.registryAccess()));
        t.putString("item_display", "fixed");
        t.putInt("teleport_duration", 1);
        Vec3 start = p.getEyePosition().add(0, -0.3, 0).add(p.getLookAngle().scale(0.8));
        Entity e = EntityType.loadEntityRecursive(t, l, q -> {
            q.moveTo(start.x, start.y, start.z, p.getYRot(), 0);
            return q;
        });
        if (e == null) return;
        int out = links ? 9 : 5;
        Fight.in(7, () -> {
            if (!p.isAlive()) return;
            Vec3 a = p.getEyePosition().add(0, -0.3, 0), d = p.getLookAngle();
            var wall = l.clip(new ClipContext(a, a.add(d.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            double far = wall.getLocation().distanceTo(a);
            l.addFreshEntity(e);
            Net.cue(l, Net.CHAIN, p.getId(), a, e.getId(), links ? 1 : 0, 0, out * 2 + 6, 0);
            Fight.snd(l, a, "whoosh_heavy", 1.1, 1.2);
            Set<LivingEntity> done = new HashSet<>();
            FLYING.add(new Flying(p, e) {
                Vec3 at = a;

                @Override
                boolean tick() {
                    boolean back = age >= out;
                    Vec3 hand = p.getEyePosition().add(0, -0.4, 0), was = at;
                    double k = (age + 1.0) / out;
                    at = back ? at.lerp(hand, Math.min(1, 1.0 / Math.max(1, out * 2 - age))) : a.add(d.scale(far * (1 - (1 - k) * (1 - k))));
                    for (LivingEntity q : l.getEntitiesOfClass(LivingEntity.class, new AABB(was, at).inflate(1), q -> Fight.foe(p, q) && !done.contains(q))) {
                        done.add(q);
                        Vec3 home = p.position().add(Tech.flat(p.getYRot()).scale(2.2)).subtract(q.position());
                        double heavy = 1 - q.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * 0.7;
                        Heaven.hit(p, q, 8.5F * power(p), links ? home.scale(0.17 * heavy).add(0, 0.28, 0) : d.scale(0.4).add(0, 0.25, 0), 5);
                        line(l, q.getBoundingBox().getCenter(), p.getYRot(), 0.8, 2.6, 0.18, 8);
                        spark(p, q, 1.4);
                        Net.cue(l, Net.SHAKE, 0, q.position(), 0.4, 0, 0, 0, 0);
                        Fight.snd(l, q.position(), "slice", 1, 1.1);
                    }
                    shown.moveTo(at.x, at.y, at.z, p.getYRot() + age * 46, 0);
                    return age < out * 2;
                }
            });
        });
    }

    private static void plunge(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 32);
        st.guarded = Math.max(st.guarded, l.getGameTime() + 6);
        Net.pose(p, "plunge");
        LivingEntity t = target(p, 12, 0.75);
        Vec3 d = t != null ? t.position().subtract(p.position()).multiply(1, 0, 1) : Tech.flat(p.getYRot()).scale(6);
        Fight.snd(l, p.position(), "dash", 0.9, 1.2);
        Fight.ground(l, p.position(), 14, 1);
        push(p, d.scale(0.075).add(0, 0.86, 0));
        Fight.in(11, () -> push(p, new Vec3(d.x * 0.03, -1.9, d.z * 0.03)));
        boolean[] done = {false};
        for (int i = 12; i < 24; i++) {
            boolean end = i == 23;
            Fight.in(i, () -> {
                if (done[0] || !p.onGround() && !end || !p.isAlive()) return;
                done[0] = true;
                Vec3 c = Tech.ground(l, p.position().add(Tech.flat(p.getYRot()).scale(0.8)));
                Net.pose(p, "planted");
                Fight.ground(l, c, 44, 1.5);
                Fight.snd(l, c, "slam", 1.5, 0.9);
                Fight.snd(l, c, "cleave", 0.8, 1.2);
                Net.cue(l, Net.SHAKE, 0, c, 0.9, 0, 0, 0, 0);
                for (int j = 0; j < 4; j++) line(l, c.add(0, 0.25, 0), p.getYRot() + j * 45, 0, 7.5, 0.22, 9);
                for (LivingEntity q : Tech.foes(p, c, 4.6, 3)) {
                    hit(p, q, 11.5F * power(p), q.position().subtract(c).multiply(1, 0, 1).normalize().scale(0.5).add(0, 0.7, 0), 8);
                    spark(p, q, 1.8);
                }
            });
        }
    }

    /** The next tool he carries, and it is out before anybody saw him put the other one away. */
    private static void next(ServerPlayer p, State st) {
        var inv = p.getInventory();
        int from = inv.selected, n = inv.items.size();
        for (int i = 1; i < n; i++) {
            int j = (from + i) % n;
            if (!tool(inv.items.get(j))) continue;
            ItemStack a = inv.items.get(from);
            inv.items.set(from, inv.items.get(j));
            inv.items.set(j, a);
            busy(p, st, 3);
            Net.pose(p, "swap");
            Fight.snd(p.serverLevel(), p.position(), "swap", 0.9, 1);
            return;
        }
        Tech.no(p, "tools");
    }

    private static void blind(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        LivingEntity t = target(p, 20, 0.9);
        busy(p, st, t == null ? 4 : 20);
        if (t == null) return;
        Vec3 d = t.position().subtract(p.position()).multiply(1, 0, 1).normalize(), from = p.position();
        Vec3 to = t.position().add(d.scale(1.3 + t.getBbWidth() / 2));
        if (!l.noCollision(p, p.getBoundingBox().move(to.subtract(from)))) to = t.position().subtract(d.scale(1.3 + t.getBbWidth() / 2));
        boolean behind = to.subtract(t.position()).dot(d) > 0;
        Vec3 end = to;
        Net.cue(l, Net.VANISH, p.getId(), from, 0, 0, 0, 5, 0);
        Fight.ground(l, from, 12, 0.8);
        sonic(p, from.add(0, 1, 0), d, 10);
        trail(p, from.add(0, 1, 0), d, end.distanceTo(from));
        Fight.snd(l, from, "dash", 0.9, 1.7);
        if (t instanceof net.minecraft.world.entity.Mob m && l.random.nextInt(3) > 0) m.setTarget(null);
        Fight.hold(t, 14, Vec3.ZERO);
        Fight.in(4, () -> {
            if (!t.isAlive()) return;
            float yaw = (float) Math.toDegrees(Math.atan2(behind ? d.x : -d.x, behind ? -d.z : d.z));
            p.teleportTo(l, end.x, end.y, end.z, yaw, 8);
            Net.pose(p, "stab");
        });
        Fight.in(9, () -> {
            if (!t.isAlive()) return;
            Vec3 f = Tech.flat(p.getYRot());
            hit(p, t, 14.5F * power(p), f.scale(0.9).add(0, 0.3, 0), 11);
            line(l, t.getBoundingBox().getCenter(), p.getYRot() + 90, 0.12, 4.6, 0.3, 10);
            Net.cue(l, Net.SPARK, t.getId(), t.getBoundingBox().getCenter(), 2.2, f.x, f.z, 1, 0xFFFFFF);
            Net.cue(l, Net.STOP, p.getId(), t.position(), 0, 0, 0, 8, 0);
            Net.cue(l, Net.SHAKE, 0, t.position(), 0.6, 0, 0, 0, 0);
            Fight.snd(l, t.position(), "cleave", 1, 1.2);
        });
    }

    /** For two seconds he is nowhere. Then he stands there again, and it all happens at once. */
    private static void carnage(ServerPlayer p, State st) {
        ServerLevel l = p.serverLevel();
        busy(p, st, 74);
        st.guarded = l.getGameTime() + 66;
        Net.pose(p, "draw");
        Fight.snd(l, p.position(), "still", 1.2, 1.4);
        Vec3 c = p.position();
        Fight.in(6, () -> {
            Net.cue(l, Net.VANISH, p.getId(), c, 0, 0, 0, 40, 0);
            Fight.ground(l, c, 26, 1.3);
            Fight.snd(l, c, "dash", 1.2, 1.3);
            sonic(p, c.add(0, 1, 0), p.getLookAngle(), 14);
        });
        for (LivingEntity q : Tech.foes(p, c, 14, 7)) Fight.hold(q, 8, Vec3.ZERO);
        for (int i = 0; i < 18; i++) Fight.in(8 + i * 2, () -> {
            List<LivingEntity> in = Tech.foes(p, c, 14, 7);
            push(p, new Vec3(0, Math.min(0, p.getDeltaMovement().y), 0));
            if (in.isEmpty()) return;
            for (LivingEntity q : in) Fight.hold(q, 24, Vec3.ZERO);
            LivingEntity q = in.get(l.random.nextInt(in.size()));
            Vec3 at = q.getBoundingBox().getCenter().add((l.random.nextDouble() - 0.5) * q.getBbWidth(), (l.random.nextDouble() - 0.5) * q.getBbHeight() * 0.6, 0);
            float yaw = l.random.nextFloat() * 360;
            line(l, at, yaw, (l.random.nextDouble() - 0.5) * 2.4, 5.5 + l.random.nextDouble() * 4, 0.16, 12);
            hit(p, q, 2.6F * power(p), Vec3.ZERO, 24);
            Net.cue(l, Net.SPARK, q.getId(), at, 0.9, 0, 0, 0, 0xFFFFFF);
            Net.cue(l, Net.SHAKE, 0, at, 0.24, 0, 0, 0, 0);
            Fight.ground(l, Tech.ground(l, at), 5, 0.8);
            Fight.snd(l, at, "slice", 0.8, 1 + l.random.nextFloat() * 0.4);
        });
        Fight.in(46, () -> {
            Net.pose(p, "sheathe");
            Fight.snd(l, c, "silence", 0.9, 1.4);
            for (LivingEntity q : Tech.foes(p, c, 14, 7)) Fight.hold(q, 18, Vec3.ZERO);
        });
        Fight.in(60, () -> {
            List<LivingEntity> in = Tech.foes(p, c, 14, 7);
            Net.cue(l, Net.FRAME, 0, c, 2, 0, 0, 0, 0);
            Net.cue(l, Net.SHAKE, 0, c, 1, 0, 0, 0, 0);
            Fight.snd(l, c, "last", 1.4, 1.1);
            for (LivingEntity q : in) {
                Vec3 at = q.getBoundingBox().getCenter();
                line(l, at, p.getYRot(), 0.5, 8, 0.42, 12);
                line(l, at, p.getYRot(), 2.4, 8, 0.42, 12);
                hit(p, q, 13 * power(p), q.position().subtract(c).multiply(1, 0, 1).normalize().scale(0.6).add(0, 0.5, 0), 10);
                spark(p, q, 2.2);
            }
        });
    }

    // ---------------------------------------------------------------- time
    static void tick() {
        for (Flying f : List.copyOf(FLYING)) {
            boolean on = f.p.level() == f.shown.level() && !f.p.hasDisconnected() && f.tick();
            f.age++;
            if (on) continue;
            FLYING.remove(f);
            f.shown.discard();
        }
        WOUNDS.keySet().removeIf(t -> !t.isAlive() || t.isRemoved() || !wounded(t));
    }

    static void clear() {
        FLYING.forEach(f -> f.shown.discard());
        FLYING.clear();
        WOUNDS.clear();
    }
}
