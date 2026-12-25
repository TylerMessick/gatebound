package com.messickmedia.cursed.curse;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.CursedFlow;
import com.messickmedia.cursed.Fight;

/** A flat, patient curse that carries him where he looks. Never saved. */
public final class Ray extends PathfinderMob {
    public static final int LAST = 600;
    private ServerPlayer owner;
    private int left = LAST;
    public float bank, bankO;

    public Ray(EntityType<? extends Ray> t, Level l) {
        super(t, l);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() { return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.KNOCKBACK_RESISTANCE, 1); }

    public void begin(ServerPlayer p) { owner = p; }

    @Override
    public void tick() {
        super.tick();
        bankO = bank;
        bank += (Mth.clamp(Mth.wrapDegrees(getYRot() - yRotO) * 4, -28, 28) - bank) * 0.2F;
        if (level().isClientSide) return;
        if (owner == null || !owner.isAlive() || getFirstPassenger() != owner || --left <= 0 || !Fight.fuel(owner, 0.22F)) leave();
    }

    /** Sets him down gently and is gone. */
    public void leave() {
        if (level().isClientSide || isRemoved()) return;
        ejectPassengers();
        if (owner != null) {
            owner.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 160, 0, false, false));
            owner.fallDistance = 0;
        }
        Fight.vanish((ServerLevel) level(), this);
        playSound(CursedFlow.sound("gate"), 0.7F, 1.3F);
        discard();
    }

    @Override public LivingEntity getControllingPassenger() { return getFirstPassenger() instanceof Player p ? p : null; }

    @Override
    protected void tickRidden(Player p, Vec3 in) {
        super.tickRidden(p, in);
        setRot(p.getYRot(), Mth.clamp(p.getXRot() * 0.5F, -35, 35));
        yBodyRot = yHeadRot = getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player p, Vec3 in) {
        float a = p.getXRot() * Mth.DEG_TO_RAD, f = p.zza < 0 ? p.zza * 0.4F : p.zza;
        return new Vec3(p.xxa * 0.5, -Mth.sin(a) * f, Mth.cos(a) * f);
    }

    @Override protected float getRiddenSpeed(Player p) { return 0.065F; }

    @Override
    public void travel(Vec3 in) {
        if (!isControlledByLocalInstance()) return;
        moveRelative(getSpeed(), in);
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(0.9));
        calculateEntityAnimation(true);
    }

    @Override protected Vec3 getPassengerAttachmentPoint(Entity e, EntityDimensions d, float pt) { return new Vec3(0, 0.62, 0); }
    @Override public boolean hurt(DamageSource by, float amount) { return false; }
    @Override public boolean causeFallDamage(float d, float m, DamageSource s) { return false; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldRiderSit() { return true; }
}
