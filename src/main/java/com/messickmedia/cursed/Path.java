package com.messickmedia.cursed;

import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.network.PacketDistributor;

import com.messickmedia.cursed.Tech.State;
import com.messickmedia.cursed.curse.Curse;

/** Getting better. Every move grows by being used and by landing; and a grade is something one is given for what one has done. */
public final class Path {
    private Path() {}

    /** What a move needs in all to reach II, III, IV and V. */
    public static final int[] NEEDS = {40, 130, 320, 700};
    /** What is counted: curses, Gaunts, Bellows, Black Flashes, curses beaten in his own domain. */
    public static final int CURSES = 0, GAUNTS = 1, BELLOWS = 2, FLASHES = 3, REALM = 4, FEATS = 5;
    /** No level beyond this before the next grade. */
    public static final int[] CAP = {20, 40, 60, 85, 100};
    /** For the next grade: curses, Gaunts, Bellows, Black Flashes, beaten in his domain; how many moves, and how good. */
    public static final int[][] TRIAL = {{15, 0, 0, 0, 0, 1, 2}, {40, 10, 0, 1, 0, 2, 3}, {90, 20, 5, 5, 0, 2, 4}, {180, 40, 20, 12, 10, 1, 5}};

    /** 1 to 5. */
    public static int level(int xp) {
        int n = 1;
        for (int q : NEEDS) if (xp >= q) n++;
        return n;
    }

    /** The movesets that belong to a technique. */
    public static List<Kit> kits(String technique) {
        return switch (technique) {
            case Shrine.ID -> List.of(Kit.SHRINE);
            case Limitless.ID -> List.of(Kit.LIMITLESS, Kit.SIX_EYES);
            case Heaven.ID -> List.of(Kit.HEAVENLY, Kit.HEAVENLY_ARMED);
            case Gamble.ID -> List.of(Kit.LOVE_TRAIN);
            case Idle.ID -> List.of(Kit.IDLE);
            case Manipulation.ID -> List.of(Kit.MANIPULATION);
            case Tides.ID -> List.of(Kit.TIDES);
            case Shadows.ID -> List.of(Kit.TEN_SHADOWS, Kit.TEN_SHADOWS_DEEP);
            case Vow.ID -> List.of(Kit.COPY, Kit.COPY_WHOLE);
            case Plants.ID -> List.of(Kit.PLANTS);
            default -> List.of();
        };
    }

    /** Six Eyes or not is not up to him: he only sees the moveset that is his. */
    static List<Kit> his(Sorcerer s) { return s.technique.equals(Limitless.ID) ? List.of(s.eyes ? Kit.SIX_EYES : Kit.LIMITLESS) : kits(s.technique); }

    static int level(Sorcerer s, Kit k, int slot) { return level(s.mastery[k.ordinal()][slot]); }

    /** What he has of it already: cost and waiting go down by a twentieth a level. */
    static float ease(Sorcerer s, Kit k, int slot) { return 1 - 0.05F * (level(s, k, slot) - 1); }

    // ---------------------------------------------------------------- moves
    static void cast(ServerPlayer p, State st, Kit k, int slot) {
        st.kit = k;
        st.slot = slot;
        st.cast = p.level().getGameTime();
        st.landed = 0;
        grow(p, k, slot, 1 + k.cooldown[slot] / 170);
    }

    private static boolean fresh(ServerPlayer p, State st) { return st.kit != null && p.level().getGameTime() - st.cast < 260; }

    /** Everything he deals with a technique goes through here on its way. */
    static float dealt(ServerPlayer p, float damage) {
        State st = Tech.state(p);
        if (!fresh(p, st)) return damage;
        int n = level(Fight.data(p), st.kit, st.slot);
        if (st.landed++ < 6) grow(p, st.kit, st.slot, 1 + (st.landed == 1 ? st.kit.cooldown[st.slot] / 170 : 0));
        if (n == 5 && st.landed == 1) {                                                              // mastered: it comes back sooner when it hits
            int o = st.kit.ordinal();
            st.ready[o][st.slot] -= st.full[o][st.slot] / 4;
            st.dirty = true;
        }
        return damage * (1 + 0.05F * (n - 1));
    }

    static void grow(ServerPlayer p, Kit k, int slot, int much) {
        Sorcerer s = Fight.data(p);
        int[] m = s.mastery[k.ordinal()];
        int was = level(m[slot]);
        if (was == 5) return;
        m[slot] += much;
        s.path = true;
        int n = level(m[slot]);
        if (n == was) return;
        p.displayClientMessage(Component.translatable(n == 5 ? "cursedflow.mastered" : "cursedflow.better", name(k, slot), Component.translatable("cursedflow.roman." + n)).withColor(k.color), false);
        Fight.snd(p.serverLevel(), p.position(), "level", 0.7, 1 + 0.08 * n);
        trial(p);
    }

    public static Component name(Kit k, int slot) { return Component.translatable("cursedflow.move." + k.id() + "." + slot + (k == Kit.COPY_WHOLE && slot == 0 ? ".0" : "")); }

    // ---------------------------------------------------------------- grades
    static void exorcised(ServerPlayer p, LivingEntity t) {
        Sorcerer s = Fight.data(p);
        if (!(t instanceof Curse c) || c.owner() != null) return;
        s.feats[CURSES]++;
        if (c.kind() == 1) s.feats[GAUNTS]++;
        if (c.kind() == 2) s.feats[BELLOWS]++;
        if (Tech.home(p)) s.feats[REALM]++;
        s.path = true;
        trial(p);
    }

    static void flashed(ServerPlayer p) {
        Fight.data(p).feats[FLASHES]++;
        Fight.data(p).path = true;
        trial(p);
    }

    static int good(Sorcerer s, int level) {
        int n = 0;
        for (Kit k : his(s)) for (int i = 0; i < Kit.COUNT; i++) if (level(s, k, i) >= level) n++;
        return n;
    }

    /** What he still owes for the next grade. Someone without energy is not asked for Black Flashes. */
    static boolean passed(Sorcerer s) {
        if (s.rank >= 4 || s.level < CAP[s.rank]) return false;
        int[] t = TRIAL[s.rank];
        for (int i = 0; i < FEATS; i++) if (s.feats[i] < t[i] && !(s.technique.equals(Heaven.ID) && (i == FLASHES || i == REALM))) return false;
        return good(s, t[6]) >= t[5];
    }

    static void trial(ServerPlayer p) {
        Sorcerer s = Fight.data(p);
        if (!passed(s)) return;
        s.rank++;
        s.points += 3;
        s.energy = s.max();
        s.dirty = s.path = true;
        Fight.body(p, s);
        p.setHealth(p.getMaxHealth());
        p.connection.send(new ClientboundSetTitlesAnimationPacket(8, 60, 16));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("cursedflow.promoted.sub", CAP[s.rank]).withColor(0xC9CED8)));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("cursedflow.promoted", Component.translatable("cursedflow.grade." + s.grade())).withColor(s.color)));
        Fight.snd(p.serverLevel(), p.position(), "bell", 1.4, 1);
        Net.cue(p.serverLevel(), Net.RING, 0, p.position().add(0, 0.1, 0), 7, 0, 0, 16, s.color);
        Net.cue(p.serverLevel(), Net.SHAKE, 0, p.position(), 0.5, 0, 0, 0, 0);
    }

    /** Curses are drawn to strength: where a strong sorcerer is, stronger ones come. */
    public static void meet(Curse c) {
        if (c.owner() != null || !(c.level().getNearestPlayer(c, 96) instanceof ServerPlayer p) || Fight.FILM) return;
        int n = Fight.data(p).rank;
        if (n == 0) return;
        var h = c.getAttribute(Attributes.MAX_HEALTH);
        var d = c.getAttribute(Attributes.ATTACK_DAMAGE);
        h.addOrReplacePermanentModifier(new AttributeModifier(CursedFlow.id("rank"), 0.40 * n, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        if (d != null) d.addOrReplacePermanentModifier(new AttributeModifier(CursedFlow.id("rank"), 0.18 * n, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        c.setHealth(c.getMaxHealth());
    }

    // ---------------------------------------------------------------- the first choice
    /** Once. After that only a command changes it. */
    static void choose(ServerPlayer p, int which) {
        Sorcerer s = Fight.data(p);
        if (s.chosen || which < 0 || which >= Techniques.ALL.size()) return;
        String t = Techniques.ALL.get(which);
        if (!t.equals(s.technique)) {
            Tech.leave(p);
            s.technique = t;
            s.eyes = t.equals(Limitless.ID) && p.getRandom().nextInt(Techniques.EYES) == 0;
            s.jackpot = s.form = 0;
        }
        s.chosen = true;
        s.flow = 0;
        s.dirty = s.path = true;
        Fight.body(p, s);
        Tech.refresh(p);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, Net.look(p, s));
        p.displayClientMessage(Component.translatable(s.eyes ? "cursedflow.chosen.eyes" : "cursedflow.chosen", Component.translatable("cursedflow.kit." + t)).withColor(his(s).get(0).color), false);
        Fight.snd(p.serverLevel(), p.position(), "ignite", 1, 0.8);
        Fight.snd(p.serverLevel(), p.position(), "level", 1, 0.8);
    }

    static void tell(ServerPlayer p) {
        Sorcerer s = Fight.data(p);
        if (!s.path) return;
        s.path = false;
        List<Kit> k = his(s);
        int[] kits = new int[k.size()], m = new int[k.size() * Kit.COUNT];
        for (int i = 0; i < kits.length; i++) {
            kits[i] = k.get(i).ordinal();
            System.arraycopy(s.mastery[kits[i]], 0, m, i * Kit.COUNT, Kit.COUNT);
        }
        PacketDistributor.sendToPlayer(p, new Net.Way(s.chosen, Techniques.ALL.indexOf(s.technique), s.rank, s.feats.clone(), kits, m));
    }
}
