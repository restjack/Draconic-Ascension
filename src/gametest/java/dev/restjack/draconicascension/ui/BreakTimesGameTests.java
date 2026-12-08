package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Break times (#142): every tiered DA block, as registered, has the hardness and blast resistance of its row in
 * {@link BreakTimes}, needs the right tool to drop and is in the {@code mineable/pickaxe} tag. Rift Vaults are
 * blast-proof on every tier (#147). Untiered machines (Core Monitor too, #147) use the machine table's Wyvern row and
 * need a pickaxe to drop. The Fusion Conductor keeps DE's hardened-machine values (#147).
 */
public final class BreakTimesGameTests {
    private BreakTimesGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("break_times_tiered_blocks", DAGameTests.AIR_5x4x5, 20, BreakTimesGameTests::tiered),
                new DAGameTests.Test("break_times_untiered_machines", DAGameTests.AIR_5x4x5, 20, BreakTimesGameTests::untiered),
                new DAGameTests.Test("break_times_exceptions", DAGameTests.AIR_5x4x5, 20, BreakTimesGameTests::exceptions));
    }

    private static Block block(GameTestHelper helper, String id) {
        Identifier key = Identifier.fromNamespaceAndPath(MODID, id);
        helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(key), "block not registered: " + id);
        return BuiltInRegistries.BLOCK.getValue(key);
    }

    private static void check(GameTestHelper helper, List<String> bad, String id, float hardness, float resistance, boolean needsTool) {
        Block b = block(helper, id);
        if (b.defaultDestroyTime() != hardness) bad.add(id + " hardness " + b.defaultDestroyTime() + " (want " + hardness + ")");
        if (b.getExplosionResistance() != resistance) bad.add(id + " resistance " + b.getExplosionResistance() + " (want " + resistance + ")");
        if (needsTool && !b.defaultBlockState().requiresCorrectToolForDrops()) bad.add(id + " drops without a pickaxe");
        if (!b.defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE)) bad.add(id + " not in mineable/pickaxe");
    }

    static void tiered(GameTestHelper helper) {
        List<String> bad = new ArrayList<>();
        int count = 0;
        for (BreakTimes.Family f : BreakTimes.FAMILIES) {
            List<String> ids = f.ids();
            for (int i = 0; i < ids.size(); i++, count++) {
                int tier = f.first() + i;
                check(helper, bad, ids.get(i), f.hardness(tier), f.resistance(tier), true);
            }
        }
        for (String id : BreakTimes.CREATIVE_CRYSTALS) {
            count++;
            check(helper, bad, id, BreakTimes.Table.CRYSTAL.hardness(BreakTimes.CREATIVE), BreakTimes.Table.CRYSTAL.resistance(BreakTimes.CREATIVE), true);
        }
        helper.assertTrue(bad.isEmpty(), count + " tiered blocks, wrong: " + bad);
        helper.succeed();
    }

    static void untiered(GameTestHelper helper) {
        List<String> bad = new ArrayList<>();
        for (String id : BreakTimes.UNTIERED) check(helper, bad, id, BreakTimes.untieredHardness(), BreakTimes.untieredResistance(), true);
        helper.assertTrue(bad.isEmpty(), "untiered machines, wrong: " + bad);
        helper.succeed();
    }

    /** #147: the Fusion Conductor keeps DE's hardened-machine values (20 / 600) and needs a pickaxe; Rift Vaults are blast-proof. */
    static void exceptions(GameTestHelper helper) {
        List<String> bad = new ArrayList<>();
        check(helper, bad, "fusion_conductor", 20F, 600F, true);
        for (String id : List.of("drake_rift_vault", "wyvern_rift_vault", "draconic_rift_vault", "chaotic_rift_vault"))
            if (block(helper, id).getExplosionResistance() != BreakTimes.BLAST_PROOF) bad.add(id + " not blast-proof");
        helper.assertTrue(bad.isEmpty(), "own values / vaults, wrong: " + bad);
        helper.succeed();
    }
}
