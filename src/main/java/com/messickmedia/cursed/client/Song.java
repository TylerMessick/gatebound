package com.messickmedia.cursed.client;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

import com.messickmedia.cursed.CursedFlow;
import com.messickmedia.cursed.Net;

/** The song that plays for as long as the jackpot lasts, out of nowhere, from him. It listens to the jukebox slider. */
final class Song extends AbstractTickableSoundInstance {
    private static final Map<Integer, Song> ON = new HashMap<>();
    private final int id;
    private int gone;

    private Song(Player p) {
        super(CursedFlow.sound("song"), SoundSource.RECORDS, RandomSource.create());
        id = p.getId();
        looping = true;
        delay = 0;
        volume = 0.55F;
        follow(p);
    }

    private void follow(Player p) {
        x = p.getX();
        y = p.getY() + 1;
        z = p.getZ();
    }

    private static boolean on(int id) { return Fx.LOOKS.get(id) instanceof Net.Look l && l.jackpot(); }

    @Override
    public void tick() {
        var e = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(id);
        if (e instanceof Player p && on(id) && p.isAlive()) follow(p);
        else if (++gone > 20) {
            ON.remove(id);
            stop();
        } else volume = 0.55F * (1 - gone / 20F);
    }

    static void look() {
        for (var p : Minecraft.getInstance().level.players()) if (!ON.containsKey(p.getId()) && on(p.getId())) {
            Song s = new Song(p);
            ON.put(p.getId(), s);
            Minecraft.getInstance().getSoundManager().play(s);
        }
    }

    static void clear() { ON.clear(); }
}
