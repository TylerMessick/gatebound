package com.messickmedia.gatebound.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import com.messickmedia.gatebound.Hunter;
import com.messickmedia.gatebound.HunterClass;
import com.messickmedia.gatebound.Net;
import com.messickmedia.gatebound.Rank;

/** The System's on-screen pieces: status plate, banners and the awakening window. */
public final class Hud {
    private Hud() {}

    static final int PANEL = 0xD0060D1C, EDGE = 0xFF4FB8FF, SOFT = 0xFF8FA6C8, TEXT = 0xFFE4F3FF;

    static final int GOLD = 0xFFC8973C;

    private static void bar(GuiGraphics g, int x, int y, int w, int h, float f, int color, int shine) {
        g.fill(x, y, x + w, y + h, 0xFF101828);
        int e = (int) (w * Math.max(0, Math.min(1, f)));
        g.fill(x, y, x + e, y + h, color);
        if (h > 2) g.fill(x, y, x + e, y + 1, shine);
    }

    /** Blue is the System, which only Players see. Gold is the Hunters Association. */
    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        frame(g, x, y, w, h, ClientState.hunter.player ? EDGE : GOLD);
    }

    static void frame(GuiGraphics g, int x, int y, int w, int h, int EDGE) {
        g.fill(x, y, x + w, y + h, PANEL);
        g.fill(x - 1, y - 1, x + w + 1, y, EDGE);
        g.fill(x - 1, y + h, x + w + 1, y + h + 1, EDGE);
        g.fill(x - 1, y, x, y + h, EDGE & 0x80FFFFFF);
        g.fill(x + w, y, x + w + 1, y + h, EDGE & 0x80FFFFFF);
        for (int cx : new int[]{x - 3, x + w - 5}) {
            g.fill(cx, y - 3, cx + 8, y - 1, TEXT);
            g.fill(cx, y + h + 1, cx + 8, y + h + 3, TEXT);
        }
    }

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        Hunter h = ClientState.hunter;
        Font font = mc.font;
        boolean covered = ClientState.notice != null && (ClientState.notice.kind() == Net.EVALUATE || ClientState.notice.kind() == Net.AWAKEN);
        if (h.awakened() && !covered) {
            Rank r = h.rankValue();
            HunterClass c = h.typeValue();
            int w = 132, y = 12;
            frame(g, 8, 8, w, h.player ? 50 : 46, h.player ? EDGE : GOLD);
            g.drawString(font, r.name() + "-Rank " + c.title, 13, y, r.color);
            if (h.player) {
                String lv = "LV " + h.level;
                g.drawString(font, lv, 8 + w - 5 - font.width(lv), y, TEXT);
            }
            y += 11;
            bar(g, 13, y, w - 10, 4, ClientState.mana / h.maxMana(), 0xFF2F8CFF, 0xFF8FD0FF);
            y += 6;
            if (h.player) {
                bar(g, 13, y, w - 10, 2, h.level >= Hunter.LEVEL_CAP ? 1 : (float) h.xp / Hunter.xpToNext(h.level), 0xFFE0B040, 0xFFFFE08A);
                y += 4;
            }
            for (int i = 0; i < 2; i++) {
                HunterClass.Skill s = c.skills[i];
                String key = (i == 0 ? ClientSetup.SKILL1 : ClientSetup.SKILL2).getTranslatedKeyMessage().getString().toUpperCase();
                float left = Math.min(1, ClientState.wait(i) / (s.cooldown() * 50F));
                boolean ready = left <= 0 && ClientState.mana >= s.mana();
                g.fill(13, y, 24, y + 9, ready ? c.color | 0xFF000000 : 0xFF2A3348);
                g.drawCenteredString(font, key, 19, y + 1, ready ? 0xFFFFFFFF : SOFT);
                g.drawString(font, s.name(), 28, y + 1, ready ? TEXT : 0xFF6C7A94);
                if (left > 0) g.fill(28, y + 9, 28 + (int) ((w - 26) * left), y + 10, c.color | 0xFF000000);
                y += 11;
            }
            if (h.player && h.points > 0) g.drawString(font, h.points + " stat points (" + ClientSetup.STATUS.getTranslatedKeyMessage().getString().toUpperCase() + ")", 9, 66, 0xFFFFD36B);
        }
        banner(g, font);
    }

    private static void banner(GuiGraphics g, Font font) {
        Net.Notice n = ClientState.notice;
        if (n == null) return;
        long t = System.currentTimeMillis() - ClientState.noticeStart;
        if (t > ClientState.noticeLength) {
            ClientState.notice = null;
            return;
        }
        int cx = g.guiWidth() / 2;
        float open = Math.min(1.0F, t / 250.0F) * Math.min(1.0F, (ClientState.noticeLength - t) / 250.0F);
        if (n.kind() == Net.EVALUATE) {
            reading(g, font, n, t, open);
            return;
        }
        if (n.kind() == Net.AWAKEN) {
            int w = 230, ht = 118, y = g.guiHeight() / 2 - 80;
            panel(g, cx - w / 2, y + (int) (ht * (1 - open) / 2), w, Math.max(1, (int) (ht * open)));
            if (open < 1) return;
            g.drawCenteredString(font, "[ SYSTEM ]", cx, y + 8, EDGE);
            line(g, font, "You have met the conditions.", cx, y + 28, t, 500);
            line(g, font, "Welcome, Player.", cx, y + 44, t, 1500);
            line(g, font, "From now on you can level up.", cx, y + 60, t, 2500);
            line(g, font, "Kills and dungeons give XP.", cx, y + 76, t, 3700);
            line(g, font, "Spend points in the status window.", cx, y + 92, t, 4700);
            return;
        }
        int w = Math.max(170, Math.max(font.width(n.title()), font.width(n.body())) + 24);
        int y = n.kind() == Net.INFO ? g.guiHeight() - 90 : 64;
        panel(g, cx - (int) (w * open) / 2, y, Math.max(1, (int) (w * open)), 30);
        if (open < 1) return;
        g.drawCenteredString(font, n.title(), cx, y + 5, n.kind() == Net.LEVEL ? 0xFFFFD36B : ClientState.hunter.player ? EDGE : 0xFFECC868);
        g.drawCenteredString(font, n.body(), cx, y + 18, TEXT);
    }

    private static final int[] READING = {70, 520, 2400, 9800, 41000, 0};

    /** The Association's mana reading: a number climbs, then the rank, then what kind of hunter you are. */
    private static void reading(GuiGraphics g, Font font, Net.Notice n, long t, float open) {
        Rank r = Rank.valueOf(n.title());
        HunterClass c = HunterClass.valueOf(n.body());
        int cx = g.guiWidth() / 2, w = 220, ht = 116, y = 24;
        frame(g, cx - w / 2, y + (int) (ht * (1 - open) / 2), w, Math.max(1, (int) (ht * open)), GOLD);
        if (open < 1) return;
        g.drawCenteredString(font, "HUNTERS ASSOCIATION", cx, y + 8, 0xFFECC868);
        double k = Math.min(1, t / 2200.0);
        String mana = r == Rank.S && k >= 1 ? "cannot be measured" : Integer.toString((int) ((r == Rank.S ? 99999 : READING[r.ordinal()]) * k * k));
        g.drawCenteredString(font, "Mana: " + mana, cx, y + 24, TEXT);
        if (t > 2500) {
            g.pose().pushPose();
            g.pose().translate(cx, y + 38, 0);
            float pop = 4 + Math.max(0, 1 - (t - 2500) / 250.0F) * 3;
            g.pose().scale(pop, pop, 1);
            g.drawCenteredString(font, r.name(), 0, 0, r.color);
            g.pose().popPose();
        }
        if (t > 3600) {
            g.drawCenteredString(font, c.title, cx, y + 78, c.color | 0xFF000000);
            g.drawCenteredString(font, "Power x" + r.power + "   " + c.skills[0].name() + " / " + c.skills[1].name(), cx, y + 92, SOFT);
        }
    }

    private static void line(GuiGraphics g, Font font, String s, int cx, int y, long t, long start) {
        if (t < start) return;
        int chars = (int) Math.min(s.length(), (t - start) / 28);
        g.drawString(font, s.substring(0, chars), cx - font.width(s) / 2, y, TEXT);
    }
}
