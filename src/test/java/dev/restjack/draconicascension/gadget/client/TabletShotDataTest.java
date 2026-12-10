package dev.restjack.draconicascension.gadget.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.tablet.TabletLogic;
import dev.restjack.draconicascension.tablet.TabletService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #258: the Portal Tablet's export shots: charge within the tier, the real cooldown, cards that say it. */
class TabletShotDataTest {
    private static final TabletLogic.Tuning T = TabletLogic.Tuning.DEFAULT;

    @Test
    void chargeStaysInsideEachTiersCapacity() {
        for (int t = 0; t < 4; t++) {
            JsonObject o = TabletShotData.state(t, TabletService.TAB_PORTAL, true);
            long e = o.get("e").getAsLong(), m = o.get("m").getAsLong();
            assertEquals(TabletLogic.capacity(T, t), m);
            assertTrue(e > 0 && e <= m, "charge within capacity at tier " + t);
            assertEquals(TabletLogic.portalsAtOnce(T, t), o.get("max").getAsInt());
        }
        assertEquals(21_500_000L, TabletShotData.charge(TabletLogic.DRACONIC), "the Draconic shot keeps its old number");
    }

    @Test
    void cooldownShotIsWithinTheRealCooldownAndTheCardsSayIt() {
        long cd = TabletShotData.cooldownShown();
        assertTrue(cd > 0 && cd <= T.cooldownTicks());
        JsonObject o = TabletShotData.state(3, TabletService.TAB_PORTAL, true, cd);
        assertEquals(cd, o.get("cd").getAsLong());
        assertEquals(T.cooldownTicks(), o.get("cdmax").getAsInt());
        assertEquals("cooldown", o.getAsJsonObject("sel").get("why").getAsString(), "the picked card says cooldown, not Ready");
        assertEquals("cooldown", o.getAsJsonObject("rec").get("why").getAsString());
        assertEquals("cooldown", o.getAsJsonObject("back").get("why").getAsString());
        for (JsonElement w : o.getAsJsonArray("wheel")) assertTrue(w.getAsJsonObject().has("why"), "no card reads Ready during the cooldown");
    }

    @Test
    void readyWhenNoCooldown() {
        JsonObject o = TabletShotData.state(3, TabletService.TAB_PORTAL, true);
        assertFalse(o.getAsJsonObject("sel").has("why"));
        assertFalse(o.getAsJsonObject("rec").has("why"));
    }

    @Test
    void belowDraconicNoRecallAndNoOtherDimension() {
        JsonObject o = TabletShotData.state(0, TabletService.TAB_POINTS, true);
        assertEquals("no_recall", o.getAsJsonObject("rec").get("why").getAsString());
        int active = 0;
        for (JsonElement p : o.getAsJsonArray("lib")) if (p.getAsJsonObject().get("act").getAsBoolean()) active++;
        assertEquals(TabletLogic.activeMax(T, 0), active);
    }
}
