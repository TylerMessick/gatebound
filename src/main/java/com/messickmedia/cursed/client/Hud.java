package com.messickmedia.cursed.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import com.messickmedia.cursed.Kit;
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

    /** He has no energy at all; the same bar is his breath. */
    static boolean empty() { return Fx.empty(Minecraft.getInstance().player.getId()); }

    private static int luck() { return Fx.tech.jackpot() <= 0 ? 0 : (int) Math.max(0, Fx.tech.jackpot() - (Fx.now() - Fx.techAt)); }

    static float max(Net.Self s) { return 100 + 2 * s.level() + 9 * s.reserves(); }

    static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.player.isSpectator() || mc.screen instanceof FlowWheel) return;
        if (Fx.cutIn()) return;
        if (ClientEvents.Game.techHeld > 3) moves(g);
        machine(g);
        Net.Self s = Fx.self;
        int color = empty() ? 0xFFD4DCE8 : 0xFF000000 | s.color(), w = 100, h = 34, x = 4, y = g.guiHeight() - h - 4;
        if (x + w > g.guiWidth() / 2 - 95) y -= 22;                              // narrow window: stay above the hotbar
        g.fill(x, y, x + w, y + h, 0xA00A0C12);
        g.fill(x, y, x + 1, y + h, color);
        man(g, x + 5, y + 6, s.flow(), s.color(), 1);
        int bx = x + 24, bw = w - 29;
        float small = Ui.small(), k = Mth.clamp(Mth.lerp(mc.getTimer().getGameTimeDeltaPartialTick(false), Fx.energyO, Fx.energy) / max(s), 0, 1);
        boolean tag = s.zone() > 0 || s.points() > 0;
        Ui.text(g, luck() > 0 ? Component.translatable("cursedflow.jackpot", luck() / 1200, String.format("%02d", luck() / 20 % 60)) : Component.translatable(empty() ? "cursedflow.flow.body" : "cursedflow.flow." + s.flow()), bx, y + 4, tag ? bw - 24 : bw, 1, 0, empty() ? Ui.WHITE : s.flow() == 0 ? Ui.DIM : 0xFF000000 | mix(s.color(), 0xFFFFFF, 0.25F));
        if (tag) Ui.text(g, s.zone() > 0 ? Component.translatable("cursedflow.zone") : Component.literal("+" + s.points()), bx + bw, y + 4, 22, 1, 2, s.zone() > 0 ? 0xFFFF5A64 : 0xFFFFE08A);
        int won = luck();
        int bar = won > 0 ? 0xFF000000 | Mth.hsvToRgb(Fx.now() * 0.01F % 1, 0.45F, 1) : color;
        Ui.bar(g, bx, y + 14, bw, 5, k, bar);
        if (won > 0) Ui.bar(g, bx, y + 19, bw, 1, won / (float) com.messickmedia.cursed.Gamble.JACKPOT, 0xFFFFC24A);
        if (s.zone() > 0) Ui.bar(g, bx, y + 19, bw, 1, s.zone() / 600F, 0xFFFF2A3A);
        Ui.text(g, Component.translatable("cursedflow.standing", Component.translatable("cursedflow.grade." + (4 - Fx.way.rank())), s.level()), bx, y + 22, bw, small, 0, Ui.SOFT);
        Ui.bar(g, bx, y + 31, bw, 1, s.xp() / (30F + s.level() * 9), s.level() >= com.messickmedia.cursed.Path.CAP[Fx.way.rank()] && Fx.way.rank() < 4 ? 0xFFFFE08A : Ui.WHITE);
    }

    /** The numbers, for whoever is inside. */
    private static void machine(GuiGraphics g) {
        var q = Fx.reel;
        if (!Fx.gamble || Fx.domainTime() < 0 || q == null || Fx.centre.distanceTo(Minecraft.getInstance().player.position()) > 18) return;
        int w = 132, h = 30, x = (g.guiWidth() - w) / 2, y = 16;
        net.minecraft.world.phys.Vec3 l = Fx.lamp();
        int c = 0xFF000000 | (int) (l.x * 255) << 16 | (int) (l.y * 255) << 8 | (int) (l.z * 255);
        g.fill(x, y, x + w, y + h, 0xC00A0C12);
        g.fill(x, y, x + 1, y + h, c);
        for (int i = 0; i < 3; i++) {
            int a = x + 7 + i * 17, d = Math.floorMod(Math.round(Fx.SPIN[i]), 7) + 1;
            boolean stands = Math.abs(Fx.SPIN[i] - Fx.SPINO[i]) < 0.12F;
            g.fill(a, y + 5, a + 15, y + 25, 0xFF1A1D26);
            Ui.text(g, Component.literal("" + d), a + 5, y + 11, 12, 1, 0, stands ? d == 7 ? 0xFFFF4A3A : Ui.WHITE : Ui.DIM);
        }
        float small = Ui.small();
        boolean scene = q.scene() > 0 && q.phase() != com.messickmedia.cursed.Gamble.MISS;
        Ui.text(g, Component.translatable(scene ? "cursedflow.scene." + q.scene() : "cursedflow.reels"), x + 62, y + 6, w - 66, small, 0, scene ? c : Ui.SOFT);
        Ui.text(g, Component.translatable("cursedflow.chances", q.left()), x + 62, y + 18, w - 66, small, 0, Ui.SOFT);
    }

    /** What the technique can do, with the key for it; what is missing, if it cannot. */
    static void moves(GuiGraphics g) {
        Net.Tech t = Fx.tech;
        Kit k = t.moves();
        if (k == null) return;
        int on = 0xFF000000 | k.color, soft = 0xFF000000 | mix(k.color, 0xFFFFFF, 0.45F);
        int w = 164, h = 15, x = g.guiWidth() / 2 + 26, y = g.guiHeight() / 2 - Kit.COUNT * (h + 2) / 2;
        w = Math.min(w, g.guiWidth() - x - 6);
        float small = Ui.small(), low_ = (1 - small) * 4;
        var o = Minecraft.getInstance().options;
        net.minecraft.client.KeyMapping[] keys = {ClientEvents.TECH, o.keyAttack, o.keyUse, ClientEvents.HEAVY, ClientEvents.LAUNCH, ClientEvents.DASH, ClientEvents.STEP};
        Ui.text(g, Component.translatable("cursedflow.kit." + k.id()), x, y - 13, w - 62, 1, 0, soft);
        if (k == Kit.MANIPULATION) for (int i = 0; i < 3; i++) Ui.text(g, Component.translatable("cursedflow.kept", Component.translatable("cursedflow.curse." + i), t.souls() >> i * 8 & 255), x + 5 + i * (w - 5) / 3, y + Kit.COUNT * (h + 2) + 2, w / 3 - 4, small, 0, (t.souls() >> i * 8 & 255) > 0 ? soft : Ui.DIM);
        if (k == Kit.IDLE && t.burnt() <= 0) Ui.text(g, Component.translatable("cursedflow.souls", t.souls()), x + w, y - 13, 60, small, 2, soft);
        if ((k == Kit.COPY_WHOLE || k == Kit.COPY) && t.burnt() <= 0 && (t.souls() >> 12 & 1023) > 0) Ui.text(g, Component.translatable("cursedflow.stays", t.souls() >> 12 & 1023), x + w, y - 13, 60, small, 2, soft);
        if (t.burnt() > 0) Ui.text(g, Component.translatable("cursedflow.burnt", (int) Math.ceil(Math.max(0, t.burnt() - (Fx.now() - Fx.techAt)) / 20)), x + w, y - 13, 60, small, 2, Ui.SOFT);
        for (int i = 0; i < Kit.COUNT; i++) {
            float left = Fx.left(i);
            boolean low = Fx.self.level() < k.level[i] && !Minecraft.getInstance().player.isCreative(), shut = (t.shut() >> i & 1) != 0, held = t.infinity() && i == com.messickmedia.cursed.Limitless.INFINITY, no = low || shut || left > 0 || t.burnt() > 0;
            int q = y + i * (h + 2);
            g.fill(x, q, x + w, q + h, 0xC00A0C12);
            if (held) g.fill(x, q, x + w, q + h, 0x40000000 | k.color);
            if (left > 0) g.fill(x, q, x + (int) (w * left / Math.max(1, t.full()[i])), q + h, 0x50000000 | k.color);
            g.fill(x, q, x + 1, q + h, no && !held ? 0xFF3A3D48 : on);
            Component key = i == 0 ? Component.translatable("cursedflow.tap", keys[i].getTranslatedKeyMessage()) : i == 1 ? Component.translatable("cursedflow.left") : i == 2 ? Component.translatable("cursedflow.right") : keys[i].getTranslatedKeyMessage();
            Ui.text(g, key, x + 5, q + 4 + low_, 30, small, 0, no ? Ui.DIM : soft);
            Ui.text(g, Component.translatable("cursedflow.move." + k.id() + "." + i + (k == Kit.IDLE && i == com.messickmedia.cursed.Idle.RESHAPE && Fx.self.zone() > 0 ? ".form" : k == Kit.MANIPULATION && i == 0 && (t.souls() >> 24 & 1) != 0 ? ".drawn" : k == Kit.TIDES && i == 0 && t.souls() == 1 ? ".swarm" : k == Kit.COPY_WHOLE && i == 0 ? "." + (t.souls() >> 8 & 15) : "")).append(k == Kit.COPY_WHOLE && i == com.messickmedia.cursed.Vow.COPIED ? lent(t.souls()) : Component.empty()), x + 38, q + 4, w - 82, 1, 0, no && !held ? Ui.DIM : Ui.WHITE);
            Component why = held && t.air() > 0 ? Component.translatable("cursedflow.air", (int) Math.ceil(t.air() / 20F)) : held ? Component.translatable("cursedflow.held") : low ? Component.translatable("cursedflow.need.level", k.level[i]) : left > 0 ? Component.literal(String.format("%.1f", left / 20)) : shut ? k == Kit.MANIPULATION ? Component.translatable("cursedflow.need.curses", i == com.messickmedia.cursed.Manipulation.UZUMAKI ? com.messickmedia.cursed.Manipulation.NEEDS : 1) : Component.translatable(k == Kit.IDLE ? "cursedflow.need.souls" : "cursedflow.need.both", k == Kit.IDLE ? com.messickmedia.cursed.Idle.NEEDS[i] : 0) : null;
            if (why == null && Fx.way.level(k, i) > 1) Ui.text(g, Component.translatable("cursedflow.roman." + Fx.way.level(k, i)), x + w - 6, q + 4 + low_, 20, small, 2, Fx.way.level(k, i) == 5 ? 0xFFFFE08A : soft);
            if (why != null) Ui.text(g, why, x + w - 4, q + 4 + low_, 38, small, 2, Ui.SOFT);
        }
    }

    private static final String[] LENT = {"shrine.0", "limitless.1", "love_train.3", "idle.1", "manipulation.1", "tides.3", "ten_shadows.1", "plants.2"};

    /** Which of the copied ones is ready. */
    private static Component lent(int bits) {
        int i = bits & 15;
        return Component.literal(": ").append((bits >> 24 & 1) != 0 ? Component.translatable("cursedflow.anysword") : i == 0 ? Component.translatable("cursedflow.nothing") : Component.translatable("cursedflow.move." + LENT[Math.min(LENT.length, i) - 1]));
    }
}
