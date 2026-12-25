package com.messickmedia.cursed.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import com.messickmedia.cursed.Heaven;
import com.messickmedia.cursed.Kit;
import com.messickmedia.cursed.Net;
import com.messickmedia.cursed.Path;
import com.messickmedia.cursed.Sorcerer;
import com.messickmedia.cursed.Techniques;

/** Three pages: himself, his technique move by move, and what the next grade asks of him. */
final class SheetScreen extends Screen {
    private static final int W = 270;
    private static final String[] STAT = {"reserves", "output", "control"}, TAB = {"self", "technique", "grade"};
    static int page, second;
    private int H = 206, step = 33;
    private final Button[] plus = new Button[3];
    private Button quality, other;

    SheetScreen() { super(Component.translatable("cursedflow.sheet")); }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        H = Math.min(206, height - 6);                                          // a small window gets tighter rows
        step = (H - 107) / 3;
        int x = (width - W) / 2, y = (height - H) / 2;
        for (int i = 0; i < 3; i++) {
            int n = i;
            plus[i] = addRenderableWidget(Button.builder(Component.literal("+"), b -> ClientEvents.send(Net.SPEND, n)).bounds(x + W - 26, y + 59 + i * step, 16, 16).build());
        }
        quality = addRenderableWidget(Button.builder(quality(), b -> {
            var q = Settings.Quality.values();
            Settings.QUALITY.set(q[(Settings.QUALITY.get().ordinal() + 1) % q.length]);
            Settings.QUALITY.save();
            b.setMessage(quality());
        }).bounds(x + 10, y + H - 28, 104, 18).build());
        other = addRenderableWidget(Button.builder(Component.translatable("cursedflow.sheet.other"), b -> second ^= 1).bounds(x + W - 84, y + 21, 74, 15).build());
    }

    private static Component quality() { return Component.translatable("cursedflow.quality", Component.translatable("cursedflow.quality." + Settings.QUALITY.get().ordinal())); }

    private int tab(double mx, double my) {
        int x = (width - W) / 2, y = (height - H) / 2;
        return my >= y && my < y + 17 && mx >= x && mx < x + W ? (int) ((mx - x) * 3 / W) : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        int t = tab(mx, my);
        if (t >= 0) {
            page = t;
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1));
            return true;
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float p) {
        renderTransparentBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        Ui.panel(g, x, y, W, H, 0xFF000000 | Fx.self.color());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float p) {
        Net.Self s = Fx.self;
        for (int i = 0; i < 3; i++) plus[i].visible = page == 0 && s.points() > 0 && new int[]{s.reserves(), s.output(), s.control()}[i] < Sorcerer.CAP;
        quality.visible = page == 0;
        int[] kits = Fx.way.kits();
        other.visible = page == 1 && kits.length > 1;
        super.render(g, mx, my, p);
        int x = (width - W) / 2, y = (height - H) / 2, c = 0xFF000000 | s.color(), hot = tab(mx, my);
        for (int i = 0; i < 3; i++) {
            int a = x + i * W / 3, b = x + (i + 1) * W / 3;
            g.fill(a + 1, y + 1, b, y + 17, i == page ? 0xFF1C202C : i == hot ? 0xFF171A24 : 0xFF10131A);
            if (i == page) g.fill(a + 1, y + 16, b, y + 17, c);
            Ui.text(g, Component.translatable("cursedflow.sheet." + TAB[i]), (a + b) / 2F, y + 5, W / 3 - 10, 1, 1, i == page ? Ui.WHITE : Ui.DIM);
        }
        if (page == 0) self(g, s, x, y, c);
        else if (page == 1) technique(g, s, x, y);
        else grade(g, s, x, y, c);
    }

    private void self(GuiGraphics g, Net.Self s, int x, int y, int c) {
        int in = W - 20;
        float small = Ui.small();
        Ui.text(g, Component.translatable("cursedflow.standing", Component.translatable("cursedflow.grade." + (4 - Fx.way.rank())), s.level()), x + 10, y + 25, 160, 1, 0, c);
        Ui.text(g, Component.translatable("cursedflow.points", s.points()), x + W - 10, y + 25, 82, 1, 2, s.points() > 0 ? 0xFFFFE08A : Ui.DIM);
        Ui.bar(g, x + 10, y + 38, in, 2, s.xp() / (30F + s.level() * 9), Ui.WHITE);
        int row = in - 24;                                                       // the button's column stays free
        for (int i = 0; i < 3; i++) {
            int v = new int[]{s.reserves(), s.output(), s.control()}[i], q = y + 52 + i * step;
            Ui.text(g, Component.translatable("cursedflow.stat." + STAT[i] + (Hud.empty() ? ".body" : "")), x + 10, q, row - 40, 1, 0, Ui.WHITE);
            Ui.text(g, Component.literal(v + " / " + Sorcerer.CAP), x + 10 + row, q, 40, small, 2, Ui.SOFT);
            Ui.bar(g, x + 10, q + 11, row, 4, v / (float) Sorcerer.CAP, c);
            Ui.text(g, Component.translatable("cursedflow.stat." + STAT[i] + (Hud.empty() ? ".body.tip" : ".tip")), x + 10, q + 18, row, small, 0, Ui.SOFT);
        }
        g.fill(x + W - 28, y + H - 28, x + W - 10, y + H - 10, c);
        Ui.text(g, Component.translatable("cursedflow.color"), x + W - 33, y + H - 22, 88, small, 2, Ui.SOFT);
    }

    /** Every move: how good he is at it, and how far it is to the next step. */
    private void technique(GuiGraphics g, Net.Self s, int x, int y) {
        float small = Ui.small(), lift = (1 - small) * 4;
        int[] kits = Fx.way.kits();
        if (kits.length == 0) {
            Ui.text(g, Component.translatable("cursedflow.technique.none"), x + W / 2F, y + H / 2F, W - 20, 1, 1, Ui.DIM);
            return;
        }
        int n = kits.length > 1 ? second : 0;
        Kit k = Kit.values()[kits[n]];
        int soft = 0xFF000000 | Hud.mix(k.color, 0xFFFFFF, 0.4F), rows = (H - 60) / Kit.COUNT;
        Emblem.draw(g, Fx.way.technique(), k.color, x + 10, y + 22, 1);
        Ui.text(g, Component.translatable("cursedflow.kit." + k.id()), x + 27, y + 24, W - 37 - (kits.length > 1 ? 80 : 0), 1, 0, soft);
        for (int i = 0; i < Kit.COUNT; i++) {
            int q = y + 40 + i * rows, xp = Fx.way.mastery()[n * Kit.COUNT + i], l = Path.level(xp);
            boolean low = s.level() < k.level[i];
            float to = l == 5 ? 1 : (xp - (l == 1 ? 0 : Path.NEEDS[l - 2])) / (float) (Path.NEEDS[l - 1] - (l == 1 ? 0 : Path.NEEDS[l - 2]));
            g.fill(x + 10, q, x + W - 10, q + rows - 3, 0xFF141720);
            g.fill(x + 10, q, x + 11, q + rows - 3, low ? 0xFF3A3D48 : 0xFF000000 | k.color);
            Ui.text(g, Path.name(k, i), x + 16, q + 3, 128, 1, 0, low ? Ui.DIM : Ui.WHITE);
            Component what = low ? Component.translatable("cursedflow.need.level", k.level[i]) : l == 5 ? Component.translatable("cursedflow.sheet.mastered") : l == 1 ? Component.translatable("cursedflow.sheet.new") : Component.translatable("cursedflow.sheet.gain", 5 * (l - 1));
            Ui.text(g, what, x + W - 36, q + 3 + lift, 84, small, 2, l == 5 ? 0xFFFFE08A : Ui.SOFT);
            Ui.text(g, Component.translatable("cursedflow.roman." + l), x + W - 22, q + 3, 18, 1, 1, low ? Ui.DIM : l == 5 ? 0xFFFFE08A : soft);
            Ui.bar(g, x + 16, q + rows - 7, W - 32, 2, low ? 0 : to, l == 5 ? 0xFFFFD658 : 0xFF000000 | k.color);
        }
        Ui.text(g, Component.translatable("cursedflow.sheet.how"), x + W / 2F, y + H - 14, W - 20, small, 1, Ui.SOFT);
    }

    /** The trial. What is done is ticked; what is left has a number on it. */
    private void grade(GuiGraphics g, Net.Self s, int x, int y, int c) {
        float small = Ui.small();
        int r = Fx.way.rank();
        for (int i = 0; i < 5; i++) {                                            // the ladder
            int a = x + 10 + i * (W - 20) / 5, b = x + 10 + (i + 1) * (W - 20) / 5 - 3;
            g.fill(a, y + 25, b, y + 41, i < r ? 0xFF000000 | Hud.mix(s.color(), 0x10131B, 0.55F) : i == r ? c : 0xFF171A24);
            Ui.text(g, Component.translatable("cursedflow.grade." + (4 - i)), (a + b) / 2F, y + 29, b - a - 4, 1, 1, i == r ? 0xFF0B0D12 : i < r ? Ui.WHITE : Ui.DIM);
        }
        if (r >= 4) {
            Ui.block(g, Component.translatable("cursedflow.trial.done"), x + W / 2F, y + 70, W - 40, 1, 1, Ui.WHITE);
            return;
        }
        Ui.text(g, Component.translatable("cursedflow.trial", Component.translatable("cursedflow.grade." + (3 - r))), x + 10, y + 49, W - 20, 1, 0, Ui.WHITE);
        int[] t = Path.TRIAL[r];
        int q = y + 63, good = 0, each = Math.min(16, (H - 96) / 7);
        for (int k : Fx.way.kits()) for (int i = 0; i < Kit.COUNT; i++) if (Fx.way.level(Kit.values()[k], i) >= t[6]) good++;
        boolean body = Techniques.ALL.indexOf(Heaven.ID) == Fx.way.technique();
        q = row(g, Component.translatable("cursedflow.trial.level"), s.level(), Path.CAP[r], x, q, each, c);
        for (int i = 0; i < Path.FEATS; i++) if (t[i] > 0 && !(body && i >= Path.FLASHES)) q = row(g, Component.translatable("cursedflow.trial." + i), Fx.way.feats()[i], t[i], x, q, each, c);
        row(g, Component.translatable("cursedflow.trial.moves", Component.translatable("cursedflow.roman." + t[6])), good, t[5], x, q, each, c);
        Ui.text(g, Component.translatable("cursedflow.trial.gives", Path.CAP[r + 1]), x + W / 2F, y + H - 14, W - 20, small, 1, 0xFFFFE08A);
    }

    private static int row(GuiGraphics g, Component what, int have, int of, int x, int q, int each, int c) {
        boolean done = have >= of;
        Ui.text(g, what, x + 10, q, 150, 1, 0, done ? Ui.DIM : Ui.WHITE);
        Ui.text(g, done ? Component.translatable("cursedflow.trial.ok") : Component.literal(have + " / " + of), x + W - 10, q, 80, 1, 2, done ? 0xFF7CE38B : Ui.SOFT);
        Ui.bar(g, x + 10, q + 9, W - 20, 2, have / (float) of, done ? 0xFF4FA35C : c);
        return q + each;
    }
}
