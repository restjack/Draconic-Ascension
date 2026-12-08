package dev.restjack.draconicascension.sensor;

import dev.restjack.draconicascension.ui.NumberInput;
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
        assertFalse(allowed(CHAOTIC, W_ENERGY_REMOVED)); // #118: energy is the Monitor's
        assertFalse(allowed(CHAOTIC, 9));
        assertEquals(CHAOTIC, watchTier(W_WARD));
        assertEquals(WYVERN, watchTier(W_BOX));
        assertEquals(DRAKE, watchTier(W_TIME));
        // cycling skips what the tier lacks and wraps round
        assertEquals(W_RAIN, nextWatch(DRAKE, W_TIME, 1));
        assertEquals(W_TIME, nextWatch(DRAKE, W_RAIN, -1));
        assertEquals(W_BOX, nextWatch(WYVERN, W_TIME, 1));
        assertEquals(W_RAIN, nextWatch(DRACONIC, W_BOX, 1));
        assertEquals(W_WARD, nextWatch(CHAOTIC, W_BOX, 1));
        assertEquals(W_BOX, validWatch(WYVERN, W_BOX));
        assertEquals(W_RAIN, validWatch(WYVERN, W_WARD));
        assertEquals(0, catMask(DRAKE));
        assertEquals(CAT_PLAYERS | CAT_HOSTILE | CAT_PASSIVE, catMask(WYVERN));
        assertEquals(15, catMask(CHAOTIC));
        assertFalse(hasFilters(WYVERN));
        assertTrue(hasComparator(DRACONIC));
    }

    /** #118 migration: a sensor saved on the removed Energy level watch loads on the default watch; others keep theirs. */
    @Test
    void energyWatchLoadsAsTheDefault() {
        assertEquals(W_DEFAULT, loadWatch(W_ENERGY_REMOVED));
        assertEquals(W_RAIN, W_DEFAULT);
        for (int w = 0; w < WATCH_KEYS.length; w++) assertEquals(w, loadWatch(w), "watch " + w + " keeps its number");
        assertEquals(W_DEFAULT, loadWatch(-1));
        assertEquals(W_DEFAULT, loadWatch(42));
        // the saved ints never change meaning
        assertEquals(List.of("rain", "thunder", "time", "box", "ward"), List.of(WATCH_KEYS));
        assertEquals(5, W_ENERGY_REMOVED);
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
    }

    /** #88: the number rows use the shared steps (1 / 10 / 100 / 1000) inside each setting's limits. */
    @Test
    void numberInputs() {
        NumberInput h = hours();
        assertEquals(7, h.next(6, 1, false, false));
        assertEquals(16, h.next(6, 1, true, false));
        assertEquals(23, h.next(6, 1, false, true));
        assertEquals(0, h.next(6, -1, true, false));
        NumberInput r = rangeInput(T, DRACONIC);
        assertEquals(1, r.min());
        assertEquals(32, r.max());
        assertEquals(26, r.next(16, 1, true, false));
        assertEquals(1, rangeInput(T, DRAKE).max()); // no box: never below 1
        NumberInput iv = intervalInput(T, CHAOTIC, W_BOX, 16);
        assertEquals(5, iv.min());
        assertEquals(MAX_INTERVAL, iv.max());
        assertEquals(25, iv.next(20, 1, false, false)); // steps of 5 ticks
        assertEquals(70, iv.next(20, 1, true, false));
        assertEquals(MAX_INTERVAL, iv.next(20, 1, false, true));
        assertEquals(20, intervalInput(T, CHAOTIC, W_WARD, 16).min());
        NumberInput full = levels(5);
        assertEquals(5, full.min());
        assertEquals(COUNT_LIMIT, full.max());
        assertEquals(1, levels(0).min());
        assertTrue(NUMBERS.containsAll(List.of("from", "to", "range", "iv", "on", "full")));
    }

    @Test
    void typedHoursAndScanTimes() {
        assertEquals(6, typedHour("6").value());
        assertEquals(18, typedHour("18:30").value());
        assertEquals(6, typedHour("06:00").value());
        assertEquals(NumberInput.Result.SNAPPED, typedHour("30").result());
        assertEquals(23, typedHour("30").value());
        assertEquals(NumberInput.Result.BAD, typedHour("noon").result());
        assertEquals(23, typedHour("max").value());
        NumberInput iv = intervalInput(T, CHAOTIC, W_BOX, 16);
        assertEquals(50, typedInterval(iv, "2.5").value());       // seconds by default, as the box shows
        assertEquals(50, typedInterval(iv, "2.5 s").value());
        assertEquals(5, typedInterval(iv, "0.25s").value());
        assertEquals(30, typedInterval(iv, "30 ticks").value());
        assertEquals(30, typedInterval(iv, "30t").value());
        assertEquals(NumberInput.Result.SNAPPED, typedInterval(iv, "60").result());
        assertEquals(MAX_INTERVAL, typedInterval(iv, "60").value());
        assertEquals(5, typedInterval(iv, "1 tick").value());     // below the tier's fastest: snapped up
        assertEquals(NumberInput.Result.BAD, typedInterval(iv, "soon").result());
        assertEquals(iv.min(), typedInterval(iv, "min").value());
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
        // a wide range climbs in a straight line
        assertEquals(1, strength(1, 1, 100));
        assertEquals(8, strength(51, 1, 100));
        // invert
        assertEquals(15, output(0, true));
        assertEquals(3, output(12, true));
        assertEquals(12, output(12, false));
        // limits of On at / Full at
        assertEquals(1, clampOn(0));
        assertEquals(64, clampOn(999));
        assertEquals(64, clampFull(1, 999));
        assertEquals(30, clampFull(30, 10));
    }

    @Test
    void comparatorReadsTheValue() {
        assertEquals(15, comparator(W_RAIN, 1));
        assertEquals(0, comparator(W_TIME, 0));
        assertEquals(7, comparator(W_BOX, 7));
        assertEquals(15, comparator(W_WARD, 300));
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
