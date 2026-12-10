package dev.restjack.draconicascension.chaoscrop;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.chaoscrop.CropLogic.*;
import static org.junit.jupiter.api.Assertions.*;

/** Chaos crop maths: shard time, harvest interval, power per shard, crux timer, planter cycles. Numbers from the brief. */
class CropLogicTest {
    private static final Tuning T = Tuning.DEFAULT;

    @Test
    void defaults() {
        assertEquals(6.0, T.hoursPerShard());
        assertEquals(256_000, T.opPerTick());
        assertEquals(10_000_000, T.cruxBuffer());
        assertEquals(10_000_000, T.feederBuffer());
        assertEquals(9, T.essencePerHarvest());
    }

    @Test
    void sixHoursIs432kTicksAnd81Harvests() {
        assertEquals(432_000, shardTicks(T));
        assertEquals(81.0, harvestsPerShard(T), 1e-9);
        assertEquals(5_333.333, harvestTicks(T), 1e-3);
    }

    @Test
    void powerPerShard() {
        assertEquals(110_592_000_000L, opPerShard(T), "256,000 OP/t x 432,000 ticks");
        assertEquals(opPerShard(T) / 81.0, opPerHarvest(T), 1);
    }

    @Test
    void cruxTimerMakesAShardInExactlySixHours() {
        long cycle = cycleScaled(T), progress = 0, ticks = 0;
        int harvests = 0;
        while (harvests < 81) {
            progress += SCALE;
            ticks++;
            if (ready(progress, cycle)) {
                progress = afterHarvest(progress, cycle);
                harvests++;
            }
        }
        assertEquals(432_000, ticks, "81 harvests x 9 essence = 729 essence = 1 shard");
        assertEquals(0, progress, "nothing left over after a whole shard");
    }

    @Test
    void cruxTimerWithAnOddEssenceCount() {
        Tuning u = new Tuning(6.0, 256_000, 1, 1, 10); // 72.9 harvests per shard
        long cycle = cycleScaled(u), progress = 0, ticks = 0, essence = 0;
        while (essence < 7_290) {
            progress += SCALE;
            ticks++;
            if (ready(progress, cycle)) {
                progress = afterHarvest(progress, cycle);
                essence += u.essencePerHarvest();
            }
        }
        assertEquals(10 * 432_000, ticks, "10 shards of essence in 10 x 6 h");
    }

    @Test
    void stagesFollowTheTimer() {
        long cycle = cycleScaled(T);
        assertEquals(0, stage(0, cycle));
        assertEquals(1, stage(cycle / 7 + 1, cycle));
        assertEquals(6, stage(cycle - 1, cycle), "never full grown before the harvest point");
        assertEquals(7, stage(cycle, cycle));
        assertEquals(7, stage(cycle * 3, cycle));
        // one stage about every 762 ticks
        long ticksPerStage = (long) Math.ceil(harvestTicks(T) / 7);
        assertEquals(762, ticksPerStage);
    }

    @Test
    void afterHarvestKeepsUnderOneTick() {
        long cycle = cycleScaled(T);
        assertEquals(0, afterHarvest(cycle, cycle));
        assertEquals(300, afterHarvest(cycle + 300, cycle));
        assertEquals(SCALE - 1, afterHarvest(cycle * 5, cycle), "a config made shorter can't bank harvests");
        assertEquals(0, afterHarvest(cycle - 5, cycle));
    }

    @Test
    void ticksLeftAndPercent() {
        long cycle = cycleScaled(T);
        assertEquals(5_334, ticksLeft(0, cycle));
        assertEquals(0, ticksLeft(cycle, cycle));
        assertEquals(1, ticksLeft(cycle - 1, cycle));
        assertEquals(0, percent(0, cycle));
        assertEquals(50, percent(cycle / 2, cycle));
        assertEquals(100, percent(cycle, cycle));
    }

    @Test
    void planterCyclesAddUpToSixHours() {
        long cycle = cycleScaled(T), carry = 0, total = 0;
        int min = Integer.MAX_VALUE, max = 0;
        for (int i = 0; i < 81; i++) {
            Cycle c = nextCycle(carry, cycle);
            total += c.ticks();
            carry = c.carry();
            min = Math.min(min, c.ticks());
            max = Math.max(max, c.ticks());
        }
        assertEquals(432_000, total);
        assertEquals(0, carry);
        assertEquals(5_333, min);
        assertEquals(5_334, max);
    }

    @Test
    void planterTimeOnlyFinishesWhenCountedTicksAreDone() {
        int cycleTicks = 5_333;
        // planter ready check: (planterTicks + 1) >= time
        assertEquals(1 + 5_333, planterTime(0, 0, cycleTicks), "fresh start");
        assertTrue(100 + 1 < planterTime(100, 100, cycleTicks), "not done yet");
        assertEquals(5_333, planterTime(5_332, 5_333, cycleTicks), "done on the tick the count is full");
        // 1,000 unpowered planter ticks: the finish moves out by 1,000
        assertEquals(planterTime(0, 0, cycleTicks) + 1_000, planterTime(1_000, 0, cycleTicks));
        assertTrue(planterTime(Integer.MAX_VALUE - 5, 0, cycleTicks) > 0, "never overflows");
    }

    @Test
    void powerAndComparator() {
        assertTrue(hasPower(256_000, 256_000));
        assertFalse(hasPower(255_999, 256_000));
        assertTrue(hasPower(0, 0), "a config of 0 OP/t grows for free");
        assertEquals(0, comparator(0, 10_000_000));
        assertEquals(1, comparator(1, 10_000_000));
        assertEquals(8, comparator(5_000_000, 10_000_000));
        assertEquals(15, comparator(10_000_000, 10_000_000));
        // a 10M buffer runs a plant for 39 ticks
        assertEquals(39, T.cruxBuffer() / T.opPerTick());
    }

    @Test
    void tuningIsClamped() {
        Tuning u = new Tuning(0.01, -5, 0, 0, 5_000);
        assertEquals(0.25, u.hoursPerShard());
        assertEquals(0, u.opPerTick());
        assertEquals(1, u.cruxBuffer());
        assertEquals(729, u.essencePerHarvest());
        assertEquals(1.0, harvestsPerShard(u), 1e-9);
    }

    @Test
    void text() {
        assertEquals("6 h", shardTime(6.0));
        assertEquals("15 min", shardTime(0.25));
        assertEquals("1 h 30 min", shardTime(1.5));
    }

    @Test
    void lightHoldsFortyTicksAfterPower() { // #266
        assertTrue(lightOn(true, 100, 100));
        assertFalse(lightOn(false, 100, Long.MIN_VALUE), "never had power since load: off");
        assertTrue(lightOn(false, 139, 100), "39 ticks after power: still on");
        assertFalse(lightOn(false, 140, 100), "40 ticks after power: off");
    }
}
