package com.messickmedia.gatebound.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

import com.messickmedia.gatebound.Hunter;
import com.messickmedia.gatebound.Net;
import com.messickmedia.gatebound.Reg;

/** What the client knows: its own hunter data and the window being shown. */
public final class ClientState {
    private ClientState() {}

    public static Hunter hunter = new Hunter();
    public static Net.Notice notice;
    public static long noticeStart;
    public static int noticeLength;
    public static long shakeUntil;
    public static float mana;
    private static final long[] READY = new long[2];

    public static void mana(Net.Mana m) {
        mana = m.mana();
        long now = System.currentTimeMillis();
        READY[0] = now + m.cd1() * 50L;
        READY[1] = now + m.cd2() * 50L;
    }

    /** Milliseconds until a skill is ready. */
    public static long wait(int slot) {
        return Math.max(0, READY[slot] - System.currentTimeMillis());
    }

    public static void sync(CompoundTag tag) {
        Hunter.CODEC.parse(NbtOps.INSTANCE, tag).result().ifPresent(h -> {
            hunter = h;
        });
    }

    private static boolean big(Net.Notice n) {
        return n.kind() == Net.AWAKEN || n.kind() == Net.EVALUATE;
    }

    public static void notice(Net.Notice n) {
        if (n.kind() == Net.SHAKE) {
            shakeUntil = System.currentTimeMillis() + 700;
            return;
        }
        if (n.kind() == Net.OFFER) {
            Minecraft.getInstance().setScreen(new OfferScreen());
            return;
        }
        // an awakening window is not replaced by smaller messages
        if (notice != null && big(notice) && !big(n) && System.currentTimeMillis() - noticeStart < noticeLength) return;
        notice = n;
        noticeStart = System.currentTimeMillis();
        noticeLength = big(n) ? 7000 : n.kind() == Net.INFO ? 2500 : 4500;
        if (n.kind() == Net.QUEST) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(Reg.sound("chime"), 1.2F));
    }
}
