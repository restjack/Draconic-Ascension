package dev.restjack.draconicascension.nexus;

import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static dev.restjack.draconicascension.nexus.NexusLogic.*;
import static org.junit.jupiter.api.Assertions.*;

/** #12: the Chaotic Rift Nexus rules, and the Rift fees of a channel it links. */
class NexusLogicTest {
    private static final Tuning T = Tuning.DEFAULT;

    @Test
    void defaultsAreTheCapstoneNumbers() {
        assertEquals(250_000L, T.upkeep());
        assertEquals(300_000_000L, T.buffer());
        assertEquals(5, T.resumeSeconds());
        assertEquals(5_000_000L, perSecond(T));
        // the buffer holds one minute of upkeep
        assertEquals(60, secondsLeft(T.buffer(), T));
    }

    @Test
    void stateOrder() {
        long full = T.buffer();
        assertEquals(DISABLED, decide(false, true, true, false, true, full, T), "the switch wins");
        assertEquals(NO_OWNER, decide(true, false, true, false, true, full, T));
        assertEquals(OFF, decide(true, true, false, false, true, full, T));
        assertEquals(STANDBY, decide(true, true, true, true, true, full, T));
        assertEquals(LINKED, decide(true, true, true, false, false, full, T));
        assertEquals(NO_POWER, decide(true, true, true, false, false, 0, T));
    }

    @Test
    void resumeNeedsMoreThanKeepingOn() {
        long oneSecond = perSecond(T);
        assertEquals(LINKED, decide(true, true, true, false, true, oneSecond, T), "a running link keeps on with one second");
        assertEquals(NO_POWER, decide(true, true, true, false, true, oneSecond - 1, T), "less than a second pauses it");
        assertEquals(NO_POWER, decide(true, true, true, false, false, oneSecond * 4, T), "a paused one waits for 5 seconds");
        assertEquals(LINKED, decide(true, true, true, false, false, oneSecond * 5, T));
    }

    @Test
    void onlyALinkedNexusPays() {
        for (int s = 0; s < STATE_KEYS.length; s++) assertEquals(s == LINKED ? perSecond(T) : 0, drain(s, T), STATE_KEYS[s]);
        assertEquals(0, perSecond(new Tuning(0, 1, 1)));
        assertEquals(Long.MAX_VALUE, secondsLeft(5, new Tuning(0, 1, 1)));
        assertEquals(Long.MAX_VALUE, perSecond(new Tuning(Long.MAX_VALUE, 1, 1)), "no overflow");
        assertEquals(Long.MAX_VALUE, needed(new Tuning(Long.MAX_VALUE / 30, 1, 1000), false), "no overflow");
    }

    @Test
    void statusColours() {
        assertEquals(StatusState.WORKING, statusState(LINKED));
        assertEquals(StatusState.WAITING, statusState(NO_POWER));
        assertEquals(StatusState.WAITING, statusState(STANDBY));
        assertEquals(StatusState.STOPPED, statusState(OFF));
        assertEquals(StatusState.STOPPED, statusState(DISABLED));
        assertEquals(15, comparator(LINKED));
        assertEquals(0, comparator(NO_POWER));
        assertEquals("off", stateKey(-3));
    }

    @Test
    void coversOwnerAndTeamOnly() {
        UUID me = UUID.randomUUID(), other = UUID.randomUUID(), team = UUID.randomUUID();
        assertTrue(covers(me, team, me, null), "my channel");
        assertTrue(covers(me, team, other, team), "my team's channel");
        assertFalse(covers(me, team, other, null), "someone else's channel");
        assertFalse(covers(me, null, other, team), "no team on the link");
        assertFalse(covers(me, team, null, null));
    }

    @Test
    void linkedFeesCrossEveryTier() {
        RiftLogic.Tuning t = RiftLogic.Tuning.DEFAULT;
        RiftLogic.End over = new RiftLogic.End("minecraft:overworld", 0, 64, 0, RiftLogic.DRAKE, false);
        RiftLogic.End nether = new RiftLogic.End("minecraft:the_nether", 10, 64, 10, RiftLogic.DRAKE, false);
        RiftLogic.End far = new RiftLogic.End("minecraft:overworld", 5000, 64, 0, RiftLogic.DRAKE, false);
        RiftLogic.Fees plain = RiftLogic.fees(t, false, 0, false), linked = RiftLogic.fees(t, false, 0, true);
        assertFalse(plain.reaches(over, nether), "a Drake crystal can't cross alone");
        assertTrue(linked.reaches(over, nether), "the Nexus link crosses");
        assertFalse(linked.reaches(over, far), "reach inside one dimension is unchanged");
        assertEquals(plain.pct(over, far), linked.pct(over, far), 1e-9, "same-dimension fee unchanged");
        assertEquals(t.feeCrossPct() * t.tierMult(RiftLogic.DRAKE, RiftLogic.DRAKE), linked.pct(over, nether), 1e-9, "cross fee, no upgrade factor");
        RiftLogic.End upOver = new RiftLogic.End("minecraft:overworld", 0, 64, 0, RiftLogic.DRAKE, true);
        RiftLogic.End upNether = new RiftLogic.End("minecraft:the_nether", 0, 64, 0, RiftLogic.DRAKE, true);
        assertTrue(linked.pct(upOver, upNether) < plain.pct(upOver, upNether), "cheaper than the Dimensional Upgrade");
        RiftLogic.End creative = new RiftLogic.End("minecraft:the_nether", 0, 64, 0, RiftLogic.CREATIVE, false);
        assertEquals(0, linked.pct(over, creative), 1e-9);
    }
}
