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
        for (String f : List.of("NetworkMap.java", "NetworkMapService.java", "CatalystIndex.java")) {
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
}
