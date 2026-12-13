package dev.restjack.draconicascension.laserdrill;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** #478: Restore's preview, the plan: blocks by kind and the items taken as the fill's supply takes them. */
class RestorePlanTest {
    private static final RestorePlan.Spot GRASS = new RestorePlan.Spot(List.of("minecraft:dirt", "minecraft:grass_block"),
            List.of("minecraft:grass_block", "minecraft:grass_block"));
    private static final RestorePlan.Spot DIRT = new RestorePlan.Spot(List.of("minecraft:dirt"), List.of("minecraft:dirt"));
    private static final RestorePlan.Spot STONE = new RestorePlan.Spot(List.of("minecraft:stone", "minecraft:cobblestone"),
            List.of("minecraft:stone", "minecraft:stone"));
    private static final RestorePlan.Spot BAND = new RestorePlan.Spot(List.of("minecraft:red_terracotta", "minecraft:terracotta"),
            List.of("minecraft:red_terracotta", "minecraft:terracotta"));

    private static RestorePlan.Spots spots(Object... spotAndCount) {
        RestorePlan.Spots s = new RestorePlan.Spots();
        for (int i = 0; i < spotAndCount.length; i += 2) s.add((RestorePlan.Spot) spotAndCount[i], (Integer) spotAndCount[i + 1]);
        return s;
    }

    @Test
    void groupsSpotsByKind() {
        RestorePlan.Spots s = new RestorePlan.Spots();
        s.add(DIRT);
        s.add(GRASS);
        s.add(DIRT);
        assertEquals(3, s.total());
        assertEquals(Map.of(DIRT, 2, GRASS, 1), s.counts());
        assertEquals(List.of(DIRT, GRASS), List.copyOf(s.counts().keySet()), "in the order first met");
        assertEquals(java.util.Set.of("minecraft:dirt", "minecraft:grass_block"), s.items());
        assertThrows(IllegalArgumentException.class, () -> new RestorePlan.Spot(List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new RestorePlan.Spot(List.of("a"), List.of("a", "b")));
    }

    @Test
    void enoughBlocks() {
        RestorePlan.Result r = RestorePlan.plan(spots(DIRT, 30, GRASS, 15, STONE, 4),
                new RestorePlan.Supply(Map.of("minecraft:dirt", 20), Map.of("minecraft:dirt", 100, "minecraft:cobblestone", 9), null));
        assertEquals(49, r.total());
        assertEquals(List.of(new RestorePlan.Kind("minecraft:dirt", 30), new RestorePlan.Kind("minecraft:grass_block", 15),
                new RestorePlan.Kind("minecraft:stone", 4)), r.kinds(), "most first");
        assertFalse(r.isShort());
        assertEquals(20, r.haveStore());
        assertEquals(109, r.haveInventory(), "dirt and cobblestone, both usable");
        assertFalse(r.vault());
        assertEquals(129, r.have());
    }

    /** The store first (any of a spot's ways), then the inventory, then the Vault; what none has is short. */
    @Test
    void takesInTheFillsOrder() {
        // grass: the store has only grass blocks, the inventory dirt: the store's grass blocks go first, as the fill's store comes first
        RestorePlan.Result r = RestorePlan.plan(spots(GRASS, 5), new RestorePlan.Supply(Map.of("minecraft:grass_block", 2), Map.of("minecraft:dirt", 10), null));
        assertEquals(List.of(new RestorePlan.Kind("minecraft:grass_block", 5)), r.kinds());
        assertEquals(0, r.shortBy());
        // badlands band: its own colour first, else plain terracotta (another block)
        r = RestorePlan.plan(spots(BAND, 6), new RestorePlan.Supply(Map.of(), Map.of("minecraft:red_terracotta", 2, "minecraft:terracotta", 3),
                Map.of("minecraft:terracotta", 1)));
        assertEquals(List.of(new RestorePlan.Kind("minecraft:terracotta", 4), new RestorePlan.Kind("minecraft:red_terracotta", 2)), r.kinds());
        assertEquals(0, r.shortBy(), "the Vault's terracotta makes up the last one");
        assertEquals(1, r.haveVault());
        assertTrue(r.vault());
        // short: the first way's block is counted for the spots with no item
        r = RestorePlan.plan(spots(DIRT, 10, GRASS, 5), new RestorePlan.Supply(Map.of("minecraft:dirt", 4), Map.of("minecraft:dirt", 8), Map.of()));
        assertEquals(15, r.total());
        assertEquals(3, r.shortBy(), "12 dirt for 15 spots");
        assertTrue(r.isShort());
        assertEquals(List.of(new RestorePlan.Kind("minecraft:dirt", 10), new RestorePlan.Kind("minecraft:grass_block", 5)), r.kinds());
        assertTrue(r.vault() && r.haveVault() == 0, "a Vault that has none");
    }

    @Test
    void freeNeedsNothing() {
        RestorePlan.Result r = RestorePlan.plan(spots(DIRT, 3, BAND, 2), null);
        assertTrue(r.free());
        assertFalse(r.isShort());
        assertEquals(List.of(new RestorePlan.Kind("minecraft:dirt", 3), new RestorePlan.Kind("minecraft:red_terracotta", 2)), r.kinds(), "the best way's block");
        assertEquals(RestorePlan.Result.EMPTY.total(), RestorePlan.plan(new RestorePlan.Spots(), RestorePlan.Supply.NONE).total());
    }

    @Test
    void kindsForTheLineAndTheWire() {
        List<RestorePlan.Kind> k = new java.util.ArrayList<>();
        for (int i = 0; i < 10; i++) k.add(new RestorePlan.Kind("minecraft:b" + i, 10 - i));
        assertEquals(3, RestorePlan.head(k, RestorePlan.SHOWN_KINDS).size());
        assertEquals(7 + 6 + 5 + 4 + 3 + 2 + 1, RestorePlan.rest(k, 3));
        List<RestorePlan.Kind> wire = RestorePlan.forWire(k);
        assertEquals(RestorePlan.MAX_KINDS, wire.size());
        assertEquals(new RestorePlan.Kind("", 3 + 2 + 1), wire.getLast(), "the rest as other blocks");
        assertEquals(55, wire.stream().mapToInt(RestorePlan.Kind::count).sum(), "no block lost");
        assertEquals(k.subList(0, 2), RestorePlan.forWire(k.subList(0, 2)), "few kinds: as they are");
    }

    @Test
    void areaCountWorksChunkByChunk() {
        LaserRestore.Area box = new LaserRestore.Area("minecraft:overworld", new LaserRestore.Corner(-5, 60, -5), new LaserRestore.Corner(20, 70, 3), 0, 0,
                List.of(), 0, 0, 0, 0, "");
        RestorePlan.AreaCount c = new RestorePlan.AreaCount(box);
        assertEquals(LaserRestore.chunks(-5, -5, 20, 3), c.todo);
        assertEquals(c.todo.size(), c.chunks);
        assertEquals(0, c.percent());
        assertFalse(c.done());
        LaserRestore.Area job = LaserRestore.Area.start("minecraft:overworld", box.b(), box.a(), 7).plus(100);
        assertTrue(c.sameBox(job), "the same corners the other way round, a job's progress: the same box");
        assertFalse(c.sameBox(new LaserRestore.Area("minecraft:the_nether", box.a(), box.b(), 0, 0, List.of(), 0, 0, 0, 0, "")), "another dimension");
        assertFalse(c.sameBox(null));
        c.todo.clear();
        assertTrue(c.done());
        assertEquals(100, c.percent());
        assertEquals(RestorePlan.AREA_SPOTS_PER_TICK / 11, RestorePlan.areaColumns(11));
        assertEquals(1, RestorePlan.areaColumns(1_000_000), "at least a column");
    }
}
