package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.draconicevolution.init.DEModules;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.count;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.drill;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.install;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.u;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.wall;

/**
 * #418: the Laser Drill's undo ({@link LaserDrillUndo}). A Drake drill with an AOE module digs a 3x3 wall
 * ({@link LaserDrillGameTests#wall}), use is let go ({@link LaserDrillUndo#endDig}), and the undo puts it back: with the
 * items (the inventory first, then the linked chest), without them (nothing placed, all listed), a stand-in (cobblestone
 * for stone), a spot changed since the dig (the change wins), creative mode and the Creative drill (free, exact), a
 * cancelled place event (a claim: nothing placed, the items back), a chest in the dig (never put back), and the checks
 * the server makes on the wheel's request.
 */
public final class LaserUndoGameTests {
    private LaserUndoGameTests() {}

    /** Players whose block placing a stand-in claim cancels. */
    private static final Set<UUID> NO_PLACE = ConcurrentHashMap.newKeySet();
    private static boolean listening;

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_undo_with_items", DAGameTests.AIR_9x5x9, 40, LaserUndoGameTests::withItems),
                new DAGameTests.Test("laser_undo_without_items", DAGameTests.AIR_9x5x9, 40, LaserUndoGameTests::withoutItems),
                new DAGameTests.Test("laser_undo_stand_in", DAGameTests.AIR_9x5x9, 40, LaserUndoGameTests::standIn),
                new DAGameTests.Test("laser_undo_spot_changed", DAGameTests.AIR_9x5x9, 40, LaserUndoGameTests::spotChanged),
                new DAGameTests.Test("laser_undo_creative_mode", DAGameTests.AIR_9x5x9, 40, LaserUndoGameTests::creativeMode),
                new DAGameTests.Test("laser_undo_creative_drill", DAGameTests.AIR_9x5x9, 40, LaserUndoGameTests::creativeDrill),
                new DAGameTests.Test("laser_undo_protected", DAGameTests.AIR_9x5x9, 40, LaserUndoGameTests::protectedSpots),
                new DAGameTests.Test("laser_undo_skips_holders", DAGameTests.AIR_9x5x9, 40, LaserUndoGameTests::skipsHolders),
                new DAGameTests.Test("laser_undo_checks", DAGameTests.AIR_9x5x9, 40, LaserUndoGameTests::checks),
                new DAGameTests.Test("laser_undo_grown_plant", DAGameTests.AIR_9x5x9, 40, LaserUndoGameTests::grownPlant),
                new DAGameTests.Test("laser_undo_faces", DAGameTests.AIR_9x5x9, 40, LaserUndoGameTests::faces),
                new DAGameTests.Test("laser_undo_entity_in_spot", DAGameTests.AIR_9x5x9, 40, LaserUndoGameTests::entityInSpot));
    }

    /** A Drake drill with a 3x3 AOE module (and {@code more} modules) and full energy. */
    static ItemStack drill3x3(String... more) {
        ItemStack s = drill(0, LaserDrillMath.capacity(u(), 0), true);
        for (String m : more) install(s, LaserModuleGameTests.module(m));
        return s;
    }

    /** Digs the 3x3 wall of {@code block} (holding use until it is gone), then lets go: one dig. */
    static void digWall(GameTestHelper h, FakePlayer p, ItemStack stack, Block block) {
        wall(h, p, block);
        for (int i = 0; i < 400 && count(h, block) > 0; i++) LaserDrillItem.drillTick(p, stack);
        h.assertValueEqual(count(h, block), 0, "the wall is dug");
        LaserDrillUndo.endDig(p);
        h.assertValueEqual(LaserDrills.of(p).undoDigs(), 1, "one dig to undo");
    }

    /** The inventory first, then the linked chest: 5 dirt from the inventory, 4 from the chest the drops went to. */
    static void withItems(GameTestHelper h) {
        ItemStack stack = drill3x3("drake_laser_rift_link");
        FakePlayer p = player(h, stack);
        ChestBlockEntity chest = LaserModuleGameTests.chest(h);
        h.assertTrue(LaserDrillLink.use(p, stack, h.absolutePos(LaserModuleGameTests.CHEST), Direction.UP), "linked");
        digWall(h, p, stack, Blocks.DIRT);
        h.assertValueEqual(chest.countItem(Items.DIRT), 9, "the drops went to the chest");
        p.getInventory().add(new ItemStack(Items.DIRT, 5));
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertValueEqual(r.status(), LaserDrillUndo.Status.DONE, "undone");
        h.assertValueEqual(r.restored(), 9, "all nine back");
        h.assertValueEqual(count(h, Blocks.DIRT), 9, "the wall is whole again");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 0, "the inventory's five used first");
        h.assertValueEqual(chest.countItem(Items.DIRT), 5, "then four from the chest");
        h.assertValueEqual(LaserDrills.of(p).undoDigs(), 0, "nothing left to undo");
        h.succeed();
    }

    /** No items: nothing is placed, all nine are listed as missing, the spots stay empty. */
    static void withoutItems(GameTestHelper h) {
        ItemStack stack = drill3x3();
        FakePlayer p = player(h, stack);
        digWall(h, p, stack, Blocks.DIRT);
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertValueEqual(r.restored(), 0, "nothing back");
        h.assertValueEqual(r.missing(), 9, "nine with no item");
        h.assertValueEqual(r.missingBy().values().stream().mapToInt(Integer::intValue).sum(), 9, "listed by item");
        h.assertValueEqual(count(h, Blocks.AIR), 9, "the spots stay empty");
        h.succeed();
    }

    /** Stone without stone items: cobblestone, its plain drop, goes back in its place. */
    static void standIn(GameTestHelper h) {
        ItemStack stack = drill3x3();
        FakePlayer p = player(h, stack);
        digWall(h, p, stack, Blocks.STONE);
        p.getInventory().add(new ItemStack(Items.STONE, 2));
        p.getInventory().add(new ItemStack(Items.COBBLESTONE, 64));
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertValueEqual(r.restored(), 9, "all nine back");
        h.assertValueEqual(count(h, Blocks.STONE), 2, "stone from the two stone items");
        h.assertValueEqual(count(h, Blocks.COBBLESTONE), 7, "cobblestone for the rest");
        h.assertValueEqual(p.getInventory().countItem(Items.STONE), 0, "both stone used");
        h.assertValueEqual(p.getInventory().countItem(Items.COBBLESTONE), 57, "seven cobblestone used");
        h.succeed();
    }

    /** A block put in a dug spot since: it stays, the other eight come back, its item is not used. */
    static void spotChanged(GameTestHelper h) {
        ItemStack stack = drill3x3();
        FakePlayer p = player(h, stack);
        digWall(h, p, stack, Blocks.DIRT);
        h.setBlock(new BlockPos(4, 2, 4), Blocks.GOLD_BLOCK);
        p.getInventory().add(new ItemStack(Items.DIRT, 9));
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertValueEqual(r.changed(), 1, "one spot changed");
        h.assertValueEqual(r.restored(), 8, "the other eight back");
        h.assertBlockPresent(Blocks.GOLD_BLOCK, new BlockPos(4, 2, 4));
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 1, "one dirt left over");
        h.succeed();
    }

    /** Creative mode: no items needed, all nine back. */
    static void creativeMode(GameTestHelper h) {
        ItemStack stack = drill3x3();
        FakePlayer p = player(h, stack);
        p.setGameMode(GameType.CREATIVE);
        digWall(h, p, stack, Blocks.DIAMOND_ORE);
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertValueEqual(r.restored(), 9, "all nine back, free");
        h.assertValueEqual(count(h, Blocks.DIAMOND_ORE), 9, "the ore itself");
        h.succeed();
    }

    /**
     * The Creative drill: free and exact, even a block no item makes (a grown crop) and a waterlogged slab as it was.
     * The dig is recorded as {@link LaserDrillItem#drillTick} records it.
     */
    static void creativeDrill(GameTestHelper h) {
        ItemStack stack = LaserDrillBuiltIn.stack();
        FakePlayer p = player(h, stack);
        h.setBlock(new BlockPos(4, 1, 4), Blocks.FARMLAND);
        BlockState wheat = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE);
        BlockPos crop = h.absolutePos(new BlockPos(4, 2, 4)), stone = h.absolutePos(new BlockPos(3, 2, 4));
        LaserDrills.State s = LaserDrills.of(p);
        LaserDrillUndo.record(h.getLevel(), p, s, List.of(crop, stone), List.of(wheat, Blocks.STONE.defaultBlockState()));
        LaserDrillUndo.endDig(p);
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertValueEqual(r.restored(), 2, "both back");
        h.assertTrue(h.getLevel().getBlockState(crop) == wheat, "the grown wheat, exactly");
        h.assertBlockPresent(Blocks.STONE, new BlockPos(3, 2, 4));
        h.assertValueEqual(p.getInventory().countItem(Items.WHEAT_SEEDS), 0, "nothing needed");
        h.succeed();
    }

    /** A stand-in claim: every place event of a player in {@link #NO_PLACE} is cancelled. */
    static synchronized void listen() {
        if (listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener((BlockEvent.EntityPlaceEvent e) -> {
            if (e.getEntity() != null && NO_PLACE.contains(e.getEntity().getUUID())) e.setCanceled(true);
        });
    }

    /** A claim cancels the place event: nothing comes back and the items go back to the inventory. */
    static void protectedSpots(GameTestHelper h) {
        listen();
        ItemStack stack = drill3x3();
        FakePlayer p = player(h, stack);
        digWall(h, p, stack, Blocks.DIRT);
        p.getInventory().add(new ItemStack(Items.DIRT, 9));
        NO_PLACE.add(p.getUUID());
        LaserDrillUndo.Result r;
        try {
            r = LaserDrillUndo.undo(p, 0);
        } finally {
            NO_PLACE.remove(p.getUUID());
        }
        h.assertValueEqual(r.blocked(), 9, "all nine protected");
        h.assertValueEqual(r.restored(), 0, "nothing placed");
        h.assertValueEqual(count(h, Blocks.AIR), 9, "the spots stay empty");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 9, "the dirt is given back");
        h.succeed();
    }

    /**
     * A chest in a dig (a server with {@code mineTileEntities} on) is never kept, only counted; the dirt beside it comes
     * back and the chest's spot stays empty.
     */
    static void skipsHolders(GameTestHelper h) {
        ItemStack stack = drill3x3();
        FakePlayer p = player(h, stack);
        BlockPos chest = h.absolutePos(new BlockPos(3, 2, 4)), dirt = h.absolutePos(new BlockPos(4, 2, 4));
        LaserDrills.State s = LaserDrills.of(p);
        LaserDrillUndo.record(h.getLevel(), p, s, List.of(chest, dirt), List.of(Blocks.CHEST.defaultBlockState(), Blocks.DIRT.defaultBlockState()));
        LaserDrillUndo.endDig(p);
        p.getInventory().add(new ItemStack(Items.CHEST, 1));
        p.getInventory().add(new ItemStack(Items.DIRT, 1));
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertValueEqual(r.kept(), 1, "only the dirt was kept");
        h.assertValueEqual(r.holders(), 1, "the chest is counted");
        h.assertValueEqual(r.restored(), 1, "the dirt is back");
        h.assertBlockPresent(Blocks.AIR, new BlockPos(3, 2, 4));
        h.assertValueEqual(p.getInventory().countItem(Items.CHEST), 1, "the chest item is not used");
        h.succeed();
    }

    /** The server's checks: a drill in the hand named, something to undo, near enough; a far dig stays for later. */
    static void checks(GameTestHelper h) {
        ItemStack stack = drill3x3();
        FakePlayer p = player(h, stack);
        h.assertValueEqual(LaserDrillUndo.undo(p, 0).status(), LaserDrillUndo.Status.NOTHING, "nothing yet");
        h.assertValueEqual(LaserDrillUndo.undo(p, 1).status(), LaserDrillUndo.Status.NO_DRILL, "no drill in the off hand");
        h.assertValueEqual(LaserDrillUndo.undo(p, 7).status(), LaserDrillUndo.Status.NO_DRILL, "no such hand");
        BlockPos far = h.absolutePos(new BlockPos(4, 2, 4)).offset(LaserUndo.REACH + 10, 0, 0);
        LaserDrillUndo.record(h.getLevel(), p, LaserDrills.of(p), List.of(far), List.of(Blocks.DIRT.defaultBlockState()));
        LaserDrillUndo.endDig(p);
        h.assertValueEqual(LaserDrillUndo.undo(p, 0).status(), LaserDrillUndo.Status.FAR, "too far from the dig");
        h.assertValueEqual(LaserDrills.of(p).undoDigs(), 1, "the far dig stays");
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.assertValueEqual(LaserDrillUndo.undo(p, 0).status(), LaserDrillUndo.Status.NO_DRILL, "an empty hand can't undo");
        h.succeed();
    }

    /** Ripe nether wart dug and undone from one wart item comes back as a new plant (age 0), as the item places it. */
    static void grownPlant(GameTestHelper h) {
        ItemStack stack = drill3x3();
        FakePlayer p = player(h, stack);
        h.setBlock(new BlockPos(4, 1, 4), Blocks.SOUL_SAND);
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        BlockState ripe = Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, NetherWartBlock.MAX_AGE);
        LaserDrillUndo.record(h.getLevel(), p, LaserDrills.of(p), List.of(at), List.of(ripe));
        LaserDrillUndo.endDig(p);
        p.getInventory().add(new ItemStack(Items.NETHER_WART, 1));
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertValueEqual(r.restored(), 1, "the wart is back");
        BlockState now = h.getLevel().getBlockState(at);
        h.assertTrue(now.is(Blocks.NETHER_WART), "nether wart at the spot");
        h.assertValueEqual(now.getValue(NetherWartBlock.AGE), 0, "a new plant, not a ripe one");
        h.assertValueEqual(p.getInventory().countItem(Items.NETHER_WART), 0, "one wart used");
        h.succeed();
    }

    /** A resin clump on three faces takes three items: with two it stays out (both given back), with three it comes back whole. */
    static void faces(GameTestHelper h) {
        ItemStack stack = drill3x3();
        FakePlayer p = player(h, stack);
        BlockPos rel = new BlockPos(2, 2, 6);
        h.setBlock(rel.below(), Blocks.STONE);
        h.setBlock(rel.south(), Blocks.STONE);
        h.setBlock(rel.west(), Blocks.STONE);
        BlockPos at = h.absolutePos(rel);
        BlockState clump = Blocks.RESIN_CLUMP.defaultBlockState()
                .setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true)
                .setValue(MultifaceBlock.getFaceProperty(Direction.SOUTH), true)
                .setValue(MultifaceBlock.getFaceProperty(Direction.WEST), true);
        h.assertValueEqual(MultifaceBlock.availableFaces(clump).size(), 3, "three faces");
        LaserDrills.State s = LaserDrills.of(p);
        LaserDrillUndo.record(h.getLevel(), p, s, List.of(at), List.of(clump));
        LaserDrillUndo.endDig(p);
        p.getInventory().add(new ItemStack(Items.RESIN_CLUMP, 2));
        LaserDrillUndo.Result r = LaserDrillUndo.undo(p, 0);
        h.assertValueEqual(r.restored(), 0, "two items don't pay for three faces");
        h.assertValueEqual(r.missing(), 1, "listed as missing");
        h.assertTrue(h.getLevel().getBlockState(at).isAir(), "the spot stays empty");
        h.assertValueEqual(p.getInventory().countItem(Items.RESIN_CLUMP), 2, "both given back");

        s.lastUndo = Long.MIN_VALUE;
        LaserDrillUndo.record(h.getLevel(), p, s, List.of(at), List.of(clump));
        LaserDrillUndo.endDig(p);
        p.getInventory().add(new ItemStack(Items.RESIN_CLUMP, 1));
        r = LaserDrillUndo.undo(p, 0);
        h.assertValueEqual(r.restored(), 1, "three items pay for three faces");
        h.assertTrue(h.getLevel().getBlockState(at) == clump, "the clump on all three faces");
        h.assertValueEqual(p.getInventory().countItem(Items.RESIN_CLUMP), 0, "all three used");
        h.succeed();
    }

    /**
     * An armor stand standing in the dug wall (the two spots of its body): those spots stay empty and count as changed,
     * their dirt is given back, the other seven come back.
     */
    static void entityInSpot(GameTestHelper h) {
        ItemStack stack = drill3x3();
        FakePlayer p = player(h, stack);
        digWall(h, p, stack, Blocks.DIRT);
        ArmorStand stand = h.spawn(EntityType.ARMOR_STAND, new BlockPos(4, 1, 4));
        p.getInventory().add(new ItemStack(Items.DIRT, 9));
        LaserDrillUndo.Result r;
        try {
            r = LaserDrillUndo.undo(p, 0);
        } finally {
            stand.discard();
        }
        h.assertValueEqual(r.restored(), 7, "seven back");
        h.assertValueEqual(r.changed(), 2, "the two spots of the stand's body are left");
        h.assertBlockPresent(Blocks.AIR, new BlockPos(4, 1, 4));
        h.assertBlockPresent(Blocks.AIR, new BlockPos(4, 2, 4));
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT), 2, "their dirt is given back");
        h.succeed();
    }
}
