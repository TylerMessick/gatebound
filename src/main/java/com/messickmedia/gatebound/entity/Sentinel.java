package com.messickmedia.gatebound.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** A temple statue. Armed ones move only while nobody is watching; cantors hold harps. The temple drives both. */
public class Sentinel extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Boolean> CANTOR = SynchedEntityData.defineId(Sentinel.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ACTIVE = SynchedEntityData.defineId(Sentinel.class, EntityDataSerializers.BOOLEAN);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    public Vec3 home = Vec3.ZERO;
    public float homeYaw;
    public int strikeAt;

    public Sentinel(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setNoAi(true);
    }

    public void place(Vec3 at, float yaw, boolean cantor) {
        home = at;
        homeYaw = yaw;
        entityData.set(CANTOR, cantor);
        turn(at, yaw);
    }

    public void turn(Vec3 at, float yaw) {
        moveTo(at.x, at.y, at.z, yaw, 0);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(CANTOR, false);
        b.define(ACTIVE, false);
    }

    public boolean cantor() {
        return entityData.get(CANTOR);
    }

    public void setActive(boolean on) {
        if (entityData.get(ACTIVE) != on) entityData.set(ACTIVE, on);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("cantor", cantor());
        tag.putDouble("hx", home.x);
        tag.putDouble("hy", home.y);
        tag.putDouble("hz", home.z);
        tag.putFloat("hr", homeYaw);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(CANTOR, tag.getBoolean("cantor"));
        home = new Vec3(tag.getDouble("hx"), tag.getDouble("hy"), tag.getDouble("hz"));
        homeYaw = tag.getFloat("hr");
    }

    @Override
    public boolean isInvulnerableTo(DamageSource s) {
        return !s.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar c) {
        c.add(new AnimationController<>(this, "base", 0, s -> s.setAndContinue(RawAnimation.begin().thenLoop(
                !entityData.get(ACTIVE) ? "idle" : cantor() ? "play" : "stalk"))));
        c.add(new AnimationController<>(this, "act", 0, s -> PlayState.STOP).triggerableAnim("strike", RawAnimation.begin().thenPlay("strike")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
