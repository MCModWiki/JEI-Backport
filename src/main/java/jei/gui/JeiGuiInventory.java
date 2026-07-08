package jei.gui;

import jei.JeiLog;
import net.minecraft.src.EntityPlayer;
import net.minecraft.src.GuiInventory;

/**
 * GuiInventory with the JEI overlay. Overrides the mapped GuiScreen method
 * names; the hierarchy-aware reobf renames them to the obfuscated names the
 * game's render loop dispatches to.
 */
public class JeiGuiInventory extends GuiInventory {

    public JeiGuiInventory(EntityPlayer player) {
        super(player);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTick) {
        super.drawScreen(mouseX, mouseY, partialTick);
        try {
            // Placeholder marker, replaced by ItemListOverlay in Task 5.
            fontRenderer.drawStringWithShadow("JEI", 4, 4, 0xFFFF00);
        } catch (Throwable t) {
            JeiLog.err("JeiGuiInventory.drawScreen", t);
        }
    }
}
