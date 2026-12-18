package dev.restjack.draconicascension.chrono;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.chrono.ChronoGameTests.*;

/**
 * #590: what a Chrono Crystal leaves alone. Growth speeds up only the plants of {@code chrono_growth} (a crop and budding
 * amethyst, not grass, leaves or farmland); storage and energy crystals ({@code chrono_no_gain}) and the blocked tag
 * are never sped up; a furnace is. Blocks it leaves alone show as greyed rows with the reason, and cost nothing.
 */
public final class ChronoListGameTests {
    private ChronoListGameTests() {}

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> list = new ArrayList<>();
        list.add(new DAGameTests.Test("chrono_growth_allowlist", DAGameTests.AIR_9x5x9, 100, ChronoListGameTests::growthAllowlist));
        list.add(new DAGameTests.Test("chrono_never_list", DAGameTests.AIR_9x5x9, 100, ChronoListGameTests::neverList));
        return list;
    }

    /** The list row of block {@code id}, or null. */
    static CompoundTag row(ChronoTile c, String id) {
        CompoundTag rows = c.rows.get();
        if (rows == null) return null;
        for (Tag t : rows.getListOrEmpty("l")) if (t instanceof CompoundTag r && r.getStringOr("b", "").equals(id)) return r;
        return null;
    }

    /** A Chaotic crystal on Both: a crop, budding amethyst and a furnace are sped up; grass, leaves and the farmland are greyed rows. */
    static void growthAllowlist(GameTestHelper h) {
        ChronoTile c = crystal(h, new BlockPos(4, 1, 4), 3, tuning());
        c.mode.set((byte) ChronoLogic.MODE_BOTH);
        c.testViewed = true;
        h.setBlock(new BlockPos(3, 1, 4), Blocks.GRASS_BLOCK);
        h.setBlock(new BlockPos(5, 1, 3), Blocks.OAK_LEAVES);
        h.setBlock(new BlockPos(4, 1, 5), Blocks.FARMLAND);
        h.setBlock(new BlockPos(4, 2, 5), Blocks.WHEAT);
        h.setBlock(new BlockPos(4, 1, 3), Blocks.BUDDING_AMETHYST);
        furnace(h, new BlockPos(5, 1, 4));
        h.assertTrue(h.getBlockState(new BlockPos(5, 1, 3)).isRandomlyTicking(), "the leaves take random ticks");
        c.scanForTest();
        h.assertValueEqual(c.growthForTest(), 2, "the crop and the budding amethyst are sped up");
        h.assertValueEqual(c.machinesForTest(), 1, "the furnace is sped up");
        h.assertValueEqual(c.costForTest(), ChronoLogic.cost(BASE, 16, 3), "it pays for those three only");
        for (String id : List.of("minecraft:grass_block", "minecraft:oak_leaves", "minecraft:farmland")) {
            CompoundTag r = row(c, id);
            h.assertTrue(r != null, id + " has a row");
            h.assertValueEqual((int) r.getByteOr("x", (byte) 0), ChronoLogic.NOT_GROWTH, id + " is greyed: not a growing plant");
            h.assertValueEqual(r.getIntOr("r", -1), 0, id + " is not sped up");
        }
        CompoundTag wheat = row(c, "minecraft:wheat");
        h.assertTrue(wheat != null && !wheat.contains("x") && wheat.getIntOr("r", 0) == 1, "the wheat row is sped up");
        h.succeed();
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.parse(id));
    }

    /** Storage and DE crystals gain nothing, a spawner and a ward are unsafe, the server's list wins; a furnace runs. */
    static void neverList(GameTestHelper h) {
        ChronoTile c = crystal(h, new BlockPos(4, 1, 4), 1, tuning().withBlocked(List.of("minecraft:blast_furnace")));
        c.testViewed = true;
        furnace(h, new BlockPos(5, 1, 4));
        h.setBlock(new BlockPos(3, 1, 4), Blocks.BLAST_FURNACE);
        h.setBlock(new BlockPos(4, 1, 5), Blocks.CHEST);
        c.scanForTest();
        h.assertValueEqual(c.machinesForTest(), 1, "only the furnace is sped up");
        CompoundTag bf = row(c, "minecraft:blast_furnace");
        h.assertTrue(bf != null, "the listed blast furnace has a greyed row");
        h.assertValueEqual((int) bf.getByteOr("x", (byte) 0), ChronoLogic.NOT_SERVER, "blocked by the server");
        h.assertValueEqual(c.notReason(Blocks.CHEST.defaultBlockState()), ChronoLogic.NOT_NO_GAIN, "a chest is storage");
        h.assertValueEqual(c.notReason(Blocks.BARREL.defaultBlockState()), ChronoLogic.NOT_NO_GAIN, "a barrel is storage");
        h.assertValueEqual(c.notReason(block("draconicevolution:basic_io_crystal").defaultBlockState()), ChronoLogic.NOT_NO_GAIN, "a DE I/O crystal");
        h.assertValueEqual(c.notReason(block("draconicevolution:energy_pylon").defaultBlockState()), ChronoLogic.NOT_NO_GAIN, "a pylon");
        h.assertValueEqual(c.notReason(block("draconicascension:drake_rift_vault").defaultBlockState()), ChronoLogic.NOT_NO_GAIN, "a Rift Vault");
        h.assertValueEqual(c.notReason(block("draconicascension:creative_rift_vault").defaultBlockState()), ChronoLogic.NOT_NO_GAIN, "the Creative Vault");
        h.assertValueEqual(c.notReason(block("draconicascension:drake_weave_relay").defaultBlockState()), ChronoLogic.NOT_NO_GAIN, "a Weave block");
        h.assertValueEqual(c.notReason(Blocks.SPAWNER.defaultBlockState()), ChronoLogic.NOT_UNSAFE, "a spawner");
        h.assertValueEqual(c.notReason(block("draconicascension:drake_ward_crystal").defaultBlockState()), ChronoLogic.NOT_UNSAFE, "a Ward Crystal");
        h.assertValueEqual(c.notReason(block("draconicevolution:crafting_core").defaultBlockState()), ChronoLogic.NOT_UNSAFE, "the fusion core");
        h.assertValueEqual(c.notReason(block("draconicascension:wyvern_chrono_crystal").defaultBlockState()), ChronoLogic.NOT_CRYSTAL, "a Chrono Crystal");
        h.assertValueEqual(c.notReason(Blocks.FURNACE.defaultBlockState()), ChronoLogic.NOT_NONE, "a furnace may be sped up");
        h.assertValueEqual(c.notReason(Blocks.HOPPER.defaultBlockState()), ChronoLogic.NOT_NONE, "a hopper may be sped up");
        h.assertValueEqual(c.notReason(block("draconicascension:chaotic_quarry_controller").defaultBlockState()), ChronoLogic.NOT_NONE, "the Crystal Quarry may be sped up");
        h.succeed();
    }
}
