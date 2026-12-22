package com.messickmedia.gatebound;

import net.minecraft.ChatFormatting;

/** Hunter ranks. Odds are percentages and add to 100. Power is the damage multiplier. */
public enum Rank {
    E(1, 14, ChatFormatting.GRAY, 0xFFAAAAAA), D(2, 30, ChatFormatting.WHITE, 0xFFFFFFFF),
    C(3, 30, ChatFormatting.GREEN, 0xFF6CE07A), B(4, 15, ChatFormatting.AQUA, 0xFF59E3FF),
    A(5, 10, ChatFormatting.LIGHT_PURPLE, 0xFFD08BFF), S(10, 1, ChatFormatting.GOLD, 0xFFFFC64D);

    public final int power;
    public final int odds;
    public final ChatFormatting chat;
    public final int color;

    Rank(int power, int odds, ChatFormatting chat, int color) {
        this.power = power;
        this.odds = odds;
        this.chat = chat;
        this.color = color;
    }

    /** @param roll 0..99 */
    public static Rank fromRoll(int roll) {
        int acc = 0;
        for (Rank r : values()) {
            acc += r.odds;
            if (roll < acc) return r;
        }
        return S;
    }
}
