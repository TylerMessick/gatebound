package com.messickmedia.gatebound.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.gatebound.Reg;

/** Den alpha. Phase 1: claw, charge. Phase 2 (half health): crystals ignite, adds howl and leap, moves faster. */
public class Hollowmaw extends GateMonster {
    private static final EntityDataAccessor<Boolean> ENRAGED =
            SynchedEntityData.defineId(Hollowmaw.class, EntityDataSerializers.BOOLEAN);
    private static final Move CLAW = new Move("claw", 14, 40, 0, 3.0, 24);
    private static final Move CHARGE = new Move("charge", 18, 48, 5.0, 16.0, 100);
    private static final Move HOWL = new Move("howl", 18, 44, 0, 6.0, 180);
    private static final Move LEAP = new Move("leap", 16, 46, 5.0, 18.0, 120);
    private static final Move[] PHASE1 = {CLAW, CHARGE};
    private static final Move[] PHASE2 = {CLAW, CHARGE, HOWL, LEAP};
    private static final Move[] ALL = PHASE2;

    private final ServerBossEvent bar = new ServerBossEvent(Component.literal("Hollowmaw, Den Alpha"),
            BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
    private Vec3 aim = Vec3.ZERO;
    private boolean music;

    public Hollowmaw(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ENRAGED, false);
    }

    public boolean enraged() {
        return entityData.get(ENRAGED);
    }

    @Override
    public int xpValue() {
        return 100;
    }

    @Override
    protected Move[] allMoves() {
        return ALL;
    }

    @Override
    protected Move[] moves() {
        return enraged() ? PHASE2 : PHASE1;
    }

    @Override
    protected double speedScale() {
        return enraged() ? 1.3 : 1.0;
    }

    @Override
    protected Vec3 threat(Move m) {
        if (m == HOWL) return position();
        if (m == LEAP && getTarget() != null) return moveTick < m.windup() - 3 ? getTarget().position() : aim;
        if (m == CHARGE) return position().add(forward().scale(3.5));
        return position().add(forward().scale(2.4));
    }

    @Override
    protected double threatRadius(Move m) {
        return m == HOWL ? 5.0 : m == LEAP ? 3.2 : 1.8;
    }

    @Override
    protected void moveTick(Move m, int t) {
        ServerLevel level = (ServerLevel) level();
        if (m == CLAW && (t == 14 || t == 26)) {
            strike(3.0, 0.2, 6.0F, 0.6);
            level.playSound(null, blockPosition(), Reg.sound("swing"), SoundSource.HOSTILE, 1.5F, 0.6F);
        }
        if (m == CHARGE && t >= 18 && t < 38) {
            Vec3 f = forward();
            setDeltaMovement(f.x * 0.72, getDeltaMovement().y, f.z * 0.72);
            if (t % 2 == 0) strike(1.4, 0.2, 9.0F, 1.6);
            level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2, getZ(), 3, 0.6, 0.1, 0.6, 0.02);
        }
        if (m == HOWL && t == 18) {
            voice("roar", 2.5F);
            com.messickmedia.gatebound.Net.shake(level, position(), 24);
            strike(5.0, -1.0, 5.0F, 1.8);
            for (int i = 0; i < 48; i++) {
                double a = Math.PI * 2 * i / 48;
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.3, getZ(), 0,
                        Math.cos(a), 0, Math.sin(a), 0.45);
            }
        }
        if (m == LEAP) {
            if (t < 13 && getTarget() != null) aim = getTarget().position();
            if (t == 16) leapToward(aim, 1.6, 0.85);
            if (t == 28) {
                setDeltaMovement(0, -0.6, 0);
                strike(3.2, -1.0, 10.0F, 1.2);
                com.messickmedia.gatebound.Net.shake(level, position(), 24);
                level.playSound(null, blockPosition(), Reg.sound("slam"), SoundSource.HOSTILE, 2.0F, 1.0F);
                level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.2, getZ(), 6, 1.4, 0.1, 1.4, 0);
            }
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        bar.setProgress(getHealth() / getMaxHealth());
        double door = com.messickmedia.gatebound.world.Dungeon.BOSS_Z - 13;
        if (getPersistentData().contains("gatebound_slot") && getZ() < door) { // it does not leave its den
            setPos(getX(), getY(), door);
            setDeltaMovement(getDeltaMovement().multiply(1, 1, 0));
        }
        if (tickCount % 10 == 0) { // the bar belongs to the boss chamber, not the rooms before it
            for (ServerPlayer p : ((ServerLevel) level()).players()) {
                if (distanceTo(p) < 24) bar.addPlayer(p);
                else if (distanceTo(p) > 40 && bar.getPlayers().contains(p)) {
                    bar.removePlayer(p);
                    stopMusic(p);
                }
            }
        }
        if (!enraged() && isAlive() && getHealth() <= getMaxHealth() / 2 && currentMove() == null) {
            entityData.set(ENRAGED, true);
            bar.setColor(BossEvent.BossBarColor.RED);
            startMove(HOWL);
        }
        if (enraged() && tickCount % 4 == 0) {
            ((ServerLevel) level()).sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 2.6, getZ(), 2, 0.5, 0.3, 0.5, 0.01);
        }
        if (!music && getTarget() != null) music = true;
        if (music && isAlive() && tickCount % 640 == 1) {
            for (ServerPlayer p : bar.getPlayers()) p.playNotifySound(Reg.sound("boss_theme"), SoundSource.RECORDS, 0.6F, 1.0F);
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        if (!bar.getPlayers().contains(p)) return;
        bar.removePlayer(p);
        stopMusic(p);
    }

    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
        for (ServerPlayer p : bar.getPlayers()) stopMusic(p);
    }

    private static void stopMusic(ServerPlayer p) {
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(Reg.id("boss_theme"), SoundSource.RECORDS));
    }

    @Override
    protected int deathTicks() {
        return 60;
    }
}
