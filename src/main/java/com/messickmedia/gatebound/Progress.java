package com.messickmedia.gatebound;

import java.util.List;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;


/** Server-side awakening, XP and stats. */
public final class Progress {
    private Progress() {}

    public static final int AWAKEN_CHANCE = 1000;

    public static Hunter of(ServerPlayer p) {
        return p.getData(Reg.HUNTER);
    }

    /** The evaluation stone's verdict: a rank and a class, once, for life. */
    public static void evaluate(ServerPlayer p) {
        Hunter h = of(p);
        if (h.awakened()) return;
        h.rank = Rank.fromRoll(p.getRandom().nextInt(100)).ordinal();
        h.type = p.getRandom().nextInt(HunterClass.values().length);
        apply(p);
        p.setHealth(p.getMaxHealth());
        Skills.refill(p);
        give(p, new ItemStack(Reg.weapon(h.typeValue())));
        give(p, license(p, h));
        Net.sync(p);
    }

    private static ItemStack license(ServerPlayer p, Hunter h) {
        ItemStack card = new ItemStack(Reg.LICENSE.get());
        card.set(DataComponents.CUSTOM_NAME, Component.literal("Hunter License").withStyle(s -> s.withItalic(false).withColor(0xECC868)));
        card.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal(p.getGameProfile().getName()).withStyle(s -> s.withItalic(false).withColor(0xFFFFFF)),
                Component.literal(h.rankValue().name() + "-Rank " + h.typeValue().title).withStyle(s -> s.withItalic(false).withColor(h.rankValue().color & 0xFFFFFF)))));
        return card;
    }

    /** The System chooses someone: from here on they level. */
    public static void becomePlayer(ServerPlayer p) {
        Hunter h = of(p);
        if (!h.awakened() || h.player) return;
        h.player = true;
        apply(p);
        p.setHealth(p.getMaxHealth());
        sound(p, "chime");
        Net.sync(p);
        Net.notice(p, Net.AWAKEN, h.rankValue().name(), "player");
    }

    /** The other way in: every gate entry has a 1 in 1,000 chance to wake the System in a hunter. */
    public static void rollPlayer(ServerPlayer p) {
        if (!of(p).player && p.getRandom().nextInt(AWAKEN_CHANCE) == 0) becomePlayer(p);
    }

    public static void addXp(ServerPlayer p, int amount) {
        Hunter h = of(p);
        if (!h.player) return;
        int gained = h.addXp(amount);
        if (gained > 0) {
            apply(p);
            p.setHealth(p.getMaxHealth());
            sound(p, "level_up");
            Net.notice(p, Net.LEVEL, "LEVEL UP", "Level " + h.level + "   +" + gained * 3 + " stat points (press H)");
        }
        Net.sync(p);
    }

    public static void spend(ServerPlayer p, int stat) {
        if (of(p).spend(stat)) {
            apply(p);
            Net.sync(p);
        }
    }

    /** Re-applies the attribute bonuses from stats. */
    public static void apply(ServerPlayer p) {
        Hunter h = of(p);
        set(p.getAttribute(Attributes.MAX_HEALTH), "vitality", h.stats[Hunter.VIT] * 2.0 + (h.awakened() ? h.typeValue().health : 0) + (Reg.wears(p, Reg.BAND.get()) ? 6 : 0), AttributeModifier.Operation.ADD_VALUE);
        set(p.getAttribute(Attributes.MOVEMENT_SPEED), "agility", h.stats[Hunter.AGI] * 0.02 + (Reg.wears(p, Reg.CHARM.get()) ? 0.08 : 0),
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        set(p.getAttribute(Attributes.ATTACK_SPEED), "agility_swing", h.stats[Hunter.AGI] * 0.03,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    private static void set(AttributeInstance inst, String name, double amount, AttributeModifier.Operation op) {
        if (inst == null) return;
        inst.removeModifier(Reg.id(name));
        if (amount != 0) inst.addPermanentModifier(new AttributeModifier(Reg.id(name), amount, op));
    }

    static void give(ServerPlayer p, ItemStack stack) {
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }

    public static void sound(ServerPlayer p, String name) {
        p.playNotifySound(Reg.sound(name), SoundSource.PLAYERS, 1.0F, 1.0F);
    }
}
