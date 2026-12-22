package com.messickmedia.gatebound.client;

import com.mojang.blaze3d.platform.InputConstants;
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
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

import com.messickmedia.gatebound.DaggerItem;
import com.messickmedia.gatebound.Gatebound;
import com.messickmedia.gatebound.Net;
import com.messickmedia.gatebound.Reg;
import com.messickmedia.gatebound.entity.GateEntity;
import com.messickmedia.gatebound.entity.Hollowmaw;

@EventBusSubscriber(modid = Gatebound.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    private ClientSetup() {}

    public static final KeyMapping DODGE = new KeyMapping("key.gatebound.dodge", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.gatebound");
    public static final KeyMapping STATUS = new KeyMapping("key.gatebound.status", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.gatebound");

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        e.register(DODGE);
        e.register(STATUS);
    }

    @SubscribeEvent
    public static void layers(RegisterGuiLayersEvent e) {
        e.registerAboveAll(Reg.id("system"), (g, delta) -> Hud.render(g));
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(Reg.GLOOMFANG.get(), c -> new Glowing<>(c, "gloomfang", 0.5F));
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
            while (DODGE.consumeClick()) {
                if (mc.screen != null) continue;
                float yaw = mc.player.getYRot();
                float f = mc.player.input.forwardImpulse, s = mc.player.input.leftImpulse;
                // no movement key: step back
                yaw = f == 0 && s == 0 ? yaw + 180 : yaw - (float) Math.toDegrees(Math.atan2(s, f));
                PacketDistributor.sendToServer(new Net.Action(Net.DODGE, Math.round(yaw)));
            }
        }

        /** Holding the dagger puts you in Epic Fight's battle stance; putting it away restores what you had. */
        private static void stance(Minecraft mc) {
            LocalPlayerPatch patch = EpicFightCapabilities.getEntityPatch(mc.player, LocalPlayerPatch.class);
            if (patch == null) return;
            boolean dagger = mc.player.getMainHandItem().getItem() instanceof DaggerItem;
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
