package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * #480: every DA block has a body in its block model (real geometry, baked into the chunk mesh), or is listed here with
 * the reason it shows anyway. A block drawn only by its block entity renderer vanishes past the renderer's view distance
 * (64 blocks by default): the owner saw Rift Vaults disappear 60 blocks away. Each listed reason is checked too.
 */
class BlockBodyTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/draconicascension");
    private static final Path JAVA = Path.of("src/main/java/dev/restjack/draconicascension");

    /** Blocks whose block model (or some of its states' models) has no geometry, and why they still show far away. */
    static final String VAULT = "VAULT: the base and the shut lid are made in code from the renderer's parts (VaultStaticModel)";
    static final Map<String, String> NO_BODY_IN_JSON = Map.of(
            "drake_rift_vault", VAULT,
            "wyvern_rift_vault", VAULT,
            "draconic_rift_vault", VAULT,
            "chaotic_rift_vault", VAULT,
            "creative_rift_vault", VAULT,
            "fusion_conductor", "WHOLE_VIEW: all moving parts (floating crystal, spinning ring); drawn as far as the chunks",
            "decorative_crystal", "DECO: base off; Still in the chunk mesh (#365), Animated drawn as far as the chunks (#480)",
            "dislocator_pedestal_portal", "INVISIBLE: the portal pane is see-through on purpose; the pedestal under it has a body");

    @Test
    void everyBlockHasABodyOrAReason() throws IOException {
        Set<String> noBody = new TreeSet<>();
        int checked = 0;
        try (Stream<Path> files = Files.list(ASSETS.resolve("blockstates"))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                checked++;
                String name = p.getFileName().toString().replace(".json", "");
                for (String model : models(JsonParser.parseString(Files.readString(p)).getAsJsonObject()))
                    if (!hasGeometry(model, 0)) {
                        noBody.add(name);
                        break;
                    }
            }
        }
        assertTrue(checked > 100, "found the blockstates");
        Set<String> unlisted = new TreeSet<>(noBody);
        unlisted.removeAll(NO_BODY_IN_JSON.keySet());
        assertTrue(unlisted.isEmpty(), "blocks with a particle-only model (drawn only by a block renderer, so they vanish past its "
                + "view distance): give them a body, or list them with a reason: " + unlisted);
        Set<String> stale = new TreeSet<>(NO_BODY_IN_JSON.keySet());
        stale.removeAll(noBody);
        assertTrue(stale.isEmpty(), "listed but have a body now, take them off the list: " + stale);
    }

    /** The vault's body is made in code: the base and the shut lid in the chunk mesh, for every tier and the Creative Vault. */
    @Test
    void vaultBodyIsInTheChunkMesh() throws IOException {
        String model = Files.readString(JAVA.resolve("vault/client/VaultStaticModel.java"));
        assertTrue(model.contains("RiftVaults.BLOCKS") && model.contains("RiftVaults.CREATIVE"), "every vault block is wrapped");
        assertTrue(model.contains("VaultLook.staticParts"), "the body is the renderer's own parts");
        assertTrue(Files.readString(JAVA.resolve("vault/client/VaultClient.java")).contains("VaultStaticModel::wrapModels"), "the wrap is registered");
        for (Map.Entry<String, String> e : NO_BODY_IN_JSON.entrySet())
            if (e.getValue().equals(VAULT)) assertTrue(e.getKey().endsWith("_rift_vault"), e.getKey());
    }

    /** Blocks with no body at all are drawn by their renderer as far as the chunks round them ({@code RenderLod.wholeBlockView}). */
    @Test
    void bodilessRenderersReachTheRenderDistance() throws IOException {
        Map<String, String> renderers = new TreeMap<>(Map.of(
                "fusion_conductor", "fusion/RenderTileFusionConductor.java",
                "decorative_crystal", "deco/client/DecoCrystalRenderer.java"));
        List<String> bad = new ArrayList<>();
        for (Map.Entry<String, String> e : renderers.entrySet()) {
            String src = Files.readString(JAVA.resolve(e.getValue()));
            if (!src.contains("getViewDistance()") || !src.contains("RenderLod.wholeBlockView(")) bad.add(e.getKey());
        }
        assertTrue(bad.isEmpty(), "renderers that must reach the render distance: " + bad);
        assertTrue(Files.readString(JAVA.resolve("deco/client/DecoStaticModel.java")).contains("wrapModels"), "Still crystals are in the chunk mesh");
    }

    /** Every model a blockstate uses (variants, lists of weighted models, multipart). */
    static List<String> models(JsonObject state) {
        List<String> out = new ArrayList<>();
        if (state.has("variants"))
            for (Map.Entry<String, JsonElement> v : state.getAsJsonObject("variants").entrySet()) addModels(v.getValue(), out);
        if (state.has("multipart"))
            for (JsonElement part : state.getAsJsonArray("multipart")) addModels(part.getAsJsonObject().get("apply"), out);
        return out;
    }

    private static void addModels(JsonElement apply, List<String> out) {
        if (apply.isJsonArray()) for (JsonElement a : apply.getAsJsonArray()) out.add(a.getAsJsonObject().get("model").getAsString());
        else out.add(apply.getAsJsonObject().get("model").getAsString());
    }

    /**
     * True if the model has geometry: elements, a custom loader (OBJ and the like), or a parent that has. Vanilla parents
     * count as geometry except the empty ones ({@code block/block}, {@code block/thin_block}).
     */
    static boolean hasGeometry(String id, int depth) throws IOException {
        assertTrue(depth < 16, "parent loop at " + id);
        String ns = id.contains(":") ? id.substring(0, id.indexOf(':')) : "minecraft";
        String path = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        if (!ns.equals("draconicascension")) return !path.equals("block/block") && !path.equals("block/thin_block");
        Path file = ASSETS.resolve("models/" + path + ".json");
        assertTrue(Files.exists(file), "missing model " + id);
        JsonObject m = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        if (m.has("elements") && !m.getAsJsonArray("elements").isEmpty()) return true;
        if (m.has("loader")) return true;
        return m.has("parent") && hasGeometry(m.get("parent").getAsString(), depth + 1);
    }

    @Test
    void theCheckTellsABodyFromParticles() throws IOException {
        assertFalse(hasGeometry("draconicascension:block/fusion_conductor", 0), "particle only");
        assertTrue(hasGeometry("minecraft:block/cube_all", 0));
        assertFalse(hasGeometry("minecraft:block/block", 0));
        assertEquals(List.of("a:x", "a:y", "a:z"), models(JsonParser.parseString("""
                {"variants":{"":{"model":"a:x"},"b=1":[{"model":"a:y"}]},"multipart":[{"apply":{"model":"a:z"}}]}""").getAsJsonObject()));
    }
}
