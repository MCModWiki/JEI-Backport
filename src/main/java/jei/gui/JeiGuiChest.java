package jei.gui;

import jei.ItemListOverlay;
import jei.JeiLog;
import net.minecraft.src.GuiChest;
import net.minecraft.src.IInventory;

/**
 * GuiChest with the JEI overlay. upperInv/lowerInv are the original screen's
 * two private IInventory fields in declaration order (player inventory,
 * chest inventory) — verified against the vanilla constructor bytecode,
 * which assigns param1 -> first field, param2 -> second. Passing the real
 * chest inventory keeps the super ctor's ySize computation correct for
 * single vs. double chests. b1.0 chests have no open-count/lid state, so the
 * temporary container the super ctor creates is discarded without side
 * effects.
 */
public class JeiGuiChest extends GuiChest {

    public JeiGuiChest(IInventory playerInv, IInventory chestInv) {
        super(playerInv, chestInv);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTick) {
        super.drawScreen(mouseX, mouseY, partialTick);
        try {
            ItemListOverlay.INSTANCE.draw(this, this.a, this.h, mouseX, mouseY);
        } catch (Throwable t) {
            JeiLog.err("JeiGuiChest.drawScreen", t);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        try {
            if (ItemListOverlay.INSTANCE.mouseClicked(this, this.a, this.h, mouseX, mouseY, button)) return;
        } catch (Throwable t) {
            JeiLog.err("JeiGuiChest.mouseClicked", t);
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void keyTyped(char c, int key) {
        try {
            if (ItemListOverlay.INSTANCE.keyTyped(this, this.a, this.h, c, key)) return;
        } catch (Throwable t) {
            JeiLog.err("JeiGuiChest.keyTyped", t);
        }
        super.keyTyped(c, key);
    }
}
