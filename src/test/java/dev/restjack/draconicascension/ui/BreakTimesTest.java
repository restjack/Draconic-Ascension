package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #142: the break-time table matches STYLE-GUIDE section 5, every tiered block is in the pickaxe tag, and the block
 * families take their numbers from {@link BreakTimes} instead of a copy of their own. #147: Rift Vaults are
 * blast-proof on every tier, the Core Monitor is untiered, the Fusion Conductor keeps DE's values. The GameTest
 * {@code break_times_*} checks the registered blocks themselves.
 */
class BreakTimesTest {
    private static final Path GUIDE = Path.of("docs/ui/STYLE-GUIDE.md");
    private static final Path PICKAXE = Path.of("src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json");
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    /** The files that register tiered or untiered machine blocks. */
    private static final List<String> USERS = List.of("rift/RiftContent.java", "fieldcrystal/FieldCrystals.java",
            "ward/WardCrystals.java", "solar/SolarCrystals.java", "generator/CompactGenerators.java", "gadget/Gadgets.java",
            "grinder/MobGrinders.java", "celestial/Celestials.java", "pedestal/Pedestals.java", "vault/RiftVaults.java",
            "riftcharge/RiftCharge.java", "sensor/Sensors.java", "catalyst/Catalyst.java", "DAContent.java");

    /** The numbers in a "3 / 5 / 8 / 12" cell of the guide row that starts with {@code family}. */
    private static float[] guideRow(String family, int column) throws IOException {
        for (String line : Files.readAllLines(GUIDE)) {
            if (!line.startsWith("| **" + family + "**")) continue;
            String cell = line.split("\\|")[column].trim();
            Matcher m = Pattern.compile("\\d+(?:\\.\\d+)?").matcher(cell);
            List<Float> out = new ArrayList<>();
            while (m.find() && out.size() < 4) out.add(Float.parseFloat(m.group()));
            float[] f = new float[out.size()];
            for (int i = 0; i < f.length; i++) f[i] = out.get(i);
            return f;
        }
        throw new AssertionError("no row " + family + " in " + GUIDE);
    }

    private static float[] row(BreakTimes.Table t, boolean hardness) {
        float[] f = new float[4];
        for (int tier = 0; tier < 4; tier++) f[tier] = hardness ? t.hardness(tier) : t.resistance(tier);
        return f;
    }

    @Test
    void tablesMatchTheStyleGuide() throws IOException {
        assertArrayEquals(guideRow("Crystals", 3), row(BreakTimes.Table.CRYSTAL, true));
        assertArrayEquals(guideRow("Crystals", 4), row(BreakTimes.Table.CRYSTAL, false));
        assertArrayEquals(guideRow("Machines and storage", 3), row(BreakTimes.Table.MACHINE, true));
        assertArrayEquals(guideRow("Machines and storage", 4), row(BreakTimes.Table.MACHINE, false));
        assertEquals(guideRow("Untiered machines", 3)[0], BreakTimes.untieredHardness());
        assertEquals(guideRow("Untiered machines", 4)[0], BreakTimes.untieredResistance());
        BreakTimes.Family vault = family("rift_vault");
        float[] hardness = guideRow("Rift Vault", 3), resistance = guideRow("Rift Vault", 4);
        for (int tier = 0; tier < 4; tier++) {
            assertEquals(hardness[tier], vault.hardness(tier), "Rift Vault hardness " + tier);
            assertEquals(resistance[tier], vault.resistance(tier), "Rift Vault resistance " + tier);
        }
    }

    private static BreakTimes.Family family(String suffix) {
        return BreakTimes.FAMILIES.stream().filter(f -> f.suffix().equals(suffix)).findFirst().orElseThrow();
    }

    @Test
    void riftVaultsAreTheOneBlastProofException() {
        BreakTimes.Family vault = family("rift_vault");
        assertTrue(vault.blastProof());
        for (int tier = BreakTimes.DRAKE; tier <= BreakTimes.CHAOTIC; tier++) {
            assertEquals(BreakTimes.Table.MACHINE.hardness(tier), vault.hardness(tier), "vault hardness follows the machine table");
            assertEquals(BreakTimes.BLAST_PROOF, vault.resistance(tier), "vault blast-proof on tier " + tier);
        }
        assertEquals(BreakTimes.BLAST_PROOF, BreakTimes.vaultResistance());
        assertEquals(List.of("rift_vault"), BreakTimes.FAMILIES.stream().filter(BreakTimes.Family::blastProof).map(BreakTimes.Family::suffix).toList());
        for (BreakTimes.Family f : BreakTimes.FAMILIES)
            if (!f.blastProof())
                for (int tier = f.first(); tier <= f.last(); tier++) assertEquals(f.table().resistance(tier), f.resistance(tier), f.suffix());
    }

    @Test
    void riftVaultsRegisterBlastProof() throws IOException {
        String text = Files.readString(SRC.resolve("vault/RiftVaults.java"));
        assertTrue(text.contains("BreakTimes.vaultResistance()"), "Rift Vaults take the blast-proof resistance");
    }

    @Test
    void untieredRowAndOwnValuesAreInTheGuide() throws IOException {
        assertEquals(List.of("crystal_catalyst", "rift_terminal", "core_monitor", "quarry_casing", "quarry_crystal"), BreakTimes.UNTIERED); // #107: the Rift Meter is a Monitor
        String guide = Files.readString(GUIDE);
        String untiered = guide.lines().filter(l -> l.startsWith("| **Untiered machines**")).findFirst().orElseThrow();
        for (String name : List.of("Crystal Network Monitor", "Vault Terminal", "Monitor"))
            assertTrue(untiered.contains(name), "untiered row names " + name);
        String own = guide.lines().filter(l -> l.startsWith("| Own values")).findFirst().orElseThrow();
        assertTrue(own.contains("Fusion Conductor"), "Fusion Conductor keeps DE's values");
        String dacontent = Files.readString(SRC.resolve("DAContent.java"));
        assertTrue(dacontent.contains("CoreMonitor(DEContent.HARDENED_MACHINE.get().strength(BreakTimes.untieredHardness(), BreakTimes.untieredResistance())"),
                "Core Monitor uses the untiered row");
    }

    @Test
    void creativeBreaksLikeChaoticAndOddTiersFail() {
        for (BreakTimes.Table t : BreakTimes.Table.values()) {
            assertEquals(t.hardness(BreakTimes.CHAOTIC), t.hardness(BreakTimes.CREATIVE));
            assertEquals(t.resistance(BreakTimes.CHAOTIC), t.resistance(BreakTimes.CREATIVE));
            assertThrows(IllegalArgumentException.class, () -> t.hardness(-1));
            assertThrows(IllegalArgumentException.class, () -> t.resistance(5));
        }
        assertEquals(1200F, BreakTimes.Table.MACHINE.resistance(BreakTimes.CHAOTIC), "Chaotic machines are blast-proof");
    }

    @Test
    void higherTiersNeverBreakFaster() {
        for (BreakTimes.Table t : BreakTimes.Table.values())
            for (int tier = 1; tier < 4; tier++) {
                assertTrue(t.hardness(tier) > t.hardness(tier - 1), t + " hardness " + tier);
                assertTrue(t.resistance(tier) > t.resistance(tier - 1), t + " resistance " + tier);
            }
    }

    @Test
    void familyIdsUseTheTierNames() {
        assertEquals(List.of("drake_sensor", "wyvern_sensor", "draconic_sensor", "chaotic_sensor"),
                BreakTimes.FAMILIES.stream().filter(f -> f.suffix().equals("sensor")).findFirst().orElseThrow().ids());
        assertEquals(List.of("wyvern_mob_grinder", "draconic_mob_grinder", "chaotic_mob_grinder", "creative_mob_grinder"), family("mob_grinder").ids()); // #181
    }

    @Test
    void everyTieredBlockAndUntieredMachineIsPickaxeMined() throws IOException {
        String tag = Files.readString(PICKAXE);
        List<String> ids = new ArrayList<>(BreakTimes.CREATIVE_CRYSTALS);
        ids.addAll(BreakTimes.UNTIERED);
        for (BreakTimes.Family f : BreakTimes.FAMILIES) ids.addAll(f.ids());
        List<String> missing = ids.stream().filter(id -> !tag.contains("\"draconicascension:" + id + "\"")).toList();
        assertEquals(List.of(), missing);
    }

    @Test
    void familiesTakeTheirNumbersFromTheTable() throws IOException {
        List<String> bad = new ArrayList<>();
        for (String file : USERS) {
            String text = Files.readString(SRC.resolve(file));
            if (!text.contains("BreakTimes.")) bad.add(file + ": does not use BreakTimes");
            if (text.contains("float[][] strength")) bad.add(file + ": own strength table");
            Matcher m = Pattern.compile("\\.strength\\(\\s*\\d").matcher(text);
            if (m.find()) bad.add(file + ": number in .strength(...)");
        }
        assertEquals(List.of(), bad);
    }
}
