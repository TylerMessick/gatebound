package com.messickmedia.gatebound;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import com.messickmedia.gatebound.entity.Bolt;
import com.messickmedia.gatebound.entity.GateMonster;

/** Mana, cooldowns and the two skills of every class. All of it runs on the server. */
public final class Skills {
    private Skills() {}

    private static final class State {
        float mana = 100;
        final long[] ready = new long[2];
        long bulwark, hidden;
        boolean ambush;
    }

    private record Corpse(Vec3 pos, long time) {}

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<ServerLevel, List<Corpse>> CORPSES = new HashMap<>();

    private static State state(ServerPlayer p) {
        return STATES.computeIfAbsent(p.getUUID(), k -> {
            State s = new State();
            s.mana = Progress.of(p).maxMana();
            return s;
        });
    }

    static void clear() {
        STATES.clear();
        CORPSES.clear();
    }

    static void refill(ServerPlayer p) {
        State s = state(p);
        s.mana = Progress.of(p).maxMana();
        s.ready[0] = s.ready[1] = 0;
        send(p);
    }

    /** @return false when already full */
    static boolean restore(ServerPlayer p, int amount) {
        int max = Progress.of(p).maxMana();
        if (!Progress.of(p).awakened() || state(p).mana >= max) return false;
        state(p).mana = Math.min(max, state(p).mana + amount);
        send(p);
        return true;
    }

    /** Called every ten ticks. */
    static void regen(ServerPlayer p) {
        if (!Progress.of(p).awakened()) return;
        float per = 2.5F * (Reg.wears(p, Reg.PENDANT.get()) ? 2 : 1);
        state(p).mana = Math.min(Progress.of(p).maxMana(), state(p).mana + per);
        send(p);
    }

    private static void send(ServerPlayer p) {
        State s = state(p);
        long now = p.level().getGameTime();
        PacketDistributor.sendToPlayer(p, new Net.Mana((int) s.mana, (int) Math.max(0, s.ready[0] - now), (int) Math.max(0, s.ready[1] - now)));
    }

    public static boolean hidden(LivingEntity e) {
        State s = STATES.get(e.getUUID());
        return s != null && s.hidden > e.level().getGameTime();
    }

    static float damageTaken(ServerPlayer p, float amount) {
        return state(p).bulwark > p.level().getGameTime() ? amount * 0.35F : amount;
    }

    /** The first hit out of Vanish lands for 2.5 times the damage. */
    static float ambush(ServerPlayer p, float amount) {
        State s = state(p);
        if (!s.ambush) return amount;
        s.ambush = false;
        s.hidden = 0;
        p.removeEffect(MobEffects.INVISIBILITY);
        return amount * 2.5F;
    }

    public static void corpse(GateMonster m) {
        if (m.level() instanceof ServerLevel l) CORPSES.computeIfAbsent(l, k -> new ArrayList<>()).add(new Corpse(m.position(), l.getGameTime()));
    }

    // ------------------------------------------------------------------ helpers

    private static void sound(ServerPlayer p, String name, float volume, float pitch) {
        p.serverLevel().playSound(null, p.blockPosition(), Reg.sound(name), SoundSource.PLAYERS, volume, pitch);
    }

    public static ParticleOptions dust(int color, float size) {
        return new DustParticleOptions(new Vector3f((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F), size);
    }

    static void ring(ServerLevel l, Vec3 c, double r, int n, ParticleOptions what) {
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            l.sendParticles(what, c.x + Math.cos(a) * r, c.y + 0.15, c.z + Math.sin(a) * r, 1, 0, 0.02, 0, 0);
        }
    }

    private static boolean foe(ServerPlayer p, LivingEntity t) {
        return t != p && t.isAlive() && !(t instanceof Player) && !(t instanceof GateMonster g && g.isAlly()) && (t instanceof Enemy || t instanceof Mob m && m.getTarget() == p);
    }

    private static List<LivingEntity> foes(ServerPlayer p, Vec3 c, double r) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r, 3.5, r),
                t -> foe(p, t) && t.position().subtract(c).multiply(1, 0, 1).length() <= r + t.getBbWidth() / 2);
    }

    private static void magic(ServerPlayer p, LivingEntity t, float damage) {
        t.invulnerableTime = 0;
        t.hurt(p.damageSources().indirectMagic(p, p), damage);
    }

    private static void melee(ServerPlayer p, LivingEntity t, float damage, double knock) {
        t.invulnerableTime = 0;
        if (t.hurt(p.damageSources().playerAttack(p), damage)) {
            Vec3 d = p.position().subtract(t.position());
            t.knockback(knock, d.x, d.z);
            p.serverLevel().sendParticles(ParticleTypes.CRIT, t.getX(), t.getY(0.6), t.getZ(), 12, 0.3, 0.3, 0.3, 0.3);
            p.serverLevel().playSound(null, t.blockPosition(), Reg.sound("hit"), SoundSource.PLAYERS, 0.9F, 1.0F);
        }
    }

    /** The ground under what the player is looking at, or under the nearest foe near that line. */
    private static Vec3 aim(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        LivingEntity best = null;
        double score = 0.93;
        for (LivingEntity t : foes(p, p.position(), range)) {
            double dot = t.getBoundingBox().getCenter().subtract(eye).normalize().dot(look);
            if (dot > score && p.hasLineOfSight(t)) {
                score = dot;
                best = t;
            }
        }
        if (best != null) return best.position();
        Vec3 hit = p.level().clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        return ground(p.serverLevel(), hit.subtract(look.scale(0.3)));
    }

    private static Vec3 ground(ServerLevel l, Vec3 at) {
        Vec3 from = at.add(0, 0.5, 0);
        return l.clip(new ClipContext(from, from.add(0, -24, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()))
                .getLocation();
    }

    private static Bolt bolt(ServerPlayer p, int color, float scale, float damage, int kind, double speed, float spread) {
        Bolt b = new Bolt(p.serverLevel(), p, color, scale, damage, kind);
        Vec3 look = p.getLookAngle();
        Vec3 from = p.getEyePosition().add(look.scale(0.7)).add(0, -0.25, 0);
        b.setPos(from.x, from.y, from.z);
        Vec3 dir = look.add((p.getRandom().nextFloat() - 0.5) * spread, (p.getRandom().nextFloat() - 0.5) * spread * 0.4, (p.getRandom().nextFloat() - 0.5) * spread);
        b.launch(dir.normalize().scale(speed));
        p.serverLevel().addFreshEntity(b);
        return b;
    }

    /** A shard that bursts out of the ground and sinks again. */
    private static void spike(ServerLevel l, Vec3 at, int color, float scale) {
        Bolt b = new Bolt(l, null, color, scale, 0, Bolt.SPIKE);
        b.setPos(at.x, at.y, at.z);
        b.setXRot(-75 - l.random.nextInt(16));
        b.setYRot(l.random.nextInt(360));
        l.addFreshEntity(b);
    }

    static void basicShot(ServerPlayer p, HunterClass weapon) {
        if (!Progress.of(p).awakened()) return;
        Animations.point(p);
        Scheduler.in(4, () -> {
            if (!p.isAlive()) return;
            bolt(p, weapon.color, 0.55F, weapon == HunterClass.RANGER ? 6 : 5, Bolt.PLAIN, weapon == HunterClass.RANGER ? 2.4 : 1.5, 0);
            sound(p, weapon == HunterClass.RANGER ? "swing" : "cast", 0.6F, 1.3F);
        });
    }

    // ------------------------------------------------------------------ casting

    public static void cast(ServerPlayer p, int slot) {
        Hunter h = Progress.of(p);
        if (!h.awakened() || slot < 0 || slot > 1 || !p.isAlive() || p.isSpectator()) return;
        State s = state(p);
        long now = p.level().getGameTime();
        HunterClass c = h.typeValue();
        HunterClass.Skill skill = c.skills[slot];
        if (s.ready[slot] > now) return;
        if (s.mana < skill.mana()) {
            Net.notice(p, Net.INFO, skill.name(), "Not enough mana.");
            return;
        }
        if (!run(p, c, slot)) return;
        s.mana -= p.isCreative() ? 0 : skill.mana();
        s.ready[slot] = now + skill.cooldown();
        send(p);
    }

    private static boolean run(ServerPlayer p, HunterClass c, int slot) {
        ServerLevel l = p.serverLevel();
        int col = c.color;
        switch (c) {
            case FIGHTER -> {
                if (slot == 0) {
                    Animations.cleave(p);
                    Scheduler.in(7, () -> {
                        sound(p, "swing", 1.2F, 0.7F);
                        foes(p, p.position(), 4.2).forEach(t -> melee(p, t, 9, 1.0));
                        for (int i = -3; i <= 3; i++) {
                            Vec3 d = Vec3.directionFromRotation(0, p.getYRot() + i * 26).scale(3);
                            l.sendParticles(ParticleTypes.SWEEP_ATTACK, p.getX() + d.x, p.getY() + 1, p.getZ() + d.z, 1, 0, 0, 0, 0);
                        }
                        ring(l, p.position(), 4, 40, dust(col, 1.3F));
                    });
                } else {
                    Animations.heavy(p);
                    List<LivingEntity> struck = new ArrayList<>();
                    for (int t = 3; t <= 12; t++) {
                        Scheduler.in(t, () -> {
                            Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
                            p.setDeltaMovement(f.x * 1.05, p.getDeltaMovement().y, f.z * 1.05);
                            p.hurtMarked = true;
                            foes(p, p.position(), 2).stream().filter(e -> !struck.contains(e)).toList().forEach(e -> {
                                struck.add(e);
                                melee(p, e, 11, 1.3);
                            });
                            l.sendParticles(dust(col, 1.5F), p.getX(), p.getY() + 1, p.getZ(), 6, 0.3, 0.5, 0.3, 0);
                        });
                    }
                    sound(p, "dodge", 1.2F, 0.7F);
                }
            }
            case TANK -> {
                if (slot == 0) {
                    Animations.raise(p);
                    state(p).bulwark = p.level().getGameTime() + 140;
                    sound(p, "roar", 1.0F, 1.5F);
                    foes(p, p.position(), 14).forEach(t -> {
                        if (t instanceof Mob m) m.setTarget(p);
                    });
                    for (int t = 0; t < 140; t += 7) {
                        Scheduler.in(t + 1, () -> ring(l, p.position().add(0, 0.9, 0), 1.2, 18, dust(col, 1.1F)));
                    }
                } else {
                    Animations.raise(p);
                    Scheduler.in(11, () -> {
                        sound(p, "slam", 1.4F, 1.0F);
                        Net.shake(l, p.position(), 14);
                        foes(p, p.position(), 5.5).forEach(t -> {
                            melee(p, t, 8, 0.6);
                            t.setDeltaMovement(t.getDeltaMovement().add(0, 0.5, 0));
                            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
                        });
                        for (int i = 0; i < 14; i++) {
                            double a = Math.PI * 2 * i / 14, r = i % 2 == 0 ? 4.4 : 2.4;
                            spike(l, ground(l, p.position().add(Math.cos(a) * r, 1, Math.sin(a) * r)), 0x8C97B0, 1.0F);
                        }
                    });
                }
            }
            case ASSASSIN -> {
                if (slot == 0) {
                    Combat.fangStrike(p);
                } else {
                    State s = state(p);
                    s.hidden = p.level().getGameTime() + 100;
                    s.ambush = true;
                    p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 100, 0, false, false));
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 1, false, false));
                    foes(p, p.position(), 32).forEach(t -> {
                        if (t instanceof Mob m && m.getTarget() == p) m.setTarget(null);
                    });
                    l.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 1, p.getZ(), 30, 0.3, 0.6, 0.3, 0.05);
                    sound(p, "dodge", 1.0F, 0.6F);
                    Scheduler.in(101, () -> state(p).ambush = false);
                }
            }
            case RANGER -> {
                if (slot == 0) {
                    Animations.point(p);
                    Scheduler.in(5, () -> {
                        bolt(p, col, 1.0F, 12, Bolt.PIERCE, 3.0, 0);
                        sound(p, "swing", 1.0F, 1.5F);
                    });
                } else {
                    Vec3 at = aim(p, 26);
                    Animations.raise(p);
                    sound(p, "swing", 1.2F, 0.9F);
                    for (int i = 0; i < 26; i++) {
                        Scheduler.in(10 + i * 2, () -> {
                            double a = l.random.nextDouble() * Math.PI * 2, r = Math.sqrt(l.random.nextDouble()) * 4;
                            Bolt b = new Bolt(l, p, col, 0.6F, 4, Bolt.PLAIN);
                            double top = l.clip(new ClipContext(at.add(0, 1, 0), at.add(0, 11, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation().y - 0.6;
                            b.setPos(at.x + Math.cos(a) * r, top, at.z + Math.sin(a) * r);
                            b.launch(new Vec3(0, -1.3, 0));
                            l.addFreshEntity(b);
                        });
                    }
                    for (int t = 1; t < 60; t += 6) Scheduler.in(t, () -> ring(l, at, 4, 36, dust(col, 1.1F)));
                }
            }
            case MAGE -> {
                if (slot == 0) {
                    Animations.point(p);
                    for (int i = 0; i < 5; i++) {
                        Scheduler.in(5 + i * 3, () -> {
                            bolt(p, col, 0.75F, 5, Bolt.PLAIN, 1.7, 0.12F);
                            sound(p, "cast", 0.7F, 1.1F);
                        });
                    }
                } else {
                    Animations.raise(p);
                    Scheduler.in(9, () -> {
                        sound(p, "frost", 1.3F, 1.0F);
                        foes(p, p.position(), 7).forEach(t -> {
                            magic(p, t, 8);
                            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 90, 5));
                            t.setTicksFrozen(200);
                        });
                        for (int i = 0; i < 26; i++) {
                            double a = i * 2.4, r = 1.6 + i * 0.21;
                            spike(l, ground(l, p.position().add(Math.cos(a) * r, 1, Math.sin(a) * r)), 0xA8E8FF, 0.9F + (i % 3) * 0.3F);
                        }
                        l.sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 0.6, p.getZ(), 90, 3.2, 0.4, 3.2, 0.03);
                    });
                }
            }
            case HEALER -> {
                float power = 1 + 0.08F * Progress.of(p).stats[Hunter.INT];
                Consumer<Float> heal = amount -> {
                    for (LivingEntity t : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8), t -> t instanceof Player || t instanceof GateMonster g && g.isAlly())) {
                        t.heal(amount * power);
                        l.sendParticles(ParticleTypes.HAPPY_VILLAGER, t.getX(), t.getY(0.6), t.getZ(), 8, 0.4, 0.6, 0.4, 0);
                    }
                };
                Animations.raise(p);
                sound(p, "heal", 1.0F, 1.0F);
                if (slot == 0) {
                    Scheduler.in(9, () -> {
                        heal.accept(8F);
                        p.removeEffect(MobEffects.POISON);
                        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                        for (int k = 1; k < 5; k++) ring(l, p.position().add(0, k * 0.4, 0), 1.6 - k * 0.2, 22, dust(col, 1.2F));
                    });
                } else {
                    Vec3 at = p.position();
                    for (int t = 5; t < 165; t += 5) {
                        boolean pulse = t % 20 == 5;
                        Scheduler.in(t, () -> {
                            ring(l, at, 5, 44, dust(col, 1.2F));
                            if (!pulse) return;
                            for (Player q : l.getEntitiesOfClass(Player.class, new AABB(at, at).inflate(5))) q.heal(2F * power);
                            foes(p, at, 5).forEach(f -> {
                                magic(p, f, 3);
                                Vec3 d = f.position().subtract(at).multiply(1, 0, 1).normalize();
                                f.push(d.x * 0.7, 0.15, d.z * 0.7);
                            });
                        });
                    }
                }
            }
            case PYROMANCER -> {
                if (slot == 0) {
                    Animations.point(p);
                    Scheduler.in(5, () -> {
                        bolt(p, col, 1.5F, 12, Bolt.FIRE, 1.1, 0);
                        sound(p, "flame", 1.0F, 1.2F);
                    });
                } else {
                    Vec3 at = aim(p, 22);
                    Animations.raise(p);
                    for (int t = 1; t < 14; t += 3) Scheduler.in(t, () -> ring(l, at, 2.6, 26, ParticleTypes.FLAME));
                    Scheduler.in(14, () -> {
                        l.playSound(null, at.x, at.y, at.z, Reg.sound("flame"), SoundSource.PLAYERS, 1.6F, 0.7F);
                        for (int i = 0; i < 7; i++) spike(l, at.add(Math.cos(i * 0.9) * (i == 0 ? 0 : 1.5), 0, Math.sin(i * 0.9) * (i == 0 ? 0 : 1.5)), i % 2 == 0 ? 0xFFB347 : 0xFF5A1E, i == 0 ? 3.0F : 1.7F);
                    });
                    for (int t = 14; t < 50; t += 6) {
                        Scheduler.in(t, () -> {
                            foes(p, at, 2.8).forEach(f -> {
                                magic(p, f, 5);
                                f.igniteForSeconds(4);
                            });
                            for (int k = 0; k < 8; k++) l.sendParticles(ParticleTypes.FLAME, at.x, at.y + k * 0.6, at.z, 8, 0.7, 0.3, 0.7, 0.02);
                        });
                    }
                }
            }
            case NECROMANCER -> {
                if (slot == 0) {
                    long now = l.getGameTime();
                    List<Corpse> all = CORPSES.computeIfAbsent(l, k -> new ArrayList<>());
                    all.removeIf(k -> now - k.time() > 900);
                    Corpse best = all.stream().filter(k -> k.pos().distanceTo(p.position()) < 18)
                            .min(java.util.Comparator.comparingDouble(k -> k.pos().distanceTo(p.position()))).orElse(null);
                    if (best == null) {
                        Net.notice(p, Net.INFO, "Raise Dead", "Nothing has died near here.");
                        return false;
                    }
                    all.remove(best);
                    Animations.raise(p);
                    ally(p, best.pos(), 0x9A5CFF, 1200, 3);
                } else {
                    Vec3 at = aim(p, 16);
                    List<LivingEntity> hit = foes(p, at, 2);
                    if (hit.isEmpty()) return false;
                    LivingEntity t = hit.get(0);
                    Animations.point(p);
                    for (int i = 0; i < 6; i++) {
                        Scheduler.in(5 + i * 6, () -> {
                            if (!t.isAlive() || !p.isAlive() || t.distanceTo(p) > 20) return;
                            magic(p, t, 3);
                            p.heal(1.5F);
                            Vec3 a = t.getBoundingBox().getCenter(), b = p.position().add(0, 1.1, 0);
                            for (int k = 0; k <= 22; k++) {
                                Vec3 q = a.lerp(b, k / 22.0);
                                l.sendParticles(dust(col, 1.0F), q.x, q.y + Math.sin(k * 0.6) * 0.18, q.z, 1, 0, 0, 0, 0);
                            }
                        });
                    }
                    sound(p, "summon", 0.8F, 1.4F);
                }
            }
            case SUMMONER -> {
                if (slot == 0) {
                    Animations.raise(p);
                    ally(p, ground(l, p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(2.2)).add(0, 1, 0)), 0x40DCDC, 900, 2);
                } else {
                    List<GateMonster> pack = allies(p);
                    if (pack.isEmpty()) {
                        Net.notice(p, Net.INFO, "Pack Frenzy", "Call a spirit first.");
                        return false;
                    }
                    Animations.point(p);
                    sound(p, "roar", 0.9F, 1.5F);
                    pack.forEach(g -> {
                        g.heal(20);
                        g.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1));
                        g.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 1));
                        ring(l, g.position(), 1.4, 24, dust(col, 1.4F));
                    });
                }
            }
        }
        return true;
    }

    private static List<GateMonster> allies(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(GateMonster.class, p.getBoundingBox().inflate(64), g -> g.isAlive() && p.getUUID().equals(g.owner()));
    }

    private static void ally(ServerPlayer p, Vec3 at, int tint, int life, int limit) {
        List<GateMonster> have = allies(p);
        if (have.size() >= limit) have.stream().max(java.util.Comparator.comparingInt(g -> g.tickCount)).ifPresent(g -> g.discard());
        ServerLevel l = p.serverLevel();
        Scheduler.in(9, () -> {
            var g = Reg.GLOOMFANG.get().create(l);
            if (g == null) return;
            g.moveTo(at.x, at.y, at.z, p.getYRot(), 0);
            g.tame(p, tint, life);
            l.addFreshEntity(g);
            l.playSound(null, g.blockPosition(), Reg.sound("summon"), SoundSource.PLAYERS, 1.2F, 1.0F);
            for (int k = 0; k < 5; k++) ring(l, at.add(0, k * 0.35, 0), 1.3, 20, dust(tint, 1.4F));
            spike(l, at, tint, 1.2F);
        });
    }
}
