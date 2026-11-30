package dev.restjack.draconicascension.sensor;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static dev.restjack.draconicascension.sensor.SensorLogic.*;
import static org.junit.jupiter.api.Assertions.*;

class SensorLogicTest {
    private static final Tuning T = Tuning.DEFAULT;
    private static final Predicate<String> ENTITY = Set.of("minecraft:zombie", "minecraft:pig", "minecraft:armor_stand")::contains;
    private static final Predicate<String> ITEM = Set.of("minecraft:diamond", "minecraft:armor_stand", "create:wrench")::contains;

    @Test
    void watchesPerTier() {
        assertTrue(allowed(DRAKE, W_RAIN));
        assertTrue(allowed(DRAKE, W_TIME));
        assertFalse(allowed(DRAKE, W_BOX));
        assertTrue(allowed(WYVERN, W_BOX));
        assertFalse(allowed(DRACONIC, W_WARD));
        assertTrue(allowed(CHAOTIC, W_WARD));
        assertTrue(allowed(CHAOTIC, W_ENERGY));
        assertFalse(allowed(CHAOTIC, 9));
        // cycling skips what the tier lacks and wraps round
        assertEquals(W_RAIN, nextWatch(DRAKE, W_TIME, 1));
        assertEquals(W_TIME, nextWatch(DRAKE, W_RAIN, -1));
        assertEquals(W_BOX, nextWatch(WYVERN, W_TIME, 1));
        assertEquals(W_RAIN, nextWatch(DRACONIC, W_BOX, 1));
        assertEquals(W_WARD, nextWatch(CHAOTIC, W_BOX, 1));
        assertEquals(W_BOX, validWatch(WYVERN, W_BOX));
        assertEquals(W_RAIN, validWatch(WYVERN, W_ENERGY));
        assertEquals(0, catMask(DRAKE));
        assertEquals(CAT_PLAYERS | CAT_HOSTILE | CAT_PASSIVE, catMask(WYVERN));
        assertEquals(15, catMask(CHAOTIC));
        assertFalse(hasFilters(WYVERN));
        assertTrue(hasComparator(DRACONIC));
        assertTrue(hasRift(CHAOTIC));
        assertFalse(hasRift(DRACONIC));
    }

    @Test
    void rangesAndIntervals() {
        assertEquals(0, maxRange(T, DRAKE));
        assertEquals(8, maxRange(T, WYVERN));
        assertEquals(8, range(T, WYVERN, 20));
        assertEquals(1, range(T, DRACONIC, 0));
        assertEquals(64, range(T, CHAOTIC, 999));
        assertEquals(8, defaultRange(T, WYVERN));
        assertEquals(16, defaultRange(T, CHAOTIC));
        // weather and time: fixed 1 s
        assertEquals(20, interval(T, CHAOTIC, W_RAIN, 16, 5));
        // boxes: per-tier minimum, 10 ticks for big Chaotic boxes, 200 at most
        assertEquals(20, interval(T, WYVERN, W_BOX, 8, 1));
        assertEquals(10, interval(T, DRACONIC, W_BOX, 32, 5));
        assertEquals(5, interval(T, CHAOTIC, W_BOX, 32, 5));
        assertEquals(10, interval(T, CHAOTIC, W_BOX, 33, 5));
        assertEquals(200, interval(T, CHAOTIC, W_BOX, 16, 5000));
        assertEquals(20, interval(T, CHAOTIC, W_WARD, 16, 5));
        assertEquals(10, interval(T, CHAOTIC, W_ENERGY, 16, 5));
        assertEquals("1.0 s", seconds(20));
        assertEquals("0.25 s", seconds(5));
        assertEquals("0.5 s", seconds(10));
        assertEquals(5, step("interval", false));
        assertEquals(6, step("hour", true));
    }

    @Test
    void strengthMapping() {
        // plain on / off
        assertEquals(0, strength(0, 1, 1));
        assertEquals(15, strength(1, 1, 1));
        assertEquals(15, strength(40, 1, 1));
        // default count mapping: strength = count
        for (int n = 1; n <= 15; n++) assertEquals(n, strength(n, 1, 15));
        assertEquals(0, strength(0, 1, 15));
        assertEquals(15, strength(99, 1, 15));
        // energy 1 % .. 100 %
        assertEquals(0, strength(0, 1, 100));
        assertEquals(1, strength(1, 1, 100));
        assertEquals(15, strength(100, 1, 100));
        assertEquals(8, strength(51, 1, 100));
        // invert
        assertEquals(15, output(0, true));
        assertEquals(3, output(12, true));
        assertEquals(12, output(12, false));
        // limits of On at / Full at
        assertEquals(1, clampOn(W_BOX, 0));
        assertEquals(0, clampOn(W_ENERGY, -5));
        assertEquals(64, clampFull(W_BOX, 1, 999));
        assertEquals(30, clampFull(W_BOX, 30, 10));
        assertEquals(100, clampFull(W_ENERGY, 0, 150));
    }

    @Test
    void comparatorAndPercent() {
        assertEquals(15, comparator(W_RAIN, 1));
        assertEquals(0, comparator(W_TIME, 0));
        assertEquals(7, comparator(W_BOX, 7));
        assertEquals(15, comparator(W_WARD, 300));
        assertEquals(0, comparator(W_ENERGY, 0));
        assertEquals(1, comparator(W_ENERGY, 1));
        assertEquals(15, comparator(W_ENERGY, 100));
        assertEquals(0, percent(0, 100));
        assertEquals(0, percent(5, 0));
        assertEquals(99, percent(999, 1000));
        assertEquals(100, percent(1000, 1000));
        assertEquals(33, percent(1, 3));
    }

    @Test
    void timeWindow() {
        assertEquals(6, hour(0));        // day clock 0 = sunrise
        assertEquals(12, hour(6000));
        assertEquals(0, hour(18000));
        assertEquals(23, hour(17999));
        assertEquals(6, hour(24000));
        assertTrue(inWindow(6, 6, 18));
        assertTrue(inWindow(17, 6, 18));
        assertFalse(inWindow(18, 6, 18));
        assertFalse(inWindow(5, 6, 18));
        // past midnight
        assertTrue(inWindow(23, 22, 4));
        assertTrue(inWindow(2, 22, 4));
        assertFalse(inWindow(4, 22, 4));
        // same hours: all day
        assertTrue(inWindow(13, 7, 7));
    }

    @Test
    void filterEntries() {
        assertEquals("p:Steve", normalize(" Steve ", ENTITY, ITEM));
        assertNull(normalize("Not a name!", ENTITY, ITEM));
        assertNull(normalize("", ENTITY, ITEM));
        assertEquals("e:minecraft:zombie", normalize("minecraft:zombie", ENTITY, ITEM));
        assertEquals("e:minecraft:zombie", normalize("Minecraft:Zombie", ENTITY, ITEM));
        assertEquals("i:minecraft:diamond", normalize("minecraft:diamond", ENTITY, ITEM));
        assertEquals("i:create:wrench", normalize("create:wrench", ENTITY, ITEM));
        assertNull(normalize("minecraft:nothing", ENTITY, ITEM));
        // a mob first when both exist; prefixes force the kind
        assertEquals("e:minecraft:armor_stand", normalize("minecraft:armor_stand", ENTITY, ITEM));
        assertEquals("i:minecraft:armor_stand", normalize("i:armor_stand", ENTITY, ITEM));
        assertEquals("e:minecraft:pig", normalize("e:pig", ENTITY, ITEM));
        assertEquals("p:pig", normalize("p:pig", ENTITY, ITEM));
        assertNull(normalize("e:diamond", ENTITY, ITEM));
        assertEquals('p', kind("p:Steve"));
        assertEquals('?', kind("Steve"));
        assertEquals("minecraft:pig", value("e:minecraft:pig"));
    }

    @Test
    void filterMatching() {
        List<String> none = List.of();
        assertTrue(passes(none, 'p', "Alex"));
        List<String> list = List.of("p:Steve", "e:minecraft:zombie");
        // a list entry narrows its own kind only
        assertTrue(passes(list, 'p', "steve"));
        assertFalse(passes(list, 'p', "Alex"));
        assertTrue(passes(list, 'e', "minecraft:zombie"));
        assertFalse(passes(list, 'e', "minecraft:pig"));
        assertTrue(passes(list, 'i', "minecraft:diamond"));
        // ids are exact
        assertFalse(passes(List.of("i:minecraft:diamond"), 'i', "minecraft:DIAMOND"));
    }

    @Test
    void seenList() {
        List<Seen> a = seen(List.of(), List.of(new Seen("Steve", true, 10), new Seen("entity.minecraft.zombie", false, 10)));
        assertEquals(2, a.size());
        assertEquals("Steve", a.get(0).text());
        // newest first, no repeats, the newer time wins
        List<Seen> b = seen(a, List.of(new Seen("entity.minecraft.zombie", false, 50)));
        assertEquals(List.of("entity.minecraft.zombie", "Steve"), b.stream().map(Seen::text).toList());
        assertEquals(50, b.get(0).time());
        // at most 5
        List<Seen> c = seen(b, List.of(new Seen("a", true, 60), new Seen("b", true, 60), new Seen("c", true, 60), new Seen("d", true, 60)));
        assertEquals(SEEN_MAX, c.size());
        assertEquals("a", c.get(0).text());
        assertEquals("entity.minecraft.zombie", c.get(4).text());
        // repeats inside one scan count once
        assertEquals(1, seen(List.of(), List.of(new Seen("x", true, 1), new Seen("x", true, 1))).size());
    }
}
