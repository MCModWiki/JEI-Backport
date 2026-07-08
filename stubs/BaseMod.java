/**
 * Compile-only stub for Risugami's ModLoader b1.0_01 {@code BaseMod}. Lives
 * in the default package because that is where ModLoader installs the real
 * class inside minecraft.jar; a mod entry class in this module must also
 * live in the default package for {@code extends BaseMod} to resolve to the
 * runtime class.
 *
 * <p>This stub was transcribed from {@code javap -p} of the real b1.0_01
 * {@code BaseMod.class} (downloaded from MCArchive, see task-4-report.md).
 * That build's BaseMod is very different from later ModLoader releases: it
 * has no {@code Version()}/name accessor, no {@code KeyboardEvent}, and no
 * {@code OnTickInGame}. Mods are discovered purely by class name convention
 * (ModLoader scans the jar for {@code mod_*.class}, checks the superclass is
 * {@code BaseMod}, and instantiates it via {@code Class.newInstance()}, so
 * the real entry class needs a public no-arg constructor and a name starting
 * with {@code mod_}) rather than by overriding an identification method.
 *
 * <p>The closest thing to a per-tick hook is {@code OSDHook(Minecraft,
 * boolean)}: ModLoader's patched game loop calls {@code
 * ModLoader.RunOSDHooks(Minecraft)} once per frame, which in turn invokes
 * this two-argument overload on every loaded mod with the boolean set to
 * whether a GUI screen is currently open ({@code mc.currentScreen != null}).
 * Confirmed by disassembling {@code ModLoader.RunOSDHooks}: it always calls
 * the two-argument overload, never the single-argument one, so the
 * single-argument overload is omitted here as unnecessary for this mod.
 * There is no keyboard-event hook or key-registration API in this build at
 * all; a mod needing key input must poll LWJGL's {@code Keyboard} class
 * itself from inside {@code OSDHook}.
 *
 * <p>{@code net.minecraft.client.Minecraft} is not obfuscated in b1.0_01
 * (identity mapping in conf/client.srg), so no deobf translation is needed
 * for this parameter type. Excluded from the shipped jar by build.gradle.
 */
public abstract class BaseMod {

    public void OSDHook(net.minecraft.client.Minecraft mc, boolean guiOpen) {}
}
