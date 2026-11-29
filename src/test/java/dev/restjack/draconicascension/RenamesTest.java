package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RenamesTest {
    @Test
    void basicBecomesDrake() {
        for (String f : new String[]{"field_crystal", "ward_crystal", "rift_crystal", "rift_charger", "solar_crystal"})
            assertEquals("drake_" + f, Renames.current("basic_" + f));
    }

    @Test
    void chainsEndAtTheNewestName() {
        assertEquals("drake_rift_crystal", Renames.current("rift_gate"), "Rift Gate -> Basic -> Drake");
        assertEquals(List.of("rift_gate", "basic_rift_crystal"), Renames.oldNames("drake_rift_crystal"));
        assertEquals(List.of("rift_relay", "rift_alarm"), Renames.oldNames("rift_meter"));
        assertEquals("wyvern_field_crystal", Renames.current("wyvern_field_crystal"), "never renamed: unchanged");
        assertTrue(Renames.oldNames("wyvern_field_crystal").isEmpty());
    }

    @Test
    void noNewNameIsAlsoAnOldOne() {
        // an alias whose target is itself renamed would load as a missing id
        for (String old : Renames.table().keySet()) assertFalse(Renames.table().containsKey(Renames.current(old)), old);
    }

    @Test
    void tierNamesStartAtDrake() {
        assertEquals("drake", dev.restjack.draconicascension.fieldcrystal.FieldLogic.TIER_NAMES[0]);
        assertEquals("drake", dev.restjack.draconicascension.ward.WardLogic.TIER_NAMES[0]);
        assertEquals("drake", dev.restjack.draconicascension.rift.RiftLogic.TIER_NAMES[0]);
        assertEquals("drake", dev.restjack.draconicascension.riftcharge.ChargeLogic.TIER_NAMES[0]);
        assertEquals("drake", dev.restjack.draconicascension.solar.SolarLogic.TIER_NAMES[0]);
    }
}
