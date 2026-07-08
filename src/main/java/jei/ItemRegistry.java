package jei;

import net.minecraft.src.Item;
import net.minecraft.src.ItemStack;
import net.minecraft.src.StringTranslate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Flat list of every registered item/block. b1.0_01 has no metadata variants
 * (one wool color, no dyes), so a non-null scan of Item.itemsList is the
 * whole universe (~150 entries; blocks appear via their ItemBlock entries).
 * Built lazily on first use — by then the Item/Block static initializers have
 * long run (a world is open).
 */
public final class ItemRegistry {

    private static List<ItemStack> all;
    private static List<String> lowerNames; // parallel to `all`

    private ItemRegistry() {}

    public static String displayName(ItemStack stack) {
        try {
            String key = stack.getItem().getItemName();
            if (key != null) {
                String name = StringTranslate.getInstance().translateNamedKey(key);
                if (name != null && !name.trim().isEmpty()) return name;
            }
        } catch (Throwable ignored) {
        }
        return "item #" + stack.itemID;
    }

    public static synchronized List<ItemStack> filtered(String query) {
        buildIfNeeded();
        if (query == null || query.isEmpty()) return all;
        String q = query.toLowerCase();
        List<ItemStack> out = new ArrayList<ItemStack>();
        for (int i = 0; i < all.size(); i++) {
            if (lowerNames.get(i).contains(q)) out.add(all.get(i));
        }
        return out;
    }

    private static void buildIfNeeded() {
        if (all != null) return;
        List<ItemStack> stacks = new ArrayList<ItemStack>();
        List<String> names = new ArrayList<String>();
        for (int id = 0; id < Item.itemsList.length; id++) {
            Item item = Item.itemsList[id];
            if (item == null) continue;
            ItemStack stack = new ItemStack(item);
            stacks.add(stack);
            names.add(displayName(stack).toLowerCase());
        }
        all = Collections.unmodifiableList(stacks);
        lowerNames = names;
        JeiLog.info("item registry: " + all.size() + " entries");
    }
}
