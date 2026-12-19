package dev.restjack.draconicascension.laserdrill;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.quarry.QuarryModules;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #604: the Laser Drill modules a Crystal Quarry also takes are named without "Laser" ("Restore Module"), with their
 * item ids unchanged (worlds and recipes keep working), and their tooltips are true for both machines: the first line
 * names neither machine, the rest say "Laser Drill: ..." or "Crystal Quarry: ...". Drill-only modules keep "Laser".
 */
class SharedModuleNamesTest {
    private static final Path RES = Path.of("src/main/resources");
    private static final JsonObject LANG;

    static {
        try {
            LANG = JsonParser.parseString(Files.readString(RES.resolve("assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The shared items' ids, as before #604. */
    private static final List<String> SHARED_IDS = List.of("item_wyvern_laser_fortune", "item_draconic_laser_fortune",
            "item_chaotic_laser_fortune", "item_drake_laser_silk", "item_drake_laser_shears", "item_drake_laser_liquid_void",
            "item_drake_laser_filter", "item_wyvern_laser_restore");

    private static String lang(String key) {
        assertTrue(LANG.has(key), "missing " + key);
        return LANG.get(key).getAsString();
    }

    private static String kindOf(String id) {
        return id.substring(id.indexOf("_laser_") + 1);
    }

    @Test
    void sharedKindsAreTheQuarrysOnes() {
        for (QuarryModules.Kind k : QuarryModules.Kind.values()) {
            if (k.own() || k.retired()) continue;
            assertTrue(SHARED_IDS.stream().anyMatch(id -> kindOf(id).equals(k.type)), k.type + " has no shared id here");
        }
        for (String id : SHARED_IDS) assertTrue(LaserModuleFit.quarryTakes(kindOf(id)), id);
    }

    @Test
    void sharedNamesHaveNoLaserAndKeepTheirIds() throws IOException {
        for (String id : SHARED_IDS) {
            String name = lang("item.draconicascension." + id);
            assertFalse(name.contains("Laser"), id + ": " + name);
            assertTrue(name.endsWith(" Module"), id + ": " + name);
            assertFalse(lang("module_type.draconicevolution." + kindOf(id) + ".name").contains("Laser"), id);
            // the id is still the item's: its model and recipe files carry it
            assertTrue(Files.isRegularFile(RES.resolve("assets/draconicascension/models/item/" + id + ".json")), id + " model");
            assertTrue(Files.isRegularFile(RES.resolve("data/draconicascension/recipe/laser_drill/modules/" + id + ".json")), id + " recipe");
            assertTrue(Files.readString(RES.resolve("data/draconicascension/recipe/laser_drill/modules/" + id + ".json"))
                    .contains("draconicascension:" + id), id + " recipe result");
        }
    }

    @Test
    void drillOnlyModulesKeepLaser() {
        for (String key : LANG.keySet()) {
            if (!key.startsWith("item.draconicascension.item_") || !key.contains("_laser_")) continue;
            String id = key.substring("item.draconicascension.".length());
            if (SHARED_IDS.contains(id)) continue;
            assertTrue(LANG.get(key).getAsString().contains("Laser"), key);
        }
    }

    @Test
    void tooltipLinesFitBothMachines() {
        for (String id : SHARED_IDS) {
            String kind = kindOf(id);
            String first = lang("tooltip.draconicascension." + kind).toLowerCase(Locale.ROOT); // LaserModules.tip (that class needs Draconic)
            assertFalse(first.contains("drill") || first.contains("quarry") || first.contains("settings strip"), kind + ": " + first);
            List<String> keys = LaserModuleFit.tooltipKeys(kind, true);
            assertEquals(LaserModuleFit.DRILL_OR_QUARRY, keys.get(0), kind);
            for (String k : keys.subList(1, keys.size())) {
                String line = lang(k);
                assertTrue(line.startsWith("Laser Drill") || line.startsWith("Crystal Quarry:"), k + ": " + line);
            }
            String d = LaserModuleFit.drillKey(kind);
            if (d != null) assertTrue(LaserModuleFit.tooltipKeys(kind, false).contains(d), kind + ": the drill line stays with the switch off");
        }
    }
}
