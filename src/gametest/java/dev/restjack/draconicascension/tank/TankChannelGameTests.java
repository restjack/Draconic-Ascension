package dev.restjack.draconicascension.tank;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.vault.RiftVaults;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.List;

/**
 * Rift Tank channels: what an upgrade takes along (#676), what a side shows (#677), and the other-dimension cost for
 * Cauldron mode, JEI fill and the Bucket Card (#678).
 */
public final class TankChannelGameTests {
    private TankChannelGameTests() {}

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> l = new ArrayList<>();
        l.add(new DAGameTests.Test("rift_tank_upgrade_takes_power_and_settings", DAGameTests.AIR_9x5x9, 200, TankChannelGameTests::upgrade)); // #676
        l.add(new DAGameTests.Test("rift_tank_closed_sides_show_empty", DAGameTests.AIR_9x5x9, 100, TankChannelGameTests::closedSides)); // #677
        l.add(new DAGameTests.Test("rift_tank_away_cost_everywhere", DAGameTests.AIR_9x5x9, 200, TankChannelGameTests::awayCost)); // #678
        return l;
    }

    /**
     * #676: a Drake tank with OP, a locked Void slot, a Spill target and an alert, upgraded with a Wyvern kit: the
     * Wyvern channel gets all of them, the fluid stays in its slot, and the old channel is forgotten.
     */
    static void upgrade(GameTestHelper h) {
        BlockPos at = new BlockPos(4, 1, 4);
        TankTile t = TankGameTests.place(h, 0, at);
        t.keyForTest(DyeColor.YELLOW.getId(), DyeColor.BLACK.getId(), DyeColor.GREEN.getId());
        FluidResource water = FluidResource.of(Fluids.WATER);
        String[] old = new String[1];
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    TankChannels.Channel ch = t.channel();
                    old[0] = ch.key;
                    ch.store.fill(1, water, 2000, false);
                    ch.store.toggleLock(1);
                    ch.store.setOverflow(1, TankLogic.VOID);
                    ch.spill = new int[]{DyeColor.RED.getId(), DyeColor.RED.getId(), DyeColor.RED.getId()};
                    ch.alertOn = true;
                    ch.alertPct = 40;
                    ch.op = 50_000;
                    t.items.setStackInSlot(TankTile.SLOT_UPGRADE, new ItemStack(RiftVaults.KITS.get(1).get()));
                })
                .thenWaitUntil(() -> h.assertTrue(h.getBlockEntity(at, TankTile.class).tier() == 1, "the tank was not upgraded"))
                .thenExecute(() -> {
                    TankTile next = h.getBlockEntity(at, TankTile.class);
                    TankChannels.Channel up = next.channel();
                    h.assertValueEqual(up.op, 50_000L, "OP on the Wyvern channel");
                    var s = up.store.slot(1);
                    h.assertTrue(water.equals(s.fluid) && s.amount == 2000, "the water is not in slot 2: " + s.fluid + " " + s.amount);
                    h.assertTrue(water.equals(s.lock), "slot 2 lost its lock");
                    h.assertValueEqual(s.overflow, TankLogic.VOID, "slot 2's overflow");
                    h.assertTrue(up.spill != null && up.spill[0] == DyeColor.RED.getId(), "the Spill target did not go along");
                    h.assertTrue(up.alertOn && up.alertPct == 40, "the alert did not go along");
                    h.assertTrue(TankChannels.get(h.getLevel().getServer()).find(old[0]) == null, "the old channel was kept");
                })
                .thenSucceed();
    }

    /**
     * #677: a Personal tank with water: its In side shows empty slots (size and capacity stay) and puts water in where
     * the water is; its Out side shows the water. A computer reads the fluids only while a side is Out or Both. A
     * Public tank shows them on an In side too.
     */
    static void closedSides(GameTestHelper h) {
        var a = TankAccessGameTests.player(h, "da-tank-side");
        BlockPos at = new BlockPos(2, 1, 4), pubAt = new BlockPos(6, 1, 4);
        TankTile t = TankAccessGameTests.tank(h, at, a, TankAccessGameTests.personalKey(a.getUUID(),
                DyeColor.WHITE.getId(), DyeColor.CYAN.getId(), DyeColor.BROWN.getId()));
        TankTile pub = TankGameTests.place(h, 0, pubAt);
        pub.keyForTest(DyeColor.WHITE.getId(), DyeColor.CYAN.getId(), DyeColor.BROWN.getId());
        FluidResource water = FluidResource.of(Fluids.WATER);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    t.sideForTest(Direction.UP, TankLogic.IN);
                    t.sideForTest(Direction.DOWN, TankLogic.OUT);
                    TankChannels.Channel ch = t.channel();
                    ch.store.fill(0, water, 3000, false);
                    var in = TankGameTests.handler(h, at, Direction.UP);
                    var out = TankGameTests.handler(h, at, Direction.DOWN);
                    h.assertTrue(in.size() >= 2 && in.getCapacityAsLong(0, water) == ch.store.capacity(), "the In side lost its size");
                    h.assertTrue(in.getResource(0).isEmpty() && in.getAmountAsLong(0) == 0, "the In side shows the water");
                    h.assertTrue(water.equals(out.getResource(0)) && out.getAmountAsLong(0) == 3000, "the Out side hides the water");
                    try (Transaction tx = Transaction.openRoot()) {
                        h.assertValueEqual(in.insert(1, water, 1000, tx), 1000, "water through the In side");
                        tx.commit();
                    }
                    h.assertValueEqual(ch.store.slot(0).amount, 4000L, "the water went to its own slot");
                    h.assertTrue(ch.store.slot(1).amount == 0, "the water was split over two slots");
                    h.assertTrue(t.computerReads(), "a computer can't read with an Out side");
                    for (Direction d : Direction.values()) t.sideForTest(d, TankLogic.IN);
                    h.assertFalse(t.computerReads(), "a computer reads a Personal tank with no Out side");

                    pub.sideForTest(Direction.UP, TankLogic.IN);
                    pub.channel().store.fill(0, water, 1000, false);
                    h.assertTrue(water.equals(TankGameTests.handler(h, pubAt, Direction.UP).getResource(0)), "a Public tank's In side hides the water");
                    h.assertTrue(pub.computerReads(), "a computer can't read a Public tank");
                })
                .thenSucceed();
    }

    /**
     * #678: a Draconic tank whose channel's home is another dimension. With no power, Cauldron mode, JEI fill and the
     * Bucket Card move nothing; with power each pays 2 OP per mB, as pipes do.
     */
    static void awayCost(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 2, 2), cauldron = at.below(), floor = new BlockPos(6, 1, 6);
        TankTile t = TankGameTests.place(h, TankLogic.DRACONIC, at);
        t.keyForTest(DyeColor.GRAY.getId(), DyeColor.PINK.getId(), DyeColor.LIME.getId());
        h.setBlock(cauldron, Blocks.CAULDRON);
        h.setBlock(floor, Blocks.STONE);
        FluidResource water = FluidResource.of(Fluids.WATER);
        var p = TankAccessGameTests.player(h, "da-tank-away");
        long per = Math.max(0, TankConfig.tuning().crossCost()[TankLogic.DRACONIC]);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    TankChannels.Channel ch = t.channel();
                    ch.home = "minecraft:the_nether";
                    h.assertTrue(t.away(ch) && per > 0, "the tank is not away from home");
                    ch.store.fill(water, 8000, false);
                    ch.op = 0;
                    t.modeForTest(TankLogic.CAULDRON);

                    // JEI fill with no power: no bucket
                    p.getInventory().add(new ItemStack(Items.BUCKET));
                    t.act(p, jei());
                    h.assertTrue(p.getInventory().countItem(Items.WATER_BUCKET) == 0, "JEI fill paid nothing");
                    // the Bucket Card with no power: nothing poured
                    ItemStack card = BucketCardGameTests.card(t);
                    p.setItemInHand(InteractionHand.MAIN_HAND, card);
                    p.setShiftKeyDown(true);
                    BlockPos f = h.absolutePos(floor);
                    p.snapTo(f.getX() + 0.5, f.getY() + 1.2, f.getZ() + 0.5, 0F, 90F);
                    UseOnContext onFloor = new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(f.getCenter().add(0, 0.5, 0), Direction.UP, f, false));
                    card.useOn(onFloor);
                    h.assertTrue(h.getBlockState(floor.above()).isAir(), "the Bucket Card poured with no power");
                    h.assertValueEqual(BucketCardGameTests.water(t), 8000L, "water left");
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    h.assertTrue(h.getBlockState(cauldron).is(Blocks.CAULDRON), "Cauldron mode filled the cauldron with no power");
                    TankChannels.Channel ch = t.channel();
                    ch.op = 1000 * per * 2;
                    p.getInventory().add(new ItemStack(Items.BUCKET)); // the first went under the card in the hand
                    t.act(p, jei());
                    h.assertTrue(p.getInventory().countItem(Items.WATER_BUCKET) == 1, "JEI fill did not fill a bucket with power");
                    h.assertValueEqual(ch.op, 1000 * per, "OP after JEI fill");
                    ItemStack card = p.getMainHandItem();
                    BlockPos f = h.absolutePos(floor);
                    card.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(f.getCenter().add(0, 0.5, 0), Direction.UP, f, false)));
                    h.assertTrue(h.getBlockState(floor.above()).is(Blocks.WATER), "the Bucket Card did not pour with power");
                    h.assertValueEqual(ch.op, 0L, "OP after the Bucket Card");
                    ch.op = 1000 * per;
                })
                .thenWaitUntil(() -> h.assertTrue(h.getBlockState(cauldron).is(Blocks.WATER_CAULDRON), "Cauldron mode did not fill with power"))
                .thenExecute(() -> h.assertValueEqual(t.channel().op, 0L, "OP after Cauldron mode"))
                .thenSucceed();
    }

    private static com.google.gson.JsonObject jei() {
        return com.google.gson.JsonParser.parseString("{\"a\":\"jei\",\"f\":[[\"minecraft:water\",1000]]}").getAsJsonObject();
    }
}
