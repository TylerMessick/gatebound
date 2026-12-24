package com.messickmedia.cursed.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import com.messickmedia.cursed.Net;

/** Held open: point to where the energy should go and let go. */
final class FlowWheel extends Screen {
    private static final int[] AT = {1, 4, 2, 3};                       // up fists, right full, down legs, left guard
    private int age;

    FlowWheel() { super(Component.translatable("cursedflow.wheel")); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int x, int y, float p) {}

    private int pick(double mx, double my) {
        double dx = mx - width / 2.0, dy = my - height / 2.0;
        if (dx * dx + dy * dy < 16 * 16) return -1;
        return Math.abs(dy) * 1.6 > Math.abs(dx) ? dy < 0 ? 0 : 2 : dx > 0 ? 1 : 3;
    }

    @Override
    public void tick() {
        age++;
        // walking goes on under it
        var o = minecraft.options;
        for (var k : new net.minecraft.client.KeyMapping[]{o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keySprint}) k.setDown(com.mojang.blaze3d.platform.InputConstants.isKeyDown(minecraft.getWindow().getWindow(), k.getKey().getValue()));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float p) {
        float open = 0.85F + 0.15F * (1 - (float) Math.pow(1 - Mth.clamp((age + p) / 4, 0, 1), 3)), small = Ui.small();
        int on = pick(mx, my), cx = width / 2, cy = height / 2, w = Math.min(112, (width - 52) / 2), h = 46, color = 0xFF000000 | Fx.self.color();
        for (int i = 0; i < 4; i++) {
            int x = cx - w / 2 + (int) ((i == 1 ? 1 : i == 3 ? -1 : 0) * (w / 2 + 22) * open), y = cy - h / 2 + (int) ((i == 0 ? -1 : i == 2 ? 1 : 0) * (h + 5) * open);
            boolean lit = i == on, now = AT[i] == Fx.self.flow();
            Ui.panel(g, x, y, w, h, lit ? color : now ? 0xFF6A7080 : 0xFF2C303C);
            if (lit) g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x30000000 | Fx.self.color());
            Hud.man(g, x + 8, y + (h - 23) / 2, AT[i], lit || now ? Fx.self.color() : Hud.mix(Fx.self.color(), 0x505560, 0.55F), 1);
            int tx = x + 30, room = w - 36;
            Ui.text(g, Component.translatable("cursedflow.flow." + AT[i]), tx, y + 7, room, 1, 0, lit ? Ui.WHITE : 0xFFD4D8E2);
            Ui.block(g, Component.translatable("cursedflow.flow." + AT[i] + ".tip"), tx, y + 18, room, small, 0, lit ? 0xFFD4D8E2 : Ui.SOFT);
        }
        Ui.panel(g, cx - 18, cy - 9, 36, 18, on < 0 ? Ui.WHITE : 0xFF2C303C);
        Ui.text(g, Component.translatable("cursedflow.flow.0"), cx, cy - 4, 32, 1, 1, on < 0 ? Ui.WHITE : Ui.DIM);
    }

    private void choose() {
        double s = (double) width / minecraft.getWindow().getScreenWidth();
        int on = pick(minecraft.mouseHandler.xpos() * s, minecraft.mouseHandler.ypos() * s);
        ClientEvents.send(Net.FLOW, on < 0 ? 0 : AT[on]);
        onClose();
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (!ClientEvents.FLOW.matches(key, scan)) return super.keyReleased(key, scan, mods);
        choose();
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int b) {
        choose();
        return true;
    }
}
