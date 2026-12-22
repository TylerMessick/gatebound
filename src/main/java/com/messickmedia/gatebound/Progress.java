package com.messickmedia.gatebound;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

import com.messickmedia.gatebound.world.WorldState;

/** Server-side awakening, XP and stats. */
public final class Progress {
    private Progress() {}

    public static final int AWAKEN_CHANCE = 1000;

    public static Hunter of(ServerPlayer p) {
        return p.getData(Reg.HUNTER);
    }

    /** Rolls a rank once. The first person awakened in a world becomes the Player. */
    public static void awaken(ServerPlayer p) {
        Hunter h = of(p);
        if (h.awakened()) return;
        Rank rank = Rank.fromRoll(p.getRandom().nextInt(100));
        h.rank = rank.ordinal();
        WorldState state = WorldState.get(p.server);
        if (state.firstPlayer == null || state.firstPlayer.equals(p.getUUID())) {
            state.firstPlayer = p.getUUID();
            state.setDirty();
            h.player = true;
        }
        apply(p);
        giveDagger(p);
        sound(p, "chime");
        Net.sync(p);
        Net.notice(p, Net.AWAKEN, rank.name(), h.player ? "player" : "hunter");
    }

    /** Called on every gate entry: a hunter who is not a Player has a 1 in 1,000 chance to become one. */
    public static void rollPlayer(ServerPlayer p) {
        Hunter h = of(p);
        if (!h.awakened() || h.player || p.getRandom().nextInt(AWAKEN_CHANCE) != 0) return;
        h.player = true;
        sound(p, "chime");
        Net.sync(p);
        Net.notice(p, Net.AWAKEN, h.rankValue().name(), "player");
    }

    public static void addXp(ServerPlayer p, int amount) {
        Hunter h = of(p);
        if (!h.player) return;
        int gained = h.addXp(amount);
        if (gained > 0) {
            apply(p);
            p.setHealth(p.getMaxHealth());
            sound(p, "level_up");
            Net.notice(p, Net.LEVEL, "LEVEL UP", "Level " + h.level + "   +" + gained * 3 + " stat points (press K)");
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
        set(p.getAttribute(Attributes.MAX_HEALTH), "vitality", h.stats[Hunter.VIT] * 2.0, AttributeModifier.Operation.ADD_VALUE);
        set(p.getAttribute(Attributes.MOVEMENT_SPEED), "agility", h.stats[Hunter.AGI] * 0.02,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        set(p.getAttribute(Attributes.ATTACK_SPEED), "agility_swing", h.stats[Hunter.AGI] * 0.03,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    private static void set(AttributeInstance inst, String name, double amount, AttributeModifier.Operation op) {
        if (inst == null) return;
        inst.removeModifier(Reg.id(name));
        if (amount != 0) inst.addPermanentModifier(new AttributeModifier(Reg.id(name), amount, op));
    }

    private static void giveDagger(ServerPlayer p) {
        if (!p.getInventory().contains(new ItemStack(Reg.DAGGER.get()))) {
            ItemStack dagger = new ItemStack(Reg.DAGGER.get());
            if (!p.getInventory().add(dagger)) p.drop(dagger, false);
        }
    }

    public static void sound(ServerPlayer p, String name) {
        p.playNotifySound(Reg.sound(name), SoundSource.PLAYERS, 1.0F, 1.0F);
    }
}
