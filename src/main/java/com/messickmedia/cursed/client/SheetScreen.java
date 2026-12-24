package com.messickmedia.cursed.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import com.messickmedia.cursed.Net;
import com.messickmedia.cursed.Sorcerer;

/** Who he is: grade, points to spend, his color, his technique, and how much the effects may cost. */
final class SheetScreen extends Screen {
    private static final int W = 250, H = 178;
    private static final String[] STAT = {"reserves", "output", "control"};
    private final Button[] plus = new Button[3];

    SheetScreen() { super(Component.translatable("cursedflow.sheet")); }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        int x = (width - W) / 2, y = (height - H) / 2;
        for (int i = 0; i < 3; i++) {
            int n = i;
            plus[i] = addRenderableWidget(Button.builder(Component.literal("+"), b -> ClientEvents.send(Net.SPEND, n)).bounds(x + W - 26, y + 46 + i * 28, 16, 16).build());
        }
        addRenderableWidget(Button.builder(quality(), b -> {
            var q = Settings.Quality.values();
            Settings.QUALITY.set(q[(Settings.QUALITY.get().ordinal() + 1) % q.length]);
            Settings.QUALITY.save();
            b.setMessage(quality());
        }).bounds(x + 10, y + H - 26, 110, 16).build());
    }

    private static Component quality() { return Component.translatable("cursedflow.quality", Component.translatable("cursedflow.quality." + Settings.QUALITY.get().ordinal())); }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float p) {
        renderTransparentBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        g.fill(x, y, x + W, y + H, 0xF0101219);
        g.renderOutline(x, y, W, H, 0xFF000000 | Fx.self.color());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float p) {
        Net.Self s = Fx.self;
        for (int i = 0; i < 3; i++) plus[i].visible = s.points() > 0 && new int[]{s.reserves(), s.output(), s.control()}[i] < Sorcerer.CAP;
        super.render(g, mx, my, p);
        int x = (width - W) / 2, y = (height - H) / 2, c = 0xFF000000 | s.color();
        g.drawString(font, Component.translatable("cursedflow.standing", Component.translatable("cursedflow.grade." + Hud.grade(s.level())), s.level()), x + 10, y + 10, c);
        Component pts = Component.translatable("cursedflow.points", s.points());
        g.drawString(font, pts, x + W - 10 - font.width(pts), y + 10, s.points() > 0 ? 0xFFFFE08A : 0xFF7C8292);
        g.fill(x + 10, y + 24, x + W - 10, y + 27, 0xFF242833);
        g.fill(x + 10, y + 24, x + 10 + (int) ((W - 20) * Mth.clamp(s.xp() / (30F + s.level() * 9), 0, 1)), y + 27, 0xFFFFFFFF);
        for (int i = 0; i < 3; i++) {
            int v = new int[]{s.reserves(), s.output(), s.control()}[i], q = y + 44 + i * 28;
            g.drawString(font, Component.translatable("cursedflow.stat." + STAT[i]), x + 10, q, 0xFFFFFFFF);
            g.drawString(font, String.valueOf(v), x + 78, q, c);
            g.fill(x + 96, q + 2, x + W - 34, q + 6, 0xFF242833);
            g.fill(x + 96, q + 2, x + 96 + (W - 130) * v / Sorcerer.CAP, q + 6, c);
            small(g, Component.translatable("cursedflow.stat." + STAT[i] + ".tip"), x + 10, q + 12);
        }
        g.fill(x + W - 42, y + H - 44, x + W - 10, y + H - 10, c);
        small(g, Component.translatable("cursedflow.color"), x + W - 104, y + H - 22);
        small(g, Component.translatable("cursedflow.technique.none"), x + 10, y + 132);
    }

    private void small(GuiGraphics g, Component c, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.72F, 0.72F, 1);
        g.drawString(font, c, 0, 0, 0xFFA6ACBA);
        g.pose().popPose();
    }
}
