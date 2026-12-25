package com.messickmedia.cursed;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;

/** What a player is as a sorcerer. Color and technique are given once and kept for life. */
public final class Sorcerer {
    public static final int OFF = 0, FISTS = 1, LEGS = 2, GUARD = 3, FULL = 4, TOP = 100, CAP = 50;

    public int level = 1, xp, points, reserves, output, control, flow, color;
    public float energy = 100;
    public String technique = "";
    /** Born with the Six Eyes: nothing is wasted, everything is seen. */
    public boolean eyes;
    /** Not kept: the state after a Black Flash, in ticks left; timed hits in a row that did not spark. */
    public int zone, close;
    /** Ticks of the jackpot left, and the number it was hit with. */
    public int jackpot, lucky;
    /** Souls he carries, and ticks left in the shape of his own. */
    public int souls = 3, form;
    /** The curses he has swallowed, by kind, and whether a technique drawn out of one is waiting to be used. */
    public final int[] curses = {2, 0, 0};
    public boolean drawn;
    /** Ten Shadows: the General has been beaten once; and what lies in his shadow. */
    public boolean tamed;
    public final net.minecraft.core.NonNullList<net.minecraft.world.item.ItemStack> shadow = net.minecraft.core.NonNullList.withSize(27, net.minecraft.world.item.ItemStack.EMPTY);
    /** Copy: the techniques Rika has eaten a piece of, and which one is ready. */
    public final java.util.List<String> copied = new java.util.ArrayList<>();
    public int pick;
    /** Whether he has picked his technique himself; his grade, 0 to 4; what he has done; and how good he is at each move. */
    public boolean chosen;
    public int rank;
    public final int[] feats = new int[Path.FEATS];
    public final int[][] mastery = new int[Kit.values().length][Kit.COUNT];
    public boolean path = true;
    public boolean dirty = true, forceFlash;

    public float max() { return 100 + 2 * level + 9 * reserves; }
    public float regen() { return max() * 0.0011F * (zone > 0 ? 2 : 1); }
    public int need() { return 30 + level * 9; }
    /** What one full-power touch of energy multiplies a blow by. */
    public float power() { return (1.7F + 0.035F * output + 0.008F * level) * (zone > 0 ? 1.2F : 1); }
    public float waste() { return (1 - 0.011F * control) * (eyes ? 0.3F : technique.equals(Limitless.ID) ? 1.15F : 1); }
    /** Until his control is good enough the energy arrives late: two impacts. */
    public boolean late() { return control < 10; }
    /** 4, 3, 2, 1, 0 = special. */
    public int grade() { return 4 - rank; }
    static int rankFor(int level) { return level > 85 ? 4 : level > 60 ? 3 : level > 40 ? 2 : level > 20 ? 1 : 0; }

    public boolean covers(boolean legs) { return flow == FULL || flow == (legs ? LEGS : FISTS); }

    public boolean gain(int amount) {
        if (level >= TOP) return false;
        xp += amount;
        int top = Path.CAP[rank];
        boolean up = false;
        while (level < top && xp >= need()) {
            xp -= need();
            level++;
            points++;
            up = true;
        }
        if (level >= top) xp = Math.min(xp, need());                                  // it waits there until he is promoted
        dirty = true;
        return up;
    }

    /** Any hue, always strong enough to burn. */
    static int randomColor(net.minecraft.util.RandomSource r) { return Mth.hsvToRgb(r.nextFloat(), 0.62F + r.nextFloat() * 0.33F, 1); }

    /** For the test film: written down and read again. */
    public static Sorcerer film(Sorcerer s, HolderLookup.Provider p) { return SAVE.read(null, SAVE.write(s, p), p); }

    static final IAttachmentSerializer<CompoundTag, Sorcerer> SAVE = new IAttachmentSerializer<>() {
        @Override
        public Sorcerer read(IAttachmentHolder holder, CompoundTag t, HolderLookup.Provider p) {
            Sorcerer s = new Sorcerer();
            s.level = Math.max(1, t.getInt("level"));
            s.xp = t.getInt("xp");
            s.points = t.getInt("points");
            s.reserves = t.getInt("reserves");
            s.output = t.getInt("output");
            s.control = t.getInt("control");
            s.color = t.getInt("color");
            s.energy = t.getFloat("energy");
            s.technique = t.getString("technique");
            s.eyes = t.getBoolean("eyes");
            s.jackpot = t.getInt("jackpot");
            s.lucky = t.getInt("lucky");
            if (t.contains("souls")) s.souls = t.getInt("souls");
            int[] c = t.getIntArray("curses");
            if (c.length == 3) System.arraycopy(c, 0, s.curses, 0, 3);
            s.drawn = t.getBoolean("drawn");
            s.tamed = t.getBoolean("tamed");
            for (String q : t.getString("copied").split(" ")) if (Vow.LENT.containsKey(q)) s.copied.add(q);
            s.pick = t.getInt("pick");
            s.chosen = t.getBoolean("chosen");
            s.rank = t.contains("rank") ? Mth.clamp(t.getInt("rank"), 0, 4) : rankFor(s.level);
            int[] f = t.getIntArray("feats");
            System.arraycopy(f, 0, s.feats, 0, Math.min(f.length, s.feats.length));
            CompoundTag m = t.getCompound("mastery");
            for (Kit k : Kit.values()) if (m.getIntArray(k.id()) instanceof int[] q && q.length == Kit.COUNT) System.arraycopy(q, 0, s.mastery[k.ordinal()], 0, Kit.COUNT);
            if (t.contains("shadow")) net.minecraft.world.ContainerHelper.loadAllItems(t.getCompound("shadow"), s.shadow, p);
            return s;
        }

        @Override
        public CompoundTag write(Sorcerer s, HolderLookup.Provider p) {
            CompoundTag t = new CompoundTag();
            t.putInt("level", s.level);
            t.putInt("xp", s.xp);
            t.putInt("points", s.points);
            t.putInt("reserves", s.reserves);
            t.putInt("output", s.output);
            t.putInt("control", s.control);
            t.putInt("color", s.color);
            t.putFloat("energy", s.energy);
            t.putString("technique", s.technique);
            t.putBoolean("eyes", s.eyes);
            t.putInt("jackpot", s.jackpot);
            t.putInt("lucky", s.lucky);
            t.putInt("souls", s.souls);
            t.putIntArray("curses", s.curses.clone());
            t.putBoolean("drawn", s.drawn);
            t.putBoolean("tamed", s.tamed);
            t.putString("copied", String.join(" ", s.copied));
            t.putInt("pick", s.pick);
            t.putBoolean("chosen", s.chosen);
            t.putInt("rank", s.rank);
            t.putIntArray("feats", s.feats.clone());
            CompoundTag m = new CompoundTag();
            for (Kit k : Kit.values()) if (java.util.Arrays.stream(s.mastery[k.ordinal()]).anyMatch(q -> q > 0)) m.putIntArray(k.id(), s.mastery[k.ordinal()].clone());
            t.put("mastery", m);
            t.put("shadow", net.minecraft.world.ContainerHelper.saveAllItems(new CompoundTag(), s.shadow, p));
            return t;
        }
    };
}
