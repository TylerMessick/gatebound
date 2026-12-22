package com.messickmedia.gatebound;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** The two custom player animations (the 3-hit combo is Epic Fight's dagger moveset). */
public final class Animations {
    private Animations() {}

    private static AnimationAccessor<ActionAnimation> heavy;
    private static AnimationAccessor<ActionAnimation> dodge;

    static void init(IEventBus bus) {
        bus.addListener(AnimationManager.AnimationRegistryEvent.class, e -> e.newBuilder(Gatebound.ID, builder -> {
            heavy = builder.nextAccessor("biped/fang_strike", a -> new ActionAnimation(0.08F, a, Armatures.BIPED));
            dodge = builder.nextAccessor("biped/shadow_step", a -> new ActionAnimation(0.05F, a, Armatures.BIPED));
        }));
    }

    static void heavy(LivingEntity e) {
        play(e, heavy);
    }

    static void dodge(LivingEntity e) {
        play(e, dodge);
    }

    private static void play(LivingEntity e, AnimationAccessor<ActionAnimation> anim) {
        LivingEntityPatch<?> patch = EpicFightCapabilities.getEntityPatch(e, LivingEntityPatch.class);
        if (patch != null && anim != null) patch.playAnimationSynchronized(anim, 0.0F);
    }
}
