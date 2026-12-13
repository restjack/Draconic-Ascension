package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Issue #70: DA blocks, items and renderers draw with DA's own art. Fails when an asset json under
 * {@code assets/draconicascension} names a {@code draconicevolution:} texture or model, or when renderer code points at
 * a Draconic Evolution texture, model or OBJ, DE's GUI icons (#174), or at DE's crystal / core shaders, outside the
 * short exemption list below. Since #174 every DA crystal draws with DA's own crystal shader, so no file may use DE's
 * energy-crystal shader any more (not even by import).
 * Since #216 no tools script may read a DE or Brandon's Core asset either (toolsReadNoDeAssets).
 * The full table and the reasons are in docs/ui/ART-DE-LEFTOVERS.md.
 */
class OwnArtTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/draconicascension");
    private static final Path JAVA = Path.of("src/main/java");

    /** DE art named from Java: resource paths, DE's texture constants and DE's crystal / core / beam shaders. */
    private static final List<Pattern> CODE = List.of(
            Pattern.compile("fromNamespaceAndPath\\(\\s*(DraconicEvolution\\.MODID|\"draconicevolution\")\\s*,\\s*\"(textures|models|shaders)/"),
            Pattern.compile("\"draconicevolution:(textures|models|shaders|block|item|particle)/"),
            Pattern.compile("CrystalFXRenderer\\.HIGHLIGHT"),
            Pattern.compile("RenderTileEnergyCrystal\\.crystalType"),
            Pattern.compile("RenderItemEnergyCrystal\\.CRYSTAL"),
            Pattern.compile("DEShaders\\."),
            Pattern.compile("\\bEnergyCrystalShader\\b"), // DE's crystal shader class (#174: DA's AuroraShader replaced it)
            Pattern.compile("DEGuiTextures\\.")); // DE's GUI icons (#174: the Celestial Manipulator's moved to UiIcons)

    /**
     * Files that may still use DE art, and why. Keep it short; each entry must still match (a stale entry fails too).
     * Paths are relative to src/main/java.
     */
    private static final Map<String, String> CODE_EXEMPT = Map.of( // #174 removed the last six (the crystal shader)
            "dev/restjack/draconicascension/drakegear/client/DrakeWornLayer.java",
            "#180: DA's own worn Drake chestpiece keeps Draconic's shield bubble (Draconic's effect for its own shield module, "
                    + "not art); it names Draconic's shield shader only to let those draws through and drop the rest of Draconic's model");

    /** DE's crystal shader and its render types, caught in imports too (#174). */
    private static final Pattern DE_CRYSTAL_SHADER_IMPORT = Pattern.compile(
            "import\\s+(static\\s+)?com\\.brandon3055\\.draconicevolution\\.client\\.(DEShaders|shader\\.EnergyCrystalShader|render\\.tile\\.RenderTileEnergyCrystal|render\\.item\\.RenderItemEnergyCrystal)\\b");

    /** Asset json files that may name a draconicevolution: id, and why (lang keys are not art and are skipped). */
    private static final Map<String, String> JSON_EXEMPT = Map.of();

    @Test
    void assetJsonUsesOnlyOwnArt() throws IOException {
        List<String> hits = new ArrayList<>();
        try (Stream<Path> files = Files.walk(ASSETS)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                String rel = ASSETS.relativize(p).toString().replace('\\', '/');
                if (rel.startsWith("lang/") || JSON_EXEMPT.containsKey(rel)) continue;
                List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++)
                    if (lines.get(i).contains("\"draconicevolution:")) hits.add(rel + ":" + (i + 1) + ": " + lines.get(i).trim());
            }
        }
        assertTrue(hits.isEmpty(), "asset json names Draconic Evolution art (#70; draw our own, or add a reason to JSON_EXEMPT):\n"
                + String.join("\n", hits));
    }

    @Test
    void renderersUseOnlyOwnArt() throws IOException {
        Map<String, List<String>> hits = scanCode();
        List<String> bad = new ArrayList<>();
        hits.forEach((file, lines) -> {
            if (!CODE_EXEMPT.containsKey(file)) lines.forEach(l -> bad.add(file + ":" + l));
        });
        assertTrue(bad.isEmpty(), "code points at Draconic Evolution art (#70; draw our own, or add a reason to CODE_EXEMPT):\n"
                + String.join("\n", bad));
    }

    @Test
    void exemptionsAreStillNeeded() throws IOException {
        Map<String, List<String>> hits = scanCode();
        TreeSet<String> stale = new TreeSet<>(CODE_EXEMPT.keySet());
        stale.removeAll(hits.keySet());
        assertTrue(stale.isEmpty(), "CODE_EXEMPT lists files that no longer use DE art; remove them: " + stale);
    }

    @Test
    void detectsTheOldPatterns() {
        // the lines this issue replaced must still be caught if they come back
        for (String old : List.of(
                "RenderTypes.entitySolid(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, \"textures/block/draconium_block.png\"));",
                "new OBJParser(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, \"models/block/energy_core/energy_core_model.obj\"))",
                "\"base\": \"draconicevolution:block/wyvern_relay_crystal\"",
                "private static final RenderType CRYSTAL = RenderTileEnergyCrystal.crystalType;",
                "return CrystalFXRenderer.HIGHLIGHT;",
                "DEShaders.ENERGY_CRYSTAL.setColour(ICE[0], ICE[1], ICE[2]);",
                "DEShaders.ENERGY_CRYSTAL.setMipmap(distance);",
                "ccrs.bind(RenderTileEnergyCrystal.crystalType, buffers);",
                "if (shader == null) shader = capture(RenderTileEnergyCrystal.crystalType, 0xFFFFFFFF);",
                "public static final EnergyCrystalShader CRYSTAL = new EnergyCrystalShader();",
                "TOOLKIT.createIconButton(root, 18, DEGuiTextures.getter(\"celestial_manipulator/\" + KEYS[action]));"))
            assertTrue(CODE.stream().anyMatch(p -> p.matcher(old).find()), "not caught: " + old);
    }

    @Test
    void noFileImportsDeCrystalShader() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(JAVA)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++)
                    if (DE_CRYSTAL_SHADER_IMPORT.matcher(lines.get(i).trim()).find())
                        bad.add(JAVA.relativize(p).toString().replace('\\', '/') + ":" + (i + 1) + ": " + lines.get(i).trim());
            }
        }
        assertTrue(bad.isEmpty(), "imports Draconic Evolution's crystal shader (#174: use client.AuroraShader / CrystalCache):\n"
                + String.join("\n", bad));
        for (String old : List.of(
                "import com.brandon3055.draconicevolution.client.DEShaders;",
                "import com.brandon3055.draconicevolution.client.render.tile.RenderTileEnergyCrystal;",
                "import static com.brandon3055.draconicevolution.client.DEShaders.ENERGY_CRYSTAL;"))
            assertTrue(DE_CRYSTAL_SHADER_IMPORT.matcher(old).find(), "not caught: " + old);
    }

    // ------------------------------------------------------------------ tools (#216)
    private static final Path TOOLS = Path.of("tools");

    /**
     * A tools script reading a Draconic Evolution or Brandon's Core asset: a checkout folder beside this repo, or a path
     * into their {@code assets/draconicevolution|brandonscore/textures|models}. Since #216 every DA texture is drawn by
     * DA's own code; jar names that only load the mods into a client (run_client_export, capture_wiki) are not caught.
     */
    private static final List<Pattern> TOOL_PATHS = List.of(
            Pattern.compile("[\"'](Draconic-Evolution|BrandonsCore)[\"']"),
            Pattern.compile("assets/(draconicevolution|brandonscore)/(textures|models)/"),
            Pattern.compile("[\"'](draconicevolution|brandonscore)[\"']\\s*,\\s*[\"'](textures|models)[\"']"));

    /** Tools scripts that may still name a DE path, and why (path relative to tools/). Each entry must still match. */
    private static final Map<String, String> TOOL_EXEMPT = Map.of(
            "make_drake_gear_art.py",
            "#4: reads only WHERE each part of Draconic's equipment OBJ sits on its skin (UV geometry, no pixels), and writes "
                    + "DA's own Drake skins into the draconicevolution namespace to dress Draconic's held / worn models");

    @Test
    void toolsReadNoDeAssets() throws IOException {
        Map<String, List<String>> hits = scanTools();
        List<String> bad = new ArrayList<>();
        hits.forEach((file, lines) -> {
            if (!TOOL_EXEMPT.containsKey(file)) lines.forEach(l -> bad.add("tools/" + file + ":" + l));
        });
        assertTrue(bad.isEmpty(), "a tools script reads Draconic Evolution / Brandon's Core assets (#216: no DE pixels in "
                + "DA art; draw it with tools/hdkit.py, or add a reason to TOOL_EXEMPT):\n" + String.join("\n", bad));
        TreeSet<String> stale = new TreeSet<>(TOOL_EXEMPT.keySet());
        stale.removeAll(hits.keySet());
        assertTrue(stale.isEmpty(), "TOOL_EXEMPT lists scripts that no longer name DE assets; remove them: " + stale);
    }

    @Test
    void detectsTheOldToolLines() {
        // lines like the ones #216 removed from make_slab_assets.py must still be caught if they come back
        for (String old : List.of(
                "DE_DIR = os.environ.get(\"DE_DIR\", os.path.join(HERE, \"..\", \"..\", \"Draconic-Evolution\"))",
                "DE_SIDE = os.path.join(DE_DIR, \"src\", \"main\", \"resources\", \"assets\", \"draconicevolution\", \"textures\", \"block\",",
                "rel = f\"assets/draconicevolution/models/item/equipment/{name}.obj\"",
                "p = os.path.join(BC, 'assets', 'brandonscore', 'textures', 'gui', 'button.png')"))
            assertTrue(TOOL_PATHS.stream().anyMatch(p -> p.matcher(old).find()), "not caught: " + old);
        for (String fine : List.of(
                "MODS = [\"Draconic-Evolution-*.jar\", \"BrandonsCore-*.jar\", \"codechickenlib-*.jar\"]",
                "COND = [{\"type\": \"neoforge:mod_loaded\", \"modid\": \"draconicevolution\"}]",
                "catalyst = DE + \"basic_relay_crystal\""))
            assertTrue(TOOL_PATHS.stream().noneMatch(p -> p.matcher(fine).find()), "caught by mistake: " + fine);
    }

    /** script (relative to tools/) to "line: text" for every line matching {@link #TOOL_PATHS}; # comments are skipped. */
    private static Map<String, List<String>> scanTools() throws IOException {
        Map<String, List<String>> out = new TreeMap<>();
        try (Stream<Path> files = Files.walk(TOOLS)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".py")).sorted().toList()) {
                String rel = TOOLS.relativize(p).toString().replace('\\', '/');
                List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    String t = lines.get(i).trim();
                    if (t.startsWith("#")) continue;
                    for (Pattern pat : TOOL_PATHS)
                        if (pat.matcher(t).find()) {
                            out.computeIfAbsent(rel, k -> new ArrayList<>()).add((i + 1) + ": " + t);
                            break;
                        }
                }
            }
        }
        return out;
    }

    /** file (relative to src/main/java) to "line: text" for every code line matching {@link #CODE}; comments are skipped. */
    private static Map<String, List<String>> scanCode() throws IOException {
        Map<String, List<String>> out = new TreeMap<>();
        try (Stream<Path> files = Files.walk(JAVA)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                String rel = JAVA.relativize(p).toString().replace('\\', '/');
                List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    String t = lines.get(i).trim();
                    if (t.startsWith("*") || t.startsWith("/*") || t.startsWith("//") || t.startsWith("import ")) continue;
                    for (Pattern pat : CODE)
                        if (pat.matcher(t).find()) {
                            out.computeIfAbsent(rel, k -> new ArrayList<>()).add((i + 1) + ": " + t);
                            break;
                        }
                }
            }
        }
        return out;
    }
}
