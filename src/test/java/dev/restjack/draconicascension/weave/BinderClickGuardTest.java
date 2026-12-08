package dev.restjack.draconicascension.weave;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #171: a held right-click with the Crystal Binder links a Weave crystal once, not on, off, on. */
class BinderClickGuardTest {
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2);

    @Test
    void heldClickCountsOnce() {
        var g = new BinderClickGuard();
        assertTrue(g.firstClick(A, 7, 100));
        for (long t = 104; t <= 140; t += 4) assertFalse(g.firstClick(A, 7, t), "repeat at " + t);
    }

    @Test
    void newClickAfterReleaseActs() {
        var g = new BinderClickGuard();
        assertTrue(g.firstClick(A, 7, 100));
        assertTrue(g.firstClick(A, 7, 100 + BinderClickGuard.WINDOW + 1));
    }

    @Test
    void otherBlockOrPlayerIsNotARepeat() {
        var g = new BinderClickGuard();
        assertTrue(g.firstClick(A, 7, 100));
        assertTrue(g.firstClick(A, 8, 102), "another crystal");
        assertTrue(g.firstClick(B, 8, 102), "another player");
    }

    @Test
    void forgetAndTimeGoingBack() {
        var g = new BinderClickGuard();
        assertTrue(g.firstClick(A, 7, 100));
        g.forget(A);
        assertTrue(g.firstClick(A, 7, 101), "forgotten on logout");
        assertTrue(g.firstClick(A, 7, 50), "another world's clock");
    }
}
