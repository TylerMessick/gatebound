package com.messickmedia.cursed;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Heavenly Restriction: born without a drop of cursed energy, and with a body to make up for it. */
public final class Heaven {
    private Heaven() {}

    public static final String ID = "heavenly";

    public static boolean has(Player p) { return ID.equals(Fight.data(p).technique); }

    /** What looks for energy does not find him: curses, and the sure hit of a domain. */
    public static boolean unseen(LivingEntity e) { return e instanceof Player p && has(p); }
}
