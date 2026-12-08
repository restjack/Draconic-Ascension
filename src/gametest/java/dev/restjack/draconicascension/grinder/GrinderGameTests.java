package dev.restjack.draconicascension.grinder;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.ui.BoxPicker;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Mob Grinder save checks (1.9.0) and the #126 pass: zone box, drop sides, power sources. */
public final class GrinderGameTests {
    private GrinderGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("grinder_keeps_op_in_world_save", DAGameTests.AIR_5x4x5, 40, GrinderGameTests::keepsOp),
                new DAGameTests.Test("grinder_old_zone_size_becomes_box", DAGameTests.AIR_5x4x5, 40, GrinderGameTests::oldZone),
                new DAGameTests.Test("grinder_drop_sides", DAGameTests.AIR_5x4x5, 100, GrinderGameTests::dropSides),
                new DAGameTests.Test("grinder_power_sources_saved", DAGameTests.AIR_5x4x5, 20, GrinderGameTests::powerSources));
    }

    /** A placed grinder's OP goes into its world save and comes back (before 1.9.0 it was lost on reload). */
    static void keepsOp(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(3, 1, 3);
        helper.setBlock(a, MobGrinders.BLOCK_LIST.getFirst().get());
        helper.setBlock(b, MobGrinders.BLOCK_LIST.getFirst().get());
        MobGrinderTile from = helper.getBlockEntity(a, MobGrinderTile.class), to = helper.getBlockEntity(b, MobGrinderTile.class);
        from.opStorage.modifyEnergyStored(123_456);
        CompoundTag tag = new CompoundTag();
        from.writeExtraNBT(tag);
        to.readExtraNBT(tag);
        helper.assertValueEqual(to.opStorage.getOPStored(), 123_456L, "OP after save and load");
        helper.succeed();
    }

    /**
     * #126: a grinder saved before the box (only a zone size, no "box_set") and an old item (settings with "size", no
     * "rad", no "sides") both get the same cube as before, in front of the face, with every drop side on.
     */
    static void oldZone(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(3, 1, 3);
        helper.setBlock(a, MobGrinders.BLOCK_LIST.getFirst().get());
        helper.setBlock(b, MobGrinders.BLOCK_LIST.getFirst().get());
        MobGrinderTile placed = helper.getBlockEntity(a, MobGrinderTile.class), fromItem = helper.getBlockEntity(b, MobGrinderTile.class);
        placed.size.set((byte) 3);
        placed.boxSet.set(false); // as loaded from a save without the box keys
        CompoundTag old = new CompoundTag();
        old.putByte("size", (byte) 2);
        old.putInt("xp", 5);
        ItemStack stack = new ItemStack(MobGrinders.BLOCK_LIST.getFirst().get());
        stack.set(MobGrinders.GRINDER_DATA.get(), CustomData.of(old));
        fromItem.applyComponentsFromItemStack(stack);
        helper.succeedWhen(() -> {
            helper.assertTrue(placed.boxSet.get() && fromItem.boxSet.get(), "box made from the old size");
            check(helper, placed, 3);
            check(helper, fromItem, 2);
            helper.assertTrue(fromItem.dropSides.get() == GrinderLogic.ALL_SIDES, "old item: all drop sides on");
        });
    }

    private static void check(GameTestHelper helper, MobGrinderTile t, int size) {
        BlockPos p = t.getBlockPos();
        Direction f = t.facing();
        // #161: the box an old size gives (GrinderLogicTest shows it is DE's old cube), placed at the grinder
        int[] z = GrinderLogic.newBox(size, BoxPicker.Face.of(f.getStepX(), f.getStepY(), f.getStepZ()));
        AABB want = new AABB(p.getX() + z[0], p.getY() + z[1], p.getZ() + z[2], p.getX() + z[3] + 1, p.getY() + z[4] + 1, p.getZ() + z[5] + 1);
        helper.assertTrue(Arrays.equals(t.radius(), GrinderLogic.radiusFromSize(size)) && Arrays.equals(t.offset(), new int[3]),
                "box of size " + size + ": " + Arrays.toString(t.radius()) + " " + Arrays.toString(t.offset()));
        helper.assertTrue(t.zone().equals(want), "zone " + t.zone() + " is the old " + want);
    }

    /** #126: drops go only into touching inventories on sides that are on (east off: the west chest gets them). */
    static void dropSides(GameTestHelper helper) {
        BlockPos g = new BlockPos(2, 1, 2), east = g.east(), west = g.west();
        helper.setBlock(g, MobGrinders.BLOCK_LIST.getFirst().get());
        helper.setBlock(east, Blocks.CHEST);
        helper.setBlock(west, Blocks.CHEST);
        MobGrinderTile t = helper.getBlockEntity(g, MobGrinderTile.class);
        helper.assertTrue(t.dropSides.get() == GrinderLogic.ALL_SIDES, "a new grinder has every side on");
        t.dropSides.set((byte) GrinderLogic.toggleSide(GrinderLogic.ALL_SIDES, Direction.EAST.ordinal()));
        BlockPos front = helper.absolutePos(g.relative(t.facing()));
        ItemEntity drop = new ItemEntity(helper.getLevel(), front.getX() + 0.5, front.getY() + 0.2, front.getZ() + 0.5, new ItemStack(Items.BONE, 3));
        drop.setNoGravity(true);
        drop.setDeltaMovement(0, 0, 0);
        helper.getLevel().addFreshEntity(drop);
        ChestBlockEntity e = helper.getBlockEntity(east, ChestBlockEntity.class), w = helper.getBlockEntity(west, ChestBlockEntity.class);
        helper.succeedWhen(() -> {
            helper.assertTrue(w.getItem(0).is(Items.BONE) && w.getItem(0).getCount() == 3, "the west chest got the bones");
            helper.assertTrue(e.isEmpty(), "the east side is off: its chest stays empty");
        });
    }

    /** #126: the Rift channel and the Crystal Binder links are saved with the block; a linked crystal fills the buffer. */
    static void powerSources(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(3, 1, 3);
        helper.setBlock(a, MobGrinders.BLOCK_LIST.getFirst().get());
        helper.setBlock(b, MobGrinders.BLOCK_LIST.getFirst().get());
        MobGrinderTile from = helper.getBlockEntity(a, MobGrinderTile.class), to = helper.getBlockEntity(b, MobGrinderTile.class);
        UUID chan = UUID.randomUUID();
        CompoundTag in = new CompoundTag(), mg = new CompoundTag();
        mg.putString("chan", chan.toString());
        in.put("mg", mg);
        in.putLongArray("da_links", new long[]{helper.absolutePos(new BlockPos(0, 1, 4)).asLong()});
        from.readExtraNBT(in);
        helper.assertTrue(chan.equals(from.channel()), "channel loaded");
        helper.assertTrue(from.getLinks().size() == 1, "link loaded");
        CompoundTag out = new CompoundTag();
        from.writeExtraNBT(out);
        to.readExtraNBT(out);
        helper.assertTrue(chan.equals(to.channel()) && to.getLinks().equals(from.getLinks()), "channel and link saved and loaded");
        long before = to.opStorage.getOPStored();
        to.modifyEnergyStored(50_000);
        helper.assertTrue(to.opStorage.getOPStored() == before + 50_000, "a linked crystal fills the buffer");
        helper.assertTrue(to.setChannel(null) && to.channel() == null, "no channel");
        helper.succeed();
    }
}
