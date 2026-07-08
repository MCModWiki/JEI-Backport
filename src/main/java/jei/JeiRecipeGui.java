package jei;

import net.minecraft.client.Minecraft;
import net.minecraft.src.GuiScreen;
import net.minecraft.src.ItemStack;

import java.util.List;

/**
 * Displays one recipe at a time with paging, JEI-style. Layout (all relative
 * to a centered 176x110 panel): 3x3 ingredient grid on the left, "->" and
 * the output slot on the right; furnace recipes show input over flame text
 * with the same output slot. Hovered ingredients chain: R / left-click =
 * recipes for it, U / right-click = uses of it. Esc (or the inventory key)
 * returns to the container screen this was opened from — which is still
 * open underneath, because open()/close() assign mc.currentScreen directly
 * instead of going through displayGuiScreen's close path.
 */
public class JeiRecipeGui extends GuiScreen {

    private static final int PANEL_W = 176;
    private static final int PANEL_H = 110;

    private final GuiScreen parent;
    private final List<JeiRecipe> recipes;
    private final String title;
    private int page = 0;

    private JeiRecipeGui(GuiScreen parent, List<JeiRecipe> recipes, String title) {
        this.parent = parent;
        this.recipes = recipes;
        this.title = title;
    }

    public static void open(GuiScreen parent, List<JeiRecipe> recipes, String title) {
        if (recipes == null || recipes.isEmpty()) return;
        Minecraft mc = McRef.get();
        JeiRecipeGui gui = new JeiRecipeGui(parent, recipes, title);
        mc.currentScreen = gui;
        gui.setWorldAndResolution(mc, parent.width, parent.height);
    }

    private void back() {
        Minecraft mc = McRef.get();
        mc.currentScreen = parent;
        parent.setWorldAndResolution(mc, width, height);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false; // the container underneath is still open; don't pause
    }

    // ---- geometry ------------------------------------------------------

    private int panelLeft() { return (width - PANEL_W) / 2; }
    private int panelTop() { return (height - PANEL_H) / 2; }
    /** x,y of grid cell i (0..8), 18px cells. */
    private int cellX(int i) { return panelLeft() + 12 + (i % 3) * 18; }
    private int cellY(int i) { return panelTop() + 30 + (i / 3) * 18; }
    private int outX() { return panelLeft() + 130; }
    private int outY() { return panelTop() + 48; }

    // ---- rendering -----------------------------------------------------

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTick) {
        try {
            drawDefaultBackground();
            JeiItemRender.fill(panelLeft(), panelTop(), panelLeft() + PANEL_W, panelTop() + PANEL_H, 0xFFC6C6C6);
            JeiRecipe recipe = recipes.get(page);

            fontRenderer.drawString(title, panelLeft() + 8, panelTop() + 8, 0x404040);
            String pageLabel = (page + 1) + "/" + recipes.size();
            fontRenderer.drawString("<", panelLeft() + 8, panelTop() + PANEL_H - 14, 0x404040);
            fontRenderer.drawString(pageLabel,
                    panelLeft() + (PANEL_W - fontRenderer.getStringWidth(pageLabel)) / 2,
                    panelTop() + PANEL_H - 14, 0x404040);
            fontRenderer.drawString(">", panelLeft() + PANEL_W - 12, panelTop() + PANEL_H - 14, 0x404040);

            if (recipe.furnace) {
                drawSlotBg(cellX(0), cellY(0));
                JeiItemRender.drawItem(recipe.grid[0], cellX(0), cellY(0));
                fontRenderer.drawString("(fire)", cellX(3), cellY(3) + 4, 0xB04020);
            } else {
                for (int i = 0; i < 9; i++) {
                    drawSlotBg(cellX(i), cellY(i));
                    if (recipe.grid[i] != null) JeiItemRender.drawItem(recipe.grid[i], cellX(i), cellY(i));
                }
            }
            fontRenderer.drawString("->", panelLeft() + 104, outY() + 4, 0x404040);
            drawSlotBg(outX(), outY());
            JeiItemRender.drawItem(recipe.output, outX(), outY());

            ItemStack hovered = hoveredStack(mouseX, mouseY);
            if (hovered != null) {
                JeiItemRender.drawTooltip(ItemRegistry.displayName(hovered), mouseX, mouseY, width);
            }
        } catch (Throwable t) {
            JeiLog.err("JeiRecipeGui.drawScreen", t);
        }
    }

    private void drawSlotBg(int x, int y) {
        JeiItemRender.fill(x - 1, y - 1, x + 17, y + 17, 0xFF373737);
        JeiItemRender.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
    }

    // ---- hover + chaining ------------------------------------------------

    private ItemStack hoveredStack(int mx, int my) {
        JeiRecipe recipe = recipes.get(page);
        int cells = recipe.furnace ? 1 : 9;
        for (int i = 0; i < cells; i++) {
            if (recipe.grid[i] == null) continue;
            if (mx >= cellX(i) && mx < cellX(i) + 16 && my >= cellY(i) && my < cellY(i) + 16) {
                return recipe.grid[i];
            }
        }
        if (mx >= outX() && mx < outX() + 16 && my >= outY() && my < outY() + 16) {
            return recipe.output;
        }
        return null;
    }

    private void chain(ItemStack target, boolean uses) {
        List<JeiRecipe> next = uses
                ? RecipeRegistry.usesOf(target.itemID)
                : RecipeRegistry.recipesFor(target.itemID);
        if (next.isEmpty()) {
            McRef.get().ingameGUI.addChatMessage("[JEI] No " + (uses ? "uses" : "recipes")
                    + " for " + ItemRegistry.displayName(target));
            return;
        }
        String what = (uses ? "Uses: " : "Recipes: ") + ItemRegistry.displayName(target);
        open(parent, next, what); // same parent: Esc still returns to the container
    }

    // ---- input -----------------------------------------------------------

    @Override
    protected void mouseClicked(int mx, int my, int button) {
        try {
            int bottomY = panelTop() + PANEL_H - 16;
            if (my >= bottomY && my < bottomY + 14) {
                if (mx < panelLeft() + PANEL_W / 2) page--; else page++;
                int max = recipes.size();
                if (page < 0) page = max - 1;
                if (page >= max) page = 0;
                return;
            }
            ItemStack hovered = hoveredStack(mx, my);
            if (hovered != null) {
                chain(hovered, button == 1);
            }
        } catch (Throwable t) {
            JeiLog.err("JeiRecipeGui.mouseClicked", t);
        }
    }

    @Override
    protected void keyTyped(char c, int key) {
        try {
            if (key == 1 || key == mc.gameSettings.keyBindInventory.keyCode) {
                back();
                return;
            }
            JeiConfig cfg = JeiConfig.get();
            ItemStack hovered = hoveredAtMouse();
            if (hovered != null) {
                if (key == cfg.keyRecipes) { chain(hovered, false); return; }
                if (key == cfg.keyUses) { chain(hovered, true); return; }
            }
        } catch (Throwable t) {
            JeiLog.err("JeiRecipeGui.keyTyped", t);
        }
    }

    /** Current mouse position in GUI coords (keyTyped gets no coordinates). */
    private ItemStack hoveredAtMouse() {
        int mx = org.lwjgl.input.Mouse.getX() * width / McRef.get().displayWidth;
        int my = height - org.lwjgl.input.Mouse.getY() * height / McRef.get().displayHeight - 1;
        return hoveredStack(mx, my);
    }
}
