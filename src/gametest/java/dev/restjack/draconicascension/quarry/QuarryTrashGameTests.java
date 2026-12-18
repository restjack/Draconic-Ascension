package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.laserdrill.LaserFilter;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.countIn;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #580: the Filter module's Trash switch ({@link QuarryTrash}). Trash on: the junk is destroyed and counted, an ore is
 * kept; a Filter box that names an item still decides; with Restore on, the cobblestone (stone Restore needs) is kept
 * and the gravel goes. Off on a new quarry.
 */
public final class QuarryTrashGameTests {
    private QuarryTrashGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_trash_junk", box, 200, QuarryTrashGameTests::junk),
                new DAGameTests.Test("quarry_trash_keeps_for_restore", box, 200, QuarryTrashGameTests::keepsForRestore));
    }

    private static BlockPos lay(GameTestHelper h, Site s) {
        h.setBlock(s.inF(0, 1, 0), Blocks.COBBLESTONE);
        h.setBlock(s.inF(1, 1, 0), Blocks.COBBLESTONE);
        h.setBlock(s.inF(2, 1, 0), Blocks.GRAVEL);
        h.setBlock(s.inF(3, 1, 0), Blocks.GRAVEL);
        h.setBlock(s.inF(4, 1, 0), Blocks.IRON_ORE);
        h.setBlock(s.inF(5, 1, 0), Blocks.ANDESITE);
        return s.controller().offset(0, 0, 2);
    }

    /** Trash on: cobblestone and gravel destroyed (4 trashed), the raw iron kept; a Chest box keeps the andesite. */
    static void junk(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        BlockPos chest = lay(h, s);
        QuarryTile t = QuarryModuleGameTests.ready(h, s, QuarryMath.DRAKE, chest);
        h.assertFalse(t.trashOn(), "Trash is off on a new quarry");
        QuarryModuleGameTests.put(h, t, "item_drake_laser_filter");
        ok(h, t.useFilter(null, new LaserFilter.Filter(true, LaserFilter.CHEST, List.of(new LaserFilter.Rule(0, "minecraft:andesite", "", LaserFilter.CHEST)))),
                "a box keeps andesite");
        ok(h, t.setTrash(null, true), "Trash on");
        h.assertTrue(t.trashOn(), "Trash on");
        QuarryModuleGameTests.runToEnd(h, t, () -> {
            h.assertValueEqual(countIn(h, chest, Items.COBBLESTONE), 0, "cobblestone trashed");
            h.assertValueEqual(countIn(h, chest, Items.GRAVEL), 0, "gravel trashed");
            h.assertValueEqual(countIn(h, chest, Items.RAW_IRON), 1, "the ore kept");
            h.assertValueEqual(countIn(h, chest, Items.ANDESITE), 1, "the Chest box wins over Trash");
            h.assertValueEqual(t.trashed.get(), 4L, "four trashed");
            h.assertValueEqual(t.done.get().getLongOr("trashed", 0L), 4L, "the summary keeps the count");
            h.assertTrue(t.trashOn(), "Trash stays on");
        });
    }

    /** With the Restore module on, Trash keeps the cobblestone (stone for Restore) and still destroys the gravel. */
    static void keepsForRestore(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        BlockPos chest = lay(h, s);
        QuarryTile t = QuarryModuleGameTests.ready(h, s, QuarryMath.WYVERN, chest);
        QuarryModuleGameTests.put(h, t, "item_drake_laser_filter");
        QuarryModuleGameTests.put(h, t, "item_wyvern_laser_restore");
        ok(h, t.setTrash(null, true), "Trash on");
        QuarryModuleGameTests.runToEnd(h, t, () -> {
            h.assertValueEqual(countIn(h, chest, Items.COBBLESTONE), 2, "cobblestone kept for Restore");
            h.assertValueEqual(countIn(h, chest, Items.GRAVEL), 0, "gravel trashed");
            h.assertValueEqual(countIn(h, chest, Items.ANDESITE), 0, "andesite trashed");
            h.assertValueEqual(t.trashed.get(), 3L, "three trashed");
        });
    }
}
