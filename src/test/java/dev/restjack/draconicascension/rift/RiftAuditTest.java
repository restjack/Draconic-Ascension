package dev.restjack.draconicascension.rift;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static dev.restjack.draconicascension.rift.RiftLogic.*;
import static org.junit.jupiter.api.Assertions.*;

/** Pure-logic fixes from the 2026-11-28 audit. */
class RiftAuditTest {
    private static final UUID OWNER = new UUID(1, 1), OTHER = new UUID(2, 2);

    @Test
    void editRule() {
        assertTrue(mayEdit(false, OWNER, OWNER, false), "owner");
        assertTrue(mayEdit(false, OWNER, OTHER, true), "owner's team");
        assertTrue(mayEdit(true, OWNER, OTHER, false), "op");
        assertFalse(mayEdit(false, OWNER, OTHER, false), "stranger");
        assertTrue(mayEdit(false, null, OTHER, false), "no owner: the first editor claims it");
    }

    @Test
    void oldRolesKeepTheirMeaning() {
        assertEquals(Role.MANAGER, Role.legacy(1));
        assertEquals(Role.NONE, Role.legacy(6), "Blocked stays Blocked");
        for (int r : new int[]{2, 3, 4, 5}) assertEquals(Role.MEMBER, Role.legacy(r), "Member / Send / Receive / Viewer");
        assertEquals(Role.MEMBER, Role.legacy(0), "a listed Owner is meaningless: Member");
        assertEquals(Role.NONE, Role.legacy(99));
        assertEquals(Role.MEMBER, Role.legacy(-1));
        assertEquals(Role.NONE, Role.saved("none"));
    }

    @Test
    void onlyTheOwnerTouchesManagers() {
        assertFalse(mayChangeRole(false, Role.MANAGER, Role.NONE), "manager blocks a manager");
        assertFalse(mayChangeRole(false, Role.MANAGER, Role.MEMBER), "manager demotes a manager");
        assertFalse(mayChangeRole(false, Role.MANAGER, null), "manager removes a manager");
        assertFalse(mayChangeRole(false, Role.MEMBER, Role.MANAGER), "manager promotes");
        assertTrue(mayChangeRole(false, Role.MEMBER, Role.NONE), "manager blocks a member");
        assertTrue(mayChangeRole(false, null, Role.MEMBER));
        assertTrue(mayChangeRole(true, Role.MANAGER, Role.NONE), "owner may");
    }

    @Test
    void chunkCap() {
        assertTrue(mayLoadChunk(15, false, 16));
        assertFalse(mayLoadChunk(16, false, 16));
        assertTrue(mayLoadChunk(16, true, 16), "a second crystal in a chunk already held is free");
        assertTrue(mayLoadChunk(500, false, 0), "0 = no limit");
    }

    @Test
    void workCountsPairs() {
        assertEquals(10, workCost(10, 0));
        assertEquals(100 + 100, workCost(100, 100 * 100), "a normal channel costs about its size");
        assertTrue(workCost(2000, 1000L * 1000) > Tuning.DEFAULT.workLimit(), "a huge channel fills a tick alone");
        assertEquals(Integer.MAX_VALUE / 2, workCost(1, Long.MAX_VALUE));
    }

    @Test
    void drawEndTierLimitsReach() {
        // audit #18: a Drake draw end no longer reaches like a Chaotic one
        End src = new End("o", 0, 64, 0, CHAOTIC, false);
        assertTrue(reaches(Tuning.DEFAULT, src, new End("o", 5000, 64, 0, CHAOTIC, false)));
        assertFalse(reaches(Tuning.DEFAULT, src, new End("o", 5000, 64, 0, DRAKE, false)));
    }

    @Test
    void visibilityLogWordsFollowTheWordList() {
        // #163: the audit log writes "personal", not "private"; the index is still the saved VIS_* int.
        assertEquals("personal", VIS_NAMES[VIS_PRIVATE]);
        assertEquals("team", VIS_NAMES[VIS_TEAM]);
        assertEquals("public", VIS_NAMES[VIS_PUBLIC]);
        assertEquals(3, VIS_NAMES.length);
    }
}
