package dev.restjack.draconicascension.laserdrill;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.laserdrill.LaserDrillLink.Status;
import dev.restjack.draconicascension.laserdrill.LaserLinkInfo.Now;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** #608: the Rift Link fallback reason, its once-per-reason limit, and the reach line's state. */
class LaserLinkInfoTest {
    private static final String K = "msg.draconicascension.laser_drill.link.";

    @Test
    void reasonForEachFallback() {
        assertNull(LaserLinkInfo.reasonKey(null, false), "no link used");
        assertNull(LaserLinkInfo.reasonKey(Status.SENT, true), "all went in");
        assertEquals(K + "too_far", LaserLinkInfo.reasonKey(Status.TOO_FAR, false));
        assertEquals(K + "unloaded", LaserLinkInfo.reasonKey(Status.UNLOADED, false));
        assertEquals(K + "other_dimension", LaserLinkInfo.reasonKey(Status.OTHER_DIMENSION, false));
        assertEquals(K + "full", LaserLinkInfo.reasonKey(Status.FULL, false));
        assertEquals(K + "vault_full", LaserLinkInfo.reasonKey(Status.FULL, true));
        assertEquals(K + "gone", LaserLinkInfo.reasonKey(Status.GONE, false));
        assertEquals(K + "vault_gone", LaserLinkInfo.reasonKey(Status.GONE, true));
        assertEquals(K + "no_access", LaserLinkInfo.reasonKey(Status.NOT_ALLOWED, false), "not the linking refusal's words");
        assertEquals(K + "vault_no_access", LaserLinkInfo.reasonKey(Status.NOT_ALLOWED, true));
        assertEquals(K + "no_power", LaserLinkInfo.reasonKey(Status.NO_POWER, false));
        assertEquals(K + "too_far", LaserLinkInfo.reasonKey(Status.TOO_FAR, true), "a vault out of range says the same");
    }

    @Test
    void eachReasonAtMostOnceAGap() {
        Map<Status, Long> last = new EnumMap<>(Status.class);
        assertTrue(LaserLinkInfo.due(last, Status.FULL, 1000));
        assertFalse(LaserLinkInfo.due(last, Status.FULL, 1001), "not again at once");
        assertTrue(LaserLinkInfo.due(last, Status.TOO_FAR, 1001), "another reason is said");
        assertFalse(LaserLinkInfo.due(last, Status.FULL, 1000 + LaserLinkInfo.REASON_GAP - 1));
        assertTrue(LaserLinkInfo.due(last, Status.FULL, 1000 + LaserLinkInfo.REASON_GAP), "once the gap is over");
        assertTrue(LaserLinkInfo.due(last, Status.FULL, 5), "the clock went back");
    }

    @Test
    void reachNow() {
        LaserDrillMath.Extras x = LaserDrillMath.Extras.DEFAULT;
        assertEquals(Now.OK, LaserLinkInfo.now(x, 0, false, true, 10 * 10, true));
        assertEquals(Now.MAYBE_UNLOADED, LaserLinkInfo.now(x, 0, false, true, 10 * 10, false));
        assertEquals(Now.TOO_FAR, LaserLinkInfo.now(x, 0, false, true, 65 * 65, true));
        assertEquals(Now.OTHER_DIMENSION, LaserLinkInfo.now(x, 1, false, false, 0, false));
        assertEquals(Now.ANYWHERE, LaserLinkInfo.now(x, 3, false, false, 0, false), "Chaotic from another dimension");
        assertEquals(Now.ANYWHERE, LaserLinkInfo.now(x, 0, true, false, 0, false), "#608: a Drake drill and a Rift Vault");
        LaserDrillMath.Extras off = new LaserDrillMath.Extras(x.linkRange(), x.crossDimensionFee(), false, x.pingRange(), x.pingCost(),
                new boolean[]{false, true, true, true});
        assertEquals(Now.OK, LaserLinkInfo.now(off, 0, true, true, 10 * 10, false), "a vault in range needs no loaded area");
        assertEquals(Now.TOO_FAR, LaserLinkInfo.now(off, 0, true, true, 65 * 65, true));
    }

    @Test
    void rangeKeys() {
        LaserDrillMath.Extras x = LaserDrillMath.Extras.DEFAULT;
        String r = "msg.draconicascension.laser_drill.reach.range.";
        assertEquals(r + "blocks", LaserLinkInfo.rangeKey(x, 0, false));
        assertEquals(r + "anywhere", LaserLinkInfo.rangeKey(x, 0, true), "#608: Drake and a vault");
        assertEquals(r + "dimension", LaserLinkInfo.rangeKey(x, 2, false));
        assertEquals(r + "anywhere", LaserLinkInfo.rangeKey(x, 3, false));
    }
}
