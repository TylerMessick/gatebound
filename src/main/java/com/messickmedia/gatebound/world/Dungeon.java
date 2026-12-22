package com.messickmedia.gatebound.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.gatebound.Net;
import com.messickmedia.gatebound.Progress;
import com.messickmedia.gatebound.Reg;
import com.messickmedia.gatebound.entity.GateEntity;
import com.messickmedia.gatebound.entity.GateMonster;
import com.messickmedia.gatebound.entity.Hollowmaw;

/**
 * One E-rank cave per gate, in its own slot of the gate dimension: entry, three rooms in a shuffled order, then a
 * boss chamber sealed by bars until the rooms are clear.
 */
public final class Dungeon {
    private Dungeon() {}

    /** One gate in ten hides a second dungeon. */
    public static final int DOUBLE_CHANCE = 10;
    public static boolean FORCE_DOUBLE;
    /** A cleared dungeon stays open for one Minecraft hour's worth of looting (scaled to three minutes). */
    private static final int CLOSE_AFTER = 20 * 180;
    public static final int SPACING = 1024, FLOOR = 40, BOSS_Z = 118;
    private static final String SLOT = "gatebound_slot", BOSS = "gatebound_boss";

    public static BlockPos origin(int slot) {
        return new BlockPos(slot * SPACING, FLOOR, 0);
    }

    public static int slotAt(double x) {
        return (int) Math.floor((x + SPACING / 2.0) / SPACING);
    }

    public static ServerLevel level(net.minecraft.server.MinecraftServer server) {
        return server.getLevel(Reg.GATE_DIM);
    }

    public static void enter(ServerPlayer p, GateEntity gate) {
        ServerLevel dim = level(p.server);
        if (dim == null) return;
        if (!Progress.of(p).awakened()) {
            Net.notice(p, Net.INFO, "The gate pushes you back", "Only licensed hunters can enter. Find an Assessor in a town.");
            Vec3 away = p.position().subtract(gate.position()).multiply(1, 0, 1).normalize();
            p.setDeltaMovement(away.x * 0.9, 0.35, away.z * 0.9);
            p.hurtMarked = true;
            return;
        }
        WorldState state = WorldState.get(p.server);
        if (gate.slot < 0) {
            gate.slot = state.nextSlot++;
            state.setDirty();
            build(dim, gate.slot, p.getRandom().nextLong());
        }
        CompoundTag ret = new CompoundTag();
        ret.putString("dim", p.level().dimension().location().toString());
        ret.putDouble("x", gate.getX());
        ret.putDouble("y", gate.getY());
        ret.putDouble("z", gate.getZ());
        p.getPersistentData().put("gatebound_return", ret);
        BlockPos o = origin(gate.slot);
        p.teleportTo(dim, o.getX() + 0.5, o.getY() + 1, o.getZ() + 1.5, 0, 0);
        Net.notice(p, Net.QUEST, "E-RANK DUNGEON", "Clear the chambers and kill the boss. This gate lets you leave.");
        Progress.rollPlayer(p);
    }

    public static void leave(ServerPlayer p) {
        CompoundTag ret = p.getPersistentData().getCompound("gatebound_return");
        ServerLevel to = p.server.overworld();
        BlockPos spawn = to.getSharedSpawnPos();
        double x = spawn.getX() + 0.5, y = spawn.getY(), z = spawn.getZ() + 0.5;
        if (ret.contains("dim")) {
            var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                    net.minecraft.resources.ResourceLocation.parse(ret.getString("dim")));
            if (p.server.getLevel(key) != null) to = p.server.getLevel(key);
            x = ret.getDouble("x");
            y = ret.getDouble("y");
            z = ret.getDouble("z");
        }
        // stand beside where the gate was, never inside the hill it opened in
        Vec3 at = new Vec3(x, y, z);
        search:
        for (int r = 3; r <= 9; r++) {
            for (int i = 0; i < 12; i++) {
                for (int dy : new int[]{0, 1, -1, 2, -2, 3, -3}) {
                    BlockPos q = BlockPos.containing(x + Math.cos(i * Math.PI / 6) * r, y + dy, z + Math.sin(i * Math.PI / 6) * r);
                    if (to.getBlockState(q.below()).isFaceSturdy(to, q.below(), net.minecraft.core.Direction.UP) && to.getFluidState(q).isEmpty()
                            && to.getBlockState(q).getCollisionShape(to, q).isEmpty() && to.getBlockState(q.above()).getCollisionShape(to, q.above()).isEmpty()) {
                        at = new Vec3(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
                        break search;
                    }
                }
            }
        }
        p.teleportTo(to, at.x, at.y, at.z, p.getYRot(), 0);
    }

    public static void build(ServerLevel level, int slot, long seed) {
        BlockPos o = origin(slot);
        Random rng = new Random(seed);
        List<Integer> themes = new ArrayList<>(List.of(0, 1, 2));
        Collections.shuffle(themes, rng);
        room(level, o, 6, 6, 6, -1, slot);
        int[] counts = {2, 3, 3};
        int total = 0;
        for (int i = 0; i < 3; i++) {
            room(level, o.offset(0, 0, 24 + i * 28), 9, 9, 8, themes.get(i), slot);
            total += counts[i];
        }
        room(level, o.offset(0, 0, BOSS_Z), 15, 15, 14, 3, slot);
        corridor(level, o, 6, 15);
        corridor(level, o, 33, 43);
        corridor(level, o, 61, 71);
        corridor(level, o, 89, 103);
        // bars across the last corridor until the rooms are clear
        Build.fill(level, o.offset(-2, 1, 96), o.offset(2, 4, 96), Blocks.IRON_BARS.defaultBlockState()
                .setValue(net.minecraft.world.level.block.IronBarsBlock.EAST, true)
                .setValue(net.minecraft.world.level.block.IronBarsBlock.WEST, true));
        for (int i = 0; i < 3; i++) {
            for (int k = 0; k < counts[i]; k++) {
                spawn(level, Reg.GLOOMFANG.get(), o.offset(rng.nextInt(7) - 3, 1, 24 + i * 28 + rng.nextInt(7) - 2), slot);
            }
        }
        exit(level, o.offset(0, 1, -4)); // a blue gate can be left at any time
        boolean second = FORCE_DOUBLE || rng.nextInt(DOUBLE_CHANCE) == 0;
        if (second) {
            Temple.build(level, o.offset(0, 0, Temple.Z));
            WorldState.get(level.getServer()).temples.put(slot, Temple.HIDDEN);
        }
        Hollowmaw boss = (Hollowmaw) spawn(level, Reg.HOLLOWMAW.get(), o.offset(0, 1, BOSS_Z + 6), slot);
        if (boss != null) boss.getPersistentData().putBoolean(BOSS, true);
        WorldState state = WorldState.get(level.getServer());
        state.remaining.put(slot, total);
        state.setDirty();
    }

    private static Mob spawn(ServerLevel level, EntityType<? extends Mob> type, BlockPos pos, int slot) {
        Mob m = type.create(level);
        if (m == null) return null;
        m.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 180, 0);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        m.setPersistenceRequired();
        m.getPersistentData().putInt(SLOT, slot);
        level.addFreshEntity(m);
        return m;
    }

    /** A rough cave room around centre c: hx/hz half sizes, h = air height. */
    private static void room(ServerLevel level, BlockPos c, int hx, int hz, int h, int theme, int slot) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-hx - 3, -2, -hz - 3), c.offset(hx + 3, h + 3, hz + 3))) {
            int dx = p.getX() - c.getX(), dz = p.getZ() - c.getZ(), dy = p.getY() - c.getY();
            // rounded, ragged walls and ceiling
            double ex = Math.abs(dx) / (hx + 0.5), ez = Math.abs(dz) / (hz + 0.5);
            int soft = (int) (Build.blobs(p, slot + 31, 3) * 100);
            double shape = Math.pow(ex, 4) + Math.pow(ez, 4) + Math.pow(Math.max(0, dy - 2.0) / (h - 1.0), 4);
            boolean air = dy >= 1 && dy <= h && shape + (soft - 50) / 240.0 < 1.0;
            Build.set(level, p, air ? Blocks.AIR.defaultBlockState() : wall(p, dy, theme));
        }
        decorate(level, c, hx, hz, h, theme, slot);
    }

    /** Rock in large patches rather than speckles; each theme has its own accent. */
    private static BlockState wall(BlockPos p, int dy, int theme) {
        double patch = Build.blobs(p, 21, 4.5), vein = Math.abs(Build.blobs(p, 22, 6) - 0.5);
        int n = Build.noise(p, 23);
        if (dy <= 0) {
            if (theme == 3 && vein < 0.035) return Blocks.CRYING_OBSIDIAN.defaultBlockState();
            if (theme == 2 && patch > 0.62) return Blocks.COARSE_DIRT.defaultBlockState();
            if (theme == 1 && patch > 0.62) return Blocks.SOUL_SOIL.defaultBlockState();
            if (theme == 0 && patch > 0.62) return Blocks.CALCITE.defaultBlockState();
            return (patch > 0.5 && n < 80 ? Blocks.COBBLED_DEEPSLATE : patch < 0.3 ? Blocks.TUFF : Blocks.DEEPSLATE).defaultBlockState();
        }
        if (theme == 0 && vein < 0.05) return (n < 12 ? Blocks.BUDDING_AMETHYST : Blocks.AMETHYST_BLOCK).defaultBlockState();
        if (theme == 3 && vein < 0.03) return Blocks.AMETHYST_BLOCK.defaultBlockState();
        if (theme == 1 && vein < 0.03) return Blocks.BONE_BLOCK.defaultBlockState();
        return (patch > 0.64 ? Blocks.BLACKSTONE : patch > 0.5 && n < 85 ? Blocks.COBBLED_DEEPSLATE : patch < 0.28 ? Blocks.TUFF
                : Blocks.DEEPSLATE).defaultBlockState();
    }

    private static void decorate(ServerLevel level, BlockPos c, int hx, int hz, int h, int theme, int slot) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-hx, 1, -hz), c.offset(hx, 1, hz))) {
            if (!level.getBlockState(p).isAir() || level.getBlockState(p.below()).isAir()) continue;
            int n = Build.noise(p, slot + 7);
            boolean edge = Math.abs(p.getX() - c.getX()) > hx - 4 || Math.abs(p.getZ() - c.getZ()) > hz - 4;
            boolean path = Math.abs(p.getX() - c.getX()) < 4;
            if (!edge || path) continue;
            if (theme >= 0 && Build.noise(p, slot + 91) < (theme == 3 ? 5 : 7)) {
                Build.set(level, p, Reg.MANA_CRYSTAL_BLOCK.get().defaultBlockState());
                continue;
            }
            if (theme == 0 && n < 9) { // crystal cavern
                Build.set(level, p, Blocks.AMETHYST_BLOCK.defaultBlockState());
                Build.set(level, p.above(), Blocks.AMETHYST_CLUSTER.defaultBlockState());
            } else if (theme == 1 && n < 10) { // bone den
                Build.set(level, p, Blocks.BONE_BLOCK.defaultBlockState());
                if (n < 3) Build.set(level, p.above(), Blocks.SKELETON_SKULL.defaultBlockState());
            } else if (theme == 2 && n < 8) { // old mine
                Build.fill(level, p, p.above(1 + n % 3), Blocks.DARK_OAK_FENCE.defaultBlockState());
            } else if (n < 14 && theme != 3) {
                Build.set(level, p, Blocks.COBBLED_DEEPSLATE_SLAB.defaultBlockState());
            }
        }
        // faint fill light so the shapes read between lanterns
        for (int dx = -6; dx <= 6; dx += 6) {
            for (int dz = -hz + 3; dz <= hz - 3; dz += 6) {
                BlockPos p = c.offset(dx, 4, dz);
                if (level.getBlockState(p).isAir()) Build.set(level, p, Build.light(10));
            }
        }
        // lanterns hung on chains
        int step = theme == 3 ? 9 : 6;
        for (int dx = -step; dx <= step; dx += step * 2) {
            for (int dz = -step; dz <= step; dz += step) {
                BlockPos top = c.offset(dx, h, dz);
                while (top.getY() > c.getY() + 3 && !level.getBlockState(top).isAir()) top = top.below();
                BlockPos up = top.above();
                while (level.getBlockState(up).isAir() && up.getY() < c.getY() + h + 3) up = up.above();
                if (!level.getBlockState(top).isAir()) continue;
                int drop = Math.max(0, up.getY() - c.getY() - 5);
                for (int k = 1; k <= drop; k++) Build.set(level, up.below(k), Blocks.CHAIN.defaultBlockState());
                Build.set(level, up.below(drop + 1), Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }
        if (theme == 3) { // boss chamber: four crystal pillars
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    BlockPos base = c.offset(sx * 9, 1, sz * 9);
                    Build.fill(level, base, base.offset(1, 5, 1), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                    Build.fill(level, base.above(6), base.offset(1, 7, 1), Blocks.AMETHYST_BLOCK.defaultBlockState());
                    Build.set(level, base.above(8), Blocks.SEA_LANTERN.defaultBlockState());
                }
            }
        }
    }

    static void corridor(ServerLevel level, BlockPos o, int z0, int z1) {
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-4, -1, z0), o.offset(4, 6, z1))) {
            int dx = Math.abs(p.getX() - o.getX()), dy = p.getY() - o.getY();
            if (dx <= 2 && dy >= 1 && dy <= 4) Build.set(level, p, Blocks.AIR.defaultBlockState());
            else if (level.getBlockState(p).isAir() && (dx <= 3 && dy <= 5)) Build.set(level, p, wall(p, dy, -1));
        }
        int mid = (z0 + z1) / 2;
        Build.set(level, o.offset(-2, 3, mid), Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        Build.set(level, o.offset(-2, 4, mid), Blocks.CHAIN.defaultBlockState());
        Build.set(level, o.offset(-2, 5, mid), Blocks.DEEPSLATE.defaultBlockState());
    }

    public static List<ServerPlayer> inSlot(ServerLevel level, int slot) {
        return level.players().stream().filter(p -> slotAt(p.getX()) == slot).toList();
    }

    /** Every magic beast carries an essence stone in its body. */
    private static void essence(GateMonster m) {
        boolean boss = m instanceof Hollowmaw;
        ItemEntity stone = new ItemEntity(m.level(), m.getX(), m.getY() + 0.6, m.getZ(), new ItemStack(boss ? Reg.ESSENCE_BOSS.get() : Reg.ESSENCE.get()));
        stone.setGlowingTag(true);
        m.level().addFreshEntity(stone);
        if (boss) m.level().addFreshEntity(new ItemEntity(m.level(), m.getX(), m.getY() + 0.6, m.getZ(), new ItemStack(Reg.ESSENCE.get(), 3)));
    }

    public static void onMonsterDeath(GateMonster m) {
        if (m.isAlly()) return;
        if (!m.level().isClientSide) essence(m);
        if (!m.getPersistentData().contains(SLOT) && m.getLastHurtByMob() instanceof ServerPlayer p) Progress.addXp(p, m.xpValue());
        if (!(m.level() instanceof ServerLevel level) || !level.dimension().equals(Reg.GATE_DIM)
                || !m.getPersistentData().contains(SLOT)) return;
        int slot = m.getPersistentData().getInt(SLOT);
        List<ServerPlayer> players = inSlot(level, slot);
        players.forEach(p -> Progress.addXp(p, m.xpValue()));
        WorldState state = WorldState.get(level.getServer());
        BlockPos o = origin(slot);
        if (m.getPersistentData().getBoolean(BOSS)) {
            exit(level, o.offset(-10, 1, BOSS_Z));
            state.closing.put(slot, level.getGameTime() + CLOSE_AFTER);
            state.setDirty();
            players.forEach(p -> {
                Progress.addXp(p, 60);
                Net.notice(p, Net.QUEST, "DUNGEON CLEARED", "The gate closes in three minutes. Mine what you can.");
            });
            Temple.reveal(level, slot);
            return;
        }
        int left = state.remaining.getOrDefault(slot, 1) - 1;
        state.remaining.put(slot, left);
        state.setDirty();
        if (left == 0) {
            Build.fill(level, o.offset(-2, 1, 96), o.offset(2, 4, 96), Blocks.AIR.defaultBlockState());
            players.forEach(p -> Net.notice(p, Net.QUEST, "THE SEAL IS OPEN", "The den alpha is waiting."));
        } else {
            players.forEach(p -> Net.notice(p, Net.INFO, "QUEST", left + " hunters of the pack remain"));
        }
    }

    private static void exit(ServerLevel level, BlockPos at) {
        GateEntity gate = new GateEntity(Reg.GATE.get(), level);
        gate.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        gate.setExit();
        level.addFreshEntity(gate);
    }

    /** Closes cleared dungeons when their time is up, unless someone is still inside the temple. */
    public static void tick(net.minecraft.server.MinecraftServer server) {
        ServerLevel level = level(server);
        if (level == null) return;
        WorldState state = WorldState.get(server);
        for (var e : List.copyOf(state.closing.entrySet())) {
            long left = e.getValue() - level.getGameTime();
            int slot = e.getKey();
            if (left > 0) {
                if (left <= 600 && left > 580) inSlot(level, slot).forEach(p -> Net.notice(p, Net.INFO, "GATE", "Closing in 30 seconds."));
                continue;
            }
            if (Temple.phase(slot) > 0) continue;
            state.closing.remove(slot);
            removeEntranceGates(server, slot);
            inSlot(level, slot).forEach(Dungeon::leave);
        }
    }

    /** Seven days unanswered: everything inside comes out. */
    public static void dungeonBreak(ServerLevel level, GateEntity gate) {
        BlockPos at = gate.blockPosition();
        for (int i = 0; i < 9; i++) {
            Mob m = (i == 8 ? Reg.HOLLOWMAW.get() : Reg.GLOOMFANG.get()).create(level);
            if (m == null) continue;
            m.moveTo(at.getX() + 0.5 + Math.cos(i) * 2.5, at.getY(), at.getZ() + 0.5 + Math.sin(i) * 2.5, i * 40, 0);
            m.setPersistenceRequired();
            level.addFreshEntity(m);
        }
        level.players().stream().filter(p -> p.distanceToSqr(gate) < 200 * 200)
                .forEach(p -> Net.notice(p, Net.QUEST, "DUNGEON BREAK", "A gate was left too long. Its monsters are outside."));
        gate.discard();
    }

    public static void removeEntranceGates(net.minecraft.server.MinecraftServer server, int slot) {
        WorldState state = WorldState.get(server);
        state.closed.add(slot);
        state.setDirty();
        for (ServerLevel level : server.getAllLevels()) {
            List<GateEntity> found = new ArrayList<>();
            for (var e : level.getAllEntities()) {
                if (e instanceof GateEntity g && !g.isExit() && g.slot == slot) found.add(g);
            }
            found.forEach(GateEntity::discard);
        }
    }

    public static AABB bounds(int slot) {
        BlockPos o = origin(slot);
        return new AABB(o.getX() - 40, 0, -40, o.getX() + 40, 128, BOSS_Z + 40);
    }
}
