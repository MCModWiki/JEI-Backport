package jei.gui;

import jei.ItemListOverlay;
import jei.JeiLog;
import net.minecraft.src.EntityPlayer;
import net.minecraft.src.GuiInventory;

/** GuiInventory with the JEI overlay. See ScreenSwapper for how it's installed. */
public class JeiGuiInventory extends GuiInventory {

    public JeiGuiInventory(EntityPlayer player) {
        super(player);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTick) {
        super.drawScreen(mouseX, mouseY, partialTick);
        try {
            ItemListOverlay.INSTANCE.draw(this, this.a, this.h, mouseX, mouseY);
        } catch (Throwable t) {
            JeiLog.err("JeiGuiInventory.drawScreen", t);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        try {
            if (ItemListOverlay.INSTANCE.mouseClicked(this, this.a, this.h, mouseX, mouseY, button)) return;
        } catch (Throwable t) {
            JeiLog.err("JeiGuiInventory.mouseClicked", t);
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void keyTyped(char c, int key) {
        try {
            if (ItemListOverlay.INSTANCE.keyTyped(this, this.a, this.h, c, key)) return;
        } catch (Throwable t) {
            JeiLog.err("JeiGuiInventory.keyTyped", t);
        }
        super.keyTyped(c, key);
    }
}
