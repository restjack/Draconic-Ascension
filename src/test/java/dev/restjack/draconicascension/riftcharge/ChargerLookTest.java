package dev.restjack.draconicascension.riftcharge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #496: every Rift Charger id has its own look; none falls back to Wyvern. */
class ChargerLookTest {
    @Test
    void eachTierIdGetsItsOwnTiersLook() {
        for (int tier = 0; tier < ChargeLogic.TIER_NAMES.length; tier++) {
            String id = ChargeLogic.TIER_NAMES[tier] + "_rift_charger";
            assertEquals(tier, ChargeLogic.look(id), id);
        }
    }

    @Test
    void theCreativeChargerTakesTheChaoticLookNotWyvern() {
        String id = "creative_rift_charger";
        assertEquals(ChargeLogic.CHAOTIC, ChargeLogic.look(id), "Creative runs on Chaotic numbers, as the Creative Field Crystal");
        assertNotEquals(ChargeLogic.WYVERN, ChargeLogic.look(id));
    }

    @Test
    void anUnknownIdIsNotSilentlyATier() {
        assertEquals(-1, ChargeLogic.look("rift_charger"));
    }
}
