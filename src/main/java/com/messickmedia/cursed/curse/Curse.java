package com.messickmedia.cursed.curse;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.CursedFlow;
import com.messickmedia.cursed.Fight;

/** Three original curses. Each shows what it is about to do, long enough to answer it. */
public final class Curse extends Monster {
    /** Which attack is running: 0 none, 1 the plain one, 2 the big one. */
    private static final EntityDataAccessor<Byte> ACT = SynchedEntityData.defineId(Curse.class, EntityDataSerializers.BYTE);
    public int actAge = 99;                       // both sides count it from the change
    private int wait, left, stray;
    private net.minecraft.server.level.ServerPlayer owner;

    public Curse(EntityType<? extends Curse> t, Level l) {
        super(t, l);
        xpReward = t == CursedFlow.BELLOWS.get() ? 25 : t == CursedFlow.GAUNT.get() ? 10 : 5;
    }

    public static AttributeSupplier.Builder attributes(double hp, double speed, double damage, double heavy) {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, hp).add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.ATTACK_DAMAGE, damage).add(Attributes.KNOCKBACK_RESISTANCE, heavy).add(Attributes.FOLLOW_RANGE, 28).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor l, net.minecraft.world.DifficultyInstance d, net.minecraft.world.entity.MobSpawnType t, net.minecraft.world.entity.SpawnGroupData g) {
        var r = super.finalizeSpawn(l, d, t, g);
        com.messickmedia.cursed.Path.meet(this);
        return r;
    }

    /** From now on it is his, for so many ticks at a time. */
    public void own(net.minecraft.server.level.ServerPlayer p, int ticks) {
        owner = p;
        left = ticks;
        xpReward = 0;
        targetSelector.removeAllGoals(g -> true);
    }

    public LivingEntity owner() { return owner; }

    /** Goes for whoever is against him, and otherwise keeps close. */
    private void serve() {
        if (!owner.isAlive() || owner.hasDisconnected() || owner.level() != level()) {
            discard();
            return;
        }
        if (--left <= 0) {
            com.messickmedia.cursed.Manipulation.back(owner, this);
            return;
        }
        LivingEntity t = getTarget();
        if (tickCount % 10 == 0 && act() == 0 && (t == null || !t.isAlive() || t.distanceTo(this) > 28 || tickCount % 60 == 0))
            setTarget(level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(20, 8, 20), q -> Fight.enemy(owner, q)).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null));
        if (getTarget() != null) return;
        double far = distanceTo(owner);
        if (far > 5 && tickCount % 8 == 0) getNavigation().moveTo(owner, 1.15);
        stray = far > 26 ? stray + 1 : 0;
        if (stray > 40) {
            Vec3 f = Vec3.directionFromRotation(0, owner.getYRot());
            teleportTo(owner.getX() - f.x * 2, owner.getY(), owner.getZ() - f.z * 2);
            stray = 0;
        }
    }

    @Override public boolean hurt(DamageSource by, float amount) { return !(owner != null && (by.getEntity() == owner || by.getEntity() instanceof Curse c && c.owner == owner)) && super.hurt(by, amount); }
    @Override public boolean shouldBeSaved() { return owner == null && super.shouldBeSaved(); }
    @Override protected boolean shouldDropLoot() { return owner == null && super.shouldDropLoot(); }
    @Override protected boolean shouldDespawnInPeaceful() { return owner == null; }
    @Override public boolean removeWhenFarAway(double d) { return owner == null && super.removeWhenFarAway(d); }

    public int kind() { return getType() == CursedFlow.WRETCH.get() ? 0 : getType() == CursedFlow.GAUNT.get() ? 1 : 2; }
    public int act() { return entityData.get(ACT); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ACT, (byte) 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> k) {
        super.onSyncedDataUpdated(k);
        if (k.equals(ACT)) actAge = 0;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new Hunt());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, t -> !com.messickmedia.cursed.Heaven.unseen(t)));
    }

    /** When each attack lands and ends, by kind. */
    public int lands() { return kind() == 0 ? 9 : kind() == 1 ? act() == 2 ? 20 : 13 : act() == 2 ? 24 : 15; }
    public int ends() { return lands() + (kind() == 2 ? 14 : 10); }

    @Override
    public void tick() {
        super.tick();
        actAge++;
        if (!level().isClientSide && owner != null && isAlive()) serve();
        if (level().isClientSide || isRemoved() || act() == 0) return;
        if (Fight.held(this)) {                                                  // a blow breaks it off
            entityData.set(ACT, (byte) 0);
            wait = 16;
            return;
        }
        LivingEntity t = getTarget();
        if (t != null && actAge < lands() - 3) lookAt(t, 30, 30);
        Vec3 f = Vec3.directionFromRotation(0, getYRot());
        if (kind() == 0 && actAge == lands() - 4) {                              // it throws itself
            setDeltaMovement(f.scale(0.85).add(0, 0.36, 0));
            hurtMarked = true;
        }
        if (kind() == 2 && act() == 1 && actAge == lands() - 6) {
            setDeltaMovement(f.scale(0.85));
            hurtMarked = true;
        }
        if (actAge == lands()) strike(f);
        if (actAge >= ends()) {
            entityData.set(ACT, (byte) 0);
            wait = kind() == 0 ? 26 + random.nextInt(14) : kind() == 1 ? 24 : 30;
        }
    }

    private void strike(Vec3 f) {
        ServerLevel l = (ServerLevel) level();
        boolean big = act() == 2;
        double reach = kind() == 0 ? 1.9 : kind() == 1 ? big ? 4.4 : 3.1 : big ? 7 : 3;
        float dmg = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * (big ? 1.3F : 1);
        for (LivingEntity t : l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 1.2, reach), t -> owner != null ? Fight.enemy(owner, t) : (!(t instanceof Curse c) || c.owner != null) && t.isAlive())) {
            Vec3 d = t.position().subtract(position()).multiply(1, 0, 1);
            boolean all = kind() == 2 && big;
            if (d.length() - t.getBbWidth() / 2 > reach || !all && d.lengthSqr() > 1 && d.normalize().dot(f) < 0.45) continue;
            if (all && !t.onGround() && t.getY() - getY() > 0.7) continue;        // the wave runs along the floor
            if (owner != null) {
                Fight.byRemade(owner, this, t, dmg * 0.34F, big || kind() == 2);
                continue;
            }
            if (t.hurt(damageSources().mobAttack(this), dmg)) {
                Vec3 v = d.normalize().scale(kind() == 2 ? 0.9 : 0.35).add(0, all ? 0.55 : 0.2, 0);
                t.setDeltaMovement(v);
                t.hurtMarked = true;
            }
        }
        if (kind() == 1 && big || kind() == 2) Fight.ground(l, position().add(f.scale(kind() == 1 ? 3 : 1.5)), big ? 30 : 14, big ? 1.1 : 0.7);
        if (kind() == 2 && big) playSound(CursedFlow.sound("curse_roar"), 1.6F, 1);
    }

    /** Keeps its distance right for what it wants to do next. */
    private final class Hunt extends Goal {
        private Hunt() { setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { getNavigation().stop(); setAggressive(false); }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            setAggressive(true);
            if (act() != 0) {
                getNavigation().stop();
                return;
            }
            getLookControl().setLookAt(t, 30, 30);
            if (wait > 0) wait--;
            double far = distanceTo(t) - t.getBbWidth() / 2 - getBbWidth() / 2, want = kind() == 0 ? 3.2 : kind() == 1 ? 2.4 : 2.6;
            if (far > want || wait > 0 && far > want * 0.7) { if (tickCount % 5 == 0) getNavigation().moveTo(t, 1); }
            else getNavigation().stop();
            boolean leap = kind() == 2 && far > 3 && far < 6, near = far <= want;
            if (wait <= 0 && getSensing().hasLineOfSight(t) && (near || leap)) entityData.set(ACT, (byte) (kind() == 0 ? 1 : random.nextInt(3) == 0 && !leap ? 2 : 1));
        }
    }

    @Override protected SoundEvent getAmbientSound() { return CursedFlow.sound("curse_idle"); }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return CursedFlow.sound("curse_hurt"); }
    @Override protected SoundEvent getDeathSound() { return CursedFlow.sound("curse_die"); }
    @Override public float getVoicePitch() { return (kind() == 0 ? 1.45F : kind() == 1 ? 1 : 0.7F) + random.nextFloat() * 0.1F; }
    @Override public boolean doHurtTarget(Entity t) { return false; }

    @Override
    public void die(DamageSource s) {
        super.die(s);
        if (level() instanceof ServerLevel l) Fight.vanish(l, this);
    }
}
