package jei;

import jei.gui.*;
import net.minecraft.client.Minecraft;
import net.minecraft.src.GuiChest;
import net.minecraft.src.GuiContainer;
import net.minecraft.src.GuiCrafting;
import net.minecraft.src.GuiFurnace;
import net.minecraft.src.GuiInventory;
import net.minecraft.src.GuiScreen;
import net.minecraft.src.IInventory;
import net.minecraft.src.TileEntityFurnace;

/**
 * Replaces vanilla container screens with JEI-enhanced subclasses, once, the
 * frame they appear. The swap assigns {@code mc.currentScreen} directly
 * instead of calling {@code displayGuiScreen}: displayGuiScreen would fire
 * the old screen's close path (GuiContainer.h() -> container close -> drops
 * the crafting matrix and resets EntityPlayer.field_20068_h), and the whole
 * point is to keep the live container open underneath our replacement.
 *
 * <p>Exact class matches only: our subclasses are instances of the vanilla
 * classes and must not be re-wrapped.
 */
public final class ScreenSwapper {
    private ScreenSwapper() {}

    public static void tick(Minecraft mc) {
        GuiScreen current = mc.currentScreen;
        if (current == null || mc.thePlayer == null) return;
        GuiContainer replacement = null;
        if (current.getClass() == GuiInventory.class) {
            // GuiInventory(player) reuses player.field_20069_g (the live 2x2
            // container) rather than creating one, so no container sharing
            // fix-up is needed for this screen.
            replacement = new JeiGuiInventory(mc.thePlayer);
        } else if (current.getClass() == GuiCrafting.class) {
            replacement = new JeiGuiCrafting(mc);
        } else if (current.getClass() == GuiFurnace.class) {
            TileEntityFurnace furnace = (TileEntityFurnace) JeiReflect.get(
                    JeiReflect.fieldByType(GuiFurnace.class, TileEntityFurnace.class, 0), current);
            if (furnace != null) replacement = new JeiGuiFurnace(mc, furnace);
        } else if (current.getClass() == GuiChest.class) {
            IInventory upper = (IInventory) JeiReflect.get(
                    JeiReflect.fieldByType(GuiChest.class, IInventory.class, 0), current);
            IInventory lower = (IInventory) JeiReflect.get(
                    JeiReflect.fieldByType(GuiChest.class, IInventory.class, 1), current);
            if (upper != null && lower != null) replacement = new JeiGuiChest(upper, lower);
        }
        if (replacement == null) return;
        // Point our screen at the live open container so window id, slot
        // list, and any in-flight cursor/matrix state stay authoritative.
        // Exception: the inventory screen — GuiInventory's own constructor
        // already grabbed the persistent player container (field_20069_g),
        // and field_20068_h isn't guaranteed to point there for it.
        if (!(replacement instanceof JeiGuiInventory) && mc.thePlayer.field_20068_h != null) {
            replacement.i = mc.thePlayer.field_20068_h;
        }
        install(mc, current, replacement);
    }

    /** Direct-assignment swap, preserving the old screen's dimensions. */
    static void install(Minecraft mc, GuiScreen old, GuiScreen replacement) {
        mc.currentScreen = replacement;
        replacement.setWorldAndResolution(mc, old.width, old.height);
        JeiLog.info("swapped " + old.getClass().getName() + " -> " + replacement.getClass().getName());
    }
}
