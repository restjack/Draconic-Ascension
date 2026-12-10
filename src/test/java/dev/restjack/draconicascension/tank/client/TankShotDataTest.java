package dev.restjack.draconicascension.tank.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.tank.TankLogic;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #258: the Rift Tank's export shots show numbers the tier really has. */
class TankShotDataTest {
    private static final TankLogic.Tuning U = TankLogic.DEFAULT;

    @Test
    void everyTierStaysInsideItsLimits() {
        for (int t = 0; t < TankLogic.TIERS; t++) {
            JsonObject o = TankShotData.view(t, true);
            assertEquals(t, o.get("tier").getAsInt());
            assertEquals(U.fluids(t), o.getAsJsonArray("slots").size(), "one row per fluid slot of the tier");
            assertEquals(U.fluids(t), o.getAsJsonArray("hist").size());
            long cap = o.get("cap").getAsLong();
            assertEquals(U.capacity(t), cap);
            for (JsonElement e : o.getAsJsonArray("slots")) {
                long a = e.getAsJsonObject().get("a").getAsLong();
                assertTrue(a >= 0 && a <= cap, "slot amount within mB per slot");
            }
            int max = o.get("maxrate").getAsInt();
            assertEquals(U.maxRate()[t], max);
            for (JsonElement e : o.getAsJsonArray("rates")) assertTrue(e.getAsInt() <= max, "side rate within the tier's most");
            assertEquals(U.cardSlots()[t], o.get("cards").getAsInt());
            long cards = o.getAsJsonArray("kinds").asList().stream().filter(k -> !k.getAsString().isEmpty()).count();
            assertTrue(cards <= U.cardSlots()[t]);
            assertTrue(o.get("op").getAsLong() <= o.get("opcap").getAsLong());
            assertEquals(U.buffer()[t], o.get("opcap").getAsLong());
            assertTrue(o.get("xp").getAsLong() <= o.get("xpcap").getAsLong());
            assertEquals(U.crosses(t), o.get("crosses").getAsBoolean());
        }
    }

    @Test
    void theShotsTierScrollsTheFluidList() {
        JsonObject o = TankShotData.view(TankShotData.TIER, true);
        assertEquals(8, o.getAsJsonArray("slots").size(), "8 slots: more than the Fluids page shows");
        assertEquals(1_024_000, o.get("cap").getAsLong());
        assertEquals(2_000, o.get("maxrate").getAsInt());
    }

    @Test
    void notLinkedHasNoSlots() {
        assertFalse(TankShotData.view(TankShotData.TIER, false).has("slots"));
    }
}
