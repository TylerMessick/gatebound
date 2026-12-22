package com.messickmedia.gatebound;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Everything saved about one person. rank = -1 means the stone has not read them yet. player = has the System. */
public final class Hunter {
    public static final int LEVEL_CAP = 10;
    public static final int STR = 0, AGI = 1, VIT = 2, SEN = 3, INT = 4;
    public static final String[] STATS = {"Strength", "Agility", "Vitality", "Sense", "Intelligence"};

    public int rank = -1;
    public int type = -1;
    public boolean player;
    public int level = 1;
    public int xp;
    public int points;
    public final int[] stats = new int[5];

    public boolean awakened() {
        return rank >= 0;
    }

    public HunterClass typeValue() {
        return HunterClass.values()[Math.max(0, type)];
    }

    public int maxMana() {
        return typeValue().mana + 10 * stats[INT];
    }

    public Rank rankValue() {
        return Rank.values()[Math.max(0, rank)];
    }

    public static int xpToNext(int level) {
        return 30 + 15 * level;
    }

    /** Adds XP to a Player and returns the number of levels gained. */
    public int addXp(int amount) {
        if (!player) return 0;
        int gained = 0;
        xp += amount;
        while (level < LEVEL_CAP && xp >= xpToNext(level)) {
            xp -= xpToNext(level);
            level++;
            points += 3;
            gained++;
        }
        if (level >= LEVEL_CAP) xp = 0;
        return gained;
    }

    public boolean spend(int stat) {
        if (!player || points <= 0 || stat < 0 || stat >= stats.length) return false;
        points--;
        stats[stat]++;
        return true;
    }

    public static final Codec<Hunter> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("rank").forGetter(h -> h.rank),
            Codec.INT.optionalFieldOf("type", 0).forGetter(h -> h.type),
            Codec.BOOL.fieldOf("player").forGetter(h -> h.player),
            Codec.INT.fieldOf("level").forGetter(h -> h.level),
            Codec.INT.fieldOf("xp").forGetter(h -> h.xp),
            Codec.INT.fieldOf("points").forGetter(h -> h.points),
            Codec.INT.listOf().fieldOf("stats").forGetter(h -> java.util.Arrays.stream(h.stats).boxed().toList())
    ).apply(i, (rank, type, player, level, xp, points, stats) -> {
        Hunter h = new Hunter();
        h.rank = rank;
        h.type = rank < 0 ? -1 : type;
        h.player = player;
        h.level = level;
        h.xp = xp;
        h.points = points;
        for (int k = 0; k < Math.min(5, stats.size()); k++) h.stats[k] = stats.get(k);
        return h;
    }));
}
