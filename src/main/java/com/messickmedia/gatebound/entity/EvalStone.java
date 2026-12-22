package com.messickmedia.gatebound.entity;

import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import com.messickmedia.gatebound.Hunter;
import com.messickmedia.gatebound.Net;
import com.messickmedia.gatebound.Progress;
import com.messickmedia.gatebound.Rank;
import com.messickmedia.gatebound.Reg;
import com.messickmedia.gatebound.Skills;
import com.messickmedia.gatebound.world.Towns;

/** The black stone. Press your hand to it and it reads the mana you woke with. */
public class EvalStone extends Entity implements GeoEntity {
    private static final EntityDataAccessor<Boolean> BUSY = SynchedEntityData.defineId(EvalStone.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(EvalStone.class, EntityDataSerializers.INT);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private UUID subject;
    private int clock;

    public EvalStone(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(BUSY, false);
        b.define(COLOR, 0xBFD8FF);
    }

    public int color() {
        return entityData.get(COLOR);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) press(p);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public void press(ServerPlayer p) {
        if (subject != null) return;
        Hunter h = Progress.of(p);
        if (h.awakened()) {
            Net.notice(p, Net.INFO, h.rankValue().name() + "-Rank " + h.typeValue().title, "The stone reads the same as before.");
            return;
        }
        subject = p.getUUID();
        clock = 0;
        entityData.set(COLOR, 0xBFD8FF);
        entityData.set(BUSY, true);
        level().playSound(null, blockPosition(), Reg.sound("measure"), SoundSource.BLOCKS, 1.6F, 1.0F);
        for (TownFolk f : level().getEntitiesOfClass(TownFolk.class, getBoundingBox().inflate(8))) f.triggerAnim("act", "present");
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel l) || subject == null) return;
        clock++;
        ServerPlayer p = l.getServer().getPlayerList().getPlayer(subject);
        if (p == null || p.level() != l || p.distanceTo(this) > 8) {
            stop();
            return;
        }
        double grow = Math.min(1, clock / 60.0);
        for (int i = 0; i < 3; i++) {
            double a = clock * 0.4 + i * 2.1;
            l.sendParticles(Skills.dust(color(), 1.0F), getX() + Math.cos(a) * (1.4 - grow * 0.7), getY() + 0.4 + grow * 1.6, getZ() + Math.sin(a) * (1.4 - grow * 0.7), 1, 0, 0, 0, 0);
        }
        if (clock == 60) {
            Progress.evaluate(p);
            Hunter h = Progress.of(p);
            Rank r = h.rankValue();
            entityData.set(COLOR, r.color & 0xFFFFFF);
            Net.notice(p, Net.EVALUATE, r.name(), h.typeValue().name());
            for (int k = 0; k < 24 + r.power * 12; k++) l.sendParticles(Skills.dust(r.color & 0xFFFFFF, 1.6F), getX(), getY() + 1.4 + k * 0.06, getZ(), 1, 0.12, 0.05, 0.12, 0);
            if (r == Rank.S) { // too much mana for the stone to measure
                Net.shake(l, position(), 20);
                l.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1.4, getZ(), 4, 0.4, 0.3, 0.4, 0);
                l.playSound(null, blockPosition(), Reg.sound("slam"), SoundSource.BLOCKS, 1.6F, 1.4F);
            }
        }
        if (clock == 180) Towns.firstGate(p);
        if (clock > 180) stop();
    }

    private void stop() {
        subject = null;
        entityData.set(BUSY, false);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar c) {
        c.add(new AnimationController<>(this, "base", 5, s -> s.setAndContinue(entityData.get(BUSY)
                ? RawAnimation.begin().thenPlayAndHold("measure") : RawAnimation.begin().thenLoop("idle"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
