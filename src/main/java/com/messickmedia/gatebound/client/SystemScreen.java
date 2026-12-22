package com.messickmedia.gatebound.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import com.messickmedia.gatebound.Hunter;
import com.messickmedia.gatebound.Net;

/** The stat window (K). */
public class SystemScreen extends Screen {
    private static final int W = 220, H = 178;
    private final List<Button> plus = new ArrayList<>();
    private static final String[] EFFECT = {"melee damage", "speed and dodge", "health", "earlier warnings", "mana and skill damage"};

    public SystemScreen() {
        super(Component.literal("System"));
    }

    @Override
    protected void init() {
        plus.clear();
        for (int i = 0; i < 5; i++) {
            int stat = i;
            Button b = Button.builder(Component.literal("+"),
                            x -> PacketDistributor.sendToServer(new Net.Action(Net.SPEND, stat)))
                    .bounds(width / 2 + W / 2 - 26, height / 2 - H / 2 + 54 + i * 21, 18, 18).build();
            plus.add(addRenderableWidget(b));
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        Hunter h = ClientState.hunter;
        int x = width / 2 - W / 2, y = height / 2 - H / 2;
        g.fill(0, 0, width, height, 0x70000008);
        Hud.panel(g, x, y, W, H);
        g.drawCenteredString(font, h.player ? "STATUS" : "HUNTER LICENSE", width / 2, y + 7, h.player ? Hud.EDGE : 0xFFECC868);
        if (!h.awakened()) {
            g.drawCenteredString(font, "You have not been evaluated.", width / 2, y + 80, Hud.SOFT);
            return;
        }
        g.drawString(font, minecraft.player.getGameProfile().getName(), x + 8, y + 22, Hud.TEXT);
        String rank = h.rankValue().name() + "-Rank " + h.typeValue().title + "  x" + h.rankValue().power;
        g.drawString(font, rank, x + W - 8 - font.width(rank), y + 22, h.rankValue().color);
        g.drawString(font, h.player ? "Level " + h.level + " / " + Hunter.LEVEL_CAP : "Your rank is fixed", x + 8, y + 34, Hud.SOFT);
        if (h.player) {
            String xp = h.level >= Hunter.LEVEL_CAP ? "MAX" : h.xp + " / " + Hunter.xpToNext(h.level) + " XP";
            g.drawString(font, xp, x + W - 8 - font.width(xp), y + 34, Hud.SOFT);
        }
        for (int i = 0; i < 5; i++) {
            int row = y + 54 + i * 21;
            g.fill(x + 6, row - 2, x + W - 6, row + 19, 0x30305080);
            g.drawString(font, Hunter.STATS[i], x + 10, row + 1, Hud.TEXT);
            g.drawString(font, EFFECT[i], x + 10, row + 10, 0xFF5F7698);
            g.drawString(font, Integer.toString(h.stats[i]), x + W - 44, row + 5, Hud.TEXT);
        }
        g.drawCenteredString(font, h.player ? "Points to spend: " + h.points : "A hunter's strength never changes.", width / 2,
                y + H - 14, h.points > 0 ? 0xFFFFD36B : Hud.SOFT);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        Hunter h = ClientState.hunter;
        for (Button b : plus) {
            b.visible = h.player;
            b.active = h.points > 0;
        }
        super.render(g, mouseX, mouseY, partial);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
