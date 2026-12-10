package dev.restjack.draconicascension.catalyst;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #279: the Network Map's map row, status line and Warnings tab badge come from one count, and that count matches the
 * Warnings list (problems and warnings; grey notes such as a chunk not loaded are listed but not counted).
 */
class NetworkMapCountsTest {
    private static final String OW = "minecraft:overworld";
    private static final NetworkMap.Viewer HERE = new NetworkMap.Viewer(OW, 0, 64, 0);
    private static final BiFunction<String, Long, String> WORDS = (key, n) -> switch (key) {
        case "sum.problems_one" -> n + " problem";
        case "sum.problems" -> n + " problems";
        case "sum.warnings_one" -> n + " warning";
        case "sum.warnings" -> n + " warnings";
        default -> key;
    };

    /**
     * The export at 70bc73b: a Field Crystal over its limit (problem), a Wireless Crystal with 2 of 3 machines at their
     * max (warning), a relay link longer than its range (link warning) and a chunk not loaded (note).
     */
    private static JsonObject snapshot() {
        return JsonParser.parseString("""
                {"cap":256,"trunc":false,"age":10,
                 "n":[
                  {"k":"cat","p":[0,64,0],"tier":1,"e":0,"m":1,"links":1},
                  {"k":"relay","p":[1,64,0],"tier":2,"e":32000000,"m":64000000,"range":16},
                  {"k":"field","p":[3,64,0],"tier":1,"e":8000000,"m":16000000,"found":70,"limit":64},
                  {"k":"wireless","p":[5,64,0],"tier":1,"e":8000000,"m":16000000},
                  {"k":"relay","p":[1,64,40],"tier":1,"e":8000000,"m":16000000,"range":16},
                  {"k":"unl","p":[188,68,96]}],
                 "l":[[0,1,0],[1,2,700],[1,3,0],[1,4,0],[1,5,0]],
                 "fl":[],
                 "mach":[{"via":3,"f":600,"cap":32000,"s":1},{"via":3,"f":600,"cap":32000,"s":1},
                         {"via":3,"f":600,"cap":32000,"s":0}]}""").getAsJsonObject();
    }

    private static JsonObject row(JsonObject s, int sel) {
        return NetworkMap.summary(List.of(new NetworkMap.Entry(OW, 0, 64, 0, s)), HERE, sel)
                .getAsJsonArray("mons").get(0).getAsJsonObject();
    }

    /** What the Warnings tab lists that counts: alerts of warning or worse, and link warnings but the unloaded ones. */
    private static long listed(JsonObject row) {
        long n = 0;
        for (JsonElement e : row.getAsJsonArray("al")) if (e.getAsJsonObject().get("s").getAsInt() >= CatalystLogic.WARN) n++;
        for (JsonElement e : row.getAsJsonArray("lw")) if (NetworkMap.countedLink(e.getAsJsonObject().get("k").getAsString())) n++;
        return n;
    }

    private static long notes(JsonObject row) {
        long n = 0;
        for (JsonElement e : row.getAsJsonArray("al")) if (e.getAsJsonObject().get("s").getAsInt() < CatalystLogic.WARN) n++;
        return n;
    }

    @Test
    void rowStatusLineAndTabAgree() {
        JsonObject picked = row(snapshot(), 0), other = row(snapshot(), -1);
        long nw = picked.get("nw").getAsLong(), nb = picked.get("nb").getAsLong();
        assertEquals(nw, other.get("nw").getAsLong(), "an unpicked row counts the same as the picked one");
        assertEquals(nb, other.get("nb").getAsLong());

        assertArrayEquals(new long[]{1, 2}, NetworkMapText.split(nw, nb), "1 problem, 2 warnings (one is the long link)");
        assertEquals(1, notes(picked), "the chunk not loaded is a note");
        assertEquals(listed(picked), NetworkMapText.badge(nw, nb), "the tab badge counts what the list shows, notes left out");
        assertEquals(3, NetworkMapText.badge(nw, nb));

        // the status line and the row say the same words
        StringBuilder status = new StringBuilder();
        for (Object[] p : NetworkMapText.countParts(nw, nb)) {
            if (status.length() > 0) status.append(" · ");
            status.append(WORDS.apply((String) p[0], (Long) p[1]));
        }
        assertEquals("1 problem · 2 warnings", status.toString());
        String wide = NetworkMapText.rowLine("61%", nw, nb, WORDS, "X", "H", String::length, 200);
        assertEquals("61% · " + status, wide);
    }

    /** A narrow row keeps both numbers with the state icons instead of dropping the warnings. */
    @Test
    void narrowRowKeepsEveryCount() {
        assertEquals("61% · X 1 · H 2", NetworkMapText.rowLine("61%", 3, 1, WORDS, "X", "H", String::length, 15));
        assertEquals("61% · H 2", NetworkMapText.rowLine("61%", 2, 0, WORDS, "X", "H", String::length, 5));
        assertEquals("61%", NetworkMapText.rowLine("61%", 0, 0, WORDS, "X", "H", String::length, 1));
        assertEquals("61% · 1 problem", NetworkMapText.rowLine("61%", 1, 1, WORDS, "X", "H", String::length, 100));
    }

    /** Only a link warning: the row reads waiting (as its "1 warning" says), not working. */
    @Test
    void linkWarningAloneIsWaiting() {
        JsonObject s = JsonParser.parseString("""
                {"cap":256,"trunc":false,"age":10,
                 "n":[
                  {"k":"cat","p":[0,64,0],"tier":1,"e":0,"m":1,"links":1},
                  {"k":"relay","p":[1,64,0],"tier":2,"e":32000000,"m":64000000,"range":16},
                  {"k":"relay","p":[1,64,40],"tier":1,"e":8000000,"m":16000000,"range":16}],
                 "l":[[0,1,0],[1,2,0]],"fl":[],"mach":[]}""").getAsJsonObject();
        assertEquals(StatusState.WORKING, CatalystLogic.statusState(s), "the Monitor itself has no alert");
        JsonObject r = row(s, 0);
        assertEquals(1, r.get("nw").getAsLong());
        assertEquals(StatusState.WAITING.id, r.get(StatusState.JSON).getAsString());
        assertEquals(listed(r), NetworkMapText.badge(r.get("nw").getAsLong(), r.get("nb").getAsLong()));
    }

    /** A link into an unloaded chunk is not counted: the Monitor's note says it once. */
    @Test
    void unloadedIsANote() {
        JsonObject s = snapshot();
        JsonObject r = row(s, 0);
        assertTrue(r.getAsJsonArray("lw").asList().stream()
                .anyMatch(w -> w.getAsJsonObject().get("k").getAsString().equals(NetworkMap.LINK_UNLOADED)));
        assertFalse(NetworkMap.countedLink(NetworkMap.LINK_UNLOADED));
        assertTrue(NetworkMap.countedLink(NetworkMap.LINK_RANGE));
        assertTrue(NetworkMap.countedLink(NetworkMap.LINK_OTHER));
        assertEquals(CatalystLogic.warnings(s) + 1, r.get("nw").getAsLong(), "the Monitor's warnings plus the long link only");
    }
}
