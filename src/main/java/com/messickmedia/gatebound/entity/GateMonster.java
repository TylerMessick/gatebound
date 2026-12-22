package com.messickmedia.gatebound.entity;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import com.messickmedia.gatebound.Hunter;
import com.messickmedia.gatebound.Progress;
import com.messickmedia.gatebound.Reg;
import com.messickmedia.gatebound.Skills;

/** A gate creature: every attack has a visible wind-up, a hit moment and a recovery you can punish. */
public abstract class GateMonster extends Monster implements GeoEntity {
    /** Times are in ticks and match the animation of the same name. */
    public record Move(String anim, int windup, int length, double minRange, double maxRange, int cooldown) {}

    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> TINT =
            net.minecraft.network.syncher.SynchedEntityData.defineId(GateMonster.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
    private java.util.UUID owner;
    private int life;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Map<String, Integer> ready = new HashMap<>();
    protected Move move;
    protected int moveTick;
    private int globalCooldown = 20;

    protected GateMonster(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes(double health, double speed, double armor) {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ARMOR, armor).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.KNOCKBACK_RESISTANCE, health > 100 ? 1.0 : 0.2);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(TINT, 0);
    }

    /** Fights for a hunter until its time runs out. */
    public void tame(ServerPlayer p, int tint, int life) {
        owner = p.getUUID();
        this.life = life;
        entityData.set(TINT, tint);
    }

    public boolean isAlly() {
        return entityData.get(TINT) != 0;
    }

    public int tint() {
        return entityData.get(TINT);
    }

    public java.util.UUID owner() {
        return owner;
    }

    private boolean fair(LivingEntity t) {
        if (isAlly()) return t instanceof net.minecraft.world.entity.monster.Enemy && !(t instanceof GateMonster g && g.isAlly());
        return t instanceof Player p ? !Skills.hidden(p) : t instanceof GateMonster g && g.isAlly();
    }

    public abstract int xpValue();

    protected abstract Move[] moves();

    /** Every move this creature can ever use; all their animations must be registered up front. */
    protected Move[] allMoves() {
        return moves();
    }

    /** Called every tick while a move plays. */
    protected abstract void moveTick(Move m, int t);

    /** Ground point the current move threatens, and its radius, for the warning marks. */
    protected Vec3 threat(Move m) {
        return position().add(forward().scale(getBbWidth() / 2 + 1.0));
    }

    protected double threatRadius(Move m) {
        return 1.4;
    }

    protected double speedScale() {
        return 1.0;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new FightGoal());
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return super.canUse() && fair(getLastHurtByMob());
            }
        });
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 5, true, false, this::fair));
    }

    public Vec3 forward() {
        return Vec3.directionFromRotation(0, yBodyRot);
    }

    public boolean startMove(Move m) {
        if (move != null) return false;
        move = m;
        moveTick = 0;
        getNavigation().stop();
        triggerAnim("act", m.anim());
        voice("growl", 1.0F);
        return true;
    }

    public Move currentMove() {
        return move;
    }

    protected void voice(String sound, float volume) {
        level().playSound(null, blockPosition(), Reg.sound(sound), SoundSource.HOSTILE, volume, getVoicePitch());
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || !isAlive()) return;
        if (isAlly() && (--life <= 0 || owner == null)) {
            ((ServerLevel) level()).sendParticles(Skills.dust(tint(), 1.6F), getX(), getY() + 0.6, getZ(), 30, 0.5, 0.5, 0.5, 0);
            discard();
            return;
        }
        if (isAlly() && getTarget() == null && tickCount % 15 == 0 && level().getPlayerByUUID(owner) instanceof Player o) {
            if (distanceTo(o) > 24) teleportTo(o.getX(), o.getY(), o.getZ());
            else if (distanceTo(o) > 5) getNavigation().moveTo(o, 1.3);
        }
        if (getTarget() != null && !fair(getTarget())) setTarget(null);
        if (globalCooldown > 0) globalCooldown--;
        if (move == null) return;
        Move m = move;
        if (getTarget() != null && moveTick < m.windup() - 3) face(getTarget().position());
        if (!isAlly() && moveTick < m.windup() && moveTick % 3 == 0) warn(m);
        moveTick(m, moveTick);
        if (++moveTick >= m.length()) {
            ready.put(m.anim(), tickCount + m.cooldown());
            globalCooldown = 12;
            move = null;
        }
    }

    protected void face(Vec3 p) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(p.x - getX()), p.z - getZ()));
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    /** Red marks on the ground. Hunters with 3+ Sense see them for the whole wind-up, others for the second half. */
    private void warn(Move m) {
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 c = threat(m);
        double r = threatRadius(m);
        DustParticleOptions dust = new DustParticleOptions(new Vector3f(1.0F, 0.12F, 0.1F), 1.2F);
        for (ServerPlayer p : sl.players()) {
            if (p.distanceToSqr(this) > 40 * 40) continue;
            if (Progress.of(p).stats[Hunter.SEN] < 3 && moveTick < m.windup() / 2) continue;
            int n = (int) (r * 10);
            for (int i = 0; i < n; i++) {
                double a = Math.PI * 2 * i / n;
                sl.sendParticles(p, dust, true, c.x + Math.cos(a) * r, getY() + 0.15, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
            }
        }
    }

    /** Hits players within range and within the given cosine of straight ahead. */
    public void strike(double range, double minDot, float damage, double knock) {
        Vec3 f = forward();
        for (LivingEntity p : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range), e -> e.isAlive() && fair(e))) {
            Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
            double reach = range + getBbWidth() / 2;
            if (to.length() > reach || Math.abs(p.getY() - getY()) > 3) continue;
            if (to.length() > getBbWidth() / 2 + 0.4 && to.normalize().dot(f) < minDot) continue;
            if (p.hurt(damageSources().mobAttack(this), damage * power()) && knock > 0) {
                p.knockback(knock, -to.x, -to.z);
                p.hurtMarked = true;
            }
        }
    }

    /** An ally hits as hard as the hunter who called it. */
    private float power() {
        if (!isAlly() || !(level().getPlayerByUUID(owner) instanceof ServerPlayer p)) return 1;
        Hunter h = Progress.of(p);
        float rage = hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST) ? 1.6F : 1;
        return h.rankValue().power * (1 + 0.08F * h.stats[Hunter.INT]) * rage;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!isAlly()) Skills.corpse(this);
    }

    protected void leapToward(Vec3 to, double speed, double up) {
        Vec3 d = to.subtract(position()).multiply(1, 0, 1);
        double dist = d.length();
        if (dist < 0.1) return;
        Vec3 v = d.normalize().scale(Math.min(speed, dist / 8));
        setDeltaMovement(v.x, up, v.z);
        hasImpulse = true;
    }

    private final class FightGoal extends Goal {
        FightGoal() {
            setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return getTarget() != null && getTarget().isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            var target = getTarget();
            if (target == null || move != null) return;
            getLookControl().setLookAt(target, 30, 30);
            double dist = Math.max(0, distanceTo(target) - getBbWidth() / 2);
            if (globalCooldown <= 0 && hasLineOfSight(target)) {
                java.util.List<Move> options = new java.util.ArrayList<>();
                for (Move m : moves()) {
                    if (dist >= m.minRange() && dist <= m.maxRange() && ready.getOrDefault(m.anim(), 0) <= tickCount) options.add(m);
                }
                if (!options.isEmpty()) {
                    face(target.position());
                    startMove(options.get(random.nextInt(options.size())));
                    return;
                }
            }
            if (dist > 1.2) getNavigation().moveTo(target, speedScale());
            else getNavigation().stop();
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return Reg.sound("hurt");
    }

    @Override
    protected SoundEvent getDeathSound() {
        return Reg.sound("death");
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    protected int deathTicks() {
        return 24;
    }

    @Override
    protected void tickDeath() {
        if (++deathTime >= deathTicks() && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "base", 5, state -> {
            if (isDeadOrDying()) return state.setAndContinue(RawAnimation.begin().thenPlayAndHold("death"));
            return state.setAndContinue(RawAnimation.begin().thenLoop(state.isMoving() ? "walk" : "idle"));
        }));
        AnimationController<GateMonster> act = new AnimationController<>(this, "act", 3, state -> PlayState.STOP);
        for (Move m : allMoves()) act.triggerableAnim(m.anim(), RawAnimation.begin().thenPlay(m.anim()));
        extraTriggers(act);
        controllers.add(act);
    }

    protected void extraTriggers(AnimationController<GateMonster> act) {}

    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2); // the model is larger than the hitbox
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
