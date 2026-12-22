package com.messickmedia.gatebound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.EnumMap;

import org.junit.jupiter.api.Test;

class RankTest {
    @Test
    void oddsMatchTheDesign() {
        EnumMap<Rank, Integer> count = new EnumMap<>(Rank.class);
        for (int i = 0; i < 100; i++) count.merge(Rank.fromRoll(i), 1, Integer::sum);
        assertEquals(1, count.get(Rank.S));
        assertEquals(10, count.get(Rank.A));
        assertEquals(15, count.get(Rank.B));
        assertEquals(30, count.get(Rank.C));
        assertEquals(30, count.get(Rank.D));
        assertEquals(14, count.get(Rank.E));
    }

    @Test
    void playersLevelToTheCapAndHuntersDoNot() {
        Hunter player = new Hunter();
        player.player = true;
        assertEquals(9, player.addXp(100000));
        assertEquals(27, player.points);
        Hunter hunter = new Hunter();
        assertEquals(0, hunter.addXp(100000));
        assertFalse(hunter.spend(0));
    }
}
