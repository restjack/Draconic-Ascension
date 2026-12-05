package dev.restjack.draconicascension.chaoscrop;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Last check for a recipe that its codec can't encode ({@link ChaosRecipeReload}): walks the recipe object's fields
 * and looks for the chaos items in them (pure Java reflection; the Minecraft parts come in as functions, so it is unit
 * tested with plain objects).
 * <p>
 * Same rule as the JSON check ({@link ChaosRecipeFilter#shouldRemove}): Chaos Seeds anywhere, or Chaos Essence under a
 * field whose name says it is an output ({@link #isOutputName}). Tags are not expanded (the caller marks them opaque),
 * so a recipe taking {@code #c:seeds} is not caught. The walk stops at {@link #MAX_DEPTH} and {@link #MAX_NODES}, and
 * skips collections bigger than {@link #MAX_COLLECTION} (lookup tables that list every crop).
 */
public final class ChaosObjectScan {
    public static final int MAX_DEPTH = 6;
    public static final int MAX_NODES = 400;
    /** Bigger collections are lookup tables (a mod's crop list), not one recipe's data, so they are not opened. */
    public static final int MAX_COLLECTION = 64;

    /** What the walk found. {@code complete} is false when it hit the node limit or a field it couldn't open. */
    public record Result(boolean seeds, boolean essenceOut, boolean complete) {
        public boolean remove() {
            return seeds || essenceOut;
        }
    }

    private final Function<Object, Object> unwrap;
    private final Function<Object, String> itemId;
    private final Predicate<Object> opaque;
    private final Set<Object> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    private int nodes;
    private boolean seeds, essenceOut, complete = true;

    /**
     * @param unwrap returns the object to look at instead (a holder's value), or the same object
     * @param itemId the item id of an item-like leaf (item, stack, id), or null when it is not one
     * @param opaque true for objects not to open (registries, levels, tags, ...)
     */
    private ChaosObjectScan(Function<Object, Object> unwrap, Function<Object, String> itemId, Predicate<Object> opaque) {
        this.unwrap = unwrap;
        this.itemId = itemId;
        this.opaque = opaque;
    }

    public static Result scan(Object root, Function<Object, Object> unwrap, Function<Object, String> itemId, Predicate<Object> opaque) {
        ChaosObjectScan s = new ChaosObjectScan(unwrap, itemId, opaque);
        s.walk(root, 0, false);
        return new Result(s.seeds, s.essenceOut, s.complete);
    }

    /** True for a field name that holds a recipe's products ({@code result}, {@code outputs}, {@code drops}, ...). */
    public static boolean isOutputName(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.contains("result") || n.contains("output") || n.contains("drop") || n.contains("product");
    }

    private void walk(Object o, int depth, boolean inOutput) {
        if (o == null || seeds || essenceOut) return;
        if (!seen.add(o)) return;
        if (++nodes > MAX_NODES) {
            complete = false;
            return;
        }
        Object u;
        try {
            u = unwrap.apply(o);
        } catch (RuntimeException ex) {
            return;
        }
        if (u != o) {
            walk(u, depth, inOutput);
            return;
        }
        String id;
        try {
            id = itemId.apply(o);
        } catch (RuntimeException ex) {
            id = null;
        }
        if (id != null) {
            if (ChaosRecipeFilter.SEEDS.equals(id)) seeds = true;
            if (inOutput && ChaosRecipeFilter.ESSENCE.equals(id)) essenceOut = true;
            return;
        }
        if (depth >= MAX_DEPTH || o instanceof Enum<?> || opaque.test(o)) return;
        if (o instanceof Optional<?> opt) {
            opt.ifPresent(v -> walk(v, depth, inOutput));
            return;
        }
        if (o instanceof Collection<?> c) {
            if (c.size() > MAX_COLLECTION) return;
            for (Object e : c) walk(e, depth + 1, inOutput);
            return;
        }
        if (o instanceof Map<?, ?> m) {
            if (m.size() > MAX_COLLECTION) return;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                walk(e.getKey(), depth + 1, inOutput);
                walk(e.getValue(), depth + 1, inOutput);
            }
            return;
        }
        Class<?> cls = o.getClass();
        if (cls.isArray()) {
            if (cls.getComponentType().isPrimitive()) return;
            int n = Array.getLength(o);
            if (n > MAX_COLLECTION) return;
            for (int i = 0; i < n; i++) walk(Array.get(o, i), depth + 1, inOutput);
            return;
        }
        if (isLibraryClass(cls.getName())) return;
        for (Class<?> k = cls; k != null && k != Object.class && !isLibraryClass(k.getName()); k = k.getSuperclass()) {
            for (Field f : k.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue;
                Object v;
                try {
                    if (!f.trySetAccessible()) {
                        complete = false;
                        continue;
                    }
                    v = f.get(o);
                } catch (ReflectiveOperationException | RuntimeException ex) {
                    complete = false;
                    continue;
                }
                walk(v, depth + 1, inOutput || isOutputName(f.getName()));
            }
        }
    }

    /** JDK and library classes are not opened (strings, boxed numbers, codecs, ...). */
    static boolean isLibraryClass(String name) {
        return name.startsWith("java.") || name.startsWith("javax.") || name.startsWith("jdk.") || name.startsWith("sun.")
                || name.startsWith("com.google.") || name.startsWith("com.mojang.") || name.startsWith("it.unimi.")
                || name.startsWith("org.slf4j.") || name.startsWith("org.apache.") || name.startsWith("org.jetbrains.")
                || name.startsWith("org.joml.") || name.startsWith("org.lwjgl.") || name.startsWith("org.spongepowered.")
                || name.startsWith("org.objectweb.");
    }
}
