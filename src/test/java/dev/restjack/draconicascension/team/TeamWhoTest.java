package dev.restjack.draconicascension.team;

import dev.restjack.draconicascension.team.TeamRules.Scope;
import dev.restjack.draconicascension.team.TeamRules.Who;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Issue #135: the one shared check ({@link TeamRules.Who}). Every answer must match the older rule it replaces
 * ({@link TeamRules#mayEdit}, {@link TeamRules#allows}), so no save gets looser or stricter.
 */
class TeamWhoTest {
    private static final UUID OWNER = UUID.randomUUID(), PLAYER = UUID.randomUUID();

    // owner, teammate, ally, stranger, each with and without op; plus nobody owns it
    private static final Who OWN = new Who(false, true, true, false, false);
    private static final Who MATE = new Who(false, false, true, false, false);
    private static final Who ALLY = new Who(false, false, false, true, false);
    private static final Who STRANGER = new Who(false, false, false, false, false);
    private static final Who NOBODY = Who.nobody(false);

    @Test
    void mayEditMatchesTheOldRule() {
        for (Who w : new Who[]{OWN, MATE, ALLY, STRANGER, NOBODY}) {
            for (boolean op : new boolean[]{false, true}) {
                Who x = w.withOp(op);
                UUID owner = x.unowned() ? null : OWNER;
                UUID player = x.owner() ? OWNER : PLAYER;
                assertEquals(TeamRules.mayEdit(op, owner, player, x.team()), x.mayEdit(), x.toString());
            }
        }
        assertFalse(ALLY.mayEdit(), "an FTB ally may not change settings");
    }

    @Test
    void allowsMatchesTheOldRule() {
        for (Scope s : Scope.values()) {
            for (Who w : new Who[]{OWN, MATE, ALLY, STRANGER}) {
                for (boolean op : new boolean[]{false, true}) {
                    for (boolean opsPass : new boolean[]{false, true}) {
                        Who x = w.withOp(op);
                        assertEquals(TeamRules.allows(s, opsPass && op, x.owner(), x.team()), x.allows(s, opsPass), s + " " + x + " " + opsPass);
                    }
                }
            }
            assertTrue(NOBODY.allows(s, false), s + ": nobody owns it, so it is open");
        }
        assertFalse(ALLY.allows(Scope.TEAM, false), "an ally is not on the team");
        assertFalse(STRANGER.withOp(true).allows(Scope.PERSONAL, false), "ops pass only where the block says so");
        assertTrue(STRANGER.withOp(true).allows(Scope.PERSONAL, true));
    }

    @Test
    void memberIsOwnerOrTeam() {
        assertTrue(OWN.member());
        assertTrue(MATE.member());
        assertFalse(ALLY.member());
        assertFalse(STRANGER.withOp(true).member(), "ops are not members");
        assertFalse(NOBODY.member());
    }

    @Test
    void friendAddsAlliesButNotOps() {
        assertTrue(OWN.friend());
        assertTrue(MATE.friend());
        assertTrue(ALLY.friend(), "an FTB ally of the owner's team gets past a ward lock");
        assertFalse(STRANGER.friend());
        assertFalse(STRANGER.withOp(true).friend(), "ops get no pass at claims and wards");
        assertFalse(NOBODY.friend(), "a ward with no owner keeps everyone out, as before");
    }

    @Test
    void withOpKeepsTheRest() {
        Who x = MATE.withOp(true);
        assertTrue(x.op());
        assertEquals(MATE, x.withOp(false));
    }
}
