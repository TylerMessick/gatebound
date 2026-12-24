package com.messickmedia.cursed;

import java.util.List;

import net.minecraft.util.RandomSource;

/** The innate techniques there are. One is given at birth and never changes, except by command. */
public final class Techniques {
    private Techniques() {}

    public static final List<String> ALL = List.of(Shrine.ID);

    static String roll(RandomSource r) { return ALL.get(r.nextInt(ALL.size())); }
}
