package com.messickmedia.gatebound;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

import com.messickmedia.gatebound.entity.GateMonster;

@Mod(Gatebound.ID)
public final class Gatebound {
    public static final String ID = "gatebound";

    public Gatebound(IEventBus bus) {
        Reg.ENTITIES.register(bus);
        Reg.BLOCKS.register(bus);
        Reg.ITEMS.register(bus);
        Reg.SOUNDS.register(bus);
        Reg.ATTACHMENTS.register(bus);
        Reg.TABS.register(bus);
        Animations.init(bus);
        bus.addListener(Net::register);
        bus.addListener(EntityAttributeCreationEvent.class, e -> {
            e.put(Reg.GLOOMFANG.get(), GateMonster.attributes(24, 0.30, 2).build());
            e.put(Reg.HOLLOWMAW.get(), GateMonster.attributes(200, 0.27, 6).build());
            e.put(Reg.TOWNFOLK.get(), com.messickmedia.gatebound.entity.Arbiter.attributes().build());
            e.put(Reg.SENTINEL.get(), com.messickmedia.gatebound.entity.Arbiter.attributes().build());
            e.put(Reg.ARBITER.get(), com.messickmedia.gatebound.entity.Arbiter.attributes().build());
        });
        NeoForge.EVENT_BUS.register(new ServerEvents());
    }
}
