package com.messickmedia.cursed.curse;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.CursedFlow;
import com.messickmedia.cursed.Fight;

/** Somebody's soul in a shape somebody else chose. Fights for him until it falls apart. Never saved. */
public final class Remade extends PathfinderMob {
    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(Remade.class, EntityDataSerializers.BYTE);
    /** 0: nothing. Otherwise it goes up with every blow, so the picture knows to swing. */
    private static final EntityDataAccessor<Byte> SWING = SynchedEntityData.defineId(Remade.class, EntityDataSerializers.BYTE);
    private ServerPlayer owner;
    private int left = 200, wait, blows;
    public int swingAt = -99, growth;

    public Remade(EntityType<? extends Remade> t, Level l) { super(t, l); }

    public static AttributeSupplier.Builder attributes() { return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.36).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.SAFE_FALL_DISTANCE, 99); }

    public void begin(ServerPlayer p, int kind, int life) {
        owner = p;
        left = life;
        entityData.set(KIND, (byte) kind);
        if (kind != 2) return;                                                                   // two in one: twice as fast, and it will not last
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.52);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(14);
        setHealth(14);
    }

    public LivingEntity owner() { return owner; }
    /** Counts the blows, so they come from alternate sides. */
    public int swings() { return entityData.get(SWING); }
    public int kind() { return entityData.get(KIND); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(KIND, (byte) 0);
        b.define(SWING, (byte) 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> k) {
        super.onSyncedDataUpdated(k);
        if (k.equals(SWING) && entityData.get(SWING) != 0) swingAt = tickCount;
    }

    /** Comes apart. */
    public void fall() {
        if (level().isClientSide || isRemoved()) return;
        Fight.vanish((net.minecraft.server.level.ServerLevel) level(), this);
        playSound(CursedFlow.sound("flesh"), 0.7F, 1.5F);
        discard();
    }

    @Override
    public void tick() {
        super.tick();
        growth++;
        if (level().isClientSide) return;
        if (owner == null || !owner.isAlive() || owner.level() != level() || --left <= 0) {
            fall();
            return;
        }
        if (growth < 9 || !isAlive()) return;
        LivingEntity t = getTarget();
        if (t == null || !t.isAlive() || t.distanceTo(this) > 26 || tickCount % 30 == 0) setTarget(t = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(18, 8, 18), q -> Fight.enemy(owner, q) && !(q instanceof Remade)).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null));
        if (wait > 0) wait--;
        if (t == null) {
            if (distanceTo(owner) > 5) getNavigation().moveTo(owner, 1);
            return;
        }
        getLookControl().setLookAt(t, 40, 40);
        double far = distanceTo(t) - t.getBbWidth() / 2;
        boolean big = kind() == 2;
        if (far > 1.7) {
            getNavigation().moveTo(t, big ? 1.25 : 1.1);
            if (far > 3.5 && far < 9 && onGround() && random.nextInt(big ? 8 : 26) == 0) {
                Vec3 d = t.position().subtract(position()).multiply(1, 0, 1).normalize();
                setDeltaMovement(d.scale(big ? 0.95 : 0.6).add(0, 0.38, 0));
            }
        } else {
            getNavigation().stop();
            lookAt(t, 40, 40);
        }
        if (far > 2.3 || wait > 0) return;
        wait = big ? 13 : 24;
        entityData.set(SWING, (byte) (entityData.get(SWING) % 100 + 1));
        LivingEntity aim = t;
        Fight.later(4, () -> {
            if (!isAlive() || !aim.isAlive() || distanceTo(aim) > 3.6 + aim.getBbWidth() / 2) return;
            Fight.byRemade(owner, this, aim, big ? 6.4F : 2.3F, big);
            if (big && ++blows >= 6) fall();
        });
    }

    @Override public boolean hurt(DamageSource by, float amount) { return !(by.getEntity() instanceof Remade) && by.getEntity() != owner && super.hurt(by, amount); }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean isPushable() { return growth > 9; }
    @Override public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance e) { return false; }
    @Override protected int getBaseExperienceReward() { return 0; }
    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound() { return random.nextInt(3) == 0 ? CursedFlow.sound("curse_idle") : null; }
    @Override protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource s) { return CursedFlow.sound("curse_hurt"); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return CursedFlow.sound("curse_die"); }
    @Override public boolean removeWhenFarAway(double d) { return true; }
}
