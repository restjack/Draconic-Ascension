package dev.restjack.draconicascension.enchanter;

import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.restjack.draconicascension.enchanter.EnchanterLogic.*;
import static org.junit.jupiter.api.Assertions.*;

/** #422: the Draconic Enchanter's caps, costs, blocklist and book merge levels. */
class EnchanterLogicTest {
    private static final Tuning D = Tuning.DEFAULT;

    private static Tuning with(boolean treasure, boolean single, List<String> blocked) {
        return new Tuning(D.bonus(), D.buffer(), D.input(), D.opPerUnit(), D.xpPerUnit(), D.steep(), D.mergePercent(), treasure, single, blocked);
    }

    @Test
    void capsByTier() {
        // Sharpness (max 5): Wyvern V, Draconic VI, Chaotic VII
        assertEquals(5, cap(D, WYVERN, 5, false, false));
        assertEquals(6, cap(D, DRACONIC, 5, false, false));
        assertEquals(7, cap(D, CHAOTIC, 5, false, false));
        // a bad tier index is held to Wyvern .. Chaotic
        assertEquals(7, cap(D, 9, 5, false, false));
        assertEquals(5, cap(D, -1, 5, false, false));
        // the config's levels above max
        Tuning big = new Tuning(new int[]{1, 3, 10}, D.buffer(), D.input(), 1, 1, 4, 50, false, false, List.of());
        assertEquals(6, cap(big, WYVERN, 5, false, false));
        assertEquals(15, cap(big, CHAOTIC, 5, false, false));
        // never past the game's 255
        assertEquals(GAME_MAX, cap(big, CHAOTIC, 250, false, false));
    }

    @Test
    void blockedTreasureAndOneLevelStayAtVanillaMax() {
        assertEquals(3, cap(D, CHAOTIC, 3, true, false), "blocked (Fortune III)");
        assertEquals(1, cap(D, CHAOTIC, 1, false, true), "treasure while off (Mending)");
        assertEquals(1, cap(D, CHAOTIC, 1, false, false), "one-level (Silk Touch)");
        assertEquals(3, cap(with(false, true, List.of()), CHAOTIC, 1, false, false), "one-level when raiseSingleLevel");
        assertEquals(5, cap(with(true, false, List.of()), CHAOTIC, 3, false, true), "treasure when allowed (Swift Sneak III)");
        assertEquals(3, cap(with(true, false, List.of()), CHAOTIC, 3, true, true), "blocked wins over allowTreasure");
        assertFalse(pickable(D, true, false), "treasure is not offered by default");
        assertTrue(pickable(with(true, false, List.of()), true, false));
        assertFalse(pickable(with(true, false, List.of()), true, true), "curses never");
        assertTrue(pickable(D, false, false));
    }

    @Test
    void blocklistDefaultsAndMatching() {
        for (String id : List.of("minecraft:fortune", "minecraft:looting", "minecraft:mending"))
            assertTrue(blocked(D.blocked(), id), id);
        assertFalse(blocked(D.blocked(), "minecraft:sharpness"));
        assertTrue(blocked(List.of("Minecraft:Fortune"), "minecraft:fortune"), "case does not matter");
        assertTrue(blocked(List.of("fortune"), "minecraft:fortune"), "a bare name is minecraft's");
        assertTrue(blocked(List.of("somemod:*"), "somemod:zap"), "a whole mod");
        assertFalse(blocked(List.of("somemod:*"), "othermod:zap"));
        assertFalse(blocked(List.of("", "  "), "minecraft:fortune"), "blank entries match nothing");
    }

    @Test
    void costsUpToVanillaAreLinear() {
        // Sharpness I..V on a bare sword: 1 + 2 + 3 + 4 + 5 = 15 units
        assertEquals(15, unitsBetween(D, 0, 5, 5, 1));
        assertEquals(new Cost(15 * D.opPerUnit(), 15 * D.xpPerUnit()), enchantCost(D, 0, 5, 5, 1));
        // the anvil weight scales it (Unbreaking: anvil cost 2)
        assertEquals(2 * (1 + 2 + 3), unitsBetween(D, 0, 3, 3, 2));
        // only the levels gained are paid
        assertEquals(4 + 5, unitsBetween(D, 3, 5, 5, 1));
        assertEquals(0, unitsBetween(D, 5, 5, 5, 1));
        assertEquals(0, unitsBetween(D, 5, 3, 5, 1));
    }

    @Test
    void costsAboveVanillaAreSteep() {
        // VI = 6 x 4, VII = 7 x 16
        assertEquals(6 * 4, units(D, 6, 5, 1));
        assertEquals(7 * 16, units(D, 7, 5, 1));
        assertTrue(units(D, 6, 5, 1) > 4 * units(D, 5, 5, 1), "the first level above max costs far more than the max");
        Cost vi = enchantCost(D, 5, 6, 5, 1), vii = enchantCost(D, 6, 7, 5, 1);
        assertTrue(vii.op() > 4 * vi.op() && vii.xp() > 4 * vi.xp());
        // steepFactor 1: no extra
        Tuning flat = new Tuning(D.bonus(), D.buffer(), D.input(), 10, 1, 1, 100, false, false, List.of());
        assertEquals(6, units(flat, 6, 5, 1));
        // huge numbers saturate, never go negative
        Tuning huge = new Tuning(new int[]{10, 10, 10}, D.buffer(), D.input(), Long.MAX_VALUE / 4, 1_000_000, 100, 1000, true, true, List.of());
        Cost c = enchantCost(huge, 0, 255, 245, 8);
        assertEquals(Long.MAX_VALUE, c.op());
        assertTrue(c.xp() > 0);
    }

    @Test
    void defaultsFitTheBuffers() {
        // the dearest step each tier offers on a common enchantment fits that tier's buffer
        assertTrue(enchantCost(D, 0, 5, 5, 1).op() <= D.buffer()[WYVERN], "Sharpness V on Wyvern");
        assertTrue(enchantCost(D, 5, 6, 5, 1).op() <= D.buffer()[DRACONIC], "Sharpness VI on Draconic");
        assertTrue(enchantCost(D, 6, 7, 5, 1).op() <= D.buffer()[CHAOTIC], "Sharpness VII on Chaotic");
        assertTrue(enchantCost(D, 4, 5, 3, 4).op() <= D.buffer()[CHAOTIC], "Thorns V on Chaotic");
    }

    @Test
    void mergeLevels() {
        assertEquals(6, mergedLevel(5, 5, 7), "two V make VI on Chaotic");
        assertEquals(5, mergedLevel(5, 5, 5), "held at the Wyvern cap");
        assertEquals(5, mergedLevel(3, 5, 7), "different levels: the higher");
        assertEquals(5, mergedLevel(5, 3, 7), "a lower book changes nothing");
        assertEquals(6, mergedLevel(0, 6, 6), "onto a bare item");
        assertEquals(6, mergedLevel(0, 9, 6), "a book above the cap gives the cap");
        assertEquals(8, mergedLevel(8, 8, 6), "never lowers the target");
        assertEquals(8, mergedLevel(7, 7, 8), "two VII make VIII when the cap allows");
    }

    @Test
    void mergeCostsAreAPercent() {
        Cost full = enchantCost(D, 5, 6, 5, 1), half = mergeCost(D, 5, 6, 5, 1);
        assertEquals((full.op() * D.mergePercent() + 99) / 100, half.op());
        assertEquals((full.xp() * D.mergePercent() + 99) / 100, half.xp());
        Tuning free = new Tuning(D.bonus(), D.buffer(), D.input(), D.opPerUnit(), D.xpPerUnit(), D.steep(), 0, false, false, List.of());
        assertEquals(Cost.NONE, mergeCost(free, 5, 6, 5, 1));
        assertEquals(new Cost(3, 1), price(new Tuning(D.bonus(), D.buffer(), D.input(), 5, 1, 4, 50, false, false, List.of()), 1, 50),
                "rounded up");
    }
}
