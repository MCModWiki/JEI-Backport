package jei;

import net.minecraft.client.Minecraft;
import net.minecraft.src.ItemStack;
import net.minecraft.src.RenderHelper;
import net.minecraft.src.RenderItem;
import org.lwjgl.opengl.GL11;

/**
 * GUI item-icon rendering with the same GL bracket vanilla GuiContainer uses
 * around its slot loop (rotated-lightmap standard item lighting +
 * GL_RESCALE_NORMAL + white color), so block icons shade identically to
 * vanilla slots. Text/rect helpers explicitly drop lighting+depth so they
 * draw flat and on top.
 */
public final class JeiItemRender {

    private static final RenderItem RENDER = new RenderItem();
    private static final int GL_RESCALE_NORMAL = 32826;

    private JeiItemRender() {}

    public static void drawItem(ItemStack stack, int x, int y) {
        if (stack == null) return;
        Minecraft mc = McRef.get();
        GL11.glPushMatrix();
        GL11.glRotatef(180F, 1F, 0F, 0F);
        RenderHelper.enableStandardItemLighting();
        GL11.glPopMatrix();
        GL11.glColor4f(1F, 1F, 1F, 1F);
        GL11.glEnable(GL_RESCALE_NORMAL);
        try {
            RENDER.renderItemIntoGUI(mc.fontRenderer, mc.renderEngine, stack, x, y);
            RENDER.renderItemOverlayIntoGUI(mc.fontRenderer, mc.renderEngine, stack, x, y);
        } finally {
            GL11.glDisable(GL_RESCALE_NORMAL);
            RenderHelper.disableStandardItemLighting();
            GL11.glDisable(GL11.GL_LIGHTING);
        }
    }

    /**
     * Full-texture quad from a classpath PNG (RenderEngine.getTexture loads
     * and caches it from the jar, e.g. "/gui/jei_config_button.png").
     */
    public static void drawTexture(String texturePath, int x, int y, int w, int h) {
        Minecraft mc = McRef.get();
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(1F, 1F, 1F, 1F);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, mc.renderEngine.getTexture(texturePath));
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0F, 1F); GL11.glVertex2f(x, y + h);
        GL11.glTexCoord2f(1F, 1F); GL11.glVertex2f(x + w, y + h);
        GL11.glTexCoord2f(1F, 0F); GL11.glVertex2f(x + w, y);
        GL11.glTexCoord2f(0F, 0F); GL11.glVertex2f(x, y);
        GL11.glEnd();
        GL11.glDisable(GL11.GL_BLEND);
    }

    /**
     * Pixel-identical replica of vanilla GuiContainer's slot tooltip (flat
     * 0xC0000000 box, white shadowed text, caller supplies vanilla's exact
     * mouse offset). Used to re-draw a slot tooltip on top of the overlay:
     * vanilla draws its own during super.drawScreen with lighting/depth off
     * and no z raise, so the overlay's grid items would otherwise paint over
     * it. Drawn at the same position it covers the original exactly.
     */
    public static void drawTooltipAt(String text, int x, int y) {
        if (text == null || text.isEmpty()) return;
        Minecraft mc = McRef.get();
        int w = mc.fontRenderer.getStringWidth(text);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        fill(x - 3, y - 3, x + w + 3, y + 11, 0xC0000000);
        mc.fontRenderer.drawStringWithShadow(text, x, y, -1);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
    }

    /** One-line tooltip near the cursor, clamped to the screen width. */
    public static void drawTooltip(String text, int mouseX, int mouseY, int screenWidth) {
        if (text == null || text.isEmpty()) return;
        Minecraft mc = McRef.get();
        int w = mc.fontRenderer.getStringWidth(text);
        int x = mouseX + 8;
        int y = mouseY - 8;
        if (x + w + 4 > screenWidth) x = screenWidth - w - 4;
        if (y < 3) y = mouseY + 12;
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        fill(x - 3, y - 3, x + w + 3, y + 9, 0xC0000000);
        mc.fontRenderer.drawStringWithShadow(text, x, y, 0xFFFFFF);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
    }

    /** Flat colored rectangle (ARGB), lighting/depth off. Gui.drawRect is protected. */
    public static void fill(int x0, int y0, int x1, int y1, int argb) {
        float a = (argb >>> 24 & 0xFF) / 255F;
        float r = (argb >>> 16 & 0xFF) / 255F;
        float g = (argb >>> 8 & 0xFF) / 255F;
        float b = (argb & 0xFF) / 255F;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glColor4f(r, g, b, a);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(x0, y1);
        GL11.glVertex2f(x1, y1);
        GL11.glVertex2f(x1, y0);
        GL11.glVertex2f(x0, y0);
        GL11.glEnd();
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1F, 1F, 1F, 1F);
    }
}
