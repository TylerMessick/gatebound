package com.messickmedia.cursed;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntPredicate;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** What all techniques share: who may cast what and when, chants, burnout, and cutting blocks without stopping the server. */
public final class Tech {
    private Tech() {}

    static final class State {
        final long[][] ready = new long[Kit.values().length][Kit.COUNT];
        final int[][] full = new int[Kit.values().length][Kit.COUNT];
        long busy, burnt, sealed, guarded;                  // guarded: nothing touches him until then
        int chant;                                          // ticks of the chant so far, 0 = none
        IntPredicate chanting;                              // each tick of it; true when it is spoken to the end
        boolean dirty = true;
        long cut = -9999, cleft = -9999;                    // Shrine: when Dismantle and Cleave last drew blood
        boolean infinity;                                   // Limitless
        int infinityLeft;
        int air = Limitless.AIR;                            // ticks of flight he has left
        boolean aloft, gliding;
        long shield;                                        // doors between him and them
        Vec3 shieldAt, shieldWay;
        Kit seen;
        Kit kit;                                            // the move he used last, when, and how often it has hit since
        int slot, landed;
        long cast;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final java.util.ArrayDeque<Runnable> CARVE = new java.util.ArrayDeque<>();

    static State state(ServerPlayer p) { return STATES.computeIfAbsent(p.getUUID(), k -> new State()); }
    static Kit kit(ServerPlayer p) { return Kit.of(p, Fight.data(p)); }

    /** Hands taken: no punching in the middle of it. */
    static boolean busy(ServerPlayer p) {
        State st = STATES.get(p.getUUID());
        return st != null && (st.busy > p.level().getGameTime() || st.chant > 0);
    }

    static void no(ServerPlayer p, String why, Object... a) { p.displayClientMessage(Component.translatable("cursedflow.no." + why, a), true); }
    static void say(ServerPlayer p, String what, int color) { p.displayClientMessage(Component.translatable("cursedflow.say." + what).withColor(color), true); }

    /** Bit by bit: moves that wait for something other than time and level. */
    private static int shut(ServerPlayer p, Kit k) { return k == Kit.MANIPULATION ? Manipulation.shut(p) : k == Kit.IDLE ? p.isCreative() ? 0 : Idle.shut(Fight.data(p)) : k == Kit.SHRINE && !Shrine.open(p) ? 1 << Shrine.ARROW : 0; }

    static Net.Tech view(ServerPlayer p) {
        State st = state(p);
        Kit k = kit(p);
        if (k == null) return new Net.Tech(-1, new int[Kit.COUNT], new int[Kit.COUNT], 0, 0, 0, false, 0, 0, 0);
        long now = p.level().getGameTime();
        int[] left = new int[Kit.COUNT];
        for (int i = 0; i < Kit.COUNT; i++) left[i] = (int) Math.max(0, st.ready[k.ordinal()][i] - now);
        return new Net.Tech(k.ordinal(), left, st.full[k.ordinal()].clone(), shut(p, k), (int) Math.max(0, Math.max(st.burnt, st.sealed) - now), st.chant, st.infinity, st.gliding ? -1 : st.aloft ? st.air : 0, Fight.data(p).jackpot, k == Kit.IDLE ? Fight.data(p).souls : k == Kit.MANIPULATION ? Manipulation.packed(Fight.data(p)) : k == Kit.TIDES && Tides.open(p) ? 1 : k == Kit.COPY || k == Kit.COPY_WHOLE ? Vow.packed(p) : 0);
    }

    static void cast(ServerPlayer p, int slot) {
        Kit k = kit(p);
        if (k == null || slot < 0 || slot >= Kit.COUNT || !p.isAlive() || p.isSpectator()) return;
        State st = state(p);
        Sorcerer s = Fight.data(p);
        long now = p.level().getGameTime();
        boolean all = p.isCreative(), off = st.infinity && slot == Limitless.INFINITY && (k == Kit.LIMITLESS || k == Kit.SIX_EYES);
        if (off) {                                                                        // letting go of it is always possible
            Limitless.infinity(p, st, false);
            return;
        }
        if (busy(p) || st.ready[k.ordinal()][slot] > now) return;
        if (st.sealed > now) { no(p, "sealed", (st.sealed - now + 19) / 20); return; }
        if (!all && st.burnt > now) { no(p, "burnt", (st.burnt - now + 19) / 20); return; }
        if (!all && s.level < k.level[slot]) { no(p, "level", k.level[slot]); return; }
        if ((shut(p, k) >> slot & 1) != 0) { no(p, k == Kit.IDLE ? "souls" : k == Kit.MANIPULATION ? "curses" : "arrow"); return; }
        if (slot == 6 && (Shrine.inDomain(p) || Limitless.inDomain(p) || Gamble.inDomain(p) || Idle.inDomain(p) || Tides.inDomain(p) || Shadows.inDomain(p) || Realm.in(p) || Fight.data(p).jackpot > 0)) return;
        float cost = k.cost[slot] * s.waste() * Path.ease(s, k, slot);
        if (!all && s.energy < cost) { no(p, Heaven.has(p) ? "breath" : "energy"); return; }
        if (!all) s.energy -= cost;
        s.dirty = true;
        st.full[k.ordinal()][slot] = all ? Math.min(20, k.cooldown[slot]) : Math.round(k.cooldown[slot] * Path.ease(s, k, slot));
        st.ready[k.ordinal()][slot] = now + st.full[k.ordinal()][slot];
        st.dirty = true;
        Fight.stopMove(p);
        Plants.used(p);
        Path.cast(p, st, k, slot);
        if (k == Kit.SHRINE) Shrine.cast(p, st, slot);
        else if (k == Kit.HEAVENLY || k == Kit.HEAVENLY_ARMED) Heaven.cast(p, st, k, slot);
        else if (k == Kit.IDLE) Idle.cast(p, st, slot);
        else if (k == Kit.TEN_SHADOWS || k == Kit.TEN_SHADOWS_DEEP) Shadows.cast(p, st, k == Kit.TEN_SHADOWS_DEEP, slot);
        else if (k == Kit.TIDES) Tides.cast(p, st, slot);
        else if (k == Kit.PLANTS) Plants.cast(p, st, slot);
        else if (k == Kit.COPY || k == Kit.COPY_WHOLE) Vow.cast(p, st, k == Kit.COPY_WHOLE, slot);
        else if (k == Kit.MANIPULATION) Manipulation.cast(p, st, slot);
        else if (k == Kit.LOVE_TRAIN) Gamble.cast(p, st, slot);
        else Limitless.cast(p, st, k, slot);
    }

    /** Starts a chant. Everything stands still for it, and a real hit ends it. */
    static void chant(State st, IntPredicate each) {
        st.chant = 1;
        st.chanting = each;
        st.dirty = true;
    }

    static void burn(ServerPlayer p, int ticks) {
        State st = state(p);
        st.burnt = p.level().getGameTime() + ticks;
        st.dirty = true;
    }

    // ---------------------------------------------------------------- the world
    static Vec3 flat(float yaw) { return Vec3.directionFromRotation(0, yaw); }

    static Vec3 ground(ServerLevel l, Vec3 at) {
        Vec3 top = at.add(0, 3, 0);
        return l.clip(new ClipContext(top, top.add(0, -12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getLocation();
    }

    static java.util.List<net.minecraft.world.entity.LivingEntity> foes(ServerPlayer p, Vec3 c, double r, double high) {
        return p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(c, c).inflate(r, high, r), t -> Fight.foe(p, t) && t.position().subtract(c).horizontalDistance() < r + t.getBbWidth() / 2);
    }

    static boolean soft(ServerLevel l, BlockPos b, float most) {
        BlockState s = l.getBlockState(b);
        float h = s.getDestroySpeed(l, b);
        // the ground itself holds, unless it is something that spares nothing
        return !s.isAir() && h >= 0 && h <= most && (most > 50 || !s.is(BlockTags.MINEABLE_WITH_SHOVEL) && !s.is(BlockTags.MINEABLE_WITH_PICKAXE)) && l.getBlockEntity(b) == null && s.getFluidState().isEmpty();
    }

    /** Takes blocks away if the world and whoever owns the place allow it. */
    static void carve(ServerPlayer p, BlockPos b, float most) {
        ServerLevel l = p.serverLevel();
        if (!l.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) || !l.isLoaded(b) || !soft(l, b, most)) return;
        CARVE.add(() -> {
            if (!soft(l, b, most) || !p.mayInteract(l, b)) return;
            if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(l, b, l.getBlockState(b), p)).isCanceled()) return;
            if (l.random.nextInt(6) == 0) l.levelEvent(2001, b, net.minecraft.world.level.block.Block.getId(l.getBlockState(b)));
            l.setBlock(b, Blocks.AIR.defaultBlockState(), 2 | 16);
        });
    }

    // ---------------------------------------------------------------- time
    static void tick() {
        Shrine.tick();
        Limitless.tick();
        Heaven.tick();
        Gamble.tick();
        Idle.tick();
        Manipulation.tick();
        Tides.tick();
        Shadows.tick();
        Realm.tickAll();
        Plants.tick();
        for (int i = 0; i < 90 && !CARVE.isEmpty(); i++) CARVE.poll().run();
        if (CARVE.size() > 9000) CARVE.clear();
    }

    static void tick(ServerPlayer p) {
        State st = state(p);
        Kit k = kit(p);
        if (k != st.seen) {
            st.seen = k;
            st.dirty = true;
        }
        if (st.chant > 0) {
            st.chant++;
            p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
            if (st.chanting.test(st.chant)) {
                st.chant = 0;
                st.dirty = true;
            }
        }
        Limitless.tick(p, st, k);
        Gamble.tick(p, st);
        Idle.tick(p, st);
        Manipulation.tick(p, st);
        Tides.tick(p, st);
        Shadows.tick(p, st);
        Vow.tick(p, st);
        Plants.tick(p, st);
        if (p.tickCount % 10 == 0) Path.tell(p);
        if (st.dirty || p.tickCount % 20 == 0) {
            st.dirty = false;
            PacketDistributor.sendToPlayer(p, view(p));
        }
    }

    /** What a blow does to him while he is at it: it can break the chant, and the opening of a domain cannot be touched. */
    static float hurt(ServerPlayer p, float amount) {
        State st = state(p);
        if (st.chant > 0 && amount >= 3) {
            st.chant = 0;
            st.dirty = true;
            Net.pose(p, "");
            no(p, "broken");
        }
        if (st.guarded > p.level().getGameTime()) return 0;
        return Shrine.hurt(p) * Limitless.hurt(p) * Idle.hurt(p) * Tides.hurt(p) * Shadows.hurt(p) * Realm.hurt(p) * Vow.hurt(p);
    }

    /** It came to nothing: he may try again at once, and keeps what it would have cost. */
    static void again(ServerPlayer p, int slot) {
        State st = state(p);
        Kit k = kit(p);
        st.ready[k.ordinal()][slot] = p.level().getGameTime() + 8;
        st.full[k.ordinal()][slot] = 8;
        st.dirty = true;
        Sorcerer s = Fight.data(p);
        if (!p.isCreative()) s.energy = Math.min(s.max(), s.energy + k.cost[slot] * s.waste());
        s.dirty = true;
    }

    /** His own domain stands round him. */
    static boolean home(ServerPlayer p) { return Shrine.inDomain(p) || Limitless.inDomain(p) || Gamble.inDomain(p) || Idle.inDomain(p) || Tides.inDomain(p) || Shadows.inDomain(p) || Realm.in(p); }

    static void refresh(ServerPlayer p) { state(p).dirty = true; }

    static void ready(ServerPlayer p) {
        State st = state(p);
        for (long[] r : st.ready) java.util.Arrays.fill(r, 0);
        st.cut = st.cleft = -9999;
        st.burnt = st.sealed = st.busy = st.guarded = 0;
        st.dirty = true;
    }

    /** His technique goes quiet for a while. */
    static void seal(ServerPlayer p, int ticks) {
        if (Heaven.has(p)) return;                                                         // there is nothing to cut off
        Shrine.leave(p);
        Limitless.leave(p);
        Gamble.leave(p);
        Idle.leave(p);
        Manipulation.leave(p);
        Tides.leave(p);
        Shadows.leave(p);
        Realm.leave(p);
        Vow.leave(p);
        Plants.leave(p);
        State st = state(p);
        st.sealed = p.level().getGameTime() + ticks;
        st.chant = 0;
        st.dirty = true;
        if (st.infinity) Limitless.infinity(p, st, false);
    }

    static void leave(ServerPlayer p) {
        Shrine.leave(p);
        Limitless.leave(p);
        Gamble.leave(p);
        Idle.leave(p);
        Manipulation.leave(p);
        Tides.leave(p);
        Shadows.leave(p);
        Realm.leave(p);
        Vow.leave(p);
        Plants.leave(p);
        STATES.remove(p.getUUID());
    }

    static void clear() {
        Shrine.clear();
        Limitless.clear();
        Heaven.clear();
        Gamble.clear();
        Idle.clear();
        Manipulation.clear();
        Tides.clear();
        Shadows.clear();
        Realm.clear();
        Vow.clear();
        Plants.clear();
        STATES.clear();
        CARVE.clear();
    }

    // ---------------------------------------------------------------- for the test film
    public static void film(ServerPlayer p) { ready(p); }

    /** 1 is the fire open? 2 open it. 3 is he burnt out? 4 is Infinity up? 5 does a sure hit land on him? 6 cut it off. */
    public static boolean film(ServerPlayer p, int what) {
        State st = state(p);
        if (what == 2) {
            st.cut = st.cleft = p.level().getGameTime();
            st.dirty = true;
        }
        if (what == 5) {                                                                  // a hit that cannot miss
            Fight.sure = true;
            p.invulnerableTime = 0;
            boolean hurt = p.hurt(p.damageSources().magic(), 2);
            Fight.sure = false;
            return hurt;
        }
        if (what == 6) seal(p, 60);
        if (what == 7) return st.aloft;
        if (what == 8) return st.gliding;
        if (what == 9) return st.burnt > p.level().getGameTime() - 300;                     // burnt out now, or a moment ago
        return what == 3 ? st.burnt > p.level().getGameTime() : what == 4 ? st.infinity : Shrine.open(p);
    }
}
