package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.deco.TrophyPedestalRules.Action;
import dev.restjack.draconicascension.team.TeamRules;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Issue #127: what a click on a Trophy Pedestal does, and that a pedestal saved before owners loads spinning and is
 * claimed by the first player who puts or takes. The GameTest {@code deco_trophy_pedestal_old_save_claimed} loads a
 * real old save.
 */
class TrophyPedestalRulesTest {
    private static final UUID OWNER = UUID.randomUUID(), STRANGER = UUID.randomUUID();

    @Test
    void clicks() {
        assertEquals(Action.PUT, TrophyPedestalRules.of(false, false, false), "item in hand, empty pedestal: put");
        assertEquals(Action.TAKE, TrophyPedestalRules.of(true, true, false), "empty hand, shows an item: take");
        assertEquals(Action.TAKE, TrophyPedestalRules.of(true, false, false), "item in hand while it shows one: take (as before)");
        assertEquals(Action.NONE, TrophyPedestalRules.of(false, true, false), "empty hand, empty pedestal: nothing");
        assertEquals(Action.TOGGLE_SPIN, TrophyPedestalRules.of(true, true, true), "sneak + empty hand: spin toggle");
        assertEquals(Action.TOGGLE_SPIN, TrophyPedestalRules.of(false, true, true), "the toggle works on an empty pedestal too");
    }

    @Test
    void oldSaveSpins() {
        assertTrue(TrophyPedestalRules.SPIN_DEFAULT, "new pedestals spin, as all did before");
        assertTrue(TrophyPedestalRules.spinOf(null), "no spin key (old save): spinning");
        assertFalse(TrophyPedestalRules.spinOf(false));
        assertTrue(TrophyPedestalRules.spinOf(true));
    }

    @Test
    void oldSaveIsClaimedByTheFirstPlayer() {
        assertTrue(TeamRules.mayEdit(false, null, STRANGER, false), "no owner (old save): anyone may put or take");
        assertTrue(TrophyPedestalRules.claims(null), "and doing so claims it");
        assertFalse(TrophyPedestalRules.claims(OWNER), "an owned pedestal is never re-claimed");
    }

    @Test
    void ownedLock() {
        assertTrue(TeamRules.mayEdit(false, OWNER, OWNER, false), "the owner");
        assertTrue(TeamRules.mayEdit(false, OWNER, STRANGER, true), "the owner's team");
        assertTrue(TeamRules.mayEdit(true, OWNER, STRANGER, false), "an op");
        assertFalse(TeamRules.mayEdit(false, OWNER, STRANGER, false), "not a stranger");
    }

    /** #151: only an owned pedestal with an item, broken by someone who may not take it out, keeps the item on itself. */
    @Test
    void strangerBreakKeepsItemOnPedestal() {
        assertTrue(TrophyPedestalRules.keepsItemOnPedestal(true, true, false), "stranger or explosion: the item stays on the pedestal item");
        assertFalse(TrophyPedestalRules.keepsItemOnPedestal(true, true, true), "owner, team or op: the item drops as before");
        assertFalse(TrophyPedestalRules.keepsItemOnPedestal(false, true, false), "unowned (old save): drops as before");
        assertFalse(TrophyPedestalRules.keepsItemOnPedestal(true, false, false), "nothing shown: a plain pedestal drops");
    }
}
