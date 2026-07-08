package jei;

import net.minecraft.client.Minecraft;

/** Holds the Minecraft singleton pushed in from mod_JEI.OSDHook each frame. */
public final class McRef {
    private static Minecraft mc;

    private McRef() {}

    public static void set(Minecraft instance) {
        mc = instance;
    }

    public static Minecraft get() {
        return mc;
    }
}
