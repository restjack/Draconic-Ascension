package dev.restjack.draconicascension.spawner;

import dev.restjack.draconicascension.grinder.GrinderLogic;
import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static dev.restjack.draconicascension.spawner.SpawnerLogic.*;
import static org.junit.jupiter.api.Assertions.*;

/** Soul Spawner maths (#16): the plan's numbers, delays, costs, caps, the tick budget, souls and kits. */
class SpawnerLogicTest {
    private static final Tuning D = Tuning.DEFAULT;

    @Test
    void defaultTiersMatchThePlan() {
        assertArrayEquals(new int[]{40, 20, 10}, D.minDelay());
        assertArrayEquals(new int[]{80, 40, 30}, D.maxDelay());
        assertArrayEquals(new int[]{12, 16, 24}, D.perSpawn());
        assertArrayEquals(new int[]{36, 48, 72}, D.localCap());
        assertArrayEquals(new int[]{50, 80, 128}, D.opPerHealth());
        assertArrayEquals(new long[]{2_000_000L, 8_000_000L, 32_000_000L}, D.buffer());
        assertArrayEquals(new long[]{128_000L, 512_000L, 2_000_000L}, D.input());
        for (boolean b : D.ignoreSpawnRules()) assertTrue(b);
        assertEquals(100, D.maxMobsNearby());
        assertEquals(200, D.maxSpawnsPerTick());
        assertFalse(D.obeyMobCap());
        assertEquals(30, D.keepSeconds());
        // the local cap is three spawns, as DE's cluster cap
        for (int t = 0; t < TIERS; t++) assertEquals(3 * D.perSpawn()[t], D.localCap()[t]);
    }

    @Test
    void ratesMatchThePlanAndStayBelowTheGrinder() {
        double[] want = {4, 10.7, 24};
        GrinderLogic.Tuning g = GrinderLogic.Tuning.DEFAULT;
        for (int t = 0; t < TIERS; t++) {
            double r = mobsPerSecond(D.minDelay()[t], D.maxDelay()[t], D.perSpawn()[t]);
            assertEquals(want[t], r, 0.05, TIER_NAMES[t]);
            double kills = GrinderLogic.killsPerSecond(g.interval()[t], g.perStrike()[t]);
            assertTrue(r < kills, TIER_NAMES[t] + ": spawns " + r + " a second, the same tier grinder kills " + kills);
            assertTrue(r / kills >= 0.55 && r / kills <= 0.85, TIER_NAMES[t] + ": " + r / kills + " of the grinder");
        }
        // faster than DE's Chaotic core tier (25-100 ticks, 12 mobs: 3.84 a second) from Wyvern up
        assertTrue(mobsPerSecond(D.minDelay()[0], D.maxDelay()[0], D.perSpawn()[0]) > mobsPerSecond(25, 100, 12));
    }

    /** Part 2 balance rules: each tier beats the one below, a batch fits under the local cap, cables are never the limit. */
    @Test
    void tiersClimbAndPowerInputIsNeverTheLimit() {
        for (int t = 1; t < TIERS; t++)
            assertTrue(mobsPerSecond(D.minDelay()[t], D.maxDelay()[t], D.perSpawn()[t]) > mobsPerSecond(D.minDelay()[t - 1], D.maxDelay()[t - 1], D.perSpawn()[t - 1]),
                    TIER_NAMES[t] + " is not faster than the tier below");
        for (int t = 0; t < TIERS; t++) {
            assertTrue(D.localCap()[t] >= D.perSpawn()[t] * 2, TIER_NAMES[t] + ": the local cap holds two batches");
            // a 40 health mob (an Enderman) at full speed: OP a tick needed, against the input per tick
            double opPerTick = mobsPerSecond(D.minDelay()[t], D.maxDelay()[t], D.perSpawn()[t]) * spawnCost(40F, D.opPerHealth()[t]) / 20.0;
            assertTrue(opPerTick * 10 < D.input()[t], TIER_NAMES[t] + ": needs " + opPerTick + " OP/t, takes in " + D.input()[t]);
            // the buffer holds at least one full batch of 100 health mobs
            assertTrue(D.buffer()[t] >= D.perSpawn()[t] * spawnCost(100F, D.opPerHealth()[t]), TIER_NAMES[t] + ": buffer below one batch");
        }
    }

    @Test
    void serverBlockList() {
        assertFalse(blockedByServer("minecraft:zombie", java.util.List.of()));
        assertTrue(blockedByServer("minecraft:wither", java.util.List.of("minecraft:wither")));
        assertTrue(blockedByServer("minecraft:wither", java.util.List.of(" Minecraft:Wither ")), "case and spaces");
        assertTrue(blockedByServer("minecraft:wither", java.util.List.of("wither")), "no namespace means minecraft");
        assertFalse(blockedByServer("minecraft:wither_skeleton", java.util.List.of("minecraft:wither")), "whole ids only");
        assertTrue(blockedByServer("somemod:ghost", java.util.List.of("somemod:*")), "a whole mod");
        assertFalse(blockedByServer("othermod:ghost", java.util.List.of("somemod:*")));
        assertTrue(blockedByServer("minecraft:pig", java.util.List.of("minecraft:*")));
        assertFalse(blockedByServer("minecraft:pig", java.util.Arrays.asList("", "  ", null)), "blank entries are skipped");
    }

    @Test
    void opIsHalfTheGrindersPerHealthCost() {
        GrinderLogic.Tuning g = GrinderLogic.Tuning.DEFAULT;
        for (int t = 0; t < TIERS; t++) assertEquals(g.opPerHealth()[t] / 2, D.opPerHealth()[t], TIER_NAMES[t]);
        // a zombie (20 health) at Wyvern: 1,000 OP to make, 2,000 OP to grind
        assertEquals(1_000L, spawnCost(20F, D.opPerHealth()[WYVERN]));
        assertEquals(2_000L, GrinderLogic.killCost(20F, g.opPerHealth()[WYVERN]));
    }

    @Test
    void costHasAFloor() {
        assertEquals(250L, spawnCost(1F, 50)); // a silverfish pays for 5 points
        assertEquals(250L, spawnCost(0F, 50));
        assertEquals(51L, spawnCost(10.1F, 5) ); // rounded up
        assertEquals(0L, spawnCost(20F, 0)); // free when the config says 0
        assertEquals(0L, spawnCost(20F, -3));
    }

    @Test
    void delayIsInsideTheRangeAndInclusive() {
        assertEquals(40, pickDelay(40, 80, 0));
        assertEquals(80, pickDelay(40, 80, 0.999_999));
        assertEquals(60, pickDelay(40, 80, 0.5));
        for (double r = 0; r < 1; r += 0.01) {
            int d = pickDelay(10, 30, r);
            assertTrue(d >= 10 && d <= 30, "delay " + d);
        }
        assertEquals(25, pickDelay(25, 10, 0.7)); // a max below the min counts as the min
        assertEquals(1, pickDelay(0, 0, 0.3)); // never 0 ticks
        assertEquals(80, pickDelay(40, 80, 5)); // a bad roll stays in range
        assertEquals(40, pickDelay(40, 80, -1));
    }

    @Test
    void batchIsCutByCapsBudgetAndPower() {
        // nothing in the way: a full spawn
        assertEquals(new Batch(12, ST_RUNNING), batch(12, 0, 36, 0, 100, 200, 1_000_000, 1_000));
        // local cap: 30 of 36 there, 6 more
        assertEquals(new Batch(6, ST_RUNNING), batch(12, 30, 36, 30, 100, 200, 1_000_000, 1_000));
        // nearby cap is tighter: 97 of 100
        assertEquals(new Batch(3, ST_RUNNING), batch(12, 0, 36, 97, 100, 200, 1_000_000, 1_000));
        // full caps wait
        assertEquals(new Batch(0, ST_CAPPED), batch(12, 36, 36, 0, 100, 200, 1_000_000, 1_000));
        assertEquals(new Batch(0, ST_CAPPED), batch(12, 50, 36, 0, 100, 200, 1_000_000, 1_000));
        assertEquals(new Batch(0, ST_CAPPED), batch(12, 0, 36, 100, 100, 200, 1_000_000, 1_000));
        // power: 4,500 OP pays for 4 mobs at 1,000
        assertEquals(new Batch(4, ST_RUNNING), batch(12, 0, 36, 0, 100, 200, 4_500, 1_000));
        assertEquals(new Batch(0, ST_NO_POWER), batch(12, 0, 36, 0, 100, 200, 999, 1_000));
        // a full cap wins over no power (the screen says why it waits first)
        assertEquals(new Batch(0, ST_CAPPED), batch(12, 36, 36, 0, 100, 200, 0, 1_000));
        // budget used up this tick: running, nothing made, try next tick
        assertEquals(new Batch(0, ST_RUNNING), batch(12, 0, 36, 0, 100, 0, 1_000_000, 1_000));
        assertEquals(new Batch(5, ST_RUNNING), batch(12, 0, 36, 0, 100, 5, 1_000_000, 1_000));
        // free spawns (0 OP per point)
        assertEquals(new Batch(12, ST_RUNNING), batch(12, 0, 36, 0, 100, 200, 0, 0));
    }

    @Test
    void tickBudgetIsSharedAndResetsEachTick() {
        TickBudget b = new TickBudget();
        assertEquals(12, b.take(100, 12, 30));
        assertEquals(12, b.take(100, 12, 30));
        assertEquals(6, b.take(100, 12, 30)); // the third spawner gets what is left
        assertEquals(0, b.take(100, 12, 30));
        assertEquals(0, b.left(100, 30));
        assertEquals(30, b.left(101, 30));
        assertEquals(12, b.take(101, 12, 30)); // a new tick
        assertEquals(18, b.left(101, 30));
        assertEquals(0, b.take(102, -4, 30));
    }

    @Test
    void categoryCapIsVanillas() {
        // hostile: 70 per chunk; one player sees 289 chunks, so the cap is 70
        assertTrue(underCategoryCap(69, 70, 289));
        assertFalse(underCategoryCap(70, 70, 289));
        // two players' worth of chunks doubles it
        assertTrue(underCategoryCap(139, 70, 578));
        assertFalse(underCategoryCap(0, 70, 0)); // no loaded spawn chunks: nothing
    }

    @Test
    void soulListAndBosses() {
        Set<String> list = Set.of("minecraft:wither_skeleton");
        assertFalse(allowedByList("minecraft:wither_skeleton", list, false)); // blacklist
        assertTrue(allowedByList("minecraft:zombie", list, false));
        assertTrue(allowedByList("minecraft:wither_skeleton", list, true)); // whitelist
        assertFalse(allowedByList("minecraft:zombie", list, true));
        assertTrue(allowedByList("minecraft:zombie", Set.of(), false)); // DE's default: empty blacklist
        assertTrue(allowedBoss(false, false));
        assertFalse(allowedBoss(true, false));
        assertTrue(allowedBoss(true, true));
    }

    @Test
    void keptFromDespawningForKeepSeconds() {
        assertTrue(kept(1_000, 1_000, 30));
        assertTrue(kept(1_000, 1_599, 30));
        assertFalse(kept(1_000, 1_600, 30));
        assertFalse(kept(1_000, 1_000, 0));
        assertFalse(kept(-1, 5, 30)); // not one of ours
        assertFalse(kept(2_000, 1_000, 30)); // a clock from another world: not kept
    }

    @Test
    void kitsTakeOneStepFromDraconicsSpawner() {
        // Wyvern kit: Draconic's spawner (any core tier) only
        assertEquals("", refusal(WYVERN, DE_SPAWNER));
        assertEquals("already", refusal(WYVERN, WYVERN));
        assertEquals("already", refusal(WYVERN, CHAOTIC));
        // Draconic kit: the Wyvern Soul Spawner
        assertEquals("too_low", refusal(DRACONIC, DE_SPAWNER));
        assertEquals("", refusal(DRACONIC, WYVERN));
        assertEquals("already", refusal(DRACONIC, DRACONIC));
        // Chaotic kit: the Draconic Soul Spawner
        assertEquals("too_low", refusal(CHAOTIC, DE_SPAWNER));
        assertEquals("too_low", refusal(CHAOTIC, WYVERN));
        assertEquals("", refusal(CHAOTIC, DRACONIC));
        assertEquals("already", refusal(CHAOTIC, CHAOTIC));
    }

    @Test
    void deCoreComesBack() {
        assertEquals("draconium_core", deCore(0)); // Basic
        assertEquals("wyvern_core", deCore(1));
        assertEquals("awakened_core", deCore(2)); // DE's Draconic core
        assertEquals("chaotic_core", deCore(3));
        assertEquals("draconium_core", deCore(-5)); // a bad ordinal never throws
        assertEquals("chaotic_core", deCore(9));
    }

    /** Keys built at run time: every status word, every kit refusal, every tier's block and kit name. */
    @Test
    void builtLangKeysExist() throws java.io.IOException {
        String lang = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        for (int s = ST_NO_SOUL; s <= ST_BLOCKED; s++)
            if (s != ST_OFF) assertTrue(lang.contains("\"screen.draconicascension.soul_spawner.state." + stateKey(s) + "\""), stateKey(s));
        for (String why : new String[]{"already", "too_low"}) assertTrue(lang.contains("\"msg.draconicascension.soul_spawner_kit." + why + "\""), why);
        assertTrue(lang.contains("\"block.draconicascension.creative_soul_spawner\""), "Creative block name");
        assertTrue(lang.contains("\"tooltip.draconicascension.creative.soul_spawner\""), "Creative tooltip");
        assertTrue(lang.contains("\"tooltip.draconicascension.soul_spawner.power_free\""), "Creative power line");
        for (String t : TIER_NAMES) {
            assertTrue(lang.contains("\"block.draconicascension." + t + "_soul_spawner\""), t);
            assertTrue(lang.contains("\"item.draconicascension." + t + "_soul_spawner_kit\""), t);
        }
    }

    @Test
    void statusWordsAndStates() {
        assertEquals("running", stateKey(ST_RUNNING));
        assertEquals("no_soul", stateKey(ST_NO_SOUL));
        assertEquals("capped", stateKey(ST_CAPPED));
        assertEquals("blocked", stateKey(ST_BLOCKED));
        assertEquals("no_soul", stateKey(99));
        assertEquals(StatusState.WORKING, statusState(ST_RUNNING));
        assertEquals(StatusState.WAITING, statusState(ST_NO_SOUL));
        assertEquals(StatusState.WAITING, statusState(ST_CAPPED));
        for (int s : new int[]{ST_NO_POWER, ST_OFF, ST_DISABLED, ST_BLOCKED}) assertEquals(StatusState.STOPPED, statusState(s));
    }

    /** #494: stopped by the Control, the line says what the Control panel says, not "Stopped (redstone control)". */
    @Test
    void controlStopUsesTheControlPanelWords() {
        assertEquals("ui.draconicascension.control.idle.needs_signal", lineKey(ST_OFF, 1));
        assertEquals(StatusState.WAITING, lineState(ST_OFF, 1));
        assertEquals("ui.draconicascension.control.idle.needs_no_signal", lineKey(ST_OFF, 2));
        assertEquals(StatusState.WAITING, lineState(ST_OFF, 2));
        assertEquals("screen.draconicascension.soul_spawner.state.running", lineKey(ST_RUNNING, 1));
        assertEquals(StatusState.WORKING, lineState(ST_RUNNING, 1));
        assertEquals("screen.draconicascension.soul_spawner.state.capped", lineKey(ST_CAPPED, 0));
        // #498: no saved code (a broken one too) brings back the removed "state.off" words
        for (int rs = -1; rs <= 4; rs++) assertNotEquals(SpawnerStatus.OFF.key(), lineKey(ST_OFF, rs), "rs " + rs);
    }
}
