package com.messickmedia.drownedmoon;

import java.util.function.Supplier;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(DrownedMoon.ID)
public final class DrownedMoon {
    public static final String ID = "drownedmoon";
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ID);

    static {
        for (String s : new String[]{"windup", "cut", "heavy", "dash", "sheathe", "still", "orb", "ring", "rise", "slam", "bell", "storm", "silence", "last", "drone"}) {
            SOUNDS.register(s, () -> SoundEvent.createVariableRangeEvent(id(s)));
        }
    }

    public DrownedMoon(IEventBus bus) {
        SOUNDS.register(bus);
        bus.addListener(Net::register);
        NeoForge.EVENT_BUS.register(new Power());
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }

    static SoundEvent sound(String name) {
        return net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.get(id(name));
    }
}
