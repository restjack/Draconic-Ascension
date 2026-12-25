package dev.restjack.draconicascension.tank;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.vault.RiftVaults;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.List;

/** Rift Tank channels: what an upgrade takes along (#676), what a side shows (#677). */
public final class TankChannelGameTests {
    private TankChannelGameTests() {}

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> l = new ArrayList<>();
        l.add(new DAGameTests.Test("rift_tank_upgrade_takes_power_and_settings", DAGameTests.AIR_9x5x9, 200, TankChannelGameTests::upgrade)); // #676
        l.add(new DAGameTests.Test("rift_tank_closed_sides_show_empty", DAGameTests.AIR_9x5x9, 100, TankChannelGameTests::closedSides)); // #677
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
}
