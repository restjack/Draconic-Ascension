package dev.restjack.draconicascension.tank;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.vault.RiftVaults;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import java.util.ArrayList;
import java.util.List;

/** Rift Tank channels: what an upgrade takes along (#676). */
public final class TankChannelGameTests {
    private TankChannelGameTests() {}

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> l = new ArrayList<>();
        l.add(new DAGameTests.Test("rift_tank_upgrade_takes_power_and_settings", DAGameTests.AIR_9x5x9, 200, TankChannelGameTests::upgrade)); // #676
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
}
