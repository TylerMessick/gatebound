package com.messickmedia.gatebound;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import com.messickmedia.gatebound.entity.GateEntity;
import com.messickmedia.gatebound.entity.GateMonster;
import com.messickmedia.gatebound.world.Dungeon;
import com.messickmedia.gatebound.world.Temple;
import com.messickmedia.gatebound.world.Towns;

public final class ServerEvents {
    /** A new gate may open near a hunter every ten minutes. */
    private static final int GATE_EVERY = 20 * 60 * 10;

    @SubscribeEvent
    public void onTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        Scheduler.tick();
        int t = server.getTickCount();
        Temple.tick(server);
        if (t % 20 == 0) Dungeon.tick(server);
        if (t % 10 == 4) Towns.tick(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (t % 10 == 0) Skills.regen(p);
            if (t % 40 == 7) Towns.tick(p);
            if (t % 20 == 3) Progress.apply(p);
            if (t % GATE_EVERY == 0 && Progress.of(p).awakened() && p.level() == server.overworld()
                    && p.serverLevel().getEntitiesOfClass(GateEntity.class, new AABB(p.blockPosition()).inflate(64)).isEmpty()) {
                Towns.openGateNear(p, 14);
            }
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Progress.apply(p);
        Net.sync(p);
        if (!Progress.of(p).awakened()) Scheduler.in(40, () -> Towns.welcome(p));
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            Progress.apply(p);
            if (!event.isEndConquered()) p.setHealth(p.getMaxHealth());
            Net.sync(p);
        }
    }

    @SubscribeEvent
    public void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) Net.sync(p);
    }

    /** Rank is a damage multiplier in both directions; Strength adds 8% a point to weapons, Intelligence to magic. Shadow Step ignores hits. */
    @SubscribeEvent
    public void onDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        LivingEntity victim = event.getEntity();
        if (victim instanceof ServerPlayer p) {
            if (Combat.immune(p)) {
                event.setCanceled(true);
                return;
            }
            Hunter h = Progress.of(p);
            if (h.awakened() && event.getSource().getEntity() != null) event.setAmount(event.getAmount() / h.rankValue().power);
            event.setAmount(Skills.damageTaken(p, event.getAmount()));
        }
        if (event.getSource().getEntity() instanceof ServerPlayer p && victim != p) {
            if (victim instanceof GateMonster g && g.isAlly()) {
                event.setCanceled(true);
                return;
            }
            Hunter h = Progress.of(p);
            if (!h.awakened()) return;
            boolean magic = event.getSource().is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC);
            float bonus = 1 + 0.08F * h.stats[magic ? Hunter.INT : Hunter.STR];
            if (magic && Reg.wears(p, Reg.RING.get())) bonus += 0.2F;
            if (p.getMainHandItem().getItem() instanceof HunterWeapon) bonus += 0.1F * HunterWeapon.plus(p.getMainHandItem());
            event.setAmount(Skills.ambush(p, event.getAmount() * h.rankValue().power * bonus));
        }
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof GateMonster m) Dungeon.onMonsterDeath(m);
    }

    @SubscribeEvent
    public void onBreak(BlockEvent.BreakEvent event) {
        if (protectedFrom(event.getPlayer()) && !event.getState().is(Reg.MANA_CRYSTAL_BLOCK.get())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.player.Player p && protectedFrom(p)) event.setCanceled(true);
    }

    private static boolean protectedFrom(net.minecraft.world.entity.player.Player p) {
        return p.level().dimension().equals(Reg.GATE_DIM) && !p.isCreative();
    }

    @SubscribeEvent
    public void onStopped(ServerStoppedEvent event) {
        Scheduler.clear();
        Combat.clear();
        Skills.clear();
        Temple.clear();
        Towns.clear();
    }

    @SubscribeEvent
    public void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("gatebound").requires(s -> s.hasPermission(2))
                .then(Commands.literal("evaluate").executes(c -> {
                    Progress.evaluate(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("player").executes(c -> {
                    Progress.becomePlayer(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("set").then(Commands.argument("rank", StringArgumentType.word()).then(Commands.argument("class", StringArgumentType.word()).executes(c -> {
                    set(c.getSource().getPlayerOrException(), Rank.valueOf(StringArgumentType.getString(c, "rank").toUpperCase()),
                            HunterClass.valueOf(StringArgumentType.getString(c, "class").toUpperCase()));
                    return 1;
                }))))
                .then(Commands.literal("gate").executes(c -> {
                    Towns.openGateNear(c.getSource().getPlayerOrException(), 10);
                    return 1;
                }))
                .then(Commands.literal("doublegate").executes(c -> {
                    Dungeon.FORCE_DOUBLE = true;
                    Towns.openGateNear(c.getSource().getPlayerOrException(), 10);
                    return 1;
                }))
                .then(Commands.literal("town").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    var towns = com.messickmedia.gatebound.world.WorldState.get(p.server).towns;
                    if (towns.isEmpty()) {
                        Towns.welcome(p);
                        return 0;
                    }
                    BlockPos t = towns.get(0);
                    p.teleportTo(p.server.overworld(), t.getX() + 0.5, t.getY() + 1, t.getZ() + 5.5, 180, 0);
                    return 1;
                }))
                .then(Commands.literal("xp").then(Commands.argument("amount", IntegerArgumentType.integer(1, 100000)).executes(c -> {
                    Progress.addXp(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "amount"));
                    return 1;
                })))
                .then(Commands.literal("reset").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.setData(Reg.HUNTER, new Hunter());
                    Progress.apply(p);
                    Net.sync(p);
                    return 1;
                })));
    }

    /** Ops and tests only: normally the stone decides. */
    public static void set(ServerPlayer p, Rank rank, HunterClass type) {
        Hunter h = Progress.of(p);
        h.rank = rank.ordinal();
        h.type = type.ordinal();
        Progress.apply(p);
        Progress.give(p, new net.minecraft.world.item.ItemStack(Reg.weapon(type)));
        Skills.refill(p);
        Net.sync(p);
    }
}
