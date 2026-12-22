package com.messickmedia.gatebound.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import software.bernie.geckolib.util.Color;

import com.messickmedia.gatebound.HunterClass;
import com.messickmedia.gatebound.HunterWeapon;
import com.messickmedia.gatebound.Gatebound;
import com.messickmedia.gatebound.Net;
import com.messickmedia.gatebound.Reg;
import com.messickmedia.gatebound.entity.Bolt;
import com.messickmedia.gatebound.entity.EvalStone;
import com.messickmedia.gatebound.entity.GateEntity;
import com.messickmedia.gatebound.entity.Gloomfang;
import com.messickmedia.gatebound.entity.Hollowmaw;
import com.messickmedia.gatebound.entity.Sentinel;
import com.messickmedia.gatebound.entity.TownFolk;

@EventBusSubscriber(modid = Gatebound.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    private ClientSetup() {}

    public static final KeyMapping DODGE = new KeyMapping("key.gatebound.dodge", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.gatebound");
    public static final KeyMapping STATUS = new KeyMapping("key.gatebound.status", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.gatebound");

    public static final KeyMapping SKILL1 = new KeyMapping("key.gatebound.skill1", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.gatebound");
    public static final KeyMapping SKILL2 = new KeyMapping("key.gatebound.skill2", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, "key.categories.gatebound");

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        e.register(DODGE);
        e.register(STATUS);
        e.register(SKILL1);
        e.register(SKILL2);
    }

    @SubscribeEvent
    public static void layers(RegisterGuiLayersEvent e) {
        e.registerAboveAll(Reg.id("system"), (g, delta) -> Hud.render(g));
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Reg.GLOOMFANG.get(), c -> new GloomfangRenderer(c));
        e.registerEntityRenderer(Reg.HOLLOWMAW.get(), HollowmawRenderer::new);
        e.registerEntityRenderer(Reg.ARBITER.get(), c -> {
            var r = new Glowing<com.messickmedia.gatebound.entity.Arbiter>(c, "arbiter", 0.0F) {
                @Override
                protected int getBlockLightLevel(com.messickmedia.gatebound.entity.Arbiter god, BlockPos pos) {
                    return 14; // lit as if by its own halo
                }
            };
            r.withScale(2.0F);
            return r;
        });
        e.registerEntityRenderer(Reg.GATE.get(), GateRenderer::new);
        e.registerEntityRenderer(Reg.TOWNFOLK.get(), c -> new Swap<TownFolk>(c, TownFolk::model, 0.5F));
        e.registerEntityRenderer(Reg.SENTINEL.get(), c -> {
            var r = new Swap<Sentinel>(c, s -> s.cantor() ? "cantor" : "sentinel", 1.0F);
            r.withScale(1.6F);
            return r;
        });
        e.registerEntityRenderer(Reg.EVAL_STONE.get(), StoneRenderer::new);
        e.registerEntityRenderer(Reg.BOLT.get(), BoltRenderer::new);
    }

    /** Full bright and translucent, so the swirling layers show through one another. */
    static final class GateRenderer extends GeoEntityRenderer<GateEntity> {
        GateRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<GateEntity>(Reg.id("gate")));
        }

        @Override
        public RenderType getRenderType(GateEntity gate, ResourceLocation texture, MultiBufferSource buffers, float partialTick) {
            return RenderType.entityTranslucent(texture);
        }

        @Override
        protected int getBlockLightLevel(GateEntity gate, BlockPos pos) {
            return 15;
        }
    }

    static final class HollowmawRenderer extends GeoEntityRenderer<Hollowmaw> {
        HollowmawRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<Hollowmaw>(Reg.id("hollowmaw")) {
                @Override
                public ResourceLocation getTextureResource(Hollowmaw boss) {
                    return boss.enraged() ? Reg.id("textures/entity/hollowmaw_rage.png") : super.getTextureResource(boss);
                }
            });
            shadowRadius = 1.2F;
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        @Override
        protected float getDeathMaxRotation(Hollowmaw boss) {
            return 0;
        }
    }

    /** One entity type, several models. */
    static final class Swap<T extends Entity & GeoAnimatable> extends GeoEntityRenderer<T> {
        Swap(EntityRendererProvider.Context ctx, java.util.function.Function<T, String> name, float shadow) {
            super(ctx, new GeoModel<T>() {
                @Override
                public ResourceLocation getModelResource(T t) {
                    return Reg.id("geo/entity/" + name.apply(t) + ".geo.json");
                }

                @Override
                public ResourceLocation getTextureResource(T t) {
                    return Reg.id("textures/entity/" + name.apply(t) + ".png");
                }

                @Override
                public ResourceLocation getAnimationResource(T t) {
                    return Reg.id("animations/entity/" + name.apply(t) + ".animation.json");
                }
            });
            shadowRadius = shadow;
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
    }

    /** Called spirits and raised dead are the same beast in a see-through tint. */
    static final class GloomfangRenderer extends Glowing<Gloomfang> {
        GloomfangRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, "gloomfang", 0.5F);
        }

        @Override
        public RenderType getRenderType(Gloomfang g, ResourceLocation texture, MultiBufferSource buffers, float partialTick) {
            return g.isAlly() ? RenderType.entityTranslucent(texture) : super.getRenderType(g, texture, buffers, partialTick);
        }

        @Override
        public Color getRenderColor(Gloomfang g, float partialTick, int light) {
            return g.isAlly() ? Color.ofRGBA(g.tint() >> 16 & 255, g.tint() >> 8 & 255, g.tint() & 255, 215) : super.getRenderColor(g, partialTick, light);
        }

        @Override
        protected int getBlockLightLevel(Gloomfang g, BlockPos pos) {
            return g.isAlly() ? 15 : super.getBlockLightLevel(g, pos);
        }
    }

    /** The stone stays black; the light it pulls out of you takes the colour of your rank. */
    static final class StoneRenderer extends GeoEntityRenderer<EvalStone> {
        StoneRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<EvalStone>(Reg.id("eval_stone")));
        }

        @Override
        public void renderRecursively(PoseStack pose, EvalStone s, GeoBone bone, RenderType type, MultiBufferSource buffers, VertexConsumer buffer,
                boolean again, float partialTick, int light, int overlay, int colour) {
            boolean c = bone.getName().equals("core");
            super.renderRecursively(pose, s, bone, type, buffers, buffer, again, partialTick, c ? 0xF000F0 : light, overlay, c ? 0xFF000000 | s.color() : colour);
        }
    }

    static final class BoltRenderer extends GeoEntityRenderer<Bolt> {
        BoltRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<Bolt>(Reg.id("bolt")));
        }

        @Override
        public Color getRenderColor(Bolt b, float partialTick, int light) {
            return Color.ofOpaque(b.color());
        }

        @Override
        protected int getBlockLightLevel(Bolt b, BlockPos pos) {
            return 15;
        }

        @Override
        protected void applyRotations(Bolt b, PoseStack pose, float age, float yaw, float partialTick, float scale) {
            pose.mulPose(Axis.YP.rotationDegrees(180 - b.getViewYRot(partialTick)));
            pose.mulPose(Axis.XP.rotationDegrees(-b.getViewXRot(partialTick)));
            float s = b.size();
            if (b.kind() == Bolt.SPIKE) { // shoot up, hold, sink
                float t = b.tickCount + partialTick;
                s *= 1.9F;
                float up = t < 3 ? t / 3 : t > 15 ? Math.max(0.02F, 1 - (t - 15) / 7) : 1;
                pose.scale(s, s, s * Math.max(0.02F, up));
                return;
            }
            pose.scale(s, s, s);
        }
    }

    static class Glowing<T extends Entity & GeoAnimatable> extends GeoEntityRenderer<T> {
        Glowing(EntityRendererProvider.Context ctx, String name, float shadow) {
            super(ctx, new DefaultedEntityGeoModel<T>(Reg.id(name)));
            shadowRadius = shadow;
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        @Override
        protected float getDeathMaxRotation(T animatable) {
            return 0; // the death animation does the falling
        }
    }

    @EventBusSubscriber(modid = Gatebound.ID, value = Dist.CLIENT)
    public static final class Game {
        private static boolean forced;

        /** Heavy impacts kick the camera. */
        @SubscribeEvent
        public static void shake(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles e) {
            float k = (ClientState.shakeUntil - System.currentTimeMillis()) / 700.0F;
            if (k <= 0) return;
            k = Math.min(1.2F, k) * 2.4F;
            double t = System.currentTimeMillis() / 26.0;
            e.setPitch(e.getPitch() + (float) Math.sin(t * 1.3) * k);
            e.setYaw(e.getYaw() + (float) Math.sin(t) * k * 0.6F);
            e.setRoll(e.getRoll() + (float) Math.sin(t * 0.8 + 1) * k);
        }

        @SubscribeEvent
        public static void tick(ClientTickEvent.Post e) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            stance(mc);
            while (STATUS.consumeClick()) mc.setScreen(new SystemScreen());
            while (SKILL1.consumeClick()) PacketDistributor.sendToServer(new Net.Action(Net.SKILL, 0));
            while (SKILL2.consumeClick()) PacketDistributor.sendToServer(new Net.Action(Net.SKILL, 1));
            while (DODGE.consumeClick()) {
                if (mc.screen != null) continue;
                float yaw = mc.player.getYRot();
                float f = mc.player.input.forwardImpulse, s = mc.player.input.leftImpulse;
                // no movement key: step back
                yaw = f == 0 && s == 0 ? yaw + 180 : yaw - (float) Math.toDegrees(Math.atan2(s, f));
                PacketDistributor.sendToServer(new Net.Action(Net.DODGE, Math.round(yaw)));
            }
        }

        /** Holding a hunter weapon puts you in Epic Fight's battle stance; putting it away restores what you had. */
        private static void stance(Minecraft mc) {
            LocalPlayerPatch patch = EpicFightCapabilities.getEntityPatch(mc.player, LocalPlayerPatch.class);
            if (patch == null) return;
            boolean dagger = mc.player.getMainHandItem().getItem() instanceof HunterWeapon w && w.type != HunterClass.RANGER;
            if (dagger && patch.isVanillaMode()) {
                patch.toEpicFightMode(true);
                forced = true;
            } else if (!dagger && forced) {
                patch.toVanillaMode(true);
                forced = false;
            }
        }
    }
}
