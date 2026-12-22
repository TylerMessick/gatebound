package com.messickmedia.gatebound.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import com.messickmedia.gatebound.Combat;
import com.messickmedia.gatebound.Gatebound;
import com.messickmedia.gatebound.Progress;
import com.messickmedia.gatebound.entity.GateEntity;
import com.messickmedia.gatebound.entity.GateMonster;
import com.messickmedia.gatebound.entity.Hollowmaw;
import com.messickmedia.gatebound.world.Dungeon;
import com.messickmedia.gatebound.world.Shrine;
import com.messickmedia.gatebound.world.WorldState;

/** CI only (-Dgatebound.smoke=true): plays 0.1 from the shrine to the cleared gate, taking screenshots. */
@EventBusSubscriber(modid = Gatebound.ID, value = Dist.CLIENT)
public final class SmokeClient {
    private SmokeClient() {}

    private static final boolean ON = Boolean.getBoolean("gatebound.smoke");
    private static final List<Step> STEPS = new ArrayList<>();
    private static boolean opened;
    private static int tick, next;

    private static volatile boolean fighting;
    private static final java.util.Set<String> SEEN = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static volatile int hits;

    /** Keeps the player standing while counting hits, and photographs each boss attack as it lands. */
    private static void watch(ServerPlayer p) {
        if (!fighting || !p.isAlive()) return;
        if (p.getHealth() < p.getMaxHealth()) {
            hits++;
            p.setHealth(p.getMaxHealth());
        }
        for (GateMonster m : monsters(p)) {
            if (m.currentMove() == null) continue;
            String name = m.getType().toShortString() + "_" + m.currentMove().anim();
            if (SEEN.add(name)) {
                int id = tick + m.currentMove().windup() + 2;
                Minecraft.getInstance().execute(() -> LATER.add(new Step(id, () -> shot("attack_" + name))));
            }
        }
    }

    private static final List<Step> LATER = new ArrayList<>();

    private record Step(int at, Runnable run) {}

    private static void log(String s) {
        System.out.println("SMOKE " + s);
    }

    private static void step(int wait, Runnable run) {
        next += wait;
        STEPS.add(new Step(next, run));
    }

    private static void shot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> log("shot " + name));
    }

    private static void server(java.util.function.Consumer<ServerPlayer> run) {
        Minecraft mc = Minecraft.getInstance();
        var s = mc.getSingleplayerServer();
        s.execute(() -> run.accept(s.getPlayerList().getPlayers().get(0)));
    }

    private static void check(String what, boolean ok) {
        log((ok ? "PASS " : "FAIL ") + what);
    }

    private static List<GateMonster> monsters(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(GateMonster.class, new AABB(p.blockPosition()).inflate(160), GateMonster::isAlive);
    }

    /** Stands the player a few blocks south of a monster of the current room, looking at it. */
    private static void face(ServerPlayer p, boolean boss, double dist) {
        monsters(p).stream().filter(m -> (m instanceof Hollowmaw) == boss).findFirst().ifPresentOrElse(m ->
                p.teleportTo(p.serverLevel(), m.getX(), m.getY(), m.getZ() - dist, 0, 8), () -> log("FAIL no monster to face"));
    }

    private static void script() {
        step(100, () -> server(p -> {
            p.server.overworld().setDayTime(6000);
            BlockPos s = Shrine.ensure(p.server);
            p.setNoGravity(true);
            p.teleportTo(p.server.overworld(), s.getX() + 1.0, s.getY() + 9, s.getZ() - 16.0, 0, 28);
        }));
        step(120, () -> shot("01_outcrop"));
        step(5, () -> server(p -> {
            p.setNoGravity(false);
            BlockPos a = Shrine.altar(WorldState.get(p.server).shrine);
            p.teleportTo(p.server.overworld(), a.getX() + 1.0, a.getY(), a.getZ() - 12.0, 0, -16);
        }));
        step(100, () -> shot("02_altar"));
        step(5, () -> server(p -> {
            BlockPos a = Shrine.altar(WorldState.get(p.server).shrine);
            p.teleportTo(p.server.overworld(), a.getX() + 1.0, a.getY(), a.getZ() - 6.0, 0, -24);
        }));
        step(48, () -> shot("03_awake"));
        step(24, () -> shot("03_judge"));
        step(125, () -> {
            shot("04_awakening");
            server(p -> check("awakened as the first Player", Progress.of(p).awakened() && Progress.of(p).player));
        });
        step(65, () -> {
            shot("05_rank");
            server(p -> {
                var gates = p.serverLevel().getEntitiesOfClass(GateEntity.class, new AABB(p.blockPosition()).inflate(40));
                check("gate opened in shrine", !gates.isEmpty());
                if (!gates.isEmpty()) {
                    GateEntity g = gates.get(0);
                    p.teleportTo(p.serverLevel(), g.getX(), g.getY(), g.getZ() - 5, 0, 0);
                }
            });
        });
        step(30, () -> shot("06_gate"));
        step(5, () -> server(p -> p.serverLevel().getEntitiesOfClass(GateEntity.class, new AABB(p.blockPosition()).inflate(20))
                .stream().findFirst().ifPresent(g -> p.teleportTo(p.serverLevel(), g.getX(), g.getY(), g.getZ(), 0, 0))));
        step(80, () -> server(p -> {
            check("inside the gate dimension", p.level() == Dungeon.level(p.server));
            fighting = true;
        }));
        step(10, () -> shot("07_entry"));
        step(5, () -> server(p -> {
            p.teleportTo(p.serverLevel(), p.getX(), p.getY(), 20, 0, 10);
        }));
        step(20, () -> server(p -> {
            check("eight gloomfangs", monsters(p).stream().filter(m -> !(m instanceof Hollowmaw)).count() == 8);
            face(p, false, 4.0);
        }));
        step(14, () -> shot("08_gloomfang"));
        for (int i = 0; i < 8; i++) {
            double d = i % 2 == 0 ? 2.2 : 5.5;
            step(55, () -> server(p -> face(p, false, d)));
        }
        step(2, () -> {
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
            server(p -> Combat.fangStrike(p));
        });
        step(7, () -> shot("09_fang_strike"));
        step(30, () -> server(p -> Combat.dodge(p, 90)));
        step(4, () -> shot("10_shadow_step"));
        step(20, () -> {
            Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
            server(p -> monsters(p).stream().filter(m -> !(m instanceof Hollowmaw))
                    .forEach(m -> m.hurt(p.damageSources().playerAttack(p), 10000)));
        });
        step(30, () -> server(p -> {
            check("rooms cleared", WorldState.get(p.server).remaining.getOrDefault(Dungeon.slotAt(p.getX()), -1) == 0);
            p.teleportTo(p.serverLevel(), p.getX(), Dungeon.FLOOR + 1, Dungeon.BOSS_Z - 9, 0, -4);
        }));
        step(30, () -> server(p -> face(p, true, 9.0)));
        step(16, () -> shot("11_boss"));
        for (int i = 0; i < 6; i++) { // step in and out so both close and far attacks come up
            double d = i % 2 == 0 ? 9 : 3;
            step(70, () -> server(p -> face(p, true, d)));
        }
        step(10, () -> server(p -> monsters(p).forEach(m -> m.setHealth(m.getMaxHealth() * 0.45F))));
        step(70, () -> shot("13_boss_enraged"));
        for (int i = 0; i < 9; i++) {
            double d = i % 3 == 0 ? 3 : 10;
            step(75, () -> server(p -> face(p, true, d)));
        }
        step(5, () -> {
            log("attacks seen " + new java.util.TreeSet<>(SEEN) + ", hits taken " + hits);
            check("all seven attacks used", SEEN.size() == 7);
            check("attacks connect", hits >= 3);
        });
        step(5, () -> server(p -> monsters(p).forEach(m -> m.hurt(p.damageSources().playerAttack(p), 10000))));
        step(70, () -> {
            shot("14_cleared");
            server(p -> check("gained levels", Progress.of(p).level > 1));
        });
        step(5, () -> Minecraft.getInstance().setScreen(new SystemScreen()));
        step(20, () -> shot("15_status"));
        step(5, () -> {
            Minecraft.getInstance().setScreen(null);
            server(p -> p.teleportTo(p.serverLevel(), p.getX(), Dungeon.FLOOR + 1, Dungeon.BOSS_Z + 10.5, 0, 0));
        });
        step(60, () -> server(p -> check("back outside", p.level() == p.server.overworld())));
        step(20, () -> {
            log("DONE");
            Minecraft.getInstance().stop();
        });
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!ON) return;
        Minecraft mc = Minecraft.getInstance();
        if (!opened) {
            if (mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
                opened = true;
                LevelSettings settings = new LevelSettings("smoke", GameType.SURVIVAL, false, Difficulty.NORMAL, true,
                        new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("smoke", settings, new WorldOptions(12345L, false, false),
                        r -> r.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(),
                        new TitleScreen());
                script();
            }
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        tick++;
        server(SmokeClient::watch);
        LATER.removeIf(l -> {
            if (l.at() > tick) return false;
            l.run().run();
            return true;
        });
        while (!STEPS.isEmpty() && STEPS.get(0).at() <= tick) {
            Step s = STEPS.remove(0);
            try {
                s.run().run();
            } catch (Exception ex) {
                log("FAIL exception " + ex);
                ex.printStackTrace();
            }
        }
    }
}
