package jei;

import net.minecraft.client.Minecraft;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

/**
 * Keybinds + cheat-mode flag, persisted to <mcDataDir>/config/jei-b101.properties.
 * Values are LWJGL 2 keycodes. The file is written out with defaults on first
 * run so users have something to edit; unreadable/corrupt files fall back to
 * defaults in memory.
 */
public final class JeiConfig {

    private static final String FILE_NAME = "jei-b101.properties";
    private static JeiConfig instance;

    public final int keyRecipes;
    public final int keyUses;
    public final int keyBookmark;
    public final int keyToggleOverlay;
    /** Mutable: the overlay's config button toggles it at runtime (persisted). */
    public boolean cheatMode;

    private JeiConfig(int recipes, int uses, int bookmark, int toggle, boolean cheat) {
        this.keyRecipes = recipes;
        this.keyUses = uses;
        this.keyBookmark = bookmark;
        this.keyToggleOverlay = toggle;
        this.cheatMode = cheat;
    }

    public static synchronized JeiConfig get() {
        if (instance == null) instance = load();
        return instance;
    }

    /** Flips cheat mode and persists the whole config file. */
    public synchronized void toggleCheatMode() {
        cheatMode = !cheatMode;
        save();
    }

    private void save() {
        Properties props = new Properties();
        props.setProperty("key.recipes", String.valueOf(keyRecipes));
        props.setProperty("key.uses", String.valueOf(keyUses));
        props.setProperty("key.bookmark", String.valueOf(keyBookmark));
        props.setProperty("key.toggleOverlay", String.valueOf(keyToggleOverlay));
        props.setProperty("cheatMode", String.valueOf(cheatMode));
        File file = new File(configDir(), FILE_NAME);
        try (FileOutputStream out = new FileOutputStream(file)) {
            props.store(out, "JEI b1.0_01 - key.* values are LWJGL keycodes (R=19 U=22 A=30 O=24)");
        } catch (IOException e) {
            JeiLog.err("config save", e);
        }
    }

    public static File configDir() {
        Minecraft mc = McRef.get();
        File dir = new File(mc.mcDataDir, "config");
        if (!dir.exists() && !dir.mkdirs()) {
            JeiLog.info("could not create " + dir);
        }
        return dir;
    }

    private static JeiConfig load() {
        Properties props = new Properties();
        props.setProperty("key.recipes", "19");        // R
        props.setProperty("key.uses", "22");           // U
        props.setProperty("key.bookmark", "30");       // A
        props.setProperty("key.toggleOverlay", "24");  // O
        props.setProperty("cheatMode", "false");

        File file = new File(configDir(), FILE_NAME);
        if (file.isFile()) {
            try (FileInputStream in = new FileInputStream(file)) {
                props.load(in);
            } catch (IOException e) {
                JeiLog.err("config load, using defaults", e);
            }
        } else {
            try (FileOutputStream out = new FileOutputStream(file)) {
                props.store(out, "JEI b1.0_01 - key.* values are LWJGL keycodes (R=19 U=22 A=30 O=24)");
            } catch (IOException e) {
                JeiLog.err("config write", e);
            }
        }

        JeiConfig cfg = new JeiConfig(
                intOf(props, "key.recipes", 19),
                intOf(props, "key.uses", 22),
                intOf(props, "key.bookmark", 30),
                intOf(props, "key.toggleOverlay", 24),
                Boolean.parseBoolean(props.getProperty("cheatMode", "false")));
        JeiLog.info("config: R=" + cfg.keyRecipes + " U=" + cfg.keyUses
                + " A=" + cfg.keyBookmark + " O=" + cfg.keyToggleOverlay
                + " cheat=" + cfg.cheatMode);
        return cfg;
    }

    private static int intOf(Properties props, String key, int fallback) {
        try {
            return Integer.parseInt(props.getProperty(key, String.valueOf(fallback)).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
