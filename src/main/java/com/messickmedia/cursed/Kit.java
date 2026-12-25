package com.messickmedia.cursed;

/** A moveset: seven moves on seven keys. Which one a player has depends on his technique and on what he was born with or holds. */
public enum Kit {
    //            color     levels                         cooldowns                              costs
    SHRINE      (0xFF141E, "1 3 5 12 25 60 40",          "14 70 80 140 360 700 1800",           "7 20 22 26 45 90 130"),
    LIMITLESS   (0x4A8CFF, "1 3 10 25 8 40 60",          "90 70 240 170 60 320 900",            "18 16 12 40 14 60 110"),
    SIX_EYES    (0x7FD4FF, "1 15 5 8 35 70 50",          "50 220 10 24 340 900 1800",           "40 60 4 14 110 180 130"),
    HEAVENLY    (0xC9D2DE, "1 3 8 12 20 5 50",           "50 90 120 160 180 14 1100",           "12 20 18 20 24 10 80"),
    HEAVENLY_ARMED(0xE8EDF4, "1 3 10 14 1 25 60",        "60 90 130 160 5 220 1400",            "14 22 20 22 0 32 90"),
    LOVE_TRAIN  (0xFFB52E, "1 3 6 12 20 30 40",          "26 90 160 130 170 340 1500",          "9 20 16 24 28 46 100"),
    IDLE        (0x86A4FF, "1 4 7 10 18 28 45",          "34 60 320 220 260 320 1700",          "10 15 32 18 34 36 125"),
    MANIPULATION(0x7A4BD8, "1 4 1 2 10 25 45",          "30 90 30 70 200 420 1300",            "9 18 6 12 22 58 95"),
    TIDES       (0x3FA9E0, "1 4 8 12 18 26 45",          "28 70 180 110 170 400 1700",          "9 15 20 20 24 55 125"),
    TEN_SHADOWS (0x6C82D8, "1 3 6 10 14 24 45",         "120 80 90 150 280 400 1700",         "10 16 13 21 20 50 125"),
    TEN_SHADOWS_DEEP(0x9AA6E8, "20 16 5 28 2 30 60",    "420 210 90 300 10 420 2600",         "34 26 11 34 0 48 150"),
    COPY        (0xC9A6FF, "1 4 8 6 3 15 45",            "40 100 200 260 200 2400 1800",       "9 17 22 26 15 30 130"),
    COPY_WHOLE  (0xE2CCFF, "1 6 8 6 1 20 45",            "90 120 90 260 170 480 1800",         "14 22 22 26 20 58 130"),
    PLANTS      (0xA8D672, "1 3 6 8 12 22 45",           "36 80 95 280 130 420 1700",          "9 14 18 22 14 48 125");

    public static final int COUNT = 7;
    public final int color;
    public final int[] level, cooldown, cost;

    Kit(int color, String level, String cooldown, String cost) {
        this.color = color;
        this.level = ints(level);
        this.cooldown = ints(cooldown);
        this.cost = ints(cost);
    }

    private static int[] ints(String s) { return java.util.Arrays.stream(s.split(" ")).mapToInt(Integer::parseInt).toArray(); }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

    static Kit of(net.minecraft.world.entity.player.Player p, Sorcerer s) {
        return switch (s.technique) {
            case Shrine.ID -> SHRINE;
            case Limitless.ID -> s.eyes ? SIX_EYES : LIMITLESS;
            case Heaven.ID -> Heaven.tool(p.getMainHandItem()) ? HEAVENLY_ARMED : HEAVENLY;
            case Gamble.ID -> LOVE_TRAIN;
            case Idle.ID -> IDLE;
            case Shadows.ID -> p.isShiftKeyDown() ? TEN_SHADOWS_DEEP : TEN_SHADOWS;
            case Tides.ID -> TIDES;
            case Plants.ID -> PLANTS;
            case Vow.ID -> p instanceof net.minecraft.server.level.ServerPlayer q && Vow.whole(q) ? COPY_WHOLE : COPY;
            case Manipulation.ID -> MANIPULATION;
            default -> null;
        };
    }
}
