package dev.restjack.draconicascension.deco;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #361: the Decorative Crystal's style to look mapping and the old-save mapping, as plain numbers: every style draws a
 * real DA block that exists in every tier, has one colour rule and a foot shift; the keys saved before #361 keep their
 * places; old motion values map to the two looks; the still frame is fixed per block.
 */
class DecoCrystalLookTest {
    private static final Path BLOCKSTATES = Path.of("src/main/resources/assets/draconicascension/blockstates");

    @Test
    void everyStyleDrawsARealBlockInEveryTier() {
        for (int s = 0; s < DecoCrystalLook.STYLES.size(); s++)
            for (int t = 0; t < 4; t++) {
                String id = DecoCrystalLook.sourceBlock(s, t);
                assertTrue(Files.exists(BLOCKSTATES.resolve(id + ".json")), DecoCrystalLook.STYLES.get(s) + " in tier " + t + ": " + id);
            }
        assertThrows(IllegalArgumentException.class, () -> DecoCrystalLook.sourceBlock(DecoCrystalLook.STYLES.size(), 0));
    }

    @Test
    void styleToLookTable() {
        String[] expected = {"drake_rift_crystal", "drake_field_crystal", "drake_weave_io", "wyvern_celestial_manipulator", "fusion_conductor",
                "chaos_summoning_crystal", "drake_ward_crystal", "drake_solar_crystal", "crystal_catalyst"};
        for (int s = 0; s < expected.length; s++) assertEquals(expected[s], DecoCrystalLook.sourceBlock(s, 0), DecoCrystalLook.STYLES.get(s));
        assertEquals("chaotic_rift_crystal", DecoCrystalLook.sourceBlock(DecoCrystalLook.RIFT, 3));
        assertEquals("draconic_celestial_manipulator", DecoCrystalLook.sourceBlock(DecoCrystalLook.CELESTIAL, 2));
        // the constants name the list's places
        assertEquals("rift", DecoCrystalLook.STYLES.get(DecoCrystalLook.RIFT));
        assertEquals("field", DecoCrystalLook.STYLES.get(DecoCrystalLook.FIELD));
        assertEquals("weave", DecoCrystalLook.STYLES.get(DecoCrystalLook.WEAVE));
        assertEquals("celestial", DecoCrystalLook.STYLES.get(DecoCrystalLook.CELESTIAL));
        assertEquals("conductor", DecoCrystalLook.STYLES.get(DecoCrystalLook.CONDUCTOR));
        assertEquals("chaos", DecoCrystalLook.STYLES.get(DecoCrystalLook.CHAOS));
        assertEquals("ward", DecoCrystalLook.STYLES.get(DecoCrystalLook.WARD));
        assertEquals("solar", DecoCrystalLook.STYLES.get(DecoCrystalLook.SOLAR));
        assertEquals("catalyst", DecoCrystalLook.STYLES.get(DecoCrystalLook.CATALYST));
    }

    @Test
    void colourRules() {
        int n = DecoCrystalLook.STYLES.size();
        assertEquals(n, DecoCrystalLook.COLOUR.length);
        assertEquals(n, DecoCrystalLook.SHIFT.length);
        assertEquals(n, DecoCrystalLook.HW.length);
        assertEquals(n, DecoCrystalLook.Y0.length);
        assertEquals(n, DecoCrystalLook.Y1.length);
        // blocks with a colour per tier keep theirs
        for (int s : new int[]{DecoCrystalLook.RIFT, DecoCrystalLook.CELESTIAL, DecoCrystalLook.SOLAR})
            assertEquals(DecoCrystalLook.OWN_TIERS, DecoCrystalLook.COLOUR[s], DecoCrystalLook.STYLES.get(s));
        // one-colour blocks take DE's tier colours; #370: the Field Crystal too (one teal, its tier on the slab strip)
        for (int s : new int[]{DecoCrystalLook.FIELD, DecoCrystalLook.WEAVE, DecoCrystalLook.CONDUCTOR, DecoCrystalLook.WARD, DecoCrystalLook.CATALYST})
            assertEquals(DecoCrystalLook.DE_TIERS, DecoCrystalLook.COLOUR[s], DecoCrystalLook.STYLES.get(s));
        assertEquals(DecoCrystalLook.OWN_TEXTURE, DecoCrystalLook.COLOUR[DecoCrystalLook.CHAOS], "Chaos keeps its texture");
        // the real slabs are 5 px, the deco foot 3 px
        for (int s = 0; s < n; s++)
            if (s != DecoCrystalLook.CONDUCTOR && s != DecoCrystalLook.CHAOS)
                assertEquals(DecoCrystalLook.FOOT - 5, DecoCrystalLook.SHIFT[s], 1e-6, DecoCrystalLook.STYLES.get(s));
    }

    /** Old saves: #224's six style keys and the three motion keys keep their values and places; new styles come after. */
    @Test
    void oldSavesKeepTheirKeys() {
        assertEquals(List.of("rift", "field", "weave", "celestial", "conductor", "chaos"), DecoCrystalLook.STYLES.subList(0, 6));
        assertEquals(List.of("still", "spin", "bob"), DecoCrystalLook.MOTIONS);
        assertFalse(DecoCrystalLook.animated(0), "still: the Still look");
        assertTrue(DecoCrystalLook.animated(1), "spin: the Animated look");
        assertTrue(DecoCrystalLook.animated(2), "an old bob: the Animated look");
        assertEquals(0, DecoCrystalLook.look(0));
        assertEquals(1, DecoCrystalLook.look(1));
        assertEquals(1, DecoCrystalLook.look(2));
        assertEquals(2, DecoCrystalLook.LOOKS, "the picker shows Still and Animated");
    }

    @Test
    void stillFrameIsFixedPerBlock() {
        assertEquals(DecoCrystalLook.stillTime(0.37F), DecoCrystalLook.stillTime(0.37F));
        assertNotEquals(DecoCrystalLook.stillTime(0.1F), DecoCrystalLook.stillTime(0.6F), "two blocks, two frames");
        for (float p : new float[]{0F, 0.5F, 0.999F}) {
            float t = DecoCrystalLook.stillTime(p);
            assertTrue(t >= 0 && t < 600, "a frame inside the first 30 s: " + t);
        }
    }

    /** The hitbox holds the crystal: the box is under 16 px wide and inside the block, straight and leaning. */
    @Test
    void boxesFitTheBlock() {
        for (int s = 0; s < DecoCrystalLook.STYLES.size(); s++)
            for (boolean tilted : new boolean[]{false, true}) {
                double[] b = DecoCrystalLook.box(s, tilted);
                for (double v : b) assertTrue(v >= 0 && v <= 16, DecoCrystalLook.STYLES.get(s) + " " + tilted);
                assertTrue(b[0] < b[3] && b[1] < b[4] && b[2] < b[5], DecoCrystalLook.STYLES.get(s));
                assertTrue(b[3] - b[0] < 16, DecoCrystalLook.STYLES.get(s) + ": the crystal, not the block");
            }
    }
}
