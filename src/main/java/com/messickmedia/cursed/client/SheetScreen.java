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
    private static final int W = 244;
    private static final String[] STAT = {"reserves", "output", "control"};
    private int H = 190, step = 33;
    private final Button[] plus = new Button[3];

    SheetScreen() { super(Component.translatable("cursedflow.sheet")); }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        H = Math.min(190, height - 6);                                          // a small window gets tighter rows
        step = (H - 91) / 3;
        int x = (width - W) / 2, y = (height - H) / 2;
        for (int i = 0; i < 3; i++) {
            int n = i;
            plus[i] = addRenderableWidget(Button.builder(Component.literal("+"), b -> ClientEvents.send(Net.SPEND, n)).bounds(x + W - 26, y + 43 + i * step, 16, 16).build());
        }
        addRenderableWidget(Button.builder(quality(), b -> {
            var q = Settings.Quality.values();
            Settings.QUALITY.set(q[(Settings.QUALITY.get().ordinal() + 1) % q.length]);
            Settings.QUALITY.save();
            b.setMessage(quality());
        }).bounds(x + 10, y + H - 28, 104, 18).build());
    }

    private static Component quality() { return Component.translatable("cursedflow.quality", Component.translatable("cursedflow.quality." + Settings.QUALITY.get().ordinal())); }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float p) {
        renderTransparentBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        Ui.panel(g, x, y, W, H, 0xFF000000 | Fx.self.color());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float p) {
        Net.Self s = Fx.self;
        for (int i = 0; i < 3; i++) plus[i].visible = s.points() > 0 && new int[]{s.reserves(), s.output(), s.control()}[i] < Sorcerer.CAP;
        super.render(g, mx, my, p);
        int x = (width - W) / 2, y = (height - H) / 2, c = 0xFF000000 | s.color(), in = W - 20;
        float small = Ui.small();
        Ui.text(g, Component.translatable("cursedflow.standing", Component.translatable("cursedflow.grade." + Hud.grade(s.level())), s.level()), x + 10, y + 10, 140, 1, 0, c);
        Ui.text(g, Component.translatable("cursedflow.points", s.points()), x + W - 10, y + 10, 76, 1, 2, s.points() > 0 ? 0xFFFFE08A : Ui.DIM);
        Ui.bar(g, x + 10, y + 23, in, 2, s.xp() / (30F + s.level() * 9), Ui.WHITE);
        int row = in - 24;                                                       // the button's column stays free
        for (int i = 0; i < 3; i++) {
            int v = new int[]{s.reserves(), s.output(), s.control()}[i], q = y + 36 + i * step;
            Ui.text(g, Component.translatable("cursedflow.stat." + STAT[i] + (Hud.empty() ? ".body" : "")), x + 10, q, row - 40, 1, 0, Ui.WHITE);
            Ui.text(g, Component.literal(v + " / " + Sorcerer.CAP), x + 10 + row, q, 40, small, 2, Ui.SOFT);
            Ui.bar(g, x + 10, q + 11, row, 4, v / (float) Sorcerer.CAP, c);
            Ui.text(g, Component.translatable("cursedflow.stat." + STAT[i] + (Hud.empty() ? ".body.tip" : ".tip")), x + 10, q + 18, row, small, 0, Ui.SOFT);
        }
        g.fill(x + 10, y + 38 + 3 * step, x + W - 10, y + 39 + 3 * step, 0xFF262A36);
        var kit = Fx.tech.moves();
        String t = kit == null ? "technique.none" : "kit." + kit.id();
        Ui.text(g, Component.translatable("cursedflow." + t), x + 10, y + 45 + 3 * step, 110, 1, 0, kit == null ? Ui.DIM : 0xFF000000 | Hud.mix(kit.color, 0xFFFFFF, 0.3F));
        if (kit != null) Ui.text(g, Component.translatable("cursedflow.hold", ClientEvents.TECH.getTranslatedKeyMessage()), x + W - 10, y + 45 + 3 * step, 110, small, 2, Ui.SOFT);
        g.fill(x + W - 28, y + H - 28, x + W - 10, y + H - 10, c);
        Ui.text(g, Component.translatable("cursedflow.color"), x + W - 33, y + H - 22, 88, small, 2, Ui.SOFT);
    }
}
