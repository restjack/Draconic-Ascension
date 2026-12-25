package dev.restjack.draconicascension.solar;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Solar Crystal GameTests. */
public final class SolarCrystalGameTests {
    private SolarCrystalGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("solar_capacitor_keeps_op", DAGameTests.AIR_5x4x5, 20, SolarCrystalGameTests::keepsOp));
    }

    private static final BlockPos AT = new BlockPos(2, 1, 2);

    /**
     * #680, the Fusion Conductor's rule (#647): taking the capacitor out (or swapping it for a smaller one) never deletes
     * OP above the smaller buffer. The capacity stays at the stored amount until it is spent, and the crystal makes
     * nothing while it is above the real buffer. The Creative crystal makes OP at any time of day.
     */
    static void keepsOp(GameTestHelper h) {
        h.setBlock(AT, SolarCrystals.CREATIVE.get());
        SolarCrystalTile t = h.getBlockEntity(AT, SolarCrystalTile.class);
        t.items.setStackInSlot(SolarCrystalTile.CAP_SLOT, new ItemStack(com.brandon3055.draconicevolution.init.DEContent.CAPACITOR_CHAOTIC.get()));
        long big = t.realCapacity();
        h.assertValueEqual(t.capacity(), big, "the Chaotic capacitor's buffer");
        t.storage().modifyEnergyStored(big);
        h.assertValueEqual(t.stored(), big, "filled");

        // swap for a smaller capacitor, then take it out
        t.items.setStackInSlot(SolarCrystalTile.CAP_SLOT, new ItemStack(com.brandon3055.draconicevolution.init.DEContent.CAPACITOR_WYVERN.get()));
        h.assertValueEqual(t.stored(), big, "a smaller capacitor keeps the OP");
        t.items.setStackInSlot(SolarCrystalTile.CAP_SLOT, ItemStack.EMPTY);
        long small = t.realCapacity();
        if (small >= big) { // a config with no smaller buffer: nothing to lose
            h.succeed();
            return;
        }
        h.assertValueEqual(t.stored(), big, "taking the capacitor out keeps the OP");
        h.assertValueEqual(t.capacity(), big, "the capacity stays at the stored amount");

        for (int i = 0; i < 25; i++) t.tick(); // a refresh runs within 20 ticks
        h.assertTrue(t.output.get() > 0, "the Creative crystal would make OP now: " + t.output.get());
        h.assertValueEqual(t.stored(), big, "no OP made while above the real buffer");

        long half = small + (big - small) / 2;
        t.storage().modifyEnergyStored(half - big); // sent out
        t.tick();
        h.assertValueEqual(t.stored(), half, "still nothing made above the real buffer");
        h.assertValueEqual(t.capacity(), half, "the capacity comes down with the OP");

        long low = small / 2;
        t.storage().modifyEnergyStored(low - half);
        t.tick();
        h.assertValueEqual(t.capacity(), small, "back to the real buffer");
        h.assertTrue(t.stored() > low && t.stored() <= small, "below the real buffer it makes OP again: " + t.stored());
        for (int i = 0; i < 200 && t.stored() < small; i++) t.tick();
        h.assertTrue(t.stored() <= small && t.capacity() == small, "it fills up to the real buffer only: " + t.stored() + " / " + t.capacity());
        h.succeed();
    }
}
