package com.messickmedia.drownedmoon;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Drowned Moon: three heavy moves and a finisher. Every move is wind-up, impact, hit-stop, consequence. */
public final class Power {
    public static final int[] COOLDOWN = {30, 90, 70, 700};
    /** Finisher clock, in ticks. The client plays the same numbers. */
    public static final int BURST = 46, RISE = 74, TOLL = 112, STORM = 126, HUSH = 200, LAST = 216, FALL = 230, FADE = 250, END = 276;
    private static final double REACH = 26;
    private static final boolean FILM = Boolean.getBoolean("drownedmoon.film");

    private static final class Task {
        int left;
        final Runnable run;

        Task(int left, Runnable run) {
            this.left = left;
            this.run = run;
        }
    }

    private static final class Hold {
        int left;
        Vec3 release;
        boolean floating;
    }

    private static final class Domain {
        ServerPlayer caster;
        ServerLevel level;
        Vec3 centre;
        float yaw;
        int t;
        final List<LivingEntity> caught = new ArrayList<>();
    }

    private static final List<Task> TASKS = new ArrayList<>();
    private static final Map<LivingEntity, Hold> HELD = new HashMap<>();
    private static final Map<UUID, long[]> READY = new HashMap<>();
    private static final Map<UUID, Domain> DOMAINS = new HashMap<>();
    private static final Set<UUID> SAFE = new HashSet<>();

    private static void in(int ticks, Runnable r) {
        TASKS.add(new Task(ticks, r));
    }

    public static boolean busy(ServerPlayer p) {
        return DOMAINS.containsKey(p.getUUID());
    }

    static void cast(ServerPlayer p, int slot) {
        if (slot < 0 || slot > 3 || !p.isAlive() || p.isSpectator() || busy(p)) return;
        long now = p.level().getGameTime();
        long[] ready = READY.computeIfAbsent(p.getUUID(), k -> new long[4]);
        if (ready[slot] > now) return;
        ready[slot] = now + (p.isCreative() ? 20 : COOLDOWN[slot]);
        PacketDistributor.sendToPlayer(p, new Net.Cue(Net.COOLDOWN, p.getId(), 0, 0, 0, (float) (ready[slot] - now), 0, 0, slot));
        switch (slot) {
            case 0 -> crescent(p);
            case 1 -> tidebreaker(p);
            case 2 -> undertow(p);
            default -> finisher(p);
        }
    }

    // ------------------------------------------------------------------ helpers

    private static void snd(ServerLevel l, Vec3 at, String name, double vol, double pitch) {
        l.playSound(null, at.x, at.y, at.z, DrownedMoon.sound(name), SoundSource.PLAYERS, (float) vol, (float) pitch);
        if (FILM) System.out.println("FILMSND " + System.nanoTime() + " " + name + " " + vol + " " + pitch);
    }

    private static boolean foe(ServerPlayer p, LivingEntity t) {
        if (t == p || !t.isAlive() || t instanceof AbstractVillager || t instanceof TamableAnimal a && a.isTame()) return false;
        return !(t instanceof Player q) || !q.isCreative() && !q.isSpectator() && p.canHarmPlayer(q);
    }

    private static List<LivingEntity> foes(ServerPlayer p, Vec3 c, double r) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r, Math.min(r, 5), r), t -> foe(p, t) && t.position().distanceTo(c) < r + 1);
    }

    private static void hit(ServerPlayer p, LivingEntity t, float damage) {
        t.invulnerableTime = 0;
        t.hurt(p.damageSources().playerAttack(p), damage);
        t.invulnerableTime = 0;
    }

    /** Hit-stop: freeze in place, then fly. */
    private static void hold(LivingEntity t, int ticks, Vec3 release, boolean floating) {
        Hold h = HELD.computeIfAbsent(t, k -> new Hold());
        h.left = ticks;
        h.release = release;
        h.floating = floating;
    }

    private static Vec3 flat(float yaw) {
        return Vec3.directionFromRotation(0, yaw);
    }

    private static Vec3 ground(ServerLevel l, Vec3 at) {
        Vec3 top = at.add(0, 3, 0);
        return l.clip(new ClipContext(top, top.add(0, -10, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getLocation();
    }

    private static void slash(ServerLevel l, Vec3 at, double angle, double len, double width, int life) {
        Net.send(l, Net.SLASH, 0, at, angle, len, width, life);
    }

    private static void dirt(ServerLevel l, Vec3 at, int cubes, double power) {
        Net.send(l, Net.BURST, 0, at, power, 0, 0, cubes);
        var state = l.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
        if (!state.isAir()) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y + 0.2, at.z, cubes * 2, 0.6, 0.2, 0.6, 0.25);
        l.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.15, at.z, cubes / 9, 0.7, 0.1, 0.7, 0.06);
    }

    private static void shake(ServerLevel l, Vec3 at, double trauma) {
        Net.send(l, Net.SHAKE, 0, at, trauma, 0, 0, 0);
    }

    private static void pose(ServerPlayer p, int pose) {
        Net.send(p.serverLevel(), Net.POSE, p.getId(), p.position(), 0, 0, 0, pose);
    }

    // ------------------------------------------------------------------ the three moves

    /** Two crossing cuts. Everything hit hangs for a beat before it is thrown. */
    private static void crescent(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        pose(p, 1);
        snd(l, p.position(), "windup", 0.7, 1.2);
        in(6, () -> {
            Vec3 f = flat(p.getYRot());
            Vec3 at = p.position().add(f.scale(3.2)).add(0, 1.15, 0);
            slash(l, at, 0.92, 8.5, 0.62, 12);
            snd(l, at, "cut", 1.2, 1.0);
            List<LivingEntity> hits = new ArrayList<>();
            for (LivingEntity t : foes(p, p.position().add(f.scale(2.6)), 3.6)) {
                hits.add(t);
                hold(t, 9, f.scale(1.15).add(0, 0.62, 0), true);
            }
            shake(l, at, hits.isEmpty() ? 0.25 : 0.42);
            in(3, () -> {
                slash(l, at, -0.80, 9.5, 0.78, 14);
                snd(l, at, "heavy", 1.2, 1.1);
                shake(l, at, hits.isEmpty() ? 0.3 : 0.62);
                dirt(l, ground(l, at), hits.isEmpty() ? 10 : 26, 0.8);
                Net.send(l, Net.RING, 0, ground(l, at).add(0, 0.12, 0), 5, 0, 0, 9);
                if (!hits.isEmpty()) Net.send(l, Net.FRAME, 0, at, 1.4, 0, 0, 0);
            });
            in(9, () -> hits.forEach(t -> {
                hit(p, t, 10);
                dirt(l, t.position(), 12, 0.7);
            }));
        });
    }

    /** One slow overhead cut that splits the ground open ahead. */
    private static void tidebreaker(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        pose(p, 2);
        snd(l, p.position(), "windup", 1.0, 0.7);
        in(13, () -> {
            Vec3 f = flat(p.getYRot()), from = p.position();
            snd(l, from, "heavy", 1.6, 0.8);
            snd(l, from, "slam", 1.0, 1.2);
            shake(l, from, 0.95);
            Net.send(l, Net.FRAME, 0, from, 2.2, 0, 0, 1);
            Net.send(l, Net.RING, 0, from.add(f.scale(2)).add(0, 0.12, 0), 8, 0, 0, 11);
            slash(l, from.add(f.scale(3.5)).add(0, 2.4, 0), Math.PI / 2 - 0.06, 13, 1.5, 16);
            Set<LivingEntity> done = new HashSet<>();
            for (int i = 1; i <= 9; i++) {
                double d = i * 2.1;
                in(1 + i, () -> {
                    Vec3 at = ground(l, from.add(f.scale(d)));
                    if (Math.abs(at.y - from.y) > 5) return;
                    dirt(l, at, 20, 1.15);
                    slash(l, at.add(0, 1.6, 0), Math.PI / 2 + (l.random.nextDouble() - 0.5) * 0.5, 7, 0.5, 9);
                    shake(l, at, 0.34);
                    if ((int) (d / 2.1) % 3 == 0) snd(l, at, "slam", 0.7, 1.4);
                    for (LivingEntity t : foes(p, at, 2.2)) {
                        if (!done.add(t)) continue;
                        hold(t, 5, new Vec3(f.x * 0.35, 1.05, f.z * 0.35), false);
                        in(5, () -> hit(p, t, 14));
                    }
                });
            }
        });
    }

    /** Pass straight through them. Nothing happens until the blade is put away. */
    private static void undertow(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        pose(p, 3);
        snd(l, p.position(), "windup", 0.6, 1.6);
        in(4, () -> {
            Vec3 f = flat(p.getYRot()), from = p.position();
            Vec3 end = from;
            for (double d = 0.5; d <= 11; d += 0.5) {
                Vec3 q = from.add(f.scale(d));
                Vec3 g = ground(l, q);
                if (Math.abs(g.y - end.y) > 1.3 || !l.noCollision(p, p.getBoundingBox().move(g.subtract(p.position()).add(0, 0.05, 0)))) break;
                end = g.add(0, 0.02, 0);
            }
            Vec3 to = end;
            List<LivingEntity> hits = p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(2.2, 2, 2.2), t -> foe(p, t));
            p.teleportTo(l, to.x, to.y, to.z, p.getYRot() + 180, 4); // skids round to face them
            snd(l, to, "dash", 1.2, 1.0);
            shake(l, to, 0.4);
            slash(l, from.add(to).scale(0.5).add(0, 1.1, 0), 0.03, from.distanceTo(to) + 3, 0.34, 9);
            dirt(l, from, 14, 0.8);
            for (LivingEntity t : hits) hold(t, 17, new Vec3(0, 0.5, 0), true);
            in(11, () -> pose(p, 4));
            in(14, () -> {
                snd(l, to, "sheathe", 1.0, 1.0);
                for (LivingEntity t : hits) {
                    Vec3 c = t.getBoundingBox().getCenter();
                    for (int i = 0; i < 4; i++) {
                        double a = i * 0.8 + l.random.nextDouble();
                        in(1 + i, () -> slash(l, c, a, 4.6, 0.34, 8));
                    }
                }
                if (!hits.isEmpty()) in(3, () -> {
                    snd(l, to, "heavy", 1.3, 1.25);
                    shake(l, to, 0.7);
                    Net.send(l, Net.FRAME, 0, to, 1.4, 0, 0, 0);
                    for (LivingEntity t : hits) {
                        hit(p, t, 13);
                        dirt(l, t.position(), 14, 0.9);
                    }
                });
            });
        });
    }

    // ------------------------------------------------------------------ the finisher

    private static void finisher(ServerPlayer p) {
        Domain d = new Domain();
        d.caster = p;
        d.level = p.serverLevel();
        d.centre = ground(d.level, p.position());
        d.yaw = p.getYRot();
        DOMAINS.put(p.getUUID(), d);
        SAFE.add(p.getUUID());
        Net.send(d.level, Net.DOMAIN, p.getId(), d.centre, d.yaw, 0, 0, 0);
        snd(d.level, d.centre, "still", 1.4, 1.0);
        for (LivingEntity t : foes(p, d.centre, REACH)) hold(t, BURST + 6, Vec3.ZERO, false);
    }

    /** @return false when it is over */
    private static boolean tick(Domain d) {
        ServerPlayer p = d.caster;
        ServerLevel l = d.level;
        int t = ++d.t;
        if (!p.isAlive() || p.hasDisconnected() || p.level() != l || t >= END) {
            SAFE.remove(p.getUUID());
            if (t < END) Net.send(l, Net.DOMAIN, p.getId(), d.centre, d.yaw, 0, 0, -1);
            return false;
        }
        Vec3 f = flat(d.yaw), gate = d.centre.add(f.scale(18));
        if (t < TOLL - 6) {
            p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
        }
        if (t == 16) snd(l, d.centre, "orb", 1.2, 1.0);
        if (t == BURST) {
            snd(l, d.centre, "ring", 2.0, 1.0);
            shake(l, d.centre, 1.0);
            dirt(l, d.centre.add(f.scale(1.5)), 40, 1.5);
            d.caught.addAll(foes(p, d.centre, REACH));
        }
        if (t == BURST + 14) snd(l, d.centre, "drone", 1.1, 1.0);
        if (t == RISE) snd(l, gate, "rise", 2.0, 1.0);
        if (t == TOLL) {
            snd(l, gate, "bell", 2.4, 1.0);
            shake(l, d.centre, 0.55);
        }
        if (t > BURST && t < FALL) {
            for (LivingEntity e : d.caught) {
                if (!e.isAlive()) continue;
                boolean lifted = t > TOLL + 4 && t < FALL;
                double want = lifted ? d.centre.y + 1.1 + 0.5 * Math.sin(t * 0.13 + e.getId()) : e.getY();
                hold(e, 3, new Vec3(0, lifted ? Math.max(-0.2, Math.min(0.3, (want - e.getY()) * 0.3)) : 0, 0), true);
            }
        }
        if (t >= STORM && t < HUSH) {
            double k = (t - STORM) / (double) (HUSH - STORM); // it accelerates
            int count = 1 + (int) (k * 3.2);
            for (int i = 0; i < count; i++) {
                LivingEntity e = d.caught.isEmpty() ? null : d.caught.get(l.random.nextInt(d.caught.size()));
                Vec3 at = e != null && e.isAlive() && l.random.nextInt(5) > 0 ? e.getBoundingBox().getCenter()
                        : d.centre.add(f.scale(5 + l.random.nextDouble() * 13)).add(f.yRot(1.57F).scale((l.random.nextDouble() - 0.5) * 20)).add(0, 1 + l.random.nextDouble() * 6, 0);
                boolean big = l.random.nextInt(7) == 0;
                slash(l, at, l.random.nextDouble() * Math.PI, big ? 26 : 7 + l.random.nextDouble() * 9, big ? 1.0 : 0.22 + l.random.nextDouble() * 0.4, big ? 11 : 7);
                if (big) {
                    shake(l, d.centre, 0.34);
                    dirt(l, at.with(net.minecraft.core.Direction.Axis.Y, d.centre.y), 16, 1.2);
                }
            }
            if (t % 4 == 0) snd(l, d.centre.add(f.scale(6)), "storm", 0.8 + k * 0.5, 0.85 + l.random.nextDouble() * 0.4);
            if (t % 8 == 0) {
                shake(l, d.centre, 0.2 + 0.15 * k);
                for (LivingEntity e : d.caught) if (e.isAlive() && e.getHealth() > 5) hit(p, e, 4);
            }
        }
        if (t == HUSH) snd(l, d.centre, "silence", 1.2, 1.0);
        if (t == HUSH + 2) pose(p, 5);
        if (t == LAST) {
            slash(l, d.centre.add(f.scale(9)).add(0, 2.2, 0), 0.05, 120, 2.6, 26);
            snd(l, d.centre, "last", 2.2, 1.0);
            Net.send(l, Net.FRAME, 0, d.centre, 3.0, 0, 0, 1);
        }
        if (t == FALL) {
            snd(l, d.centre, "slam", 2.0, 0.8);
            shake(l, d.centre, 1.0);
            for (LivingEntity e : d.caught) {
                if (!e.isAlive()) continue;
                HELD.remove(e);
                Vec3 c = e.getBoundingBox().getCenter();
                slash(l, c, 0.05, 7, 0.7, 10);
                hit(p, e, 60);
                e.setDeltaMovement(f.x * 0.5, 0.45, f.z * 0.5);
                e.hurtMarked = true;
                dirt(l, new Vec3(c.x, d.centre.y, c.z), 22, 1.2);
            }
        }
        return true;
    }

    @SubscribeEvent
    public void onTick(ServerTickEvent.Post e) {
        for (Task t : List.copyOf(TASKS)) {
            if (--t.left > 0) continue;
            TASKS.remove(t);
            t.run.run();
        }
        DOMAINS.values().removeIf(d -> !tick(d));
        HELD.entrySet().removeIf(q -> {
            LivingEntity t = q.getKey();
            Hold h = q.getValue();
            if (!t.isAlive() || t.isRemoved()) return true;
            boolean done = --h.left <= 0;
            boolean inDomain = h.floating && h.release.x == 0 && h.release.z == 0 && DOMAINS.values().stream().anyMatch(d -> d.caught.contains(t));
            t.setDeltaMovement(done || inDomain ? h.release : new Vec3(0, h.floating ? 0.04 : 0, 0));
            t.fallDistance = 0;
            t.hurtMarked = true;
            if (t instanceof Mob m) m.getNavigation().stop();
            return done;
        });
    }

    @SubscribeEvent
    public void onDamage(LivingIncomingDamageEvent e) {
        if (SAFE.contains(e.getEntity().getUUID())) e.setCanceled(true);
        else if (e.getSource().getEntity() instanceof LivingEntity a && HELD.containsKey(a)) e.setCanceled(true); // frozen things cannot hit back
    }

    @SubscribeEvent
    public void onStop(ServerStoppedEvent e) {
        TASKS.clear();
        HELD.clear();
        DOMAINS.clear();
        READY.clear();
        SAFE.clear();
    }
}
