package jei;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * Reflection by type instead of by name: the reobf step rewrites bytecode
 * symbols but not reflection string literals, and the mod runs against the
 * obfuscated vanilla jar, so getDeclaredField("someMcpName") would throw at
 * runtime. Field identity by (declaring class, type, declaration index) is
 * stable across the obf/deobf name gap.
 */
public final class JeiReflect {

    private JeiReflect() {}

    /** The index-th (0-based) non-static declared field of {@code type} on {@code owner}. */
    public static Field fieldByType(Class<?> owner, Class<?> type, int index) {
        int seen = 0;
        for (Field f : owner.getDeclaredFields()) {
            if (f.getType() != type || Modifier.isStatic(f.getModifiers())) continue;
            if (seen == index) {
                f.setAccessible(true);
                return f;
            }
            seen++;
        }
        return null;
    }

    public static Object get(Field field, Object owner) {
        try {
            return field == null ? null : field.get(owner);
        } catch (IllegalAccessException e) {
            return null;
        }
    }
}
