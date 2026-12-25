package com.messickmedia.cursed;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import com.messickmedia.cursed.Tech.State;

/** A closed domain: it opens, it holds, it is over, and it leaves him burnt out. What happens to those inside is up to the technique. */
public final class Realm {
    public static final int BURST = 30, HUSH = 226, FADE = 232, END = 256;
    public static final double RADIUS = 17;

    /** Every so many ticks, everybody inside is hit; there is no missing. */
    interface Beat { void on(Realm r, LivingEntity e, int n); }

    ServerPlayer caster;
    ServerLevel level;
    Vec3 centre;
    int t, color, every;
    String say;
    Runnable opened;
    Beat beat;
    final Set<LivingEntity> in = new HashSet<>();

    private static final Map<UUID, Realm> ALL = new HashMap<>();

    private Realm() {}

    public static boolean in(ServerPlayer p) { return ALL.containsKey(p.getUUID()); }
    static Realm of(ServerPlayer p) { return ALL.get(p.getUUID()); }
    /** It stands, and everything in it is his. */
    static boolean open(ServerPlayer p) { return of(p) instanceof Realm r && r.t > BURST && r.t < HUSH; }

    static void begin(ServerPlayer p, State st, int kind, int color, String pose, String say, int every, java.util.function.Consumer<Realm> opened, Beat beat) {
        Realm r = new Realm();
        r.caster = p;
        r.level = p.serverLevel();
        r.centre = Tech.ground(r.level, p.position());
        if (p.getY() - r.centre.y > 4) r.centre = p.position();
        r.color = color;
        r.say = say;
        r.every = every;
        r.beat = beat;
        r.opened = () -> opened.accept(r);
        ALL.put(p.getUUID(), r);
        st.busy = p.level().getGameTime() + BURST + 12;
        Net.cue(r.level, Net.DOMAIN, p.getId(), r.centre, p.getYRot(), RADIUS, 0, kind, color);
        Net.pose(p, pose);
        Fight.snd(r.level, r.centre, "still", 1.4, 1);
        for (LivingEntity t : Tech.foes(p, r.centre, RADIUS, RADIUS)) if (!Heaven.unseen(t)) Fight.freeze(t, BURST + 4);
    }

    private boolean tick() {
        ServerPlayer p = caster;
        t++;
        boolean gone = !p.isAlive() || p.hasDisconnected() || p.level() != level;
        if (gone || t >= END) {
            Tech.burn(p, 300);
            if (gone) Net.cue(level, Net.DOMAIN, p.getId(), centre, 0, 0, 0, -1, color);
            return false;
        }
        if (t < BURST) p.setDeltaMovement(0, Math.min(0, p.getDeltaMovement().y), 0);
        if (t == 10) Tech.say(p, say, color);
        if (t == BURST) {
            Net.cue(level, Net.SHAKE, 0, centre, 0.8, 0, 0, 0, 0);
            in.addAll(Tech.foes(p, centre, RADIUS, RADIUS));
            opened.run();
        }
        if (t == BURST + 1 || t == HUSH) Tech.refresh(p);
        if (t <= BURST || t >= HUSH) return true;
        Limitless.wall(level, centre, RADIUS, p, in);
        if ((t - BURST) % every == 0) for (LivingEntity e : List.copyOf(in)) if (e.isAlive() && !Heaven.unseen(e)) beat.on(this, e, (t - BURST) / every);
        return true;
    }

    static void tickAll() { ALL.values().removeIf(r -> !r.tick()); }

    static float hurt(ServerPlayer p) { return of(p) instanceof Realm r ? r.t < BURST + 14 ? 0 : 0.6F : 1; }

    static void leave(ServerPlayer p) {
        Realm r = ALL.remove(p.getUUID());
        if (r != null) Net.cue(r.level, Net.DOMAIN, p.getId(), r.centre, 0, 0, 0, -1, r.color);
    }

    static void clear() { ALL.clear(); }
}
