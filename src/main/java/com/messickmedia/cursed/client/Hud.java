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
        if (mc.options.hideGui || mc.player == null || mc.player.isSpectator()) return;
        Net.Self s = Fx.self;
        int x = 8, y = g.guiHeight() - 40, w = 92, c = 0xFF000000 | s.color();
        g.fill(x - 3, y - 4, x + 18, y + 27, 0x80080A10);
        man(g, x, y, s.flow(), s.color(), 1);
        float k = Mth.clamp(Mth.lerp(mc.getTimer().getGameTimeDeltaPartialTick(false), Fx.energyO, Fx.energy) / max(s), 0, 1);
        int bx = x + 21, by = y + 9;
        g.fill(bx - 1, by - 1, bx + w + 1, by + 6, 0xC0080A10);
        g.fillGradient(bx, by, bx + (int) (w * k), by + 5, 0xFF000000 | mix(s.color(), 0xFFFFFF, 0.25F), 0xFF000000 | mix(s.color(), 0, 0.45F));
        if (s.zone() > 0) {
            g.fill(bx, by + 6, bx + (int) (w * Math.min(1, s.zone() / 600F)), by + 8, 0xFFFF2A3A);
            right(g, Component.translatable("cursedflow.zone"), bx + w, y - 2, 0xFFFF5A64);
        }
        g.drawString(mc.font, Component.translatable("cursedflow.flow." + s.flow()), bx, y - 2, s.flow() == 0 ? 0xFF9AA0AE : c);
        g.pose().pushPose();
        g.pose().translate(bx, by + 11, 0);
        g.pose().scale(0.75F, 0.75F, 1);
        g.drawString(mc.font, Component.translatable("cursedflow.standing", Component.translatable("cursedflow.grade." + grade(s.level())), s.level()), 0, 0, 0xFFD8DCE6);
        g.pose().popPose();
        g.fill(bx, by + 19, bx + w, by + 20, 0x80FFFFFF);
        g.fill(bx, by + 19, bx + (int) (w * Mth.clamp(s.xp() / (30F + s.level() * 9), 0, 1)), by + 20, 0xFFFFFFFF);
        if (s.points() > 0 && s.zone() == 0) right(g, Component.literal("+" + s.points()), bx + w, y - 2, 0xFFFFE08A);
    }

    private static void right(GuiGraphics g, Component c, int x, int y, int color) {
        var font = Minecraft.getInstance().font;
        g.drawString(font, c, x - font.width(c), y, color);
    }

    static int grade(int l) { return l >= 85 ? 0 : l >= 60 ? 1 : l >= 40 ? 2 : l >= 20 ? 3 : 4; }
}
