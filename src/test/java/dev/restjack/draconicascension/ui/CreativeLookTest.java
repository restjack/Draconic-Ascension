package dev.restjack.draconicascension.ui;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.lance.LanceMath;
import dev.restjack.draconicascension.laserdrill.LaserDrillLook;
import dev.restjack.draconicascension.riftcharge.ChargeLogic;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * #503: one Creative colour, the Creative Rift Crystal's pink ({@link CreativeLook#RGB}), for every Creative block's
 * glow, beam, ring, outline and particles. Every Creative id is either drawn with the Creative look or listed here with
 * why it has no tier colour; a new Creative id fails until it is sorted. Renderers need Minecraft's render classes,
 * which unit tests don't load, so their wiring is checked in the source.
 */
class CreativeLookTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path ASSETS = Path.of("src/main/resources/assets/draconicascension");

    /** Creative id: the source files that pick the Creative look or colour for it. */
    private static final Map<String, String[]> DRAWN = Map.ofEntries(
            Map.entry("creative_rift_crystal", new String[]{"rift/client/RiftModel.java"}),
            Map.entry("creative_rift_charger", new String[]{"riftcharge/ChargeLogic.java"}),
            Map.entry("creative_field_crystal", new String[]{"fieldcrystal/client/FieldCrystalRenderer.java", "fieldcrystal/client/FieldCrystalModel.java"}),
            Map.entry("creative_compact_energy_core", new String[]{"gadget/client/CoreRenderer.java"}),
            Map.entry("creative_solar_crystal", new String[]{"solar/client/SolarRenderer.java", "solar/client/SolarModel.java"}),
            Map.entry("creative_dislocator_pedestal", new String[]{"pedestal/client/PedestalRenderer.java", "pedestal/PedestalTile.java",
                    "pedestal/client/PortalPaneRenderer.java"}),
            Map.entry("creative_celestial_manipulator", new String[]{"celestial/client/CelestialRenderer.java", "celestial/client/PendantGeo.java"}),
            Map.entry("creative_rift_vault", new String[]{"vault/VaultEffects.java"}),
            Map.entry("creative_mob_grinder", new String[]{"grinder/client/GrinderRenderer.java"}),
            Map.entry("creative_elevator_crystal", new String[]{"elevator/ElevatorBlock.java"}),
            Map.entry("creative_launch_pad", new String[]{"launchpad/LaunchPadBlock.java"}),
            Map.entry("creative_laser_drill", new String[]{"laserdrill/LaserDrillLook.java"}),
            Map.entry("creative_chaos_lance", new String[]{"lance/LanceMath.java"}),
            Map.entry("creative_chrono_crystal", new String[]{"chrono/client/ChronoRenderer.java", "chrono/client/ChronoModel.java"}));

    /** Creative ids with no tier-coloured glow, beam, outline or particles, and why. */
    private static final Map<String, String> NO_TIER_COLOUR = Map.of(
            "creative_ward_crystal", "every Ward is the Ward rose, already the Creative pink",
            "creative_rift_void_crystal", "every Void crystal keeps the Void's violet",
            "creative_compact_generator", "no world glow by tier",
            "creative_quarry_controller", "#511: the Creative pink is in its textures (tools/make_quarry.py); no world glow by tier",
            "creative_soul_spawner", "no world glow by tier",
            "creative_weave_io", "dye colours only",
            "creative_weave_relay", "dye colours only");

    @Test
    void theCreativeColourIsTheCreativeRiftCrystalsPink() {
        assertEquals(0xFF6FB0, CreativeLook.RGB);
        assertEquals(4, CreativeLook.LOOK, "a fifth look after Drake .. Chaotic");
        assertNotEquals(CreativeTier.TIER, CreativeLook.LOOK, "the look is its own; the numbers stay Chaotic");
    }

    @Test
    void beamsUseTheOneCreativeColour() {
        assertEquals(CreativeLook.RGB, LaserDrillLook.CREATIVE_RGB, "Creative Laser Drill beam, sparks and crystal");
        assertEquals(CreativeLook.RGB, LanceMath.CREATIVE_RGB, "Creative Chaos Lance beam and sparks");
        assertEquals(CreativeLook.LOOK, LanceMath.CREATIVE);
        assertEquals(CreativeLook.RGB, LanceMath.beamRgb(LanceMath.CREATIVE));
    }

    @Test
    void everyCreativeIdMapsToTheCreativeLook() throws IOException {
        TreeSet<String> ids = creativeIds();
        assertTrue(ids.size() >= 19, "found the Creative ids: " + ids);
        for (String id : ids) {
            assertTrue(CreativeLook.is(id), id);
            for (int tier = 0; tier <= CreativeTier.TIER; tier++)
                assertEquals(CreativeLook.LOOK, CreativeLook.look(CreativeLook.is(id), tier), id + " never falls back to a tier's look");
            assertTrue(DRAWN.containsKey(id) ^ NO_TIER_COLOUR.containsKey(id), id + ": sort it into DRAWN or NO_TIER_COLOUR (#503)");
        }
        assertEquals(CreativeLook.LOOK, ChargeLogic.look("creative_rift_charger"), "the Rift Charger by id");
        assertEquals(CreativeLook.RGB, CreativeLook.rgb(true, 0xE21C3A));
        assertEquals(0xE21C3A, CreativeLook.rgb(false, 0xE21C3A));
        assertFalse(CreativeLook.is("chaotic_field_crystal"));
        assertEquals(ChargeLogic.CHAOTIC, CreativeLook.look(false, ChargeLogic.CHAOTIC));
    }

    @Test
    void eachDrawnCreativeBlockPicksTheSharedLook() throws IOException {
        for (Map.Entry<String, String[]> e : DRAWN.entrySet())
            for (String f : e.getValue())
                assertTrue(Files.readString(SRC.resolve(f)).contains("CreativeLook."), e.getKey() + ": " + f + " uses CreativeLook");
    }

    @Test
    void noOtherCreativeColourIsLeft() throws IOException {
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList())
                assertFalse(Files.readString(f).contains("0xF4F7FF"), f + " still has the old Creative white");
        }
    }

    @Test
    void creativeItemModelsAskForTheCreativeLook() throws IOException {
        for (String id : new String[]{"creative_field_crystal", "creative_solar_crystal", "creative_celestial_manipulator", "creative_rift_crystal"}) {
            String json = Files.readString(ASSETS.resolve("items/" + id + ".json"));
            assertTrue(json.contains("\"tier\": " + CreativeLook.LOOK), id + " item draws the Creative look");
        }
        assertTrue(Files.readString(ASSETS.resolve("items/creative_laser_drill.json")).contains("\"creative\": true"));
    }

    private static TreeSet<String> creativeIds() throws IOException {
        TreeSet<String> ids = new TreeSet<>();
        for (String dir : new String[]{"blockstates", "items"})
            try (Stream<Path> files = Files.list(ASSETS.resolve(dir))) {
                files.map(p -> p.getFileName().toString()).filter(n -> n.startsWith(CreativeTier.PREFIX) && n.endsWith(".json"))
                        .forEach(n -> ids.add(n.substring(0, n.length() - 5)));
            }
        return ids;
    }
}
