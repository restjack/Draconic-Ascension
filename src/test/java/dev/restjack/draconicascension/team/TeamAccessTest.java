package dev.restjack.draconicascension.team;

import dev.restjack.draconicascension.celestial.CelestialLogic;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.riftcharge.ChargeLogic;
import dev.restjack.draconicascension.team.TeamRules.Scope;
import dev.restjack.draconicascension.ward.WardLogic;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Issue #14: the one owner / team rule (TeamRules, the pure half of TeamAccess), and every feature that now uses it, for owner, teammate, stranger and op. */
class TeamAccessTest {
    private static final UUID OWNER = UUID.randomUUID(), MATE = UUID.randomUUID(), STRANGER = UUID.randomUUID();

    @Test
    void scopesKeepTheSavedOrder() {
        // the Rift Charger, Dislocator Pedestal and Rift channels saved 0 / 1 / 2 before; the order must not move
        assertEquals(Scope.PERSONAL, Scope.of(0));
        assertEquals(Scope.TEAM, Scope.of(1));
        assertEquals(Scope.PUBLIC, Scope.of(2));
        assertEquals(Scope.PERSONAL, Scope.of(-3));
        assertEquals(Scope.PUBLIC, Scope.of(9));
        assertEquals(ChargeLogic.ACCEPT_OWNER, Scope.PERSONAL.ordinal());
        assertEquals(ChargeLogic.ACCEPT_TEAM, Scope.TEAM.ordinal());
        assertEquals(ChargeLogic.ACCEPT_ANYONE, Scope.PUBLIC.ordinal());
        assertEquals(PedestalLogic.PRIVATE, Scope.PERSONAL.ordinal());
        assertEquals(PedestalLogic.TEAM, Scope.TEAM.ordinal());
        assertEquals(PedestalLogic.PUBLIC, Scope.PUBLIC.ordinal());
        assertEquals("access.draconicascension.scope.team", Scope.TEAM.key());
    }

    @Test
    void settingsOwnerTeamOrOp() {
        assertTrue(TeamRules.mayEdit(false, OWNER, OWNER, false), "owner");
        assertTrue(TeamRules.mayEdit(false, OWNER, MATE, true), "teammate");
        assertFalse(TeamRules.mayEdit(false, OWNER, STRANGER, false), "stranger");
        assertTrue(TeamRules.mayEdit(true, OWNER, STRANGER, false), "op");
        assertTrue(TeamRules.mayEdit(false, null, STRANGER, false), "nobody owns it yet");
        // the Rift rule is the same rule
        assertEquals(TeamRules.mayEdit(false, OWNER, STRANGER, false), RiftLogic.mayEdit(false, OWNER, STRANGER, false));
        assertEquals(TeamRules.mayEdit(false, OWNER, MATE, true), RiftLogic.seesAll(false, OWNER, MATE, true));
    }

    @Test
    void useUnderEachScope() {
        for (Scope s : Scope.values()) {
            assertTrue(TeamRules.allows(s, false, true, false), s + " owner");
            assertTrue(TeamRules.allows(s, true, false, false), s + " op");
        }
        assertFalse(TeamRules.allows(Scope.PERSONAL, false, false, true), "personal: teammate");
        assertTrue(TeamRules.allows(Scope.TEAM, false, false, true), "team: teammate");
        assertFalse(TeamRules.allows(Scope.TEAM, false, false, false), "team: stranger");
        assertTrue(TeamRules.allows(Scope.PUBLIC, false, false, false), "public: stranger");
    }

    @Test
    void chargerAcceptIsTheSharedScope() {
        for (int mode = -1; mode <= 3; mode++)
            for (boolean owner : new boolean[]{false, true})
                for (boolean team : new boolean[]{false, true}) {
                    boolean old = switch (mode) {
                        case ChargeLogic.ACCEPT_ANYONE -> true;
                        case ChargeLogic.ACCEPT_TEAM -> owner || team;
                        default -> owner;
                    };
                    assertEquals(old, ChargeLogic.accepts(mode, owner, team), "mode " + mode + " owner " + owner + " team " + team);
                }
    }

    @Test
    void pedestalAccessIsTheSharedScope() {
        assertTrue(PedestalLogic.mayUse(PedestalLogic.PRIVATE, true, false));
        assertFalse(PedestalLogic.mayUse(PedestalLogic.PRIVATE, false, true));
        assertTrue(PedestalLogic.mayUse(PedestalLogic.TEAM, false, true));
        assertFalse(PedestalLogic.mayUse(PedestalLogic.TEAM, false, false));
        assertTrue(PedestalLogic.mayUse(PedestalLogic.PUBLIC, false, false));
        assertFalse(PedestalLogic.mayUse(-5, false, true), "bad saved value clamps to Personal");
    }

    @Test
    void celestialRulesKeepTheirMeaning() {
        int any = CelestialLogic.RULE_ANYONE, team = CelestialLogic.RULE_TEAM, op = CelestialLogic.RULE_OP;
        // Public (no lock): anyone
        assertTrue(CelestialLogic.mayUse(any, false, false, true, false, false));
        // Public with the team lock, and the Team rule: owner, team, op
        for (int rule : new int[]{any, team}) {
            boolean lock = rule == any;
            assertTrue(CelestialLogic.mayUse(rule, lock, false, true, true, false), "owner");
            assertTrue(CelestialLogic.mayUse(rule, lock, false, true, false, true), "teammate");
            assertFalse(CelestialLogic.mayUse(rule, lock, false, true, false, false), "stranger");
            assertTrue(CelestialLogic.mayUse(rule, lock, true, true, false, false), "op");
            assertTrue(CelestialLogic.mayUse(rule, lock, false, false, false, false), "no owner yet");
        }
        // operators only
        assertFalse(CelestialLogic.mayUse(op, false, false, true, true, true), "even the owner");
        assertTrue(CelestialLogic.mayUse(op, false, true, true, false, false));
    }

    @Test
    void wardSharing() {
        assertTrue(WardLogic.canEdit(true, false, WardLogic.SHARE_PRIVATE, true), "owner, locked");
        assertFalse(WardLogic.canEdit(false, true, WardLogic.SHARE_PRIVATE, false), "personal: teammate");
        assertTrue(WardLogic.canEdit(false, true, WardLogic.SHARE_TEAM_EDIT, false), "team: teammate");
        assertFalse(WardLogic.canEdit(false, true, WardLogic.SHARE_TEAM_EDIT, true), "owner lock wins");
        assertFalse(WardLogic.canEdit(false, true, WardLogic.SHARE_TEAM_VIEW, false), "team views: look only");
        assertFalse(WardLogic.canEdit(false, false, WardLogic.SHARE_TEAM_EDIT, false), "stranger");
    }
}
