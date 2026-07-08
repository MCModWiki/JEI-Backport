import net.minecraft.client.Minecraft;

/**
 * ModLoader b1.0_01 entry class. Must live in the default package with a
 * public no-arg constructor: ModLoader scans minecraft.jar for mod_*.class
 * extending BaseMod and instantiates it reflectively. This ModLoader
 * generation has no other lifecycle hooks — OSDHook(Minecraft, boolean) is
 * called once per rendered frame for every loaded mod, guiOpen being
 * mc.currentScreen != null.
 *
 * <p>Kept intentionally thin: packaged code cannot reference default-package
 * classes, so everything real lives under jei.* and this class only forwards.
 */
public class mod_JEI extends BaseMod {

    public mod_JEI() {
        jei.JeiLog.info("loaded");
    }

    @Override
    public void OSDHook(Minecraft mc, boolean guiOpen) {
        try {
            jei.McRef.set(mc);
            jei.ScreenSwapper.tick(mc);
        } catch (Throwable t) {
            jei.JeiLog.err("OSDHook", t);
        }
    }
}
