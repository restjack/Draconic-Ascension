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

    // ------------------------------------------------------------------ #438: area restore

    @Test
    void areaSettingAndTier() {
        Settings on = Settings.DEFAULT.withArea(true);
        assertTrue(on.area());
        assertEquals(on, Settings.unpack(on.pack()), "Area survives the packet");
        assertFalse(Settings.unpack(Settings.DEFAULT.pack()).area(), "off by default");
        assertFalse(new Settings(ORIGINAL, true, 3, true, true, true, true).area(), "437c's settings: Area off");
        assertTrue(step(Settings.DEFAULT, OPT_AREA, 1).area());
        assertTrue(on(on, OPT_AREA) && used(on, OPT_AREA));
        assertEquals("area", OPTION_KEYS[OPT_AREA]);
        assertEquals(OPTIONS, OPTION_KEYS.length);
        for (int o = 0; o < OPTIONS; o++) if (o != OPT_AREA && o != OPT_MATERIAL && o != OPT_LAYERS) assertTrue(step(on, o, 1).area(), "another slice keeps Area: " + o);
        assertEquals(CHAOTIC, needs(OPT_AREA), "Chaotic and up");
        assertFalse(gate(on, DRACONIC, false).area(), "locked on Draconic");
        assertTrue(gate(on, CHAOTIC, false).area());
        assertTrue(gate(on, WYVERN, true).area(), "the Creative drill");
        assertFalse(keepLocked(Settings.DEFAULT, on, DRACONIC, false).area(), "a packet can't switch it on below Chaotic");
        assertTrue(keepLocked(on, Settings.DEFAULT, DRACONIC, false).area(), "the saved value stays");
    }

    // ------------------------------------------------------------------ #479: Keep fill

    /** #479: Keep fill is off by default (old drills and packets read off), survives the packet, any tier may use it, other options keep it. */
    @Test
    void keepFillSetting() {
        assertFalse(Settings.DEFAULT.keep(), "off by default");
        assertFalse(Settings.unpack(Settings.DEFAULT.pack()).keep());
        assertFalse(new Settings(ORIGINAL, true, 3, true, true, true, true, true).keep(), "#438's settings: Keep fill off");
        assertFalse(Settings.unpack(new Settings(ORIGINAL, true, 3, true, true, true, true, true).pack()).keep(), "an old packet: off");
        Settings on = Settings.DEFAULT.withKeep(true);
        assertEquals(on, Settings.unpack(on.pack()), "Keep fill survives the packet");
        Settings all = new Settings(ORIGINAL, true, 3, true, true, true, true, true, true);
        assertEquals(all, Settings.unpack(all.pack()), "with every other option");
        assertTrue(step(Settings.DEFAULT, OPT_KEEP, 1).keep());
        assertFalse(step(on, OPT_KEEP, -1).keep(), "a switch flips either way");
        assertTrue(on(on, OPT_KEEP) && used(Settings.DEFAULT, OPT_KEEP));
        assertEquals("keep", OPTION_KEYS[OPT_KEEP]);
        assertEquals(OPTIONS, OPTION_KEYS.length);
        for (int o = 0; o < OPTIONS; o++) if (o != OPT_KEEP) assertTrue(step(on, o, 1).keep(), "another option keeps Keep fill: " + OPTION_KEYS[o]);
        assertFalse(step(on, OPT_KEEP, 1).area() || step(on, OPT_KEEP, 1).mine(), "Keep fill changes nothing else");
        assertEquals(WYVERN, needs(OPT_KEEP), "every drill the module fits");
        assertTrue(gate(on, WYVERN, false).keep());
        assertTrue(keepLocked(Settings.DEFAULT, on, WYVERN, false).keep(), "a Wyvern drill's packet may switch it on");
        assertFalse(keepLocked(on, Settings.DEFAULT, WYVERN, false).keep(), "and off");
    }

    /** #479: the store keeps every item Dirt and stone's surface ways use (so Keep fill keeps what a restore in that biome needs), and nothing rare. */
    @Test
    void storeKeepsTheSurfaceBlocks() {
        List<String> seeds = new java.util.ArrayList<>(List.of("sand", "red_sand", "sandstone", "red_sandstone", "terracotta", "gravel", "snow_block",
                "clay", "mud", "calcite", "powder_snow", "mycelium", "podzol", "coarse_dirt"));
        for (String c : new String[]{"white", "orange", "yellow", "brown", "red", "light_gray"}) seeds.add(c + "_terracotta");
        for (String seed : seeds) {
            List<Way> ways = surfaceWays("minecraft:" + seed);
            assertFalse(ways.isEmpty(), seed);
            for (Way w : ways) assertTrue(storable(w.item()), seed + ": " + w.item());
        }
        for (String id : List.of("minecraft:dirt", "minecraft:grass_block", "minecraft:stone", "minecraft:cobblestone", "minecraft:deepslate",
                "minecraft:cobbled_deepslate")) assertTrue(storable(id), id);
        for (String id : List.of("minecraft:iron_ore", "minecraft:diamond", "minecraft:ice", "minecraft:clay_ball", "minecraft:snowball", "minecraft:flint",
                "minecraft:blue_terracotta", "minecraft:glass")) assertFalse(storable(id), id);
        assertEquals(STORE_ITEMS.size(), new java.util.HashSet<>(STORE_ITEMS).size(), "no item twice");
        assertTrue(STORE_ITEMS.size() <= 64, "the store's packet map has room");
        Store st = Store.EMPTY.plus("minecraft:sand", 5).plus("minecraft:red_terracotta", 2);
        assertEquals(7, st.total());
        assertEquals(st, new Store(st.counts()), "kept when read back");
        assertEquals(2, st.minus("minecraft:sand", 3).count("minecraft:sand"), "#479: Undo takes some out");
        assertEquals(Store.EMPTY.plus("minecraft:red_terracotta", 2), st.minus("minecraft:sand", 99), "never below none");
        assertEquals(st, st.minus("minecraft:dirt", 4), "none to take: unchanged");
    }

    @Test
    void areaBoxAndChunks() {
        Corner a = new Corner(-3, 60, 5), b = new Corner(28, 70, 20);
        assertEquals(32, side(a, b), "x: -3 to 28");
        assertTrue(fits(a, b, 32));
        assertFalse(fits(a, b, 31));
        Area job = Area.start("minecraft:overworld", b, a, 7);
        assertTrue(job.running() && !job.finished());
        assertEquals(32 * 16, job.total());
        assertEquals(-3, job.minX());
        assertEquals(70, job.maxY());
        // chunks row by row: x -1 to 1, z 0 to 1
        assertEquals(List.of(chunkKey(-1, 0), chunkKey(0, 0), chunkKey(1, 0), chunkKey(-1, 1), chunkKey(0, 1), chunkKey(1, 1)), job.todo());
        long k = chunkKey(-1, 0);
        assertEquals(-1, chunkX(k));
        assertEquals(0, chunkZ(k));
        assertEquals(3 * 11, chunkColumns(k, job), "x -3 to -1, z 5 to 15");
        List<int[]> first = chunkColumns(k, job, 0, 4);
        assertArrayEquals(new int[]{-3, 5}, first.get(0));
        assertArrayEquals(new int[]{-1, 5}, first.get(2));
        assertArrayEquals(new int[]{-3, 6}, first.get(3), "row by row");
        assertEquals(1, chunkColumns(k, job, 32, 4).size(), "fewer at the chunk's end");
        int sum = 0;
        for (long c : job.todo()) sum += chunkColumns(c, job);
        assertEquals(job.total(), sum, "every column in one chunk");
        assertTrue(Area.marked("minecraft:overworld", a).todo().isEmpty() && !Area.marked("minecraft:overworld", a).running());
    }

    @Test
    void areaProgress() {
        Area job = Area.start("d", new Corner(0, 0, 0), new Corner(19, 3, 3), 1); // 20 x 4 columns: chunks x 0 and 1
        assertEquals(2, job.todo().size());
        assertEquals(0, job.percent());
        Area a = job.advance(16, 2);
        assertEquals(16, a.done());
        assertEquals(16, a.col(), "still the first chunk (64 columns)");
        assertEquals(2, a.skipped());
        a = a.advance(48, 0);
        assertEquals(1, a.todo().size(), "the first chunk done");
        assertEquals(0, a.col());
        assertEquals(80, a.percent());
        // a chunk not loaded goes to the back; its columns done are looked at again
        Area b = job.advance(8, 0).rotate();
        assertEquals(0, b.done(), "its 8 columns are taken off");
        assertEquals(List.of(job.todo().get(1), job.todo().get(0)), b.todo());
        a = a.plus(5).advance(16, 0);
        assertTrue(a.finished());
        assertEquals(100, a.percent());
        assertEquals(5, a.placed());
        assertEquals(AreaStatus.NO_ITEMS, job.with(AreaStatus.NO_ITEMS, "minecraft:dirt").state());
        assertEquals("minecraft:dirt", job.with(AreaStatus.NO_ITEMS, "minecraft:dirt").missing());
        assertEquals("", job.with(AreaStatus.NO_POWER, "minecraft:dirt").missing(), "the item only for no items");
        assertEquals(AreaStatus.RUNNING, job.with(AreaStatus.NO_POWER, "").advance(1, 0).state(), "working again");
        assertEquals(AREA_STATUS_KEYS.length, AreaStatus.values().length);
        assertEquals(0, percent(0, 3));
        assertEquals(99, percent(299, 300), "100 only when all is done");
        assertEquals(100, percent(0, 0));
    }

    @Test
    void areaLimits() {
        assertEquals(new Limits(1, 1, 1, 0), new Limits(0, -5, 0, -1).clamped());
        assertEquals(new Limits(MAX_AREA_SIDE, MAX_AREA_COLUMNS, MAX_AREA_BLOCKS, MAX_AREA_UNDO), new Limits(9999, 9999, 99999, Integer.MAX_VALUE).clamped());
        assertEquals(Limits.DEFAULT, Limits.DEFAULT.clamped());
        assertEquals(new Area("d", new Corner(1, 2, 3), null, 0, 0, List.of(), 0, 0, 0, 99, null).status(), 0, "a bad status reads as running");
    }

    /** #472: the superflat layer lookup: layer 0 at the bottom, air outside the list and for a missing layer. */
    @Test
    void flatLayers() {
        List<String> layers = java.util.Arrays.asList("bedrock", "dirt", "dirt", null, "grass_block");
        assertEquals("bedrock", flatLayer(layers, -64, -64, "air"));
        assertEquals("dirt", flatLayer(layers, -64, -62, "air"));
        assertEquals("grass_block", flatLayer(layers, -64, -60, "air"));
        assertEquals("air", flatLayer(layers, -64, -61, "air"), "a missing layer is air");
        assertEquals("air", flatLayer(layers, -64, -59, "air"), "over the top layer");
        assertEquals("air", flatLayer(layers, -64, -65, "air"), "under the bottom");
        assertEquals("air", flatLayer(layers, -64, Integer.MAX_VALUE, "air"));
        assertEquals("air", flatLayer(layers, 0, Integer.MIN_VALUE, "air"));
        assertEquals(-60, flatTop(layers, -64, l -> !l.equals("air")));
        assertEquals(-62, flatTop(layers, -64, l -> l.equals("dirt")));
        assertEquals(Integer.MIN_VALUE, flatTop(List.of("air"), -64, l -> !l.equals("air")), "the void preset has no top");
        assertTrue(flatFillable(layers, l -> !l.equals("air") && !l.equals("bedrock")));
        assertFalse(flatFillable(List.of("air"), l -> !l.equals("air") && !l.equals("bedrock")), "the void preset");
        assertFalse(flatFillable(List.of("bedrock", "air"), l -> !l.equals("air") && !l.equals("bedrock")), "bedrock is never put back");
    }

    /** #477: Dirt and stone puts the biome's surface block back where the seed had one; Original and the rest unchanged. */
    @Test
    void biomeSurface() {
        assertEquals(Put.SURFACE, put(DIRT_STONE, false, true, false, 0), "a desert's sand top");
        assertEquals(Put.SURFACE, put(DIRT_STONE, false, true, false, 6), "sandstone or terracotta deep down too");
        assertEquals(Put.GRASS, put(DIRT_STONE, true, false, false, 0), "a plains top stays grass");
        assertEquals(Put.STONE, put(DIRT_STONE, false, false, false, DIRT_DEPTH + 1), "plain stone stays");
        assertEquals(Put.ORIGINAL, put(ORIGINAL, false, true, false, 0), "Original: the seed's block as before");
        assertEquals(Put.ORE_STONE, put(ORIGINAL, false, true, true, 0));
        for (int d = 0; d < 8; d++)
            for (boolean g : new boolean[]{false, true})
                for (boolean o : new boolean[]{false, true})
                    assertEquals(put(DIRT_STONE, g, o, d), put(DIRT_STONE, g, false, o, d), "the old call is the no-surface one");

        assertEquals(List.of(new Way("minecraft:sand", "minecraft:sand")), surfaceWays("minecraft:sand"));
        assertEquals(List.of(new Way("minecraft:sandstone", "minecraft:sandstone")), surfaceWays("minecraft:sandstone"));
        assertEquals(List.of(new Way("minecraft:red_sand", "minecraft:red_sand")), surfaceWays("minecraft:red_sand"));
        assertEquals(List.of(new Way("minecraft:orange_terracotta", "minecraft:orange_terracotta"), new Way("minecraft:terracotta", "minecraft:terracotta")),
                surfaceWays("minecraft:orange_terracotta"), "a band from its colour, else plain terracotta");
        assertEquals(List.of(new Way("minecraft:snow_block", "minecraft:snow_block")), surfaceWays("minecraft:powder_snow"), "no powder snow trap");
        assertEquals(List.of(new Way("minecraft:podzol", "minecraft:podzol"), new Way("minecraft:dirt", "minecraft:podzol")), surfaceWays("minecraft:podzol"),
                "podzol from dirt, as grass");
        for (String id : List.of("minecraft:gravel", "minecraft:snow_block", "minecraft:mycelium", "minecraft:coarse_dirt", "minecraft:terracotta",
                "minecraft:red_sandstone", "minecraft:clay", "minecraft:mud", "minecraft:calcite"))
            assertTrue(surface(id), id);
        for (String id : List.of("minecraft:grass_block", "minecraft:dirt", "minecraft:stone", "minecraft:deepslate",
                "minecraft:iron_ore", "minecraft:blue_terracotta", "minecraft:diamond_block", "othermod:sand", "minecraft:white_glazed_terracotta"))
            assertFalse(surface(id), id + ": the old dirt and stone rule");
    }

    /** #481: bare stone (a peak, stone under gravel or snow) comes back as stone; under grass or dirt the old rule. */
    @Test
    void bareStonePeaks() {
        for (String s : List.of("stone", "andesite", "diorite", "granite", "tuff", "deepslate")) assertTrue(stoneKind("minecraft:" + s), s);
        for (String s : List.of("minecraft:dirt", "minecraft:calcite", "minecraft:cobblestone", "minecraft:iron_ore", "othermod:stone", "minecraft:netherrack"))
            assertFalse(stoneKind(s), s);
        assertTrue(bareStone("minecraft:stone", "minecraft:stone"), "a stony peak");
        assertTrue(bareStone("minecraft:andesite", "minecraft:gravel"), "stone under gravel");
        assertTrue(bareStone("minecraft:stone", "minecraft:snow_block"), "snow on stone");
        assertTrue(bareStone("minecraft:tuff", "minecraft:calcite"));
        assertTrue(bareStone("minecraft:stone", "minecraft:sand"), "under sand too (badlands, deserts)");
        for (String top : List.of("grass_block", "dirt", "coarse_dirt", "podzol", "mycelium", "rooted_dirt", "mud"))
            assertFalse(bareStone("minecraft:stone", "minecraft:" + top), "under " + top + ": dirt as before");
        assertFalse(bareStone("minecraft:dirt", "minecraft:stone"), "only the stones");

        assertEquals(Put.STONE, put(DIRT_STONE, false, false, true, false, 0), "a bare stone top: stone, no dirt");
        for (int d = 0; d <= DIRT_DEPTH + 1; d++) assertEquals(Put.STONE, put(DIRT_STONE, false, false, true, false, d), "at any depth " + d);
        assertEquals(Put.SURFACE, put(DIRT_STONE, false, true, true, false, 0), "a surface block wins");
        assertEquals(Put.ORIGINAL, put(ORIGINAL, false, false, true, false, 0), "Original unchanged");
        assertEquals(Put.ORE_STONE, put(ORIGINAL, false, false, true, true, 0));
        for (int d = 0; d < 8; d++)
            for (boolean g : new boolean[]{false, true})
                for (boolean su : new boolean[]{false, true})
                    for (boolean o : new boolean[]{false, true})
                        assertEquals(put(DIRT_STONE, g, su, o, d), put(DIRT_STONE, g, su, false, o, d), "the #477 call is the not-bare one");
        assertEquals(List.of(new Way("minecraft:calcite", "minecraft:calcite")), surfaceWays("minecraft:calcite"), "calcite stays calcite");
        assertEquals(List.of(new Way("minecraft:gravel", "minecraft:gravel")), surfaceWays("minecraft:gravel"));
        for (String ice : List.of("ice", "packed_ice", "blue_ice"))
            assertEquals(List.of(new Way("minecraft:snow_block", "minecraft:snow_block")), surfaceWays("minecraft:" + ice), ice + ": a snow block, no ice");
    }

    /** #481: the Nether's and the End's ground in Dirt and stone: cheap blocks only, nylium also from netherrack, never an ore or bedrock. */
    @Test
    void netherAndEnd() {
        for (String b : List.of("netherrack", "soul_sand", "soul_soil", "basalt", "blackstone", "end_stone"))
            assertEquals(List.of(new Way("minecraft:" + b, "minecraft:" + b)), surfaceWays("minecraft:" + b), b);
        for (String b : List.of("crimson_nylium", "warped_nylium"))
            assertEquals(List.of(new Way("minecraft:" + b, "minecraft:" + b), new Way("minecraft:netherrack", "minecraft:" + b)), surfaceWays("minecraft:" + b),
                    b + " from netherrack, as grass from dirt");
        for (String b : List.of("glowstone", "magma_block"))
            assertEquals(List.of(new Way("minecraft:netherrack", "minecraft:netherrack")), surfaceWays("minecraft:" + b), b + " as netherrack");
        for (String b : List.of("nether_gold_ore", "nether_quartz_ore", "ancient_debris", "bedrock", "obsidian", "crying_obsidian", "gilded_blackstone",
                "lava", "end_portal_frame"))
            assertFalse(surface("minecraft:" + b), b + ": never put back as itself");
        assertEquals("minecraft:netherrack", oreStone("nether_gold_ore"), "a Nether ore's spot: netherrack (Original)");
        assertTrue(neverBack("minecraft:bedrock"), "the roof");
        assertFalse(neverBack("minecraft:netherrack"));
        for (String b : List.of("netherrack", "soul_sand", "soul_soil", "crimson_nylium", "warped_nylium", "basalt", "blackstone", "end_stone"))
            assertTrue(storable("minecraft:" + b), b + ": Keep fill keeps it");
        for (String b : List.of("glowstone", "magma_block", "ancient_debris", "quartz", "gold_nugget")) assertFalse(storable("minecraft:" + b), b);
    }

    /** #481: under a roof: the depth counts from the spot's own run, and the ground's top is the first solid block under the roof's open space. */
    @Test
    void roofWorlds() {
        // solid 0 to 10 (the floor), open 11 to 19, solid 20 to 30 (the roof), open over it
        java.util.function.IntPredicate col = y -> y >= 0 && y <= 10 || y >= 20 && y <= 30;
        assertEquals(0, depthUnder(col, 10, DEPTH_CAP), "the floor's top");
        assertEquals(3, depthUnder(col, 7, DEPTH_CAP));
        assertEquals(DEPTH_CAP, depthUnder(y -> true, 0, DEPTH_CAP), "deep: capped");
        assertEquals(10, ceilingTop(col, 40, -5), "the floor, not the roof");
        assertEquals(10, ceilingTop(col, 30, -5), "from the roof's top");
        assertEquals(Integer.MIN_VALUE, ceilingTop(y -> y <= 30, 40, -5), "solid to the bottom: no ground under the roof");
        assertEquals(Integer.MIN_VALUE, ceilingTop(y -> y >= 20 && y <= 30, 40, -5), "nothing under the roof");
        assertEquals(Integer.MIN_VALUE, ceilingTop(y -> false, 40, -5));
        // a ledge under the roof is the top
        assertEquals(15, ceilingTop(y -> y >= 0 && y <= 10 || y == 15 || y >= 20 && y <= 30, 40, -5));
    }

    /** #477: a snow layer only on a Dirt and stone grass top in a cold biome. */
    @Test
    void snowOnGrass() {
        assertTrue(snowCap(DIRT_STONE, true, true));
        assertFalse(snowCap(DIRT_STONE, true, false), "a warm biome: no snow");
        assertFalse(snowCap(DIRT_STONE, false, true), "only on grass");
        assertFalse(snowCap(ORIGINAL, true, true), "Original: the seed's blocks only");
    }
}
