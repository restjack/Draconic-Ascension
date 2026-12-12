package dev.restjack.draconicascension.bench;

import org.junit.jupiter.api.Test;

import static dev.restjack.draconicascension.bench.SmokePlan.Stage.*;
import static org.junit.jupiter.api.Assertions.*;

/** #384: the client smoke run's stages. */
class SmokePlanTest {
    /** Runs the plan tick by tick with a client that loads a world after loadTicks and leaves it after leaveTicks. */
    private static int[] run(int loadTicks, int leaveTicks) {
        SmokePlan.Stage stage = TITLE;
        int ticks = 0, total = 0, sinceLoad = 0, sinceLeave = 0;
        int[] reached = new int[SmokePlan.Stage.values().length];
        java.util.Arrays.fill(reached, -1);
        reached[TITLE.ordinal()] = 0;
        while (stage != DONE && stage != FAILED && total < 100_000) {
            total++;
            ticks++;
            boolean onTitle = stage == TITLE || stage == BACK || (stage == LEAVING && ++sinceLeave > leaveTicks);
            boolean inWorld = (stage == LOADING && ++sinceLoad > loadTicks) || stage == WORLD;
            SmokePlan.Stage n = SmokePlan.next(stage, ticks, onTitle, inWorld);
            if (n != stage) {
                stage = n;
                ticks = 0;
                reached[stage.ordinal()] = total;
            }
        }
        return reached;
    }

    @Test
    void titleThenWorldThenBackThenDone() {
        int[] r = run(50, 10);
        assertEquals(SmokePlan.TITLE_TICKS, r[LOADING.ordinal()], "about 5 s on the first title screen");
        assertEquals(SmokePlan.TITLE_TICKS + 51, r[WORLD.ordinal()]);
        assertEquals(r[WORLD.ordinal()] + SmokePlan.WORLD_TICKS, r[LEAVING.ordinal()]);
        assertEquals(r[LEAVING.ordinal()] + 11, r[BACK.ordinal()]);
        assertEquals(r[BACK.ordinal()] + SmokePlan.BACK_TICKS, r[DONE.ordinal()]);
        assertEquals(-1, r[FAILED.ordinal()]);
    }

    @Test
    void aWorldThatNeverLoadsFails() {
        int[] r = run(Integer.MAX_VALUE, 0);
        assertEquals(-1, r[WORLD.ordinal()]);
        assertEquals(SmokePlan.TITLE_TICKS + SmokePlan.LOAD_TIMEOUT_TICKS, r[FAILED.ordinal()]);
    }

    @Test
    void aTitleScreenThatNeverComesBackFails() {
        int[] r = run(5, Integer.MAX_VALUE);
        assertEquals(-1, r[BACK.ordinal()]);
        assertEquals(r[LEAVING.ordinal()] + SmokePlan.LOAD_TIMEOUT_TICKS, r[FAILED.ordinal()]);
    }

    @Test
    void theTitleWaitOnlyCountsOnTheTitleScreen() {
        // a first-start screen over the title: no world is made until the title screen itself shows
        assertEquals(TITLE, SmokePlan.next(TITLE, SmokePlan.TITLE_TICKS + 5, false, false));
        assertEquals(LOADING, SmokePlan.next(TITLE, SmokePlan.TITLE_TICKS, true, false));
        assertEquals(DONE, SmokePlan.next(DONE, 1, true, true));
        assertEquals(FAILED, SmokePlan.next(FAILED, 1, true, true));
    }

    @Test
    void timesAreShort() {
        // the whole smoke run stays under about 15 s of ticks once the world is there
        assertTrue(SmokePlan.TITLE_TICKS + SmokePlan.WORLD_TICKS + SmokePlan.BACK_TICKS <= 300);
        assertNotEquals(BenchPlan.WORLD, SmokePlan.WORLD);
    }
}
