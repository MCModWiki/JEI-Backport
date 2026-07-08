package jei.gui;

import jei.ItemListOverlay;
import jei.JeiLog;
import net.minecraft.client.Minecraft;
import net.minecraft.src.GuiCrafting;

/**
 * GuiCrafting with the JEI overlay. The super constructor needs workbench
 * coordinates only to build a container we immediately discard (ScreenSwapper
 * re-points the public container field `i` at the live open container), so
 * (0,0,0) is fine: the temp container's distance check is never invoked.
 */
public class JeiGuiCrafting extends GuiCrafting {

    public JeiGuiCrafting(Minecraft mc) {
        super(mc.thePlayer.inventory, mc.theWorld, 0, 0, 0);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTick) {
        super.drawScreen(mouseX, mouseY, partialTick);
        try {
            ItemListOverlay.INSTANCE.draw(this, this.a, this.h, mouseX, mouseY);
        } catch (Throwable t) {
            JeiLog.err("JeiGuiCrafting.drawScreen", t);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        try {
            if (ItemListOverlay.INSTANCE.mouseClicked(this, this.a, this.h, mouseX, mouseY, button)) return;
        } catch (Throwable t) {
            JeiLog.err("JeiGuiCrafting.mouseClicked", t);
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void keyTyped(char c, int key) {
        try {
            if (ItemListOverlay.INSTANCE.keyTyped(this, this.a, this.h, c, key)) return;
        } catch (Throwable t) {
            JeiLog.err("JeiGuiCrafting.keyTyped", t);
        }
        super.keyTyped(c, key);
    }
}
