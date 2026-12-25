package com.messickmedia.cursed.client;

import java.lang.reflect.Method;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;

import com.messickmedia.cursed.CursedFlow;

/**
 * Epic Fight brings its own body, its own punches and its own keys. Two fighting systems cannot both move the same arms, so while cursed
 * energy is on or a move runs it stands aside, and it gets everything back afterwards. The two never answer to the same key press.
 */
@EventBusSubscriber(modid = CursedFlow.ID, value = Dist.CLIENT)
final class Compat {
    private Compat() {}

    private static final boolean EPIC = ModList.get().isLoaded("epicfight");
    private static Method patch, is, vanilla, epic;
    private static boolean looked, gave;
    private static int calm;

    static boolean aside() { return gave; }

    /** The same press must not switch modes over there as well. Whoever wants both can give one of them another key. */
    private static void quiet() {
        if (!EPIC) return;
        for (KeyMapping k : Minecraft.getInstance().options.keyMappings) {
            if (!k.getName().startsWith("key.epicfight.")) continue;
            for (KeyMapping ours : new KeyMapping[]{ClientEvents.FLOW, ClientEvents.HEAVY, ClientEvents.LAUNCH, ClientEvents.DASH, ClientEvents.STEP, ClientEvents.SHEET, ClientEvents.TECH}) if (!k.isUnbound() && k.same(ours)) {
                while (k.consumeClick()) { }
                k.setDown(false);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void key(InputEvent.Key e) { if (Minecraft.getInstance().level != null) quiet(); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void before(ClientTickEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (!EPIC || mc.player == null || mc.level == null) return;
        quiet();
        if (!looked) {
            looked = true;
            try {
                patch = Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities").getMethod("getCachedLocalPlayerPatch");
                Class<?> c = Class.forName("yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch");
                is = c.getMethod("isEpicFightMode");
                vanilla = c.getMethod("toVanillaMode", boolean.class);
                epic = c.getMethod("toEpicFightMode", boolean.class);
            } catch (ReflectiveOperationException | LinkageError x) {
                patch = null;                                                                       // another version: leave it alone
            }
        }
        if (patch == null) return;
        boolean ours = Fx.self.flow() != 0 || Poses.busy(mc.player.getId()) || ClientEvents.Game.techHeld > 0 || Fx.domainTime() >= 0 || Hud.empty() && mc.player.getMainHandItem().isEmpty();
        calm = ours ? 0 : calm + 1;
        try {
            Object p = patch.invoke(null);
            if (p == null) return;
            boolean on = (Boolean) is.invoke(p);
            if (ours && on) {
                vanilla.invoke(p, true);
                gave = true;
            } else if (gave && calm > 30) {
                if (!on) epic.invoke(p, true);
                gave = false;
            }
        } catch (ReflectiveOperationException | RuntimeException x) {
            patch = null;
        }
    }
}
