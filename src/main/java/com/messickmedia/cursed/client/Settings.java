package com.messickmedia.cursed.client;

import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class Settings {
    private Settings() {}

    public enum Quality { LOW, MEDIUM, HIGH }

    public static final ModConfigSpec SPEC;
    static final ModConfigSpec.EnumValue<Quality> QUALITY;
    private static final ModConfigSpec.DoubleValue SHAKE;

    static {
        var b = new ModConfigSpec.Builder();
        QUALITY = b.comment("LOW: no full-screen effects. MEDIUM: only on impacts. HIGH: glow as well.").defineEnum("quality", Quality.HIGH);
        SHAKE = b.comment("How much the camera is thrown by hits, 0 to 1.").defineInRange("shake", 0.8, 0, 1);
        SPEC = b.build();
    }

    private static final boolean SHOULDER = ModList.get().isLoaded("shouldersurfing");
    /** How far below his choice it runs right now, because the machine cannot keep up. */
    private static int down;
    private static long last, held;
    private static double slow = 10;
    private static int drops;

    static boolean shoulder() { return SHOULDER; }

    private static int level() { return Math.max(0, QUALITY.get().ordinal() - down); }
    /** A chip that shares its memory with everything else starts one step lower; if it turns out to be fast, it goes up by itself. */
    static void look() {
        String card = com.mojang.blaze3d.platform.GlUtil.getRenderer();
        boolean weak = card != null && (card.contains("Intel") || card.contains("Radeon(TM) Graphics") || card.contains("Radeon Graphics") || card.contains("Vega 8"));
        if (weak && !FilmClient.ON) down = 1;
        System.out.println("Cursed Flow draws on " + card + ", quality " + QUALITY.get() + (weak ? ", one step down to begin with" : ""));
    }

    static boolean low() { return level() == 0; }
    static boolean high() { return level() == 2; }

    /** Called once a picture while something of ours is drawn. Steps down fast, comes back slowly, never above what he chose. */
    static void pace() {
        if (FilmClient.ON && !FilmClient.perf()) return;                         // the test machine has no graphics card at all
        long now = System.nanoTime();
        double ms = (now - last) / 1e6;
        last = now;
        if (ms > 250) return;                                                    // a pause, not a picture
        slow += (ms - slow) * 0.06;
        if (now - held < 1_500_000_000L) return;
        if (slow > 24 && down < 2) {
            down++;
            drops++;
            held = now;
        } else if (slow < 18.5 && down > 0 && now - held > 10_000_000_000L * Math.min(12, drops)) {
            down--;
            held = now;
        }
    }
    static double shake() { return SHAKE.get(); }

    private static java.lang.reflect.Method inUse;
    private static Object iris;
    private static boolean looked;

    /** A shader pack owns the picture: leave the full-screen work to it. */
    static boolean pack() {
        if (!looked) {
            looked = true;
            if (ModList.get().isLoaded("iris") || ModList.get().isLoaded("oculus")) try {
                Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                iris = c.getMethod("getInstance").invoke(null);
                inUse = c.getMethod("isShaderPackInUse");
            } catch (ReflectiveOperationException e) {
                inUse = null;
            }
        }
        try {
            return inUse != null && (Boolean) inUse.invoke(iris);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }
}
