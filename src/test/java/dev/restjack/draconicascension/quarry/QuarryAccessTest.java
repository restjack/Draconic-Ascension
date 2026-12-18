package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.team.TeamRules.Who;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #584: the Crystal Quarry's access levels. */
class QuarryAccessTest {
    private static final Who OWNER = new Who(false, true, true, false, false);
    private static final Who MATE = new Who(false, false, true, false, false);
    private static final Who ALLY = new Who(false, false, false, true, false);
    private static final Who STRANGER = new Who(false, false, false, false, false);
    private static final Who OP = new Who(false, false, false, false, true);
    private static final Who NOBODY_OWNS = Who.nobody(false);

    @Test
    void teamIsTheDefaultAndAsBefore() {
        assertEquals(QuarryAccess.TEAM, QuarryAccess.DEFAULT);
        for (Who w : new Who[]{OWNER, MATE, OP, NOBODY_OWNS}) assertEquals(w.mayEdit(), QuarryAccess.allows(w, QuarryAccess.TEAM));
        assertFalse(QuarryAccess.allows(STRANGER, QuarryAccess.TEAM));
        assertFalse(QuarryAccess.allows(ALLY, QuarryAccess.TEAM), "an FTB ally is not the team");
    }

    @Test
    void ownerOnly() {
        assertTrue(QuarryAccess.allows(OWNER, QuarryAccess.OWNER));
        assertFalse(QuarryAccess.allows(MATE, QuarryAccess.OWNER));
        assertFalse(QuarryAccess.allows(STRANGER, QuarryAccess.OWNER));
        assertTrue(QuarryAccess.allows(OP, QuarryAccess.OWNER), "ops pass");
        assertTrue(QuarryAccess.allows(NOBODY_OWNS, QuarryAccess.OWNER), "nobody owns it: open");
    }

    @Test
    void anyone() {
        for (Who w : new Who[]{OWNER, MATE, ALLY, STRANGER, OP, NOBODY_OWNS}) assertTrue(QuarryAccess.allows(w, QuarryAccess.ANYONE));
    }

    @Test
    void onlyTheOwnerChangesTheLevel() {
        assertTrue(QuarryAccess.mayChangeLevel(OWNER));
        assertTrue(QuarryAccess.mayChangeLevel(OP));
        assertTrue(QuarryAccess.mayChangeLevel(NOBODY_OWNS));
        assertFalse(QuarryAccess.mayChangeLevel(MATE));
        assertFalse(QuarryAccess.mayChangeLevel(STRANGER));
    }

    @Test
    void oddSavesLoadAsTheDefault() {
        assertEquals(QuarryAccess.DEFAULT, QuarryAccess.load(-1));
        assertEquals(QuarryAccess.DEFAULT, QuarryAccess.load(7));
        assertEquals(QuarryAccess.ANYONE, QuarryAccess.load(2));
        assertEquals(QuarryAccess.OWNER, QuarryAccess.load(0));
    }
}
