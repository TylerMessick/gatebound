package com.messickmedia.cursed.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import com.messickmedia.cursed.Kit;
import com.messickmedia.cursed.Net;
import com.messickmedia.cursed.Path;
import com.messickmedia.cursed.Techniques;

/** What he will be. It stays open until he has said so, and he is asked twice. */
final class ChooseScreen extends Screen {
    /** Reach, strength, how much it asks of him: of five. */
    private static final int[][] SAYS = {{4, 5, 3}, {4, 5, 4}, {1, 4, 3}, {2, 4, 3}, {2, 4, 3}, {4, 4, 4}, {4, 4, 2}, {4, 5, 5}, {3, 5, 5}, {4, 4, 2}};
    static int at = -1;
    private boolean sure;
    private int x, y, w, h, list, row;
    private float shown;

    ChooseScreen() {
        super(Component.translatable("cursedflow.choose"));
        if (at < 0) at = Math.max(0, Fx.way.technique());
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        w = Math.min(430, width - 12);
        h = Math.min(250, height - 10);
        x = (width - w) / 2;
        y = (height - h) / 2;
        list = Math.min(142, w * 36 / 100);
        row = (h - 36) / Techniques.ALL.size();
    }

    @Override
    public void tick() {
        shown = Math.min(1, shown + 0.18F);
        if (Fx.way.chosen()) onClose();
    }

    private int over(double mx, double my) {
        int i = (int) Math.floor((my - y - 28) / row);
        return mx >= x + 8 && mx < x + 8 + list && i >= 0 && i < Techniques.ALL.size() && my >= y + 28 ? i : -1;
    }

    private boolean onButton(double mx, double my) { return mx >= x + list + 20 && mx < x + w - 10 && my >= y + h - 30 && my < y + h - 9; }

    private void click() { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1)); }

    private void pick(int i) {
        if (i == at) return;
        at = i;
        sure = false;
        shown = 0.3F;
        click();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        int i = over(mx, my);
        if (i >= 0) pick(i);
        else if (onButton(mx, my)) {
            click();
            if (sure) ClientEvents.send(Net.CHOOSE, at);
            else sure = true;
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int n = Techniques.ALL.size();
        if (key == 264) pick((at + 1) % n);
        else if (key == 265) pick((at + n - 1) % n);
        else if (key == 257) {
            if (sure) ClientEvents.send(Net.CHOOSE, at);
            else sure = true;
            click();
        }
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float p) {
        g.fill(0, 0, width, height, 0xD0060709);
        Ui.panel(g, x, y, w, h, 0xFF2C3140);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float p) {
        super.render(g, mx, my, p);
        float small = Ui.small(), lift = (1 - small) * 4;
        Ui.text(g, title, x + 10, y + 10, list + 60, 1, 0, Ui.WHITE);
        Ui.text(g, Component.translatable("cursedflow.choose.once"), x + w - 10, y + 10 + lift, w - list - 90, small, 2, Ui.SOFT);
        int hot = over(mx, my);
        for (int i = 0; i < Techniques.ALL.size(); i++) {
            String t = Techniques.ALL.get(i);
            int c = Path.kits(t).get(0).color, q = y + 28 + i * row;
            boolean on = i == at;
            g.fill(x + 8, q, x + 8 + list, q + row - 2, on ? 0x50000000 | c : i == hot ? 0xFF1E2230 : 0xFF141720);
            g.fill(x + 8, q, x + 10, q + row - 2, 0xFF000000 | (on ? c : Hud.mix(c, 0x141720, 0.45F)));
            Emblem.draw(g, i, c, x + 14, q + (row - 2 - 12) / 2, 1);
            Ui.text(g, Component.translatable("cursedflow.kit." + t), x + 32, q + (row - 2 - 8) / 2, list - 30, 1, 0, on ? Ui.WHITE : Ui.SOFT);
        }
        String t = Techniques.ALL.get(at);
        var kits = Path.kits(t);
        Kit k = kits.get(0);
        int l = x + list + 20, r = x + w - 10, room = r - l, color = 0xFF000000 | Hud.mix(k.color, 0xFFFFFF, 0.35F), top = y + 28;
        int slide = (int) ((1 - shown) * 8);
        Emblem.draw(g, at, k.color, l + slide, top, 3);
        Ui.text(g, Component.translatable("cursedflow.kit." + t), l + 47 + slide, top + 2, room - 47, 1.0F, 0, color);
        String[] bars = {"reach", "strength", "skill"};
        for (int i = 0; i < 3; i++) {
            int q = top + 14 + i * 8;
            Ui.text(g, Component.translatable("cursedflow.choose." + bars[i]), l + 47, q, 43, small, 0, Ui.SOFT);
            for (int j = 0; j < 5; j++) g.fill(l + 92 + j * 11, q + 1, l + 101 + j * 11, q + 5, j < SAYS[at][i] ? 0xFF000000 | k.color : 0xFF262A36);
        }
        int q = top + 43;
        q += Ui.block(g, Component.translatable("cursedflow.choose." + t), l, q, room, small, 0, 0xFFDDE1EA) + 4;
        int end = y + h - 34;
        boolean two = kits.size() > 1;
        int col = two ? (room - 8) / 2 : room, each = Math.max(9, Math.min(13, (end - q - (two ? 11 : 0)) / Kit.COUNT));
        for (int n = 0; n < kits.size(); n++) {
            int a = l + n * (col + 8), b = q;
            if (two) {
                Ui.text(g, Component.translatable("cursedflow.kit." + kits.get(n).id()), a, b, col, small, 0, color);
                b += 11;
            }
            for (int i = 0; i < Kit.COUNT; i++) {
                g.fill(a, b + 1, a + 2, b + 1 + Math.min(7, each - 3), 0xFF000000 | (i == 6 ? 0xFFFFFF : kits.get(n).color));
                Ui.text(g, Path.name(kits.get(n), i), a + 6, b, col - 34, small, 0, i == 6 ? Ui.WHITE : Ui.SOFT);
                Ui.text(g, Component.translatable("cursedflow.need.level", kits.get(n).level[i]), a + col, b, 28, small, 2, Ui.DIM);
                b += each;
            }
        }
        boolean press = onButton(mx, my);
        int bg = sure ? 0xFF000000 | k.color : 0xFF000000 | Hud.mix(k.color, 0x10131B, press ? 0.45F : 0.65F);
        g.fill(l, y + h - 30, r, y + h - 9, bg);
        Ui.text(g, Component.translatable(sure ? "cursedflow.choose.sure" : "cursedflow.choose.take", Component.translatable("cursedflow.kit." + t)), (l + r) / 2F, y + h - 23, room - 10, 1, 1, sure ? 0xFF0B0D12 : Ui.WHITE);
        if (sure) g.renderOutline(l - 1, y + h - 31, r - l + 2, 23, 0xFF000000 | Hud.mix(k.color, 0xFFFFFF, 0.5F + 0.5F * Mth.sin((minecraft.level.getGameTime() + p) * 0.3F)));
    }
}
