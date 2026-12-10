package dev.restjack.draconicascension.catalyst;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #271: the Network Monitor's node lines (graph tooltip, row tooltip, details box) build for every node kind the server
 * sends, and a node with its fields missing shows "?" or leaves the line out instead of crashing the client.
 */
class CatalystTipTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final String KEY = "screen.draconicascension.crystal_catalyst.";

    /**
     * Every kind CatalystWalk can send, as it sends them:
     * 0 cat, 1 relay, 2 io (in), 3 io (out), 4 field, 5 wireless, 6 ward, 7 unl, 8 core, 9 other (a DA block on a
     * CrystalPort: Charger, Magnet, Pedestal, Mob Grinder), 10 other (a crystal type DA does not know); both carry
     * "port" (#273),
     * then the bare ones: 11 other with nothing, 12 a relay with nothing, 13 io / 14 field / 15 ward / 16 wireless /
     * 17 core with nothing, 18 no kind at all.
     */
    private static JsonObject sample() {
        return JsonParser.parseString("""
                {"cap":256,"trunc":false,
                 "n":[
                  {"k":"cat","p":[0,0,0],"tier":1,"e":0,"m":1,"links":2,"max":4,"range":16,"name":"block.draconicascension.crystal_catalyst"},
                  {"k":"relay","p":[1,0,0],"tier":2,"e":32000000,"m":64000000,"links":5,"max":16,"range":24,"name":"block.draconicevolution.crystal_relay_wyvern"},
                  {"k":"io","p":[2,0,0],"tier":1,"e":16000000,"m":16000000,"links":1,"max":2,"range":16,"ext":1000,"out":false,"on":"block.draconicevolution.energy_pylon","core":8},
                  {"k":"io","p":[3,0,0],"tier":1,"e":500,"m":16000000,"links":1,"max":2,"range":16,"ext":-200,"out":true},
                  {"k":"field","p":[4,0,0],"tier":1,"e":100000,"m":16000000,"links":1,"max":2,"range":16,"found":40,"powered":32,"limit":32,"per":32000},
                  {"k":"wireless","p":[5,0,0],"tier":0,"e":2000000,"m":4000000,"links":1,"max":2,"range":16},
                  {"k":"ward","p":[6,0,0],"tier":1,"e":900,"m":1000,"links":1,"max":2,"range":16,"st":0,"draw":40,"chunks":9,"sec":300},
                  {"k":"unl","p":[7,0,0]},
                  {"k":"core","p":[-5,0,0],"tier":5,"unlimited":false,"e":1000000000,"m":4000000000},
                  {"k":"other","p":[9,0,0],"e":5000,"m":10000,"links":1,"max":4,"range":32,"port":true,"name":"block.draconicascension.rift_charger"},
                  {"k":"other","p":[10,0,0],"tier":0,"e":1,"m":2,"links":0,"max":1,"range":8,"port":true,"name":"block.othermod.crystal"},
                  {"k":"other","p":[11,0,0]},
                  {"k":"relay","p":[12,0,0]},
                  {"k":"io","p":[13,0,0]},
                  {"k":"field","p":[14,0,0]},
                  {"k":"ward","p":[15,0,0]},
                  {"k":"wireless"},
                  {"k":"core"},
                  {"p":[18,0,0]}],
                 "l":[[0,1,0],[1,2,-1000],[1,4,700],[1,5,300],[1,7,0],[1,9,50],[1,3,200],[1,6,40]],
                 "fl":[[2,8]],
                 "mach":[{"via":4,"f":600,"cap":32000,"s":0},{"via":5,"f":32000,"cap":32000,"s":1},{"via":5},{"f":1}]}""").getAsJsonObject();
    }

    /** The bug: a node with no "e" / "m" reached the charge line. Every node now builds its lines. */
    @Test
    void everyKindBuilds() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        JsonObject s = sample();
        int n = CatalystLogic.nodes(s).size();
        for (int i = 0; i < n; i++) {
            int node = i;
            List<List<CatalystTip.Part>> lines = assertDoesNotThrow(() -> CatalystTip.lines(s, node), "node " + i);
            for (List<CatalystTip.Part> line : lines) {
                assertFalse(line.isEmpty(), "node " + i);
                for (CatalystTip.Part p : line) {
                    assertTrue(lang.has(KEY + p.key()), "node " + i + ": no lang line " + p.key());
                    assertEquals(placeholders(lang.get(KEY + p.key()).getAsString()), p.args().length, "node " + i + ": " + p.key());
                    for (Object a : p.args()) assertNotNull(a, "node " + i + ": " + p.key());
                }
            }
        }
        // the other readers the screens call on the same nodes
        assertDoesNotThrow(() -> CatalystLogic.alerts(s));
        assertDoesNotThrow(() -> CatalystLogic.totals(s));
        assertDoesNotThrow(() -> CatalystLogic.statusState(s));
        for (int i = 0; i < n; i++) assertNotNull(CatalystLogic.pos(CatalystLogic.node(s, i)));
    }

    @Test
    void fullNodes() {
        JsonObject s = sample();
        // relay: charge and links on one line, then the flow
        assertEquals(List.of("node.charge", "node.links"), keys(CatalystTip.line(s, 1, 1)));
        assertArrayEquals(new Object[]{50, "32M", "64M"}, CatalystTip.line(s, 1, 1).get(0).args());
        assertArrayEquals(new Object[]{5L, 16L, 24L}, CatalystTip.line(s, 1, 1).get(1).args());
        assertEquals(List.of("node.flow"), keys(CatalystTip.line(s, 1, 2)));
        assertTrue(CatalystTip.line(s, 1, 3).isEmpty());
        // I/O: from / into its block, the block's name as a lang key
        assertEquals("node.from_block", CatalystTip.line(s, 2, 3).get(0).key());
        assertEquals(new CatalystTip.Lang("block.draconicevolution.energy_pylon"), CatalystTip.line(s, 2, 3).get(0).args()[1]);
        assertEquals("node.to_block", CatalystTip.line(s, 3, 3).get(0).key());
        assertEquals(CatalystTip.UNKNOWN, CatalystTip.line(s, 3, 3).get(0).args()[1]); // no "on": faces nothing loaded
        assertArrayEquals(new Object[]{32L, 40L, 32L, CatalystTip.flow(32000)}, CatalystTip.line(s, 4, 3).get(0).args());
        assertArrayEquals(new Object[]{2L}, CatalystTip.line(s, 5, 3).get(0).args()); // two receivers on it ("via" 5)
        assertArrayEquals(new Object[]{9L, CatalystTip.flow(40)}, CatalystTip.line(s, 6, 3).get(0).args());
        // core: its tier on line 2, no links part
        assertEquals(List.of("node.charge"), keys(CatalystTip.line(s, 8, 1)));
        assertArrayEquals(new Object[]{5L}, CatalystTip.line(s, 8, 2).get(0).args());
        // a CrystalPort block (#271 source fix): charge and links like a crystal
        assertEquals(List.of("node.charge", "node.links"), keys(CatalystTip.line(s, 9, 1)));
        assertArrayEquals(new Object[]{50, "5k", "10k"}, CatalystTip.line(s, 9, 1).get(0).args());
        // unloaded and the Monitor: one fixed line
        assertEquals(List.of(List.of("node.unloaded")), CatalystTip.lines(s, 7).stream().map(CatalystTipTest::keys).toList());
        assertEquals(List.of(List.of("node.cat")), CatalystTip.lines(s, 0).stream().map(CatalystTipTest::keys).toList());
    }

    /** Missing fields: the charge line is left out when there is no number at all; one-sided ones show "?". */
    @Test
    void missingFields() {
        JsonObject s = sample();
        // bare "other" and bare relay: no charge line, only the flow
        for (int i : new int[]{11, 12}) assertEquals(List.of(List.of("node.flow")), CatalystTip.lines(s, i).stream().map(CatalystTipTest::keys).toList(), "node " + i);
        // bare I/O: no ext, so no block line
        assertTrue(CatalystTip.line(s, 13, 3).isEmpty());
        assertArrayEquals(new Object[]{"?", "?", "?", "?"}, CatalystTip.line(s, 14, 3).get(0).args());
        assertArrayEquals(new Object[]{"?", "?"}, CatalystTip.line(s, 15, 3).get(0).args());
        assertArrayEquals(new Object[]{0L}, CatalystTip.line(s, 16, 3).get(0).args());
        assertArrayEquals(new Object[]{"?"}, CatalystTip.line(s, 17, 2).get(0).args());
        // no kind reads as "other"
        assertEquals(CatalystLogic.OTHER, CatalystLogic.kind(CatalystLogic.node(s, 18)));
        assertEquals("?", CatalystLogic.pos(new JsonObject()));
        assertEquals(List.of(List.of("node.flow")), CatalystTip.lines(s, 18).stream().map(CatalystTipTest::keys).toList());
        // one side missing: "?" there, the percent "?" too
        JsonObject half = JsonParser.parseString("{\"n\":[{\"k\":\"relay\",\"e\":5,\"links\":1}]}").getAsJsonObject();
        assertArrayEquals(new Object[]{"?", "5", "?"}, CatalystTip.line(half, 0, 1).get(0).args());
        assertArrayEquals(new Object[]{1L, "?", "?"}, CatalystTip.line(half, 0, 1).get(1).args());
        // no "l" and an index out of range
        assertDoesNotThrow(() -> CatalystTip.lines(half, 0));
        assertTrue(CatalystTip.lines(half, 3).isEmpty());
        // a wrong type is read as missing
        JsonObject odd = JsonParser.parseString("{\"n\":[{\"k\":\"relay\",\"e\":\"x\",\"m\":null}]}").getAsJsonObject();
        assertEquals(List.of(List.of("node.flow")), CatalystTip.lines(odd, 0).stream().map(CatalystTipTest::keys).toList());
    }

    /** #273: which nodes can hold crystal links; the Network Map only warns on links to the others. */
    @Test
    void takesLinks() {
        JsonObject s = sample();
        List<Integer> yes = new ArrayList<>();
        for (int i = 0; i < CatalystLogic.nodes(s).size(); i++) if (CatalystLogic.takesLinks(CatalystLogic.node(s, i))) yes.add(i);
        // every crystal kind, the Monitor, the core and both flagged "other" nodes; not unloaded (7), bare other (11), no kind (18)
        assertEquals(List.of(0, 1, 2, 3, 4, 5, 6, 8, 9, 10, 12, 13, 14, 15, 16, 17), yes);
        // a wrong type is read as missing
        assertFalse(CatalystLogic.takesLinks(JsonParser.parseString("{\"k\":\"other\",\"port\":\"yes\"}").getAsJsonObject()));
        assertFalse(CatalystLogic.takesLinks(JsonParser.parseString("{\"k\":\"other\",\"port\":false}").getAsJsonObject()));
        // the flag changes nothing else: same totals, alerts and buffers as without it
        JsonObject bare = sample();
        for (int i : new int[]{9, 10}) CatalystLogic.node(bare, i).remove(CatalystLogic.PORT);
        assertEquals(CatalystLogic.totals(bare), CatalystLogic.totals(s));
        assertEquals(CatalystLogic.alerts(bare).stream().map(CatalystLogic.Alert::key).toList(),
                CatalystLogic.alerts(s).stream().map(CatalystLogic.Alert::key).toList());
        assertFalse(CatalystLogic.counts(CatalystLogic.node(s, 9)), "still not counted as a crystal buffer");
    }

    private static List<String> keys(List<CatalystTip.Part> line) {
        return line.stream().map(CatalystTip.Part::key).toList();
    }

    private static int placeholders(String text) {
        Matcher m = Pattern.compile("%(%|s|d|\\d+\\$s)").matcher(text);
        int c = 0;
        while (m.find()) if (!m.group(1).equals("%")) c++;
        return c;
    }
}
