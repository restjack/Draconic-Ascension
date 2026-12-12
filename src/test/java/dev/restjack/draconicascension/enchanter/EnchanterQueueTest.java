package dev.restjack.draconicascension.enchanter;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** #435: the Enchanter's job list: building it, saving it, how high Auto goes, and the price over the whole list. */
class EnchanterQueueTest {
    private static final EnchanterLogic.Tuning U = EnchanterLogic.Tuning.DEFAULT;

    private static EnchanterQueue list(Object... idLevel) {
        EnchanterQueue q = EnchanterQueue.EMPTY;
        for (int i = 0; i < idLevel.length; i += 2) q = q.with((String) idLevel[i], (Integer) idLevel[i + 1]);
        return q;
    }

    @Test
    void addChangeRemoveKeepOrder() {
        EnchanterQueue q = list("minecraft:sharpness", 5, "minecraft:unbreaking", 3, "minecraft:looting", 3);
        assertEquals("minecraft:sharpness=5,minecraft:unbreaking=3,minecraft:looting=3", q.encode());
        EnchanterQueue changed = q.with("MINECRAFT:Unbreaking", 2);
        assertEquals("minecraft:sharpness=5,minecraft:unbreaking=2,minecraft:looting=3", changed.encode(), "a level change stays in place");
        assertSame(changed, changed.with("minecraft:unbreaking", 2), "nothing changed: the same list");
        assertEquals("minecraft:sharpness=5,minecraft:looting=3", changed.without(1).encode());
        assertSame(q, q.without(7), "no such entry");
        assertSame(q, q.with("", 3), "no id");
        assertSame(q, q.with("minecraft:smite", 0), "no level");
        assertEquals(255, q.with("minecraft:smite", 999).entries().get(3).level(), "held to the game's top");
    }

    @Test
    void fullListTakesNoMore() {
        EnchanterQueue q = EnchanterQueue.EMPTY;
        for (int i = 0; i < EnchanterQueue.MAX; i++) q = q.with("mod:e" + i, 1);
        assertTrue(q.full());
        assertSame(q, q.with("mod:extra", 1), "full: nothing added");
        assertNotSame(q, q.with("mod:e0", 2), "full: a level change still works");
    }

    @Test
    void saveTextRoundTrip() {
        EnchanterQueue q = list("minecraft:sharpness", 5, "minecraft:unbreaking", 3);
        assertEquals(q, EnchanterQueue.decode(q.encode()));
        assertEquals(EnchanterQueue.EMPTY, EnchanterQueue.decode(""));
        assertEquals(EnchanterQueue.EMPTY, EnchanterQueue.decode(null));
        assertEquals("minecraft:sharpness=5", EnchanterQueue.decode("minecraft:sharpness=5,bad,=3,x=y,minecraft:smite=0").encode(), "bad parts skipped");
        assertEquals("a:b=2", EnchanterQueue.decode("a:b=1,a:b=2").encode(), "one entry per id");
    }

    /** Auto goes up to the wanted level, but never above the learned level nor the cap; 0 = skip. */
    @Test
    void targetLevel() {
        assertEquals(5, EnchanterQueue.target(5, 0, 5, 7));
        assertEquals(3, EnchanterQueue.target(5, 1, 3, 7), "learned only up to III");
        assertEquals(6, EnchanterQueue.target(9, 0, 9, 6), "the tier's cap");
        assertEquals(0, EnchanterQueue.target(5, 0, 0, 7), "not learned: skipped");
        assertEquals(0, EnchanterQueue.target(5, 5, 5, 7), "already at the level");
        assertEquals(0, EnchanterQueue.target(5, 4, 3, 7), "learned below what the item has");
    }

    private static final Map<String, EnchanterQueue.Info> INFO = Map.of(
            "minecraft:sharpness", new EnchanterQueue.Info(5, 1, 7, true),
            "minecraft:smite", new EnchanterQueue.Info(5, 2, 7, true),
            "minecraft:unbreaking", new EnchanterQueue.Info(3, 2, 5, true),
            "minecraft:efficiency", new EnchanterQueue.Info(5, 1, 7, false));
    private static final Set<String> DAMAGE = Set.of("minecraft:sharpness", "minecraft:smite");

    private static EnchanterQueue.Plan plan(EnchanterQueue q, Map<String, Integer> on, EnchanterLibrary lib) {
        return q.plan(U, on, lib, INFO::get, (a, b) -> DAMAGE.contains(a) && DAMAGE.contains(b));
    }

    /**
     * The price over the list: each step at the learned price (no XP), and the work cost of the steps before it, so the
     * list in order costs exactly the sum of the steps the Enchanter will run one after another.
     */
    @Test
    void priceOverTheList() {
        EnchanterLibrary lib = EnchanterLibrary.of(Map.of("minecraft:sharpness", 5, "minecraft:unbreaking", 3, "minecraft:smite", 5));
        EnchanterQueue q = list("minecraft:sharpness", 5, "minecraft:unbreaking", 3);
        EnchanterQueue.Plan p = plan(q, Map.of(), lib);
        assertEquals(2, p.steps().size());
        EnchanterLogic.Cost first = EnchanterLogic.enchantCost(U, 0, 5, 5, 1, 5, 0);
        EnchanterLogic.Cost second = EnchanterLogic.enchantCost(U, 0, 3, 3, 2, 3, 1); // Sharpness is on it now: work cost
        assertEquals(first, p.steps().get(0).cost());
        assertEquals(second, p.steps().get(1).cost());
        assertEquals(first.plus(second), p.total());
        assertEquals(0L, p.total().xp(), "automation never takes XP");
        assertTrue(second.op() > EnchanterLogic.enchantCost(U, 0, 3, 3, 2, 3, 0).op(), "the earlier step adds the work cost");
    }

    @Test
    void stepsThatDoNotFitAreSkipped() {
        EnchanterLibrary lib = EnchanterLibrary.of(Map.of("minecraft:sharpness", 5, "minecraft:smite", 5, "minecraft:efficiency", 5,
                "minecraft:unbreaking", 1));
        EnchanterQueue q = list("minecraft:sharpness", 5, "minecraft:smite", 5, "minecraft:efficiency", 5, "minecraft:unbreaking", 3,
                "minecraft:looting", 3, "minecraft:fire_aspect", 2);
        EnchanterQueue.Plan p = plan(q, Map.of("minecraft:unbreaking", 1), lib);
        assertEquals(List.of("minecraft:sharpness"), p.steps().stream().map(EnchanterQueue.Step::id).toList());
        assertEquals(EnchanterQueue.Skip.CONFLICT, p.skipped().get("minecraft:smite"), "clashes with the Sharpness just added");
        assertEquals(EnchanterQueue.Skip.NOT_SUPPORTED, p.skipped().get("minecraft:efficiency"), "the item can't hold it");
        assertEquals(EnchanterQueue.Skip.NOT_LEARNED, p.skipped().get("minecraft:unbreaking"), "learned only up to the level it has");
        assertEquals(EnchanterQueue.Skip.UNKNOWN, p.skipped().get("minecraft:looting"), "no such enchantment here");
        assertEquals(EnchanterQueue.Skip.UNKNOWN, p.skipped().get("minecraft:fire_aspect"));
        assertEquals(EnchanterQueue.Skip.DONE, plan(list("minecraft:sharpness", 3), Map.of("minecraft:sharpness", 4), lib).skipped()
                .get("minecraft:sharpness"), "already at (or past) the level");
        assertTrue(plan(EnchanterQueue.EMPTY, Map.of(), lib).empty(), "an empty list does nothing");
    }

    @Test
    void partlyLearnedGoesAsHighAsLearned() {
        EnchanterLibrary lib = EnchanterLibrary.of(Map.of("minecraft:sharpness", 3));
        EnchanterQueue.Plan p = plan(list("minecraft:sharpness", 5), Map.of("minecraft:sharpness", 1), lib);
        assertEquals(1, p.steps().size());
        assertEquals(1, p.steps().get(0).from());
        assertEquals(3, p.steps().get(0).to());
        assertEquals(0L, p.total().xp());
    }
}
