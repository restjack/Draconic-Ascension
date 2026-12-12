package dev.restjack.draconicascension.export;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * #418: fills the fields an object made without its constructor (made with Unsafe, as the screen export's
 * stand-in players) left null, where the real object always holds a value: an {@link Optional} gets
 * {@code Optional.empty()}, a list, set, map, queue or collection gets a new empty one, and a type in {@code extra}
 * gets that supplier's value. Fields that already hold a value, static fields and fields marked {@code @Nullable}
 * (null is a real value there) are left alone. Plain Java, no Minecraft classes; the Minecraft types come in through
 * {@code extra} ({@code export.client.StandInPlayer}).
 */
public final class StandInFields {
    private StandInFields() {}

    /** Plain Java types a real object never leaves null, in the order they are tried. */
    private static final List<Class<?>> EMPTY_KINDS = List.of(ArrayList.class, HashSet.class, HashMap.class, ArrayDeque.class, LinkedList.class);

    /**
     * Fills the null fields of {@code target} declared in its class and its superclasses, up to and including
     * {@code top}. {@code extra} maps an exact field type to the value it gets. Returns the filled fields'
     * names ("Owner.field"), for the export log and the tests.
     */
    public static List<String> fill(Object target, Class<?> top, Map<Class<?>, Supplier<?>> extra) {
        List<String> filled = new ArrayList<>();
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive() || nullable(f)) continue;
                Supplier<?> make = maker(f.getType(), extra);
                if (make == null) continue;
                try {
                    f.setAccessible(true);
                    if (f.get(target) != null) continue;
                    f.set(target, make.get());
                    filled.add(c.getSimpleName() + "." + f.getName());
                } catch (ReflectiveOperationException | RuntimeException e) {
                    throw new IllegalStateException("could not fill " + c.getName() + "." + f.getName(), e);
                }
            }
            if (c == top) break;
        }
        return filled;
    }

    /** What makes the empty value for a field of {@code type}, or null when the field is not one this fills. */
    static Supplier<?> maker(Class<?> type, Map<Class<?>, Supplier<?>> extra) {
        Supplier<?> own = extra.get(type);
        if (own != null) return own;
        if (type == Optional.class) return Optional::empty;
        if (!java.util.Collection.class.isAssignableFrom(type) && !Map.class.isAssignableFrom(type)) return null;
        for (Class<?> kind : EMPTY_KINDS) {
            if (type.isAssignableFrom(kind)) {
                return () -> {
                    try {
                        return kind.getDeclaredConstructor().newInstance();
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException(kind.getName(), e);
                    }
                };
            }
        }
        return null;
    }

    /** A field (or its type) marked with any {@code @Nullable}: null is a value the real object can hold there. */
    private static boolean nullable(Field f) {
        for (Annotation a : f.getAnnotations()) if (a.annotationType().getSimpleName().equals("Nullable")) return true;
        for (Annotation a : f.getAnnotatedType().getAnnotations()) if (a.annotationType().getSimpleName().equals("Nullable")) return true;
        return false;
    }
}
