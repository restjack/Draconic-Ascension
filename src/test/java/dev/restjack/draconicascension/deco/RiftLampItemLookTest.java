package dev.restjack.draconicascension.deco;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * Issue #222: a Rift Lamp item (and the old inverted one) shows the look its block has when placed with no signal:
 * the item's own redstone mode (block_state component, kept by the loot), else the block's default mode. Checked for
 * every tier and both lamp kinds against the placed single lamp's blockstate (all join sides off, no signal).
 */
class RiftLampItemLookTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/draconicascension");
    private static final String MOD = "draconicascension:";
    private static final List<String> MODES = List.of("always_on", "with_signal", "without_signal");

    private static JsonObject json(Path p) throws IOException {
        assertTrue(Files.exists(p), "missing " + p);
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    private static JsonObject model(String ref) throws IOException {
        return json(ASSETS.resolve("models/" + ref.substring(MOD.length()) + ".json"));
    }

    /** The textures a model draws ("*" after a glowing layer); cube_all and other parent-only models by their textures. */
    private static Set<String> textures(String ref) throws IOException {
        JsonObject m = model(ref);
        JsonObject tex = m.getAsJsonObject("textures");
        Set<String> out = new TreeSet<>();
        if (!m.has("elements")) {
            assertEquals("minecraft:block/cube_all", m.get("parent").getAsString(), ref);
            out.add(tex.get("all").getAsString());
            return out;
        }
        for (JsonElement ee : m.getAsJsonArray("elements")) {
            JsonObject e = ee.getAsJsonObject();
            boolean glow = e.has("light_emission") && e.get("light_emission").getAsInt() == 15;
            for (var f : e.getAsJsonObject("faces").entrySet())
                out.add(tex.get(f.getValue().getAsJsonObject().get("texture").getAsString().substring(1)).getAsString() + (glow ? "*" : ""));
        }
        return out;
    }

    /** The placed single lamp (no join, no signal) in {@code mode}: the textures of every part that applies. */
    private static Set<String> placed(String block, String mode) throws IOException {
        Map<String, String> state = new HashMap<>();
        for (DecoJoin.Side side : DecoJoin.Side.values()) state.put(side.key(), "false");
        state.put("mode", mode);
        state.put("lit", "false");
        Set<String> out = new TreeSet<>();
        for (JsonElement el : json(ASSETS.resolve("blockstates/" + block + ".json")).getAsJsonArray("multipart")) {
            JsonObject part = el.getAsJsonObject();
            if (part.has("when") && !DecoJoinFilesTest.matches(part.getAsJsonObject("when"), state)) continue;
            out.addAll(textures(part.getAsJsonObject("apply").get("model").getAsString()));
        }
        assertFalse(out.isEmpty(), block + " draws nothing in " + mode);
        return out;
    }

    /** The model the item shows when its block_state component says {@code mode} (null: no component). */
    static String itemModel(JsonObject item, String mode) {
        JsonObject m = item.getAsJsonObject("model");
        assertEquals("minecraft:select", m.get("type").getAsString());
        assertEquals("minecraft:block_state", m.get("property").getAsString());
        assertEquals("mode", m.get("block_state_property").getAsString());
        JsonObject pick = m.getAsJsonObject("fallback");
        if (mode != null)
            for (JsonElement c : m.getAsJsonArray("cases"))
                if (c.getAsJsonObject().get("when").getAsString().equals(mode)) pick = c.getAsJsonObject().getAsJsonObject("model");
        assertEquals("minecraft:model", pick.get("type").getAsString());
        return pick.get("model").getAsString();
    }

    @Test
    void itemShowsThePlacedLookInEveryMode() throws IOException {
        for (String t : DecoIds.TIERS)
            for (String kind : List.of("lamp", "inv_lamp")) {
                String id = DecoIds.ids(t).get(kind);
                JsonObject item = json(ASSETS.resolve("items/" + id + ".json"));
                // Deco.java: the plain lamp places With signal, the old inverted one Without signal
                String byDefault = kind.equals("lamp") ? "with_signal" : "without_signal";
                // the old inverted item places the plain lamp (#129), so it shows the plain lamp's look (#552: its own
                // blockstate has one look, it only lives until chunk load)
                String placedAs = DecoIds.ids(t).get("lamp");
                for (String mode : MODES)
                    assertEquals(placed(placedAs, mode), textures(itemModel(item, mode)), id + " item with mode " + mode);
                assertEquals(placed(placedAs, byDefault), textures(itemModel(item, null)), id + " plain item (" + byDefault + ")");
            }
    }

    /** The owner's case: a new plain lamp is off with no signal, so its item shows the off look (dark disc). */
    @Test
    void plainLampItemIsOff() throws IOException {
        for (String t : DecoIds.TIERS) {
            JsonObject item = json(ASSETS.resolve("items/" + DecoIds.ids(t).get("lamp") + ".json"));
            assertEquals(Set.of(MOD + "block/deco/lamp_off_" + t), textures(itemModel(item, null)), t);
            assertTrue(textures(itemModel(item, "always_on")).contains(MOD + "block/deco/lamp_glow_" + t + "*"), t + " Always on is lit");
        }
    }
}
