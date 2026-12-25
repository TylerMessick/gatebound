package com.messickmedia.cursed.client;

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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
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

import com.messickmedia.cursed.CursedFlow;
import com.messickmedia.cursed.Manipulation;
import com.messickmedia.cursed.Net;
import com.messickmedia.cursed.Fight;
import com.messickmedia.cursed.Move;
import com.messickmedia.cursed.Kit;
import com.messickmedia.cursed.Path;
import com.messickmedia.cursed.Plants;
import com.messickmedia.cursed.Realm;
import com.messickmedia.cursed.Shadows;
import com.messickmedia.cursed.Vow;
import com.messickmedia.cursed.Shrine;
import com.messickmedia.cursed.Gamble;
import com.messickmedia.cursed.Heaven;
import com.messickmedia.cursed.Idle;
import com.messickmedia.cursed.Limitless;
import com.messickmedia.cursed.Sorcerer;
import com.messickmedia.cursed.Tech;
import com.messickmedia.cursed.Tides;
import com.messickmedia.cursed.curse.Shade;

/** CI only (-Dcursedflow.film=true): uses every move in a real world, checks it worked, and films it in slow motion. */
@EventBusSubscriber(modid = CursedFlow.ID, value = Dist.CLIENT)
public final class FilmClient {
    private FilmClient() {}

    static final boolean ON = Boolean.getBoolean("cursedflow.film");
    private static final float SLOW = 1.5F; // server ticks per real second while filming
    private static final ExecutorService DISK = Executors.newFixedThreadPool(3);
    private static final Semaphore ROOM = new Semaphore(24);
    private static final List<Step> STEPS = new ArrayList<>();
    private static boolean opened, rolling;
    private static int tick, next, frame, segment = -1;
    private static float lastShot = -9;
    private static volatile BlockPos stage;
    private static float yaw;
    private static boolean searching;
    private static volatile List<LivingEntity> wave = List.of();
    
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
    private static void wave(ServerPlayer p, EntityType<? extends Mob> type, boolean mind, double health, double[]... at) {
        ServerLevel l = p.serverLevel();
        l.getEntitiesOfClass(Mob.class, new AABB(stage).inflate(60)).forEach(Mob::discard);
        l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(stage).inflate(60)).forEach(net.minecraft.world.entity.Entity::discard);
        l.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class, new AABB(stage).inflate(60)).forEach(net.minecraft.world.entity.Entity::discard);
        l.getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, new AABB(stage).inflate(60)).forEach(net.minecraft.world.entity.Entity::discard);
        Vec3 f = Vec3.directionFromRotation(0, yaw);
        List<LivingEntity> out = new ArrayList<>();
        for (double[] q : at) {
            double x = stage.getX() + 0.5 + f.x * q[0] - f.z * q[1], z = stage.getZ() + 0.5 + f.z * q[0] + f.x * q[1];
            Mob m = type.create(l);
            m.moveTo(x, top(l, (int) Math.floor(x), (int) Math.floor(z)), z, yaw + 180, 0);
            m.yBodyRot = m.yHeadRot = yaw + 180;
            if (!mind) {
                m.goalSelector.removeAllGoals(g -> true);
                m.targetSelector.removeAllGoals(g -> true);
            }
            m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
            m.setHealth((float) health);
            l.addFreshEntity(m);
            out.add(m);
        }
        wave = out;
    }

    private static void rate(float r) { server(p -> p.server.tickRateManager().setTickRate(r)); }

    private static void ok(boolean good, String what) { log((good ? "PASS " : "FAIL ") + what); }

    private static double lost() { return wave.stream().mapToDouble(e -> e.getMaxHealth() - Math.max(0, e.getHealth())).sum(); }

    private static int hurt() { return (int) wave.stream().filter(e -> !e.isAlive() || e.getHealth() < e.getMaxHealth()).count(); }

    private static void act(int what, int arg) { PacketDistributor.sendToServer(new Net.Act(what, arg)); }

    private static void strike() { act(Net.STRIKE, Math.round(Poses.progress(Minecraft.getInstance().player.getId()))); }

    /** angle round him, distance, height, and how far ahead of him it looks. Null: Minecraft's own camera. */
    private static double[] view;
    private static Vec3 eye;

    public static double[] camera(float pt) {
        if (!ON || view == null) return null;
        var p = Minecraft.getInstance().player;
        Vec3 at = p.getPosition(pt).add(Vec3.directionFromRotation(0, yaw).scale(view[3])), out = Vec3.directionFromRotation(0, yaw + (float) view[0]).scale(view[1]);
        eye = eye == null || eye.distanceTo(at) > 6 ? at : eye.lerp(at, 0.06);
        Vec3 c = eye.add(out).add(0, view[2], 0), d = eye.add(0, 1.0, 0).subtract(c);
        return new double[]{c.x, c.y, c.z, Math.toDegrees(Math.atan2(-d.x, d.z)), Math.toDegrees(-Math.atan2(d.y, d.horizontalDistance()))};
    }

    /** Which part of the film to shoot: "fight", "shrine", or everything. */
    private static final String PLAY = System.getenv("PLAY") == null ? "" : System.getenv("PLAY");
    private static String part = "fight";
    /** Asks for the game's own camera, over his shoulder. */
    private static final double[] OWN = {};

    private interface Set { void up(ServerPlayer p, Sorcerer s); }

    /** One shot: set the stage at full speed, then slow down and film. The runs are at ticks counted from the first. */
    private static void film(String name, double[] cam, int flow, Set set, int ticks, java.util.function.Consumer<ServerPlayer> check, Object... runs) {
        if (!PLAY.isEmpty() && !PLAY.equals(part)) return;
        step(4, () -> {
            rate(20);
            view = cam == OWN ? null : cam;
            eye = null;
            server(p -> {
                place(p);
                p.setHealth(p.getMaxHealth());
                p.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                if (!p.isAlive()) log("FAIL dead before " + name);
                p.getFoodData().eat(20, 1);
                Sorcerer s = Fight.data(p);
                s.technique = Shrine.ID;                                              // not whatever he was born with
                s.eyes = false;
                s.jackpot = 0;
                s.energy = s.max();
                s.zone = 0;
                Fight.film(p);
                wave(p, CursedFlow.GAUNT.get(), false, 400);
                set.up(p, s);
            });
        });
        step(5, () -> act(Net.FLOW, 0));
        step(8, () -> act(Net.FLOW, flow));
        step(26, () -> {
            Minecraft.getInstance().options.setCameraType(cam == null ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
            rate(SLOW);
        });
        step(3, () -> {
            segment++;
            rolling = true;
            log("SEGMENT " + segment + " " + name);
        });
        int at = 0;
        for (int i = 0; i < runs.length; i += 2) {
            int t = (Integer) runs[i];
            step(t - at, (Runnable) runs[i + 1]);
            at = t;
        }
        step(ticks - at, () -> {
            rolling = false;
            server(p -> check.accept(p));
        });
    }

    /** Click, click, click. */
    private static Object[] clicks(int from, int to) {
        List<Object> o = new ArrayList<>();
        for (int t = from; t < to; t += 3) {
            o.add(t);
            o.add((Runnable) FilmClient::strike);
        }
        return o.toArray();
    }

    private static final double[] SIDE = {-80, 3.6, 0.5, 1.1}, FRONT = {-32, 2.7, 0.35, 0.1}, CLOSE = {-68, 3.0, 0.45, 1.1}, BACK = {-125, 3.5, 0.9, 1.4};

    private static void still(String n) { Screenshot.grab(Minecraft.getInstance().gameDirectory, n + ".png", Minecraft.getInstance().getMainRenderTarget(), c -> {}); }

    static boolean perf() { return PLAY.equals("perf"); }

    private static int seen;
    private static long since;

    /** Real speed: how long a picture takes and how long the server thinks, with this going on. */
    private static void perf(String name, int flow, boolean first, Set set, int cast) {
        if (!PLAY.equals("perf")) return;
        step(4, () -> {
            rate(20);
            view = null;
            Minecraft.getInstance().options.setCameraType(first ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
            server(p -> { place(p); p.setHealth(p.getMaxHealth()); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{30, 0}); set.up(p, Fight.data(p)); });
        });
        step(8, () -> { act(Net.FLOW, 0); Pipeline.off = name.endsWith("_off"); });
        step(12, () -> act(Net.FLOW, flow));
        step(20, () -> { if (cast >= 0) act(Net.TECH, cast); });
        step(cast == 6 ? 70 : 14, () -> { seen = 0; since = System.nanoTime(); });
        for (int i = 0; i < 4; i++) {
            int n = i;
            step(12, () -> still("perf_" + name + "_" + n));
        }
        step(12, () -> {
            double ms = (System.nanoTime() - since) / 1e6 / Math.max(1, seen);
            log(String.format("PERF %-16s %6.1f ms a picture (%d), server %.2f ms, camera %s", name, ms, seen, Minecraft.getInstance().getSingleplayerServer().getAverageTickTimeNanos() / 1e6, Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(Minecraft.getInstance().player.position())));
            Pipeline.off = false;
        });
        step(cast == 6 ? 260 : 10, () -> {});
    }

    private static float plain, charged;
    private static volatile Vec3 step0 = Vec3.ZERO;

    private static void turn(ServerPlayer p, float by) { p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw + by, 2); }

    /** An arrow from the front, straight at his chest. */
    private static void shoot(ServerPlayer p) {
        Vec3 f = Vec3.directionFromRotation(0, yaw), at = p.position().add(f.scale(9)).add(0, 1.0, 0);
        var a = new net.minecraft.world.entity.projectile.Arrow(p.level(), at.x, at.y, at.z, new ItemStack(net.minecraft.world.item.Items.ARROW), null);
        a.shoot(-f.x, 0.02, -f.z, 1.6F, 0);
        p.level().addFreshEntity(a);
    }

    private static void script() {
        step(40, () -> {
            searching = true;
            server(FilmClient::findStage);
        });
        step(20, () -> {
            for (Move m : Move.values()) {
                Poses.Clip c = Poses.clips().get(m.id());
                ok(c != null && Math.abs(c.length() - m.length) < 1.01, "clip " + m.id());
            }
            server(p -> {
                p.server.overworld().setDayTime(12650);
                for (var r : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_DOMOBSPAWNING, GameRules.RULE_WEATHER_CYCLE)) p.server.getGameRules().getRule(r).set(false, p.server);
                p.setGameMode(GameType.SURVIVAL);
                ok(Fight.data(p).color != 0, "got a color of his own: " + Integer.toHexString(Fight.data(p).color));
                Fight.data(p).color = 0x3FA2FF;
                Fight.data(p).dirty = true;
                place(p);
            });
        });
        // ---- the first choice, and what comes after it
        step(30, () -> { still("choose"); ChooseScreen.at = 7; });
        step(6, () -> { still("choose_shadows"); ChooseScreen.at = 8; });
        step(6, () -> { still("choose_copy"); ok(Minecraft.getInstance().screen instanceof ChooseScreen && !Fx.way.chosen(), "he is asked what he wants to be"); act(Net.CHOOSE, 9); });
        step(12, () -> { ok(Minecraft.getInstance().screen == null, "and the question is gone"); act(Net.CHOOSE, 3); });
        step(6, () -> server(p -> {
            Sorcerer s = Fight.data(p);
            ok(s.chosen && s.technique.equals(Plants.ID), "it is what he chose, and it cannot be chosen twice: " + s.technique);
            s.level = 20;
            s.points = 0;
            s.feats[Path.CURSES] = 14;
            s.mastery[Kit.PLANTS.ordinal()][0] = Path.NEEDS[0] - 1;
            s.mastery[Kit.PLANTS.ordinal()][2] = Path.NEEDS[3];
            s.mastery[Kit.PLANTS.ordinal()][1] = 200;
            s.energy = s.max();
            Fight.film(p);
            Tech.film(p);
            place(p);
            wave(p, CursedFlow.GAUNT.get(), false, 10, new double[]{5, 0});
        }));
        step(6, () -> act(Net.TECH, 2));
        step(50, () -> server(p -> {
            Sorcerer s = Fight.data(p);
            ok(s.feats[Path.CURSES] == 15 && s.feats[Path.GAUNTS] == 1 && s.rank == 1 && s.points >= 3, "the trial is passed: grade " + s.grade() + ", points " + s.points);
            var back = Sorcerer.film(s, p.registryAccess());
            ok(back.chosen && back.rank == 1 && back.feats[Path.CURSES] == 15 && back.mastery[Kit.PLANTS.ordinal()][2] == Path.NEEDS[3], "saved with him, all of it");
            Tech.film(p);
        }));
        step(12, () -> { still("promoted"); act(Net.TECH, 0); });
        step(20, () -> { ok(Fx.way.level(Kit.PLANTS, 0) == 2, "used once more, the move is better: " + Fx.way.level(Kit.PLANTS, 0)); SheetScreen.page = 0; Minecraft.getInstance().setScreen(new SheetScreen()); });
        step(6, () -> { still("sheet_self"); SheetScreen.page = 1; });
        step(6, () -> { still("sheet_moves"); SheetScreen.page = 2; });
        step(6, () -> { still("sheet_grade"); Minecraft.getInstance().setScreen(null); });
        step(2, () -> server(p -> { Sorcerer s = Fight.data(p); s.technique = Shrine.ID; s.rank = 0; s.level = 1; s.points = 0; s.xp = 0; for (int[] m : s.mastery) java.util.Arrays.fill(m, 0); java.util.Arrays.fill(s.feats, 0); s.dirty = true; Fight.film(p); Tech.film(p); }));
        step(80, () -> Minecraft.getInstance().options.hideGui = true);
        int rules = next;
        film("ignite", FRONT, 0, (p, s) -> {}, 40, p -> ok(Fight.data(p).flow == 1, "flow on"), 4, (Runnable) () -> act(Net.FLOW, 1));
        film("fists", SIDE, 1, (p, s) -> wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{2.2, 0}), 66, p -> ok(lost() > 40, "five punches: " + lost()), clicks(3, 48));
        film("heavy", CLOSE, 1, (p, s) -> wave(p, CursedFlow.BELLOWS.get(), false, 400, new double[]{3.2, 0}), 42, p -> ok(lost() > 15, "heavy: " + lost()), 3, (Runnable) () -> act(Net.HEAVY, 0));
        film("launch_slam", BACK, 1, (p, s) -> wave(p, CursedFlow.WRETCH.get(), false, 200, new double[]{2, 0}, new double[]{3, 1.2}, new double[]{3, -1.2}), 62, p -> ok(lost() > 12, "launch and slam: " + lost()),
                3, (Runnable) () -> act(Net.LAUNCH, 0), 27, (Runnable) () -> server(p -> { p.setDeltaMovement(0, 1.0, 0); p.hurtMarked = true; }), 38, (Runnable) FilmClient::strike);
        film("black_flash", CLOSE, 1, (p, s) -> { wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{2.4, 0}); s.forceFlash = true; }, 44, p -> ok(Fight.data(p).zone > 0 && lost() > 12, "black flash: " + lost()), 3, (Runnable) FilmClient::strike);
        film("legs", SIDE, 2, (p, s) -> wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{2.4, 0}), 68, p -> ok(lost() > 30, "four kicks: " + lost()), clicks(3, 44));
        film("dash", BACK, 2, (p, s) -> wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{6, 0}), 34, p -> ok(lost() > 8, "dash: " + lost()), 3, (Runnable) () -> act(Net.DASH, 0));
        film("full_body", FRONT, 4, (p, s) -> {}, 26, p -> ok(Fight.data(p).flow == 4, "full body"));
        film("guard", SIDE, 3, (p, s) -> wave(p, CursedFlow.GAUNT.get(), true, 400, new double[]{3, 0}), 60, p -> ok(p.getHealth() < p.getMaxHealth() + 1, "guard: " + p.getHealth()), 6, (Runnable) () -> act(Net.BLOCK, 1), 50, (Runnable) () -> act(Net.BLOCK, 0));
        film("katana", SIDE, 1, (p, s) -> { p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(CursedFlow.KATANA.get())); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{2.4, 0}); s.color = 0xFF3355; s.dirty = true; }, 58, p -> ok(lost() > 25, "katana: " + lost()), clicks(3, 32));
        film("first_person", null, 1, (p, s) -> { wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{2.6, 0}); s.color = 0xB04CFF; s.dirty = true; }, 64, p -> ok(lost() > 30, "first person: " + lost()), clicks(3, 46));
        film("wretch", BACK, 1, (p, s) -> { s.color = 0x35E08A; s.dirty = true; wave(p, CursedFlow.WRETCH.get(), true, 16, new double[]{7, 0}, new double[]{8, 2}); }, 64, p -> ok(p.isAlive() && p.getHealth() < p.getMaxHealth(), "wretches bite and he lives: " + p.getHealth()));
        film("bellows", new double[]{-138, 4.6, 1.3, 2}, 0, (p, s) -> wave(p, CursedFlow.BELLOWS.get(), true, 110, new double[]{7, 0}), 90, p -> ok(p.getHealth() < p.getMaxHealth(), "bellows hits: " + p.getHealth()));
        Set nobody = (p, s) -> { s.technique = Shrine.ID; s.eyes = false; s.jackpot = 0; s.level = 70; s.output = 20; s.reserves = 20; s.energy = s.max(); s.color = 0x3FA2FF; s.dirty = true; Fight.film(p); Tech.film(p); };
        java.util.function.Function<String, Set> as = n -> (p, s) -> { nobody.up(p, s); s.technique = n; Fight.film(p); Tech.film(p); };
        if (PLAY.equals("perf")) step(2, () -> {
            for (var ours : List.of(ClientEvents.FLOW, ClientEvents.HEAVY, ClientEvents.LAUNCH, ClientEvents.DASH, ClientEvents.STEP, ClientEvents.SHEET, ClientEvents.TECH)) for (var k : Minecraft.getInstance().options.keyMappings)
                if (k != ours && k.getDefaultKey().equals(ours.getDefaultKey())) if (k.same(ours)) log("CLASH " + ours.getName() + " with " + k.getName() + " on " + k.getDefaultKey().getName() + " " + k.getKeyConflictContext());
        });
        perf("nothing_off", 0, false, nobody, -1);
        perf("nothing", 0, false, nobody, -1);
        perf("fists", 1, false, nobody, -1);
        perf("fists_off", 1, false, nobody, -1);
        perf("full", 4, false, nobody, -1);
        perf("full_first", 4, true, nobody, -1);
        perf("fists_first", 1, true, nobody, -1);
        perf("rough", 4, false, as.apply(Gamble.ID), -1);
        perf("jackpot", 0, false, (p, s) -> { as.apply(Gamble.ID).up(p, s); s.jackpot = 5000; Fight.film(p); }, -1);
        perf("max_blue", 0, false, (p, s) -> { as.apply(Limitless.ID).up(p, s); s.eyes = true; }, 1);
        perf("infinity", 0, false, (p, s) -> { as.apply(Limitless.ID).up(p, s); s.eyes = true; }, 2);
        perf("spirit_body", 0, false, (p, s) -> { as.apply(Idle.ID).up(p, s); s.form = 600; Fight.film(p); }, -1);
        perf("souls", 0, false, as.apply(Idle.ID), 3);
        perf("curses", 1, false, (p, s) -> { as.apply(Heaven.ID).up(p, s); double[][] q = new double[24][]; for (int i = 0; i < 24; i++) q[i] = new double[]{6 + i % 6 * 2, i / 6 * 3 - 5}; wave(p, CursedFlow.WRETCH.get(), true, 40, q); }, -1);
        perf("uzumaki", 0, false, (p, s) -> { as.apply(Manipulation.ID).up(p, s); s.curses[0] = 9; Tech.film(p); }, 6);
        perf("wave", 0, false, as.apply(Tides.ID), 5);
        perf("rabbits", 0, false, as.apply(Shadows.ID), 4);
        perf("beach", 0, false, as.apply(Tides.ID), 6);
        perf("garden", 0, false, as.apply(Shadows.ID), 6);
        perf("shrine", 1, false, nobody, 6);
        perf("void", 1, false, (p, s) -> { as.apply(Limitless.ID).up(p, s); s.eyes = true; }, 6);
        perf("gamble", 1, false, as.apply(Gamble.ID), 6);
        perf("palms", 1, false, as.apply(Idle.ID), 6);
        perf("roots", 0, false, as.apply(Plants.ID), 2);
        perf("flowers", 0, false, as.apply(Plants.ID), 3);
        perf("sea", 1, false, as.apply(Plants.ID), 6);
        perf("rika", 0, false, as.apply(Vow.ID), 5);
        perf("swords", 1, false, as.apply(Vow.ID), 6);
        part = "shrine";
        Set shrine = (p, s) -> { s.technique = Shrine.ID; s.eyes = false; s.level = 70; s.output = 20; s.energy = s.max(); s.color = 0x3FA2FF; s.dirty = true; Tech.film(p); };
        double[] far = {-70, 5.2, 0.9, 3.4}, high = {-140, 5.6, 2.6, 2.6};
        film("dismantle", far, 1, (p, s) -> { shrine.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{7, 0}, new double[]{10, 0.6}); }, 34, p -> ok(lost() > 15 && hurt() == 2, "dismantle goes through both: " + lost()), 3, (Runnable) () -> act(Net.TECH, Shrine.DISMANTLE), 19, (Runnable) () -> act(Net.TECH, Shrine.DISMANTLE));
        film("net", new double[]{-150, 4.4, 1.2, 2}, 1, (p, s) -> { shrine.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{7, -1.2}, new double[]{8, 1.2}, new double[]{9, 0}); }, 34, p -> ok(hurt() == 3, "net: " + lost()), 3, (Runnable) () -> act(Net.TECH, Shrine.NET));
        film("cleave", new double[]{-84, 6.4, 0.9, -0.6}, 1, (p, s) -> { shrine.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 400, new double[]{4, 0}); }, 46, p -> ok(lost() > 40, "cleave fits itself to the big one: " + lost()), 3, (Runnable) () -> act(Net.TECH, Shrine.CLEAVE));
        film("web", high, 1, (p, s) -> { shrine.up(p, s); wave(p, CursedFlow.WRETCH.get(), false, 400, new double[]{3, 0}, new double[]{5, 2.4}, new double[]{5.4, -2.2}, new double[]{7, 0.3}); }, 48, p -> { ok(hurt() == 4, "web: " + lost()); ok(Tech.film(p, 1), "the fire is open after both"); }, 1, (Runnable) () -> act(Net.TECH, Shrine.DISMANTLE), 12, (Runnable) () -> act(Net.TECH, Shrine.WEB));
        film("arrow", new double[]{-150, 8.5, 2.2, 4.2}, 1, (p, s) -> { shrine.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{15, 0}, new double[]{17, 2}); }, 78, p -> ok(hurt() == 2 && !Tech.film(p, 1), "fire arrow, and it is shut again: " + lost()), 1, (Runnable) () -> server(p -> Tech.film(p, 2)), 4, (Runnable) () -> act(Net.TECH, Shrine.ARROW));
        film("world", new double[]{-150, 5.4, 1.5, 3}, 1, (p, s) -> { shrine.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 400, new double[]{12, -4}, new double[]{16, 0}, new double[]{14, 5}); }, 104, p -> ok(hurt() == 3 && lost() > 200, "the cut through the world: " + lost()), 3, (Runnable) () -> act(Net.TECH, Shrine.WORLD));
        film("domain", OWN, 1, (p, s) -> { shrine.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 900, new double[]{8, -2.2}, new double[]{9, 2.4}, new double[]{12, 0.4}, new double[]{14, -4}, new double[]{15, 4.4}, new double[]{60, 0}); }, Shrine.END + 14, p -> {
            ok(wave.stream().filter(e -> e.getMaxHealth() - e.getHealth() > 20).count() == 5 && wave.get(5).getMaxHealth() - wave.get(5).getHealth() < 3, "domain cuts who is in reach and nobody else: " + hurt() + ", " + lost());
            ok(!Shrine.inDomain(p), "domain over");
            ok(Tech.film(p, 3), "burnt out after it");
        }, 3, (Runnable) () -> act(Net.TECH, Shrine.DOMAIN), Shrine.STORM + 60, (Runnable) () -> act(Net.TECH, Shrine.ARROW));
        // ---- its rules
        step(4, () -> {
            rate(20);
            view = null;
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            server(p -> { place(p); p.setHealth(p.getMaxHealth()); shrine.up(p, Fight.data(p)); Fight.data(p).level = 4; wave(p, CursedFlow.GAUNT.get(), false, 200, new double[]{3, 0}); });
        });
        step(5, () -> act(Net.TECH, Shrine.CLEAVE));
        step(40, () -> server(p -> { ok(lost() == 0, "cleave waits for its level"); shrine.up(p, Fight.data(p)); }));
        step(3, () -> act(Net.TECH, Shrine.ARROW));
        step(40, () -> server(p -> { ok(lost() == 0, "no fire before both have landed"); shrine.up(p, Fight.data(p)); p.setHealth(p.getMaxHealth()); }));
        step(3, () -> act(Net.TECH, Shrine.WORLD));
        step(20, () -> server(p -> p.hurt(p.damageSources().mobAttack(wave.get(0)), 6)));
        step(60, () -> server(p -> {
            ok(lost() == 0, "a hit breaks the chant");
            ok(Shrine.ID.equals(Fight.data(p).technique), "the technique is his for good");
            Fight.data(p).level = 1;
            Fight.data(p).output = 0;
        }));
        // ---- Limitless
        part = "limitless";
        Set plainOne = (p, s) -> { s.technique = Limitless.ID; s.eyes = false; s.level = 70; s.output = 20; s.reserves = 20; s.energy = s.max(); s.color = 0x3FA2FF; s.dirty = true; Tech.film(p); };
        Set eyes = (p, s) -> { plainOne.up(p, s); s.eyes = true; };
        film("blue", new double[]{-74, 8.4, 1.5, 6.6}, 1, (p, s) -> { plainOne.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{12, -2.6}, new double[]{13, 2.4}, new double[]{6, 3}); }, 58, p -> ok(hurt() == 3 && wave.get(0).distanceTo(wave.get(1)) < 4.5, "blue pulls them together: " + lost()), 3, (Runnable) () -> act(Net.TECH, Limitless.BLUE));
        film("blue_fist", new double[]{-96, 6.4, 1.0, 3.6}, 1, (p, s) -> { plainOne.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{9, 0}); }, 32, p -> ok(lost() > 12, "pulled into the fist: " + lost()), 3, (Runnable) () -> act(Net.TECH, Limitless.FIST));
        film("infinity", new double[]{-70, 6, 1.2, 1.4}, 0, (p, s) -> { plainOne.up(p, s); wave(p, CursedFlow.WRETCH.get(), true, 60, new double[]{5, 0}, new double[]{6, 1.6}); }, 76, p -> ok(p.getHealth() == p.getMaxHealth() && Tech.film(p, 4) && wave.stream().allMatch(e -> e.position().subtract(p.position()).horizontalDistance() > 0.9), "nothing arrives: " + p.getHealth() + ", energy " + Fight.data(p).energy + ", nearest " + wave.stream().mapToDouble(e -> e.position().subtract(p.position()).horizontalDistance()).min().orElse(0)),
                3, (Runnable) () -> act(Net.TECH, Limitless.INFINITY), 24, (Runnable) () -> server(FilmClient::shoot), 32, (Runnable) () -> server(FilmClient::shoot), 40, (Runnable) () -> server(p -> p.hurt(p.damageSources().mobAttack(wave.get(0)), 6)), 52, (Runnable) () -> server(FilmClient::shoot));
        film("red", new double[]{-128, 4.6, 1.2, 2.6}, 1, (p, s) -> { plainOne.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{8, 0}, new double[]{9, 1.8}, new double[]{9, -1.8}); }, 40, p -> ok(hurt() == 3 && wave.get(0).distanceTo(p) > 10, "red throws them: " + lost() + ", " + wave.get(0).distanceTo(p)), 3, (Runnable) () -> act(Net.TECH, Limitless.RED));
        film("teleport", new double[]{-78, 6.4, 1.2, 1}, 1, (p, s) -> { eyes.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{7, 0}); }, 34, p -> ok(lost() > 10, "red from behind: " + lost()), 5, (Runnable) () -> act(Net.TECH, Limitless.E_TELEPORT), 11, (Runnable) () -> server(p -> ok(p.distanceTo(wave.get(0)) < 4 && p.position().subtract(Vec3.atBottomCenterOf(stage)).horizontalDistance() > 7, "behind him in one step")), 13, (Runnable) () -> act(Net.TECH, Limitless.E_RED));
        film("max_blue", new double[]{-146, 5.6, 2.0, 4}, 1, (p, s) -> { eyes.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{12, -4}, new double[]{14, 3}, new double[]{9, 5}, new double[]{16, 0}); }, 96, p -> ok(hurt() == 4, "maximum blue takes all of them: " + lost()), 3, (Runnable) () -> act(Net.TECH, Limitless.E_MAX),
                26, (Runnable) () -> server(p -> turn(p, -14)), 44, (Runnable) () -> server(p -> turn(p, 16)), 58, (Runnable) () -> server(p -> turn(p, 0)));
        film("void", OWN, 1, (p, s) -> { eyes.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 900, new double[]{6, -2.2}, new double[]{7, 2.4}, new double[]{10, 0.4}, new double[]{12, -4}, new double[]{60, 0}); }, Limitless.V_END + 12, p -> {
            ok(wave.stream().filter(e -> e.getMaxHealth() - e.getHealth() > 20).count() == 4 && wave.get(4).getMaxHealth() - wave.get(4).getHealth() < 3, "the void floods who is inside and nobody else: " + lost());
            ok(!Limitless.inDomain(p) && Tech.film(p, 3), "void over, burnt out after it");
        }, 3, (Runnable) () -> act(Net.TECH, Limitless.E_VOID), Limitless.V_BURST + 40, (Runnable) () -> server(p -> { Vec3 at = wave.get(0).position(); step0 = at; }), Limitless.V_BURST + 120, (Runnable) () -> server(p -> ok(wave.get(0).position().distanceTo(step0) < 0.6, "frozen in it")));
        film("void_outside", new double[]{-90, 34, 7, 0}, 1, (p, s) -> { eyes.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 900, new double[]{6, 0}); }, 74, p -> Tech.film(p), 3, (Runnable) () -> { Fx.stranger = true; act(Net.TECH, Limitless.E_VOID); }, 73, (Runnable) () -> Fx.stranger = false);
        step(PLAY.isEmpty() || PLAY.equals(part) ? 260 : 0, () -> rate(20));
        film("purple", new double[]{-146, 4.8, 1.3, 2.2}, 1, (p, s) -> { yaw += 180; place(p); plainOne.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 400, new double[]{12, 0}, new double[]{20, 1}); p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, -2); }, 74, p -> { ok(hurt() == 2 && lost() > 80, "hollow purple: " + lost()); ok(Tech.film(p, 3), "without the eyes it burns him out"); yaw -= 180; }, 3, (Runnable) () -> act(Net.TECH, Limitless.PURPLE));
        film("purple_full", new double[]{-152, 7.2, 2.0, 3}, 1, (p, s) -> { yaw += 90; place(p); eyes.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 900, new double[]{11, 0}, new double[]{16, 2.4}, new double[]{15, -2.4}); p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, -3); }, 124, p -> { ok(hurt() == 3 && lost() > 250, "all of it: " + lost()); ok(!Tech.film(p, 3), "the eyes keep him from burning out"); yaw -= 90; }, 3, (Runnable) () -> act(Net.TECH, Limitless.E_FULL));
        // ---- its rules
        step(4, () -> {
            rate(20);
            view = null;
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            server(p -> { place(p); p.setHealth(p.getMaxHealth()); plainOne.up(p, Fight.data(p)); wave(p, CursedFlow.GAUNT.get(), false, 200, new double[]{3, 0}); });
        });
        step(5, () -> act(Net.TECH, Limitless.INFINITY));
        step(5, () -> server(p -> {
            float e = Fight.data(p).energy;
            p.hurt(p.damageSources().mobAttack(wave.get(0)), 10);
            ok(p.getHealth() == p.getMaxHealth() && Fight.data(p).energy < e - 20, "every blow it stops costs: " + (e - Fight.data(p).energy));
            ok(Tech.film(p, 5) && p.getHealth() < p.getMaxHealth(), "a sure hit goes through Infinity");
        }));
        step(95, () -> server(p -> { ok(!Tech.film(p, 4), "without the eyes it does not hold"); eyes.up(p, Fight.data(p)); }));
        step(5, () -> act(Net.TECH, Limitless.INFINITY));
        step(130, () -> server(p -> { ok(Tech.film(p, 4) && p.mayFly(), "with them it does, and he can stand on air"); Tech.film(p, 6); }));
        step(5, () -> server(p -> ok(!Tech.film(p, 4) && !p.mayFly(), "cut off, it falls")));
        step(3, () -> act(Net.TECH, Limitless.E_RED));
        step(20, () -> server(p -> {
            ok(lost() == 0, "nothing works while it is cut off");
            var tag = new net.minecraft.nbt.CompoundTag();
            p.saveWithoutId(tag);
            ok(tag.getCompound("neoforge:attachments").getCompound("cursedflow:sorcerer").getBoolean("eyes"), "the eyes are saved with him");
        }));
        step(6, () -> { Minecraft.getInstance().options.hideGui = false; ClientEvents.Game.techHeld = 20; });
        step(6, () -> { still("six_eyes"); ClientEvents.Game.techHeld = 0; Minecraft.getInstance().options.hideGui = true; });
        step(2, () -> server(p -> { Sorcerer s = Fight.data(p); s.eyes = false; s.technique = Shrine.ID; s.level = 1; s.output = 0; s.reserves = 0; s.dirty = true; Tech.film(p); }));
        // ---- Heavenly Restriction
        part = "heaven";
        Set bare = (p, s) -> { s.technique = Heaven.ID; s.eyes = false; s.level = 70; s.output = 20; s.reserves = 20; s.energy = s.max(); s.dirty = true; Fight.film(p); Tech.film(p); };
        java.util.function.Function<net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item>, Set> with = i -> (p, s) -> { bare.up(p, s); p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(i.get())); };
        double[] low = {-78, 4.6, 0.7, 2.2};
        film("rush", new double[]{-82, 6.4, 0.9, 3.2}, 0, (p, s) -> { bare.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{8, 0}); }, 34, p -> ok(lost() > 8, "rush: " + lost()), 3, (Runnable) () -> act(Net.TECH, Heaven.RUSH));
        film("barrage", low, 0, (p, s) -> { bare.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 400, new double[]{3.2, 0}); }, 44, p -> ok(lost() > 18, "barrage: " + lost()), 3, (Runnable) () -> act(Net.TECH, Heaven.BARRAGE));
        film("throw", new double[]{-112, 5.8, 1.2, 2.6}, 0, (p, s) -> { bare.up(p, s); wave(p, CursedFlow.WRETCH.get(), false, 400, new double[]{2.6, 0}, new double[]{9, 0.2}, new double[]{9.5, 1.4}); }, 46, p -> ok(hurt() >= 2, "thrown into the others: " + lost()), 3, (Runnable) () -> act(Net.TECH, Heaven.THROW));
        film("quake", new double[]{-140, 6.0, 2.2, 1.8}, 0, (p, s) -> { bare.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{3, 0}, new double[]{5, 2.6}, new double[]{5.6, -2.4}); }, 42, p -> ok(hurt() == 3, "quake: " + lost()), 3, (Runnable) () -> act(Net.TECH, Heaven.QUAKE));
        film("boulder", new double[]{-126, 5.4, 1.2, 2.8}, 0, (p, s) -> { bare.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{14, 0}, new double[]{15, 1.6}); }, 44, p -> ok(hurt() == 2, "boulder: " + lost()), 3, (Runnable) () -> act(Net.TECH, Heaven.BOULDER));
        film("overwhelm", new double[]{-84, 7.6, 2.2, 3}, 0, (p, s) -> { bare.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{6, 0}); }, 84, p -> ok(lost() > 40 && p.getHealth() == p.getMaxHealth(), "overwhelm: " + lost()), 3, (Runnable) () -> act(Net.TECH, Heaven.OVERWHELM));
        film("staff", low, 0, (p, s) -> { with.apply(CursedFlow.CLOUD).up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 400, new double[]{3, 0}); }, 50, p -> ok(lost() > 40, "playful cloud: " + lost()), clicks(3, 30));
        film("draw", new double[]{-84, 7.4, 0.8, 4.4}, 0, (p, s) -> { with.apply(CursedFlow.SOUL).up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{4, 0.3}, new double[]{6.5, -0.4}); }, 38, p -> { ok(hurt() == 2, "draw: " + lost()); float h = wave.get(0).getHealth(); wave.get(0).heal(50); ok(wave.get(0).getHealth() == h, "what the soul katana cuts does not heal"); }, 3, (Runnable) () -> act(Net.TECH, Heaven.DRAW));
        film("flurry", new double[]{-70, 4.4, 0.6, 1.8}, 0, (p, s) -> { with.apply(CursedFlow.SOUL).up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 400, new double[]{3.4, 0}); }, 46, p -> ok(lost() > 25, "flurry: " + lost()), 3, (Runnable) () -> act(Net.TECH, Heaven.FLURRY));
        film("chain", new double[]{-112, 7.4, 1.6, 5}, 0, (p, s) -> { with.apply(CursedFlow.SPEAR).up(p, s); p.getInventory().setItem(9, new ItemStack(CursedFlow.CHAIN.get())); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{10, 0.3}, new double[]{17, -0.4}); }, 50, p -> { ok(hurt() == 2 && wave.get(1).distanceTo(p) < 12, "the chain reaches them and pulls: " + lost() + ", " + wave.get(1).distanceTo(p)); p.getInventory().setItem(9, ItemStack.EMPTY); }, 1, (Runnable) () -> server(p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, 1)), 4, (Runnable) () -> act(Net.TECH, Heaven.CHAIN));
        film("plunge", new double[]{-88, 7.2, 1.6, 3.4}, 0, (p, s) -> { with.apply(CursedFlow.CLOUD).up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{6, 0}, new double[]{7.4, 1.8}); }, 48, p -> ok(hurt() == 2, "plunge: " + lost()), 3, (Runnable) () -> act(Net.TECH, Heaven.PLUNGE));
        film("blind_spot", new double[]{-80, 7.6, 1.1, 5}, 0, (p, s) -> { with.apply(CursedFlow.SPEAR).up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{9, 0}); }, 36, p -> ok(lost() > 25 && p.position().subtract(Vec3.atBottomCenterOf(stage)).horizontalDistance() > 8, "from behind: " + lost()), 5, (Runnable) () -> act(Net.TECH, Heaven.BLIND));
        film("carnage", new double[]{-150, 7.6, 2.4, 4}, 0, (p, s) -> { with.apply(CursedFlow.SOUL).up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{6, -3}, new double[]{8, 0}, new double[]{7, 3.2}, new double[]{11, 2}); }, 88, p -> ok(hurt() == 4 && lost() > 150, "carnage: " + lost()), 3, (Runnable) () -> act(Net.TECH, Heaven.CARNAGE));
        film("unseen", new double[]{-60, 6, 1.6, 1}, 0, (p, s) -> { bare.up(p, s); wave(p, CursedFlow.WRETCH.get(), true, 60, new double[]{4, 1}, new double[]{5, -2}); }, 40, p -> ok(p.getHealth() == p.getMaxHealth() && wave.stream().noneMatch(e -> ((Mob) e).getTarget() == p), "curses do not notice him"));
        step(4, () -> {
            rate(20);
            view = null;
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            server(p -> { place(p); bare.up(p, Fight.data(p)); wave(p, CursedFlow.GAUNT.get(), false, 200, new double[]{2.2, 0}); });
        });
        step(5, () -> act(Net.FLOW, 1));
        step(5, () -> server(p -> {
            ok(Fight.data(p).flow == 0, "no energy to turn on");
            Fight.data(p).energy = 0;
        }));
        step(60, () -> server(p -> {
            ok(Fight.data(p).energy > 60, "he gets his breath back: " + Fight.data(p).energy);
            p.getInventory().setItem(0, new ItemStack(CursedFlow.CLOUD.get()));
            p.getInventory().setItem(20, new ItemStack(CursedFlow.SPEAR.get()));
            p.getInventory().selected = 0;
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
        }));
        step(6, () -> act(Net.TECH, Heaven.NEXT));
        step(6, () -> server(p -> { ok(p.getMainHandItem().is(CursedFlow.SPEAR.get()) && p.getInventory().getItem(20).is(CursedFlow.CLOUD.get()), "the next tool is in his hand"); }));
        step(6, () -> { Minecraft.getInstance().options.hideGui = false; ClientEvents.Game.techHeld = 20; });
        step(6, () -> { still("heavenly_armed"); server(p -> p.getInventory().clearContent()); });
        step(12, () -> still("heavenly"));
        step(4, () -> { ClientEvents.Game.techHeld = 0; Minecraft.getInstance().options.hideGui = true; });
        step(2, () -> server(p -> { Sorcerer s = Fight.data(p); s.technique = Shrine.ID; s.level = 1; s.output = 0; s.reserves = 0; s.dirty = true; Fight.film(p); Tech.film(p); }));
        // ---- Private Pure Love Train
        part = "gamble";
        Set bet = (p, s) -> { s.technique = Gamble.ID; s.eyes = false; s.jackpot = 0; s.level = 70; s.output = 20; s.reserves = 20; s.energy = s.max(); s.color = 0x36E08A; s.dirty = true; Fight.film(p); Tech.film(p); Gamble.film(-1); };
        film("ball", new double[]{-108, 5.6, 1.1, 3}, 1, (p, s) -> { bet.up(p, s); Gamble.film(Gamble.GOLD); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{7, 0}, new double[]{9, 2.6}, new double[]{9.5, -2.2}); }, 48, p -> ok(hurt() >= 2, "one ball, more than one of them: " + hurt() + ", " + lost()), 3, (Runnable) () -> act(Net.TECH, Gamble.BALL));
        film("rough", new double[]{-74, 3.8, 0.6, 1.6}, 1, (p, s) -> { bet.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 400, new double[]{3, 0}); }, 42, p -> ok(lost() > 35, "rough rush: " + lost()), 3, (Runnable) () -> act(Net.TECH, Gamble.ROUGH));
        film("door_guard", new double[]{-120, 6.4, 1.6, 1.2}, 1, (p, s) -> { bet.up(p, s); Gamble.film(Gamble.RED); wave(p, CursedFlow.WRETCH.get(), false, 60, new double[]{5, 0.4}); }, 62, p -> ok(p.getHealth() == p.getMaxHealth(), "the doors hold: " + p.getHealth()), 3, (Runnable) () -> act(Net.TECH, Gamble.GUARD), 14, (Runnable) () -> server(FilmClient::shoot), 26, (Runnable) () -> server(FilmClient::shoot), 36, (Runnable) () -> server(p -> p.hurt(p.damageSources().mobAttack(wave.get(0)), wave.get(0).position().subtract(p.position()).dot(Vec3.directionFromRotation(0, yaw)) > 2 ? 8 : 1)));
        film("door_slam", new double[]{-104, 6.2, 1.3, 3.4}, 1, (p, s) -> { bet.up(p, s); Gamble.film(Gamble.GREEN); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{7, 0}); }, 52, p -> ok(lost() > 40, "caught in the doors, and kicked: " + lost()), 3, (Runnable) () -> act(Net.TECH, Gamble.SLAM), 19, (Runnable) () -> act(Net.TECH, Gamble.KICK));
        film("fever", new double[]{-138, 6.6, 1.6, 4}, 1, (p, s) -> { bet.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{8, -1.4}, new double[]{9, 1.2}, new double[]{10, 0}); }, 78, p -> ok(hurt() >= 2 && lost() > 24, "fever: " + hurt() + ", " + lost()), 1, (Runnable) () -> server(p -> turn(p, 0)), 3, (Runnable) () -> server(p -> p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, 10)), 5, (Runnable) () -> act(Net.TECH, Gamble.FEVER));
        film("gamble", OWN, 1, (p, s) -> { bet.up(p, s); p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, -8); wave(p, CursedFlow.GAUNT.get(), false, 900, new double[]{8, -3.4}, new double[]{9, 3.6}); }, 262, p -> ok(Fight.data(p).jackpot > 4800 && !Gamble.inDomain(p), "three of a kind: " + Fight.data(p).jackpot + ", " + Fight.data(p).lucky),
                3, (Runnable) () -> act(Net.TECH, Gamble.DOMAIN), 40, (Runnable) () -> server(p -> Gamble.film(Gamble.GREEN)), 42, (Runnable) () -> act(Net.TECH, Gamble.BALL), 54, (Runnable) () -> server(p -> Gamble.film(Gamble.RAINBOW)), 56, (Runnable) () -> act(Net.TECH, Gamble.GUARD), 110, (Runnable) () -> server(p -> Gamble.film(-1)));
        film("jackpot", new double[]{-60, 4.6, 0.7, 1.4}, 0, (p, s) -> { bet.up(p, s); s.jackpot = 5000; Fight.film(p); wave(p, CursedFlow.BELLOWS.get(), false, 400, new double[]{3, 0}); }, 70, p -> ok(p.getHealth() == p.getMaxHealth() && Fight.data(p).energy >= Fight.data(p).max() - 1, "hurt and whole again: " + p.getHealth()), 4, (Runnable) () -> server(p -> p.hurt(p.damageSources().magic(), 14)), 10, (Runnable) () -> act(Net.TECH, Gamble.ROUGH));
        // ---- its rules
        step(4, () -> {
            rate(20);
            view = null;
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            server(p -> { place(p); bet.up(p, Fight.data(p)); wave(p, CursedFlow.GAUNT.get(), false, 200, new double[]{6, 0}); });
        });
        step(5, () -> act(Net.TECH, Gamble.DOMAIN));
        step(40, () -> { Minecraft.getInstance().options.hideGui = false; });
        step(6, () -> { still("machine"); Minecraft.getInstance().options.hideGui = true; });
        step(420, () -> server(p -> { ok(Fight.data(p).jackpot > 0 || !Gamble.inDomain(p) && Tech.film(p, 3), "it ends with a jackpot or burnt out: " + Fight.data(p).jackpot); ok(lost() == 0, "the domain itself hurts nobody"); bet.up(p, Fight.data(p)); Fight.data(p).jackpot = 30; Fight.data(p).lucky = 7; }));
        step(20, () -> { Minecraft.getInstance().options.hideGui = false; ClientEvents.Game.techHeld = 20; });
        step(3, () -> { still("jackpot"); ClientEvents.Game.techHeld = 0; Minecraft.getInstance().options.hideGui = true; });
        step(20, () -> server(p -> {
            ok(Fight.data(p).jackpot == 0 && Gamble.boost(p) == 1, "an odd number makes the next one easier");
            place(p);
            plainOne.up(p, Fight.data(p));
            p.connection.teleport(p.getX(), p.getY() + 60, p.getZ(), yaw, 10);
        }));
        // ---- 25 seconds in the air
        step(4, () -> act(Net.TECH, Limitless.INFINITY));
        step(10, () -> server(p -> { step0 = p.position(); ok(Tech.film(p, 7) && p.getAbilities().flying, "Infinity carries him, eyes or no eyes"); }));
        step(460, () -> server(p -> ok(Tech.film(p, 7) && Math.abs(p.getY() - step0.y) < 1, "still up after 23 seconds")));
        step(60, () -> server(p -> { ok(!Tech.film(p, 7) && Tech.film(p, 8), "after 25 he glides"); step0 = p.position(); }));
        step(40, () -> server(p -> { double fell = step0.y - p.getY(); ok(fell > 2 && fell < 7, "slowly: " + fell + " blocks in 2 seconds"); p.connection.teleport(p.getX(), stage.getY() + 6, p.getZ(), yaw, 0); }));
        step(100, () -> server(p -> ok(p.onGround() && !Tech.film(p, 8) && p.getHealth() == p.getMaxHealth(), "and lands unhurt: " + p.getHealth())));
        step(2, () -> server(p -> { place(p); Sorcerer s = Fight.data(p); s.technique = Shrine.ID; s.level = 1; s.output = 0; s.reserves = 0; s.dirty = true; Fight.film(p); Tech.film(p); }));
        // ---- Idle Transfiguration
        part = "idle";
        Set clay = (p, s) -> { p.serverLevel().getEntitiesOfClass(com.messickmedia.cursed.curse.Remade.class, new AABB(stage).inflate(60)).forEach(net.minecraft.world.entity.Entity::discard); s.technique = Idle.ID; s.eyes = false; s.jackpot = 0; s.form = 0; s.souls = 10; s.level = 70; s.output = 20; s.reserves = 20; s.energy = s.max(); s.color = 0x86A4FF; s.dirty = true; Fight.film(p); Tech.film(p); };
        film("soul_touch", new double[]{-74, 4.6, 0.6, 2.6}, 1, (p, s) -> { clay.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{5, 0}); }, 118, p -> ok(lost() > 65, "three touches and it gives way: " + lost()), 3, (Runnable) () -> act(Net.TECH, Idle.TOUCH), 42, (Runnable) () -> act(Net.TECH, Idle.TOUCH), 81, (Runnable) () -> act(Net.TECH, Idle.TOUCH));
        film("arm_blade", new double[]{-128, 4.8, 1.2, 1.8}, 0, (p, s) -> { clay.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{4, -1.6}, new double[]{4.6, 0.4}, new double[]{4, 2.2}); }, 34, p -> ok(hurt() == 3, "one sweep, three of them: " + lost()), 3, (Runnable) () -> act(Net.TECH, Idle.BLADE));
        film("stored_souls", new double[]{-112, 6.4, 1.3, 3.6}, 0, (p, s) -> { clay.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 400, new double[]{9, 0}); }, 120, p -> ok(lost() > 15 && Fight.data(p).souls == 7, "they fight for him: " + lost() + ", " + Fight.data(p).souls), 3, (Runnable) () -> act(Net.TECH, Idle.SOULS));
        film("reshape", new double[]{-40, 3.4, 0.5, 0.2}, 0, (p, s) -> { clay.up(p, s); p.setHealth(12); }, 40, p -> ok(p.getHealth() > 20, "whole again: " + p.getHealth()), 4, (Runnable) () -> act(Net.TECH, Idle.RESHAPE));
        film("body_repel", new double[]{-122, 6.8, 1.7, 4.4}, 0, (p, s) -> { clay.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{8, 0.4}, new double[]{12, -0.5}); }, 62, p -> ok(hurt() == 2 && lost() > 70, "body repel: " + lost()), 1, (Runnable) () -> server(p -> turn(p, 0)), 4, (Runnable) () -> act(Net.TECH, Idle.REPEL));
        film("isomer", new double[]{-104, 6.6, 1.3, 3.4}, 0, (p, s) -> { clay.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 400, new double[]{8, 0}); }, 120, p -> ok(lost() > 40, "two in one: " + lost()), 3, (Runnable) () -> act(Net.TECH, Idle.ISOMER));
        film("true_form", new double[]{-52, 4.4, 0.7, 0.8}, 0, (p, s) -> { clay.up(p, s); s.zone = 600; Fight.film(p); wave(p, CursedFlow.BELLOWS.get(), false, 400, new double[]{3.2, 0}); }, 92, p -> ok(Fight.data(p).form > 600 && lost() > 20, "his own shape: " + Fight.data(p).form + ", " + lost()), 4, (Runnable) () -> act(Net.TECH, Idle.RESHAPE), 40, (Runnable) () -> act(Net.TECH, Idle.BLADE), 64, (Runnable) FilmClient::strike, 72, (Runnable) FilmClient::strike);
        film("palms", OWN, 0, (p, s) -> { clay.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 900, new double[]{6, -2.2}, new double[]{7, 2.4}, new double[]{10, 0.4}, new double[]{60, 0}); }, Idle.P_END + 10, p -> {
            ok(wave.stream().filter(e -> e.getMaxHealth() - e.getHealth() > 60).count() == 3 && wave.get(3).getMaxHealth() - wave.get(3).getHealth() < 3, "in his hands, and nobody else: " + lost());
            ok(!Idle.inDomain(p) && Tech.film(p, 3), "hands open again, burnt out");
        }, 3, (Runnable) () -> act(Net.TECH, Idle.DOMAIN));
        // ---- its rules
        step(4, () -> {
            rate(20);
            view = null;
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            server(p -> { place(p); clay.up(p, Fight.data(p)); Fight.data(p).souls = 1; Tech.film(p); wave(p, CursedFlow.GAUNT.get(), false, 200, new double[]{5, 0}); });
        });
        step(5, () -> act(Net.TECH, Idle.REPEL));
        step(30, () -> server(p -> {
            ok(lost() == 0, "no body repel without the souls for it");
            float h = p.getHealth();
            p.invulnerableTime = 0;
            p.hurt(p.damageSources().mobAttack(wave.get(0)), 10);
            float soft = h - p.getHealth();
            p.setHealth(h);
            ok(soft < 7.6 && soft > 5, "a plain blow is not felt much: " + soft);
            wave.get(0).hurt(p.damageSources().playerAttack(p), 9999);
            ok(Fight.data(p).souls >= 2, "who dies near him is his: " + Fight.data(p).souls);
        }));
        step(6, () -> { Minecraft.getInstance().options.hideGui = false; ClientEvents.Game.techHeld = 20; });
        step(6, () -> { still("idle"); ClientEvents.Game.techHeld = 0; Minecraft.getInstance().options.hideGui = true; });
        step(2, () -> server(p -> { place(p); Sorcerer s = Fight.data(p); s.technique = Shrine.ID; s.level = 1; s.output = 0; s.reserves = 0; s.points = 0; s.dirty = true; Fight.film(p); Tech.film(p); }));
        // ---- Cursed Spirit Manipulation
        part = "geto";
        Set geto = (p, s) -> { p.stopRiding(); s.technique = Manipulation.ID; s.eyes = false; s.jackpot = 0; s.level = 70; s.output = 20; s.reserves = 20; s.energy = s.max(); s.color = 0x7A4BD8; s.curses[0] = 3; s.curses[1] = 2; s.curses[2] = 1; s.drawn = false; s.dirty = true; Fight.film(p); Tech.film(p); };
        film("swarm", new double[]{-128, 5.0, 1.3, 2.4}, 0, (p, s) -> { geto.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{8, 0}); }, 34, p -> ok(lost() > 15, "six bites: " + lost()), 3, (Runnable) () -> act(Net.TECH, Manipulation.SWARM));
        film("worm", new double[]{-104, 7.4, 1.4, 4.2}, 0, (p, s) -> { geto.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{5, 0}, new double[]{8, 0}); }, 44, p -> ok(hurt() == 2 && lost() > 40, "through both of them: " + lost()), 3, (Runnable) () -> act(Net.TECH, Manipulation.WORM));
        film("absorb", new double[]{-40, 3.6, 0.5, 1.0}, 0, (p, s) -> { geto.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 40, new double[]{4.4, 0}); wave.get(0).setHealth(8); }, 50, p -> ok(Fight.data(p).curses[1] == 3 && !wave.get(0).isAlive(), "swallowed: " + Fight.data(p).curses[1]), 3, (Runnable) () -> act(Net.TECH, Manipulation.ABSORB));
        film("release", new double[]{-120, 8, 2.0, 4.0}, 0, (p, s) -> { geto.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 900, new double[]{10, 0}); }, 150, p -> ok(Manipulation.film(p, 0) == 3 && lost() > 20, "three of his, fighting for him: " + Manipulation.film(p, 0) + ", " + lost()), 3, (Runnable) () -> act(Net.TECH, Manipulation.RELEASE));
        film("dragon", new double[]{-100, 12, 2.6, 7}, 0, (p, s) -> { geto.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 900, new double[]{10, -0.9}, new double[]{11, 1.2}); }, 80, p -> ok(hurt() == 2 && lost() > 60, "the dragon takes both: " + lost()), 3, (Runnable) () -> act(Net.TECH, Manipulation.DRAGON));
        film("uzumaki", new double[]{-112, 9, 2.0, 4.6}, 0, (p, s) -> { geto.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 900, new double[]{12, 0}); }, 96, p -> ok(lost() > 70 && Manipulation.film(p, 2) == 0 && Fight.data(p).drawn, "all of them at once: " + lost()), 1, (Runnable) () -> server(p -> turn(p, 0)), 4, (Runnable) () -> act(Net.TECH, Manipulation.UZUMAKI));
        film("drawn", new double[]{-128, 7, 1.8, 1.0}, 0, (p, s) -> { geto.up(p, s); s.drawn = true; Tech.film(p); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{4, 0}, new double[]{-5, 2}, new double[]{2, -6}); }, 44, p -> ok(hurt() == 3 && !Fight.data(p).drawn, "the roar, once: " + lost()), 3, (Runnable) () -> act(Net.TECH, Manipulation.SWARM));
        film("ray", new double[]{-60, 7, 1.6, 0.4}, 0, (p, s) -> { geto.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{30, 0}); }, 70, p -> { ok(p.getVehicle() instanceof com.messickmedia.cursed.curse.Ray, "it carries him"); p.stopRiding(); }, 3, (Runnable) () -> act(Net.TECH, Manipulation.RAY));
        step(4, () -> {
            rate(20);
            view = null;
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            server(p -> { place(p); geto.up(p, Fight.data(p)); Fight.data(p).level = 10; wave(p, CursedFlow.GAUNT.get(), false, 100, new double[]{5, 0}); });
        });
        step(5, () -> act(Net.TECH, Manipulation.ABSORB));
        step(40, () -> server(p -> {
            ok(wave.get(0).isAlive() && Fight.data(p).curses[1] == 2, "a strong one refuses until it is beaten");
            wave.get(0).hurt(p.damageSources().playerAttack(p), 9999);
            ok(Manipulation.film(p, 1) == 1, "beaten, it leaves an orb");
        }));
        step(10, () -> act(Net.TECH, Manipulation.ABSORB));
        step(40, () -> server(p -> ok(Fight.data(p).curses[1] == 3 && Manipulation.film(p, 1) == 0, "and the orb is his")));
        step(12, () -> act(Net.TECH, Manipulation.RELEASE));
        step(80, () -> act(Net.TECH, Manipulation.RELEASE));
        step(30, () -> server(p -> ok(Manipulation.film(p, 0) == 0 && Manipulation.film(p, 2) == 7, "called back, none lost: " + Manipulation.film(p, 2))));
        step(6, () -> { Minecraft.getInstance().options.hideGui = false; ClientEvents.Game.techHeld = 20; });
        step(6, () -> { still("geto"); ClientEvents.Game.techHeld = 0; Minecraft.getInstance().options.hideGui = true; });
        step(2, () -> server(p -> { place(p); Sorcerer s = Fight.data(p); s.technique = Shrine.ID; s.level = 1; s.output = 0; s.reserves = 0; s.points = 0; s.dirty = true; Fight.film(p); Tech.film(p); }));
        // ---- Disaster Tides
        part = "dagon";
        Set sea = (p, s) -> { s.technique = Tides.ID; s.eyes = false; s.jackpot = 0; s.level = 70; s.output = 20; s.reserves = 20; s.energy = s.max(); s.color = 0x49AED8; s.dirty = true; Fight.film(p); Tech.film(p); };
        film("shoal", new double[]{-118, 6.4, 1.4, 3.6}, 0, (p, s) -> { sea.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{8, 0}); }, 36, p -> ok(lost() > 20, "a shoal and a shark: " + lost()), 3, (Runnable) () -> act(Net.TECH, Tides.SHOAL));
        film("jet", new double[]{-110, 6.4, 1.3, 3.8}, 0, (p, s) -> { sea.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{5, 0}, new double[]{8, 0.2}); }, 40, p -> ok(hurt() == 2 && lost() > 40, "the jet goes through: " + lost()), 1, (Runnable) () -> server(p -> turn(p, 0)), 4, (Runnable) () -> act(Net.TECH, Tides.JET));
        film("shell", new double[]{-40, 5, 0.9, 0.2}, 0, (p, s) -> { sea.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{30, 0}); }, 66, p -> ok(p.getHealth() == p.getMaxHealth(), "no arrow gets through: " + p.getHealth()), 3, (Runnable) () -> act(Net.TECH, Tides.SHELL), 16, (Runnable) () -> server(FilmClient::shoot), 30, (Runnable) () -> server(FilmClient::shoot));
        film("eel", new double[]{-104, 8.4, 2.0, 4.6}, 0, (p, s) -> { sea.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{8.5, 0}); }, 44, p -> ok(lost() > 25, "the eel: " + lost()), 3, (Runnable) () -> act(Net.TECH, Tides.EEL));
        film("undertow", new double[]{-112, 8, 2.6, 3.4}, 0, (p, s) -> { sea.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{8, -2}, new double[]{7, 1.6}, new double[]{10, 0.2}); }, 44, p -> ok(hurt() == 3 && lost() > 60, "all three dragged in: " + lost()), 3, (Runnable) () -> act(Net.TECH, Tides.TOW));
        film("wave", new double[]{-112, 13, 3.6, 8}, 0, (p, s) -> { sea.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 900, new double[]{9, -2.4}, new double[]{10, 2.2}, new double[]{12, 0}); }, 68, p -> ok(hurt() == 3 && lost() > 140 && wave.stream().allMatch(e -> e.distanceTo(p) > 14), "the wave carries them off: " + lost()), 3, (Runnable) () -> act(Net.TECH, Tides.WAVE));
        film("beach", OWN, 0, (p, s) -> { sea.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 900, new double[]{6, -2.2}, new double[]{7, 2.4}, new double[]{10, 0.4}, new double[]{60, 0}); }, Tides.END + 10, p -> {
            ok(wave.stream().filter(e -> e.getMaxHealth() - e.getHealth() > 60).count() == 3 && wave.get(3).getHealth() == wave.get(3).getMaxHealth(), "nobody on the beach is missed, nobody else is touched: " + lost());
            ok(!Tides.inDomain(p) && Tech.film(p, 3), "the sea is gone, and so is the technique for a while");
        }, 3, (Runnable) () -> act(Net.TECH, Tides.DOMAIN), 100, (Runnable) () -> act(Net.TECH, Tides.SHOAL));
        step(2, () -> { rate(20); view = null; Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK); server(p -> { place(p); sea.up(p, Fight.data(p)); wave(p, CursedFlow.GAUNT.get(), false, 100, new double[]{30, 0}); }); });
        step(12, () -> { Minecraft.getInstance().options.hideGui = false; ClientEvents.Game.techHeld = 20; });
        step(6, () -> { still("dagon"); ClientEvents.Game.techHeld = 0; Minecraft.getInstance().options.hideGui = true; });
        step(2, () -> server(p -> { place(p); Sorcerer s = Fight.data(p); s.technique = Shrine.ID; s.level = 1; s.output = 0; s.reserves = 0; s.points = 0; s.dirty = true; Fight.film(p); Tech.film(p); }));
        // ---- Ten Shadows
        part = "shadows";
        Set ten = (p, s) -> { p.setShiftKeyDown(false); p.serverLevel().getEntitiesOfClass(Shade.class, new AABB(stage).inflate(80)).forEach(net.minecraft.world.entity.Entity::discard); s.technique = Shadows.ID; s.eyes = false; s.jackpot = 0; s.tamed = true; s.level = 70; s.output = 20; s.reserves = 20; s.energy = s.max(); s.color = 0x6C82D8; s.dirty = true; Fight.film(p); Tech.film(p); };
        film("dogs", new double[]{-114, 7, 1.4, 4}, 0, (p, s) -> { ten.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{9, 0}); }, 130, p -> ok(Shadows.film(p).size() == 2 && lost() > 20, "both dogs, biting: " + lost()), 3, (Runnable) () -> act(Net.TECH, Shadows.DOGS));
        film("nue", new double[]{-108, 9.5, 1.8, 4.4}, 0, (p, s) -> { ten.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{9, 0}, new double[]{10, 1.4}); }, 50, p -> ok(hurt() == 2 && lost() > 40, "struck by lightning: " + lost()), 3, (Runnable) () -> act(Net.TECH, Shadows.NUE));
        film("toad", new double[]{-116, 7.6, 1.6, 4}, 0, (p, s) -> { ten.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{10, 0}); }, 48, p -> ok(wave.get(0).distanceTo(p) < 4.5 && lost() > 10, "reeled in: " + wave.get(0).distanceTo(p)), 3, (Runnable) () -> act(Net.TECH, Shadows.TOAD));
        film("great_serpent", new double[]{-108, 9, 2.2, 4.4}, 0, (p, s) -> { ten.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{7.5, 0}); }, 46, p -> ok(lost() > 25, "out of the ground: " + lost()), 3, (Runnable) () -> act(Net.TECH, Shadows.SERPENT));
        film("rabbits", new double[]{-140, 7.4, 2.8, 0.6}, 0, (p, s) -> { ten.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{3, -2}, new double[]{3, 2.4}); }, 66, p -> ok(hurt() == 2, "rabbits everywhere: " + lost()), 3, (Runnable) () -> act(Net.TECH, Shadows.RABBITS));
        film("elephant", new double[]{-114, 15, 3.6, 8}, 0, (p, s) -> { ten.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{8, 0}, new double[]{10, 2}, new double[]{14, 0}); }, 78, p -> ok(hurt() == 3 && lost() > 80, "a very big elephant: " + lost()), 3, (Runnable) () -> act(Net.TECH, Shadows.ELEPHANT));
        Runnable down = () -> server(p -> { p.setShiftKeyDown(true); Tech.film(p); });
        film("deer", new double[]{-34, 6, 0.9, 0.2}, 0, (p, s) -> { ten.up(p, s); p.setHealth(12); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{30, 0}); }, 90, p -> { ok(p.getHealth() > 18, "mended: " + p.getHealth()); p.setShiftKeyDown(false); }, 2, down, 4, (Runnable) () -> act(Net.TECH, Shadows.DEER));
        film("ox", new double[]{-112, 11, 2, 9}, 0, (p, s) -> { ten.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{9, 0}, new double[]{16, 0.4}); }, 54, p -> { ok(hurt() == 2 && lost() > 60, "straight through: " + lost()); p.setShiftKeyDown(false); }, 2, down, 4, (Runnable) () -> act(Net.TECH, Shadows.OX));
        film("dive", new double[]{-116, 7.4, 1.4, 3.8}, 0, (p, s) -> { ten.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{8, 0}); }, 40, p -> { ok(p.distanceTo(wave.get(0)) < 7 && lost() > 10, "up behind him: " + p.distanceTo(wave.get(0))); p.setShiftKeyDown(false); }, 2, down, 4, (Runnable) () -> act(Net.TECH, Shadows.DIVE));
        film("totality", new double[]{-114, 7, 1.4, 4}, 0, (p, s) -> { ten.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 900, new double[]{9, 0}); }, 110, p -> { ok(lost() > 25, "the one they become: " + lost()); p.setShiftKeyDown(false); }, 2, down, 4, (Runnable) () -> act(Net.TECH, Shadows.TOTALITY));
        film("tiger", new double[]{-114, 6.6, 1.2, 4}, 0, (p, s) -> { ten.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 900, new double[]{9, 0}); }, 100, p -> { ok(lost() > 15, "the tiger: " + lost()); p.setShiftKeyDown(false); }, 2, down, 4, (Runnable) () -> act(Net.TECH, Shadows.TIGER));
        film("mahoraga", new double[]{-26, 9.5, 1.6, -1}, 0, (p, s) -> { ten.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 2000, new double[]{8, -1}, new double[]{9, 2}); }, 300, p -> { ok(Shadows.film(p).size() == 1 && lost() > 60, "the General fights for him: " + lost()); p.setShiftKeyDown(false); }, 2, down, 4, (Runnable) () -> act(Net.TECH, Shadows.GENERAL));
        film("garden", OWN, 0, (p, s) -> { ten.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 900, new double[]{6, -2.2}, new double[]{7, 2.4}, new double[]{10, 0.4}, new double[]{60, 0}); }, Shadows.END + 10, p -> {
            ok(wave.stream().filter(e -> e.getMaxHealth() - e.getHealth() > 60).count() == 3 && wave.get(3).getHealth() == wave.get(3).getMaxHealth(), "nobody in the garden is missed: " + lost());
            ok(!Shadows.inDomain(p) && Tech.film(p, 3), "the garden closes, burnt out");
        }, 3, (Runnable) () -> act(Net.TECH, Shadows.GARDEN));
        // ---- the wheel, and who it belongs to
        Shade[] wild = new Shade[1];
        step(4, () -> { rate(20); view = null; Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK); server(p -> { place(p); ten.up(p, Fight.data(p)); Fight.data(p).tamed = false; p.setHealth(p.getMaxHealth()); wave(p, CursedFlow.GAUNT.get(), false, 100, new double[]{40, 0}); p.setShiftKeyDown(true); }); });
        step(4, () -> act(Net.TECH, Shadows.GENERAL));
        step(110, () -> server(p -> {
            p.setShiftKeyDown(false);
            var l = p.serverLevel().getEntitiesOfClass(Shade.class, p.getBoundingBox().inflate(30));
            ok(l.size() == 1 && l.get(0).wild() && l.get(0).getTarget() == p, "untamed, it turns on him");
            if (l.isEmpty()) return;
            wild[0] = l.get(0);
            p.setGameMode(GameType.CREATIVE);                                                      // the test player is no match for it
            wild[0].setHealth(300);
            float[] felt = new float[14];
            for (int i = 0; i < 14; i++) {
                float h = wild[0].getHealth();
                wild[0].invulnerableTime = 0;
                if (i == 5 || i == 12) continue;
                wild[0].hurt(p.damageSources().playerAttack(p), 10);
                felt[i] = h - wild[0].getHealth();
            }
            ok(wild[0].wheel() == 1 && felt[0] > 9 && felt[4] < 6.5, "after four blows the wheel turns: " + felt[0] + " then " + felt[4]);
        }));
        step(50, () -> server(p -> {
            if (wild[0] == null) return;
            for (int i = 0; i < 7; i++) { wild[0].invulnerableTime = 0; wild[0].hurt(p.damageSources().playerAttack(p), 10); }
            float h = wild[0].getHealth();
            wild[0].invulnerableTime = 0;
            wild[0].hurt(p.damageSources().playerAttack(p), 10);
            float same = h - wild[0].getHealth();
            h = wild[0].getHealth();
            wild[0].invulnerableTime = 0;
            wild[0].hurt(p.damageSources().magic(), 10);
            ok(wild[0].wheel() == 2 && same < 3 && h - wild[0].getHealth() > 9, "used to fists, not to anything else: " + same + " against " + (h - wild[0].getHealth()));
            wild[0].setHealth(1);
            wild[0].invulnerableTime = 0;
            wild[0].hurt(p.damageSources().source(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC, p), 500);
            ok(!wild[0].isAlive() && Fight.data(p).tamed, "beaten by the one who called it, it is his");
            p.setGameMode(GameType.SURVIVAL);
            Fight.data(p).shadow.set(3, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
            var back = Sorcerer.film(Fight.data(p), p.registryAccess());
            ok(back.tamed && back.shadow.get(3).getCount() == 7, "saved with him, and what lies in his shadow too");
            Fight.data(p).shadow.set(3, ItemStack.EMPTY);
        }));
        step(6, () -> { Minecraft.getInstance().options.hideGui = false; ClientEvents.Game.techHeld = 20; });
        step(6, () -> { still("shadows"); server(p -> p.setShiftKeyDown(true)); });
        step(8, () -> { still("shadows_deep"); ClientEvents.Game.techHeld = 0; Minecraft.getInstance().options.hideGui = true; });
        step(2, () -> server(p -> { p.setShiftKeyDown(false); place(p); Sorcerer s = Fight.data(p); s.technique = Shrine.ID; s.level = 1; s.output = 0; s.reserves = 0; s.points = 0; s.dirty = true; Fight.film(p); Tech.film(p); }));
        // ---- Copy
        part = "yuta";
        Set vow = (p, s) -> { p.setShiftKeyDown(false); p.serverLevel().getEntitiesOfClass(Shade.class, new AABB(stage).inflate(80)).forEach(net.minecraft.world.entity.Entity::discard); s.technique = Vow.ID; s.eyes = false; s.jackpot = 0; s.copied.clear(); s.level = 70; s.output = 20; s.reserves = 20; s.energy = s.max(); s.color = 0xB08CFF; s.dirty = true; Fight.film(p); Tech.film(p); };
        Runnable again = () -> server(p -> Tech.film(p));
        film("vow_sword", new double[]{-118, 5.6, 1.1, 2}, 0, (p, s) -> { vow.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{3.0, 0}, new double[]{3.4, 1.3}); }, 38, p -> ok(hurt() == 2 && lost() > 30, "three cuts: " + lost()), 3, (Runnable) () -> act(Net.TECH, Vow.SWORD));
        film("vow_grasp", new double[]{-112, 9, 2.2, 3.4}, 0, (p, s) -> { vow.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{8, 0}); }, 50, p -> ok(lost() > 30, "lifted and put down: " + lost()), 3, (Runnable) () -> act(Net.TECH, Vow.GRASP));
        film("vow_devour", new double[]{-116, 8, 2.0, 2}, 0, (p, s) -> { vow.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 400, new double[]{5, 0}); }, 42, p -> ok(lost() > 20 && Fight.data(p).copied.size() == 1, "bitten and copied: " + Fight.data(p).copied), 3, (Runnable) () -> act(Net.TECH, Vow.DEVOUR));
        film("vow_mend", new double[]{-34, 5, 1.0, 0.2}, 0, (p, s) -> { vow.up(p, s); p.setHealth(9); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{30, 0}); }, 48, p -> ok(p.getHealth() > 13, "mended: " + p.getHealth()), 3, (Runnable) () -> act(Net.TECH, Vow.MEND));
        float[] through = new float[1];
        film("vow_shelter", new double[]{-36, 6, 1.2, 0.2}, 0, (p, s) -> { vow.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{30, 0}); }, 74, p -> ok(through[0] < 1.6F, "ten points of harm came through as " + through[0]), 3, (Runnable) () -> act(Net.TECH, Vow.SHELTER), 24, (Runnable) () -> server(p -> { p.setHealth(p.getMaxHealth()); p.invulnerableTime = 0; float h = p.getHealth(); p.hurt(p.damageSources().magic(), 10); through[0] = h - p.getHealth(); }));
        film("vow_rika", new double[]{-28, 8.6, 1.6, -1}, 0, (p, s) -> { vow.up(p, s); s.energy = 40; wave(p, CursedFlow.BELLOWS.get(), false, 1200, new double[]{7, 0}); }, 170, p -> ok(Vow.film(p) != null && lost() > 20 && Fight.data(p).energy > 60, "all of her, and she fights: " + lost()), 3, (Runnable) () -> act(Net.TECH, Vow.MANIFEST));
        Set all = (p, s) -> { vow.up(p, s); s.copied.addAll(Vow.film()); s.pick = 0; };
        film("vow_speech", new double[]{-118, 8, 1.6, 3.4}, 0, (p, s) -> { all.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 900, new double[]{7, 0}, new double[]{8, 1.6}); }, 190, p -> ok(hurt() == 2 && lost() > 60, "stop, down, away: " + lost()),
                2, (Runnable) () -> act(Net.TECH, Vow.MANIFEST), 60, again, 62, (Runnable) () -> act(Net.TECH, Vow.SPEECH), 100, again, 102, (Runnable) () -> act(Net.TECH, Vow.SPEECH), 144, again, 146, (Runnable) () -> act(Net.TECH, Vow.SPEECH));
        film("vow_ice", new double[]{-116, 7, 1.4, 3}, 0, (p, s) -> { all.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 900, new double[]{4.2, 0}, new double[]{4.8, 1.2}); }, 96, p -> ok(hurt() == 2 && lost() > 40, "the sky breaks: " + lost()), 2, (Runnable) () -> act(Net.TECH, Vow.MANIFEST), 56, again, 58, (Runnable) () -> act(Net.TECH, Vow.ICE));
        film("vow_copied", new double[]{-114, 9, 1.8, 4}, 0, (p, s) -> { all.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 1500, new double[]{6, 0}); }, 420, p -> ok(lost() > 100, "every copied technique works in his hands: " + lost()), 2, (Runnable) () -> act(Net.TECH, Vow.MANIFEST),
                50, (Runnable) () -> server(p -> Vow.film(p, Shrine.ID)), 90, (Runnable) () -> server(p -> Vow.film(p, Limitless.ID)), 140, (Runnable) () -> server(p -> Vow.film(p, Gamble.ID)), 190, (Runnable) () -> server(p -> Vow.film(p, Idle.ID)), 230, (Runnable) () -> server(p -> Vow.film(p, Manipulation.ID)), 275, (Runnable) () -> server(p -> Vow.film(p, Tides.ID)), 320, (Runnable) () -> server(p -> Vow.film(p, Shadows.ID)), 370, (Runnable) () -> server(p -> Vow.film(p, Plants.ID)));
        film("vow_rampage", new double[]{-112, 10, 2.2, 4}, 0, (p, s) -> { all.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 1500, new double[]{12, 0}); }, 130, p -> ok(lost() > 60, "let loose: " + lost()), 2, (Runnable) () -> act(Net.TECH, Vow.MANIFEST), 58, again, 60, (Runnable) () -> act(Net.TECH, Vow.RUSH));
        film("vow_love", new double[]{-122, 11, 2.2, 6}, 0, (p, s) -> { all.up(p, s); wave(p, CursedFlow.BELLOWS.get(), false, 1500, new double[]{9, 0}, new double[]{12.5, 0.6}); }, 130, p -> ok(hurt() == 2 && lost() > 90, "through both of them: " + lost()), 2, (Runnable) () -> act(Net.TECH, Vow.MANIFEST), 56, again, 58, (Runnable) () -> act(Net.TECH, Vow.BEAM));
        film("vow_domain", OWN, 0, (p, s) -> { vow.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 900, new double[]{6, -2.2}, new double[]{7, 2.4}, new double[]{10, 0.4}, new double[]{60, 0}); }, Realm.END + 10, p -> {
            ok(wave.stream().filter(e -> e.getMaxHealth() - e.getHealth() > 60).count() == 3 && wave.get(3).getHealth() == wave.get(3).getMaxHealth(), "nobody among the swords is missed: " + lost());
            ok(!Realm.in(p) && Tech.film(p, 3), "the domain closes, burnt out");
            Fight.data(p).copied.add(Shrine.ID);
            ok(Sorcerer.film(Fight.data(p), p.registryAccess()).copied.contains(Shrine.ID), "what he copied is saved with him");
        }, 3, (Runnable) () -> act(Net.TECH, Vow.DOMAIN), 90, (Runnable) () -> act(Net.TECH, Vow.COPIED), 140, (Runnable) () -> act(Net.TECH, Vow.COPIED));
        step(4, () -> { if (PLAY.isEmpty() || PLAY.equals("yuta")) { rate(20); view = null; Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK); server(p -> { place(p); all.up(p, Fight.data(p)); wave(p, CursedFlow.GAUNT.get(), false, 100, new double[]{30, 0}); }); } });
        step(12, () -> { Minecraft.getInstance().options.hideGui = false; ClientEvents.Game.techHeld = 20; });
        step(6, () -> { still("yuta"); act(Net.TECH, Vow.MANIFEST); });
        step(50, () -> ClientEvents.Game.techHeld = 20);
        step(6, () -> { still("yuta_rika"); ClientEvents.Game.techHeld = 0; Minecraft.getInstance().options.hideGui = true; });
        step(2, () -> server(p -> { p.serverLevel().getEntitiesOfClass(Shade.class, new AABB(stage).inflate(80)).forEach(net.minecraft.world.entity.Entity::discard); place(p); Sorcerer s = Fight.data(p); s.technique = Shrine.ID; s.copied.clear(); s.level = 1; s.output = 0; s.reserves = 0; s.points = 0; s.dirty = true; Fight.film(p); Tech.film(p); }));
        // ---- Disaster Plants
        part = "hanami";
        Set wood = (p, s) -> { p.setShiftKeyDown(false); s.technique = Plants.ID; s.eyes = false; s.jackpot = 0; s.level = 70; s.output = 20; s.reserves = 20; s.energy = s.max(); s.color = 0x8FD66A; s.dirty = true; Fight.film(p); Tech.film(p); };
        film("wood_ball", new double[]{-112, 9, 1.8, 4.6}, 0, (p, s) -> { wood.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{10, 0}, new double[]{11, 1.6}); }, 46, p -> ok(hurt() == 2 && lost() > 20, "on the thorns: " + lost()), 3, (Runnable) () -> act(Net.TECH, Plants.BALL));
        film("wood_buds", new double[]{-114, 7, 1.4, 4}, 0, (p, s) -> { wood.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{8, 0}); }, 110, p -> ok(Plants.film(wave.get(0)) && lost() > 12, "they stay and feed: " + lost()), 3, (Runnable) () -> act(Net.TECH, Plants.BUDS));
        film("wood_roots", new double[]{-114, 12, 2.6, 7}, 0, (p, s) -> { wood.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{5, 0}, new double[]{10, 0.8}, new double[]{15, -0.6}); }, 56, p -> ok(hurt() == 3 && lost() > 50, "wherever they stand: " + lost()), 3, (Runnable) () -> act(Net.TECH, Plants.ROOTS));
        film("wood_field", new double[]{-138, 9, 3.0, 4}, 0, (p, s) -> { wood.up(p, s); wave(p, CursedFlow.GAUNT.get(), true, 100, new double[]{8, 0}, new double[]{9, 1.6}); }, 90, p -> ok(wave.stream().allMatch(e -> ((Mob) e).getTarget() == null) && p.getHealth() == p.getMaxHealth(), "nobody wants to fight: " + p.getHealth()), 3, (Runnable) () -> act(Net.TECH, Plants.FIELD));
        film("wood_ride", new double[]{-110, 11, 2.2, 2}, 0, (p, s) -> { wood.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{13.5, 0}); }, 48, p -> ok(p.position().distanceTo(Vec3.atBottomCenterOf(stage)) > 9 && lost() > 8, "carried " + p.position().distanceTo(Vec3.atBottomCenterOf(stage)) + ", " + lost()), 3, (Runnable) () -> act(Net.TECH, Plants.RIDE));
        film("wood_bloom", new double[]{-40, 7.4, 1.4, 2.6}, 0, (p, s) -> { wood.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 400, new double[]{9, 0}, new double[]{13, 0.4}); }, 62, p -> ok(hurt() == 2 && lost() > 50, "what the grass gave: " + lost()), 3, (Runnable) () -> act(Net.TECH, Plants.BLOOM));
        film("wood_domain", OWN, 0, (p, s) -> { wood.up(p, s); wave(p, CursedFlow.GAUNT.get(), false, 900, new double[]{6, -2.2}, new double[]{7, 2.4}, new double[]{10, 0.4}, new double[]{60, 0}); }, Realm.END + 10, p -> {
            ok(wave.stream().filter(e -> e.getMaxHealth() - e.getHealth() > 60).count() == 3 && wave.get(3).getHealth() == wave.get(3).getMaxHealth(), "nobody in the meadow is missed: " + lost());
            ok(!Realm.in(p) && Tech.film(p, 3), "the light goes out, burnt out");
        }, 3, (Runnable) () -> act(Net.TECH, Plants.DOMAIN), 110, (Runnable) () -> act(Net.TECH, Plants.ROOTS));
        step(4, () -> { if (PLAY.isEmpty() || PLAY.equals("hanami")) { rate(20); view = null; Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK); server(p -> { place(p); wood.up(p, Fight.data(p)); wave(p, CursedFlow.GAUNT.get(), false, 100, new double[]{30, 0}); }); } });
        step(12, () -> { Minecraft.getInstance().options.hideGui = false; ClientEvents.Game.techHeld = 20; });
        step(6, () -> { still("hanami"); ClientEvents.Game.techHeld = 0; Minecraft.getInstance().options.hideGui = true; });
        step(2, () -> server(p -> { place(p); Sorcerer s = Fight.data(p); s.technique = Shrine.ID; s.level = 1; s.output = 0; s.reserves = 0; s.points = 0; s.dirty = true; Fight.film(p); Tech.film(p); }));
        // ---- what cannot be seen
        step(4, () -> {
            rate(20);
            view = null;
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            server(p -> { place(p); p.setHealth(p.getMaxHealth()); wave(p, CursedFlow.GAUNT.get(), false, 100, new double[]{2, 0}); });
        });
        step(5, () -> act(Net.FLOW, 0));
        step(5, FilmClient::strike);
        step(24, () -> server(p -> { plain = (float) lost(); wave(p, CursedFlow.GAUNT.get(), false, 100, new double[]{2, 0}); place(p); }));
        step(4, () -> act(Net.FLOW, 1));
        step(30, FilmClient::strike);
        step(24, () -> server(p -> {
            charged = (float) lost();
            ok(plain > 0 && charged > plain * 5, "a curse shrugs off plain fists: " + plain + " against " + charged);
            Sorcerer s = Fight.data(p);
            ok(s.energy < s.max() || s.zone > 0, "energy spent, or a Black Flash gave it back: " + s.energy);
            int l = s.level;
            s.points = 0;
            LivingEntity t = wave.get(0);
            t.hurt(p.damageSources().playerAttack(p), 9999);
            ok(s.level > l && s.points > 0, "a kill levels him " + l + " to " + s.level);
            var tag = new net.minecraft.nbt.CompoundTag();
            p.saveWithoutId(tag);
            var kept = tag.getCompound("neoforge:attachments").getCompound("cursedflow:sorcerer");
            ok(kept.getInt("color") == s.color && kept.getInt("level") == s.level, "saved with him");
            s.points = 9;
            s.reserves = 12;
            s.output = 20;
            s.control = 8;
            s.level = 47;
            s.dirty = true;
        }));
        step(4, () -> act(Net.SPEND, 1));
        step(10, () -> server(p -> {
            ok(Fight.data(p).output == 21 && Fight.data(p).points == 8, "point spent");
            place(p);
            p.setHealth(p.getMaxHealth());
        }));
        step(20, () -> act(Net.STEP, 1));
        step(2, () -> server(p -> {
            float h = p.getHealth();
            wave(p, EntityType.ZOMBIE, false, 20, new double[]{2, 0});
            p.hurt(p.damageSources().mobAttack(wave.get(0)), 6);
            ok(p.isAlive() && p.getHealth() == h, "dodge");
        }));
        step(20, () -> {
            Minecraft.getInstance().options.hideGui = false;
            still("hud");
            ClientEvents.Game.techHeld = 20;
        });
        step(6, () -> {
            still("moves");
            ClientEvents.Game.techHeld = 0;
            Minecraft.getInstance().setScreen(new FlowWheel());
        });
        step(12, () -> { still("wheel"); Minecraft.getInstance().setScreen(new SheetScreen()); });
        step(8, () -> { still("sheet"); Minecraft.getInstance().setScreen(null); Minecraft.getInstance().getWindow().setGuiScale(4); Minecraft.getInstance().setScreen(new FlowWheel()); });
        step(12, () -> { still("wheel4"); Minecraft.getInstance().setScreen(new SheetScreen()); });
        step(8, () -> { still("sheet4"); Minecraft.getInstance().setScreen(null); });
        step(8, () -> {
            DISK.shutdown();
            try {
                DISK.awaitTermination(240, TimeUnit.SECONDS);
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
        if (mc.screen != null && !(mc.screen instanceof FlowWheel) && !(mc.screen instanceof SheetScreen) && !(mc.screen instanceof ChooseScreen)) mc.setScreen(null);
        if (searching && stage == null) return;
        tick++;
        while (!STEPS.isEmpty() && STEPS.get(0).at() <= tick) STEPS.remove(0).run().run();
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Post e) {
        seen++;
        if (!ON || !rolling || DISK.isShutdown()) return;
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
