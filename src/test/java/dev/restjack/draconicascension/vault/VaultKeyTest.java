package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class VaultKeyTest {
    static final UUID A = UUID.fromString("11111111-2222-3333-4444-555555555555");
    static final UUID B = UUID.fromString("99999999-8888-7777-6666-555555555555");

    @Test
    void sameColoursDifferentScopeOrOwnerAreDifferentKeys() {
        VaultKey pub = VaultKey.ofPublic(1, 2, 3);
        VaultKey teamA = new VaultKey(VaultKey.Scope.TEAM, A, 1, 2, 3);
        VaultKey persA = new VaultKey(VaultKey.Scope.PERSONAL, A, 1, 2, 3);
        VaultKey persB = new VaultKey(VaultKey.Scope.PERSONAL, B, 1, 2, 3);
        assertNotEquals(pub, teamA);
        assertNotEquals(teamA, persA);
        assertNotEquals(persA, persB);
        assertNotEquals(pub.asString(), persA.asString());
        assertEquals(persA, new VaultKey(VaultKey.Scope.PERSONAL, A, 1, 2, 3));
        assertNotEquals(VaultKey.ofPublic(1, 2, 3), VaultKey.ofPublic(3, 2, 1), "colour order counts");
    }

    @Test
    void stringFormRoundTrips() {
        for (VaultKey k : new VaultKey[]{VaultKey.ofPublic(0, 0, 0), VaultKey.ofPublic(15, 7, 0),
                new VaultKey(VaultKey.Scope.TEAM, A, 4, 5, 6), new VaultKey(VaultKey.Scope.PERSONAL, B, 15, 15, 15)})
            assertEquals(k, VaultKey.parse(k.asString()), k.asString());
        assertEquals("public/1.2.3/drake", VaultKey.ofPublic(1, 2, 3).asString());
        assertEquals("personal/" + A + "/0.1.2/chaotic", new VaultKey(VaultKey.Scope.PERSONAL, A, 0, 1, 2, VaultLogic.CHAOTIC).asString());
    }

    @Test
    void badStringsAreRefused() {
        for (String s : new String[]{null, "", "public", "public/1.2", "public/1.2.16", "public/-1.2.3", "public/a.b.c",
                "team/1.2.3", "team/not-a-uuid/1.2.3", "personal/" + A, "shared/1.2.3", "public/" + A + "/1.2.3", "public/1.2.3.4",
                "public/1.2.3/dragon", "public/1.2.3/drake/x", "personal/" + A + "/1.2.3/9"})
            assertNull(VaultKey.parse(s), String.valueOf(s));
    }

    @Test
    void constructorChecks() {
        assertThrows(IllegalArgumentException.class, () -> new VaultKey(VaultKey.Scope.TEAM, null, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> VaultKey.ofPublic(16, 0, 0));
        assertNull(new VaultKey(VaultKey.Scope.PUBLIC, A, 0, 0, 0).owner(), "public keys drop the owner");
    }

    @Test
    void colourAndScopeChangesMakeNewKeys() {
        VaultKey k = new VaultKey(VaultKey.Scope.PERSONAL, A, 1, 2, 3);
        assertEquals(new VaultKey(VaultKey.Scope.PERSONAL, A, 1, 9, 3), k.withColour(1, 9));
        assertEquals(VaultKey.ofPublic(1, 2, 3), k.withScope(VaultKey.Scope.PUBLIC, A));
        assertEquals(new VaultKey(VaultKey.Scope.TEAM, B, 1, 2, 3), k.withScope(VaultKey.Scope.TEAM, B));
        assertArrayEquals(new int[]{1, 2, 3}, k.colours());
    }

    @Test
    void renamingIsNotPartOfTheKey() {
        // the name lives on the channel; a key has no name field, so two vaults with the same scope, owner and
        // colours always meet whatever either calls it
        assertEquals(6, VaultKey.class.getRecordComponents().length, "scope, owner, 3 colours, tier");
        for (var c : VaultKey.class.getRecordComponents()) assertNotEquals("name", c.getName());
    }

    // ------------------------------------------------------------------ run 2g: each tier is its own channel

    @Test
    void tierIsPartOfTheKey() {
        VaultKey drake = new VaultKey(VaultKey.Scope.PERSONAL, A, 14, 14, 11, VaultLogic.DRAKE);
        VaultKey wyvern = drake.withTier(VaultLogic.WYVERN);
        assertNotEquals(drake, wyvern, "Red/Red/Blue Drake and Red/Red/Blue Wyvern are different stores");
        assertTrue(drake.sameColours(wyvern));
        assertFalse(drake.sameColours(drake.withColour(0, 1)));
        assertFalse(drake.sameColours(drake.withScope(VaultKey.Scope.PUBLIC, null)));
        assertEquals(VaultLogic.WYVERN, wyvern.tier());
        assertEquals(VaultLogic.WYVERN, wyvern.withColour(1, 3).tier(), "a colour change keeps the tier");
        assertThrows(IllegalArgumentException.class, () -> new VaultKey(VaultKey.Scope.PUBLIC, null, 0, 0, 0, 4));
        for (int t = 0; t < VaultLogic.TIERS; t++) {
            VaultKey k = drake.withTier(t);
            assertEquals(k, VaultKey.parse(k.asString()));
            assertTrue(VaultKey.hasTier(k.asString()));
        }
    }

    @Test
    void oldTextWithoutTierTakesTheCallersTier() {
        String old = "personal/" + A + "/14.14.11";
        assertFalse(VaultKey.hasTier(old));
        assertEquals(VaultLogic.DRAKE, VaultKey.parse(old).tier(), "no tier given: Drake");
        assertEquals(VaultLogic.DRACONIC, VaultKey.parse(old, VaultLogic.DRACONIC).tier(), "the channel's saved tier");
        assertNull(VaultKey.parse(old, -1), "refused when the caller wants a tier");
        assertEquals(VaultLogic.CHAOTIC, VaultKey.parse("public/0.0.0", VaultLogic.CHAOTIC).tier());
        // a tier in the text wins over the caller's
        assertEquals(VaultLogic.WYVERN, VaultKey.parse(old + "/wyvern", VaultLogic.CHAOTIC).tier());
        assertEquals(VaultLogic.WYVERN, VaultKey.parse(old + "/1").tier(), "a number works too");
        assertEquals(-1, VaultKey.tierId("dragon"));
    }
}
