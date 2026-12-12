package dev.restjack.draconicascension.export;

import org.junit.jupiter.api.Test;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #418: {@link StandInFields} gives an object made without its constructor the values the real one always holds (the
 * export's stand-in player had a null last death spot, and the Laser Drill wheel's Undo icon threw).
 */
class StandInFieldsTest {
    @Retention(RetentionPolicy.RUNTIME)
    @Target({ElementType.FIELD, ElementType.TYPE_USE})
    @interface Nullable {}

    static class Base {
        private Optional<String> lastDeath = Optional.empty();
        private final List<String> names = new java.util.ArrayList<>();
        private Optional<String> kept = Optional.of("real");
    }

    static class Thing extends Base {
        private final Map<String, Integer> counts = new java.util.HashMap<>();
        private Set<String> tags = new java.util.HashSet<>();
        private Deque<String> moves = new ArrayDeque<>();
        private Collection<String> prefixes = new java.util.LinkedList<>();
        private StringBuilder custom = new StringBuilder("x");
        private @Nullable List<String> drops = null;
        private java.io.Serializable notACollection = null;
        private String name = null;
        private int count = 3;
        private static Optional<String> shared = null;
    }

    private static Object allocate(Class<?> type) throws ReflectiveOperationException {
        Class<?> u = Class.forName("sun.misc.Unsafe");
        var f = u.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return u.getMethod("allocateInstance", Class.class).invoke(f.get(null), type);
    }

    @Test
    void fillsTheNullOptionalsAndCollectionsOfAnUnsafeObject() throws ReflectiveOperationException {
        Thing t = (Thing) allocate(Thing.class);
        assertNull(((Base) t).lastDeath);
        List<String> filled = StandInFields.fill(t, Base.class, Map.of(StringBuilder.class, () -> new StringBuilder("empty")));
        assertEquals(Optional.empty(), ((Base) t).lastDeath);
        assertEquals(Optional.empty(), ((Base) t).kept); // allocated null: no real value to keep, so empty
        assertTrue(((Base) t).names.isEmpty());
        assertTrue(t.counts.isEmpty());
        assertTrue(t.tags.isEmpty());
        assertTrue(t.moves.isEmpty());
        assertTrue(t.prefixes.isEmpty());
        assertEquals("empty", t.custom.toString());
        assertTrue(filled.contains("Base.lastDeath"), filled.toString());
        assertTrue(filled.contains("Thing.counts"), filled.toString());
    }

    @Test
    void leavesNullableValuedStaticAndOtherFieldsAlone() throws ReflectiveOperationException {
        Thing.shared = null;
        Thing t = (Thing) allocate(Thing.class);
        t.tags = Set.of("set");
        StandInFields.fill(t, Base.class, Map.of());
        assertNull(t.drops, "@Nullable: null is a real value");
        assertNull(t.notACollection, "only collections, maps and Optionals");
        assertNull(t.name);
        assertNull(t.custom, "a type only in extra");
        assertNull(Thing.shared, "static");
        assertEquals(Set.of("set"), t.tags, "a value already there stays");
    }

    @Test
    void stopsAtTheTopClass() throws ReflectiveOperationException {
        Thing t = (Thing) allocate(Thing.class);
        StandInFields.fill(t, Thing.class, Map.of());
        assertNotNull(t.counts);
        assertNull(((Base) t).lastDeath, "Base is above the top class");
    }

    @Test
    void extraWinsOverTheBuiltInKinds() {
        Supplier<?> own = () -> List.of("own");
        assertSame(own, StandInFields.maker(List.class, Map.of(List.class, own)));
        assertNull(StandInFields.maker(String.class, Map.of()));
        assertNull(StandInFields.maker(Object.class, Map.of()));
        assertNull(StandInFields.maker(Iterable.class, Map.of()));
    }
}
