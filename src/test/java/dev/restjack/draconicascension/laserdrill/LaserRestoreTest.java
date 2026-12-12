package dev.restjack.draconicascension.laserdrill;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.restjack.draconicascension.laserdrill.LaserRestore.*;
import static org.junit.jupiter.api.Assertions.*;

/** #437 part 1: the Restore module's plain rules. */
class LaserRestoreTest {
    @Test
    void fillsOnlyAirWhereTheSeedWasSolid() {
        assertTrue(fills(Now.AIR, Seed.SOLID, false));
        for (Now now : Now.values())
            for (Seed seed : Seed.values())
                for (boolean guarded : new boolean[]{false, true})
                    assertEquals(now == Now.AIR && seed == Seed.SOLID && !guarded, fills(now, seed, guarded), now + " " + seed + " " + guarded);
        assertFalse(fills(Now.AIR, Seed.UNKNOWN, false), "not sure: nothing is filled");
        assertFalse(fills(Now.AIR, Seed.OPEN, false), "never a seed cave or the air above the land");
        assertFalse(fills(Now.FLUID, Seed.SOLID, false), "never over water or lava");
        assertFalse(fills(Now.BLOCK, Seed.SOLID, false), "never replaces a block");
        assertFalse(fills(Now.AIR, Seed.SOLID, true), "never in a structure or a claim");
    }

    @Test
    void whatGoesDown() {
        assertEquals(Put.GRASS, put(DIRT_STONE, true, false, 0));
        assertEquals(Put.DIRT, put(DIRT_STONE, false, false, 0), "a top that was not grass gets dirt");
        for (int d = 1; d <= DIRT_DEPTH; d++) assertEquals(Put.DIRT, put(DIRT_STONE, true, false, d));
        assertEquals(Put.STONE, put(DIRT_STONE, true, false, DIRT_DEPTH + 1));
        assertEquals(Put.STONE, put(DIRT_STONE, false, true, 40), "an ore's spot gets stone in Dirt and stone too");
        assertEquals(Put.ORIGINAL, put(ORIGINAL, false, false, 9));
        assertEquals(Put.ORE_STONE, put(ORIGINAL, false, true, 9), "ores never come back");
        assertEquals(Put.ORE_STONE, put(ORIGINAL, true, true, 0));
        assertEquals("minecraft:stone", oreStone("iron_ore"));
        assertEquals("minecraft:deepslate", oreStone("deepslate_diamond_ore"));
        assertEquals("minecraft:netherrack", oreStone("nether_gold_ore"));
        assertEquals("minecraft:stone", oreStone("raw_copper_block"));
    }

    @Test
    void materials() {
        assertEquals(MATERIALS, MATERIAL_KEYS.length);
        assertEquals(ORIGINAL, stepMaterial(DIRT_STONE, 1));
        assertEquals(DIRT_STONE, stepMaterial(ORIGINAL, 1), "wraps");
        assertEquals(ORIGINAL, stepMaterial(DIRT_STONE, -1));
        assertEquals(DIRT_STONE, material(-1));
        assertEquals(DIRT_STONE, material(MATERIALS));
        assertEquals(DIRT_STONE, new Settings(7).clamped().material(), "a bad stored number reads as the default");
        assertEquals(DIRT_STONE, Settings.DEFAULT.material());
    }

    @Test
    void seedCheck() {
        assertEquals(0, compare(64, 64));
        assertEquals(0, compare(64 + SLACK, 64), "snow and paths agree");
        assertEquals(0, compare(64 - SLACK, 64));
        assertEquals(1, compare(64 + SLACK + 1, 64));
        assertEquals(-1, compare(50, 64), "dug down");
        assertEquals(Verdict.OK, verdict(MIN_AGREE, 0));
        assertEquals(Verdict.UNSURE, verdict(MIN_AGREE - 1, 0), "too few to tell");
        assertEquals(Verdict.UNSURE, verdict(0, 0));
        assertEquals(Verdict.MISMATCH, verdict(20, 6), "more than one higher in five");
        assertEquals(Verdict.OK, verdict(20, 5));
        assertEquals(Verdict.MISMATCH, verdict(0, 1), "land the seed never had");
    }

    @Test
    void whereAndHowFast() {
        assertEquals(1, perTick(0));
        assertEquals(9, perTick(4));
        assertEquals(1, perTick(-3));
        assertArrayEquals(new int[]{64 - 1 - DOWN, 64 + UP}, window(64, 1, -64, 319));
        assertArrayEquals(new int[]{-64, -64 + UP}, window(-64, 4, -64, 319), "inside the world");
        assertArrayEquals(new int[]{310 - DOWN, 319}, window(310, 0, -64, 319));
        List<int[]> cols = columns(10, -5, 2);
        assertEquals(25, cols.size());
        assertArrayEquals(new int[]{10, -5}, cols.get(0), "nearest first");
        Set<String> seen = new HashSet<>();
        int last = 0;
        for (int[] c : cols) {
            int d = Math.abs(c[0] - 10) + Math.abs(c[1] + 5);
            assertTrue(d >= last, "sorted by distance");
            last = d;
            assertTrue(Math.abs(c[0] - 10) <= 2 && Math.abs(c[1] + 5) <= 2);
            assertTrue(seen.add(c[0] + "," + c[1]), "each column once");
        }
        assertEquals(1, columns(0, 0, 0).size());
        assertArrayEquals(new int[]{5, 6, 3}, centre(5, 5, 3, 0, 1, 0));
    }

    // ------------------------------------------------------------------ 437b

    @Test
    void flowingWaterButNeverASource() {
        assertFalse(fills(Now.FLOWING, Seed.SOLID, false), "off: flowing water is left");
        assertFalse(fills(Now.FLOWING, Seed.SOLID, false, false));
        assertTrue(fills(Now.FLOWING, Seed.SOLID, false, true), "on: flowing water may be filled");
        assertFalse(fills(Now.FLUID, Seed.SOLID, false, true), "a source never");
        assertFalse(fills(Now.FLOWING, Seed.OPEN, false, true), "never where the seed had water or air");
        assertFalse(fills(Now.FLOWING, Seed.SOLID, true, true), "never guarded");
        assertFalse(fills(Now.BLOCK, Seed.SOLID, false, true));
        assertTrue(fills(Now.AIR, Seed.SOLID, false, true), "air as before");
    }

    @Test
    void topsoilFillsOnlyTheTopLayers() {
        for (int d = 0; d < 40; d++) assertTrue(inTopsoil(false, 4, d), "off: every depth");
        assertTrue(inTopsoil(true, 4, 0));
        assertTrue(inTopsoil(true, 4, 3));
        assertFalse(inTopsoil(true, 4, 4), "four layers: depth 0 to 3");
        assertFalse(inTopsoil(true, 1, 1));
        assertTrue(inTopsoil(true, 0, 3), "a bad count reads as the default 4");
        assertEquals(TOPSOIL_LAYERS, layers(0));
        assertEquals(TOPSOIL_LAYERS, layers(MAX_LAYERS + 1));
        assertEquals(5, stepLayers(4, 1));
        assertEquals(1, stepLayers(MAX_LAYERS, 1), "wraps");
        assertEquals(MAX_LAYERS, stepLayers(1, -1));
    }

    @Test
    void settingsDefaultsAndPacking() {
        Settings d = Settings.DEFAULT;
        assertEquals(DIRT_STONE, d.material());
        assertFalse(d.topsoil() || d.plants() || d.trees() || d.flowing(), "every 437b option off");
        assertEquals(TOPSOIL_LAYERS, d.layers(), "topsoil's layers default to 4");
        assertEquals(new Settings(ORIGINAL), Settings.unpack(ORIGINAL), "437a's packet (the material alone) reads the same");
        for (int m = 0; m < MATERIALS; m++)
            for (int l = 1; l <= MAX_LAYERS; l++)
                for (int bits = 0; bits < 16; bits++) {
                    Settings s = new Settings(m, (bits & 1) != 0, l, (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0);
                    assertEquals(s, Settings.unpack(s.pack()), s.toString());
                }
        assertEquals(new Settings(DIRT_STONE, false, TOPSOIL_LAYERS, false, false, false), new Settings(9, false, 99, false, false, false).clamped());
    }

    @Test
    void restorePageSteps() {
        Settings s = Settings.DEFAULT;
        assertEquals(ORIGINAL, step(s, OPT_MATERIAL, 1).material());
        assertTrue(step(s, OPT_TOPSOIL, 1).topsoil());
        assertEquals(5, step(s, OPT_LAYERS, 1).layers());
        assertTrue(step(s, OPT_PLANTS, -1).plants(), "a switch flips either way");
        assertTrue(step(s, OPT_TREES, 1).trees());
        assertTrue(step(s, OPT_FLOWING, 1).flowing());
        assertFalse(used(s, OPT_LAYERS), "layers only with topsoil");
        assertTrue(used(step(s, OPT_TOPSOIL, 1), OPT_LAYERS));
        assertFalse(used(s, OPT_TREES), "trees only with plants");
        assertFalse(on(step(s, OPT_TREES, 1), OPT_TREES), "trees without plants are not on");
        assertTrue(on(step(step(s, OPT_TREES, 1), OPT_PLANTS, 1), OPT_TREES));
        assertEquals(OPTIONS, OPTION_KEYS.length);
    }

    @Test
    void plantsBack() {
        for (int x = -50; x < 50; x++) assertEquals(Plant.NONE, plant(false, true, true, x, 7), "plants off: nothing");
        int grass = 0, flowers = 0, trees = 0, none = 0, n = 0;
        for (int x = -60; x < 60; x++)
            for (int z = -60; z < 60; z++) {
                Plant a = plant(true, false, true, x, z);
                assertEquals(a, plant(true, false, true, x, z), "the same each time");
                assertNotEquals(Plant.TREE, a, "no trees with Trees off");
                Plant t = plant(true, true, true, x, z);
                if (t == Plant.TREE) {
                    trees++;
                    assertEquals(0, Math.floorMod(x, TREE_GRID), "trees spaced");
                    assertEquals(0, Math.floorMod(z, TREE_GRID));
                } else assertEquals(a, t, "trees only change the tree spots");
                assertNotEquals(Plant.TREE, plant(true, true, false, x, z), "no tree in a biome without");
                switch (a) {
                    case GRASS -> grass++;
                    case FLOWER -> flowers++;
                    case NONE -> none++;
                    default -> {}
                }
                n++;
            }
        assertTrue(grass > n / 4 && grass < n / 2, "about 40% grass: " + grass);
        assertTrue(flowers > n / 40 && flowers < n / 10, "about 6% flowers: " + flowers);
        assertTrue(none > n / 3, "bare ground too: " + none);
        assertTrue(trees > 0 && trees < n / TREE_GRID / TREE_GRID, "a few trees: " + trees);
    }

    @Test
    void saplingsByBiome() {
        assertEquals("minecraft:oak_sapling", sapling("forest"));
        assertEquals("minecraft:oak_sapling", sapling("plains"));
        assertEquals("minecraft:birch_sapling", sapling("birch_forest"));
        assertEquals("minecraft:spruce_sapling", sapling("taiga"));
        assertEquals("minecraft:spruce_sapling", sapling("snowy_taiga"));
        assertEquals("minecraft:jungle_sapling", sapling("sparse_jungle"));
        assertEquals("minecraft:acacia_sapling", sapling("savanna_plateau"));
        assertEquals("minecraft:cherry_sapling", sapling("cherry_grove"));
        assertEquals("minecraft:mangrove_propagule", sapling("mangrove_swamp"));
        assertNull(sapling("dark_forest"), "dark oaks need four saplings");
        assertNull(sapling("pale_garden"));
        assertNull(sapling("desert"));
        assertNull(sapling("deep_ocean"));
        assertNull(sapling("swamp"));
        assertNull(sapling("jagged_peaks"));
    }

    // ------------------------------------------------------------------ 437c

    @Test
    void mineOresOptionPacksAndSteps() {
        assertFalse(Settings.DEFAULT.mine(), "Mine ores is off by default");
        assertFalse(new Settings(ORIGINAL, true, 3, true, true, true).mine(), "437b's settings: Mine ores off");
        for (int bits = 0; bits < 32; bits++) {
            Settings s = new Settings(bits & 1, (bits & 2) != 0, 5, (bits & 4) != 0, (bits & 8) != 0, (bits & 16) != 0, true);
            assertEquals(s, Settings.unpack(s.pack()), s.toString());
            assertTrue(Settings.unpack(s.pack()).mine());
        }
        assertTrue(step(Settings.DEFAULT, OPT_MINE, 1).mine());
        assertTrue(on(step(Settings.DEFAULT, OPT_MINE, -1), OPT_MINE));
        assertTrue(used(Settings.DEFAULT, OPT_MINE));
        Settings all = new Settings(ORIGINAL, true, 2, true, true, true, true);
        for (int o = 0; o < OPTIONS; o++)
            if (o != OPT_MINE && o != OPT_LAYERS && o != OPT_MATERIAL) assertTrue(step(all, o, 1).mine(), "stepping another slice keeps Mine ores: " + o);
        assertEquals("mine", OPTION_KEYS[OPT_MINE]);
    }

    @Test
    void tierTable() {
        // Wyvern: Dirt & stone, Topsoil, Mine ores; Draconic adds Original and Plants; Chaotic adds Flowing water
        for (int o : new int[]{OPT_TOPSOIL, OPT_LAYERS, OPT_MINE}) assertTrue(allowed(WYVERN, false, o), "Wyvern: " + OPTION_KEYS[o]);
        for (int o : new int[]{OPT_MATERIAL, OPT_PLANTS, OPT_TREES, OPT_FLOWING}) assertFalse(allowed(WYVERN, false, o), "not Wyvern: " + OPTION_KEYS[o]);
        for (int o : new int[]{OPT_MATERIAL, OPT_PLANTS, OPT_TREES}) assertTrue(allowed(DRACONIC, false, o), "Draconic: " + OPTION_KEYS[o]);
        assertFalse(allowed(DRACONIC, false, OPT_FLOWING));
        for (int o = 0; o < OPTIONS; o++) {
            assertTrue(allowed(CHAOTIC, false, o), "Chaotic: everything " + OPTION_KEYS[o]);
            assertTrue(allowed(0, true, o), "the Creative drill: everything");
        }
        Settings all = new Settings(ORIGINAL, true, 2, true, true, true, true);
        assertEquals(new Settings(DIRT_STONE, true, 2, false, false, false, true), gate(all, WYVERN, false));
        assertEquals(new Settings(ORIGINAL, true, 2, true, true, false, true), gate(all, DRACONIC, false));
        assertEquals(all, gate(all, CHAOTIC, false));
        assertEquals(all, gate(all, WYVERN, true));
        // a packet can't switch a locked option on; the saved value stays
        assertEquals(Settings.DEFAULT, keepLocked(Settings.DEFAULT, new Settings(ORIGINAL, false, 4, true, true, true), WYVERN, false));
        Settings saved = new Settings(ORIGINAL, false, 4, true, false, false);
        Settings next = keepLocked(saved, step(saved, OPT_TOPSOIL, 1), WYVERN, false);
        assertTrue(next.topsoil() && next.material() == ORIGINAL && next.plants(), "an allowed change goes through, locked ones keep what they had");
        assertTrue(keepLocked(Settings.DEFAULT, step(Settings.DEFAULT, OPT_FLOWING, 1), CHAOTIC, false).flowing());
    }

    @Test
    void wyvernSmallGrid() {
        assertEquals(WYVERN_WIDTH / 2, radius(4, WYVERN, false), "Wyvern: at most 3x3");
        assertEquals(0, radius(0, WYVERN, false));
        assertEquals(3, radius(3, DRACONIC, false), "Draconic: the drill's own");
        assertEquals(7, radius(7, CHAOTIC, true), "the Creative drill: its own");
        assertEquals(0, radius(-1, CHAOTIC, false));
    }

    @Test
    void originalCostsMore() {
        assertEquals(100, blockCost(100, DIRT_STONE, ORIGINAL_PERCENT), "Dirt & stone: the restore energy");
        assertEquals(200, blockCost(100, ORIGINAL, ORIGINAL_PERCENT), "Original: twice by default");
        assertEquals(350, blockCost(100, ORIGINAL, 350));
        assertEquals(100, blockCost(100, ORIGINAL, 10), "never cheaper than Dirt & stone");
        assertEquals(100 * MAX_ORIGINAL_PERCENT / 100, blockCost(100, ORIGINAL, Integer.MAX_VALUE));
        assertEquals(0, blockCost(0, ORIGINAL, 300), "free stays free");
    }

    @Test
    void fillerStore() {
        Store st = Store.EMPTY;
        assertEquals(0, st.total());
        assertEquals(STORE_CAP, st.room(STORE_CAP));
        st = st.plus("minecraft:dirt", 10).plus("minecraft:cobblestone", 5).plus("minecraft:diamond", 3).plus("minecraft:dirt", 2);
        assertEquals(12, st.count("minecraft:dirt"));
        assertEquals(5, st.count("minecraft:cobblestone"));
        assertEquals(0, st.count("minecraft:diamond"), "only dirt and stone are kept");
        assertEquals(17, st.total());
        assertEquals(3, st.room(20));
        assertEquals(0, st.room(10), "over the cap: no room");
        Store one = st.minusOne("minecraft:cobblestone");
        assertEquals(4, one.count("minecraft:cobblestone"));
        assertNull(st.minusOne("minecraft:stone"), "none to take");
        Store last = new Store(java.util.Map.of("minecraft:stone", 1)).minusOne("minecraft:stone");
        assertEquals(Store.EMPTY, last, "the last one taken: empty");
        assertEquals(new Store(java.util.Map.of("minecraft:dirt", 3)), new Store(java.util.Map.of("minecraft:dirt", 3, "mod:thing", 4, "minecraft:stone", 0)),
                "unknown ids and empty counts are dropped");
        for (String id : STORE_ITEMS) assertTrue(storable(id), id);
        assertFalse(storable("minecraft:iron_ore"));
    }
}
