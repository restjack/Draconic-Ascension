package dev.restjack.draconicascension.repair;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** #602: the one-time update of old Repair Station tier rules ({@link RepairRulesMigration}). */
class RepairRulesMigrationTest {
    static final List<String> OLD = List.of("minecraft:netherite_*=draconic", "minecraft:elytra=draconic",
            "minecraft:mace=draconic", "minecraft:trident=draconic", "minecraft:*=wyvern");

    @Test
    void oldDefaultMigrates() {
        assertEquals(OLD, RepairLogic.Tuning.OLD_DEFAULT_RULES, "the old default as it shipped before #602");
        var r = RepairRulesMigration.migrate(0, new ArrayList<>(OLD));
        assertEquals(1, r.version());
        assertTrue(r.changed());
        assertEquals(List.of("minecraft:netherite_*=draconic", "minecraft:elytra=draconic", "minecraft:mace=draconic",
                "minecraft:trident=draconic", "minecraft:diamond_*=wyvern", "minecraft:*=drake"), r.newRules());
        assertEquals(RepairLogic.Tuning.DEFAULT_RULES, r.newRules());
        assertTrue(RepairRulesMigration.migrate(0, List.of(" minecraft:netherite_*=draconic", "minecraft:elytra=draconic",
                "minecraft:mace=draconic", "minecraft:trident=draconic", "minecraft:*=wyvern ")).changed(), "spaces around a line do not count");
    }

    @Test
    void customRulesStay() {
        List<String> added = new ArrayList<>(OLD);
        added.add(0, "minecraft:shears=chaotic");
        List<String> changed = new ArrayList<>(OLD);
        changed.set(4, "minecraft:*=draconic");
        List<String> reordered = new ArrayList<>(OLD);
        java.util.Collections.swap(reordered, 0, 1);
        for (Object rules : List.of(added, changed, reordered, OLD.subList(0, 4), List.of(), RepairLogic.Tuning.DEFAULT_RULES)) {
            var r = RepairRulesMigration.migrate(0, rules);
            assertFalse(r.changed(), "kept: " + rules);
            assertEquals(1, r.version(), "the version is still saved, so it never looks again");
        }
        assertFalse(RepairRulesMigration.migrate(0, null).changed(), "a missing value stays missing");
        assertFalse(RepairRulesMigration.migrate(0, "minecraft:*=wyvern").changed(), "not a list");
    }

    @Test
    void secondRunIsANoOp() {
        var first = RepairRulesMigration.migrate(0, OLD);
        var again = RepairRulesMigration.migrate(first.version(), OLD);
        assertFalse(again.changed(), "a file at the current version is not touched, even with the old rules");
        assertEquals(RepairRulesMigration.CURRENT, again.version());
        assertEquals(0, RepairRulesMigration.version(null));
        assertEquals(0, RepairRulesMigration.version("1"));
        assertEquals(1, RepairRulesMigration.version(1));
        assertEquals(1, RepairRulesMigration.version(0), "#673: a stored 0 came from the old Reset");
    }

    @Test
    void logLineIsOneLine() {
        String line = RepairRulesMigration.logLine();
        assertFalse(line.contains("\n"));
        assertTrue(line.contains("minecraft:*=drake") && line.contains("#602"));
    }
}
