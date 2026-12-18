package dev.restjack.draconicascension.solar.client;

import dev.restjack.draconicascension.ui.SidesLayout;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #564: the Solar Crystal's Sides page holds the shared square and list, with room for the note beside them. */
class SolarSidesLayoutTest {
    /** The player inventory's title row starts here (bottom-left, 7 px up, 76 px of slots, a 10 px title). */
    private static final int INVENTORY_TOP = SolarScreen.H - 7 - 76 - 10;

    @Test
    void thePickerFitsThePage() {
        int w = SidesLayout.fullWidth(SidesLayout.INLINE), h = SidesLayout.fullHeight(SidesLayout.INLINE);
        assertTrue(SolarScreen.CY + h <= INVENTORY_TOP, "the square stays above the inventory: " + (SolarScreen.CY + h) + " > " + INVENTORY_TOP);
        assertTrue(SolarScreen.CW - w - 4 >= 56, "room for the Out note beside the picker: " + (SolarScreen.CW - w - 4));
    }
}
