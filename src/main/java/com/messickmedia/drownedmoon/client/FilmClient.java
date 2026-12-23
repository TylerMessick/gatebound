package com.messickmedia.drownedmoon.client;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import com.messickmedia.drownedmoon.DrownedMoon;
import com.messickmedia.drownedmoon.Net;
import com.messickmedia.drownedmoon.Power;

/** CI only (-Ddrownedmoon.film=true): uses every move in a real world, checks it worked, and films it in slow motion. */
@EventBusSubscriber(modid = DrownedMoon.ID, value = Dist.CLIENT)
public final class FilmClient {
    private FilmClient() {}

    static final boolean ON = Boolean.getBoolean("drownedmoon.film");
    private static final float SLOW = 1.5F; // server ticks per real second while filming
    private static final ExecutorService DISK = Executors.newFixedThreadPool(3);
    private static final Semaphore ROOM = new Semaphore(24);
    private static final List<Step> STEPS = new ArrayList<>();
    private static boolean opened;
    private static int tick, next, frame, segment = -1;
    private static float lastShot = -9;
    private static volatile BlockPos stage;
    private static float yaw;
    private static boolean searching;
    private static volatile List<LivingEntity> wave = List.of();
    private static volatile float before;

    private record Step(int at, Runnable run) {}

    private static void log(String s) {
        System.out.println("FILM " + s);
    }

    private static void step(int wait, Runnable run) {
        next += wait;
        STEPS.add(new Step(next, run));
    }

    private static void server(java.util.function.Consumer<ServerPlayer> run) {
        var s = Minecraft.getInstance().getSingleplayerServer();
        s.execute(() -> {
            try {
                run.accept(s.getPlayerList().getPlayers().get(0));
            } catch (Exception ex) {
                log("FAIL " + ex);
                ex.printStackTrace();
            }
        });
    }

    private static int top(ServerLevel l, int x, int z) {
        l.getChunk(x >> 4, z >> 4);
        return l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
    }

    /** The flattest open grass near the closest plains, and the direction with the clearest view. */
    private static void findStage(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        var found = l.findClosestBiome3d(b -> b.is(Biomes.PLAINS), p.blockPosition(), 6000, 32, 64);
        BlockPos c = found == null ? p.blockPosition() : found.getFirst();
        double best = 1e9;
        BlockPos pick = null;
        for (int ox = -64; ox <= 64; ox += 16) for (int oz = -64; oz <= 64; oz += 16) for (int d = 0; d < 4; d++) {
            int x = c.getX() + ox, z = c.getZ() + oz, y = top(l, x, z);
            Vec3 f = Vec3.directionFromRotation(0, d * 90);
            double cost = 0;
            for (int a = -4; a <= 20; a += 3) for (int b = -9; b <= 9; b += 3) {
                int qx = x + (int) Math.round(f.x * a - f.z * b), qz = z + (int) Math.round(f.z * a + f.x * b), qy = top(l, qx, qz);
                cost += Math.pow(qy - y, 2) + (l.getBlockState(new BlockPos(qx, qy - 1, qz)).is(BlockTags.DIRT) ? 0 : 6);
            }
            if (cost < best) {
                best = cost;
                pick = new BlockPos(x, y, z);
                yaw = d * 90;
            }
        }
        for (BlockPos q : BlockPos.betweenClosed(pick.offset(-26, -4, -26), pick.offset(26, 8, 26)))
            if (l.getBlockState(q).canBeReplaced() && l.getFluidState(q).isEmpty() && !l.getBlockState(q).isAir()) l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2); // mow
        stage = pick;
        log("stage " + stage + " yaw " + yaw + " cost " + best);
    }

    private static void place(ServerPlayer p) {
        p.teleportTo(p.serverLevel(), stage.getX() + 0.5, stage.getY(), stage.getZ() + 0.5, yaw, 6);
    }

    /** Spawns targets at (ahead, sideways) offsets. */
    private static void wave(ServerPlayer p, double health, double[]... at) {
        ServerLevel l = p.serverLevel();
        l.getEntitiesOfClass(Mob.class, new AABB(stage).inflate(60)).forEach(Mob::discard);
        l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(stage).inflate(60)).forEach(net.minecraft.world.entity.Entity::discard);
        Vec3 f = Vec3.directionFromRotation(0, yaw);
        List<LivingEntity> out = new ArrayList<>();
        for (double[] q : at) {
            double x = stage.getX() + 0.5 + f.x * q[0] - f.z * q[1], z = stage.getZ() + 0.5 + f.z * q[0] + f.x * q[1];
            Mob m = EntityType.WITHER_SKELETON.create(l);
            m.moveTo(x, top(l, (int) Math.floor(x), (int) Math.floor(z)), z, yaw + 180, 0);
            m.yBodyRot = m.yHeadRot = yaw + 180;
            m.finalizeSpawn(l, l.getCurrentDifficultyAt(m.blockPosition()), net.minecraft.world.entity.MobSpawnType.COMMAND, null);
            m.goalSelector.removeAllGoals(g -> true);
            m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
            m.setHealth((float) health);
            l.addFreshEntity(m);
            out.add(m);
        }
        wave = out;
        before = (float) health * out.size();
    }

    private static void check(String what, int wounded) {
        server(p -> {
            long hurt = wave.stream().filter(e -> !e.isAlive() || e.getHealth() < e.getMaxHealth()).count();
            log((hurt >= wounded ? "PASS " : "FAIL ") + what + ": " + hurt + "/" + wave.size() + " hit");
        });
    }

    private static void rate(float r) {
        server(p -> p.server.tickRateManager().setTickRate(r));
    }

    private static void film(String name, int slot, int ticks, int wounded, double health, double[]... at) {
        step(5, () -> {
            rate(20);
            server(p -> {
                place(p);
                wave(p, health, at);
            });
        });
        step(50, () -> {
            server(ServerPlayer::stopRiding);
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            rate(SLOW);
        });
        step(3, () -> {
            segment++;
            log("SEGMENT " + segment + " " + name);
        });
        step(8, () -> PacketDistributor.sendToServer(new Net.Cast(slot)));
        step(ticks, () -> {
            segment = -segment - 2; // paused
            check(name, wounded);
        });
        step(1, () -> segment = -segment - 2);
    }

    private static void script() {
        step(40, () -> {
            searching = true;
            server(FilmClient::findStage);
        });
        step(20, () -> server(p -> {
            p.server.overworld().setDayTime(9800);
            p.server.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, p.server);
            p.server.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, p.server);
            p.server.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, p.server);
            place(p);
        }));
        step(200, () -> Screenshot.grab(Minecraft.getInstance().gameDirectory, "hud.png", Minecraft.getInstance().getMainRenderTarget(), c -> {}));
        step(5, () -> Minecraft.getInstance().options.hideGui = true);
        film("crescent", 0, 38, 2, 24, new double[]{3, -0.9}, new double[]{3.6, 0.8}, new double[]{4.4, -0.1});
        film("tidebreaker", 1, 46, 4, 30, new double[]{4, 0.4}, new double[]{7, -0.7}, new double[]{10, 0.6}, new double[]{13, -0.4}, new double[]{16, 0.3});
        film("undertow", 2, 48, 3, 30, new double[]{3.5, 0.6}, new double[]{5, -0.7}, new double[]{6.5, 0.4}, new double[]{7.6, -0.5});
        film("drowned_moon", 3, Power.END + 14, 7, 90, new double[]{6, -2.2}, new double[]{7, 2.4}, new double[]{9, 0.2}, new double[]{10, -4}, new double[]{11, 4.4}, new double[]{13, -1.6}, new double[]{14, 2});
        step(4, () -> {
            log((Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_BACK ? "PASS" : "FAIL") + " camera given back");
            server(p -> {
                log((wave.stream().noneMatch(LivingEntity::isAlive) ? "PASS" : "FAIL") + " finisher kills");
                log((!Power.busy(p) ? "PASS" : "FAIL") + " finisher ended");
            });
        });
        step(4, () -> {
            DISK.shutdown();
            try {
                DISK.awaitTermination(120, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
            }
            log("DONE");
            Minecraft.getInstance().stop();
        });
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post e) {
        if (!ON) return;
        Minecraft mc = Minecraft.getInstance();
        if (!opened) {
            if (mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
                opened = true;
                LevelSettings settings = new LevelSettings("film", GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("film", settings, new WorldOptions(4242L, false, false),
                        r -> r.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(), new TitleScreen());
                script();
            }
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (mc.screen != null) mc.setScreen(null);
        if (searching && stage == null) return;
        tick++;
        while (!STEPS.isEmpty() && STEPS.get(0).at() <= tick) STEPS.remove(0).run().run();
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Post e) {
        if (!ON || segment < 0 || DISK.isShutdown()) return;
        float t = Fx.now();
        if (Math.abs(t - lastShot) < 0.28F) return;
        lastShot = t;
        Minecraft mc = Minecraft.getInstance();
        int id = frame++;
        System.out.println("FRAME " + id + " " + segment + " " + t + " " + System.nanoTime());
        var img = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        ROOM.acquireUninterruptibly();
        DISK.execute(() -> {
            try (img) {
                File dir = new File(mc.gameDirectory, "frames");
                dir.mkdirs();
                img.writeToFile(new File(dir, String.format("%05d.png", id)));
            } catch (Exception ex) {
                log("FAIL frame " + ex);
            } finally {
                ROOM.release();
            }
        });
    }
}
