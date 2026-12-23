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
        assertEquals(Now.OK, LaserLinkInfo.now(x, 0, false, true, 5000 * 5000, true), "#608 round 2: no distance limit");
        assertEquals(Now.MAYBE_UNLOADED, LaserLinkInfo.now(x, 0, false, true, 5000 * 5000, false), "a far chest still needs its area loaded");
        assertEquals(Now.OTHER_DIMENSION, LaserLinkInfo.now(x, 0, false, false, 0, false), "Drake: its own dimension only");
        assertEquals(Now.OTHER_DIMENSION, LaserLinkInfo.now(x, 1, false, false, 0, false), "Wyvern: its own dimension only");
        assertEquals(Now.ELSEWHERE, LaserLinkInfo.now(x, 2, false, false, 0, false), "Draconic: a chest in another dimension, if loaded there");
        assertEquals(Now.ELSEWHERE, LaserLinkInfo.now(x, 3, false, false, 0, false), "Chaotic too");
        assertEquals(Now.ANYWHERE, LaserLinkInfo.now(x, 0, true, false, 0, false), "#608: a Drake drill and a Rift Vault");
        LaserDrillMath.Extras off = new LaserDrillMath.Extras(new int[]{64, 0, 0, 0}, x.crossDimensionFee(), false, x.pingRange(), x.pingCost(),
                new boolean[]{false, true, true, false});
        assertEquals(Now.OK, LaserLinkInfo.now(off, 0, true, true, 10 * 10, false), "a vault in range needs no loaded area");
        assertEquals(Now.TOO_FAR, LaserLinkInfo.now(off, 0, true, true, 65 * 65, true), "a server's limit of 64 blocks");
        assertEquals(Now.TOO_FAR, LaserLinkInfo.now(off, 0, false, true, 65 * 65, true));
        assertEquals(Now.ANYWHERE, LaserLinkInfo.now(off, 3, true, false, 0, false), "a vault by the chest rules, from another dimension");
    }

    @Test
    void rangeKeys() {
        LaserDrillMath.Extras x = LaserDrillMath.Extras.DEFAULT;
        String r = "msg.draconicascension.laser_drill.reach.range.";
        assertEquals(r + "dimension", LaserLinkInfo.rangeKey(x, 0, false), "#608 round 2: Drake, this dimension");
        assertEquals(r + "dimension", LaserLinkInfo.rangeKey(x, 1, false));
        assertEquals(r + "any_fee", LaserLinkInfo.rangeKey(x, 2, false), "Draconic: any dimension (fee per item)");
        assertEquals(r + "any", LaserLinkInfo.rangeKey(x, 3, false), "Chaotic: any dimension");
        assertEquals(r + "anywhere", LaserLinkInfo.rangeKey(x, 0, true), "#608: Drake and a vault");
        LaserDrillMath.Extras lim = new LaserDrillMath.Extras(new int[]{64, 0, 100, 200}, 50, false);
        assertEquals(r + "blocks", LaserLinkInfo.rangeKey(lim, 0, false), "a server's limit");
        assertEquals(r + "blocks_any_fee", LaserLinkInfo.rangeKey(lim, 2, false));
        assertEquals(r + "blocks_any", LaserLinkInfo.rangeKey(lim, 3, false));
        // #643: with linkVaultAnywhere off, a vault follows the chest rules but never pays the fee
        LaserDrillMath.Extras off = new LaserDrillMath.Extras(x.linkRange(), x.crossDimensionFee(), false, x.pingRange(), x.pingCost(),
                new boolean[]{false, false, false, false});
        assertEquals(r + "any", LaserLinkInfo.rangeKey(off, 2, true), "Draconic vault: no fee words");
        assertEquals(r + "any_fee", LaserLinkInfo.rangeKey(off, 2, false), "a Draconic chest still pays");
        assertEquals(r + "dimension", LaserLinkInfo.rangeKey(off, 0, true), "Drake vault: this dimension");
        LaserDrillMath.Extras limOff = new LaserDrillMath.Extras(new int[]{64, 0, 100, 200}, 50, false, x.pingRange(), x.pingCost(),
                new boolean[]{false, false, false, false});
        assertEquals(r + "blocks_any", LaserLinkInfo.rangeKey(limOff, 2, true), "a limited Draconic vault: no fee words");
    }

    @Test
    void otherDimensionSaysOutOfReach() {
        // #646: a tier that can't cross dimensions says so, not just where the link is
        String other = LaserModuleGuideTest.LANG.get(LaserLinkInfo.REACH + "now.other_dimension").getAsString();
        assertTrue(other.contains("out of reach"), other);
        String elsewhere = LaserModuleGuideTest.LANG.get(LaserLinkInfo.REACH + "now.elsewhere").getAsString();
        assertFalse(elsewhere.contains("out of reach"), "a tier that does cross dimensions");
    }

    @Test
    void groupsFollowTheServersRules() {
        // #645: the defaults
        var d = LaserDrillMath.Extras.DEFAULT;
        var g = LaserLinkInfo.groups(d, true);
        assertEquals(3, g.size());
        assertEquals(new LaserLinkInfo.Group(LaserLinkInfo.REACH + "range.dimension", 0, java.util.List.of(0, 1)), g.get(0));
        assertEquals(new LaserLinkInfo.Group(LaserLinkInfo.REACH + "range.any_fee", 0, java.util.List.of(2)), g.get(1));
        assertEquals(new LaserLinkInfo.Group(LaserLinkInfo.REACH + "range.any", 0, java.util.List.of(3)), g.get(2));
        assertTrue(LaserLinkInfo.noLimit(d));
        assertEquals(java.util.List.of(0, 1, 2, 3), LaserLinkInfo.vaultAnywhereTiers(d));
        // the Tank Link pays no fee: Draconic and Chaotic read the same
        var t = LaserLinkInfo.groups(d, false);
        assertEquals(2, t.size());
        assertEquals(java.util.List.of(2, 3), t.get(1).tiers());
        // a server that opens Wyvern, limits Drake to 64 blocks and keeps Chaotic's vault to the chest rules
        var x = new LaserDrillMath.Extras(new int[]{64, 0, 0, 0}, 50, false, new int[]{8, 16, 24, 32}, 10_000, new boolean[]{true, true, true, false},
                new LaserDrillMath.LinkDimensions[]{LaserDrillMath.LinkDimensions.SAME, LaserDrillMath.LinkDimensions.ANY,
                        LaserDrillMath.LinkDimensions.ANY_WITH_FEE, LaserDrillMath.LinkDimensions.ANY});
        var s = LaserLinkInfo.groups(x, true);
        assertEquals(new LaserLinkInfo.Group(LaserLinkInfo.REACH + "range.blocks", 64, java.util.List.of(0)), s.get(0));
        assertEquals(java.util.List.of(1, 3), s.get(1).tiers(), "Wyvern and Chaotic: any dimension");
        assertEquals(java.util.List.of(2), s.get(2).tiers());
        assertFalse(LaserLinkInfo.noLimit(x));
        assertEquals(java.util.List.of(0, 1, 2), LaserLinkInfo.vaultAnywhereTiers(x));
    }
}
