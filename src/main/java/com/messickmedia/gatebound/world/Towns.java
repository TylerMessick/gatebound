package com.messickmedia.gatebound.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

import com.messickmedia.gatebound.Net;
import com.messickmedia.gatebound.Progress;
import com.messickmedia.gatebound.Reg;
import com.messickmedia.gatebound.entity.EvalStone;
import com.messickmedia.gatebound.entity.GateEntity;
import com.messickmedia.gatebound.entity.TownFolk;

/**
 * Turns villages into towns: a walled hunter district beside the village, joined by a lit road, with the
 * Association hall, a weaponsmith, an artificer and two houses around a square.
 */
public final class Towns {
    private Towns() {}

    private static final int R = 21, CLEAR = 16;

    /** Places whose surroundings are being generated in the background before a town is built there. */
    private static final Map<ChunkPos, BlockPos> PENDING = new HashMap<>();

    /** Asks for a town here. Nothing is built until every chunk it touches has loaded, so the game never stalls. */
    private static void request(ServerLevel level, BlockPos at) {
        ChunkPos c = new ChunkPos(at);
        if (PENDING.putIfAbsent(c, at) == null) level.getChunkSource().addRegionTicket(TicketType.FORCED, c, 8, c);
    }

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        for (var e : List.copyOf(PENDING.entrySet())) {
            ChunkPos c = e.getKey();
            boolean ready = true;
            for (int x = -6; x <= 6 && ready; x++) for (int z = -6; z <= 6 && ready; z++) ready = level.getChunkSource().getChunkNow(c.x + x, c.z + z) != null;
            if (!ready) continue;
            PENDING.remove(c);
            BlockPos square = build(level, bell(level, e.getValue()));
            level.getChunkSource().removeRegionTicket(TicketType.FORCED, c, 8, c);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) if (!Progress.of(p).awakened()) invite(p, square);
        }
    }

    public static void clear() {
        PENDING.clear();
    }

    /** Points a new hunter at the nearest town, founding the first one if the world has none. */
    public static void welcome(ServerPlayer p) {
        WorldState state = WorldState.get(p.server);
        if (!state.towns.isEmpty()) {
            state.towns.stream().min(java.util.Comparator.comparingDouble(t -> flat(t, p.blockPosition()))).ifPresent(t -> invite(p, t));
            return;
        }
        ServerLevel level = p.server.overworld();
        if (state.village == null) {
            BlockPos spawn = level.getSharedSpawnPos();
            BlockPos found = level.findNearestMapStructure(StructureTags.VILLAGE, spawn, 1, false);
            state.village = found != null && flat(found, spawn) < 350 ? found : spawn; // too far to walk: found one here
            state.setDirty();
        }
        request(level, state.village);
    }

    private static void invite(ServerPlayer p, BlockPos t) {
        p.sendSystemMessage(Component.literal("You feel mana in your body. The Hunters Association can measure it in the town at "
                + t.getX() + ", " + t.getY() + ", " + t.getZ() + ".").withStyle(ChatFormatting.AQUA));
    }

    /** Villages become towns the first time someone comes near their bell. */
    public static void tick(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (level != p.server.overworld()) return;
        WorldState state = WorldState.get(p.server);
        level.getPoiManager().findClosest(h -> h.is(PoiTypes.MEETING), p.blockPosition(), 48, PoiManager.Occupancy.ANY).ifPresent(b -> {
            if (state.towns.stream().allMatch(t -> flat(t, b) > 180) && PENDING.values().stream().allMatch(t -> flat(t, b) > 180)) request(level, b);
        });
    }

    private static double flat(BlockPos a, BlockPos b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    private static BlockPos bell(ServerLevel level, BlockPos near) {
        return level.getPoiManager().findClosest(h -> h.is(PoiTypes.MEETING), near, 80, PoiManager.Occupancy.ANY)
                .orElseGet(() -> new BlockPos(near.getX(), top(level, near.getX(), near.getZ()), near.getZ()));
    }

    /** Height of the ground itself, under trees, leaves and snow. */
    private static int top(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        while (p.getY() > level.getMinBuildHeight() + 4) {
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES) && !s.canBeReplaced() && !s.is(Blocks.SNOW)) break;
            if (!s.getFluidState().isEmpty()) break;
            p.move(0, -1, 0);
        }
        return p.getY() + 1;
    }

    private static BlockPos site(ServerLevel level, BlockPos bell) {
        BlockPos best = null;
        double score = Double.MAX_VALUE;
        for (int ring = 46; ring <= 66; ring += 10) {
            for (int i = 0; i < 16; i++) {
                double a = Math.PI * 2 * i / 16;
                int cx = bell.getX() + (int) (Math.cos(a) * ring), cz = bell.getZ() + (int) (Math.sin(a) * ring);
                List<Integer> hs = new ArrayList<>();
                int wet = 0;
                for (int dx = -R; dx <= R; dx += 7) {
                    for (int dz = -R; dz <= R; dz += 7) {
                        int y = top(level, cx + dx, cz + dz);
                        hs.add(y);
                        if (!level.getFluidState(new BlockPos(cx + dx, y - 1, cz + dz)).isEmpty()) wet++;
                    }
                }
                hs.sort(null);
                int mid = hs.get(hs.size() / 2);
                long homes = level.getPoiManager().getCountInRange(h -> true, new BlockPos(cx, mid, cz), R + 6, PoiManager.Occupancy.ANY);
                double s = (hs.get(hs.size() - 1) - hs.get(0)) * 1.0 + wet * 3 + homes * 14 + Math.abs(mid - bell.getY()) * 0.7 + (ring - 46) * 0.12;
                if (s < score) {
                    score = s;
                    best = new BlockPos(cx, mid - 1, cz);
                }
            }
        }
        return best;
    }

    /** @return the middle of the square, at floor level */
    public static BlockPos build(ServerLevel level, BlockPos bell) {
        WorldState state = WorldState.get(level.getServer());
        BlockPos c = site(level, bell);
        state.towns.add(c);
        if (state.village == null) state.village = bell;
        state.setDirty();
        ground(level, c);
        // the square
        for (int a = 0; a < 4; a++) {
            Direction d = Direction.from2DDataValue(a);
            lamp(level, c.relative(d, 7).relative(d.getClockWise(), 7).above());
        }
        fountain(level, c.above());
        hall(level, c.offset(0, 0, -8), Direction.NORTH);
        shop(level, c.offset(-9, 0, -3), Direction.WEST, TownFolk.SMITH);
        shop(level, c.offset(9, 0, -3), Direction.EAST, TownFolk.ARTIFICER);
        home(level, c.offset(-9, 0, 11), Direction.WEST);
        home(level, c.offset(9, 0, 11), Direction.EAST);
        wall(level, c);
        road(level, bell, c);
        return c;
    }

    private static void ground(ServerLevel level, BlockPos c) {
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = -R - 3; x <= R + 3; x++) {
            for (int z = -R - 3; z <= R + 3; z++) {
                int out = Math.max(0, Math.max(Math.abs(x), Math.abs(z)) - R);
                BlockPos p = c.offset(x, 0, z);
                int up = out == 0 ? CLEAR : 0;
                for (int y = 1; y <= Math.max(up, CLEAR); y++) {
                    BlockPos q = p.above(y);
                    BlockState s = level.getBlockState(q);
                    if (s.isAir()) continue;
                    if (out == 0 || y > out * 2 || s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES)) Build.set(level, q, air);
                }
                for (int y = -1 - out; y >= -12; y--) { // foundation down to solid ground
                    BlockPos q = p.above(y);
                    BlockState s = level.getBlockState(q);
                    if (!s.isAir() && s.getFluidState().isEmpty() && !s.canBeReplaced()) break;
                    Build.set(level, q, (y > -3 ? Blocks.STONE_BRICKS : Blocks.COBBLESTONE).defaultBlockState());
                }
                if (out > 0) continue;
                double r = Math.hypot(x, z);
                int n = Build.noise(p, 41);
                boolean street = Math.abs(x) <= 2 && z > 0 || r < 8.6;
                BlockState s = r > 7.6 && r < 8.6 ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState()
                        : street ? (n < 45 ? Blocks.STONE_BRICKS : n < 70 ? Blocks.POLISHED_ANDESITE : n < 88 ? Blocks.ANDESITE : Blocks.CRACKED_STONE_BRICKS).defaultBlockState()
                        : Blocks.GRASS_BLOCK.defaultBlockState();
                Build.set(level, p, s);
                if (!street && n < 5 && Math.abs(x) < R - 1) Build.set(level, p.above(), (n < 2 ? Blocks.AZURE_BLUET : n < 4 ? Blocks.SHORT_GRASS : Blocks.CORNFLOWER).defaultBlockState());
            }
        }
    }

    private static void lamp(ServerLevel level, BlockPos p) {
        Build.set(level, p, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
        Build.fill(level, p.above(), p.above(3), Blocks.DARK_OAK_FENCE.defaultBlockState());
        Build.set(level, p.above(4), Blocks.LANTERN.defaultBlockState());
    }

    private static void fountain(ServerLevel level, BlockPos c) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                boolean rim = Math.max(Math.abs(x), Math.abs(z)) == 2;
                if (Math.abs(x) == 2 && Math.abs(z) == 2) continue;
                Build.set(level, c.offset(x, 0, z), (rim ? Blocks.STONE_BRICK_SLAB : Blocks.WATER).defaultBlockState());
                if (rim) Build.set(level, c.offset(x, 0, z), Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        Build.fill(level, c, c.above(1), Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        Build.set(level, c.above(2), Reg.MANA_CRYSTAL_BLOCK.get().defaultBlockState());
    }

    // ------------------------------------------------------------------ buildings. u = across, v = depth from the front wall, y = up

    private static BlockPos at(BlockPos o, Direction back, int u, int v, int y) {
        return o.relative(back, v).relative(back.getClockWise(), u).above(y);
    }

    private static BlockState stair(Block b, Direction up) {
        return b.defaultBlockState().setValue(StairBlock.FACING, up);
    }

    private static void shell(ServerLevel level, BlockPos o, Direction back, int half, int depth, int h, Block wall, Block frame, Block roof, Block floor) {
        Direction right = back.getClockWise();
        for (int u = -half; u <= half; u++) {
            for (int v = 0; v <= depth; v++) {
                Build.set(level, at(o, back, u, v, 0), floor.defaultBlockState());
                boolean side = Math.abs(u) == half, end = v == 0 || v == depth;
                for (int y = 1; y <= h; y++) {
                    BlockState s = side && end || y == h && (side || end) ? frame.defaultBlockState() : side || end
                            ? (y == 1 ? Blocks.STONE_BRICKS.defaultBlockState() : wall.defaultBlockState()) : Blocks.AIR.defaultBlockState();
                    if (y == h && (side || end) && !(side && end) && s.hasProperty(RotatedPillarBlock.AXIS)) {
                        s = s.setValue(RotatedPillarBlock.AXIS, side ? back.getAxis() : right.getAxis());
                    }
                    Build.set(level, at(o, back, u, v, y), s);
                }
            }
        }
        for (int i = 0; i <= half + 1; i++) { // gable roof, ridge front to back
            int u = half + 1 - i;
            for (int v = -1; v <= depth + 1; v++) {
                int y = h + i;
                if (u == 0) Build.set(level, at(o, back, 0, v, y), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                else {
                    Build.set(level, at(o, back, u, v, y), stair(roof, right.getOpposite()));
                    Build.set(level, at(o, back, -u, v, y), stair(roof, right));
                }
            }
            for (int w = -u + 1; w <= u - 1; w++) {
                if (i == 0) continue;
                Build.set(level, at(o, back, w, 0, h + i), wall.defaultBlockState());
                Build.set(level, at(o, back, w, depth, h + i), wall.defaultBlockState());
            }
        }
        for (int v = 2; v < depth - 1; v += 3) {
            for (int s = -1; s <= 1; s += 2) glass(level, at(o, back, s * half, v, 2), right.getAxis() == Direction.Axis.X);
        }
    }

    private static void glass(ServerLevel level, BlockPos p, boolean alongZ) {
        for (int y = 0; y < 2; y++) {
            BlockState s = Blocks.GLASS_PANE.defaultBlockState();
            for (var d : alongZ ? List.of(BlockStateProperties.NORTH, BlockStateProperties.SOUTH) : List.of(BlockStateProperties.EAST, BlockStateProperties.WEST)) s = s.setValue(d, true);
            Build.set(level, p.above(y), s);
        }
    }

    private static void hang(ServerLevel level, BlockPos p) {
        Build.set(level, p.above(), Blocks.CHAIN.defaultBlockState());
        Build.set(level, p, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private static void beam(ServerLevel level, BlockPos o, Direction back, int half, int v, int y, Block log) {
        for (int u = -half + 1; u < half; u++) Build.set(level, at(o, back, u, v, y), log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, back.getClockWise().getAxis()));
    }

    private static void person(ServerLevel level, BlockPos p, Direction look, int role) {
        TownFolk f = Reg.TOWNFOLK.get().create(level);
        if (f == null) return;
        f.setRole(role);
        f.setNoAi(true);
        f.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, look.toYRot(), 0);
        f.setYBodyRot(look.toYRot());
        f.setYHeadRot(look.toYRot());
        level.addFreshEntity(f);
    }

    private static void hall(ServerLevel level, BlockPos o, Direction back) {
        shell(level, o, back, 6, 11, 7, Blocks.DEEPSLATE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.POLISHED_ANDESITE);
        for (int u = -3; u <= 3; u++) { // open front with four columns
            for (int y = 1; y <= 5; y++) Build.set(level, at(o, back, u, 0, y), (Math.abs(u) == 3 ? Blocks.QUARTZ_PILLAR : Blocks.AIR).defaultBlockState());
        }
        for (int v = 0; v < 10; v++) {
            for (int u = -1; u <= 1; u++) Build.set(level, at(o, back, u, v, 0), (Math.abs(u) == 1 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE).defaultBlockState());
        }
        for (int s = -1; s <= 1; s += 2) {
            Build.fill(level, at(o, back, s * 4, 4, 1), at(o, back, s * 4, 4, 6), Blocks.QUARTZ_PILLAR.defaultBlockState());
            Build.fill(level, at(o, back, s * 4, 8, 1), at(o, back, s * 4, 8, 6), Blocks.QUARTZ_PILLAR.defaultBlockState());
            for (int v = 5; v < 8; v++) Build.set(level, at(o, back, s * 5, v, 1), stair(Blocks.DARK_OAK_STAIRS, s > 0 ? back.getClockWise() : back.getCounterClockWise()));
            hang(level, at(o, back, s * 2, 3, 5));
            hang(level, at(o, back, s * 2, 8, 5));
        }
        beam(level, o, back, 6, 3, 7, Blocks.STRIPPED_DARK_OAK_LOG);
        beam(level, o, back, 6, 8, 7, Blocks.STRIPPED_DARK_OAK_LOG);
        for (int u = -3; u <= 3; u++) { // back wall: records behind the stone
            for (int y = 1; y <= 3; y++) Build.set(level, at(o, back, u, 10, y), (Math.abs(u) == 3 ? Blocks.POLISHED_BLACKSTONE : Blocks.BOOKSHELF).defaultBlockState());
            Build.set(level, at(o, back, u, 10, 4), Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());
        }
        BlockPos stoneAt = at(o, back, 0, 6, 1);
        for (int u = -1; u <= 1; u++) for (int v = 5; v <= 7; v++) Build.set(level, at(o, back, u, v, 0), Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
        EvalStone stone = Reg.EVAL_STONE.get().create(level);
        if (stone != null) {
            stone.moveTo(stoneAt.getX() + 0.5, stoneAt.getY(), stoneAt.getZ() + 0.5, 0, 0);
            level.addFreshEntity(stone);
        }
        person(level, at(o, back, 2, 7, 1), back.getOpposite(), TownFolk.ASSESSOR);
    }

    private static void shop(ServerLevel level, BlockPos o, Direction back, int role) {
        boolean smith = role == TownFolk.SMITH;
        Block wall = smith ? Blocks.STONE_BRICKS : Blocks.WHITE_TERRACOTTA, log = smith ? Blocks.SPRUCE_LOG : Blocks.DARK_OAK_LOG;
        shell(level, o, back, 4, 8, 5, wall, log, smith ? Blocks.BRICK_STAIRS : Blocks.PURPUR_STAIRS, smith ? Blocks.SPRUCE_PLANKS : Blocks.DARK_OAK_PLANKS);
        for (int u = -2; u <= 2; u++) for (int y = 1; y <= 3; y++) Build.set(level, at(o, back, u, 0, y), Blocks.AIR.defaultBlockState());
        Block cloth = smith ? Blocks.ORANGE_WOOL : Blocks.PURPLE_WOOL;
        for (int u = -3; u <= 3; u++) Build.set(level, at(o, back, u, -1, 4), (u % 2 == 0 ? cloth : Blocks.WHITE_WOOL).defaultBlockState());
        for (int u = -3; u <= 3; u++) { // counter, with a gap to walk through
            if (u == 3) continue;
            Build.set(level, at(o, back, u, 4, 1), (smith ? Blocks.SMOOTH_STONE : Blocks.CHISELED_BOOKSHELF).defaultBlockState());
        }
        if (smith) {
            Build.set(level, at(o, back, -3, 7, 1), Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, back.getOpposite()));
            Build.set(level, at(o, back, -2, 7, 1), Blocks.LAVA_CAULDRON.defaultBlockState());
            Build.set(level, at(o, back, 0, 7, 1), Blocks.ANVIL.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, back.getClockWise()));
            Build.set(level, at(o, back, 2, 7, 1), Blocks.SMITHING_TABLE.defaultBlockState());
            Build.set(level, at(o, back, 3, 2, 1), Blocks.GRINDSTONE.defaultBlockState());
        } else {
            for (int u = -3; u <= 3; u++) for (int y = 1; y <= 3; y++) Build.set(level, at(o, back, u, 7, y), Blocks.BOOKSHELF.defaultBlockState());
            Build.set(level, at(o, back, 0, 7, 2), Blocks.AMETHYST_BLOCK.defaultBlockState());
            Build.set(level, at(o, back, -3, 2, 1), Blocks.ENCHANTING_TABLE.defaultBlockState());
            Build.set(level, at(o, back, 3, 2, 1), Reg.MANA_CRYSTAL_BLOCK.get().defaultBlockState());
            Build.set(level, at(o, back, -2, 4, 2), Reg.MANA_CRYSTAL_BLOCK.get().defaultBlockState());
        }
        hang(level, at(o, back, -2, 2, 4));
        hang(level, at(o, back, 2, 5, 4));
        beam(level, o, back, 4, 4, 5, log);
        person(level, at(o, back, 0, 5, 1), back.getOpposite(), role);
    }

    private static void home(ServerLevel level, BlockPos o, Direction back) {
        shell(level, o, back, 4, 7, 5, Blocks.WHITE_TERRACOTTA, Blocks.OAK_LOG, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.OAK_PLANKS);
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, back);
        Build.set(level, at(o, back, 0, 0, 1), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        Build.set(level, at(o, back, 0, 0, 2), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        glass(level, at(o, back, -2, 0, 2), back.getAxis() == Direction.Axis.X);
        glass(level, at(o, back, 2, 0, 2), back.getAxis() == Direction.Axis.X);
        for (int s = -1; s <= 1; s += 2) {
            BlockState bed = Blocks.BLUE_BED.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, back);
            Build.set(level, at(o, back, s * 3, 5, 1), bed.setValue(BlockStateProperties.BED_PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT));
            Build.set(level, at(o, back, s * 3, 6, 1), bed.setValue(BlockStateProperties.BED_PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        }
        Build.set(level, at(o, back, 0, 6, 1), Blocks.CRAFTING_TABLE.defaultBlockState());
        Build.set(level, at(o, back, 1, 6, 1), Blocks.BARREL.defaultBlockState());
        hang(level, at(o, back, 0, 3, 4));
        beam(level, o, back, 4, 3, 5, Blocks.OAK_LOG);
        EntityType.VILLAGER.spawn(level, at(o, back, 0, 3, 1), MobSpawnType.STRUCTURE);
    }

    private static void wall(ServerLevel level, BlockPos c) {
        for (int i = -R; i <= R; i++) {
            for (BlockPos p : new BlockPos[]{c.offset(i, 1, -R), c.offset(i, 1, R), c.offset(-R, 1, i), c.offset(R, 1, i)}) {
                if (p.getZ() - c.getZ() == R && Math.abs(i) <= 2) continue; // the gate
                boolean post = Math.floorMod(i, 7) == 0;
                Build.set(level, p, Blocks.STONE_BRICKS.defaultBlockState());
                Build.set(level, p.above(), Blocks.STONE_BRICKS.defaultBlockState());
                Build.set(level, p.above(2), (post ? Blocks.STONE_BRICKS : Blocks.STONE_BRICK_SLAB).defaultBlockState());
                if (post) Build.set(level, p.above(3), Blocks.LANTERN.defaultBlockState());
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            BlockPos t = c.offset(s * 3, 1, R);
            Build.fill(level, t, t.above(5), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            Build.set(level, t.above(6), Blocks.LANTERN.defaultBlockState());
        }
        Build.fill(level, c.offset(-2, 6, R), c.offset(2, 6, R), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
        Build.set(level, c.offset(0, 6, R), Blocks.GILDED_BLACKSTONE.defaultBlockState());
        hang(level, c.offset(0, 4, R));
    }

    /** A gravel road from the town gate to the village bell, lit every nine blocks. */
    private static void road(ServerLevel level, BlockPos bell, BlockPos c) {
        double x = c.getX(), z = c.getZ() + R + 1;
        double tx = bell.getX(), tz = bell.getZ();
        // walk round the wall first when the village lies behind it
        List<double[]> way = new ArrayList<>();
        way.add(new double[]{x, z + 5});
        if (tz < c.getZ() + R) way.add(new double[]{c.getX() + (tx < c.getX() ? -1 : 1) * (R + 6), c.getZ() + R + 6});
        if (tz < c.getZ() - R) way.add(new double[]{c.getX() + (tx < c.getX() ? -1 : 1) * (R + 6), c.getZ() - R - 6});
        way.add(new double[]{tx, tz});
        int step = 0;
        for (double[] to : way) {
            double d = Math.hypot(to[0] - x, to[1] - z);
            for (int i = 0; i < d; i++) {
                x += (to[0] - x) / Math.max(1, d - i);
                z += (to[1] - z) / Math.max(1, d - i);
                if (Math.hypot(tx - x, tz - z) < 5) return;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        int px = (int) Math.floor(x) + dx, pz = (int) Math.floor(z) + dz;
                        BlockPos g = new BlockPos(px, top(level, px, pz) - 1, pz);
                        BlockState s = level.getBlockState(g);
                        if (!s.getFluidState().isEmpty()) Build.set(level, g, Blocks.SPRUCE_PLANKS.defaultBlockState());
                        else if (s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(Blocks.SNOW_BLOCK)) {
                            Build.set(level, g, (Build.noise(g, 44) < 60 ? Blocks.DIRT_PATH : Blocks.GRAVEL).defaultBlockState());
                            if (level.getBlockState(g.above()).canBeReplaced()) Build.set(level, g.above(), Blocks.AIR.defaultBlockState());
                        }
                    }
                }
                if (++step % 9 == 4) {
                    int lx = (int) Math.floor(x) + 3, lz = (int) Math.floor(z);
                    BlockPos l = new BlockPos(lx, top(level, lx, lz), lz);
                    if (level.getBlockState(l.below()).is(BlockTags.DIRT) || level.getBlockState(l.below()).is(BlockTags.SAND)) {
                        Build.fill(level, l, l.above(2), Blocks.DARK_OAK_FENCE.defaultBlockState());
                        Build.set(level, l.above(3), Blocks.LANTERN.defaultBlockState());
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ gates in the world

    /** A new hunter's first job: a gate opens outside the town. */
    public static void firstGate(ServerPlayer p) {
        openGateNear(p, 34);
    }

    public static GateEntity openGateNear(ServerPlayer p, int distance) {
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        double best = Double.MAX_VALUE;
        for (int i = 0; i < 40; i++) { // the flattest open spot around, outside any town
            double a = Math.toRadians(p.getYRot() + 90) + i * 0.62, d = distance + i * 0.6;
            int x = p.getBlockX() + (int) (Math.cos(a) * d), z = p.getBlockZ() + (int) (Math.sin(a) * d);
            int y = top(level, x, z);
            BlockPos q = new BlockPos(x, y, z);
            double score = Math.abs(y - p.getBlockY()) * 0.4 + i * 0.05;
            for (int k = 0; k < 8; k++) score += Math.abs(top(level, x + (int) (Math.cos(k * 0.785) * 4), z + (int) (Math.sin(k * 0.785) * 4)) - y);
            if (!level.getFluidState(q.below()).isEmpty()) score += 40;
            if (WorldState.get(level.getServer()).towns.stream().anyMatch(t -> Math.max(Math.abs(t.getX() - x), Math.abs(t.getZ() - z)) < R + 4)) score += 60;
            if (score < best) {
                best = score;
                at = q;
            }
        }
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-4, 0, -4), at.offset(4, 6, 4))) { // the tear burns away what stands in it
            BlockState s = level.getBlockState(q);
            if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND)) {
                Build.set(level, q, Blocks.AIR.defaultBlockState());
            }
        }
        GateEntity gate = new GateEntity(Reg.GATE.get(), level);
        gate.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        level.addFreshEntity(gate);
        Net.notice(p, Net.QUEST, "A GATE HAS OPENED", "E-rank, at " + at.getX() + ", " + at.getY() + ", " + at.getZ());
        return gate;
    }
}
