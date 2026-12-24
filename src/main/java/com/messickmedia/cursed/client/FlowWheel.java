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
        if (dx * dx + dy * dy < 14 * 14) return -1;
        return Math.abs(dy) > Math.abs(dx) ? dy < 0 ? 0 : 2 : dx > 0 ? 1 : 3;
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
        float open = 1 - (float) Math.pow(1 - Mth.clamp((age + p) / 4, 0, 1), 3);
        int on = pick(mx, my), cx = width / 2, cy = height / 2;
        for (int i = 0; i < 4; i++) {
            int x = cx + (int) ((i == 1 ? 62 : i == 3 ? -62 : 0) * open), y = cy + (int) ((i == 0 ? -52 : i == 2 ? 52 : 0) * open);
            boolean lit = i == on;
            g.fill(x - 27, y - 32, x + 27, y + 34, lit ? 0xD0141824 : 0xA00A0C12);
            if (lit) g.renderOutline(x - 27, y - 32, 54, 66, 0xFF000000 | Fx.self.color());
            Hud.man(g, x - 7, y - 26, AT[i], lit ? Fx.self.color() : Hud.mix(Fx.self.color(), 0x505560, 0.5F), 1);
            g.pose().pushPose();
            g.pose().translate(x, y + 5, 0);
            g.pose().scale(0.8F, 0.8F, 1);
            g.drawCenteredString(font, Component.translatable("cursedflow.flow." + AT[i]), 0, 0, lit ? 0xFFFFFFFF : 0xFFA6ACBA);
            g.pose().popPose();
            g.pose().pushPose();
            g.pose().translate(x, y + 16, 0);
            g.pose().scale(0.55F, 0.55F, 1);
            var rows = font.split(Component.translatable("cursedflow.flow." + AT[i] + ".tip"), 88);
            for (int r = 0; r < rows.size() && r < 3; r++) g.drawCenteredString(font, rows.get(r), 0, r * 9, 0xFFA6ACBA);
            g.pose().popPose();
        }
        g.drawCenteredString(font, Component.translatable("cursedflow.flow.0"), cx, cy - 4, on < 0 ? 0xFFFFFFFF : 0xFF7C8292);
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
