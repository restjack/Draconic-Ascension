package dev.restjack.draconicascension.weave;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.weave.WeaveGates.Card;
import dev.restjack.draconicascension.weave.WeaveGates.Gate;
import dev.restjack.draconicascension.weave.WeaveGates.Settings;
import dev.restjack.draconicascension.weave.WeaveGates.State;
import java.util.List;
import org.junit.jupiter.api.Test;

/** #670: the Weave logic cards' rules ({@link WeaveGates}). */
class WeaveGatesTest {
    private static final int RED = 14, BLUE = 11, GREEN = 13, YELLOW = 4, LIME = 5;

    private static int run(Settings s, State st, int a, int b, long now) {
        WeaveGates.step(s, st, a, b, now, 0);
        return st.output;
    }

    @Test
    void gatesTruthTables() {
        boolean[][] in = {{false, false}, {false, true}, {true, false}, {true, true}};
        boolean[] and = {false, false, false, true}, or = {false, true, true, true}, xor = {false, true, true, false};
        for (int k = 0; k < 4; k++) {
            assertEquals(and[k], WeaveGates.gate(Gate.AND, in[k][0], in[k][1]));
            assertEquals(or[k], WeaveGates.gate(Gate.OR, in[k][0], in[k][1]));
            assertEquals(xor[k], WeaveGates.gate(Gate.XOR, in[k][0], in[k][1]));
            assertEquals(!in[k][0], WeaveGates.gate(Gate.NOT, in[k][0], in[k][1]));
        }
        // through step: any strength above 0 is on, the output is 15 or 0
        Settings and2 = new Settings(Gate.AND, RED, BLUE, GREEN, 0, 0);
        State st = new State();
        assertEquals(0, run(and2, st, 1, 0, 0));
        assertEquals(15, run(and2, st, 1, 7, 1));
        assertEquals(0, run(and2, st, 0, 7, 2));
        Settings not = new Settings(Gate.NOT, RED, BLUE, GREEN, 0, 0);
        assertEquals(WeaveGates.NONE, not.b(), "NOT has no B");
        assertEquals(15, run(not, new State(), 0, 15, 0));
    }

    @Test
    void timerPeriod() {
        assertEquals(10, WeaveGates.timerOn(20));
        assertEquals(1, WeaveGates.timerOn(2));
        assertEquals(1, WeaveGates.timerOn(3));
        Settings t = new Settings(Gate.TIMER, RED, WeaveGates.NONE, GREEN, 20, 0);
        State st = new State();
        assertEquals(15, run(t, st, 0, 0, 100), "starts on at its first pass");
        assertEquals(100, st.start);
        assertEquals(110, WeaveGates.nextWake(t, st, 100));
        assertEquals(15, run(t, st, 0, 0, 109));
        assertEquals(0, run(t, st, 0, 0, 110));
        assertEquals(120, WeaveGates.nextWake(t, st, 110));
        assertEquals(15, run(t, st, 0, 0, 120));
        assertEquals(0, run(t, st, 0, 0, 135));
        // the period is clamped to 2..1200
        assertEquals(2, new Settings(Gate.TIMER, RED, -1, GREEN, 0, 0).n());
        assertEquals(1200, new Settings(Gate.TIMER, RED, -1, GREEN, 99999, 0).n());
        // never held by the clock guard: a 2-tick timer changes every tick
        Settings fast = t.withNumber(2);
        State f = new State();
        int changes = 0;
        for (long now = 0; now < 20; now++) if (WeaveGates.step(fast, f, 0, 0, now, 5)) changes++;
        assertEquals(20, changes);
        assertFalse(f.held);
    }

    @Test
    void timerEnable() {
        Settings t = new Settings(Gate.TIMER, RED, BLUE, GREEN, 10, 0);
        State st = new State();
        assertEquals(0, run(t, st, 0, 0, 0), "enable off: off");
        assertEquals(-1, WeaveGates.nextWake(t, st, 0));
        assertEquals(15, run(t, st, 0, 15, 7), "enabled: starts on now");
        assertEquals(7, st.start);
        assertEquals(0, run(t, st, 0, 15, 12));
        assertEquals(0, run(t, st, 0, 0, 13));
        assertEquals(-1, st.start, "disabled: starts again from the next enable");
        assertEquals(15, run(t, st, 0, 15, 14));
    }

    @Test
    void counterEdgesAndReset() {
        Settings c = new Settings(Gate.COUNTER, RED, BLUE, GREEN, 3, 0);
        State st = new State();
        assertEquals(0, run(c, st, 15, 0, 0));
        assertEquals(1, st.count);
        run(c, st, 15, 0, 1); // still on: no new edge
        run(c, st, 9, 0, 2); // a weaker but still on signal: no edge
        assertEquals(1, st.count);
        run(c, st, 0, 0, 3);
        assertEquals(0, run(c, st, 15, 0, 4));
        assertEquals(2, st.count);
        run(c, st, 0, 0, 5);
        assertEquals(15, run(c, st, 1, 0, 6), "on at the target");
        run(c, st, 0, 0, 7);
        run(c, st, 15, 0, 8);
        assertEquals(3, st.count, "stops at the target");
        assertEquals(15, st.output);
        assertEquals(0, run(c, st, 15, 15, 9), "reset");
        assertEquals(0, st.count);
        assertEquals(0, run(c, st, 0, 15, 10));
        run(c, st, 15, 15, 11);
        assertEquals(0, st.count, "reset wins over a count");
        run(c, st, 15, 0, 12);
        assertEquals(0, st.count, "the input stayed on through the reset: no new edge");
        run(c, st, 0, 0, 13);
        run(c, st, 15, 0, 14);
        assertEquals(1, st.count);
        // no reset colour: B reads nothing
        Settings plain = new Settings(Gate.COUNTER, RED, WeaveGates.NONE, GREEN, 1, 0);
        assertEquals(15, run(plain, new State(), 15, 15, 0));
        assertEquals(1000, plain.withNumber(5000).n());
        assertEquals(1, plain.withNumber(0).n());
    }

    @Test
    void compareOps() {
        int[] ops = {WeaveGates.GT, WeaveGates.GE, WeaveGates.EQ, WeaveGates.LE, WeaveGates.LT};
        boolean[][] want = { // x vs 8 for x = 7, 8, 9
                {false, false, true}, {false, true, true}, {false, true, false}, {true, true, false}, {true, false, false}};
        for (int k = 0; k < ops.length; k++)
            for (int x = 7; x <= 9; x++) {
                assertEquals(want[k][x - 7], WeaveGates.compare(ops[k], x, 8), WeaveGates.OP_SIGNS[ops[k]] + " " + x);
                Settings s = new Settings(Gate.COMPARE, RED, WeaveGates.NONE, GREEN, 8, ops[k]);
                assertEquals(want[k][x - 7] ? 15 : 0, run(s, new State(), x, 0, 0));
            }
        // against another colour
        Settings vs = new Settings(Gate.COMPARE, RED, BLUE, GREEN, 0, WeaveGates.GT);
        State st = new State();
        assertEquals(15, run(vs, st, 9, 4, 0));
        assertEquals(0, run(vs, st, 4, 9, 1));
        assertEquals(15, new Settings(Gate.COMPARE, RED, -1, GREEN, 99, 0).n(), "the value is a strength");
        assertEquals(WeaveGates.GT, new Settings(Gate.COMPARE, RED, -1, GREEN, 0, 5).op(), "the op wraps");
    }

    @Test
    void latchSetResetHold() {
        Settings l = new Settings(Gate.LATCH, RED, BLUE, GREEN, 0, 0);
        State st = new State();
        assertEquals(0, run(l, st, 0, 0, 0));
        assertEquals(15, run(l, st, 15, 0, 1), "set");
        assertEquals(15, run(l, st, 0, 0, 2), "holds");
        assertEquals(0, run(l, st, 0, 15, 3), "reset");
        assertEquals(0, run(l, st, 0, 0, 4), "stays off");
        assertEquals(0, run(l, st, 15, 15, 5), "reset wins");
        assertEquals(15, run(l, st, 15, 0, 6));
    }

    @Test
    void chainInOrderSettlesInOnePass() {
        // AND(red, blue) -> green, then NOT(green) -> yellow: the second sees the first's fresh output
        Card and = new Card(new Settings(Gate.AND, RED, BLUE, GREEN, 0, 0)), not = new Card(new Settings(Gate.NOT, GREEN, -1, YELLOW, 0, 0));
        int[] ch = new int[16];
        ch[RED] = 15;
        ch[BLUE] = 15;
        assertFalse(WeaveGates.pass(List.of(and, not), ch, 0, 64, 10));
        assertEquals(15, ch[GREEN]);
        assertEquals(0, ch[YELLOW]);
        assertEquals(15, ch[RED], "the In sides' colours stay");
    }

    @Test
    void chainOutOfOrderSettlesOnTheNextPass() {
        Card not = new Card(new Settings(Gate.NOT, GREEN, -1, YELLOW, 0, 0)), and = new Card(new Settings(Gate.AND, RED, BLUE, GREEN, 0, 0));
        List<Card> cards = List.of(not, and);
        int[] base = new int[16];
        base[RED] = base[BLUE] = 15;
        int[] ch = base.clone();
        assertTrue(WeaveGates.pass(cards, ch, 0, 64, 10), "NOT read green before AND turned it on");
        assertEquals(15, ch[YELLOW]);
        ch = base.clone();
        assertFalse(WeaveGates.pass(cards, ch, 1, 64, 10), "settled");
        assertEquals(15, ch[GREEN]);
        assertEquals(0, ch[YELLOW]);
    }

    @Test
    void loopSettlesNextPassAndTheGuardHoldsIt() {
        // NOT(green) -> green: flips each pass, never inside one pass
        Card osc = new Card(new Settings(Gate.NOT, GREEN, -1, GREEN, 0, 0));
        List<Card> cards = List.of(osc);
        int limit = 4, flips = 0, last = 0;
        boolean again = true;
        for (long now = 0; now < 20 && again; now++) {
            int[] ch = new int[16];
            again = WeaveGates.pass(cards, ch, now, 64, limit);
            if (osc.st.output != last) flips++;
            last = osc.st.output;
        }
        assertEquals(limit, flips, "held once it changed clockLimit times this second");
        assertTrue(osc.st.held);
        assertFalse(again, "a held card asks for no more passes");
        assertEquals(20, WeaveGates.nextWake(osc.s, osc.st, 5), "it wakes at the next second");
    }

    @Test
    void strongestWinsWithTheInSides() {
        Card off = new Card(new Settings(Gate.AND, RED, BLUE, GREEN, 0, 0));
        int[] ch = new int[16];
        ch[GREEN] = 6; // an In side on green
        WeaveGates.pass(List.of(off), ch, 0, 64, 10);
        assertEquals(6, ch[GREEN], "a card that is off leaves the In side's strength");
        Card on = new Card(new Settings(Gate.OR, RED, BLUE, GREEN, 0, 0));
        ch = new int[16];
        ch[GREEN] = 6;
        ch[RED] = 1;
        WeaveGates.pass(List.of(off, on), ch, 0, 64, 10);
        assertEquals(15, ch[GREEN]);
        // the OR goes off again: green falls back to the In side, not to 0
        ch = new int[16];
        ch[GREEN] = 6;
        WeaveGates.pass(List.of(off, on), ch, 1, 64, 10);
        assertEquals(6, ch[GREEN]);
    }

    @Test
    void capStopsTheCardsPastIt() {
        Card a = new Card(new Settings(Gate.NOT, RED, -1, GREEN, 0, 0)), b = new Card(new Settings(Gate.NOT, RED, -1, YELLOW, 0, 0));
        int[] ch = new int[16];
        WeaveGates.pass(List.of(a, b), ch, 0, 1, 10);
        assertFalse(a.st.capped);
        assertTrue(b.st.capped);
        assertEquals(15, ch[GREEN]);
        assertEquals(0, ch[YELLOW]);
        assertTrue(WeaveGates.off(List.of(a, b)));
        assertEquals(0, a.st.output);
    }

    @Test
    void settingsClampAndGateChange() {
        Settings s = new Settings(Gate.AND, 99, -5, -1, 7, 0);
        assertEquals(15, s.a());
        assertEquals(0, s.b(), "AND needs a B colour");
        assertEquals(0, s.out());
        assertEquals(0, s.n(), "a gate has no number");
        Settings t = Settings.DEFAULT.withGate(Gate.TIMER);
        assertEquals(20, t.n());
        assertEquals(Settings.DEFAULT.b(), t.b(), "colours stay");
        Settings x = new Settings(Gate.LATCH, RED, -1, GREEN, 0, 0).withGate(Gate.XOR);
        assertTrue(x.b() >= 0, "XOR gets a B colour");
        assertNotEquals(x.a(), x.b());
        assertEquals(1 << RED | 1 << BLUE | 1 << GREEN, Settings.DEFAULT.mask());
        assertEquals(1 << RED | 1 << LIME, new Settings(Gate.NOT, RED, BLUE, LIME, 0, 0).mask());
        assertEquals(Gate.COMPARE, Gate.byId("compare"));
        assertEquals(Gate.AND, Gate.byId("nonsense"));
    }

    @Test
    void slotsByTier() {
        assertArrayEquals(new int[]{2, 4, 6, 8}, new int[]{WeaveGates.slots(0), WeaveGates.slots(1), WeaveGates.slots(2), WeaveGates.slots(3)});
    }

    /** #685: a card moved into a lower tier: colours the tier can't use move to free ones, the same colour to the same one. */
    @Test
    void fitToTier() {
        java.util.function.IntPredicate drake = c -> c == RED || c == BLUE || c == GREEN || c == YELLOW; // the first 4 in order
        int[] spare = WeaveGates.spare(4, 1 << RED);
        assertArrayEquals(new int[]{BLUE, GREEN, YELLOW, RED}, spare, "free colours first, then used ones");
        int purple = 10, cyan = 9;
        Settings s = new Settings(Gate.AND, purple, cyan, purple, 0, 0);
        Settings f = WeaveGates.fit(s, drake, spare);
        assertEquals(new Settings(Gate.AND, BLUE, GREEN, BLUE, 0, 0), f, "A and Out shared a colour and still do");
        Settings ok = new Settings(Gate.AND, RED, BLUE, GREEN, 0, 0);
        assertEquals(ok, WeaveGates.fit(ok, drake, spare), "a card that fits is left as it is");
        Settings timer = new Settings(Gate.TIMER, RED, WeaveGates.NONE, purple, 20, 0);
        assertEquals(new Settings(Gate.TIMER, RED, WeaveGates.NONE, BLUE, 20, 0), WeaveGates.fit(timer, drake, spare), "B's none stays");
    }
}
