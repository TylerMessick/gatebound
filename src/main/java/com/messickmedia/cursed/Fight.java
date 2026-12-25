package com.messickmedia.cursed;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import com.messickmedia.cursed.curse.Curse;

/** Cursed energy and the body. Everything here runs on the server; it decides, and tells the clients what to show. */
public final class Fight {
    private static final class State {
        Move move;
        int t, combo, pressed = -99, idle, stepLeft, stepWait;
        boolean queued, blocking, landed;
        int blockAge;
        Vec3 aim = Vec3.ZERO;
    }

    private static final class Task {
        int left;
        final Runnable run;

        Task(int left, Runnable run) { this.left = left; this.run = run; }
    }

    private static final class Hold { int left; Vec3 release; boolean still; }

    static final boolean FILM = Boolean.getBoolean("cursedflow.film");
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final List<Task> TASKS = new ArrayList<>();
    private static final Map<LivingEntity, Hold> HELD = new HashMap<>();
    /** True while a blow that carries cursed energy is being dealt: curses only fear those. */
    public static boolean cursed;
    /** True while a hit lands that cannot miss: the sure hit of a domain, or a tool that undoes techniques. */
    static boolean sure;

    public static Sorcerer data(Player p) { return p.getData(CursedFlow.SORCERER); }
    private static State state(Player p) { return STATES.computeIfAbsent(p.getUUID(), k -> new State()); }
    public static void later(int ticks, Runnable r) { in(ticks, r); }

    /** Who one of his would go for: whatever is hostile, and whoever he may fight. */
    public static boolean enemy(ServerPlayer p, LivingEntity t) { return foe(p, t) && (t instanceof Enemy || t instanceof com.messickmedia.cursed.curse.Shade || t instanceof Player || t == p.getLastHurtMob() || t == p.getLastHurtByMob()); }

    public static void byRemade(ServerPlayer p, LivingEntity it, LivingEntity t, float damage, boolean big) {
        Vec3 f = t.position().subtract(it.position()).multiply(1, 0, 1).normalize(), at = t.getBoundingBox().getCenter();
        hold(t, big ? 5 : 3, f.scale(big ? 0.8 : 0.25).add(0, big ? 0.3 : 0.1, 0));
        deal(p, t, damage * data(p).power(), p.damageSources().playerAttack(p));
        Net.cue(p.serverLevel(), Net.SPARK, t.getId(), at, big ? 1.8 : 1, f.x, f.z, big ? 1 : 0, big ? Idle.C_SOUL : 0xFFFFFF);
        if (big) Net.cue(p.serverLevel(), Net.SHAKE, 0, at, 0.35, 0, 0, 0, 0);
        snd(p.serverLevel(), at, big ? "hit_heavy" : "hit", 0.9, 0.9 + p.getRandom().nextFloat() * 0.2);
    }

    public static void shadow(ServerLevel l, Vec3 at, double size, int life) { Shadows.pool(l, at, size, life); }
    public static void shake(ServerLevel l, Vec3 at, double much) { Net.cue(l, Net.SHAKE, 0, at, much, 0, 0, 0, 0); }
    /** What somebody hurts others with, as the wheel tells things apart: his technique, his weapon, his bare hands. */
    public static String how(ServerPlayer p, net.minecraft.world.damagesource.DamageSource by) { return Tech.busy(p) ? data(p).technique : blade(p) ? "blade" : by.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK) ? "hands" : by.getMsgId(); }

    /** Takes energy for something that goes on. False when there is none left. */
    public static boolean fuel(ServerPlayer p, float amount) {
        if (p.isCreative()) return true;
        Sorcerer s = data(p);
        s.energy = Math.max(0, s.energy - amount * s.waste());
        s.dirty = true;
        return s.energy > 0;
    }

    static void in(int ticks, Runnable r) { TASKS.add(new Task(ticks, r)); }

    static void snd(ServerLevel l, Vec3 at, String name, double vol, double pitch) {
        if (FILM) System.out.println("FILMSND " + System.nanoTime() + " " + name + " " + vol + " " + pitch);
        l.playSound(null, at.x, at.y, at.z, CursedFlow.sound(name), SoundSource.PLAYERS, (float) vol, (float) pitch); }

    public static boolean foe(LivingEntity p, LivingEntity t) {
        if (t instanceof com.messickmedia.cursed.curse.Remade m && m.owner() == p || t instanceof Curse c && c.owner() == p || t instanceof com.messickmedia.cursed.curse.Ray || t instanceof com.messickmedia.cursed.curse.Shade d && d.owner() == p) return false;
        if (t == p || !t.isAlive() || t.isSpectator() || t instanceof AbstractVillager || t instanceof TamableAnimal a && a.isTame()) return false;
        return !(t instanceof Player q) || !q.isCreative() && (!(p instanceof Player me) || me.canHarmPlayer(q));
    }

    // ---------------------------------------------------------------- what the keys ask for
    static void act(ServerPlayer p, int what, int arg) {
        if (!p.isAlive() || p.isSpectator()) return;
        Sorcerer s = data(p);
        State st = state(p);
        if (what <= Net.BLOCK && Tech.busy(p)) return;
        switch (what) {
            case Net.TECH -> Tech.cast(p, arg);
            case Net.STRIKE -> {
                if (st.move != null) {
                    // the second press is the timing of a Black Flash: only the first one after the start counts
                    if (st.pressed == -99) st.pressed = Math.abs(arg - st.t) <= 6 ? arg : st.t;
                    st.queued = true;
                    return;
                }
                boolean air = !p.onGround() && p.getDeltaMovement().y < 0.12 && !p.isInWater() && !p.getAbilities().flying && !p.level().noCollision(p, p.getBoundingBox().move(0, -3.2, 0)) && p.level().noCollision(p, p.getBoundingBox().move(0, -0.7, 0));
                begin(p, st, air && !blade(p) ? Move.SLAM : next(p, s, st));
            }
            case Net.HEAVY -> { if (st.move == null || st.t >= st.move.next - 3) begin(p, st, blade(p) ? Move.CUT3 : s.flow == Sorcerer.LEGS ? Move.AXE : Move.HEAVY); }
            case Net.LAUNCH -> { if (st.move == null || st.t >= st.move.hit + 2) begin(p, st, Move.LAUNCH); }
            case Net.DASH -> { if (st.move == null || st.t >= st.move.next - 3) begin(p, st, Move.DASH); }
            case Net.STEP -> step(p, st, arg);
            case Net.BLOCK -> {
                boolean on = arg == 1 && st.move == null;
                if (on == st.blocking) return;
                st.blocking = on;
                st.blockAge = 0;
                Net.pose(p, on ? "block" : "");
            }
            case Net.FLOW -> flow(p, arg);
            case Net.CHOOSE -> Path.choose(p, arg);
            case Net.SPEND -> {
                if (s.points <= 0) return;
                if (arg == 0 && s.reserves < Sorcerer.CAP) s.reserves++;
                else if (arg == 1 && s.output < Sorcerer.CAP) s.output++;
                else if (arg == 2 && s.control < Sorcerer.CAP) s.control++;
                else return;
                s.points--;
                s.dirty = true;
            }
            default -> {}
        }
    }

    static void stopMove(ServerPlayer p) {
        State st = state(p);
        st.move = null;
        st.blocking = false;
    }

    static void flow(ServerPlayer p, int to) {
        Sorcerer s = data(p);
        to = Math.max(0, Math.min(4, to));
        if (to != 0 && Heaven.has(p)) {
            to = 0;
            Tech.no(p, "none");
        }
        if (to != 0 && s.energy < 3) to = 0;
        if (to == s.flow) return;
        boolean lit = s.flow == 0;
        s.flow = to;
        s.dirty = true;
        body(p, s);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, Net.look(p, s));
        snd(p.serverLevel(), p.position(), to == 0 ? "fade" : "ignite", to == 0 ? 0.5 : 0.8, lit ? 1 : 1.25);
        if (lit && to != 0 && state(p).move == null) {
            Net.pose(p, "ignite");
            Net.cue(p.serverLevel(), Net.RING, 0, p.position().add(0, 0.1, 0), 2.6, 0, 0, 8, s.color);
        }
    }

    public static boolean blade(Player p) { return Heaven.tool(p.getMainHandItem()); }

    private static Move next(ServerPlayer p, Sorcerer s, State st) {
        Move[] chain = blade(p) ? Move.BLADE : s.flow == Sorcerer.LEGS ? Move.FEET : Move.HANDS;
        return chain[st.combo % chain.length];
    }

    private static void begin(ServerPlayer p, State st, Move m) {
        if (st.stepLeft > 2) return;
        st.blocking = false;
        st.move = m;
        st.t = 0;
        st.queued = st.landed = false;
        st.pressed = -99;
        st.idle = 0;
        Net.pose(p, m.id());
        LivingEntity t = best(p, m.reach + 3, 60);
        st.aim = t != null ? t.position().subtract(p.position()).multiply(1, 0, 1) : Vec3.ZERO;
        if (m == Move.SLAM) push(p, new Vec3(p.getDeltaMovement().x * 0.3, 0.28, p.getDeltaMovement().z * 0.3));
    }

    private static void step(ServerPlayer p, State st, int dir) {
        if (st.stepWait > 0 || st.move != null && st.t < st.move.hit + 1) return;
        st.move = null;
        st.blocking = false;
        st.stepLeft = 7;
        st.stepWait = 13;
        Vec3 f = Vec3.directionFromRotation(0, p.getYRot()), r = new Vec3(-f.z, 0, f.x);
        Vec3 v = switch (dir) { case 1 -> f.scale(-1); case 2 -> r; case 3 -> r.scale(-1); default -> f; };
        double k = data(p).covers(true) ? 1.25 : 0.95;
        push(p, v.scale(k).add(0, p.onGround() ? 0.12 : 0, 0));
        Net.pose(p, switch (dir) { case 1 -> "stepb"; case 2 -> "stepr"; case 3 -> "stepl"; default -> "stepf"; });
        snd(p.serverLevel(), p.position(), "step", 0.7, 1);
    }

    private static void push(ServerPlayer p, Vec3 v) {
        p.setDeltaMovement(v);
        p.hurtMarked = true;
    }

    // ---------------------------------------------------------------- landing it
    private static List<LivingEntity> reached(ServerPlayer p, double reach, double arc) {
        Vec3 f = p.getLookAngle().multiply(1, 0, 1).normalize(), at = p.position().add(0, 1, 0);
        List<LivingEntity> out = p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach + 1, 1.8, reach + 1), t -> {
            if (!foe(p, t)) return false;
            Vec3 d = t.position().subtract(p.position()).multiply(1, 0, 1);
            double far = d.length() - t.getBbWidth() / 2;
            if (far > reach) return false;
            return far < 0.6 || arc >= 180 || d.normalize().dot(f) > Math.cos(Math.toRadians(arc));
        });
        out.removeIf(t -> !p.hasLineOfSight(t));
        out.sort(Comparator.comparingDouble(t -> t.position().distanceToSqr(at)));
        return out;
    }

    private static LivingEntity best(ServerPlayer p, double reach, double arc) {
        List<LivingEntity> l = reached(p, reach, arc);
        return l.isEmpty() ? null : l.get(0);
    }

    private static void land(ServerPlayer p, State st) {
        Move m = st.move;
        Sorcerer s = data(p);
        ServerLevel l = p.serverLevel();
        boolean heaven = Heaven.has(p);
        boolean legs = m.limb == 'L', lit = m.limb == 'B' ? s.flow == Sorcerer.FISTS || s.flow == Sorcerer.FULL : s.covers(legs);
        float cost = (2 + m.damage * 0.45F) * s.waste();
        if (lit && s.energy < cost) {
            lit = false;
            flow(p, 0);
        }
        Vec3 f = p.getLookAngle().multiply(1, 0, 1).normalize(), fist = p.position().add(f.scale(1.5)).add(0, m == Move.LOWKICK ? 0.6 : m == Move.SLAM || m == Move.AXE ? 0.3 : 1.25, 0);
        boolean big = m.stop >= 6;
        snd(l, fist, m.limb == 'B' ? "cut" : big ? "whoosh_heavy" : "whoosh", 0.8, 0.95 + l.random.nextFloat() * 0.15);
        if (m.limb == 'B') {
            double a = m == Move.CUT1 ? Math.PI - 0.5 : m == Move.CUT2 ? -0.35 : Math.PI / 2;
            Net.cue(l, Net.SLASH, 0, p.position().add(f.scale(1.1)).add(0, 1.25, 0), a, (m == Move.CUT3 ? 2.9 : 2.4) * (lit ? 1.15 : 0.9), p.getYRot(), lit ? 9 : 6, lit ? s.color : 0xDDE6F0);
        }
        if (m == Move.SLAM || m == Move.AXE) {
            Vec3 g = p.position().add(f.scale(1.7));
            ground(l, g, lit ? 26 : 12, lit ? 1.0 : 0.6);
            Net.cue(l, Net.RING, 0, g.add(0, 0.12, 0), lit ? 5.5 : 3, 0, 0, 10, lit ? s.color : 0xFFFFFF);
            Net.cue(l, Net.SHAKE, 0, g, lit ? 0.7 : 0.4, 0, 0, 0, 0);
            snd(l, g, "slam", 0.9, 1.1);
        }
        List<LivingEntity> hits = reached(p, m.reach, m.arc);
        int most = m == Move.SLAM ? 8 : m.arc > 70 ? 4 : big ? 3 : 1;
        if (hits.size() > most) hits = new ArrayList<>(hits.subList(0, most));
        if (lit) s.energy = Math.max(0, s.energy - (hits.isEmpty() ? cost * 0.4F : cost));
        if (hits.isEmpty()) return;
        st.landed = true;

        float spread = s.flow == Sorcerer.FULL ? 0.72F : 1;                       // all over the body is thinner everywhere
        float base = m.damage * (1 + 0.004F * s.level), force = lit ? base * (1 + (s.power() - 1) * spread) : heaven ? base * (1 + (s.power() - 1) * 0.9F) : base;
        boolean timed = lit && Math.abs(st.pressed - m.hit) <= 1;
        boolean flash = false;
        if (lit && m.limb != 'B') {
            float luck = timed ? 0.13F + 0.005F * s.control + 0.06F * s.close : 0.004F;
            if (s.zone > 0) luck *= 1.6F;
            flash = s.forceFlash || l.random.nextFloat() < luck;
            s.forceFlash = false;
            s.close = flash ? 0 : timed ? s.close + 1 : s.close;
        }
        float hard = lit && Gamble.has(p) ? force * 1.12F : s.form > 0 ? force * 1.25F : force;                              // it catches on whatever it touches
        boolean late = lit && !flash && m.limb == 'H' && s.late();
        int stop = flash ? 13 : m.stop + (lit ? 2 : 0);
        for (LivingEntity t : hits) {
            Vec3 c = t.getBoundingBox().getCenter(), at = c.subtract(f.scale(t.getBbWidth() * 0.4));
            if (m == Move.AXE || m == Move.SLAM) at = c.add(0, t.getBbHeight() * 0.3, 0);
            double heavy = 1 - t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * 0.8, k = (lit || heaven ? 1.25 : 0.8) * (flash ? 1.7 : 1) * heavy;
            Vec3 fly = f.scale(m.back * k).add(0, m.up * (m.up > 0 ? k : 1) + (flash ? 0.25 : 0), 0);
            hold(t, stop, late ? Vec3.ZERO : fly);
            if (flash) {
                blow(p, t, hard * 2.5F, true);
            } else if (late) {
                blow(p, t, hard * 0.58F, true);
                Vec3 to = at;
                in(6, () -> {
                    if (!t.isAlive()) return;
                    hold(t, 4, fly);
                    blow(p, t, hard * 0.52F, true);
                    Net.cue(l, Net.SPARK, t.getId(), t.getBoundingBox().getCenter(), big ? 2.2 : 1.6, f.x, f.z, 1, s.color);
                    Net.cue(l, Net.SHAKE, 0, to, big ? 0.55 : 0.36, 0, 0, 0, 0);
                    snd(l, to, "divergent", 1, 0.95 + l.random.nextFloat() * 0.1);
                });
            } else if (m.limb == 'B' || heaven) Heaven.hit(p, t, hard, fly, stop);
            else blow(p, t, hard, lit);
            Net.cue(l, Net.SPARK, t.getId(), at, (lit || heaven ? 1.25 : 0.7) * (big ? 1.5 : 1), f.x, f.z, 0, lit ? s.color : 0xFFFFFF);
        }
        Vec3 first = hits.get(0).getBoundingBox().getCenter();
        Net.cue(l, Net.STOP, p.getId(), first, 0, 0, 0, stop, 0);
        Net.cue(l, Net.SHAKE, 0, first, flash ? 1 : (lit ? 0.3 : 0.15) + m.stop * 0.055, 0, 0, 0, 0);
        snd(l, first, big ? "hit_heavy" : "hit", 1, 0.92 + l.random.nextFloat() * 0.16);
        if (big && lit) {
            ground(l, hits.get(0).position(), 14, 0.8);
            Net.cue(l, Net.RING, 0, hits.get(0).position().add(0, 0.12, 0), 4, 0, 0, 9, s.color);
        }
        if (flash) {
            Net.cue(l, Net.FLASH, p.getId(), first.subtract(f.scale(0.4)), 1, f.x, f.z, l.random.nextInt(9999), 0);
            Net.cue(l, Net.FRAME, 0, first, 2.6, 0, 0, 1, 0);
            snd(l, first, "black_flash", 1.6, 1);
            ground(l, hits.get(0).position(), 34, 1.25);
            s.zone = 600;
            s.energy = Math.min(s.max(), s.energy + s.max() * 0.3F);
            s.gain(25 + s.level * 2);
            Path.flashed(p);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, Net.look(p, s));
            p.displayClientMessage(Component.translatable("cursedflow.flash").withColor(0xFF4048), true);
        }
        s.dirty = true;
    }

    /** A hit made of cursed energy, whatever kind it is. */
    static void deal(ServerPlayer p, LivingEntity t, float damage, net.minecraft.world.damagesource.DamageSource by) {
        cursed = true;
        t.invulnerableTime = 0;
        t.hurt(by, Path.dealt(p, damage));
        t.invulnerableTime = 0;
        cursed = false;
    }

    static void dealSure(ServerPlayer p, LivingEntity t, float damage, net.minecraft.world.damagesource.DamageSource by) {
        sure = true;
        deal(p, t, damage, by);
        sure = false;
    }

    /** Force and nothing else. From a body like that it still counts half against a curse. */
    static void blunt(ServerPlayer p, LivingEntity t, float damage) {
        t.invulnerableTime = 0;
        t.hurt(p.damageSources().playerAttack(p), t instanceof Curse && Heaven.has(p) ? damage * 2 : damage);
        t.invulnerableTime = 0;
    }

    private static void blow(ServerPlayer p, LivingEntity t, float damage, boolean lit) {
        cursed = lit;
        t.invulnerableTime = 0;
        t.hurt(p.damageSources().playerAttack(p), damage);
        t.invulnerableTime = 0;
        cursed = false;
    }

    /** Hit-stop: it hangs in place for a moment, then it flies. */
    static void hold(LivingEntity t, int ticks, Vec3 release) {
        Hold h = HELD.computeIfAbsent(t, k -> new Hold());
        h.left = ticks;
        h.release = release;
        h.still = false;
    }

    /** Held where it stands, feet on the ground. */
    static void freeze(LivingEntity t, int ticks) {
        hold(t, ticks, Vec3.ZERO);
        HELD.get(t).still = true;
    }

    public static void freezeFor(LivingEntity t, int ticks) { freeze(t, ticks); }
    public static boolean held(net.minecraft.world.entity.Entity t) { return HELD.containsKey(t); }

    /** A curse comes apart into what it was made of. */
    public static void vanish(ServerLevel l, LivingEntity t) { Net.cue(l, Net.SPARK, t.getId(), t.getBoundingBox().getCenter(), 1 + t.getBbHeight() * 0.45, 0, 0, 2, 0x8A4DFF); }

    public static void ground(ServerLevel l, Vec3 at, int cubes, double power) {
        Net.cue(l, Net.BURST, 0, at, power, 0, 0, cubes, 0);
        var state = l.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
        if (!state.isAir()) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.x, at.y + 0.2, at.z, cubes, 0.6, 0.2, 0.6, 0.2);
    }

    // ---------------------------------------------------------------- time
    @SubscribeEvent
    public void onTick(ServerTickEvent.Post e) {
        Tech.tick();
        for (Task t : List.copyOf(TASKS)) {
            if (--t.left > 0) continue;
            TASKS.remove(t);
            t.run.run();
        }
        HELD.entrySet().removeIf(q -> {
            LivingEntity t = q.getKey();
            Hold h = q.getValue();
            if (!t.isAlive() || t.isRemoved()) return true;
            boolean done = --h.left <= 0;
            t.setDeltaMovement(done ? h.release : new Vec3(0, t.onGround() ? 0 : h.still ? -0.25 : 0.03, 0));
            t.fallDistance = 0;
            t.hurtMarked = true;
            if (t instanceof Mob m) m.getNavigation().stop();
            return done;
        });
    }

    @SubscribeEvent
    public void onPlayer(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Sorcerer s = data(p);
        State st = state(p);
        if (st.stepLeft > 0) st.stepLeft--;
        if (st.stepWait > 0) st.stepWait--;
        if (st.blocking) st.blockAge++;
        if (st.move != null) {
            st.t++;
            Move m = st.move;
            if (m.lunge > 0 && (st.t == m.hit - 2 || m == Move.DASH && st.t >= 2 && st.t < m.hit - 1)) {
                LivingEntity t = m == Move.DASH ? best(p, 9, 50) : null;
                if (t != null) st.aim = t.position().subtract(p.position()).multiply(1, 0, 1);
                Vec3 f = p.getLookAngle().multiply(1, 0, 1).normalize();
                double room = st.aim.lengthSqr() > 0 ? st.aim.length() - 1.7 : 9, v = Math.min(m.lunge, Math.max(0, room * 0.42));
                push(p, (st.aim.lengthSqr() > 0 ? st.aim.normalize() : f).scale(v).add(0, Math.min(0, p.getDeltaMovement().y), 0));
            }
            if (m == Move.SLAM && st.t >= 5 && st.t < m.hit + 12 && !p.onGround()) {
                push(p, new Vec3(0, -1.5, 0));
                p.fallDistance = 0;
                if (st.t >= m.hit - 1) st.t = m.hit - 1;                            // hangs until the floor comes
            }
            if (st.t == m.hit) land(p, st);
            if (st.t >= m.next && st.queued) {
                st.combo++;
                begin(p, st, next(p, s, st));
            } else if (st.t >= m.length) {
                st.move = null;
                st.combo++;
            }
        } else if (++st.idle > 14) st.combo = 0;
        Tech.tick(p);
        // the pool
        float drain = switch (s.flow) { case Sorcerer.OFF -> 0; case Sorcerer.FULL -> 0.16F; default -> 0.06F; } * s.waste();
        s.energy = Math.min(s.max(), s.energy + (Tech.state(p).infinity ? 0 : s.regen() * (Heaven.has(p) ? 5.5F : s.flow == 0 ? 1.6F : 1)) - (p.isCreative() ? 0 : drain));
        if (s.energy <= 0) {
            s.energy = 0;
            flow(p, 0);
        }
        if (s.zone > 0 && --s.zone == 0) PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, Net.look(p, s));
        if (s.dirty || p.tickCount % 10 == 0) {
            s.dirty = false;
            PacketDistributor.sendToPlayer(p, new Net.Self(s.level, s.xp, s.points, s.reserves, s.output, s.control, s.energy, s.flow, s.color, s.zone));
        }
    }

    private static void set(ServerPlayer p, Holder<Attribute> a, String name, double amount, AttributeModifier.Operation op) {
        var i = p.getAttribute(a);
        ResourceLocation id = CursedFlow.id(name);
        if (i == null) return;
        i.removeModifier(id);
        if (amount != 0) i.addTransientModifier(new AttributeModifier(id, amount, op));
    }

    /** For the test film: his body as his data says it is now. */
    public static void film(ServerPlayer p) {
        data(p).path = true;
        body(p, data(p));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, Net.look(p, data(p)));
        p.setHealth(p.getMaxHealth());
    }

    /** What the energy does to the body it runs through. */
    static void body(ServerPlayer p, Sorcerer s) {
        boolean heaven = Heaven.has(p);
        double legs = heaven ? 1.15 : s.form > 0 ? 1 : s.flow == Sorcerer.LEGS ? 1 : s.flow == Sorcerer.FULL ? 0.6 : 0;
        set(p, Attributes.MOVEMENT_SPEED, "legs", legs * (0.30 + 0.004 * s.output), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p, Attributes.JUMP_STRENGTH, "jump", legs * 0.22, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.SAFE_FALL_DISTANCE, "fall", heaven ? 60 : legs * 12, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.MAX_HEALTH, "level", Math.floor(s.level * 0.3) + 4 * s.rank + (heaven ? 10 : 0), AttributeModifier.Operation.ADD_VALUE);
    }

    // ---------------------------------------------------------------- being hit
    @SubscribeEvent
    public void onDamage(LivingIncomingDamageEvent e) {
        LivingEntity t = e.getEntity();
        if (e.getSource().getDirectEntity() instanceof LivingEntity a && HELD.containsKey(a)) {        // frozen things cannot hit back
            e.setCanceled(true);
            return;
        }
        if (e.getSource().getEntity() instanceof LivingEntity a && a != t && !(a instanceof ServerPlayer w && Tech.busy(w))) Plants.used(a);
        if (t instanceof Curse && !cursed && !e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) e.setAmount(e.getAmount() * 0.25F);
        if (!(t instanceof ServerPlayer p) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Sorcerer s = data(p);
        if (!s.chosen) {                                                                             // he is still reading
            e.setCanceled(true);
            return;
        }
        State st = state(p);
        if (st.stepLeft > 1 && e.getSource().getEntity() != null) {
            e.setCanceled(true);
            return;
        }
        if (Gamble.covered(p, Tech.state(p), e.getSource().getSourcePosition())) {
            e.setCanceled(true);
            return;
        }
        if (Limitless.stops(p, e.getSource(), e.getAmount())) {
            e.setCanceled(true);
            return;
        }
        float open = Tech.hurt(p, e.getAmount()) * Idle.feels(p, e.getSource()) * Plants.feels(p, e.getSource());
        float k = open * switch (s.flow) { case Sorcerer.GUARD -> 0.55F - 0.004F * s.output; case Sorcerer.FULL -> 0.78F - 0.002F * s.output; case Sorcerer.FISTS, Sorcerer.LEGS -> 1.12F; default -> Heaven.has(p) ? 0.68F - 0.002F * s.output : 1; };
        if (e.getSource().is(DamageTypeTags.IS_FALL)) k = s.flow == Sorcerer.FISTS ? open : k;
        if (st.blocking && e.getSource().getSourcePosition() instanceof Vec3 from && from.subtract(p.position()).multiply(1, 0, 1).normalize().dot(p.getLookAngle()) > 0.1) {
            boolean parry = st.blockAge <= 5;
            k *= parry ? 0 : s.flow == Sorcerer.GUARD ? 0.3F : 0.45F;
            snd(p.serverLevel(), p.position(), parry ? "parry" : "block", 1, 1);
            Vec3 at = p.position().add(p.getLookAngle().scale(0.9)).add(0, 1.3, 0);
            Net.cue(p.serverLevel(), Net.SPARK, 0, at, parry ? 1.7 : 0.9, 0, 0, 0, s.flow == 0 ? 0xFFFFFF : s.color);
            if (parry && e.getSource().getEntity() instanceof LivingEntity a) hold(a, 24, p.getLookAngle().multiply(0.5, 0, 0.5).add(0, 0.15, 0));
        }
        if (s.flow == Sorcerer.GUARD || s.flow == Sorcerer.FULL) s.energy = Math.max(0, s.energy - e.getAmount() * 0.8F * s.waste());
        s.dirty = true;
        if (k <= 0) e.setCanceled(true);
        else e.setAmount(e.getAmount() * k);
    }

    @SubscribeEvent
    public void onTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e) { if (e.getNewAboutToBeSetTarget() != null && Plants.calmed(e.getEntity())) e.setCanceled(true); }

    @SubscribeEvent
    public void onHeal(net.neoforged.neoforge.event.entity.living.LivingHealEvent e) { if (Heaven.wounded(e.getEntity())) e.setCanceled(true); }

    @SubscribeEvent
    public void onDeath(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer q) {
            Shadows.died(q, e.getEntity());
            Vow.died(q, e.getEntity());
        }
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !(e.getEntity() instanceof Enemy)) return;
        LivingEntity t = e.getEntity();
        Idle.took(p, t);
        Manipulation.died(p, t);
        Path.exorcised(p, t);
        Sorcerer s = data(p);
        if (!s.gain((int) Math.ceil(t.getMaxHealth() * (t instanceof Curse ? 1.4 : 0.5)))) return;
        body(p, s);
        snd(p.serverLevel(), p.position(), "level", 0.8, 1);
        p.displayClientMessage(Component.translatable("cursedflow.level", s.level, Component.translatable("cursedflow.grade." + s.grade())), true);
        Path.trial(p);
        if (s.rank < 4 && s.level == Path.CAP[s.rank]) p.displayClientMessage(Component.translatable("cursedflow.capped", Component.translatable("cursedflow.grade." + (s.grade() - 1))).withColor(0xFFE08A), false);
    }

    // ---------------------------------------------------------------- coming and going
    static void welcome(ServerPlayer p) {
        Sorcerer s = data(p);
        if (s.color == 0) s.color = Sorcerer.randomColor(p.getRandom());                              // once, for life
        s.path = true;                                                                              // what his technique is, he says himself, once
        s.flow = 0;
        s.dirty = true;
        Tech.refresh(p);
        body(p, s);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, Net.look(p, s));
    }

    @SubscribeEvent
    public void onJoin(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) welcome(p); }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        STATES.remove(p.getUUID());
        welcome(p);
        p.setHealth(p.getMaxHealth());
    }

    @SubscribeEvent
    public void onWorld(PlayerEvent.PlayerChangedDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) welcome(p); }

    @SubscribeEvent
    public void onSeen(PlayerEvent.StartTracking e) { if (e.getEntity() instanceof ServerPlayer p && e.getTarget() instanceof ServerPlayer q) PacketDistributor.sendToPlayer(p, Net.look(q, data(q))); }

    @SubscribeEvent
    public void onLeave(PlayerEvent.PlayerLoggedOutEvent e) {
        STATES.remove(e.getEntity().getUUID());
        if (e.getEntity() instanceof ServerPlayer p) Tech.leave(p);
    }

    @SubscribeEvent
    public void onStop(ServerStoppedEvent e) {
        STATES.clear();
        TASKS.clear();
        HELD.clear();
        Tech.clear();
    }
}
