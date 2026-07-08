package jei;

import net.minecraft.src.ItemStack;

/** One displayable recipe, normalized to a 3x3 grid (crafting) or grid[0] = input (furnace). */
public final class JeiRecipe {
    /** Row-major 3x3; null cells empty. Furnace recipes use only grid[0]. */
    public final ItemStack[] grid;
    public final ItemStack output;
    public final boolean furnace;

    public JeiRecipe(ItemStack[] grid, ItemStack output, boolean furnace) {
        this.grid = grid;
        this.output = output;
        this.furnace = furnace;
    }
}
