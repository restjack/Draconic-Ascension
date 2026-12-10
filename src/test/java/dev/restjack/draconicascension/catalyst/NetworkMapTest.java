package dev.restjack.draconicascension.catalyst;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** #10: the Network Map's summary, read-only from the Crystal Network Monitors' last snapshots. */
class NetworkMapTest {
    private static final String OW = "minecraft:overworld", NETHER = "minecraft:the_nether";
    private static final NetworkMap.Viewer HERE = new NetworkMap.Viewer(OW, 0, 64, 0);

    /** 0 cat, 1 relay, 2 field (over its limit: a problem), 3 unl (in another chunk). */
    private static JsonObject snapshot() {
        return JsonParser.parseString("""
                {"cap":256,"trunc":false,"age":10,
                 "n":[
                  {"k":"cat","p":[0,64,0],"tier":1,"e":0,"m":1,"links":1},
                  {"k":"relay","p":[1,64,0],"tier":2,"e":32000000,"m":64000000},
                  {"k":"field","p":[3,64,0],"tier":1,"e":8000000,"m":16000000,"found":40,"limit":32},
                  {"k":"unl","p":[40,64,0]}],
                 "l":[[0,1,0],[1,2,700],[1,3,0]],
                 "fl":[],
                 "mach":[{"via":2,"f":600,"cap":32000,"s":0}]}""").getAsJsonObject();
    }

    private static NetworkMap.Entry at(String dim, int x, JsonObject s) {
        return new NetworkMap.Entry(dim, x, 64, 0, s);
    }

    @Test
    void rowReadsTheMonitorsNumbers() {
        JsonObject s = snapshot();
        JsonObject sum = NetworkMap.summary(List.of(at(OW, 0, s)), HERE, -1);
        JsonObject r = sum.getAsJsonArray("mons").get(0).getAsJsonObject();
        CatalystLogic.Totals t = CatalystLogic.totals(s);
        assertEquals(t.stored(), r.get("ts").getAsLong());
        assertEquals(t.capacity(), r.get("tc").getAsLong());
        assertEquals(t.out(), r.get("tout").getAsLong());
        assertEquals(3, r.get("nn").getAsInt(), "crystals: every node but the Monitor");
        assertEquals(1, r.get("nm").getAsInt());
        assertEquals(1, r.get("lk").getAsInt());
        assertEquals(CatalystLogic.statusState(s).id, r.get(StatusState.JSON).getAsString(), "the Monitor's own status rule");
        assertEquals(StatusState.STOPPED.id, r.get(StatusState.JSON).getAsString(), "a Field Crystal over its limit is a problem");
        assertEquals(2, r.get("ch").getAsInt(), "chunks 0,0 and 2,0");
        assertEquals(10, r.get("age").getAsLong());
        assertFalse(r.has("n"), "only the selected row carries its network");
        assertEquals(0, sum.get("more").getAsInt());
        assertEquals(1, sum.getAsJsonObject("dims").get(OW).getAsInt());
    }

    @Test
    void selectedRowCarriesNodesLinksAndAlerts() {
        JsonObject r = NetworkMap.summary(List.of(at(OW, 0, snapshot())), HERE, 0).getAsJsonArray("mons").get(0).getAsJsonObject();
        JsonArray n = r.getAsJsonArray("n");
        assertEquals(4, n.size());
        assertEquals("relay", n.get(1).getAsJsonObject().get("k").getAsString());
        assertEquals(500, n.get(1).getAsJsonObject().get("f").getAsInt(), "fill in thousandths");
        assertFalse(n.get(0).getAsJsonObject().has("f"), "the Monitor holds no buffer worth a fill");
        assertFalse(n.get(3).getAsJsonObject().has("f"), "an unloaded neighbour has no fill");
        assertEquals(3, r.getAsJsonArray("l").size());
        List<String> keys = new ArrayList<>();
        r.getAsJsonArray("al").forEach(a -> keys.add(a.getAsJsonObject().get("k").getAsString()));
        assertEquals("over_limit", keys.get(0), "worst first, as on the Monitor's Alerts page");
        assertTrue(keys.contains("unloaded"), "a link into an unloaded chunk is listed");
        assertEquals(CatalystLogic.alerts(snapshot()).size(), keys.size());
    }

    @Test
    void sortYourDimensionFirstThenNearest() {
        JsonObject s = snapshot();
        List<NetworkMap.Entry> rows = NetworkMap.sorted(List.of(at(NETHER, 1, s), at(OW, 500, s), at(OW, -20, s), at(OW, 100, s)), HERE);
        assertEquals(List.of(-20, 100, 500, 1), rows.stream().map(NetworkMap.Entry::x).toList());
        rows = NetworkMap.sorted(rows, new NetworkMap.Viewer(NETHER, 0, 64, 0));
        assertEquals(NETHER, rows.get(0).dim());
    }

    @Test
    void capsTheList() {
        List<NetworkMap.Entry> many = new ArrayList<>();
        for (int i = 0; i < NetworkMap.MAX_MONITORS + 5; i++) many.add(at(OW, i * 16, null));
        JsonObject sum = NetworkMap.summary(many, HERE, -1);
        assertEquals(NetworkMap.MAX_MONITORS, sum.getAsJsonArray("mons").size());
        assertEquals(5, sum.get("more").getAsInt());
        assertEquals(NetworkMap.MAX_MONITORS, sum.getAsJsonObject("dims").get(OW).getAsInt(), "dimension counts are of the listed rows");
    }

    @Test
    void noSnapshotYet() {
        JsonObject r = NetworkMap.summary(List.of(at(OW, 0, null)), HERE, 0).getAsJsonArray("mons").get(0).getAsJsonObject();
        assertEquals(NetworkMap.NO_DATA, r.get(StatusState.JSON).getAsString());
        assertFalse(r.has("ts") || r.has("n"), "nothing to show before the first walk");
    }

    @Test
    void limitedSnapshotStaysLimited() {
        JsonObject lim = CatalystLogic.limited(snapshot());
        JsonObject r = NetworkMap.summary(List.of(at(OW, 0, lim)), HERE, 0).getAsJsonArray("mons").get(0).getAsJsonObject();
        assertTrue(r.get(CatalystLogic.LIMITED).getAsBoolean());
        assertEquals(3, r.get("nn").getAsInt(), "counts come through");
        assertFalse(r.has("n") || r.has("l") || r.has("al") || r.has("ch"), "no positions in a limited row (audit L6)");
    }

    @Test
    void bigNetworkIsCut() {
        JsonObject s = snapshot();
        JsonArray nodes = s.getAsJsonArray("n");
        while (nodes.size() < NetworkMap.MAX_NODES + 10)
            nodes.add(JsonParser.parseString("{\"k\":\"relay\",\"p\":[" + nodes.size() + ",64,0],\"e\":0,\"m\":4000000}"));
        s.getAsJsonArray("l").add(JsonParser.parseString("[1," + (nodes.size() - 1) + ",0]"));
        JsonObject r = NetworkMap.summary(List.of(at(OW, 0, s)), HERE, 0).getAsJsonArray("mons").get(0).getAsJsonObject();
        assertEquals(NetworkMap.MAX_NODES, r.getAsJsonArray("n").size());
        assertEquals(10, r.get("cut").getAsInt());
        assertEquals(3, r.getAsJsonArray("l").size(), "a link to a node past the cut is dropped");
    }

    /** One network view (#113): the map reads snapshots and never walks, nor asks the screen read (which walks). */
    @Test
    void mapNeverWalks() throws IOException {
        Path dir = Path.of("src/main/java/dev/restjack/draconicascension/catalyst");
        for (String f : List.of("NetworkMap.java", "NetworkMapService.java", "CatalystIndex.java", "NetworkMapNet.java", "MapFrame.java")) {
            String text = Files.readString(dir.resolve(f));
            assertFalse(text.contains("CatalystWalk.walk(") || text.contains("screenState("), f + " walks a network");
        }
        assertTrue(Files.readString(dir.resolve("NetworkMapService.java")).contains(".mapState()"), "the service reads mapState()");
        String tile = Files.readString(dir.resolve("CatalystTile.java"));
        int at = tile.indexOf("JsonObject mapState()");
        assertTrue(at > 0);
        String body = tile.substring(at, tile.indexOf("\n    }\n", at));
        assertFalse(body.contains("walk("), "mapState() never walks");
        assertTrue(tile.contains("CatalystIndex.add(this)") && tile.contains("CatalystIndex.remove(this)"), "the tile keeps the index");
    }

    // ------------------------------------------------------------------ slice 3: the Map screen's data

    @Test
    void pickByPlaceNotByRow() {
        JsonObject s = snapshot();
        List<NetworkMap.Entry> e = List.of(at(OW, 500, s), at(OW, 20, s), at(NETHER, 20, s));
        JsonObject sum = NetworkMap.summary(e, HERE, OW, 500, 64, 0);
        int sel = sum.get("sel").getAsInt();
        assertEquals(1, sel, "the row moved (nearest first) but the pick follows the Monitor");
        assertTrue(sum.getAsJsonArray("mons").get(sel).getAsJsonObject().has("n"));
        assertFalse(sum.getAsJsonArray("mons").get(0).getAsJsonObject().has("n"));
        assertEquals(0, NetworkMap.summary(e, HERE, null, 0, 0, 0).get("sel").getAsInt(), "nothing picked: the first row");
        assertEquals(0, NetworkMap.summary(e, HERE, OW, 999, 64, 0).get("sel").getAsInt(), "a Monitor that is gone: the first row");
        assertEquals(2, NetworkMap.summary(e, HERE, NETHER, 20, 64, 0).get("sel").getAsInt(), "same place, other dimension");
        assertEquals(-1, NetworkMap.summary(List.of(), HERE, null, 0, 0, 0).get("sel").getAsInt(), "no Monitors: none");
    }

    @Test
    void selectedNodesCarryTheirStats() {
        JsonObject s = snapshot();
        s.getAsJsonArray("n").get(1).getAsJsonObject().addProperty("range", 32);
        s.getAsJsonArray("n").get(1).getAsJsonObject().addProperty("name", "block.draconicevolution.wyvern_relay_crystal");
        JsonObject n = NetworkMap.summary(List.of(at(OW, 0, s)), HERE, 0).getAsJsonArray("mons").get(0).getAsJsonObject()
                .getAsJsonArray("n").get(1).getAsJsonObject();
        assertEquals(32, n.get("rng").getAsInt());
        assertEquals(32_000_000L, n.get("e").getAsLong());
        assertEquals(64_000_000L, n.get("m").getAsLong());
        assertEquals("block.draconicevolution.wyvern_relay_crystal", n.get("name").getAsString());
    }

    @Test
    void linkWarnings() {
        JsonObject s = snapshot();
        JsonArray n = s.getAsJsonArray("n");
        n.get(1).getAsJsonObject().addProperty("range", 16);
        n.get(2).getAsJsonObject().addProperty("range", 16);
        // a fifth node: no crystal there any more, and a far relay out of both ranges
        n.add(JsonParser.parseString("{\"k\":\"other\",\"p\":[2,64,2]}"));
        n.add(JsonParser.parseString("{\"k\":\"relay\",\"p\":[1,64,40],\"e\":0,\"m\":4000000,\"range\":16}"));
        s.getAsJsonArray("l").add(JsonParser.parseString("[1,4,0]"));
        s.getAsJsonArray("l").add(JsonParser.parseString("[1,5,0]"));
        JsonArray lw = NetworkMap.summary(List.of(at(OW, 0, s)), HERE, 0).getAsJsonArray("mons").get(0).getAsJsonObject().getAsJsonArray("lw");
        List<String> kinds = new ArrayList<>();
        List<Integer> links = new ArrayList<>();
        lw.forEach(w -> {
            kinds.add(w.getAsJsonObject().get("k").getAsString());
            links.add(w.getAsJsonObject().get("i").getAsInt());
        });
        assertEquals(List.of(NetworkMap.LINK_UNLOADED, NetworkMap.LINK_OTHER, NetworkMap.LINK_RANGE), kinds);
        assertEquals(List.of(2, 3, 4), links, "the link's place in the row's own list");
        assertEquals(40, lw.get(2).getAsJsonObject().get("len").getAsInt());
    }

    /** #273: a working link to a CrystalPort block (Charger, Magnet, Pedestal, Mob Grinder) is no warning. */
    @Test
    void linkToPortBlockIsFine() {
        JsonObject s = snapshot();
        JsonArray n = s.getAsJsonArray("n");
        n.get(1).getAsJsonObject().addProperty("range", 16);
        n.add(JsonParser.parseString("{\"k\":\"other\",\"p\":[2,64,2],\"e\":5,\"m\":10,\"range\":16,\"port\":true,\"name\":\"block.draconicascension.rift_charger\"}"));
        n.add(JsonParser.parseString("{\"k\":\"other\",\"p\":[1,64,40],\"range\":16,\"port\":true}"));
        n.add(JsonParser.parseString("{\"k\":\"other\",\"p\":[2,64,3],\"port\":false}"));
        s.getAsJsonArray("l").add(JsonParser.parseString("[1,4,50]"));
        s.getAsJsonArray("l").add(JsonParser.parseString("[1,5,0]"));
        s.getAsJsonArray("l").add(JsonParser.parseString("[1,6,0]"));
        JsonObject row = NetworkMap.summary(List.of(at(OW, 0, s)), HERE, 0).getAsJsonArray("mons").get(0).getAsJsonObject();
        List<String> kinds = new ArrayList<>();
        List<Integer> links = new ArrayList<>();
        row.getAsJsonArray("lw").forEach(w -> {
            kinds.add(w.getAsJsonObject().get("k").getAsString());
            links.add(w.getAsJsonObject().get("i").getAsInt());
        });
        // 2: into the unloaded chunk; 3 (to the Charger) is fine; 4: a port block out of range; 5: a block without links
        assertEquals(List.of(NetworkMap.LINK_UNLOADED, NetworkMap.LINK_RANGE, NetworkMap.LINK_OTHER), kinds);
        assertEquals(List.of(2, 4, 5), links);
        // the flag reaches the map, the kind stays "other"
        JsonObject port = row.getAsJsonArray("n").get(4).getAsJsonObject();
        assertTrue(port.get(CatalystLogic.PORT).getAsBoolean());
        assertEquals(CatalystLogic.OTHER, port.get("k").getAsString());
        assertFalse(port.has("f"), "not counted as a crystal buffer");
    }

    @Test
    void linkInRangeOfOneEndIsFine() {
        JsonObject s = snapshot();
        s.getAsJsonArray("n").get(1).getAsJsonObject().addProperty("range", 1);
        s.getAsJsonArray("n").get(2).getAsJsonObject().addProperty("range", 2); // the link 1-2 is 2 blocks long
        JsonArray lw = NetworkMap.summary(List.of(at(OW, 0, s)), HERE, 0).getAsJsonArray("mons").get(0).getAsJsonObject().getAsJsonArray("lw");
        assertEquals(1, lw.size(), "only the link into the unloaded chunk");
        assertEquals(NetworkMap.LINK_UNLOADED, lw.get(0).getAsJsonObject().get("k").getAsString());
    }

    @Test
    void chunkPacking() {
        for (int[] c : new int[][]{{0, 0}, {-1, 5}, {30000, -30000}, {-7, -9}}) {
            long p = NetworkMap.chunk(c[0], c[1]);
            assertEquals(c[0], NetworkMap.chunkX(p));
            assertEquals(c[1], NetworkMap.chunkZ(p));
        }
        assertEquals(java.util.Set.of(NetworkMap.chunk(0, 0), NetworkMap.chunk(2, 0)), NetworkMap.chunks(snapshot()));
    }
}
