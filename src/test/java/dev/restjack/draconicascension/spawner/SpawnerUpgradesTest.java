package dev.restjack.draconicascension.spawner;

import dev.restjack.draconicascension.grinder.GrinderLogic;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static dev.restjack.draconicascension.spawner.SpawnerLogic.TIERS;
import static dev.restjack.draconicascension.spawner.SpawnerLogic.TIER_NAMES;
import static dev.restjack.draconicascension.spawner.SpawnerUpgrades.*;
import static org.junit.jupiter.api.Assertions.*;

/** #313: the Soul Spawner upgrade cards: slots, one of each, the effect of each card, costs and the balance rules. */
class SpawnerUpgradesTest {
    private static final SpawnerLogic.Tuning D = SpawnerLogic.Tuning.DEFAULT;
    private static final SpawnerUpgrades.Tuning U = SpawnerUpgrades.Tuning.DEFAULT;

    @Test
    void defaults() {
        assertArrayEquals(new int[]{2, 3, 5}, U.slots());
        assertArrayEquals(new int[]{0, 0, 0}, U.playerRange(), "no player needed by default: old worlds as before");
        assertEquals(75, U.speedDelayPercent());
        assertEquals(125, U.countPercent());
        assertEquals(6, U.rangeSpawnArea());
        assertArrayEquals(new int[]{25, 25, 10, 50, 25}, U.costPercent());
        assertEquals("spawner_no_player_card", Kind.NO_PLAYER.itemName());
        assertEquals("noPlayer", Kind.NO_PLAYER.configId());
        assertEquals(Kind.LIGHT, Kind.of("light"));
        assertNull(Kind.of("nope"));
    }

    @Test
    void noCardsIsTheTierExactly() {
        for (int t = 0; t < TIERS; t++) {
            Effect e = effect(Set.of(), t, D, U);
            assertEquals(new Effect(D.minDelay()[t], D.maxDelay()[t], D.perSpawn()[t], SpawnerLogic.SPAWN_RANGE, 0, D.ignoreSpawnRules()[t], 0), e);
            assertEquals(1_000L, e.cost(1_000L));
        }
    }

    @Test
    void slotsAndOneOfEach() {
        Kind[] cards = new Kind[MAX_SLOTS];
        assertNull(insertRefusal(cards, 2, 0, Kind.SPEED));
        assertEquals("locked", insertRefusal(cards, 2, 2, Kind.SPEED), "Wyvern has 2 working slots");
        assertEquals("locked", insertRefusal(cards, 5, 5, Kind.SPEED));
        assertEquals("not", insertRefusal(cards, 5, 0, null));
        cards[0] = Kind.SPEED;
        assertEquals("have", insertRefusal(cards, 5, 1, Kind.SPEED));
        assertNull(insertRefusal(cards, 5, 0, Kind.SPEED), "the same slot: a swap");
        assertNull(insertRefusal(cards, 5, 1, Kind.COUNT));
        cards[3] = Kind.RANGE; // left past a lowered config
        assertEquals(EnumSet.of(Kind.SPEED), active(cards, 2), "a card past the working slots does nothing");
        assertEquals(EnumSet.of(Kind.SPEED, Kind.RANGE), active(cards, 5));
        assertEquals(5, slots(SpawnerLogic.CHAOTIC, U));
        assertEquals(0, slots(0, new SpawnerUpgrades.Tuning(new int[]{-3, 9, 9}, U.playerRange(), 75, 125, 6, 200, U.costPercent())));
        assertEquals(MAX_SLOTS, slots(1, new SpawnerUpgrades.Tuning(new int[]{-3, 9, 9}, U.playerRange(), 75, 125, 6, 200, U.costPercent())));
    }

    @Test
    void speedCountAndRange() {
        Effect speed = effect(Set.of(Kind.SPEED), 0, D, U);
        assertEquals(30, speed.minDelay());
        assertEquals(60, speed.maxDelay());
        assertEquals(25, speed.costPercent());
        Effect count = effect(Set.of(Kind.COUNT), 0, D, U);
        assertEquals(15, count.perSpawn());
        assertEquals(1_250L, count.cost(1_000L));
        assertEquals(2, scaleCount(1, 125), "at least one more");
        assertEquals(12, scaleCount(12, 100));
        assertEquals(1, scaleDelay(1, 10), "never 0 ticks");
        Effect range = effect(Set.of(Kind.RANGE), 0, D, U);
        assertEquals(6, range.spawnRange());
        assertEquals(0, range.playerRange(), "no player check to stretch");
        assertEquals(10, range.costPercent());
        Effect all = effect(EnumSet.of(Kind.SPEED, Kind.COUNT, Kind.RANGE), 2, D, U);
        assertEquals(60, all.costPercent());
        assertEquals(2_560L * 160 / 100, all.cost(2_560L));
    }

    @Test
    void costRoundsUp() {
        Effect e = effect(Set.of(Kind.SPEED), 0, D, U);
        assertEquals(2L, e.cost(1L));
        assertEquals(0L, e.cost(0L), "a free mob (Creative) stays free");
    }

    /** The default tiers need no player and ignore spawn rules: No Player and Light do nothing there and cost nothing. */
    @Test
    void noPlayerAndLightOnlyWhereTheServerAsks() {
        Effect idle = effect(EnumSet.of(Kind.NO_PLAYER, Kind.LIGHT), 0, D, U);
        assertEquals(0, idle.costPercent());
        assertEquals(0, idle.playerRange());
        assertTrue(idle.ignoreRules());

        SpawnerLogic.Tuning rules = new SpawnerLogic.Tuning(D.minDelay(), D.maxDelay(), D.perSpawn(), D.localCap(), D.opPerHealth(), D.buffer(),
                D.input(), new boolean[]{false, false, false}, D.maxMobsNearby(), D.maxSpawnsPerTick(), D.obeyMobCap(), D.keepSeconds());
        SpawnerUpgrades.Tuning player = new SpawnerUpgrades.Tuning(U.slots(), new int[]{16, 16, 16}, 75, 125, 6, 200, U.costPercent());
        Effect plain = effect(Set.of(), 0, rules, player);
        assertEquals(16, plain.playerRange());
        assertFalse(plain.ignoreRules());
        assertEquals(32, effect(Set.of(Kind.RANGE), 0, rules, player).playerRange(), "the Range card doubles the player check");
        Effect both = effect(EnumSet.of(Kind.NO_PLAYER, Kind.LIGHT, Kind.RANGE), 0, rules, player);
        assertEquals(0, both.playerRange());
        assertTrue(both.ignoreRules());
        assertEquals(10 + 50 + 25, both.costPercent());
    }

    /**
     * Balance against #16: a spawner with Speed and Count stays below the next tier's plain rate, and a full Chaotic one
     * below the Chaotic Mob Grinder's kills. With every card a full batch of 100 health mobs still fits in the buffer, and
     * cables are never the limit.
     */
    @Test
    void balance() {
        GrinderLogic.Tuning g = GrinderLogic.Tuning.DEFAULT;
        Set<Kind> every = EnumSet.allOf(Kind.class);
        for (int t = 0; t < TIERS; t++) {
            Effect plain = effect(Set.of(), t, D, U), fast = effect(EnumSet.of(Kind.SPEED, Kind.COUNT), t, D, U);
            assertTrue(fast.mobsPerSecond() > plain.mobsPerSecond(), TIER_NAMES[t]);
            double cap = t + 1 < TIERS ? effect(Set.of(), t + 1, D, U).mobsPerSecond() : GrinderLogic.killsPerSecond(g.interval()[t], g.perStrike()[t]);
            assertTrue(fast.mobsPerSecond() < cap, TIER_NAMES[t] + ": " + fast.mobsPerSecond() + " a second with cards, limit " + cap);
            assertTrue(D.localCap()[t] >= fast.perSpawn() * 2, TIER_NAMES[t] + ": the cap holds two upgraded batches");

            SpawnerUpgrades.Tuning worst = new SpawnerUpgrades.Tuning(U.slots(), new int[]{16, 16, 16}, 75, 125, 6, 200, U.costPercent());
            SpawnerLogic.Tuning rules = new SpawnerLogic.Tuning(D.minDelay(), D.maxDelay(), D.perSpawn(), D.localCap(), D.opPerHealth(), D.buffer(),
                    D.input(), new boolean[]{false, false, false}, D.maxMobsNearby(), D.maxSpawnsPerTick(), D.obeyMobCap(), D.keepSeconds());
            Effect all = effect(every, t, rules, worst);
            assertEquals(135, all.costPercent());
            long mob100 = all.cost(SpawnerLogic.spawnCost(100F, D.opPerHealth()[t]));
            assertTrue(D.buffer()[t] >= all.perSpawn() * mob100, TIER_NAMES[t] + ": buffer below one upgraded batch");
            double opPerTick = all.mobsPerSecond() * all.cost(SpawnerLogic.spawnCost(40F, D.opPerHealth()[t])) / 20.0;
            assertTrue(opPerTick * 10 < D.input()[t], TIER_NAMES[t] + ": needs " + opPerTick + " OP/t, takes in " + D.input()[t]);
        }
    }
}
