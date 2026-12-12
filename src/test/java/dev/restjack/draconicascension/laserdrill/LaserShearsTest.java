package dev.restjack.draconicascension.laserdrill;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * #416: which blocks the Laser Shears module counts as shear-able. The rule ({@link LaserDrillMath#shearable}): vanilla
 * shears' tool rules are quick on it, or it is in the {@code draconicascension:laser_shearable} block tag. The tag holds
 * exactly the vanilla blocks whose loot asks for shears that the tool rules leave out (the GameTest
 * {@code laser_shears_covers_loot} checks that against the game's own loot tables, which unit tests can't read).
 */
class LaserShearsTest {
    /** What vanilla shears' tool rules name one by one (ShearsItem.createToolProperties); leaves and wool go by their tags. */
    private static final Set<String> TOOL_RULE_BLOCKS = Set.of("cobweb", "vine", "glow_lichen");

    /** The tag's blocks: vanilla's loot-only shear blocks. */
    private static final Set<String> TAGGED = Set.of("short_grass", "tall_grass", "short_dry_grass", "tall_dry_grass", "fern", "large_fern",
            "bush", "dead_bush", "seagrass", "tall_seagrass", "hanging_roots", "pale_hanging_moss", "small_dripleaf", "nether_sprouts",
            "twisting_vines", "twisting_vines_plant", "weeping_vines", "weeping_vines_plant");

    @Test
    void theRule() {
        assertTrue(LaserDrillMath.shearable(15F, false), "cobweb and leaves: shears are quick on them");
        assertTrue(LaserDrillMath.shearable(5F, false), "wool");
        assertTrue(LaserDrillMath.shearable(2F, false), "vines and glow lichen");
        assertFalse(LaserDrillMath.shearable(1F, false), "stone, dirt, logs: no rule, not in the tag");
        assertTrue(LaserDrillMath.shearable(1F, true), "grass, ferns, seagrass: in the tag");
    }

    @Test
    void theTagHoldsVanillasLootOnlyShearBlocks() throws IOException {
        assertEquals(new TreeSet<>(TAGGED), tagBlocks(), "draconicascension:laser_shearable");
        for (String b : TOOL_RULE_BLOCKS) assertFalse(TAGGED.contains(b), b + " is in shears' own rules, not the tag");
        for (String b : TAGGED) assertFalse(b.endsWith("_leaves") || b.endsWith("_wool"), b + ": leaves and wool go by shears' rules");
    }

    private static Set<String> tagBlocks() throws IOException {
        Set<String> out = new TreeSet<>();
        for (JsonElement v : JsonParser.parseString(Files.readString(Path.of("src/main/resources/data/draconicascension/tags/block/laser_shearable.json")))
                .getAsJsonObject().getAsJsonArray("values")) {
            String id = v.getAsString();
            assertTrue(id.startsWith("minecraft:"), id);
            out.add(id.substring("minecraft:".length()));
        }
        return out;
    }
}
