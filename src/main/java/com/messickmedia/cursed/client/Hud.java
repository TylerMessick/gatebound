package com.messickmedia.cursed.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import com.messickmedia.cursed.Net;
import com.messickmedia.cursed.Sorcerer;

/** Small and to the side: a figure with the burning parts lit, the pool, the grade. */
final class Hud {
    private Hud() {}

    // x, y, w, h, and which part it is: 0 head, 1 body, 2 arm, 3 fist, 4 leg
    private static final int[][] MAN = {{5, 0, 5, 5, 0}, {4, 6, 7, 8, 1}, {1, 6, 2, 5, 2}, {12, 6, 2, 5, 2}, {1, 12, 2, 3, 3}, {12, 12, 2, 3, 3}, {4, 15, 3, 8, 4}, {8, 15, 3, 8, 4}};

    static boolean lit(int flow, int part) {
        return switch (flow) { case Sorcerer.FISTS -> part == 3; case Sorcerer.LEGS -> part == 4; case Sorcerer.GUARD -> part == 1 || part == 2; case Sorcerer.FULL -> true; default -> false; };
    }

    static void man(GuiGraphics g, int x, int y, int flow, int color, int scale) {
        for (int[] m : MAN) {
            boolean on = lit(flow, m[4]);
            int a = x + m[0] * scale, b = y + m[1] * scale;
            if (on) g.fill(a - 1, b - 1, a + m[2] * scale + 1, b + m[3] * scale + 1, 0x70000000 | color);
            g.fill(a, b, a + m[2] * scale, b + m[3] * scale, on ? 0xFF000000 | mix(color, 0xFFFFFF, 0.35F) : 0xFF3A3D48);
        }
    }

    static int mix(int a, int b, float k) {
        int o = 0;
        for (int s = 0; s < 24; s += 8) o |= (int) Mth.lerp(k, a >> s & 255, b >> s & 255) << s;
        return o;
    }

    static float max(Net.Self s) { return 100 + 2 * s.level() + 9 * s.reserves(); }

    static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.player.isSpectator() || mc.screen instanceof FlowWheel) return;
        Net.Self s = Fx.self;
        int color = 0xFF000000 | s.color(), w = 100, h = 34, x = 4, y = g.guiHeight() - h - 4;
        if (x + w > g.guiWidth() / 2 - 95) y -= 22;                              // narrow window: stay above the hotbar
        g.fill(x, y, x + w, y + h, 0xA00A0C12);
        g.fill(x, y, x + 1, y + h, color);
        man(g, x + 5, y + 6, s.flow(), s.color(), 1);
        int bx = x + 24, bw = w - 29;
        float small = Ui.small(), k = Mth.clamp(Mth.lerp(mc.getTimer().getGameTimeDeltaPartialTick(false), Fx.energyO, Fx.energy) / max(s), 0, 1);
        boolean tag = s.zone() > 0 || s.points() > 0;
        Ui.text(g, Component.translatable("cursedflow.flow." + s.flow()), bx, y + 4, tag ? bw - 24 : bw, 1, 0, s.flow() == 0 ? Ui.DIM : 0xFF000000 | mix(s.color(), 0xFFFFFF, 0.25F));
        if (tag) Ui.text(g, s.zone() > 0 ? Component.translatable("cursedflow.zone") : Component.literal("+" + s.points()), bx + bw, y + 4, 22, 1, 2, s.zone() > 0 ? 0xFFFF5A64 : 0xFFFFE08A);
        Ui.bar(g, bx, y + 14, bw, 5, k, color);
        if (s.zone() > 0) Ui.bar(g, bx, y + 19, bw, 1, s.zone() / 600F, 0xFFFF2A3A);
        Ui.text(g, Component.translatable("cursedflow.standing", Component.translatable("cursedflow.grade." + grade(s.level())), s.level()), bx, y + 22, bw, small, 0, Ui.SOFT);
        Ui.bar(g, bx, y + 31, bw, 1, s.xp() / (30F + s.level() * 9), Ui.WHITE);
    }

    static int grade(int l) { return l >= 85 ? 0 : l >= 60 ? 1 : l >= 40 ? 2 : l >= 20 ? 3 : 4; }
}
