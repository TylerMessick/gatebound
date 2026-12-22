package com.messickmedia.gatebound.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import com.messickmedia.gatebound.Hunter;
import com.messickmedia.gatebound.Net;
import com.messickmedia.gatebound.Rank;

/** The System's on-screen pieces: status plate, banners and the awakening window. */
public final class Hud {
    private Hud() {}

    static final int PANEL = 0xD0060D1C, EDGE = 0xFF4FB8FF, SOFT = 0xFF8FA6C8, TEXT = 0xFFE4F3FF;

    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, PANEL);
        g.fill(x - 1, y - 1, x + w + 1, y, EDGE);
        g.fill(x - 1, y + h, x + w + 1, y + h + 1, EDGE);
        g.fill(x - 1, y, x, y + h, 0x804FB8FF);
        g.fill(x + w, y, x + w + 1, y + h, 0x804FB8FF);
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
        if (h.awakened()) {
            Rank r = h.rankValue();
            panel(g, 8, 8, 112, h.player ? 32 : 16);
            g.drawString(font, r.name() + "-RANK", 13, 12, r.color);
            if (h.player) {
                String lv = "LV " + h.level;
                g.drawString(font, lv, 116 - font.width(lv), 12, TEXT);
                g.fill(13, 24, 115, 27, 0xFF14213A);
                int w = h.level >= Hunter.LEVEL_CAP ? 102 : 102 * h.xp / Hunter.xpToNext(h.level);
                g.fill(13, 24, 13 + w, 27, EDGE);
                g.drawString(font, h.points > 0 ? "K: " + h.points + " points" : "XP", 13, 30, h.points > 0 ? 0xFFFFD36B : SOFT);
            }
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
        if (n.kind() == Net.AWAKEN) {
            boolean player = n.body().equals("player");
            int w = 230, ht = 118, y = g.guiHeight() / 2 - 80;
            panel(g, cx - w / 2, y + (int) (ht * (1 - open) / 2), w, Math.max(1, (int) (ht * open)));
            if (open < 1) return;
            g.drawCenteredString(font, "[ SYSTEM ]", cx, y + 8, EDGE);
            line(g, font, player ? "You have met the conditions." : "You have awakened.", cx, y + 26, t, 600);
            line(g, font, player ? "You are now a PLAYER." : "You are now a hunter.", cx, y + 40, t, 1800);
            line(g, font, "Measuring rank...", cx, y + 58, t, 3000);
            if (t > 3600) {
                Rank[] ranks = Rank.values();
                Rank shown = t < 5000 ? ranks[(int) ((t / 90) % ranks.length)] : Rank.valueOf(n.title());
                g.pose().pushPose();
                g.pose().translate(cx, y + 72, 0);
                g.pose().scale(3, 3, 1);
                g.drawCenteredString(font, shown.name(), 0, 0, shown.color);
                g.pose().popPose();
            }
            if (t > 5400) {
                Rank r = Rank.valueOf(n.title());
                g.drawCenteredString(font, "Power x" + r.power, cx, y + 102, SOFT);
            }
            return;
        }
        int w = Math.max(170, Math.max(font.width(n.title()), font.width(n.body())) + 24);
        int y = n.kind() == Net.INFO ? g.guiHeight() - 90 : 46;
        panel(g, cx - (int) (w * open) / 2, y, Math.max(1, (int) (w * open)), 30);
        if (open < 1) return;
        g.drawCenteredString(font, n.title(), cx, y + 5, n.kind() == Net.LEVEL ? 0xFFFFD36B : EDGE);
        g.drawCenteredString(font, n.body(), cx, y + 18, TEXT);
    }

    private static void line(GuiGraphics g, Font font, String s, int cx, int y, long t, long start) {
        if (t < start) return;
        int chars = (int) Math.min(s.length(), (t - start) / 28);
        g.drawString(font, s.substring(0, chars), cx - font.width(s) / 2, y, TEXT);
    }
}
