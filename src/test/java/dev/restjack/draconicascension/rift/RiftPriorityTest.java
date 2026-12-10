package dev.restjack.draconicascension.rift;

import static dev.restjack.draconicascension.rift.RiftLogic.*;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import dev.restjack.draconicascension.riftcharge.ChargeLogic;
import org.junit.jupiter.api.Test;

/**
 * #89: what a Rift Crystal's priority does, pinned. Higher numbers are filled first; it only orders outputs, under
 * Priority balancing and always among Overflow outputs. The screen, the lang file and the guide say the same.
 * #149: the Rift Charger's failover priority runs the same way (higher first), pinned here too.
 */
class RiftPriorityTest {
    private static final Fees F = fees(Tuning.DEFAULT, false);
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path GUIDE = Path.of("src/main/resources/assets/draconicevolution/guides/draconicevolution/guide/energy_network");

    private static End at(long x) {
        return new End("o", x, 64, 0, DRACONIC, false);
    }

    /** One source of 500 OP, two outputs that each want 500: only the first one served is filled. */
    private static long[] split(int balance, int prioA, int prioB, boolean overflow) {
        List<Source> src = List.of(new Source(1, at(0), 500));
        List<Sink> snk = List.of(new Sink(2, at(0), 500, prioA, overflow, 0), new Sink(3, at(0), 500, prioB, overflow, 0));
        return plan(src, snk, balance, 0, List.of(), F).received();
    }

    @Test
    void higherNumberIsFilledFirst() {
        long[] r = split(BAL_PRIORITY, -5, 7, false);
        assertTrue(r[1] > 0 && r[0] == 0, "priority 7 beats -5");
        r = split(BAL_PRIORITY, 99, -99, false);
        assertTrue(r[0] > 0 && r[1] == 0, "priority 99 beats -99, whatever the list order");
    }

    @Test
    void otherBalancingIgnoresPriority() {
        long[] lo = split(BAL_EVEN, 0, 99, false), hi = split(BAL_EVEN, 99, 0, false);
        assertEquals(lo[0], hi[0], "Fill evenly gives the same split whatever the priority");
        long[] rr = split(BAL_RR, 0, 99, false);
        assertTrue(rr[0] > 0 && rr[1] == 0, "Round-robin goes by its turn, not by priority");
    }

    @Test
    void overflowOutputsAlwaysGoByPriority() {
        for (int bal : new int[]{BAL_PRIORITY, BAL_RR, BAL_EVEN, BAL_LOWEST}) {
            long[] r = split(bal, 1, 2, true);
            assertTrue(r[1] > 0 && r[0] == 0, "overflow outputs by priority under balancing " + bal);
        }
    }

    @Test
    void whenPriorityHasAnEffect() {
        assertEquals(PriorityUse.NO_CHANNEL, priorityUse(false, MODE_OUT, BAL_PRIORITY, false));
        assertEquals(PriorityUse.SENDS_ONLY, priorityUse(true, MODE_IN, BAL_PRIORITY, true), "an Input is never a sink");
        assertEquals(PriorityUse.USED, priorityUse(true, MODE_OUT, BAL_PRIORITY, false));
        assertEquals(PriorityUse.USED, priorityUse(true, MODE_BOTH, BAL_PRIORITY, false), "Send + Receive also receives");
        for (int bal : new int[]{BAL_RR, BAL_EVEN, BAL_LOWEST}) {
            assertEquals(PriorityUse.OTHER_BALANCING, priorityUse(true, MODE_OUT, bal, false));
            assertEquals(PriorityUse.USED_OVERFLOW, priorityUse(true, MODE_OUT, bal, true));
        }
        assertEquals(PriorityUse.UNKNOWN, priorityUse(true, MODE_OUT, -1, false), "balancing hidden from the viewer");
        assertEquals(PriorityUse.USED_OVERFLOW, priorityUse(true, MODE_OUT, -1, true));
        assertTrue(PriorityUse.USED.used() && PriorityUse.USED_OVERFLOW.used());
        assertFalse(PriorityUse.OTHER_BALANCING.used() || PriorityUse.SENDS_ONLY.used() || PriorityUse.NO_CHANNEL.used() || PriorityUse.UNKNOWN.used());
    }

    @Test
    void langSaysHigherWins() throws Exception {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        String p = "screen.draconicascension.rift.";
        assertTrue(lang.get(p + "prio").getAsString().contains("higher first"), "the label itself says which way wins");
        for (String k : new String[]{"prio.info1", "bal.0.info", "msg.prio", "info.prio"})
            assertTrue(lang.get(p + k).getAsString().toLowerCase().contains("higher"), k);
        for (String k : new String[]{"prio", "prio.info1", "bal.0.info", "msg.prio", "info.prio", "prio.info.when"})
            assertFalse(lang.get(p + k).getAsString().toLowerCase().matches(".*\\b(lower|lowest)\\b.*"), k + " must not say lower wins");
        for (PriorityUse u : PriorityUse.values()) assertTrue(lang.has(p + u.key()), u.key());
        assertTrue(lang.get(p + PriorityUse.OTHER_BALANCING.key()).getAsString().contains("%s"), "names the balancing");
        // #149: the Rift Charger's failover priority runs the same way, on the charger screen and the K page
        for (String s : new String[]{"rift_charger.", "rift_page."}) {
            String q = "screen.draconicascension." + s;
            assertTrue(lang.get(q + "tip.prio").getAsString().contains("higher first"), s + "tip.prio");
            assertTrue(lang.get(q + "tip.prio.info").getAsString().toLowerCase().contains("higher numbers are tried first"), s + "tip.prio.info");
            for (String k : new String[]{"tip.prio", "tip.prio.info"})
                assertFalse(lang.get(q + k).getAsString().toLowerCase().matches(".*\\b(lower|lowest)\\b.*"), s + k + " must not say lower wins");
        }
        assertTrue(lang.get("screen.draconicascension.rift_page.info.failover").getAsString().contains("higher failover priority first"));
    }

    /**
     * #302: equal priorities take turns, one each tick. Four outputs that each want more than the source has (an
     * Unlimited void wants 1T OP a tick): before, the same one got everything every tick; now each gets it in turn.
     * A higher priority still always goes first; Overflow outputs take turns the same way.
     */
    @Test
    void equalPrioritiesTakeTurns() {
        for (boolean overflow : new boolean[]{false, true}) {
            List<Source> src = List.of(new Source(0, at(0), 1_000));
            List<Sink> snk = new java.util.ArrayList<>();
            for (int i = 1; i <= 4; i++) snk.add(new Sink(i, at(0), 1L << 40, 3, overflow, 0));
            long[] total = new long[4];
            long each = java.util.Arrays.stream(plan(src, snk, BAL_PRIORITY, 0, List.of(), F).received()).sum();
            assertTrue(each > 0);
            for (int rr = 0; rr < 8; rr++) {
                long[] r = plan(src, snk, BAL_PRIORITY, rr, List.of(), F).received();
                assertEquals(each, java.util.Arrays.stream(r).sum(), "all of the supply moves (less the fee)");
                for (int i = 0; i < 4; i++) total[i] += r[i];
            }
            for (long t : total) assertEquals(2 * each, t, "each output got it 2 ticks of 8 (overflow " + overflow + ")");
        }
        // a higher number still wins every tick
        List<Source> src = List.of(new Source(0, at(0), 1_000));
        List<Sink> snk = List.of(new Sink(1, at(0), 1L << 40, 0, false, 0), new Sink(2, at(0), 1L << 40, 5, false, 0),
                new Sink(3, at(0), 1L << 40, 0, false, 0));
        for (int rr = 0; rr < 4; rr++) {
            long[] r = plan(src, snk, BAL_PRIORITY, rr, List.of(), F).received();
            assertTrue(r[1] > 0 && r[0] == 0 && r[2] == 0, "priority 5 takes it all, tick " + rr);
        }
    }

    @Test
    void chargerFailoverTriesHigherFirst() {
        // #149: two Backups, one Primary-less player: the higher number leads, whatever the list order or supply
        var a = ChargeLogic.select(List.of(new ChargeLogic.Candidate(1, false, 2, true, 1000), new ChargeLogic.Candidate(2, false, 7, true, 100)), 500);
        assertEquals(2, a.get(0).id(), "priority 7 is tried before 2");
        assertEquals(List.of(100L, 400L), a.stream().map(ChargeLogic.Allocation::amount).toList());
        a = ChargeLogic.select(List.of(new ChargeLogic.Candidate(3, true, 9, true, 100), new ChargeLogic.Candidate(4, true, 0, true, 100)), 100);
        assertEquals(3, a.get(0).id(), "between Primaries, 9 beats 0");
        a = ChargeLogic.select(List.of(new ChargeLogic.Candidate(5, false, 9, true, 100), new ChargeLogic.Candidate(6, true, 0, true, 100)), 100);
        assertEquals(6, a.get(0).id(), "a Primary still comes before any Backup");
    }

    @Test
    void guideSaysHigherWins() throws Exception {
        for (String page : new String[]{"rift_crystal.md", "rift_channels.md"})
            assertTrue(Files.readString(GUIDE.resolve(page)).contains("**higher numbers first**"), page);
        String charger = Files.readString(GUIDE.resolve("rift_charger.md"));
        assertTrue(charger.contains("**higher numbers first**"), "rift_charger.md (#149)");
        assertFalse(charger.contains("lower numbers first"), "rift_charger.md must not say lower first");
    }
}
