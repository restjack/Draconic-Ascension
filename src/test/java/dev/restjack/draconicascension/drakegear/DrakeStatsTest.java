package dev.restjack.draconicascension.drakegear;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.drakegear.DrakeStats.*;
import static org.junit.jupiter.api.Assertions.*;

class DrakeStatsTest {
    // Draconic's default item multipliers (EquipCfg) and Wyvern tier values
    private static final double M_PICK_DMG = 5.0, M_PICK_SWING = 1.2, M_SWORD_DMG = 7.0, M_SWORD_SWING = 1.6;
    private static final double WYVERN_SPEED = 15, WYVERN_DAMAGE = 1.25, WYVERN_SWING = 1.25;

    @Test
    void tierValueGivesTheConfiguredNumberBack() {
        assertEquals(1.2, tierValue(PICKAXE_DAMAGE, M_PICK_DMG), 1e-9);
        assertEquals(1.125, tierValue(PICKAXE_SWING, M_PICK_SWING), 1e-9);
        assertEquals(1.2, tierValue(SWORD_DAMAGE, M_SWORD_DMG), 1e-9);
        assertEquals(1.125, tierValue(SWORD_SWING, M_SWORD_SWING), 1e-9);
        // whatever Draconic's multiplier is, the player sees our number
        for (double m : new double[]{0.5, 1, 3.3, 5, 7, 12})
            assertEquals(8.4, shown(tierValue(8.4, m), m), 1e-9);
    }

    @Test
    void noMultiplierMeansNoDivision() {
        assertEquals(6.0, tierValue(6.0, 0), 1e-9);
        assertEquals(6.0, tierValue(6.0, -1), 1e-9);
        assertEquals(6.0, shown(6.0, 0), 1e-9);
    }

    @Test
    void drakeSitsBetweenNetheriteAndWyvern() {
        // pickaxe: Netherite 9 / 6 / 1.2
        assertTrue(9 < PICKAXE_SPEED && PICKAXE_SPEED < WYVERN_SPEED);
        assertTrue(6 <= PICKAXE_DAMAGE && PICKAXE_DAMAGE < WYVERN_DAMAGE * M_PICK_DMG);
        assertTrue(1.2 < PICKAXE_SWING && PICKAXE_SWING < WYVERN_SWING * M_PICK_SWING);
        // sword: Netherite 8 / 1.6
        assertTrue(8 < SWORD_DAMAGE && SWORD_DAMAGE < WYVERN_DAMAGE * M_SWORD_DMG);
        assertTrue(1.6 < SWORD_SWING && SWORD_SWING < WYVERN_SWING * M_SWORD_SWING);
        // decided numbers (owner 2026-11-29)
        assertEquals(6.25, WYVERN_DAMAGE * M_PICK_DMG, 1e-9);
        assertEquals(8.75, WYVERN_DAMAGE * M_SWORD_DMG, 1e-9);
        assertEquals(2.0, WYVERN_SWING * M_SWORD_SWING, 1e-9);
    }

    @Test
    void gearDefaults() {
        assertEquals(2, GRID);
        assertEquals(8, CHEST_ARMOR);
        assertEquals(3.0, CHEST_TOUGHNESS, 1e-9);
        assertEquals(0.1, CHEST_KNOCKBACK, 1e-9);
        assertEquals(1_000_000L, TOOL_ENERGY);
        assertEquals(2_000_000L, CHEST_ENERGY);
        // a full charge from empty takes the same time on the tools and the chestpiece
        assertEquals(TOOL_ENERGY / TOOL_TRANSFER, CHEST_ENERGY / CHEST_TRANSFER);
    }
}
