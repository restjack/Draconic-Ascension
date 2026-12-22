package dev.restjack.draconicascension.laserdrill;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.restjack.draconicascension.laserdrill.LaserModuleGuide.KEY;
import static org.junit.jupiter.api.Assertions.*;

/**
 * #405: the module guide's groups (#399's 7, every kind the drill can switch in exactly one), its lines in the lang
 * file, the tier words and the power lines worked out from the [laserDrill.moduleCost] numbers (#400).
 */
class LaserModuleGuideTest {
    static final JsonObject LANG;

    static {
        try {
            LANG = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void sevenGroupsInIssueOrder() {
        List<String> ids = LaserModuleGuide.GROUPS.stream().map(LaserModuleGuide.Group::id).toList();
        assertEquals(List.of("size", "speed", "energy", "range", "fortune", "drops", "extras"), ids);
    }

    @Test
    void everyDrillKindIsInOneGroup() {
        Set<String> seen = new HashSet<>();
        for (LaserModuleGuide.Group g : LaserModuleGuide.GROUPS)
            for (String k : g.kinds()) assertTrue(seen.add(k), k + " is in two groups");
        List<String> want = new ArrayList<>(LaserDrillMath.SWITCHABLE);
        want.add(LaserModuleGuide.ENERGY);
        for (String k : want) assertTrue(seen.contains(k), k + " has no group");
        assertEquals(new HashSet<>(want), seen, "a group names a kind the drill doesn't take");
    }

    @Test
    void unknownKindsGoLastInExtras() {
        int extras = LaserModuleGuide.GROUPS.size() - 1;
        assertEquals(extras, LaserModuleGuide.group("some_other_mods_module"));
        for (String k : LaserModuleGuide.known())
            assertTrue(LaserModuleGuide.order(k) < LaserModuleGuide.order("some_other_mods_module"), k);
        assertNull(LaserModuleGuide.whatKey("some_other_mods_module"));
        assertTrue(LaserModuleGuide.order(LaserModules.AOE) < LaserModuleGuide.order(LaserModules.SPEED));
        assertTrue(LaserModuleGuide.order(LaserModules.MAGNET) < LaserModuleGuide.order(LaserModules.XP));
    }

    @Test
    void everyLineIsInTheLangFile() {
        List<String> keys = new ArrayList<>();
        for (LaserModuleGuide.Group g : LaserModuleGuide.GROUPS) keys.add(g.key());
        for (String k : LaserModuleGuide.known()) {
            keys.add(LaserModuleGuide.whatKey(k));
            keys.add(LaserModuleGuide.cost(k, LaserDrillMath.ModuleCosts.DEFAULT, LaserDrillMath.Extras.DEFAULT, 1000, List.of(0, 1, 2, 3)).key());
        }
        for (int t = 0; t < 4; t++) keys.add(LaserModuleGuide.tierKey(t));
        for (String k : new String[]{"tiers.none", "tiers.one", "tiers.two", "tiers.run", "tiers.all", "tiers_size", "title", "button",
                "button.shown", "button.hidden", "button.info", "button.click", "row.click", "cost.none"})
            keys.add(KEY + k);
        for (int f = 0; f <= 1; f++)
            for (int c = 0; c <= 1; c++)
                for (boolean on : new boolean[]{true, false})
                    for (boolean low : new boolean[]{true, false})
                        keys.add(LaserModuleGuide.statusKey(new LaserModuleGuide.Status(f, on, c, low)));
        for (String k : keys) assertTrue(LANG.has(k), "missing " + k);
        // the Laser modules' own tooltip lines the row tooltips reuse
        for (String k : LaserDrillMath.SWITCHABLE) {
            String tip = LaserModuleGuide.tooltipKey(k);
            if (k.startsWith("laser_")) assertNotNull(tip, k);
            if (tip != null) assertTrue(LANG.has(tip), "missing " + tip);
        }
        assertNull(LaserModuleGuide.tooltipKey(LaserModules.AOE));
    }

    @Test
    void tierWords() {
        assertEquals(new LaserModuleGuide.Line(KEY + "tiers.run", List.of(0, 3)), LaserModuleGuide.tiers(List.of(0, 1, 2, 3)));
        assertEquals(new LaserModuleGuide.Line(KEY + "tiers.run", List.of(1, 3)), LaserModuleGuide.tiers(List.of(1, 2, 3)));
        assertEquals(new LaserModuleGuide.Line(KEY + "tiers.two", List.of(1, 2)), LaserModuleGuide.tiers(List.of(1, 2)));
        assertEquals(new LaserModuleGuide.Line(KEY + "tiers.one", List.of(2)), LaserModuleGuide.tiers(List.of(2)));
        assertEquals(new LaserModuleGuide.Line(KEY + "tiers.all", List.of(0, 2, 3)), LaserModuleGuide.tiers(List.of(0, 2, 3)));
        assertEquals(KEY + "tiers.none", LaserModuleGuide.tiers(List.of()).key());
    }

    /** #412: the AOE row's "This drill: up to 9x9", per tier and for the Creative drill; no line on other rows. */
    @Test
    void aoeRowShowsTheDrillsLimit() {
        var u = LaserDrillMath.Tuning.DEFAULT;
        int[] width = {3, 5, 7, 9};
        for (int t = 0; t < 4; t++)
            assertEquals(new LaserModuleGuide.Line(KEY + "limit.aoe", List.of(width[t], width[t])), LaserModuleGuide.limit(LaserModules.AOE, u, t, false));
        assertEquals(new LaserModuleGuide.Line(KEY + "limit.aoe", List.of(15, 15)), LaserModuleGuide.limit(LaserModules.AOE, u, 3, true));
        assertNull(LaserModuleGuide.limit(LaserModules.SPEED, u, 3, false));
        assertNull(LaserModuleGuide.limit(LaserModules.RANGE, u, 3, true));
        assertTrue(LANG.has(KEY + "limit.aoe"));
    }

    @Test
    void powerLinesFollowTheConfig() {
        var c = LaserDrillMath.ModuleCosts.DEFAULT;
        var x = LaserDrillMath.Extras.DEFAULT;
        List<Integer> all = List.of(0, 1, 2, 3), noDrake = List.of(1, 2, 3);
        assertEquals(List.of("2 / 5 / 10 / 15"), LaserModuleGuide.cost(LaserModules.RANGE, c, x, 0, all).args());
        assertEquals(List.of("10 / 20 / 30"), LaserModuleGuide.cost(LaserModules.FORTUNE, c, x, 0, noDrake).args());
        assertEquals(List.of("8 / 15 / 30 / 45"), LaserModuleGuide.cost(LaserModules.EFFICIENCY, c, x, 0, all).args());
        assertEquals(List.of(25), LaserModuleGuide.cost(LaserModules.SMELT, c, x, 0, List.of(2)).args());
        assertEquals(List.of("20 / 10 / 5 / 0"), LaserModuleGuide.cost(LaserModules.RIFT_LINK, c, x, 0, List.of(0)).args(), "#608 round 2: by drill, zeros kept");
        assertEquals(List.of(10), LaserModuleGuide.cost(LaserModules.SPEED, c, x, 0, all).args());
        assertEquals(List.of(10_000L), LaserModuleGuide.cost(LaserModules.PING, c, x, 0, List.of(0)).args());
        assertEquals(List.of(123L), LaserModuleGuide.cost(LaserModules.SOULBOUND, c, x, 123, List.of(1)).args());
        assertEquals(KEY + "cost.none", LaserModuleGuide.cost(LaserModules.AOE, c, x, 0, all).key());
        assertEquals(KEY + "cost.none", LaserModuleGuide.cost(LaserModuleGuide.ENERGY, c, x, 0, all).key());
        // live numbers: a changed config shows at once
        var changed = new LaserDrillMath.ModuleCosts(new int[]{1, 0, 7, 9}, new int[]{0, 11, 22, 33}, 12, 26, 6, 4, new int[]{13, 31, 2, 1}, 8, 3, 14, 15, 16, 17, 18, 19);
        assertEquals(List.of("1 / 7 / 9"), LaserModuleGuide.cost(LaserModules.RANGE, changed, x, 0, all).args(), "a 0 is left out");
        assertEquals(List.of("13 / 31 / 2 / 1"), LaserModuleGuide.cost(LaserModules.RIFT_LINK, changed, x, 0, List.of(0)).args());
        assertEquals(List.of(17), LaserModuleGuide.cost(LaserModules.LIGHT, changed, x, 0, List.of(0)).args());
        assertEquals(List.of(14), LaserModuleGuide.cost(LaserModules.TANK_LINK, changed, x, 0, List.of(0)).args());
        // #416: Shears costs a share of every block, from its own number
        assertEquals(new LaserModuleGuide.Line(LaserModuleGuide.KEY + "cost.block", List.of(18)), LaserModuleGuide.cost(LaserModules.SHEARS, changed, x, 0, List.of(0)));
        assertEquals(List.of("0"), LaserModuleGuide.cost(LaserModules.FORTUNE, new LaserDrillMath.ModuleCosts(new int[4], new int[4], 0, 0, 0, 0, new int[4], 0, 0, 0, 0, 0, 0, 0, 0), x, 0, noDrake).args());
    }

    @Test
    void statusKeys() {
        assertEquals(KEY + "status.fitted", LaserModuleGuide.statusKey(new LaserModuleGuide.Status(2, true, 0, false)));
        assertEquals(KEY + "status.fitted_off", LaserModuleGuide.statusKey(new LaserModuleGuide.Status(1, false, 0, false)));
        assertEquals(KEY + "status.both", LaserModuleGuide.statusKey(new LaserModuleGuide.Status(8, true, 2, false)));
        assertEquals(KEY + "status.both_off", LaserModuleGuide.statusKey(new LaserModuleGuide.Status(8, false, 2, false)));
        assertEquals(KEY + "status.carried", LaserModuleGuide.statusKey(new LaserModuleGuide.Status(0, true, 3, false)));
        assertEquals(KEY + "status.none", LaserModuleGuide.statusKey(new LaserModuleGuide.Status(0, true, 0, false)));
        assertEquals(KEY + "status.too_low", LaserModuleGuide.statusKey(new LaserModuleGuide.Status(0, true, 3, true)), "too low wins over carried");
        assertEquals(KEY + "status.fitted", LaserModuleGuide.statusKey(new LaserModuleGuide.Status(1, true, 0, true)), "fitted wins");
        // #401: the Creative drill: built in, on or off
        assertEquals(KEY + "status.built_in", LaserModuleGuide.statusKey(new LaserModuleGuide.Status(1, true, 0, false, true)));
        assertEquals(KEY + "status.built_in_off", LaserModuleGuide.statusKey(new LaserModuleGuide.Status(8, false, 3, false, true)));
        assertTrue(LANG.has(KEY + "status.built_in") && LANG.has(KEY + "status.built_in_off"));
    }
}
