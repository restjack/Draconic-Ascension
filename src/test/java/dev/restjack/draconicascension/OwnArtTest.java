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
 * short exemption list below.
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
            Pattern.compile("DEGuiTextures\\.")); // DE's GUI icons (#174: the Celestial Manipulator's moved to UiIcons)

    /**
     * Files that may still use DE art, and why. Keep it short; each entry must still match (a stale entry fails too).
     * Paths are relative to src/main/java.
     */
    private static final Map<String, String> CODE_EXEMPT = Map.of(
            "dev/restjack/draconicascension/client/CrystalCache.java", "shared near look of the crystals below: DE's energy-crystal shader on DA's crystal OBJ",
            "dev/restjack/draconicascension/ward/client/WardModel.java", "Ward Crystal core: DE's energy-crystal shader (owner to pick after the Fusion Conductor look)",
            "dev/restjack/draconicascension/fieldcrystal/client/FieldCrystalModel.java", "Field Crystal: DE's energy-crystal shader (same)",
            "dev/restjack/draconicascension/solar/client/SolarModel.java", "Solar Crystal core: DE's energy-crystal shader (same)",
            "dev/restjack/draconicascension/rift/client/RiftModel.java", "Rift crystal: DE's energy-crystal shader (same)",
            "dev/restjack/draconicascension/catalyst/client/CatalystModel.java", "Crystal Catalyst: DE's energy-crystal shader (same)");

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
                "TOOLKIT.createIconButton(root, 18, DEGuiTextures.getter(\"celestial_manipulator/\" + KEYS[action]));"))
            assertTrue(CODE.stream().anyMatch(p -> p.matcher(old).find()), "not caught: " + old);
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
