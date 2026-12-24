package com.messickmedia.cursed.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Text that always fits the room it is given, at sizes that stay sharp. */
final class Ui {
    private Ui() {}

    static final int WHITE = 0xFFFFFFFF, SOFT = 0xFFB4BAC8, DIM = 0xFF7F8696;

    private static Font font() { return Minecraft.getInstance().font; }

    /** The small size: a whole number of screen pixels per letter pixel. */
    static float small() {
        double g = Minecraft.getInstance().getWindow().getGuiScale();
        return (float) (Math.max(1, Math.floor(g * 0.76)) / g);
    }

    /** align: 0 left, 1 middle, 2 right of x. Shrinks if it is wider than room. */
    static void text(GuiGraphics g, Component c, float x, float y, int room, float size, int align, int color) { text(g, c.getVisualOrderText(), x, y, room, size, align, color); }

    static void text(GuiGraphics g, FormattedCharSequence c, float x, float y, int room, float size, int align, int color) {
        int w = font().width(c);
        float k = Math.min(size, room / (float) Math.max(1, w));
        g.pose().pushPose();
        g.pose().translate(x - (align == 0 ? 0 : align == 1 ? w * k / 2 : w * k), y + (size - k) * 4, 0);
        g.pose().scale(k, k, 1);
        g.drawString(font(), c, 0, 0, color);
        g.pose().popPose();
    }

    /** Wrapped to the room. Gives back the height it took. */
    static int block(GuiGraphics g, Component c, float x, float y, int room, float size, int align, int color) {
        int n = 0, step = Math.round(9 * size) + 1;
        for (FormattedCharSequence row : font().split(c, (int) (room / size))) text(g, row, x, y + step * n++, room, size, align, color);
        return n * step;
    }

    static void panel(GuiGraphics g, int x, int y, int w, int h, int edge) {
        g.fill(x, y, x + w, y + h, 0xE60D0F16);
        g.renderOutline(x, y, w, h, edge);
    }

    static void bar(GuiGraphics g, int x, int y, int w, int h, float k, int color) {
        g.fill(x, y, x + w, y + h, 0xFF262A36);
        g.fill(x, y, x + Math.round(w * Math.max(0, Math.min(1, k))), y + h, color);
    }
}
