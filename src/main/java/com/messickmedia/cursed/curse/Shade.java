package com.messickmedia.cursed.curse;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.CursedFlow;
import com.messickmedia.cursed.Fight;

/** The shadows that stay: two dogs, the one they become, the tiger, and the Divine General with the wheel that learns. Never saved. */
public final class Shade extends PathfinderMob {
    public static final int WHITE = 0, BLACK = 1, TOTALITY = 2, TIGER = 3, GENERAL = 4, RIKA = 5;
    /** The General's blows: a cut across, the blade from above, the fist into the ground, and a leap. */
    public static final int CUT = 1, CLEAVE = 2, FIST = 3, LEAP = 4, RUSH = 5;
    public static final int[] LANDS = {0, 13, 18, 17, 24, 9}, ENDS = {0, 26, 34, 32, 40, 46};
    /** When her blows fall, once she is let loose. */
    public static final int[] BLOWS = {9, 14, 19, 24, 34};
    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(Shade.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> SWING = SynchedEntityData.defineId(Shade.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> ACT = SynchedEntityData.defineId(Shade.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> WHEEL = SynchedEntityData.defineId(Shade.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> WILD = SynchedEntityData.defineId(Shade.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> SINK = SynchedEntityData.defineId(Shade.class, EntityDataSerializers.INT);
    private static final float[] HP = {30, 30, 90, 70, 340, 170}, SPEED = {0.44F, 0.44F, 0.46F, 0.42F, 0.34F, 0.42F}, BITE = {2.2F, 2.2F, 5.4F, 4.6F, 8.6F, 5.6F}, REACH = {1.6F, 1.6F, 2.3F, 2.1F, 4.0F, 3.2F};
    private static final int[] WAIT = {17, 17, 17, 19, 24, 26};
    /** What it still feels of a kind of harm after the wheel has turned for it once, twice, three times. */
    private static final float[] FEELS = {1, 0.55F, 0.22F, 0.04F};

    private static final class Known { int hits, step; long next; }

    private final Map<String, Known> known = new HashMap<>();
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.cursedflow.general"), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10);
    private ServerPlayer owner;
    private int left = 200, wait, alone;
    private LivingEntity prize;
    public int growth, swingAt = -99, actAge = 99, wheelAt = -99;

    public Shade(EntityType<? extends Shade> t, Level l) { super(t, l); }

    public static AttributeSupplier.Builder attributes() { return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.4).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.6).add(Attributes.SAFE_FALL_DISTANCE, 99).add(Attributes.KNOCKBACK_RESISTANCE, 0); }

    public void begin(ServerPlayer p, int kind, int life, boolean wild) {
        owner = p;
        left = life;
        entityData.set(KIND, (byte) kind);
        entityData.set(WILD, wild);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(HP[kind] + (kind == GENERAL ? 0 : Fight.data(p).level * 0.5));
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(SPEED[kind]);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(kind >= GENERAL ? 1 : kind >= TOTALITY ? 0.6 : 0.1);
        setHealth(getMaxHealth());
        refreshDimensions();
    }

    /** The two that are as tall as a house, and swing like it. */
    private boolean tall() { return kind() >= GENERAL; }
    public int left() { return left; }
    public void spend(int ticks) { left = Math.max(40, left - ticks); }

    /** At this one, with everything. */
    public void rush(LivingEntity t) {
        prize = t;
        setTarget(t);
        entityData.set(ACT, (byte) 0);
        entityData.set(ACT, (byte) RUSH);
        actAge = 0;
        getNavigation().stop();
    }

    /** Whose it is; nobody's while it is wild. */
    public LivingEntity owner() { return wild() ? null : owner; }
    public ServerPlayer caller() { return owner; }
    public int kind() { return entityData.get(KIND); }
    public boolean wild() { return entityData.get(WILD); }
    public int swings() { return entityData.get(SWING); }
    public int act() { return entityData.get(ACT); }
    public int wheel() { return entityData.get(WHEEL); }
    public int sinking() { return entityData.get(SINK); }
    /** Ticks it takes to come up out of the shadow. */
    public int rise() { return kind() == GENERAL ? 44 : kind() == RIKA ? 22 : 10; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(KIND, (byte) 0);
        b.define(SWING, (byte) 0);
        b.define(ACT, (byte) 0);
        b.define(WHEEL, (byte) 0);
        b.define(WILD, false);
        b.define(SINK, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> k) {
        super.onSyncedDataUpdated(k);
        if (k.equals(KIND)) refreshDimensions();
        if (k.equals(SWING) && entityData.get(SWING) != 0) swingAt = tickCount;
        if (k.equals(ACT)) actAge = 0;
        if (k.equals(WHEEL) && entityData.get(WHEEL) != 0) wheelAt = tickCount;
    }

    @Override protected EntityDimensions getDefaultDimensions(Pose p) { return switch (kind()) { case TOTALITY -> EntityDimensions.scalable(1.3F, 1.7F); case TIGER -> EntityDimensions.scalable(1.1F, 1.3F); case GENERAL -> EntityDimensions.scalable(1.7F, 4.6F); case RIKA -> EntityDimensions.scalable(1.5F, 3.6F); default -> EntityDimensions.scalable(0.8F, 1.1F); }; }

    /** Back into the shadow. */
    public void sink() {
        if (level().isClientSide || isRemoved() || sinking() > 0) return;
        entityData.set(SINK, kind() == GENERAL ? 30 : kind() == RIKA ? 16 : 10);
        if (kind() == RIKA) {
            playSound(CursedFlow.sound("vow"), 1.2F, 0.7F);
            return;
        }
        playSound(CursedFlow.sound("shade"), 1, kind() == GENERAL ? 0.6F : 1.3F);
        Fight.shadow((ServerLevel) level(), position(), kind() == GENERAL ? 8 : 2.6, kind() == GENERAL ? 40 : 18);
    }

    @Override
    public void tick() {
        super.tick();
        growth++;
        actAge++;
        if (level().isClientSide) return;
        if (sinking() > 0) {
            getNavigation().stop();
            entityData.set(SINK, sinking() - 1);
            if (sinking() <= 1) discard();
            return;
        }
        if (owner == null || !owner.isAlive() || owner.hasDisconnected() || owner.level() != level() || --left <= 0) {
            sink();
            return;
        }
        if (kind() == GENERAL) {
            bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
            bar.setColor(wild() ? BossEvent.BossBarColor.WHITE : BossEvent.BossBarColor.WHITE);
        }
        if (growth < rise() || !isAlive()) {
            setDeltaMovement(0, 0, 0);
            return;
        }
        LivingEntity t = getTarget();
        if (t == null || !t.isAlive() || t.distanceTo(this) > 40 || tickCount % 30 == 0 && act() == 0) setTarget(t = find());
        if (wait > 0) wait--;
        if (act() != 0) {
            go(t);
            return;
        }
        if (t == null) {
            if (wild()) { if (++alone > 200) sink(); }                                               // the ritual has nobody left in it
            else if (kind() == RIKA) {                                                               // at his side, a little behind, never between him and what he looks at
                Vec3 f = Vec3.directionFromRotation(0, owner.getYRot()), w = owner.position().subtract(f.scale(0.9)).add(new Vec3(f.z, 0, -f.x).scale(2.8));
                if (tickCount % 6 == 0 && distanceToSqr(w) > 2.2) getNavigation().moveTo(w.x, w.y, w.z, 1.1);
            } else if (distanceTo(owner) > 5 && tickCount % 6 == 0) getNavigation().moveTo(owner, 1);
            if (!wild() && distanceTo(owner) > 30) teleportTo(owner.getX(), owner.getY(), owner.getZ());
            return;
        }
        alone = 0;
        getLookControl().setLookAt(t, 40, 40);
        double far = distanceTo(t) - t.getBbWidth() / 2 - (getBbWidth() - 0.8) / 2, reach = REACH[kind()];
        if (far > reach * 0.8) {
            if (tickCount % 4 == 0) getNavigation().moveTo(t, 1.1);
            if (!tall() && far > 3 && far < 8 && onGround() && random.nextInt(kind() == TIGER ? 8 : 14) == 0) {       // a pounce
                Vec3 d = t.position().subtract(position()).multiply(1, 0, 1).normalize();
                setDeltaMovement(d.scale(kind() >= TOTALITY ? 1.05 : 0.8).add(0, 0.36, 0));
            }
        } else {
            getNavigation().stop();
            lookAt(t, 40, 40);
        }
        if (wait > 0) return;
        if (tall()) {
            int a = far > 7 && far < 18 && random.nextInt(12) == 0 ? LEAP : far <= reach ? 1 + random.nextInt(3) : 0;
            if (a == 0) return;
            entityData.set(ACT, (byte) a);
            getNavigation().stop();
            return;
        }
        if (far > reach) return;
        wait = WAIT[kind()];
        entityData.set(SWING, (byte) (entityData.get(SWING) % 100 + 1));
        LivingEntity aim = t;
        Fight.later(4, () -> {
            if (!isAlive() || !aim.isAlive() || distanceTo(aim) > reach + 2 + aim.getBbWidth() / 2) return;
            Fight.byRemade(owner, this, aim, BITE[kind()], kind() >= TOTALITY);
            playSound(CursedFlow.sound("bite"), 0.8F, kind() >= TOTALITY ? 0.8F : 1.2F);
        });
    }

    private LivingEntity find() {
        AABB b = getBoundingBox().inflate(tall() ? 32 : 18, 10, tall() ? 32 : 18);
        return level().getEntitiesOfClass(LivingEntity.class, b, q -> prey(q)).stream().min(java.util.Comparator.comparingDouble(q -> distanceToSqr(q) * (q == getTarget() ? 0.6 : 1))).orElse(null);
    }

    private boolean prey(LivingEntity q) {
        if (q == this || !q.isAlive() || q.isSpectator()) return false;
        if (!wild()) return Fight.enemy(owner, q);
        return q instanceof Player w ? !w.isCreative() : q instanceof net.minecraft.world.entity.monster.Enemy || q instanceof Shade || q instanceof Remade;
    }

    /** The big ones are slow to start, and then there is no arguing with them. */
    private void go(LivingEntity t) {
        int a = act(), lands = LANDS[a];
        if (a == RUSH) {
            LivingEntity q = prize != null && prize.isAlive() ? prize : t;
            if (q != null) {
                lookAt(q, 60, 60);
                Vec3 d = q.position().subtract(position());
                double far = d.horizontalDistance() - 1.8;
                if (far > 0.3) setDeltaMovement(d.multiply(1, 0, 1).normalize().scale(Math.min(far, 1.6)).add(0, Mth.clamp(d.y * 0.3, -0.5, 0.6), 0));
                for (int b : BLOWS) if (actAge == b && distanceTo(q) < 6.5) {
                    boolean last = b == BLOWS[BLOWS.length - 1];
                    Fight.byRemade(owner, this, q, last ? 7.6F : 2.7F, last);
                    if (!last) Fight.freezeFor(q, 7);
                    if (last) {
                        Fight.ground((ServerLevel) level(), q.position(), 46, 1.8);
                        Fight.shake((ServerLevel) level(), q.position(), 0.9);
                        playSound(CursedFlow.sound("slam"), 2, 0.7F);
                    }
                }
            }
            if (actAge >= ENDS[a]) {
                entityData.set(ACT, (byte) 0);
                wait = 16;
            }
            return;
        }
        if (t != null && actAge < lands - 4) lookAt(t, 24, 24);
        Vec3 f = Vec3.directionFromRotation(0, getYRot());
        ServerLevel l = (ServerLevel) level();
        if (a == LEAP && actAge == 9 && t != null) {
            Vec3 d = t.position().subtract(position()).multiply(1, 0, 1);
            setDeltaMovement(d.scale(1 / 13.0).add(0, 0.62, 0));
        }
        if (a != LEAP && actAge == lands - 4) setDeltaMovement(f.scale(0.55));
        if (actAge == lands - 3) playSound(CursedFlow.sound("whoosh_heavy"), 1.8F, 0.6F);
        if (actAge == lands) {
            boolean down = a >= FIST;
            Vec3 c = position().add(f.scale(a == CUT ? 1.6 : a == CLEAVE ? 3.4 : a == FIST ? 2.6 : 0.8));
            double r = a == CUT ? 4.4 : a == CLEAVE ? 2.8 : a == FIST ? 3.8 : 5.2;
            float learnt = 1 + 0.12F * Math.min(6, wheel());                                         // it learns how to hurt, too
            for (LivingEntity q : l.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r, 3.4, r), q -> wild() ? q != this && prey(q) : Fight.foe(owner, q))) {
                Vec3 d = q.position().subtract(c).multiply(1, 0, 1), out = q.position().subtract(position()).multiply(1, 0, 1).normalize();
                if (d.length() > r + q.getBbWidth() / 2 || a == CUT && out.dot(f) < 0.05 && q.distanceTo(this) > 2) continue;
                if (wild()) {
                    if (q.hurt(damageSources().mobAttack(this), (a == CLEAVE ? 17 : 13) * learnt)) {
                        q.setDeltaMovement(out.scale(a == CUT ? 1.1 : 0.7).add(0, down ? 0.7 : 0.35, 0));
                        q.hurtMarked = true;
                    }
                } else Fight.byRemade(owner, this, q, BITE[kind()] * learnt * (a == CLEAVE ? 1.35F : 1) * (q instanceof Curse || q instanceof net.minecraft.world.entity.monster.Enemy ? 1.15F : 1), true);
            }
            if (down || a == CLEAVE) {
                Fight.ground(l, c, a == LEAP ? 60 : 34, 1.8);
                playSound(CursedFlow.sound("slam"), 2, 0.6F);
                Fight.shake(l, c, a == LEAP ? 1 : 0.7);
            } else playSound(CursedFlow.sound("cleave"), 1.6F, 0.6F);
        }
        if (actAge < ENDS[a]) return;
        entityData.set(ACT, (byte) 0);
        wait = wild() ? 14 + random.nextInt(10) : WAIT[kind()] / 2;
    }

    @Override
    public boolean hurt(DamageSource by, float amount) {
        if (level().isClientSide || sinking() > 0) return false;
        if (!wild() && (by.getEntity() == owner || by.getEntity() instanceof Shade s && s.owner == owner)) return false;
        if (kind() != GENERAL) return super.hurt(by, amount);
        if (growth < rise() || by.is(net.minecraft.tags.DamageTypeTags.IS_FALL) || by.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING)) return false;
        // the wheel: whatever it has met often enough stops mattering
        String what = by.getEntity() instanceof ServerPlayer p ? Fight.how(p, by) : by.getMsgId();
        Known k = known.computeIfAbsent(what, w -> new Known());
        boolean felt = super.hurt(by, amount * FEELS[k.step]);
        if (felt && ++k.hits >= 4 + k.step * 2 && k.step < 3 && k.next <= level().getGameTime() && isAlive()) {
            k.hits = 0;
            k.step++;
            k.next = level().getGameTime() + 40;
            entityData.set(WHEEL, (byte) (wheel() + 1));
            heal(getMaxHealth() * 0.05F);
            playSound(CursedFlow.sound("wheel"), 3, 0.9F + 0.06F * k.step);
            for (ServerPlayer p : ((ServerLevel) level()).players()) if (p.distanceTo(this) < 40) p.displayClientMessage(Component.translatable("cursedflow.say.adapted", Component.translatable("cursedflow.adapt." + k.step)).withColor(0xFFD83A), true);
        }
        return felt;
    }

    /** How often the wheel has turned for this kind of harm. */
    public int knows(String what) { return known.get(what) instanceof Known k ? k.step : 0; }

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        if (kind() == GENERAL) bar.addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        bar.removePlayer(p);
    }

    @Override public void onRemovedFromLevel() { super.onRemovedFromLevel(); bar.removeAllPlayers(); }
    @Override public Component getTypeName() { return Component.translatable("entity.cursedflow." + switch (kind()) { case WHITE, BLACK -> "dog"; case TOTALITY -> "totality"; case TIGER -> "tiger"; case RIKA -> "rika"; default -> "general"; }); }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean isPushable() { return !tall() && growth > 10; }
    @Override public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance e) { return !tall() && super.canBeAffected(e); }
    @Override protected int getBaseExperienceReward() { return kind() == GENERAL && wild() ? 200 : 0; }
    @Override public boolean causeFallDamage(float d, float m, DamageSource s) { return false; }
    @Override protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource s) { return CursedFlow.sound(kind() == GENERAL ? "block" : "curse_hurt"); }
    @Override protected net.minecraft.sounds.SoundEvent getDeathSound() { return CursedFlow.sound(kind() == GENERAL ? "general" : "curse_die"); }
}
