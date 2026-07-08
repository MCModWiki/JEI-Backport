package jei;

import net.minecraft.src.Item;
import net.minecraft.src.ItemStack;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

/** Ordered bookmarked item ids, persisted one-per-line, saved on every toggle. */
public final class Bookmarks {

    private static final String FILE_NAME = "jei-b101-bookmarks.txt";
    private static List<Integer> ids;

    private Bookmarks() {}

    public static synchronized void toggle(ItemStack stack) {
        loadIfNeeded();
        Integer id = stack.itemID;
        if (!ids.remove(id)) ids.add(id);
        save();
    }

    public static synchronized List<ItemStack> stacks() {
        loadIfNeeded();
        List<ItemStack> out = new ArrayList<ItemStack>();
        for (int id : ids) {
            if (id > 0 && id < Item.itemsList.length && Item.itemsList[id] != null) {
                out.add(new ItemStack(Item.itemsList[id]));
            }
        }
        return out;
    }

    private static void loadIfNeeded() {
        if (ids != null) return;
        ids = new ArrayList<Integer>();
        File file = new File(JeiConfig.configDir(), FILE_NAME);
        if (!file.isFile()) return;
        try (BufferedReader in = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = in.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                try {
                    ids.add(Integer.parseInt(line));
                } catch (NumberFormatException ignored) {
                }
            }
        } catch (IOException e) {
            JeiLog.err("bookmarks load", e);
            ids = new ArrayList<Integer>();
        }
    }

    private static void save() {
        File file = new File(JeiConfig.configDir(), FILE_NAME);
        try (PrintWriter out = new PrintWriter(new FileWriter(file))) {
            for (int id : ids) out.println(id);
        } catch (IOException e) {
            JeiLog.err("bookmarks save", e);
        }
    }
}
