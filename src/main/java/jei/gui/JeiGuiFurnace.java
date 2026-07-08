package jei.gui;

import jei.ItemListOverlay;
import jei.JeiLog;
import net.minecraft.client.Minecraft;
import net.minecraft.src.GuiFurnace;
import net.minecraft.src.TileEntityFurnace;

/**
 * GuiFurnace with the JEI overlay. Takes the real TileEntityFurnace (which
 * the super constructor stores privately for the burn/progress bars) —
 * ScreenSwapper extracts it from the original screen reflectively.
 */
public class JeiGuiFurnace extends GuiFurnace {

    public JeiGuiFurnace(Minecraft mc, TileEntityFurnace furnace) {
        super(mc.thePlayer.inventory, furnace);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTick) {
        super.drawScreen(mouseX, mouseY, partialTick);
        try {
            ItemListOverlay.INSTANCE.draw(this, this.a, this.h, mouseX, mouseY);
        } catch (Throwable t) {
            JeiLog.err("JeiGuiFurnace.drawScreen", t);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        try {
            if (ItemListOverlay.INSTANCE.mouseClicked(this, this.a, this.h, mouseX, mouseY, button)) return;
        } catch (Throwable t) {
            JeiLog.err("JeiGuiFurnace.mouseClicked", t);
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void keyTyped(char c, int key) {
        try {
            if (ItemListOverlay.INSTANCE.keyTyped(this, this.a, this.h, c, key)) return;
        } catch (Throwable t) {
            JeiLog.err("JeiGuiFurnace.keyTyped", t);
        }
        super.keyTyped(c, key);
    }
}
