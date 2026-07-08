package jei;

/** Stdout logging with the mod's prefix. The b1.0 era has no log framework. */
public final class JeiLog {
    private JeiLog() {}

    public static void info(String message) {
        System.out.println("[JEI-b101] " + message);
    }

    public static void err(String context, Throwable t) {
        System.out.println("[JEI-b101] ERROR in " + context);
        t.printStackTrace();
    }
}
