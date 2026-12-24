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

    static boolean low() { return QUALITY.get() == Quality.LOW; }
    static boolean high() { return QUALITY.get() == Quality.HIGH; }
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
