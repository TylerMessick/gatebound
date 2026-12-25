package com.messickmedia.cursed;

import java.util.List;

import net.minecraft.util.RandomSource;

/** The innate techniques there are. One is given at birth and never changes, except by command. */
public final class Techniques {
    private Techniques() {}

    public static final List<String> ALL = List.of(Shrine.ID, Limitless.ID, Heaven.ID, Gamble.ID, Idle.ID, Manipulation.ID, Tides.ID, Shadows.ID, Vow.ID, Plants.ID);
    /** One in this many of those born with Limitless has the Six Eyes as well. */
    static final int EYES = 6;

    static void roll(Sorcerer s, RandomSource r) {
        s.technique = ALL.get(r.nextInt(ALL.size()));
        s.eyes = s.technique.equals(Limitless.ID) && r.nextInt(EYES) == 0;
    }
}
