package com.messickmedia.drownedmoon.client;

import java.io.IOException;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import com.messickmedia.drownedmoon.DrownedMoon;
import com.messickmedia.drownedmoon.Net;
import com.messickmedia.drownedmoon.Power;

@EventBusSubscriber(modid = DrownedMoon.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientEvents {
    private ClientEvents() {}

    static final KeyMapping[] KEYS = new KeyMapping[4];
    static final String[] NAMES = {"Crescent Cut", "Tidebreaker", "Undertow", "Drowned Moon"};

    static {
        int[] k = {GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_C, GLFW.GLFW_KEY_V};
        for (int i = 0; i < 4; i++) KEYS[i] = new KeyMapping("key.drownedmoon." + i, InputConstants.Type.KEYSYM, k[i], "key.categories.drownedmoon");
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        for (KeyMapping k : KEYS) e.register(k);
    }

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent e) throws IOException {
        reg(e, "domain", DefaultVertexFormat.POSITION_TEX, s -> Pipeline.domain = s);
        reg(e, "thing", DefaultVertexFormat.POSITION_COLOR_NORMAL, s -> Pipeline.thing = s);
        reg(e, "blade", DefaultVertexFormat.POSITION_TEX_COLOR, s -> Pipeline.blade = s);
        reg(e, "bright", DefaultVertexFormat.POSITION_TEX, s -> Pipeline.bright = s);
        reg(e, "blur", DefaultVertexFormat.POSITION_TEX, s -> Pipeline.blur = s);
        reg(e, "grade", DefaultVertexFormat.POSITION_TEX, s -> Pipeline.grade = s);
    }

    private static void reg(RegisterShadersEvent e, String name, VertexFormat f, java.util.function.Consumer<ShaderInstance> set) throws IOException {
        e.registerShader(new ShaderInstance(e.getResourceProvider(), DrownedMoon.id(name), f), set);
    }

    @SubscribeEvent
    public static void hud(RegisterGuiLayersEvent e) {
        e.registerAboveAll(DrownedMoon.id("hud"), (g, d) -> draw(g));
    }

    private static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || Fx.domainTime() >= 0) return;
        int y = g.guiHeight() - 62;
        for (int i = 0; i < 4; i++) {
            float left = Fx.FULL[i] == 0 ? 0 : Mth.clamp((Fx.READY[i] - Fx.now()) / Fx.FULL[i], 0, 1);
            int x = 8, w = 92;
            g.fill(x, y + i * 13, x + w, y + i * 13 + 11, 0x90060B18);
            g.fill(x, y + i * 13, x + (int) (w * (1 - left)), y + i * 13 + 11, left > 0 ? 0x402F6FD0 : 0x70317FE8);
            String key = KEYS[i].getTranslatedKeyMessage().getString().toUpperCase();
            g.drawString(mc.font, key, x + 3, y + i * 13 + 2, left > 0 ? 0xFF6B7A94 : 0xFF9FDCFF);
            g.drawString(mc.font, NAMES[i], x + 14, y + i * 13 + 2, left > 0 ? 0xFF6B7A94 : 0xFFFFFFFF);
        }
    }

    @EventBusSubscriber(modid = DrownedMoon.ID, value = Dist.CLIENT)
    public static final class Game {
        private static double n(double t, int s) {
            return Math.sin(t * 1.9 + s * 2.1) * 0.6 + Math.sin(t * 3.7 + s * 5.3) * 0.4;
        }

        @SubscribeEvent
        public static void tick(ClientTickEvent.Post e) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null || mc.isPaused()) return;
            if (!mc.level.tickRateManager().runsNormally()) return;
            Fx.tick();
            for (int i = 0; i < 4; i++) while (KEYS[i].consumeClick()) if (mc.screen == null) PacketDistributor.sendToServer(new Net.Cast(i));
        }

        @SubscribeEvent
        public static void level(RenderLevelStageEvent e) {
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) Pipeline.ground();
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) Pipeline.render(e.getModelViewMatrix(), e.getProjectionMatrix(), e.getCamera());
        }

        /** Hits throw the camera, and it takes time to settle. */
        @SubscribeEvent
        public static void camera(ViewportEvent.ComputeCameraAngles e) {
            float s = Fx.trauma * Fx.trauma;
            if (Fx.cutIn()) return;
            double t = Fx.now();
            e.setPitch(e.getPitch() + (float) n(t, 1) * s * 4.2F + Fx.kick * 2.4F);
            e.setYaw(e.getYaw() + (float) n(t, 2) * s * 3.4F);
            e.setRoll(e.getRoll() + (float) n(t, 3) * s * 5.0F);
        }

        @SubscribeEvent
        public static void fov(ViewportEvent.ComputeFov e) {
            float t = Fx.domainTime();
            double f = e.getFOV() * (1 + Fx.kick * 0.11);
            if (Fx.cutIn()) f = 31 - 5 * Mth.clamp(t / 40F, 0, 1);
            else if (t >= 0 && Fx.mine()) {
                float open = Mth.clamp((t - Power.BURST) / 22F, 0, 1), hush = Mth.clamp((t - Power.HUSH) / 15F, 0, 1) * Mth.clamp((Power.LAST + 1 - t) / 1.5F, 0, 1);
                f = e.getFOV() * (1 + 0.38 * Math.pow(1 - open, 3)) - 14 * hush;
            }
            e.setFOV(f);
        }

        @SubscribeEvent
        public static void hand(RenderHandEvent e) {
            if (Fx.domainTime() >= 0 && Fx.mine()) e.setCanceled(true);
        }

        @SubscribeEvent
        public static void move(MovementInputUpdateEvent e) {
            float t = Fx.domainTime();
            if (t < 0 || t > Power.TOLL - 6 || !Fx.mine()) return;
            var i = e.getInput();
            i.forwardImpulse = i.leftImpulse = 0;
            i.jumping = i.shiftKeyDown = false;
        }

        @SubscribeEvent
        public static void leave(ClientPlayerNetworkEvent.LoggingOut e) {
            Fx.reset();
        }
    }
}
