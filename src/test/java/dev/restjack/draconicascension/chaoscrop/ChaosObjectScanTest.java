package dev.restjack.draconicascension.chaoscrop;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** H1 follow-up: recipes the codec can't write are checked by their fields. */
class ChaosObjectScanTest {
    private static final String SEEDS = ChaosRecipeFilter.SEEDS;
    private static final String ESSENCE = ChaosRecipeFilter.ESSENCE;

    /** Stands in for an item stack: a leaf with an id. */
    record Stack(String id, int count) {}

    /** Stands in for a registry or tag: never opened. */
    record Tag(List<Stack> members) {}

    /** Stands in for a holder: looked through to its value. */
    record Ref(Object value) {}

    static final class ComputedRecipe {
        private final Stack input;
        private final Optional<List<Stack>> outputs;

        ComputedRecipe(Stack input, Stack... outputs) {
            this.input = input;
            this.outputs = Optional.of(List.of(outputs));
        }
    }

    static final class Crop {
        final Stack seed;
        final Ref essence;

        Crop(String seed, String essence) {
            this.seed = new Stack(seed, 1);
            this.essence = new Ref(new Stack(essence, 1));
        }
    }

    static final class FarmerLike {
        final Crop crop;
        final Tag soil;

        FarmerLike(Crop crop, Tag soil) {
            this.crop = crop;
            this.soil = soil;
        }
    }

    private static ChaosObjectScan.Result scan(Object o) {
        return ChaosObjectScan.scan(o, x -> x instanceof Ref r ? r.value() : x, x -> x instanceof Stack s ? s.id() : x instanceof String s ? s : null,
                x -> x instanceof Tag);
    }

    @Test
    void essenceInAnOutputFieldIsFound() {
        ChaosObjectScan.Result r = scan(new ComputedRecipe(new Stack("minecraft:dirt", 1), new Stack(ESSENCE, 2)));
        assertTrue(r.remove());
        assertTrue(r.complete());
    }

    @Test
    void essenceAsAnInputIsKept() {
        assertFalse(scan(new ComputedRecipe(new Stack(ESSENCE, 1), new Stack("somemod:chaos_rod", 1))).remove());
    }

    @Test
    void seedsAnywhereAreFoundThroughHoldersAndNestedObjects() {
        assertTrue(scan(new FarmerLike(new Crop(SEEDS, ESSENCE), null)).seeds());
        assertFalse(scan(new FarmerLike(new Crop("mysticalagriculture:iron_seeds", "mysticalagriculture:iron_essence"), null)).remove());
    }

    @Test
    void tagsAndBigTablesAreNotOpened() {
        Tag seedsTag = new Tag(List.of(new Stack(SEEDS, 1)));
        assertFalse(scan(new FarmerLike(new Crop("minecraft:wheat_seeds", "minecraft:wheat"), seedsTag)).remove());
        List<Object> table = new ArrayList<>();
        for (int i = 0; i < ChaosObjectScan.MAX_COLLECTION; i++) table.add("somemod:crop_" + i);
        table.add(SEEDS);
        assertFalse(scan(Map.of("crops", table)).remove());
    }

    @Test
    void outputNames() {
        for (String n : List.of("result", "output", "outputs", "drops", "secondaryOutput", "resultItem", "product"))
            assertTrue(ChaosObjectScan.isOutputName(n), n);
        for (String n : List.of("input", "ingredient", "seed", "soil", "catalyst"))
            assertFalse(ChaosObjectScan.isOutputName(n), n);
    }

    @Test
    void cyclesAndNodeLimitEnd() {
        List<Object> self = new ArrayList<>();
        self.add(self);
        assertTrue(scan(self).complete());
        Object deep = new Stack(SEEDS, 1);
        for (int i = 0; i < ChaosObjectScan.MAX_DEPTH + 2; i++) deep = List.of(deep);
        assertFalse(scan(deep).seeds(), "past the depth limit");
    }
}
