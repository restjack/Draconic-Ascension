package dev.restjack.draconicascension.compactcore;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.ui.BreakTimes;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CompactCoreLogicTest {
    private static final Path RECIPES = Path.of("src/main/resources/data/draconicascension/recipe");

    /** #116: the core counts on the DA tier scale, the same numbers as the break table and the Rift tiers. */
    @Test
    void tiersUseTheDaScale() {
        assertEquals(List.of("drake", "wyvern", "draconic", "chaotic"), CompactCoreLogic.TIER_NAMES);
        assertEquals(BreakTimes.TIER_NAMES.subList(0, 4), CompactCoreLogic.TIER_NAMES);
        assertEquals(List.of(RiftLogic.TIER_NAMES).subList(0, 4), CompactCoreLogic.TIER_NAMES, "core tier = Rift tier for channel storage");
        assertEquals(BreakTimes.DRAKE, CompactCoreLogic.DRAKE);
        assertEquals(BreakTimes.CHAOTIC, CompactCoreLogic.CHAOTIC);
    }

    /** #116: the tier is the block id, never a saved int, so the old ids keep their tier (MIGRATIONS.md, way 2). */
    @Test
    void oldIdsKeepTheirTier() {
        assertEquals(CompactCoreLogic.WYVERN, CompactCoreLogic.tierOfId("wyvern_compact_energy_core"));
        assertEquals(CompactCoreLogic.DRACONIC, CompactCoreLogic.tierOfId("draconic_compact_energy_core"));
        assertEquals(CompactCoreLogic.CHAOTIC, CompactCoreLogic.tierOfId("chaotic_compact_energy_core"));
        assertEquals(CompactCoreLogic.DRAKE, CompactCoreLogic.tierOfId("drake_compact_energy_core"), "Drake is a new id");
        assertEquals(-1, CompactCoreLogic.tierOfId("rift_cell"), "the old Rift Cell is a rename, not a tier");
        assertEquals(-1, CompactCoreLogic.tierOfId("creative_compact_energy_core"), "Creative is an extra block, not a tier (#181)");
        List<String> ids = new java.util.ArrayList<>(CompactCoreLogic.TIER_NAMES.stream().map(t -> t + "_compact_energy_core").toList());
        ids.add("creative_compact_energy_core");
        assertEquals(BreakTimes.FAMILIES.stream().filter(f -> f.suffix().equals("compact_energy_core")).findFirst().orElseThrow().ids(),
                ids, "break table has all four and Creative");
    }

    @Test
    void upgradeAndRingsByTier() {
        assertTrue(CompactCoreLogic.canUpgrade(CompactCoreLogic.DRAKE));
        assertTrue(CompactCoreLogic.canUpgrade(CompactCoreLogic.DRACONIC));
        assertFalse(CompactCoreLogic.canUpgrade(CompactCoreLogic.CHAOTIC));
        assertEquals(0, CompactCoreLogic.rings(CompactCoreLogic.DRAKE));
        assertEquals(1, CompactCoreLogic.rings(CompactCoreLogic.WYVERN), "Wyvern keeps its one ring");
        assertEquals(3, CompactCoreLogic.rings(CompactCoreLogic.CHAOTIC), "Chaotic keeps its three rings");
    }

    private static JsonObject recipe(String path) throws IOException {
        return JsonParser.parseString(Files.readString(RECIPES.resolve(path))).getAsJsonObject();
    }

    /** #116: Drake on a crafting table in the Drake Compact Generator's pattern; Wyvern fuses from Drake.
     *  #567: DE's Wyvern Energy Controller in the middle (DE's Energy Core block holds a Wyvern Core, so a Nether Star). */
    @Test
    void drakeRecipeAndWyvernCatalyst() throws IOException {
        JsonObject drake = recipe("gadgets/drake_compact_energy_core.json"), gen = recipe("generator/drake_compact_generator.json");
        assertEquals("minecraft:crafting_shaped", drake.get("type").getAsString());
        assertEquals(gen.get("pattern").toString(), drake.get("pattern").toString().replace('E', 'G'), "same pattern as the Drake Compact Generator");
        String middle = drake.getAsJsonArray("pattern").get(1).getAsString().substring(1, 2);
        assertEquals("draconicevolution:wyvern_energy_core", drake.getAsJsonObject("key").get(middle).getAsString(), "DE's Wyvern Energy Controller in the middle");
        assertFalse(drake.toString().contains("draconicevolution:energy_core\""), "no Energy Core block (no Nether Star at Drake)");
        for (String k : List.of("I", "R", "C")) assertEquals(gen.getAsJsonObject("key").get(k), drake.getAsJsonObject("key").get(k), "key " + k);
        assertEquals("draconicascension:drake_compact_energy_core", drake.getAsJsonObject("result").get("id").getAsString());
        assertTrue(drake.toString().contains("\"key\":\"gadgets\""), "behind the gadgets switch");
        assertEquals("draconicascension:drake_compact_energy_core", recipe("gadgets/wyvern_compact_energy_core.json").get("catalyst").getAsString(),
                "Wyvern fuses from the Drake core");
    }
    @Test
    void sidesCycleBothWays() {
        assertEquals(CompactCoreLogic.SIDE_OUT, CompactCoreLogic.nextSide(CompactCoreLogic.SIDE_IN, 1));
        assertEquals(CompactCoreLogic.SIDE_OFF, CompactCoreLogic.nextSide(CompactCoreLogic.SIDE_IN, -1));
        assertEquals(CompactCoreLogic.SIDE_IN, CompactCoreLogic.nextSide(CompactCoreLogic.SIDE_OFF, 1));
    }

    @Test
    void transferBudgetIsSharedAcrossOutputs() {
        assertEquals(1000, CompactCoreLogic.outBudget(1000, 0, 5000));
        assertEquals(400, CompactCoreLogic.outBudget(1000, 600, 5000));
        assertEquals(300, CompactCoreLogic.outBudget(1000, 0, 300)); // never more than stored
        assertEquals(0, CompactCoreLogic.outBudget(1000, 1000, 5000));
        assertEquals(250, CompactCoreLogic.share(1000, 4));
        assertEquals(1, CompactCoreLogic.share(3, 4));
        assertEquals(0, CompactCoreLogic.share(0, 4));
        assertEquals(0, CompactCoreLogic.share(100, 0));
    }

    @Test
    void upgradeKeepsEnergy() {
        assertEquals(64_000_000L, CompactCoreLogic.carry(64_000_000L, 1_000_000_000L));
        assertEquals(100L, CompactCoreLogic.carry(500L, 100L));
        assertEquals(0L, CompactCoreLogic.carry(-5L, 100L));
    }

    @Test
    void comparator() {
        assertEquals(0, CompactCoreLogic.comparator(0, 100));
        assertEquals(1, CompactCoreLogic.comparator(1, 100));
        assertEquals(14, CompactCoreLogic.comparator(99, 100));
        assertEquals(15, CompactCoreLogic.comparator(100, 100));
        assertEquals(15, CompactCoreLogic.comparator(16_000_000_000L, 16_000_000_000L));
    }

    @Test
    void timeToFullOrEmpty() {
        assertEquals(10, CompactCoreLogic.ticksTo(0, 100, 10));
        assertEquals(5, CompactCoreLogic.ticksTo(50, 100, -10));
        assertEquals(-1, CompactCoreLogic.ticksTo(50, 100, 0));
    }

    @Test
    void redstoneGatesOutputs() {
        assertTrue(CompactCoreLogic.outputAllowed(CompactCoreLogic.RS_IGNORE, false));
        assertFalse(CompactCoreLogic.outputAllowed(CompactCoreLogic.RS_HIGH, false));
        assertTrue(CompactCoreLogic.outputAllowed(CompactCoreLogic.RS_LOW, false));
    }

    /** #425: only an empty or full core keeps its rings (its size never changes); a filling one would make a mesh a tick. */
    @Test
    void onlyEmptyOrFullCoresKeepTheirRings() {
        assertTrue(CompactCoreLogic.steadyLook(0F));
        assertTrue(CompactCoreLogic.steadyLook(1F));
        assertFalse(CompactCoreLogic.steadyLook(0.5F));
        assertFalse(CompactCoreLogic.steadyLook(Math.nextUp(0F)));
        assertFalse(CompactCoreLogic.steadyLook(Math.nextDown(1F)));
    }

    /** #425: every kept ring has its own key (4 looks x 3 rings x the two steady sizes), and a size change is a new key. */
    @Test
    void ringKeysAreDistinct() {
        java.util.Set<Long> keys = new java.util.HashSet<>();
        for (float fill : new float[]{0F, 1F}) {
            float r = 0.10F + 0.14F * fill;
            for (int look = 0; look < 4; look++)
                for (int k = 0; k < 3; k++) assertTrue(keys.add(CompactCoreLogic.ringKey(look, k, r + 0.08F + k * 0.05F)));
        }
        assertEquals(24, keys.size());
        assertNotEquals(CompactCoreLogic.ringKey(1, 0, 0.18F), CompactCoreLogic.ringKey(1, 0, Math.nextUp(0.18F)));
    }

    /** #441: the inner sphere turns at half its old speed (it was time / 2 degrees). */
    @Test
    void innerSphereTurnsAtHalfTheOldSpeed() {
        assertEquals(0F, CompactCoreLogic.innerSpin(0F));
        assertEquals(25F, CompactCoreLogic.innerSpin(100F), 1e-6F);
        assertEquals(0.5F * (200F / 2F), CompactCoreLogic.innerSpin(200F), 1e-6F, "half of the old time / 2");
    }
}
