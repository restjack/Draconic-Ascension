package dev.restjack.draconicascension.laserdrill;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #375 part 4: the Laser Drill Filter's rules ({@link LaserFilter}): boxes per tier, Keep / Void / Chest, the first box
 * that names a drop wins, everything else, the preset, item and tag steps, and the screen's boxes (JEI's drop targets).
 */
class LaserFilterTest {
    private static final LaserFilter.Filter EMPTY = LaserFilter.Filter.DEFAULT;

    @Test
    void boxesByTier() {
        assertEquals(9, LaserFilter.slots(0), "Drake");
        assertEquals(15, LaserFilter.slots(1), "Wyvern");
        assertEquals(21, LaserFilter.slots(2), "Draconic");
        assertEquals(27, LaserFilter.slots(3), "Chaotic");
        assertEquals(9, LaserFilter.slots(-1), "clamped low");
        assertEquals(27, LaserFilter.slots(9), "clamped high");
        assertEquals(LaserFilter.MAX_SLOTS, LaserFilter.slots(3));
    }

    @Test
    void aNewFilterChangesNothing() {
        assertTrue(EMPTY.on(), "on by default");
        assertEquals(LaserFilter.CHEST, EMPTY.other(), "everything else goes the usual way");
        assertEquals(LaserFilter.CHEST, LaserFilter.decide(EMPTY, 9, r -> true));
    }

    @Test
    void firstBoxThatNamesTheDropDecides() {
        LaserFilter.Filter f = EMPTY.with(new LaserFilter.Rule(4, "minecraft:cobblestone", "", LaserFilter.KEEP))
                .with(new LaserFilter.Rule(1, "minecraft:cobblestone", "c:cobblestones", LaserFilter.VOID))
                .withOther(LaserFilter.KEEP);
        // box 1 (the tag) comes before box 4 (the item)
        assertEquals(LaserFilter.VOID, LaserFilter.decide(f, 9, r -> true));
        assertEquals(LaserFilter.KEEP, LaserFilter.decide(f, 9, r -> !r.isTag()), "only the item box names it");
        assertEquals(LaserFilter.KEEP, LaserFilter.decide(f, 9, r -> false), "nothing names it: everything else");
        assertEquals(LaserFilter.CHEST, LaserFilter.decide(f.withOn(false), 9, r -> true), "off: the usual way");
    }

    @Test
    void boxesPastTheTierDoNothing() {
        LaserFilter.Filter f = EMPTY.with(new LaserFilter.Rule(20, "minecraft:dirt", "", LaserFilter.VOID));
        assertEquals(LaserFilter.CHEST, LaserFilter.decide(f, LaserFilter.slots(1), r -> true), "box 21 isn't on a Wyvern drill");
        assertEquals(LaserFilter.VOID, LaserFilter.decide(f, LaserFilter.slots(2), r -> true), "it is on a Draconic one");
        assertEquals(0, f.count(LaserFilter.slots(1)));
        assertEquals(1, f.count(LaserFilter.slots(2)));
    }

    @Test
    void setNamesAnItemAndKeepsTheAction() {
        LaserFilter.Filter f = LaserFilter.set(EMPTY, 9, 0, "minecraft:dirt");
        assertEquals(LaserFilter.VOID, f.rule(0).action(), "a new box voids (everything else goes the usual way)");
        assertEquals(LaserFilter.KEEP, LaserFilter.set(EMPTY.withOther(LaserFilter.VOID), 9, 0, "minecraft:dirt").rule(0).action(),
                "everything else voids: a new box keeps");
        f = f.with(new LaserFilter.Rule(0, "minecraft:dirt", "c:dirts", LaserFilter.CHEST));
        LaserFilter.Filter g = LaserFilter.set(f, 9, 0, "minecraft:gravel");
        assertEquals("minecraft:gravel", g.rule(0).item());
        assertEquals("", g.rule(0).tag(), "the tag goes with the old item");
        assertEquals(LaserFilter.CHEST, g.rule(0).action(), "the action stays");
        assertNull(LaserFilter.set(EMPTY, 9, 9, "minecraft:dirt"), "box 10 isn't on a Drake drill");
        assertNull(LaserFilter.set(EMPTY, 9, -1, "minecraft:dirt"));
        assertNull(LaserFilter.set(EMPTY, 9, 0, ""));
    }

    @Test
    void oneRuleABoxSortedAndClamped() {
        LaserFilter.Filter f = new LaserFilter.Filter(true, 7, List.of(
                new LaserFilter.Rule(5, "minecraft:a", "", 9),
                new LaserFilter.Rule(2, "minecraft:b", "", LaserFilter.KEEP),
                new LaserFilter.Rule(5, "minecraft:c", "", LaserFilter.KEEP),
                new LaserFilter.Rule(30, "minecraft:d", "", LaserFilter.KEEP),
                new LaserFilter.Rule(3, "", "", LaserFilter.KEEP))).clamped();
        assertEquals(LaserFilter.CHEST, f.other(), "a bad everything-else action reads as Chest");
        assertEquals(List.of(2, 5), f.rules().stream().map(LaserFilter.Rule::slot).toList(), "sorted, one a box, no bad slots or ids");
        assertEquals("minecraft:a", f.rule(5).item(), "the first rule for a box stays");
        assertEquals(LaserFilter.VOID, f.rule(5).action(), "a bad action reads as Void");
        assertEquals(List.of(5), f.without(2).rules().stream().map(LaserFilter.Rule::slot).toList());
        assertTrue(f.cleared().rules().isEmpty());
        assertEquals("#c:ores", new LaserFilter.Rule(0, "minecraft:iron_ore", "c:ores", 0).entry());
        assertEquals("minecraft:iron_ore", new LaserFilter.Rule(0, "minecraft:iron_ore", "", 0).entry());
    }

    @Test
    void presetFillsFreeBoxesAndSkipsListedItems() {
        LaserFilter.Filter f = EMPTY.with(new LaserFilter.Rule(0, "minecraft:dirt", "", LaserFilter.KEEP))
                .with(new LaserFilter.Rule(2, "minecraft:diamond", "", LaserFilter.KEEP));
        LaserFilter.Filter p = LaserFilter.preset(f, 9);
        assertEquals(LaserFilter.KEEP, p.rule(0).action(), "dirt was listed: its box stays as it was");
        assertEquals(7, p.rules().size(), "five preset items added to the two boxes");
        assertEquals("minecraft:cobblestone", p.rule(1).item(), "first free box");
        assertEquals(LaserFilter.VOID, p.rule(1).action());
        assertEquals("minecraft:cobbled_deepslate", p.rule(3).item(), "box 2 was taken");
        assertEquals(p, LaserFilter.preset(p, 9), "twice changes nothing");
        // only room for three
        LaserFilter.Filter tight = EMPTY;
        for (int i = 0; i < 6; i++) tight = tight.with(new LaserFilter.Rule(i, "minecraft:x" + i, "", LaserFilter.KEEP));
        assertEquals(9, LaserFilter.preset(tight, 9).rules().size(), "what doesn't fit is left out");
        assertEquals(6, LaserFilter.PRESET.size());
        assertTrue(LaserFilter.PRESET.containsAll(List.of("minecraft:cobblestone", "minecraft:dirt", "minecraft:gravel", "minecraft:netherrack", "minecraft:tuff")));
    }

    @Test
    void firstFree() {
        assertEquals(0, LaserFilter.firstFree(EMPTY, 9));
        LaserFilter.Filter f = EMPTY.with(new LaserFilter.Rule(0, "minecraft:a", "", 0)).with(new LaserFilter.Rule(1, "minecraft:b", "", 0));
        assertEquals(2, LaserFilter.firstFree(f, 9));
        for (int i = 0; i < 9; i++) f = f.with(new LaserFilter.Rule(i, "minecraft:a", "", 0));
        assertEquals(-1, LaserFilter.firstFree(f, 9), "full Drake filter");
        assertEquals(9, LaserFilter.firstFree(f, 15), "a Wyvern drill has more");
    }

    @Test
    void tagStepsGoThroughTheItemsTags() {
        List<String> tags = LaserFilter.sortTags(List.of("minecraft:stone_crafting_materials", "c:cobblestones", "c:cobblestones/normal"));
        assertEquals(List.of("c:cobblestones", "c:cobblestones/normal", "minecraft:stone_crafting_materials"), tags, "c: tags first");
        assertEquals("c:cobblestones", LaserFilter.nextTag("", tags, 1));
        assertEquals("c:cobblestones/normal", LaserFilter.nextTag("c:cobblestones", tags, 1));
        assertEquals("", LaserFilter.nextTag("minecraft:stone_crafting_materials", tags, 1), "after the last tag: the item again");
        assertEquals("minecraft:stone_crafting_materials", LaserFilter.nextTag("", tags, -1), "back from the item: the last tag");
        assertEquals("", LaserFilter.nextTag("c:cobblestones", tags, -1));
        assertEquals("", LaserFilter.nextTag("", List.of(), 1), "no tags: the item");
        assertEquals("c:cobblestones", LaserFilter.nextTag("gone:tag", tags, 1), "an unknown tag starts from the item");
    }

    @Test
    void actionsStepAndNewBoxAction() {
        assertEquals(LaserFilter.VOID, LaserFilter.nextAction(LaserFilter.KEEP, 1));
        assertEquals(LaserFilter.KEEP, LaserFilter.nextAction(LaserFilter.CHEST, 1));
        assertEquals(LaserFilter.CHEST, LaserFilter.nextAction(LaserFilter.KEEP, -1));
        assertEquals(LaserFilter.VOID, LaserFilter.newAction(LaserFilter.CHEST));
        assertEquals(LaserFilter.VOID, LaserFilter.newAction(LaserFilter.KEEP));
        assertEquals(LaserFilter.KEEP, LaserFilter.newAction(LaserFilter.VOID));
        assertEquals(3, LaserFilter.ACTION_NAMES.length);
    }

    /** The screen's 27 boxes and JEI's drop targets: only the tier's boxes take a drop, in rows of 9, 18 px apart. */
    @Test
    void screenBoxesAndJeiTargets() {
        List<LaserFilter.Box> all = LaserFilter.allBoxes(100, 50);
        assertEquals(27, all.size());
        assertEquals(new LaserFilter.Box(0, 100, 50), all.get(0));
        assertEquals(new LaserFilter.Box(9, 100, 68), all.get(9), "second row");
        assertEquals(new LaserFilter.Box(26, 100 + 8 * 18, 50 + 2 * 18), all.get(26));
        for (int tier = 0; tier < 4; tier++) {
            List<LaserFilter.Box> t = LaserFilter.boxes(tier, 100, 50);
            assertEquals(LaserFilter.slots(tier), t.size(), "JEI targets on tier " + tier);
            assertEquals(Set.copyOf(all.subList(0, LaserFilter.slots(tier))), Set.copyOf(t));
        }
        assertEquals(0, LaserFilter.boxAt(100, 50, 100, 50));
        assertEquals(10, LaserFilter.boxAt(100, 50, 100 + 18 + 17, 50 + 18));
        assertEquals(-1, LaserFilter.boxAt(100, 50, 99, 50));
        assertEquals(-1, LaserFilter.boxAt(100, 50, 100 + 9 * 18, 50), "right of the last column");
        assertEquals(-1, LaserFilter.boxAt(100, 50, 100, 50 + 3 * 18), "under the last row");
        assertTrue(all.get(0).contains(117.9, 67.9));
        assertFalse(all.get(0).contains(118, 50));
    }
}
