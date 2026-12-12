package dev.restjack.draconicascension.tank;

import dev.restjack.draconicascension.SaveSizeGameTests;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/** #449 size check for the Rift Tank channels file, on a fresh copy (never the test world's own data). */
public final class TankSaveSize {
    private TankSaveSize() {}

    /**
     * A channel whose last tank left with nothing in it is dropped (on leave and on load). 1000 such channels (a player
     * trying colours), then one full channel with an hour of level history: only the full one is saved.
     */
    public static void channels(GameTestHelper h) {
        HolderLookup.Provider reg = h.getLevel().registryAccess();
        TankChannels d = new TankChannels();
        int empty = SaveSizeGameTests.raw(d.save(reg));
        for (int i = 0; i < 1000; i++) {
            TankChannels.Channel c = d.channel("test449_" + i, 3, TankLogic.DEFAULT);
            c.members.add("minecraft:overworld|" + i + "|64|0");
            for (int s = 0; s < TankLogic.SAMPLES; s++) c.sample();
        }
        CompoundTag left = d.save(reg);
        SaveSizeGameTests.record("Rift Tank channels", "1000 left-over empty channels, as before #449", left);
        for (TankChannels.Channel c : d.all().values()) c.members.clear();
        h.assertValueEqual(TankChannels.load(left.copy(), reg).all().size(), 1000, "channels with a tank on them are kept on load");
        CompoundTag noTanks = d.save(reg);
        h.assertValueEqual(TankChannels.load(noTanks, reg).all().size(), 0, "left-over empty channels are dropped on load");

        TankChannels.Channel full = d.channel("test449_full", 3, TankLogic.DEFAULT);
        full.members.add("minecraft:overworld|0|64|0");
        full.store.fill(FluidResource.of(Fluids.WATER), 1000, false);
        for (int s = 0; s < TankLogic.SAMPLES * 3; s++) full.sample();
        for (TankChannels.Channel c : new java.util.ArrayList<>(d.all().values())) d.forgetIfUnused(c);
        h.assertValueEqual(d.all().size(), 1, "only the channel in use is left");
        int one = SaveSizeGameTests.record("Rift Tank channels", "one Chaotic channel with 3 hours of samples (history keeps " + TankLogic.SAMPLES + ")", d.save(reg));
        h.assertTrue(one > empty && one < 4096, "one full channel is " + one + " bytes");

        full.members.clear();
        full.store.slot(0).amount = 0;
        full.store.slot(0).fluid = null;
        h.assertTrue(d.forgetIfUnused(full), "a channel emptied and left is dropped");
        h.assertValueEqual(SaveSizeGameTests.raw(d.save(reg)), empty, "back to the empty size");
        h.succeed();
    }
}
