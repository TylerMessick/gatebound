package com.messickmedia.cursed.client;

import java.io.IOException;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import com.messickmedia.cursed.CursedFlow;
import com.messickmedia.cursed.Fight;
import com.messickmedia.cursed.Net;
import com.messickmedia.cursed.Limitless;
import com.messickmedia.cursed.Shrine;
import com.messickmedia.cursed.curse.Curse;

@EventBusSubscriber(modid = CursedFlow.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientEvents {
    private ClientEvents() {}

    static final KeyMapping FLOW = key("flow", GLFW.GLFW_KEY_G), HEAVY = key("heavy", GLFW.GLFW_KEY_Z), LAUNCH = key("launch", GLFW.GLFW_KEY_X), DASH = key("dash", GLFW.GLFW_KEY_C), STEP = key("step", GLFW.GLFW_KEY_V), SHEET = key("sheet", GLFW.GLFW_KEY_K), TECH = key("tech", GLFW.GLFW_KEY_R);

    private static KeyMapping key(String n, int k) { return new KeyMapping("key.cursedflow." + n, InputConstants.Type.KEYSYM, k, "key.categories.cursedflow"); }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) { for (KeyMapping k : new KeyMapping[]{FLOW, HEAVY, LAUNCH, DASH, STEP, SHEET, TECH}) e.register(k); }

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent e) throws IOException {
        reg(e, "domain", DefaultVertexFormat.POSITION_TEX, s -> Pipeline.domain = s);
        reg(e, "thing", DefaultVertexFormat.POSITION_COLOR_NORMAL, s -> Pipeline.thing = s);
        reg(e, "blade", DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, s -> Pipeline.blade = s);
        reg(e, "flame", DefaultVertexFormat.POSITION_TEX_COLOR, s -> Flames.shader = s);
        reg(e, "orb", DefaultVertexFormat.POSITION_TEX_COLOR, s -> Pipeline.orb = s);
        reg(e, "bright", DefaultVertexFormat.POSITION_TEX, s -> Pipeline.bright = s);
        reg(e, "blur", DefaultVertexFormat.POSITION_TEX, s -> Pipeline.blur = s);
        reg(e, "grade", DefaultVertexFormat.POSITION_TEX, s -> Pipeline.grade = s);
    }

    private static void reg(RegisterShadersEvent e, String name, VertexFormat f, java.util.function.Consumer<ShaderInstance> set) throws IOException { e.registerShader(new ShaderInstance(e.getResourceProvider(), CursedFlow.id(name), f), set); }

    @SubscribeEvent
    public static void hud(RegisterGuiLayersEvent e) { e.registerAboveAll(CursedFlow.id("hud"), (g, d) -> Hud.draw(g)); }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(CursedFlow.REMADE.get(), RemadeRenderer::new);
        e.registerEntityRenderer(CursedFlow.RAY.get(), RayRenderer::new);
        e.registerEntityRenderer(CursedFlow.SHADE.get(), ShadeRenderer::new);
        e.registerEntityRenderer(CursedFlow.WRETCH.get(), c -> new CurseRenderer(c, "wretch", 0.5F));
        e.registerEntityRenderer(CursedFlow.GAUNT.get(), c -> new CurseRenderer(c, "gaunt", 0.5F));
        e.registerEntityRenderer(CursedFlow.BELLOWS.get(), c -> new CurseRenderer(c, "bellows", 1.0F));
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) { for (String s : new String[]{"wretch", "gaunt", "bellows", "stoop", "lank", "isomer", "ray", "houndw", "houndk", "totality", "tiger", "general", "rika"}) e.registerLayerDefinition(CurseModel.layer(s), () -> CurseModel.build(s)); }

    @SubscribeEvent
    public static void players(EntityRenderersEvent.AddLayers e) { for (var s : e.getSkins()) if (e.getSkin(s) instanceof PlayerRenderer r) r.addLayer(new Flames(r)); }

    /** While the technique key is held, the Six Eyes show everyone within 40 blocks, through walls. */
    public static boolean sees(net.minecraft.world.entity.Entity e) {
        var p = Minecraft.getInstance().player;
        if (p == null || Game.techHeld < 3 || e == p || !(e instanceof LivingEntity t) || !t.isAlive()) return false;
        return Fx.LOOKS.get(p.getId()) instanceof Net.Look l && l.eyes() && !Fx.empty(t.getId()) && e.distanceToSqr(p) < 1600;
    }

    static void send(int what, int arg) { PacketDistributor.sendToServer(new Net.Act(what, arg)); }

    @EventBusSubscriber(modid = CursedFlow.ID, value = Dist.CLIENT)
    public static final class Game {
        private static int held;
        private static boolean blocking;

        private static double n(double t, int s) { return Math.sin(t * 1.9 + s * 2.1) * 0.6 + Math.sin(t * 3.7 + s * 5.3) * 0.4; }

        /** Fists up: empty-handed or with a cursed blade. */
        static boolean ready(LocalPlayer p) { return !p.isSpectator() && p.getVehicle() == null && (Fight.blade(p) || p.getMainHandItem().isEmpty() && (Fx.self.flow() != 0 || Fx.empty(p.getId()))); }

        @SubscribeEvent
        public static void tick(ClientTickEvent.Post e) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null || mc.isPaused() || !mc.level.tickRateManager().runsNormally()) return;
            Fx.tick();
            BoxModel.Kit.warm();
            if (!Fx.way.chosen() && mc.screen == null && mc.player.isAlive() && mc.player.tickCount > 10) mc.setScreen(new ChooseScreen());
            if (mc.player.tickCount == 60) Temple.load();
            LocalPlayer p = mc.player;
            boolean free = mc.screen == null && !p.isSpectator(), hands = free && p.getVehicle() == null && (p.getMainHandItem().isEmpty() || Fight.blade(p));
            if (free && FLOW.isDown() && !Hud.empty()) {
                if (++held == 6) mc.setScreen(new FlowWheel());
            } else {
                if (held > 0 && held < 6 && free) send(Net.FLOW, Fx.self.flow() == 0 ? last : 0);
                held = 0;
            }
            if (Fx.self.flow() != 0) last = Fx.self.flow();
            boolean tech = free && TECH.isDown() && Fx.tech.moves() != null;
            if (tech) {                                                      // held: the other keys belong to the technique
                if (++techHeld == 1) techUsed = false;
                while (HEAVY.consumeClick()) tech(3);
                while (LAUNCH.consumeClick()) tech(4);
                while (DASH.consumeClick()) tech(5);
                while (STEP.consumeClick()) tech(6);
            } else if (!FilmClient.ON) {
                if (techHeld > 0 && techHeld < 9 && !techUsed && free) send(Net.TECH, 0);
                techHeld = 0;
            }
            while (HEAVY.consumeClick()) if (hands) send(Net.HEAVY, 0);
            while (LAUNCH.consumeClick()) if (hands) send(Net.LAUNCH, 0);
            while (DASH.consumeClick()) if (hands) send(Net.DASH, 0);
            while (STEP.consumeClick()) if (free) send(Net.STEP, p.input.leftImpulse < 0 ? 2 : p.input.leftImpulse > 0 ? 3 : p.input.forwardImpulse > 0 ? 0 : 1);
            while (SHEET.consumeClick()) if (free) mc.setScreen(new SheetScreen());
            if (!mc.options.keyAttack.isDown() && !mc.options.keyUse.isDown()) techClick = false;
            boolean want = free && !tech && ready(p) && mc.options.keyUse.isDown() && !Poses.busy(p.getId()) | blocking;
            if (want != blocking) {
                blocking = want;
                send(Net.BLOCK, want ? 1 : 0);
            }
        }

        private static int last = 1;
        static int techHeld;
        private static boolean techUsed, techClick;

        private static void tech(int slot) {
            techUsed = true;
            send(Net.TECH, slot);
        }

        /** The left button: a strike when there is somebody to strike or nothing to dig, and digging as always otherwise. */
        @SubscribeEvent
        public static void click(InputEvent.InteractionKeyMappingTriggered e) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (p != null && techHeld > 0 && !p.isSpectator() && (e.isAttack() || e.isUseItem())) {
                e.setSwingHand(false);
                e.setCanceled(true);
                if (!techClick) tech(e.isAttack() ? 1 : 2);
                techClick = true;
                return;
            }
            if (p == null || !ready(p)) return;
            if (e.isUseItem()) {
                if (mc.hitResult == null || mc.hitResult.getType() != HitResult.Type.BLOCK || Poses.TRACKS.containsKey(p.getId())) {
                    e.setSwingHand(false);
                    e.setCanceled(true);
                }
                return;
            }
            if (!e.isAttack()) return;
            Vec3 f = p.getLookAngle();
            boolean near = !mc.level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(6), t -> t != p && t.isAlive() && t.position().subtract(p.position()).normalize().dot(f) > 0.2).isEmpty();
            if (!near && !Poses.busy(p.getId()) && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK) return;
            e.setSwingHand(false);
            e.setCanceled(true);
            send(Net.STRIKE, Math.round(Poses.progress(p.getId())));
        }

        @SubscribeEvent
        public static void level(RenderLevelStageEvent e) {
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) Flames.begin();
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) Pipeline.ground();
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
                if (!Fx.cutIn()) Beasts.world(e.getCamera().getPosition(), Fx.now());
                inside(e);
            }
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
                Pipeline.render(e.getModelViewMatrix(), e.getProjectionMatrix(), e.getCamera());
                Flames.end();
            }
        }

        /** In first person a move is his own body doing it: the arms and legs of the real pose, seen from the eyes. */
        private static void inside(RenderLevelStageEvent e) {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            if (p == null || !mc.options.getCameraType().isFirstPerson() || !Poses.busy(p.getId()) || p.isInvisible()) return;
            float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false), eye = p.getEyeHeight();
            float yaw = e.getCamera().getYRot(), pitch = e.getCamera().getXRot(), a = p.yBodyRot, b = p.yBodyRotO;
            PoseStack ps = new PoseStack();
            ps.mulPose(Axis.YP.rotationDegrees(-yaw));
            ps.mulPose(Axis.XP.rotationDegrees(pitch));
            ps.mulPose(Axis.YP.rotationDegrees(yaw));
            Vec3 f = Vec3.directionFromRotation(0, yaw);
            p.yBodyRot = p.yBodyRotO = yaw;
            Poses.inside = true;
            var d = mc.getEntityRenderDispatcher();
            d.setRenderShadow(false);
            var buf = mc.renderBuffers().bufferSource();
            d.render(p, f.x * 0.04, -eye + 0.24, f.z * 0.04, yaw, pt, ps, buf, d.getPackedLightCoords(p, pt));
            buf.endBatch();
            d.setRenderShadow(true);
            Poses.inside = false;
            p.yBodyRot = a;
            p.yBodyRotO = b;
        }

        @SubscribeEvent
        public static void hand(RenderHandEvent e) { if (Poses.busy(Minecraft.getInstance().player.getId())) e.setCanceled(true); }

        /** While he fights, his body faces where he looks. */
        @SubscribeEvent
        public static void face(RenderPlayerEvent.Pre e) {
            Player p = e.getEntity();
            if (Fx.gone(p.getId())) {
                e.setCanceled(true);
                return;
            }
            Poses.Track k = Poses.TRACKS.get(p.getId());
            if (k == null || k.w <= 0) return;
            p.yBodyRot = Mth.approachDegrees(p.yBodyRot, p.yHeadRot, 60);
            p.yBodyRotO = Mth.approachDegrees(p.yBodyRotO, p.yHeadRotO, 60);
        }

        /** A soul pulled out of shape takes the body with it. */
        @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
        public static void warp(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?, ?> e) {
            Fx.Warp w = Fx.WARPS.get(e.getEntity().getId());
            if (w == null) return;
            float t = Fx.now() - w.start(), k = Mth.clamp(t / w.life(), 0, 1), much = w.much() * Mth.sin((float) Math.sqrt(k) * Mth.PI);
            if (!pushed.add(e.getEntity().getId())) return;                                       // drawn twice at once: leave it
            PoseStack ps = e.getPoseStack();
            ps.pushPose();
            float h = e.getEntity().getBbHeight();
            if (w.own()) {                                                                       // his own: small, and back
                float z = 1 - 0.72F * much;
                ps.scale(z, z, z);
                return;
            }
            float a = Mth.sin(t * 1.15F) * much, b = Mth.sin(t * 0.83F + 2) * much, c = Mth.sin(t * 1.4F + 4) * much;
            ps.last().pose().mul(new org.joml.Matrix4f(1 + 0.55F * a, 0.10F * c, 0.22F * b, 0, 0.34F * b, 1 - 0.38F * a + 0.18F * much, 0.30F * c, 0, -0.20F * c, 0.12F * a, 1 + 0.45F * b, 0, 0, 0, 0, 1));
            ps.translate(0, 0.02F * h * much, 0);
        }

        /** Whose stack was pushed and not yet popped. Other mods may draw somebody themselves, and then the second half never comes. */
        private static final java.util.Set<Integer> pushed = new java.util.HashSet<>();

        @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST, receiveCanceled = true)
        public static void unwarp(net.neoforged.neoforge.client.event.RenderLivingEvent.Post<?, ?> e) { if (pushed.remove(e.getEntity().getId())) e.getPoseStack().popPose(); }

        @SubscribeEvent
        public static void camera(ViewportEvent.ComputeCameraAngles e) {
            if (Fx.cutIn()) return;
            float s = Fx.trauma * Fx.trauma;
            double t = Fx.now();
            e.setPitch(e.getPitch() + (float) n(t, 1) * s * 3.0F + Fx.kick * 1.5F);
            e.setYaw(e.getYaw() + (float) n(t, 2) * s * 2.4F);
            e.setRoll(e.getRoll() + (float) n(t, 3) * s * 3.4F);
        }

        @SubscribeEvent
        public static void fov(ViewportEvent.ComputeFov e) {
            if (!e.usedConfiguredFov()) return;
            float t = Fx.domainTime();
            double f = e.getFOV() * (1 - Fx.kick * 0.07);
            if (Fx.cutIn()) f = 31 - 5 * Mth.clamp(t / 40F, 0, 1);
            else if (t >= 0 && Fx.mine() && (Fx.hollow || Fx.sealed())) f *= 1 + 0.5 * Math.pow(1 - Mth.clamp((t - Fx.burst()) / 18F, 0, 1), 3);
            else if (t >= 0 && Fx.mine()) {
                float open = Mth.clamp((t - Shrine.BURST) / 22F, 0, 1), hush = Mth.clamp((t - Shrine.HUSH) / 15F, 0, 1) * Mth.clamp((Shrine.LAST + 1 - t) / 1.5F, 0, 1);
                f *= 1 + 0.38 * Math.pow(1 - open, 3);
                f -= 14 * hush;
            }
            e.setFOV(f);
        }

        /** Rooted while the domain opens, while he chants and while he draws. */
        @SubscribeEvent
        public static void move(net.neoforged.neoforge.client.event.MovementInputUpdateEvent e) {
            float t = Fx.domainTime();
            boolean opening = t >= 0 && t < (Fx.sealed() ? Fx.burst() + 6 : Fx.hollow ? Limitless.V_BURST + 8 : Shrine.TOLL - 6) && Fx.mine();
            if (!opening && Fx.tech.chant() == 0 && !Poses.doing(e.getEntity().getId(), "arrow") && !Poses.doing(e.getEntity().getId(), "web") && !Poses.doing(e.getEntity().getId(), "purple")) return;
            var i = e.getInput();
            i.forwardImpulse = i.leftImpulse = 0;
            i.jumping = false;
        }

        @SubscribeEvent
        public static void leave(ClientPlayerNetworkEvent.LoggingOut e) { Fx.reset(); }
    }
}
