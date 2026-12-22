package dev.restjack.draconicascension.companion;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/**
 * #613: the Crystal Companion's tail mood, limit, owner rule, place health, glow and idle picks (part 1); the roles,
 * the item that sets each role, the guard chase limit and the target filter (part 2); the regrow cost and the heal
 * rules (part 3; the id list's rules are in {@code CompanionIdRulesTest}). The item data's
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

    // ---- part 2 ----

    @Test
    void rolesSaveByName() {
        for (CompanionRules.Role r : CompanionRules.Role.values()) assertEquals(r, CompanionRules.Role.fromId(r.id));
        assertEquals(CompanionRules.Role.FOLLOW, CompanionRules.Role.fromId(""), "a part 1 save");
        assertEquals(CompanionRules.Role.FOLLOW, CompanionRules.Role.fromId("farmer"), "an unknown role");
        assertFalse(CompanionRules.Role.FOLLOW.fights());
        assertTrue(CompanionRules.Role.FIGHTER.fights());
        assertTrue(CompanionRules.Role.GUARD.fights());
    }

    /** One item per role (the issue's "role cycling": a right-click sets a role straight away, no cycle to learn). */
    @Test
    void roleItems() {
        assertEquals(CompanionRules.Role.FIGHTER, CompanionRules.roleFor(CompanionRules.RoleItem.SWORD));
        assertEquals(CompanionRules.Role.GUARD, CompanionRules.roleFor(CompanionRules.RoleItem.SHIELD));
        assertEquals(CompanionRules.Role.FOLLOW, CompanionRules.roleFor(CompanionRules.RoleItem.BONE));
        assertNull(CompanionRules.roleFor(CompanionRules.RoleItem.OTHER), "other items go on to vanilla");
        // every role can be reached, and setting one twice keeps it
        java.util.Set<CompanionRules.Role> reached = java.util.EnumSet.noneOf(CompanionRules.Role.class);
        for (CompanionRules.RoleItem i : CompanionRules.RoleItem.values()) {
            CompanionRules.Role r = CompanionRules.roleFor(i);
            if (r != null) {
                reached.add(r);
                assertEquals(r, CompanionRules.roleFor(i));
            }
        }
        assertEquals(java.util.EnumSet.allOf(CompanionRules.Role.class), reached);
    }

    @Test
    void guardLetsGoFarOut() {
        assertFalse(CompanionRules.beyondGuard(0, 8));
        assertFalse(CompanionRules.beyondGuard(12 * 12, 8), "the radius plus the slack");
        assertTrue(CompanionRules.beyondGuard(12.1 * 12.1, 8));
        assertTrue(CompanionRules.beyondGuard(7 * 7, 2));
    }

    private static CompanionRules.Target mob() {
        return new CompanionRules.Target(true, false, false, false, false, false, false, false);
    }

    @Test
    void targetFilter() {
        CompanionRules.Target zombie = mob();
        CompanionRules.Target player = new CompanionRules.Target(false, true, false, false, false, false, false, false);
        CompanionRules.Target owner = new CompanionRules.Target(false, true, true, false, false, false, false, false);
        CompanionRules.Target pet = new CompanionRules.Target(true, false, false, true, false, false, false, false);
        CompanionRules.Target villager = new CompanionRules.Target(true, false, false, false, true, false, false, false);
        CompanionRules.Target golem = new CompanionRules.Target(true, false, false, false, false, true, false, false);
        CompanionRules.Target companion = new CompanionRules.Target(true, false, false, true, false, false, true, false);
        CompanionRules.Target creeper = new CompanionRules.Target(true, false, false, false, false, false, false, true);
        CompanionRules.Target armorStand = new CompanionRules.Target(false, false, false, false, false, false, false, false);
        for (CompanionRules.Role r : new CompanionRules.Role[]{CompanionRules.Role.FIGHTER, CompanionRules.Role.GUARD}) {
            assertTrue(CompanionRules.mayTarget(r, zombie), r + ": a mob");
            assertFalse(CompanionRules.mayTarget(r, player), r + ": never a player");
            assertFalse(CompanionRules.mayTarget(r, owner), r + ": never its owner");
            assertFalse(CompanionRules.mayTarget(r, pet), r + ": never a pet");
            assertFalse(CompanionRules.mayTarget(r, villager), r + ": never a villager");
            assertFalse(CompanionRules.mayTarget(r, golem), r + ": never a golem");
            assertFalse(CompanionRules.mayTarget(r, companion), r + ": never another companion");
            assertFalse(CompanionRules.mayTarget(r, creeper), r + ": never a creeper");
            assertFalse(CompanionRules.mayTarget(r, armorStand), r + ": never an armor stand");
        }
        assertFalse(CompanionRules.mayTarget(CompanionRules.Role.FOLLOW, zombie), "Follow never fights");
        // an untamed companion (from /summon) still counts as a companion
        assertFalse(CompanionRules.mayTarget(CompanionRules.Role.FIGHTER, new CompanionRules.Target(true, false, false, false, false, false, true, false)));
    }

    @Test
    void regrowCostRisesFourTimesPerTier() {
        assertEquals(1_000_000L, CompanionRules.regrowEnergy(1_000_000L, 0), "Draconium");
        assertEquals(4_000_000L, CompanionRules.regrowEnergy(1_000_000L, 1), "Wyvern");
        assertEquals(64_000_000L, CompanionRules.regrowEnergy(1_000_000L, 3), "Chaos");
        assertEquals(64_000_000L, CompanionRules.regrowEnergy(1_000_000L, 9), "an unknown tier counts as the top one");
        assertEquals(1_000_000L, CompanionRules.regrowEnergy(1_000_000L, -1), "a negative tier counts as the first");
        assertEquals(0L, CompanionRules.regrowEnergy(0L, 2), "free when the server sets 0");
        assertEquals(Long.MAX_VALUE, CompanionRules.regrowEnergy(Long.MAX_VALUE / 2, 3), "no overflow");
    }

    @Test
    void regrowPerTickCoversTheWholeCost() {
        assertEquals(1667L, CompanionRules.regrowPerTick(1_000_000L, 600), "rounded up");
        assertTrue(CompanionRules.regrowPerTick(1_000_000L, 600) * 600 >= 1_000_000L, "the ticks pay all of it");
        assertEquals(500L, CompanionRules.regrowPerTick(1_000L, 2));
        assertEquals(0L, CompanionRules.regrowPerTick(0L, 600), "free");
        assertEquals(1_000L, CompanionRules.regrowPerTick(1_000L, 0), "no time: all in one tick");
    }

    @Test
    void chargerHealsFastOnTopSlowlyNear() {
        assertEquals(CompanionRules.HEAL_ON_TOP_TICKS, CompanionRules.healEvery(true, 0), "on top: every second");
        assertEquals(20, CompanionRules.HEAL_ON_TOP_TICKS);
        assertEquals(CompanionRules.HEAL_NEAR_TICKS, CompanionRules.healEvery(false, 7.9 * 7.9), "near: every 5 seconds");
        assertEquals(100, CompanionRules.HEAL_NEAR_TICKS);
        assertEquals(CompanionRules.HEAL_NEAR_TICKS, CompanionRules.healEvery(false, 64), "8 blocks is still near");
        assertEquals(0, CompanionRules.healEvery(false, 8.1 * 8.1), "further out: not at all");
    }

    @Test
    void shardsHealOnlyWhenHurt() {
        assertTrue(CompanionRules.eatsShard(10, 30));
        assertFalse(CompanionRules.eatsShard(30, 30), "a shard is never wasted at full health");
        assertEquals(14F, CompanionRules.healed(10, 30, CompanionRules.SHARD_HEAL), "a shard heals 4");
        assertEquals(30F, CompanionRules.healed(28, 30, CompanionRules.SHARD_HEAL), "never above max");
        assertEquals(10F, CompanionRules.healed(10, 30, -5), "a negative heal does nothing");
    }
}
