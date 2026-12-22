package com.messickmedia.gatebound;

import com.mojang.brigadier.arguments.IntegerArgumentType;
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
import com.messickmedia.gatebound.world.Shrine;
import com.messickmedia.gatebound.world.WorldState;

public final class ServerEvents {
    /** A new gate may open near a hunter every ten minutes. */
    private static final int GATE_EVERY = 20 * 60 * 10;

    @SubscribeEvent
    public void onTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        Scheduler.tick();
        int t = server.getTickCount();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (t % 5 == 0) Shrine.tick(p);
            if (t % GATE_EVERY == 0 && Progress.of(p).awakened() && p.level() == server.overworld()
                    && p.serverLevel().getEntitiesOfClass(GateEntity.class, new AABB(p.blockPosition()).inflate(64)).isEmpty()) {
                openNear(p);
            }
        }
    }

    private static void openNear(ServerPlayer p) {
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
        BlockPos at = BlockPos.containing(p.position().add(f.scale(10)));
        int y = p.serverLevel().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
        if (Math.abs(y - p.getY()) > 8) y = p.getBlockY();
        Shrine.openGate(p.serverLevel(), new BlockPos(at.getX(), y, at.getZ()));
        Net.notice(p, Net.QUEST, "A GATE HAS OPENED", "E-rank. It is close.");
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        BlockPos shrine = Shrine.ensure(p.server);
        Progress.apply(p);
        Net.sync(p);
        if (!Progress.of(p).awakened()) {
            p.sendSystemMessage(Component.literal("Something hums beneath a cracked rock at "
                    + shrine.getX() + ", " + shrine.getY() + ", " + shrine.getZ() + ".").withStyle(net.minecraft.ChatFormatting.AQUA));
        }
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

    /** Rank is a damage multiplier in both directions; Strength adds 8% a point. Shadow Step ignores hits. */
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
        }
        if (event.getSource().getEntity() instanceof ServerPlayer p && victim != p) {
            Hunter h = Progress.of(p);
            if (h.awakened()) {
                event.setAmount(event.getAmount() * h.rankValue().power * (1 + 0.08F * h.stats[Hunter.STR]));
            }
        }
    }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof GateMonster m) Dungeon.onMonsterDeath(m);
        if (event.getEntity() instanceof ServerPlayer p && p.level().dimension().equals(Reg.GATE_DIM)) {
            // dying drops you outside and closes the gate
            int slot = Dungeon.slotAt(p.getX());
            if (Dungeon.inSlot(p.serverLevel(), slot).stream().allMatch(o -> o == p)) Dungeon.removeEntranceGates(p.server, slot);
        }
    }

    @SubscribeEvent
    public void onBreak(BlockEvent.BreakEvent event) {
        if (protectedFrom(event.getPlayer())) event.setCanceled(true);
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
        Shrine.clear();
    }

    @SubscribeEvent
    public void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("gatebound").requires(s -> s.hasPermission(2))
                .then(Commands.literal("awaken").executes(c -> {
                    Progress.awaken(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("gate").executes(c -> {
                    openNear(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("shrine").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    BlockPos s = Shrine.ensure(p.server);
                    p.teleportTo(p.server.overworld(), s.getX() + 1.0, s.getY(), s.getZ() - 6.0, 0, 0);
                    return 1;
                }))
                .then(Commands.literal("xp").then(Commands.argument("amount", IntegerArgumentType.integer(1, 100000)).executes(c -> {
                    Progress.addXp(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "amount"));
                    return 1;
                })))
                .then(Commands.literal("reset").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.setData(Reg.HUNTER, new Hunter());
                    WorldState state = WorldState.get(p.server);
                    if (p.getUUID().equals(state.firstPlayer)) {
                        state.firstPlayer = null;
                        state.setDirty();
                    }
                    Progress.apply(p);
                    Net.sync(p);
                    return 1;
                })));
    }
}
