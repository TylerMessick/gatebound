package com.messickmedia.gatebound.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import com.messickmedia.gatebound.Reg;
import com.messickmedia.gatebound.world.Dungeon;

/** A gate. Stand in it for a second to go through. slot = -1 until the dungeon behind it is built. */
public class GateEntity extends Entity implements GeoEntity {
    private static final EntityDataAccessor<Boolean> EXIT = SynchedEntityData.defineId(GateEntity.class, EntityDataSerializers.BOOLEAN);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Map<UUID, Integer> standing = new HashMap<>();
    public int slot = -1;
    private long born;

    public GateEntity(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(EXIT, false);
    }

    public void setExit() {
        entityData.set(EXIT, true);
    }

    public boolean isExit() {
        return entityData.get(EXIT);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl)) return;
        if (!isExit() && slot >= 0 && com.messickmedia.gatebound.world.WorldState.get(sl.getServer()).closed.contains(slot)) {
            discard();
            return;
        }
        if (born == 0) born = sl.getGameTime();
        if (!isExit() && sl.getGameTime() - born > 7L * 24000) {
            Dungeon.dungeonBreak(sl, this);
            return;
        }
        if (tickCount == 1) sl.playSound(null, blockPosition(), Reg.sound("gate_open"), SoundSource.BLOCKS, 2.0F, 1.0F);
        if (tickCount % 60 == 30) sl.playSound(null, blockPosition(), Reg.sound("gate_hum"), SoundSource.BLOCKS, 0.7F, 1.0F);
        sl.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1.7, getZ(), 2, 0.5, 0.9, 0.1, 0.3);
        if (tickCount < 30) return;
        for (ServerPlayer p : sl.players()) {
            boolean inside = p.isAlive() && !p.isSpectator() && getBoundingBox().inflate(-0.2, 0, -0.2).intersects(p.getBoundingBox());
            if (!inside) {
                standing.remove(p.getUUID());
                continue;
            }
            if (standing.merge(p.getUUID(), 1, Integer::sum) >= 20) {
                standing.remove(p.getUUID());
                if (isExit()) Dungeon.leave(p);
                else Dungeon.enter(p, this);
                return;
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        slot = tag.contains("slot") ? tag.getInt("slot") : -1;
        born = tag.getLong("born");
        if (tag.getBoolean("exit")) setExit();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("slot", slot);
        tag.putLong("born", born);
        tag.putBoolean("exit", isExit());
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "base", 0,
                s -> s.setAndContinue(RawAnimation.begin().thenPlay("open").thenLoop("idle"))));
    }

    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.5); // the model is larger than the hitbox
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
