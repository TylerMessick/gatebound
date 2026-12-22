package com.messickmedia.gatebound.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import com.messickmedia.gatebound.Net;

/** Shown to whoever stayed at the altar. It cannot be closed, only answered. */
public class OfferScreen extends Screen {
    private final long opened = System.currentTimeMillis();
    private Button yes, no;

    public OfferScreen() {
        super(Component.literal("System"));
    }

    @Override
    protected void init() {
        yes = addRenderableWidget(Button.builder(Component.literal("Accept"), b -> answer(true)).bounds(width / 2 - 84, height / 2 + 26, 78, 20).build());
        no = addRenderableWidget(Button.builder(Component.literal("Decline"), b -> answer(false)).bounds(width / 2 + 6, height / 2 + 26, 78, 20).build());
    }

    public void answer(boolean accept) {
        PacketDistributor.sendToServer(new Net.Action(Net.OFFER_REPLY, accept ? 1 : 0));
        minecraft.setScreen(null);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        g.fill(0, 0, width, height, 0xE0000004);
        Hud.frame(g, width / 2 - 125, height / 2 - 58, 250, 114, Hud.EDGE);
        long t = System.currentTimeMillis() - opened;
        g.drawCenteredString(font, "[ SYSTEM ]", width / 2, height / 2 - 48, Hud.EDGE);
        if (t > 500) g.drawCenteredString(font, "You stayed when the others could leave.", width / 2, height / 2 - 30, Hud.TEXT);
        if (t > 1500) g.drawCenteredString(font, "You may become a Player.", width / 2, height / 2 - 14, 0xFFFFD36B);
        if (t > 2500) g.drawCenteredString(font, "If you decline, your heart stops here.", width / 2, height / 2 + 4, Hud.SOFT);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
