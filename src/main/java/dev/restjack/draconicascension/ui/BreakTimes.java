package dev.restjack.draconicascension.ui;

import java.util.List;

/**
 * Tier break-time table (#142): hardness and blast resistance per tier from two tables (crystals; machines and
 * storage), STYLE-GUIDE section 5. Plain Java (no client classes): block registration uses it on the server.
 * <p>
 * Tier index: 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic, 4 Creative (creative breaks like Chaotic). A family that
 * starts at Wyvern still passes the real tier (Wyvern = 1), never its own list index.
 * <p>
 * Untiered machines (Crystal Network Monitor, Vault Terminal, Monitor; the old Rift Meter block too, #107) use the machine table's
 * Wyvern row and need a pickaxe to drop (#147).
 * <p>
 * One exception (#147): Rift Vaults are blast-proof on every tier. Their hardness follows the machine table, their
 * blast resistance is always {@link #BLAST_PROOF}. See {@link Family#blastProof()}.
 * <p>
 * Chaos Crux, Chaos Summoning Crystal, Fusion Conductor (DE's hardened-machine values, it sits among DE's injectors)
 * and decorative blocks keep their own values and are not in here.
 */
public final class BreakTimes {
    private BreakTimes() {}

    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3, CREATIVE = 4;
    /** Tier names as used at the start of block ids, by tier index. */
    public static final List<String> TIER_NAMES = List.of("drake", "wyvern", "draconic", "chaotic", "creative");
    /** Blast resistance of a blast-proof block: the machine table's Chaotic row. */
    public static final float BLAST_PROOF = 1200F;

    /** The two tables. Values by tier, Drake to Chaotic. */
    public enum Table {
        /** Rift, Field, Ward and Solar Crystals (same as DE's crystals). */
        CRYSTAL(new float[]{3F, 5F, 8F, 12F}, new float[]{8F, 16F, 32F, 64F}),
        /** Machines and storage. Chaotic is blast-proof (1200). */
        MACHINE(new float[]{5F, 8F, 12F, 20F}, new float[]{16F, 32F, 64F, BLAST_PROOF});

        private final float[] hardness, resistance;

        Table(float[] hardness, float[] resistance) {
            this.hardness = hardness;
            this.resistance = resistance;
        }

        /** Hardness (break time) for a tier; Creative uses the Chaotic row. */
        public float hardness(int tier) {
            return hardness[row(tier)];
        }

        /** Blast resistance for a tier; Creative uses the Chaotic row. */
        public float resistance(int tier) {
            return resistance[row(tier)];
        }

        private static int row(int tier) {
            if (tier < DRAKE || tier > CREATIVE) throw new IllegalArgumentException("no such tier: " + tier);
            return Math.min(tier, CHAOTIC);
        }
    }

    /** Hardness of an untiered machine: the machine table's Wyvern row. */
    public static float untieredHardness() {
        return Table.MACHINE.hardness(WYVERN);
    }

    /** Blast resistance of an untiered machine: the machine table's Wyvern row. */
    public static float untieredResistance() {
        return Table.MACHINE.resistance(WYVERN);
    }

    /** Blast resistance of a Rift Vault on any tier (#147): blast-proof, so stored items are never blown up. */
    public static float vaultResistance() {
        return BLAST_PROOF;
    }

    /**
     * A tiered block family: its block ids are {@code <tier>_<suffix>}, from tier {@code first} to {@code last}.
     * {@code blastProof} (#147, Rift Vaults only): hardness from the table, blast resistance {@link #BLAST_PROOF} on
     * every tier.
     */
    public record Family(String suffix, Table table, int first, int last, boolean blastProof) {
        public Family(String suffix, Table table, int first, int last) {
            this(suffix, table, first, last, false);
        }

        /** Hardness of this family's block at a tier. */
        public float hardness(int tier) {
            return table.hardness(tier);
        }

        /** Blast resistance of this family's block at a tier ({@link #BLAST_PROOF} for a blast-proof family). */
        public float resistance(int tier) {
            float r = table.resistance(tier);
            return blastProof ? BLAST_PROOF : r;
        }

        /** Every block id of this family (no namespace). */
        public List<String> ids() {
            return TIER_NAMES.subList(first, last + 1).stream().map(t -> t + "_" + suffix).toList();
        }
    }

    /** Every tiered DA block family, with the table it breaks by. Tests check each block against this. */
    public static final List<Family> FAMILIES = List.of(
            new Family("rift_crystal", Table.CRYSTAL, DRAKE, CREATIVE),
            new Family("field_crystal", Table.CRYSTAL, DRAKE, CREATIVE),
            new Family("ward_crystal", Table.CRYSTAL, DRAKE, CREATIVE),
            new Family("solar_crystal", Table.CRYSTAL, DRAKE, CREATIVE),
            new Family("compact_generator", Table.MACHINE, DRAKE, CREATIVE),
            new Family("compact_energy_core", Table.MACHINE, DRAKE, CREATIVE),
            new Family("rift_magnet", Table.MACHINE, DRAKE, CHAOTIC),
            new Family("mob_grinder", Table.MACHINE, WYVERN, CREATIVE),
            new Family("soul_spawner", Table.MACHINE, WYVERN, CREATIVE),
            new Family("celestial_manipulator", Table.MACHINE, WYVERN, CREATIVE),
            new Family("dislocator_pedestal", Table.MACHINE, DRAKE, CREATIVE),
            new Family("rift_vault", Table.MACHINE, DRAKE, CREATIVE, true),
            new Family("rift_charger", Table.MACHINE, DRAKE, CREATIVE),
            new Family("sensor", Table.MACHINE, DRAKE, CHAOTIC),
            new Family("launch_pad", Table.MACHINE, DRAKE, CREATIVE),
            new Family("elevator_crystal", Table.MACHINE, DRAKE, CREATIVE),
            new Family("repair_station", Table.MACHINE, DRAKE, CHAOTIC), // #602: Drake
            new Family("disenchanter", Table.MACHINE, DRAKE, CHAOTIC), // #499; #602: Drake
            new Family("quarry_controller", Table.MACHINE, DRAKE, CREATIVE), // #511
            new Family("chrono_crystal", Table.CRYSTAL, DRAKE, CREATIVE)); // #512

    /** Creative blocks outside the families: break like the Chaotic crystal row. */
    public static final List<String> CREATIVE_CRYSTALS = List.of(); // none left: the Creative Rift Void Crystal is the Creative Rift Crystal's Void mode (#128)

    /**
     * Untiered machines (ids stay; shown names Crystal Network Monitor, Vault Terminal, Monitor). Wyvern machine row,
     * need a pickaxe to drop. The hidden old Rift Meter block (#107) keeps the same values.
     */
    public static final List<String> UNTIERED = List.of("crystal_catalyst", "rift_terminal", "core_monitor",
            "quarry_casing", "quarry_crystal"); // #511
}
