package dev.restjack.draconicascension.compat;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/** Every DA item (one item model per item) has a JEI Information page, and every page's text is used. */
class JeiInfoTest {
    private static Path res(String path) throws Exception {
        return Path.of(JeiInfoTest.class.getClassLoader().getResource(path).toURI());
    }

    @Test
    void everyItemHasInfoText() throws Exception {
        JsonObject lang = JsonParser.parseString(Files.readString(res("assets/draconicascension/lang/en_us.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        List<String> items;
        try (Stream<Path> s = Files.list(res("assets/draconicascension/items"))) {
            items = s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json")).map(n -> n.substring(0, n.length() - 5)).toList();
        }
        assertFalse(items.isEmpty());
        Set<String> used = new HashSet<>();
        for (String item : items) {
            String family = JeiInfo.family(item);
            if (family == null) continue;
            assertTrue(lang.has(JeiInfo.KEY + family), item + " -> missing lang key " + JeiInfo.KEY + family);
            assertFalse(lang.get(JeiInfo.KEY + family).getAsString().isBlank(), JeiInfo.KEY + family);
            used.add(JeiInfo.KEY + family);
        }
        for (String key : lang.keySet())
            if (key.startsWith(JeiInfo.KEY)) assertTrue(used.contains(key), key + " matches no item");
    }

    @Test
    void familyStripsTierAndItemPrefix() {
        assertEquals("solar_crystal", JeiInfo.family("chaotic_solar_crystal"));
        assertNull(JeiInfo.family("creative_rift_void_crystal"), "#128: the old void item is hidden, no page of its own");
        assertEquals("looting", JeiInfo.family("item_drake_looting"));
        assertEquals("soulbound", JeiInfo.family("item_wyvern_soulbound"));
        assertEquals("drake_gear", JeiInfo.family("drake_chestpiece"));
        assertNull(JeiInfo.family("rift_meter"), "#107: the old Rift Meter block is hidden (the Monitor took over)");
        assertEquals("deco_stone", JeiInfo.family("polished_wyvern_stone_slab"));
        assertEquals("deco_stone", JeiInfo.family("chaotic_stone_brick_stairs"));
        assertEquals("crystal_fence_gate", JeiInfo.family("drake_crystal_fence_gate"));
        assertEquals("crystal_door", JeiInfo.family("chaotic_crystal_door"));
        assertEquals("crystal_trapdoor", JeiInfo.family("drake_crystal_trapdoor")); // #349
        assertEquals("decorative_crystal", JeiInfo.family("decorative_crystal")); // #224: one item for every style and tier
        assertNull(JeiInfo.family("fusion_conductor"));
    }

    /** #380: "@da" finds DA items. JEI's "@" matches text inside the mod name, id and aliases (lower case, no spaces). */
    @Test
    void modAliasLetsAtDaFindDa() throws Exception {
        assertTrue(JeiInfo.MOD_ALIASES.contains("da"));
        for (String a : JeiInfo.MOD_ALIASES) assertEquals(a.toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", ""), a, "JEI lower-cases and drops spaces");
        assertFalse("draconicascension".contains("da"), "without the alias the mod name and id don't match @da");
        Path src = Path.of("src/main/java/dev/restjack/draconicascension/compat/DAJei.java");
        assertTrue(Files.readString(src).contains("registration.addModAliases(DraconicAscension.MODID, JeiInfo.MOD_ALIASES)"),
                "DAJei registers the aliases with JEI");
    }
}
