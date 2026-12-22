package dev.restjack.draconicascension.companion;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/**
 * #613 part 1: the Crystal Companion's tail mood, limit, owner rule, place health, glow and idle picks. The item data's
 * round trip needs the game's codecs, so it is a GameTest ({@code companion_data_round_trip}).
 */
class CompanionRulesTest {
    @Test
    void tailShowsMood() {
        assertEquals(CompanionRules.Tail.UP, CompanionRules.tail(30, 30, false, true), "healthy and following");
        assertEquals(CompanionRules.Tail.LEVEL, CompanionRules.tail(30, 30, false, false), "healthy and standing");
        assertEquals(CompanionRules.Tail.DOWN, CompanionRules.tail(30, 30, true, false), "sitting");
        assertEquals(CompanionRules.Tail.DOWN, CompanionRules.tail(30, 30, true, true), "sitting beats moving");
        assertEquals(CompanionRules.Tail.DOWN, CompanionRules.tail(11, 30, false, true), "hurt");
        assertEquals(CompanionRules.Tail.UP, CompanionRules.tail(12, 30, false, true), "40% is not hurt yet");
        assertEquals(CompanionRules.Tail.DOWN, CompanionRules.tail(5, 0, false, true), "no max health");
        assertTrue(CompanionRules.Tail.UP.angle > CompanionRules.Tail.LEVEL.angle && CompanionRules.Tail.LEVEL.angle > CompanionRules.Tail.DOWN.angle);
    }

    @Test
    void limitPerPlayer() {
        assertTrue(CompanionRules.mayPlace(0, 3));
        assertTrue(CompanionRules.mayPlace(2, 3));
        assertFalse(CompanionRules.mayPlace(3, 3));
        assertFalse(CompanionRules.mayPlace(4, 3));
        assertTrue(CompanionRules.mayPlace(100, 0), "0 means no limit");
    }

    @Test
    void onlyTheOwnerCommands() {
        java.util.UUID owner = java.util.UUID.randomUUID();
        assertTrue(CompanionRules.mayCommand(owner, owner));
        assertFalse(CompanionRules.mayCommand(owner, java.util.UUID.randomUUID()));
        assertTrue(CompanionRules.mayCommand(null, java.util.UUID.randomUUID()), "a new item: anyone may place it");
    }

    @Test
    void placeHealth() {
        assertEquals(30F, CompanionRules.placeHealth(0F, 30F), "a new item or a death drop: full");
        assertEquals(30F, CompanionRules.placeHealth(-2F, 30F));
        assertEquals(30F, CompanionRules.placeHealth(Float.NaN, 30F));
        assertEquals(12.5F, CompanionRules.placeHealth(12.5F, 30F), "picked up hurt: stays hurt");
        assertEquals(30F, CompanionRules.placeHealth(80F, 30F), "never above max");
    }

    @Test
    void heartGlowIsBrighterAtNight() {
        for (float t = 0; t < 200; t += 3.7F) {
            float day = CompanionRules.heartGlow(t, 0F), night = CompanionRules.heartGlow(t, 1F);
            assertTrue(day > 0.5F && day <= 1F, "day " + day);
            assertTrue(night > day && night <= 1F, "night " + night);
        }
    }

    @Test
    void idleMovesComeAndGo() {
        int sniff = 0, stretch = 0;
        for (int slot = 0; slot < 60; slot++) {
            CompanionRules.Idle i = CompanionRules.idle(17, slot * CompanionRules.IDLE_SLOT + 5);
            if (i == CompanionRules.Idle.SNIFF) sniff++;
            if (i == CompanionRules.Idle.STRETCH) stretch++;
        }
        assertTrue(sniff > 0 && stretch > 0, "both moves turn up");
        assertTrue(sniff + stretch < 60, "and rest between");
        assertEquals(0F, CompanionRules.idleWeight(0));
        assertTrue(CompanionRules.idleWeight(30) > 0.99F);
        assertEquals(0F, CompanionRules.idleWeight(100), "the rest of the slot is still");
    }
}
