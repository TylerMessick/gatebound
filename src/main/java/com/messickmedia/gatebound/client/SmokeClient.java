package com.messickmedia.gatebound.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import com.messickmedia.gatebound.Gatebound;
import com.messickmedia.gatebound.HunterClass;
import com.messickmedia.gatebound.Progress;
import com.messickmedia.gatebound.Rank;
import com.messickmedia.gatebound.Reg;
import com.messickmedia.gatebound.ServerEvents;
import com.messickmedia.gatebound.entity.EvalStone;
import com.messickmedia.gatebound.entity.GateEntity;
import com.messickmedia.gatebound.entity.GateMonster;
import com.messickmedia.gatebound.entity.Hollowmaw;
import com.messickmedia.gatebound.entity.Sentinel;
import com.messickmedia.gatebound.entity.TownFolk;
import com.messickmedia.gatebound.world.Dungeon;
import com.messickmedia.gatebound.world.Temple;
import com.messickmedia.gatebound.world.WorldState;

/** CI only (-Dgatebound.smoke=true): plays 0.1 from the town to the temple's offer, taking screenshots. */
@EventBusSubscriber(modid = Gatebound.ID, value = Dist.CLIENT)
public final class SmokeClient {
    private SmokeClient() {}

    private static final boolean ON = Boolean.getBoolean("gatebound.smoke");
    private static final List<Step> STEPS = new ArrayList<>();
    private static boolean opened;
    private static int tick, next, last;
    private static java.util.function.BooleanSupplier hold;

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
            if (m.currentMove() == null || m.isAlly()) continue;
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

    private static void tp(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
        p.teleportTo(p.serverLevel(), x, y, z, yaw, pitch);
    }

    private static <T extends net.minecraft.world.entity.Entity> T near(ServerPlayer p, Class<T> type, double r, java.util.function.Predicate<T> which) {
        return p.serverLevel().getEntitiesOfClass(type, p.getBoundingBox().inflate(r), which).stream()
                .min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
    }

    private static BlockPos town(ServerPlayer p) {
        return WorldState.get(p.server).towns.get(0);
    }

    private static void script() {
        step(20, () -> hold = () -> !WorldState.get(Minecraft.getInstance().getSingleplayerServer()).towns.isEmpty());
        step(60, () -> server(p -> {
            p.server.overworld().setDayTime(3000);
            p.setNoGravity(true);
            BlockPos t = town(p);
            log("town " + t);
            tp(p, t.getX() + 0.5, t.getY() + 22, t.getZ() + 44, 180, 32);
        }));
        step(200, () -> shot("01_town"));
        step(5, () -> server(p -> {
            p.setNoGravity(false);
            BlockPos t = town(p);
            tp(p, t.getX() + 0.5, t.getY() + 1, t.getZ() + 6.5, 180, -4);
        }));
        step(60, () -> shot("02_square"));
        step(5, () -> server(p -> {
            BlockPos t = town(p);
            tp(p, t.getX() - 7.5, t.getY() + 1, t.getZ() - 2.5, 90, 4);
        }));
        step(40, () -> shot("03_smith"));
        step(5, () -> server(p -> {
            BlockPos t = town(p);
            tp(p, t.getX() + 8.5, t.getY() + 1, t.getZ() - 2.5, -90, 4);
        }));
        step(40, () -> shot("04_artificer"));
        step(5, () -> server(p -> {
            p.getInventory().add(new ItemStack(Reg.ESSENCE.get(), 8));
            TownFolk f = near(p, TownFolk.class, 8, x -> x.role() == TownFolk.ARTIFICER);
            check("artificer in shop", f != null);
            if (f != null) p.interactOn(f, InteractionHand.MAIN_HAND);
        }));
        step(20, () -> shot("05_trade"));
        step(5, () -> {
            Minecraft.getInstance().player.closeContainer();
            server(p -> {
                BlockPos t = town(p);
                tp(p, t.getX() + 0.5, t.getY() + 1, t.getZ() - 11.6, 180, 8);
            });
        });
        step(30, () -> server(p -> {
            EvalStone s = near(p, EvalStone.class, 6, x -> true);
            check("evaluation stone in hall", s != null);
            if (s != null) p.interactOn(s, InteractionHand.MAIN_HAND);
        }));
        step(45, () -> shot("06_measuring"));
        step(110, () -> {
            shot("07_result");
            server(p -> check("evaluated, not a Player", Progress.of(p).awakened() && !Progress.of(p).player
                    && p.getInventory().contains(new ItemStack(Reg.weapon(Progress.of(p).typeValue())))));
        });
        step(60, () -> server(p -> {
            GateEntity g = near(p, GateEntity.class, 60, x -> true);
            check("first gate outside town", g != null);
            if (g == null) return;
            Dungeon.FORCE_DOUBLE = true;
            tp(p, g.getX(), g.getY() + 1, g.getZ() - 4, 0, -4);
        }));
        step(60, () -> shot("08_gate"));
        step(5, () -> server(p -> {
            GateEntity g = near(p, GateEntity.class, 20, x -> true);
            if (g != null) tp(p, g.getX(), g.getY(), g.getZ(), 0, 0);
        }));
        step(100, () -> {
            shot("09_entry");
            server(p -> {
                check("inside the dungeon", p.level() == Dungeon.level(p.server));
                check("eight gloomfangs", monsters(p).stream().filter(m -> !(m instanceof Hollowmaw)).count() == 8);
                fighting = true;
            });
        });
        // every class casts both skills at live targets
        for (HunterClass c : HunterClass.values()) {
            step(10, () -> server(p -> {
                ServerEvents.set(p, Rank.D, c);
                p.getInventory().clearContent();
                p.getInventory().setItem(0, new ItemStack(Reg.weapon(c)));
                p.getInventory().selected = 0;
                BlockPos o = Dungeon.origin(Dungeon.slotAt(p.getX()));
                tp(p, o.getX() + 0.5, o.getY() + 1, o.getZ() + 18.5, 0, 8);
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
                monsters(p).stream().filter(m -> !m.getPersistentData().contains("gatebound_slot")).forEach(m -> m.discard());
                monsters(p).stream().filter(m -> !(m instanceof Hollowmaw)).forEach(m -> m.teleportTo(o.getX() + 0.5, o.getY() + 1, o.getZ() + 84));
                for (int i = 0; i < 2; i++) {
                    var g = Reg.GLOOMFANG.get().create(p.serverLevel());
                    g.moveTo(o.getX() + (i == 0 ? -1.5 : 2.5), o.getY() + 1, o.getZ() + 23.5, 180, 0);
                    p.serverLevel().addFreshEntity(g);
                }
                if (c == HunterClass.NECROMANCER) monsters(p).stream().filter(m -> !(m instanceof Hollowmaw) && m.distanceTo(p) < 8).findFirst()
                        .ifPresent(m -> m.hurt(p.damageSources().playerAttack(p), 10000));
            }));
            step(6, () -> Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK));
            step(4, () -> press(ClientSetup.SKILL1));
            step(c == HunterClass.SUMMONER || c == HunterClass.NECROMANCER ? 24 : 11, () -> shot("class_" + c.name().toLowerCase() + "_1"));
            step(26, () -> press(ClientSetup.SKILL2));
            step(c == HunterClass.PYROMANCER || c == HunterClass.RANGER ? 22 : 14, () -> {
                shot("class_" + c.name().toLowerCase() + "_2");
                server(p -> check(c.title + " used mana", ClientState.mana < Progress.of(p).maxMana() - 5));
            });
            step(10, () -> {
                if (!c.melee()) {
                    KeyMapping use = Minecraft.getInstance().options.keyUse;
                    KeyMapping.click(use.getKey());
                }
            });
            step(3, () -> server(p -> {
                if (!c.melee()) check(c.title + " right click fires", p.getCooldowns().isOnCooldown(Reg.weapon(c)));
            }));
        }
        step(20, () -> {
            Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
            server(p -> {
                ServerEvents.set(p, Rank.D, HunterClass.ASSASSIN);
                monsters(p).stream().filter(m -> !(m instanceof Hollowmaw)).toList().forEach(m -> m.hurt(p.damageSources().playerAttack(p), 100000));
            });
        });
        step(20, () -> shot("10_essence"));
        step(10, () -> server(p -> {
            check("rooms cleared", WorldState.get(p.server).remaining.getOrDefault(Dungeon.slotAt(p.getX()), -1) == 0);
            check("essence stones dropped", near(p, net.minecraft.world.entity.item.ItemEntity.class, 40, i -> i.getItem().is(Reg.ESSENCE.get())) != null);
            tp(p, p.getX(), Dungeon.FLOOR + 1, Dungeon.BOSS_Z - 9, 0, -4);
        }));
        for (int i = 0; i < 6; i++) {
            double d = i % 2 == 0 ? 9 : 3;
            step(70, () -> server(p -> face(p, true, d)));
        }
        step(14, () -> shot("11_boss"));
        step(10, () -> server(p -> monsters(p).forEach(m -> m.setHealth(m.getMaxHealth() * 0.45F))));
        for (int i = 0; i < 9; i++) {
            double d = i % 3 == 0 ? 3 : 10;
            step(75, () -> server(p -> face(p, true, d)));
        }
        step(5, () -> {
            log("attacks seen " + new java.util.TreeSet<>(SEEN) + ", hits taken " + hits);
            check("all seven attacks used", SEEN.size() == 7);
            check("attacks connect", hits >= 3);
            server(p -> monsters(p).forEach(m -> m.hurt(p.damageSources().playerAttack(p), 100000)));
        });
        step(130, () -> server(p -> {
            fighting = false;
            BlockPos o = Dungeon.origin(Dungeon.slotAt(p.getX()));
            tp(p, o.getX() + 0.5, o.getY() + 1, o.getZ() + Dungeon.BOSS_Z + 4, 0, -2);
        }));
        step(30, () -> shot("12_second_passage"));
        step(5, () -> server(p -> {
            check("boss essence dropped", near(p, net.minecraft.world.entity.item.ItemEntity.class, 90, i -> i.getItem().is(Reg.ESSENCE_BOSS.get())) != null
                    || p.getInventory().contains(new ItemStack(Reg.ESSENCE_BOSS.get())));
            Vec3 a = Temple.altar(Dungeon.slotAt(p.getX()));
            tp(p, a.x, a.y, a.z - 13, 0, -16);
        }));
        step(20, () -> shot("13_temple"));
        step(5, () -> Minecraft.getInstance().options.keyShift.setDown(true));
        step(75, () -> shot("14_first_law"));
        step(125, () -> server(p -> {
            check("crouching is spared", p.getHealth() > p.getMaxHealth() * 0.9F);
            check("second law", Temple.phase(Dungeon.slotAt(p.getX())) == 2);
        }));
        step(5, () -> {
            Minecraft.getInstance().options.keyShift.setDown(false);
            server(p -> {
                Sentinel c = near(p, Sentinel.class, 40, Sentinel::cantor);
                tp(p, c.getX() + (c.homeYaw < 0 ? 2 : -2), c.getY(), c.getZ(), c.homeYaw < 0 ? 90 : -90, -14);
            });
        });
        step(40, () -> shot("15_second_law"));
        step(60, () -> server(p -> tp(p, p.getX(), p.getY(), p.getZ(), 0, -20)));
        step(24, () -> shot("16_judge"));
        step(190, () -> server(p -> {
            check("cantors protect", p.getHealth() > p.getMaxHealth() * 0.9F);
            check("third law", Temple.phase(Dungeon.slotAt(p.getX())) == 3);
            Vec3 a = Temple.altar(Dungeon.slotAt(p.getX()));
            tp(p, a.x, a.y, a.z + 1.2, 180, 0);
        }));
        step(160, () -> shot("17_statues"));
        step(560, () -> shot("18_offer"));
        step(10, () -> {
            check("System offer shown", Minecraft.getInstance().screen instanceof OfferScreen);
            if (Minecraft.getInstance().screen instanceof OfferScreen o) o.answer(true);
        });
        step(130, () -> {
            shot("19_player");
            server(p -> check("a Player, back outside", Progress.of(p).player && p.level() == p.server.overworld()));
        });
        step(60, () -> server(p -> {
            Progress.addXp(p, 200);
            check("gained levels", Progress.of(p).level > 1);
        }));
        step(20, () -> Minecraft.getInstance().setScreen(new SystemScreen()));
        step(20, () -> shot("20_status"));
        step(20, () -> {
            log("DONE");
            Minecraft.getInstance().stop();
        });
    }

    private static void press(KeyMapping k) {
        KeyMapping.click(k.getKey());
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
                mc.createWorldOpenFlows().createFreshLevel("smoke", settings, new WorldOptions(12345L, true, false),
                        r -> r.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(),
                        new TitleScreen());
                script();
            }
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        int now = mc.getSingleplayerServer().getTickCount();
        if (now == last) return;
        if (hold != null) { // waiting for the server to finish something
            last = now;
            if (!hold.getAsBoolean()) return;
            hold = null;
        }
        tick += last == 0 ? 1 : now - last; // follow the server's clock, not the frame rate
        last = now;
        server(SmokeClient::watch);
        LATER.removeIf(l -> {
            if (l.at() > tick) return false;
            l.run().run();
            return true;
        });
        if (!STEPS.isEmpty() && STEPS.get(0).at() <= tick) {
            tick = STEPS.get(0).at(); // never skip ahead of a step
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
