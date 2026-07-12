package jei;

import net.minecraft.client.Minecraft;
import net.minecraft.src.CraftingInventoryCB;
import net.minecraft.src.GuiContainer;
import net.minecraft.src.ItemStack;
import net.minecraft.src.Slot;

import java.util.List;

/**
 * The shared JEI overlay: item grid right of the container window, paging
 * header above it, search box below it (Task 6), bookmark strip on the left
 * (Task 12). One session-scoped instance; every Jei* container screen
 * delegates draw/mouse/key events here and passes its protected xSize/ySize
 * (GuiContainer.a / GuiContainer.h) since those fields are inaccessible from
 * this package.
 *
 * <p>Layout, all in scaled GUI pixels: the container window is centered,
 * so its right edge is (width + xSize) / 2. Grid cells are 18x18 (16px icon
 * + 2px gap), matching vanilla slot rhythm.
 */
public final class ItemListOverlay {

    public static final ItemListOverlay INSTANCE = new ItemListOverlay();

    private static final int CELL = 18;
    private static final int MARGIN = 4;
    private static final int HEADER_H = 16;
    private static final int SEARCH_H = 16;

    public boolean visible = true;
    public String search = "";
    public boolean searchFocused = false;
    public int page = 0;

    private ItemListOverlay() {}

    // ---- geometry ----------------------------------------------------

    private int gridLeft(GuiContainer screen, int xSize) {
        return (screen.width + xSize) / 2 + MARGIN;
    }

    private int gridTop() {
        return MARGIN + HEADER_H;
    }

    private int cols(GuiContainer screen, int xSize) {
        return Math.max(1, (screen.width - MARGIN - gridLeft(screen, xSize)) / CELL);
    }

    private int rows(GuiContainer screen) {
        return Math.max(1, (screen.height - gridTop() - SEARCH_H - 2 * MARGIN) / CELL);
    }

    private int perPage(GuiContainer screen, int xSize) {
        return cols(screen, xSize) * rows(screen);
    }

    /** Whole right-hand overlay region; clicks here never reach vanilla. */
    private boolean inOverlayRegion(GuiContainer screen, int xSize, int mx, int my) {
        return mx >= (screen.width + xSize) / 2;
    }

    private int bookmarkCols(GuiContainer screen, int xSize) {
        int stripWidth = (screen.width - xSize) / 2 - 2 * MARGIN;
        return Math.max(0, stripWidth / CELL);
    }

    // ---- draw --------------------------------------------------------

    public void draw(GuiContainer screen, int xSize, int ySize, int mouseX, int mouseY) {
        if (!visible) return;
        // Vanilla GuiContainer.drawScreen exits with standard item lighting
        // still enabled; under lighting the per-pass glColor of
        // drawStringWithShadow is ignored, so the header text and its shadow
        // render the same color. Drop to flat state before any overlay text.
        org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_LIGHTING);
        org.lwjgl.opengl.GL11.glColor4f(1F, 1F, 1F, 1F);
        List<ItemStack> items = ItemRegistry.filtered(search);
        int per = perPage(screen, xSize);
        int pages = Math.max(1, (items.size() + per - 1) / per);
        if (page >= pages) page = pages - 1;
        if (page < 0) page = 0;

        int left = gridLeft(screen, xSize);
        int top = gridTop();
        int nCols = cols(screen, xSize);

        // Header: "< 3/7 >"
        String label = (page + 1) + "/" + pages;
        int centerX = left + (nCols * CELL) / 2;
        net.minecraft.client.Minecraft mc = McRef.get();
        mc.fontRenderer.drawStringWithShadow("<", left, MARGIN + 4, 0xFFFFFF);
        mc.fontRenderer.drawStringWithShadow(label,
                centerX - mc.fontRenderer.getStringWidth(label) / 2, MARGIN + 4, 0xFFFFFF);
        mc.fontRenderer.drawStringWithShadow(">", left + nCols * CELL - 6, MARGIN + 4, 0xFFFFFF);

        // Grid
        int start = page * per;
        for (int i = 0; i < per && start + i < items.size(); i++) {
            int x = left + (i % nCols) * CELL;
            int y = top + (i / nCols) * CELL;
            JeiItemRender.drawItem(items.get(start + i), x + 1, y + 1);
        }

        drawBookmarks(screen, xSize);

        drawSearchBox(screen, xSize);
        drawConfigButton(screen, xSize);

        // Tooltip last, on top of everything. Only for the overlay's own
        // items (grid + bookmark strip): vanilla GuiContainer already draws
        // a tooltip for hovered container slots, and hoveredItem() includes
        // those (it must, for R/U key resolution) — using it here doubled
        // the tooltip over inventory slots.
        ItemStack hovered = gridItemAt(screen, xSize, mouseX, mouseY);
        if (hovered == null) hovered = bookmarkItemAt(screen, xSize, mouseX, mouseY);
        if (hovered != null) {
            JeiItemRender.drawTooltip(ItemRegistry.displayName(hovered), mouseX, mouseY, screen.width);
        } else if (overConfigButton(screen, xSize, mouseX, mouseY)) {
            JeiItemRender.drawTooltip("Cheat mode: " + (JeiConfig.get().cheatMode ? "ON" : "OFF")
                    + " (click to toggle)", mouseX, mouseY, screen.width);
        } else {
            // Vanilla drew the hovered slot's tooltip during super.drawScreen,
            // i.e. underneath the grid items just painted. Re-draw an
            // identical tooltip (vanilla's +12/-12 offset and style, same
            // cursor-must-be-empty rule) so it shows on top of the overlay.
            ItemStack slotStack = slotItemAt(screen, xSize, ySize, mouseX, mouseY);
            if (slotStack != null
                    && McRef.get().thePlayer.inventory.func_20075_i() == null) {
                JeiItemRender.drawTooltipAt(ItemRegistry.displayName(slotStack),
                        mouseX + 12, mouseY - 12);
            }
        }
    }

    private void drawBookmarks(GuiContainer screen, int xSize) {
        int nCols = bookmarkCols(screen, xSize);
        if (nCols == 0) return;
        List<ItemStack> marks = Bookmarks.stacks();
        for (int i = 0; i < marks.size(); i++) {
            int x = MARGIN + (i % nCols) * CELL;
            int y = MARGIN + (i / nCols) * CELL;
            if (y + CELL > screen.height - MARGIN) break;
            JeiItemRender.drawItem(marks.get(i), x + 1, y + 1);
        }
    }

    /** Search-box width in pixels; leaves room for the config button at the right. */
    private int searchBoxWidth(GuiContainer screen, int xSize) {
        return cols(screen, xSize) * CELL - 20;
    }

    private int configBtnX(GuiContainer screen, int xSize) {
        return gridLeft(screen, xSize) + cols(screen, xSize) * CELL - 16;
    }

    private int configBtnY(GuiContainer screen) {
        return screen.height - MARGIN - SEARCH_H - 1;
    }

    private boolean overConfigButton(GuiContainer screen, int xSize, int mx, int my) {
        int x = configBtnX(screen, xSize);
        int y = configBtnY(screen);
        return mx >= x - 1 && mx < x + 17 && my >= y - 1 && my < y + 17;
    }

    /**
     * JEI 26.2's config button, ported: wrench icon on a slot-style button,
     * red wrench variant while cheat mode is on. Clicking toggles cheat mode.
     */
    private void drawConfigButton(GuiContainer screen, int xSize) {
        int x = configBtnX(screen, xSize);
        int y = configBtnY(screen);
        JeiItemRender.fill(x - 1, y - 1, x + 17, y + 17, 0xFF373737);
        JeiItemRender.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
        JeiItemRender.drawTexture(JeiConfig.get().cheatMode
                ? "/gui/jei_config_button_cheat.png"
                : "/gui/jei_config_button.png", x, y, 16, 16);
    }

    void drawSearchBox(GuiContainer screen, int xSize) {
        int left = gridLeft(screen, xSize);
        int wPx = searchBoxWidth(screen, xSize);
        int y = screen.height - MARGIN - SEARCH_H;
        int border = searchFocused ? 0xFFFFFFFF : 0xFF808080;
        JeiItemRender.fill(left - 1, y - 1, left + wPx + 1, y + SEARCH_H - 1, border);
        JeiItemRender.fill(left, y, left + wPx, y + SEARCH_H - 2, 0xFF000000);
        String shown = search;
        // Blinking caret while focused (500ms period; updateScreen ticks are
        // unavailable to the overlay, wall clock is fine here).
        if (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0) shown = shown + "_";
        if (shown.isEmpty() && !searchFocused) shown = "Search...";
        McRef.get().fontRenderer.drawStringWithShadow(shown, left + 4, y + 4,
                search.isEmpty() && !searchFocused ? 0x808080 : 0xFFFFFF);
    }

    // ---- hit testing ---------------------------------------------------

    /** Grid item under the mouse, else null. */
    public ItemStack gridItemAt(GuiContainer screen, int xSize, int mx, int my) {
        if (!visible) return null;
        int left = gridLeft(screen, xSize);
        int top = gridTop();
        int nCols = cols(screen, xSize);
        int nRows = rows(screen);
        if (mx < left || my < top) return null;
        int col = (mx - left) / CELL;
        int row = (my - top) / CELL;
        if (col >= nCols || row >= nRows) return null;
        List<ItemStack> items = ItemRegistry.filtered(search);
        int idx = page * perPage(screen, xSize) + row * nCols + col;
        return idx >= 0 && idx < items.size() ? items.get(idx) : null;
    }

    /** Container-slot stack under the mouse (window-relative slot coords). */
    public ItemStack slotItemAt(GuiContainer screen, int xSize, int ySize, int mx, int my) {
        CraftingInventoryCB container = screen.i;
        if (container == null) return null;
        int guiLeft = (screen.width - xSize) / 2;
        int guiTop = (screen.height - ySize) / 2;
        List<?> slots = container.e;
        for (int s = 0; s < slots.size(); s++) {
            Slot slot = (Slot) slots.get(s);
            int x = guiLeft + slot.b;
            int y = guiTop + slot.c;
            if (mx >= x && mx < x + 16 && my >= y && my < y + 16) {
                return slot.b(); // stack in slot, may be null
            }
        }
        return null;
    }

    /** Bookmark-strip item under the mouse, else null. */
    public ItemStack bookmarkItemAt(GuiContainer screen, int xSize, int mx, int my) {
        if (!visible) return null;
        int nCols = bookmarkCols(screen, xSize);
        if (nCols == 0 || mx < MARGIN || my < MARGIN) return null;
        int col = (mx - MARGIN) / CELL;
        int row = (my - MARGIN) / CELL;
        if (col >= nCols) return null;
        List<ItemStack> marks = Bookmarks.stacks();
        int idx = row * nCols + col;
        return idx < marks.size() ? marks.get(idx) : null;
    }

    public ItemStack hoveredItem(GuiContainer screen, int xSize, int ySize, int mx, int my) {
        ItemStack fromGrid = gridItemAt(screen, xSize, mx, my);
        if (fromGrid != null) return fromGrid;
        ItemStack fromMarks = bookmarkItemAt(screen, xSize, mx, my);
        if (fromMarks != null) return fromMarks;
        return slotItemAt(screen, xSize, ySize, mx, my);
    }

    // ---- input -------------------------------------------------------

    public boolean mouseClicked(GuiContainer screen, int xSize, int ySize, int mx, int my, int button) {
        if (!visible) return false;
        if (searchFocused && !inOverlayRegion(screen, xSize, mx, my)) searchFocused = false;

        ItemStack marked = bookmarkItemAt(screen, xSize, mx, my);
        if (marked != null) {
            handleGridClick(marked, button);
            return true;
        }
        // Consume clicks anywhere left of the container window too, so the
        // strip region can't trigger vanilla's held-item drop.
        if (mx < (screen.width - xSize) / 2) return true;

        if (!inOverlayRegion(screen, xSize, mx, my)) return false;

        // Page arrows (whole header row halves for easy clicking).
        int left = gridLeft(screen, xSize);
        int nCols = cols(screen, xSize);
        if (my >= MARGIN && my < MARGIN + HEADER_H - 2) {
            if (mx < left + (nCols * CELL) / 2) page--; else page++;
            if (page < 0) page = 0;
            return true;
        }

        if (overConfigButton(screen, xSize, mx, my)) {
            JeiConfig cfg = JeiConfig.get();
            cfg.toggleCheatMode();
            McRef.get().ingameGUI.addChatMessage("[JEI] cheat mode "
                    + (cfg.cheatMode ? "enabled" : "disabled"));
            searchFocused = false;
            return true;
        }

        if (clickSearchBox(screen, xSize, mx, my)) return true;

        ItemStack item = gridItemAt(screen, xSize, mx, my);
        if (item != null) {
            handleGridClick(item, button); // Tasks 10 (recipes) + 11 (cheat)
            return true;
        }
        // Consume every click over the overlay region: letting it fall
        // through would hit vanilla's "click outside the window" path, which
        // drops the held item.
        return true;
    }

    boolean clickSearchBox(GuiContainer screen, int xSize, int mx, int my) {
        int left = gridLeft(screen, xSize);
        int wPx = searchBoxWidth(screen, xSize);
        int y = screen.height - MARGIN - SEARCH_H;
        boolean hit = mx >= left - 1 && mx < left + wPx + 1 && my >= y - 1 && my < y + SEARCH_H;
        searchFocused = hit;
        return hit;
    }

    void handleGridClick(ItemStack item, int button) {
        if (button == 0 && JeiConfig.get().cheatMode) {
            giveItem(item);
            return;
        }
        showRecipes(item, button == 1);
    }

    private void giveItem(ItemStack item) {
        Minecraft mc = McRef.get();
        if (mc.thePlayer instanceof net.minecraft.src.EntityClientPlayerMP) {
            mc.ingameGUI.addChatMessage("[JEI] cheat mode: singleplayer only");
            return;
        }
        boolean fullStack = org.lwjgl.input.Keyboard.isKeyDown(42)
                || org.lwjgl.input.Keyboard.isKeyDown(54); // L/R shift
        int size = fullStack ? item.getMaxStackSize() : 1;
        ItemStack give = new ItemStack(item.itemID, size, item.itemDamage);
        if (!mc.thePlayer.inventory.addItemStackToInventory(give)) {
            mc.ingameGUI.addChatMessage("[JEI] inventory full");
        }
    }

    private void showRecipes(ItemStack item, boolean uses) {
        Minecraft mc = McRef.get();
        List<JeiRecipe> found = uses
                ? RecipeRegistry.usesOf(item.itemID)
                : RecipeRegistry.recipesFor(item.itemID);
        if (found.isEmpty()) {
            mc.ingameGUI.addChatMessage("[JEI] No " + (uses ? "uses" : "recipes")
                    + " for " + ItemRegistry.displayName(item));
            return;
        }
        JeiRecipeGui.open(mc.currentScreen, found,
                (uses ? "Uses: " : "Recipes: ") + ItemRegistry.displayName(item));
    }

    public boolean keyTyped(GuiContainer screen, int xSize, int ySize, char c, int key) {
        if (searchFocused) {
            return searchKey(c, key); // Task 6
        }
        JeiConfig cfg = JeiConfig.get();
        if (key == cfg.keyToggleOverlay) {
            visible = !visible;
            return true;
        }
        if (key == cfg.keyRecipes || key == cfg.keyUses) {
            ItemStack hovered = hoveredAt(screen, xSize, ySize);
            if (hovered != null) {
                showRecipes(hovered, key == cfg.keyUses);
                return true;
            }
        }
        if (key == cfg.keyBookmark) {
            ItemStack hovered = hoveredAt(screen, xSize, ySize);
            if (hovered != null) {
                Bookmarks.toggle(hovered);
                return true;
            }
        }
        return false;
    }

    private ItemStack hoveredAt(GuiContainer screen, int xSize, int ySize) {
        Minecraft mc = McRef.get();
        int mx = org.lwjgl.input.Mouse.getX() * screen.width / mc.displayWidth;
        int my = screen.height - org.lwjgl.input.Mouse.getY() * screen.height / mc.displayHeight - 1;
        return hoveredItem(screen, xSize, ySize, mx, my);
    }

    boolean searchKey(char c, int key) {
        if (key == 1) { // Esc: unfocus but stay on the screen
            searchFocused = false;
            return true;
        }
        if (key == 14) { // Backspace
            if (!search.isEmpty()) {
                search = search.substring(0, search.length() - 1);
                page = 0;
            }
            return true;
        }
        if (c >= 32 && c != 127) {
            search = search + c;
            page = 0;
            return true;
        }
        // Swallow everything else (movement keys etc.) while typing.
        return true;
    }
}
