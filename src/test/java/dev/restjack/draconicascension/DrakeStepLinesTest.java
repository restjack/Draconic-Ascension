package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;

/**
 * #602: for the Mob Grinder, Celestial Manipulator, Soul Spawner and Injector Kit ladders, Draconic Evolution's own
 * block stays the Drake step (no DA Drake block). The Wyvern tier's tooltip, the JEI page and the guide's tier table
 * say so, naming DE's block by the name DE's lang gives it.
 */
class DrakeStepLinesTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path GUIDE = Path.of("src/main/resources/assets/draconicevolution/guides/draconicevolution/guide");
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");

    /** One ladder: DE's block (its DE lang key and shown name), DA's tooltip key and the class that shows it, the JEI family, the guide page and its Drake row. */
    private record Ladder(String deKey, String deName, String tooltipKey, String source, String jeiFamily, String guide, String drakeRow) {}

    private static final List<Ladder> LADDERS = List.of(
            new Ladder("block.draconicevolution.grinder", "Mob Grinder", "tooltip.draconicascension.mob_grinder.drake_step",
                    "grinder/MobGrinderBlock.java", "mob_grinder", "machines/mob_grinder_tiers.md", "| Drake: Draconic Evolution's Mob Grinder |"),
            new Ladder("block.draconicevolution.celestial_manipulator", "Celestial Manipulator", "tooltip.draconicascension.celestial.drake_step",
                    "celestial/CelestialBlock.java", "celestial_manipulator", "machines/celestial_tiers.md",
                    "| Drake: Draconic Evolution's Celestial Manipulator |"),
            new Ladder("block.draconicevolution.stabilized_spawner", "Stabilized Mob Spawner", "tooltip.draconicascension.soul_spawner.drake_step",
                    "spawner/SoulSpawnerBlock.java", "soul_spawner", "machines/soul_spawner_tiers.md",
                    "| Drake: Draconic Evolution's Stabilized Mob Spawner (Chaotic core) |"),
            new Ladder("block.draconicevolution.basic_crafting_injector", "Drake Fusion Crafting Injector",
                    "tooltip.draconicascension.injector_kit.drake_step", "injector/InjectorKits.java", "injector_kit",
                    "fusion_crafting/injector_kits.md", "| Drake | Draconic Evolution's Drake Fusion Crafting Injector |"));

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
    }

    @Test
    void wyvernTooltipNamesDesBlockAsTheDrakeStep() throws IOException {
        JsonObject lang = lang();
        for (Ladder l : LADDERS) {
            assertTrue(lang.has(l.tooltipKey()), "missing " + l.tooltipKey());
            String text = lang.get(l.tooltipKey()).getAsString();
            assertTrue(text.contains("Draconic Evolution's " + l.deName()), l.tooltipKey() + " names DE's " + l.deName());
            assertTrue(text.contains("the Drake step"), l.tooltipKey() + " says it is the Drake step");
            assertTrue(Files.readString(SRC.resolve(l.source())).contains("\"" + l.tooltipKey() + "\""), l.source() + " shows " + l.tooltipKey());
        }
    }

    @Test
    void jeiPageNamesDesBlockAsTheDrakeStep() throws IOException {
        JsonObject lang = lang();
        for (Ladder l : LADDERS) {
            String key = dev.restjack.draconicascension.compat.JeiInfo.KEY + l.jeiFamily();
            String text = lang.get(key).getAsString();
            assertTrue(text.contains("Draconic Evolution's") && text.contains(l.deName() + " is the Drake step"),
                    key + " says DE's " + l.deName() + " is the Drake step");
        }
    }

    @Test
    void guideTierTableHasDesBlockInTheDrakeRow() throws IOException {
        for (Ladder l : LADDERS) {
            String md = Files.readString(GUIDE.resolve(l.guide()));
            assertTrue(md.contains(l.drakeRow()), l.guide() + " Drake row: " + l.drakeRow());
            assertTrue(md.contains("Drake step"), l.guide() + " says Drake step");
        }
    }

    /** The names above are DE's own (checked against DE's lang when its jar is in libs/; it is not in every checkout). */
    @Test
    void namesMatchDraconicEvolutionsLang() throws IOException {
        Path jar;
        try (var files = Files.list(Path.of("libs"))) {
            jar = files.filter(p -> p.getFileName().toString().startsWith("Draconic-Evolution-") && p.toString().endsWith(".jar"))
                    .findFirst().orElse(null);
        } catch (java.nio.file.NoSuchFileException e) {
            jar = null;
        }
        org.junit.jupiter.api.Assumptions.assumeTrue(jar != null, "no Draconic Evolution jar in libs/");
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            var entry = zip.getEntry("assets/draconicevolution/lang/en_us.json");
            assertNotNull(entry, "DE's en_us.json");
            JsonObject de = JsonParser.parseString(new String(zip.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            for (Ladder l : LADDERS) assertEquals(l.deName(), de.get(l.deKey()).getAsString(), l.deKey());
        }
    }
}
