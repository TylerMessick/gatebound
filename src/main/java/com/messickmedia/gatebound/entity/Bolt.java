package com.messickmedia.gatebound.entity;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import com.messickmedia.gatebound.Net;
import com.messickmedia.gatebound.Reg;
import com.messickmedia.gatebound.Skills;

/** A shard of tinted mana: a projectile, or (SPIKE) a shard that stands in the ground for a moment. */
public class Bolt extends Projectile implements GeoEntity {
    public static final int PLAIN = 0, FIRE = 1, PIERCE = 2, SPIKE = 3;
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(Bolt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SCALE = SynchedEntityData.defineId(Bolt.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(Bolt.class, EntityDataSerializers.INT);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Set<Integer> struck = new HashSet<>();
    private float damage;

    public Bolt(EntityType<? extends Bolt> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public Bolt(Level level, LivingEntity owner, int color, float scale, float damage, int kind) {
        this(Reg.BOLT.get(), level);
        setOwner(owner);
        this.damage = damage;
        entityData.set(COLOR, color);
        entityData.set(SCALE, scale);
        entityData.set(KIND, kind);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(COLOR, 0xFFFFFF);
        b.define(SCALE, 1.0F);
        b.define(KIND, PLAIN);
    }

    public int color() {
        return entityData.get(COLOR);
    }

    public float size() {
        return entityData.get(SCALE);
    }

    public int kind() {
        return entityData.get(KIND);
    }

    public void launch(Vec3 v) {
        setDeltaMovement(v);
        setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
        setXRot((float) -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())));
        yRotO = getYRot();
        xRotO = getXRot();
    }

    @Override
    protected boolean canHitEntity(Entity t) {
        return t instanceof LivingEntity && t.isAlive() && t != getOwner() && !(t instanceof Player) && !(t instanceof GateMonster g && g.isAlly())
                && !(t instanceof TownFolk) && !(t instanceof Arbiter) && !(t instanceof Sentinel) && !struck.contains(t.getId());
    }

    @Override
    public void tick() {
        super.tick();
        if (kind() == SPIKE) {
            if (!level().isClientSide && tickCount > 22) discard();
            return;
        }
        Vec3 v = getDeltaMovement();
        if (level() instanceof ServerLevel l) {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity t) {
                struck.add(t.getId());
                strike(l, t);
                if (kind() != PIERCE) {
                    burst(l);
                    return;
                }
            } else if (hit.getType() == HitResult.Type.BLOCK) {
                setPos(hit.getLocation());
                burst(l);
                return;
            }
            l.sendParticles(Skills.dust(color(), 0.7F + size() * 0.5F), getX(), getY(), getZ(), 2, 0.05, 0.05, 0.05, 0);
            if (kind() == FIRE) l.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 4, 0.15, 0.15, 0.15, 0.01);
            if (tickCount > 50) discard();
        }
        setPos(position().add(v));
    }

    private void strike(ServerLevel l, LivingEntity t) {
        t.invulnerableTime = 0;
        t.hurt(damageSources().indirectMagic(this, getOwner()), damage);
    }

    private void burst(ServerLevel l) {
        l.sendParticles(Skills.dust(color(), 1.4F), getX(), getY(), getZ(), 14, 0.2, 0.2, 0.2, 0);
        if (kind() == FIRE) {
            l.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 3, 0.5, 0.3, 0.5, 0);
            l.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 50, 0.4, 0.4, 0.4, 0.12);
            l.playSound(null, blockPosition(), Reg.sound("flame"), SoundSource.PLAYERS, 1.4F, 0.9F);
            Net.shake(l, position(), 7);
            for (LivingEntity t : l.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(3), this::canHitEntity)) {
                strike(l, t);
                t.igniteForSeconds(5);
            }
            struck.forEach(id -> {
                if (l.getEntity(id) instanceof LivingEntity t) t.igniteForSeconds(5);
            });
        }
        discard();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 80 * 80;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar c) {
        c.add(new AnimationController<>(this, "base", 0, s -> s.setAndContinue(RawAnimation.begin().thenLoop("idle"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
