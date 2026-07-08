package jei;

import net.minecraft.src.Block;
import net.minecraft.src.CraftingManager;
import net.minecraft.src.CraftingRecipe;
import net.minecraft.src.Item;
import net.minecraft.src.ItemStack;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Harvests every recipe in the game, once, lazily.
 *
 * <p>Crafting: b1.0_01 has a single concrete CraftingRecipe type (all shaped)
 * in CraftingManager's private recipe list. Private fields are located by
 * type, not name (see JeiReflect): the only List on CraftingManager is the
 * recipe list; on CraftingRecipe the only int[] is the row-major ingredient
 * ids (<= 0 = empty), the only ItemStack is the output, and the first two
 * non-static non-final ints in declaration order are width then height
 * (verified against the constructor bytecode).
 *
 * <p>Furnace: no data-driven smelting exists — TileEntityFurnace hardcodes an
 * if/else chain; FURNACE mirrors it verbatim (same table the sibling project uses).
 */
public final class RecipeRegistry {

    private static Map<Integer, List<JeiRecipe>> byOutput;
    private static Map<Integer, List<JeiRecipe>> byInput;

    private RecipeRegistry() {}

    public static synchronized List<JeiRecipe> recipesFor(int itemId) {
        buildIfNeeded();
        List<JeiRecipe> found = byOutput.get(itemId);
        return found != null ? found : Collections.<JeiRecipe>emptyList();
    }

    public static synchronized List<JeiRecipe> usesOf(int itemId) {
        buildIfNeeded();
        List<JeiRecipe> found = byInput.get(itemId);
        return found != null ? found : Collections.<JeiRecipe>emptyList();
    }

    private static void buildIfNeeded() {
        if (byOutput != null) return;
        byOutput = new HashMap<Integer, List<JeiRecipe>>();
        byInput = new HashMap<Integer, List<JeiRecipe>>();
        int count = 0;
        try {
            count += harvestCrafting();
        } catch (Throwable t) {
            JeiLog.err("crafting recipe harvest (recipe view will be empty)", t);
        }
        count += harvestFurnace();
        JeiLog.info("recipe registry: " + count + " recipes");
    }

    private static int harvestCrafting() throws Exception {
        Field listField = JeiReflect.fieldByType(CraftingManager.class, List.class, 0);
        List<?> recipes = (List<?>) JeiReflect.get(listField, CraftingManager.getInstance());
        if (recipes == null) return 0;

        Field itemsField = JeiReflect.fieldByType(CraftingRecipe.class, int[].class, 0);
        Field outputField = JeiReflect.fieldByType(CraftingRecipe.class, ItemStack.class, 0);
        // Width = first non-static, non-FINAL int (the public final int is the
        // output id — fieldByType doesn't filter finals, so do it here).
        Field widthField = null;
        for (Field f : CraftingRecipe.class.getDeclaredFields()) {
            if (f.getType() != int.class) continue;
            if (Modifier.isStatic(f.getModifiers()) || Modifier.isFinal(f.getModifiers())) continue;
            widthField = f;
            break;
        }
        if (itemsField == null || outputField == null || widthField == null) {
            throw new NoSuchFieldException("CraftingRecipe layout not recognised");
        }
        widthField.setAccessible(true);

        int count = 0;
        for (Object r : recipes) {
            if (!(r instanceof CraftingRecipe)) continue;
            int[] ids = (int[]) JeiReflect.get(itemsField, r);
            ItemStack output = (ItemStack) JeiReflect.get(outputField, r);
            int width = widthField.getInt(r);
            if (ids == null || output == null || width <= 0) continue;

            ItemStack[] grid = new ItemStack[9];
            for (int i = 0; i < ids.length; i++) {
                if (ids[i] <= 0) continue;
                int row = i / width;
                int col = i % width;
                if (row > 2 || col > 2) continue; // defensive; never happens in vanilla
                grid[row * 3 + col] = new ItemStack(ids[i], 1, 0);
            }
            index(new JeiRecipe(grid, output, false));
            count++;
        }
        return count;
    }

    /** Mirrors TileEntityFurnace's hardcoded b1.0_01 smelting chain. */
    private static int harvestFurnace() {
        int count = 0;
        count += furnacePair(new ItemStack(Block.oreIron), new ItemStack(Item.ingotIron));
        count += furnacePair(new ItemStack(Block.oreGold), new ItemStack(Item.ingotGold));
        count += furnacePair(new ItemStack(Block.oreDiamond), new ItemStack(Item.diamond));
        count += furnacePair(new ItemStack(Block.sand), new ItemStack(Block.glass));
        count += furnacePair(new ItemStack(Item.porkRaw), new ItemStack(Item.porkCooked));
        count += furnacePair(new ItemStack(Item.fishRaw), new ItemStack(Item.fishCooked));
        count += furnacePair(new ItemStack(Block.cobblestone), new ItemStack(Block.stone));
        count += furnacePair(new ItemStack(Item.clay), new ItemStack(Item.brick));
        return count;
    }

    private static int furnacePair(ItemStack in, ItemStack out) {
        try {
            ItemStack[] grid = new ItemStack[9];
            grid[0] = in;
            index(new JeiRecipe(grid, out, true));
            return 1;
        } catch (Throwable t) {
            return 0; // a singleton missing this early is survivable
        }
    }

    private static void index(JeiRecipe recipe) {
        put(byOutput, recipe.output.itemID, recipe);
        List<Integer> inputIds = new ArrayList<Integer>(); // dedupe per-recipe input ids
        for (ItemStack cell : recipe.grid) {
            if (cell == null || inputIds.contains(cell.itemID)) continue;
            inputIds.add(cell.itemID);
            put(byInput, cell.itemID, recipe);
        }
    }

    private static void put(Map<Integer, List<JeiRecipe>> map, int key, JeiRecipe recipe) {
        List<JeiRecipe> list = map.get(key);
        if (list == null) {
            list = new ArrayList<JeiRecipe>();
            map.put(key, list);
        }
        list.add(recipe);
    }
}
