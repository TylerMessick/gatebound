package com.messickmedia.gatebound;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.types.ActionAnimation;
import yesman.epicfight.gameasset.Armatures;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** The custom player animations. Basic combos are Epic Fight's own movesets for each weapon type. */
public final class Animations {
    private Animations() {}

    private static AnimationAccessor<ActionAnimation> heavy;
    private static AnimationAccessor<ActionAnimation> dodge;
    private static AnimationAccessor<ActionAnimation> point;
    private static AnimationAccessor<ActionAnimation> raise;
    private static AnimationAccessor<ActionAnimation> cleave;

    static void init(IEventBus bus) {
        bus.addListener(AnimationManager.AnimationRegistryEvent.class, e -> e.newBuilder(Gatebound.ID, builder -> {
            heavy = builder.nextAccessor("biped/fang_strike", a -> new ActionAnimation(0.08F, a, Armatures.BIPED));
            dodge = builder.nextAccessor("biped/shadow_step", a -> new ActionAnimation(0.05F, a, Armatures.BIPED));
            point = builder.nextAccessor("biped/cast_point", a -> new ActionAnimation(0.06F, a, Armatures.BIPED));
            raise = builder.nextAccessor("biped/cast_raise", a -> new ActionAnimation(0.08F, a, Armatures.BIPED));
            cleave = builder.nextAccessor("biped/cleave", a -> new ActionAnimation(0.08F, a, Armatures.BIPED));
        }));
    }

    static void heavy(LivingEntity e) {
        play(e, heavy);
    }

    static void point(LivingEntity e) {
        play(e, point);
    }

    static void raise(LivingEntity e) {
        play(e, raise);
    }

    static void cleave(LivingEntity e) {
        play(e, cleave);
    }

    static void dodge(LivingEntity e) {
        play(e, dodge);
    }

    private static void play(LivingEntity e, AnimationAccessor<ActionAnimation> anim) {
        LivingEntityPatch<?> patch = EpicFightCapabilities.getEntityPatch(e, LivingEntityPatch.class);
        if (patch != null && anim != null) patch.playAnimationSynchronized(anim, 0.0F);
    }
}
