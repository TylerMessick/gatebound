package com.messickmedia.gatebound.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** Pack hunter: bite, pounce, tail swipe. */
public class Gloomfang extends GateMonster {
    private static final Move BITE = new Move("bite", 10, 22, 0, 1.8, 20);
    private static final Move POUNCE = new Move("pounce", 13, 30, 2.5, 7.0, 80);
    private static final Move TAIL = new Move("tail", 11, 24, 0, 2.0, 70);
    private static final Move[] MOVES = {BITE, POUNCE, TAIL};

    public Gloomfang(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public int xpValue() {
        return 20;
    }

    @Override
    protected Move[] moves() {
        return MOVES;
    }

    @Override
    protected double threatRadius(Move m) {
        return m == TAIL ? 2.4 : 1.0;
    }

    @Override
    protected net.minecraft.world.phys.Vec3 threat(Move m) {
        if (m == TAIL) return position();
        if (m == POUNCE && getTarget() != null) return getTarget().position();
        return super.threat(m);
    }

    @Override
    protected void moveTick(Move m, int t) {
        if (m == BITE && t == 11) strike(2.0, 0.4, 4.0F, 0.3);
        if (m == POUNCE) {
            if (t == 13 && getTarget() != null) leapToward(getTarget().position(), 0.95, 0.38);
            if (t > 14 && t < 22) strike(0.9, 0.0, 5.0F, 0.6);
        }
        if (m == TAIL && t == 12) strike(2.2, -1.0, 3.0F, 1.0);
    }
}
