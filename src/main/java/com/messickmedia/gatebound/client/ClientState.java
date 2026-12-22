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

    public static void sync(CompoundTag tag) {
        Hunter.CODEC.parse(NbtOps.INSTANCE, tag).result().ifPresent(h -> {
            hunter = h;
        });
    }

    public static void notice(Net.Notice n) {
        if (n.kind() == Net.SHAKE) {
            shakeUntil = System.currentTimeMillis() + 700;
            return;
        }
        // an awakening window is not replaced by smaller messages
        if (notice != null && notice.kind() == Net.AWAKEN && n.kind() != Net.AWAKEN && System.currentTimeMillis() - noticeStart < noticeLength) return;
        notice = n;
        noticeStart = System.currentTimeMillis();
        noticeLength = n.kind() == Net.AWAKEN ? 8000 : n.kind() == Net.INFO ? 2500 : 4500;
        if (n.kind() == Net.QUEST) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(Reg.sound("chime"), 1.2F));
    }
}
