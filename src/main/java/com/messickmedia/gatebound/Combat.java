package com.messickmedia.gatebound;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Server-side Fang Strike and Shadow Step. */
public final class Combat {
    private Combat() {}

    public static final int HEAVY_COOLDOWN = 40;
    public static final int DODGE_COOLDOWN = 18;
    public static final int IFRAMES = 8;

    private static final Map<UUID, Long> IMMUNE = new HashMap<>();
    private static final Map<UUID, Long> DODGE_READY = new HashMap<>();

    public static boolean immune(LivingEntity e) {
        return IMMUNE.getOrDefault(e.getUUID(), 0L) > e.level().getGameTime();
    }

    /** No damage for a while; used while the shrine scene plays. */
    public static void protect(LivingEntity e, int ticks) {
        IMMUNE.put(e.getUUID(), e.level().getGameTime() + ticks);
    }

    public static void fangStrike(ServerPlayer p) {
        p.getCooldowns().addCooldown(Reg.weapon(HunterClass.ASSASSIN), HEAVY_COOLDOWN);
        Animations.heavy(p);
        Scheduler.in(4, () -> {
            if (!p.isAlive()) return;
            Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
            p.setDeltaMovement(f.x * 0.85, p.getDeltaMovement().y, f.z * 0.85);
            p.hurtMarked = true;
        });
        Scheduler.in(7, () -> {
            if (!p.isAlive()) return;
            ServerLevel level = p.serverLevel();
            level.playSound(null, p.blockPosition(), Reg.sound("swing"), SoundSource.PLAYERS, 1.0F, 0.8F);
            Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
            boolean any = false;
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3.5),
                    t -> t != p && t.isAlive() && !(t instanceof com.messickmedia.gatebound.entity.GateMonster g && g.isAlly()) && !(t instanceof net.minecraft.world.entity.player.Player))) {
                Vec3 to = t.position().subtract(p.position()).multiply(1, 0, 1);
                if (to.length() > 3.5 + t.getBbWidth() / 2 || (to.length() > 1.2 && to.normalize().dot(f) < 0.45)) continue;
                t.invulnerableTime = 0;
                if (t.hurt(p.damageSources().playerAttack(p), 11.0F)) {
                    any = true;
                    t.knockback(0.9, -f.x, -f.z);
                    level.sendParticles(ParticleTypes.CRIT, t.getX(), t.getY(0.6), t.getZ(), 14, 0.3, 0.3, 0.3, 0.3);
                }
            }
            Vec3 tip = p.position().add(f.scale(1.8));
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, tip.x, p.getY() + 1.0, tip.z, 1, 0, 0, 0, 0);
            if (any) level.playSound(null, p.blockPosition(), Reg.sound("hit"), SoundSource.PLAYERS, 1.0F, 0.9F);
        });
    }

    /** @param yawDeg world yaw to step toward */
    public static void dodge(ServerPlayer p, int yawDeg) {
        long now = p.level().getGameTime();
        if (!Progress.of(p).awakened() || p.isPassenger() || DODGE_READY.getOrDefault(p.getUUID(), 0L) > now) return;
        DODGE_READY.put(p.getUUID(), now + DODGE_COOLDOWN);
        IMMUNE.put(p.getUUID(), now + IFRAMES);
        Animations.dodge(p);
        double speed = 0.9 + Progress.of(p).stats[Hunter.AGI] * 0.025;
        Vec3 f = Vec3.directionFromRotation(0, yawDeg);
        p.setDeltaMovement(f.x * speed, Math.max(0.12, p.getDeltaMovement().y), f.z * speed);
        p.hurtMarked = true;
        p.serverLevel().sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 0.6, p.getZ(), 8, 0.25, 0.4, 0.25, 0.01);
        p.serverLevel().playSound(null, p.blockPosition(), Reg.sound("dodge"), SoundSource.PLAYERS, 0.8F, 1.0F);
    }

    static void clear() {
        IMMUNE.clear();
        DODGE_READY.clear();
    }
}
