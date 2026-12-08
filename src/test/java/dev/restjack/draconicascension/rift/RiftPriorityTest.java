package dev.restjack.draconicascension.rift;

import static dev.restjack.draconicascension.rift.RiftLogic.*;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * #89: what a Rift Crystal's priority does, pinned. Higher numbers are filled first; it only orders outputs, under
 * Priority balancing and always among Overflow outputs. The screen, the lang file and the guide say the same.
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
        // the Rift Charger's failover priority runs the other way: its text must say so
        assertTrue(lang.get("screen.draconicascension.rift_charger.tip.prio.info").getAsString().contains("lower numbers are tried first"));
        assertTrue(lang.get("screen.draconicascension.rift_page.tip.prio.info").getAsString().contains("Lower numbers are tried first"));
    }

    @Test
    void guideSaysHigherWins() throws Exception {
        for (String page : new String[]{"rift_crystal.md", "rift_channels.md"})
            assertTrue(Files.readString(GUIDE.resolve(page)).contains("**higher numbers first**"), page);
        assertTrue(Files.readString(GUIDE.resolve("rift_charger.md")).contains("**lower numbers first**"));
    }
}
