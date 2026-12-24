package com.messickmedia.cursed;

/** Every strike. Times are ticks and match tools/moves.py; the build checks that. */
public enum Move {
    //            hit next len  dmg  reach arc  lunge  back  up   stop limb
    JAB          (4, 8, 13, 3.0F, 3.4, 45, 0.22, 0.10, 0.00, 2, 'H'),
    CROSS        (4, 9, 15, 4.0F, 3.6, 45, 0.34, 0.18, 0.00, 3, 'H'),
    HOOK         (5, 10, 16, 4.5F, 3.2, 75, 0.20, 0.14, 0.00, 3, 'H'),
    BODY         (5, 10, 16, 5.0F, 3.2, 50, 0.30, 0.12, 0.12, 4, 'H'),
    FINISH       (7, 18, 24, 8.0F, 3.9, 60, 0.62, 1.05, 0.34, 7, 'H'),
    HEAVY        (12, 24, 32, 12.0F, 4.4, 50, 0.95, 1.55, 0.30, 9, 'H'),
    LAUNCH       (8, 16, 22, 6.0F, 3.2, 60, 0.20, 0.06, 0.92, 5, 'H'),
    DASH         (7, 16, 21, 7.0F, 3.4, 60, 1.15, 0.75, 0.30, 5, 'L'),
    SLAM         (7, 18, 26, 9.0F, 4.2, 180, 0.00, 0.40, 0.55, 6, 'H'),
    LOWKICK      (5, 9, 15, 3.8F, 3.5, 70, 0.20, 0.10, 0.00, 3, 'L'),
    KICK         (6, 12, 18, 5.5F, 3.8, 95, 0.28, 0.42, 0.10, 4, 'L'),
    BACKKICK     (8, 15, 22, 7.0F, 4.1, 45, 0.40, 0.95, 0.16, 5, 'L'),
    AXE          (10, 20, 26, 9.5F, 3.8, 55, 0.50, 0.25, -0.60, 7, 'L'),
    CUT1         (5, 9, 16, 5.0F, 3.9, 95, 0.28, 0.12, 0.00, 3, 'B'),
    CUT2         (5, 9, 16, 5.0F, 3.9, 95, 0.28, 0.16, 0.00, 3, 'B'),
    CUT3         (9, 18, 25, 10.0F, 4.4, 45, 0.55, 0.55, 0.30, 7, 'B');

    public static final Move[] HANDS = {JAB, CROSS, HOOK, BODY, FINISH}, FEET = {LOWKICK, KICK, BACKKICK, AXE}, BLADE = {CUT1, CUT2, CUT3};

    public final int hit, next, length, stop;
    public final float damage;
    public final double reach, arc, lunge, back, up;
    public final char limb;

    Move(int hit, int next, int length, float damage, double reach, double arc, double lunge, double back, double up, int stop, char limb) {
        this.hit = hit;
        this.next = next;
        this.length = length;
        this.damage = damage;
        this.reach = reach;
        this.arc = arc;
        this.lunge = lunge;
        this.back = back;
        this.up = up;
        this.stop = stop;
        this.limb = limb;
    }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
}
