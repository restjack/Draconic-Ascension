package dev.restjack.draconicascension;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.gadget.GadgetConfig;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.pedestal.PedestalConfig;
import dev.restjack.draconicascension.pedestal.PedestalTickets;
import dev.restjack.draconicascension.rift.RiftConfig;
import dev.restjack.draconicascension.rift.RiftContent;
import dev.restjack.draconicascension.rift.RiftCrystalTile;
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.riftcharge.ChargerTile;
import dev.restjack.draconicascension.riftcharge.RiftCharge;
import dev.restjack.draconicascension.riftmagnet.MagnetTile;
import dev.restjack.draconicascension.vault.RiftTerminalTile;
import dev.restjack.draconicascension.vault.RiftVaults;
import dev.restjack.draconicascension.vault.VaultLogic;
import dev.restjack.draconicascension.vault.VaultTile;
import dev.restjack.draconicascension.ward.WardTickets;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.function.Function;

/**
 * #165, the config follow-ups from the config review (#77): portal tickets are let go with the radius they were taken
 * with, the ward chunk cap trims what wards hold, the server's Rift, ward and gadget numbers reach the client, and a
 * store above a lowered capacity is clamped when it loads.
 */
public final class ConfigFollowUpGameTests {
    private ConfigFollowUpGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("config_portal_ticket_radius", DAGameTests.AIR_5x4x5, 20, ConfigFollowUpGameTests::portalTicketRadius),
                new DAGameTests.Test("config_ward_cap_trims", DAGameTests.AIR_32x4x32, 20, ConfigFollowUpGameTests::wardCapTrims),
                new DAGameTests.Test("config_server_numbers_sync", DAGameTests.AIR_5x4x5, 20, ConfigFollowUpGameTests::serverNumbersSync),
                new DAGameTests.Test("config_energy_clamped_on_load", DAGameTests.AIR_9x5x9, 40, ConfigFollowUpGameTests::energyClampedOnLoad));
    }

    /** A portal opened at radius 2 frees all 25 chunks, whatever ticketRadius says now (the open portal keeps its own). */
    static void portalTicketRadius(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(BlockPos.ZERO);
        int cx = at.getX() >> 4, cz = at.getZ() >> 4, radius = 2;
        h.assertTrue(PedestalConfig.tuning().ticketRadius() != radius, "the test needs ticketRadius to differ from " + radius);
        long before = PedestalTickets.heldTotal();
        PedestalTickets.Hold hold = PedestalTickets.hold(level, null, cx, cz, radius);
        h.assertTrue(hold.radius() == radius, "the hold keeps its radius");
        h.assertTrue(PedestalTickets.heldTotal() == before + 25, "radius 2 holds 25 chunks");
        PedestalTickets.release(hold, 0);
        h.assertTrue(PedestalTickets.heldTotal() == before, "the count went back");
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++)
                h.assertFalse(PedestalTickets.CONTROLLER.forceChunk(level, hold.ticket(), cx + x, cz + z, false, true),
                        "chunk " + x + "," + z + " is still held after release");
        h.succeed();
    }

    /** A lowered cap: the crystal lets go of its extra chunks first and keeps its own; saved tickets keep only what fits. */
    static void wardCapTrims(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos owner = h.absolutePos(new BlockPos(16, 1, 16));
        int cx = owner.getX() >> 4, cz = owner.getZ() >> 4;
        long own = ChunkPos.pack(cx, cz);
        long[] wanted = {own, ChunkPos.pack(cx + 1, cz), ChunkPos.pack(cx - 1, cz), ChunkPos.pack(cx, cz + 1), ChunkPos.pack(cx, cz - 1)};
        int base = WardTickets.serverUsed();
        try {
            h.assertTrue(WardTickets.sync(level, owner, wanted, base + 5) == 0, "all five fit under the cap");
            h.assertTrue(WardTickets.heldBy(level, owner) == 5, "holds five");
            int refused = WardTickets.sync(level, owner, wanted, base + 2);
            h.assertTrue(WardTickets.heldBy(level, owner) == 2, "the lowered cap trims to two, held " + WardTickets.heldBy(level, owner));
            h.assertTrue(refused == 3, "three are refused, got " + refused);
            h.assertTrue(WardTickets.serverUsed() == base + 2, "the server is back at the cap");
            h.assertTrue(WardTickets.holds(level, own), "the own chunk stays");
            h.assertTrue(WardTickets.holds(level, wanted[1]), "the first extra chunk stays");
            h.assertFalse(WardTickets.CONTROLLER.forceChunk(level, owner, cx, cz - 1, false, false), "the last extra chunk's ticket is gone");

            // saved tickets at world load (validate): the own chunk first, then the rest up to the cap
            LongSet saved = new LongOpenHashSet(wanted);
            LongSet keep = WardTickets.keepWithinCap(own, saved, 10, 12);
            h.assertTrue(keep.size() == 2 && keep.contains(own), "two fit, the own chunk among them: " + keep);
            h.assertTrue(WardTickets.keepWithinCap(own, saved, 12, 12).isEmpty(), "a full server keeps none");
            h.assertTrue(WardTickets.keepWithinCap(own, saved, 0, 64).size() == 5, "under the cap all stay");
        } finally {
            WardTickets.releaseAll(level, owner);
        }
        h.assertTrue(WardTickets.heldBy(level, owner) == 0, "released");
        h.succeed();
    }

    /** The server's Rift, ward and gadget numbers, sent as TuningSync sends them, are what the client then reads. */
    static void serverNumbersSync(GameTestHelper h) {
        JsonObject srv = TuningSync.build();
        h.assertTrue(srv.toString().length() < 32_000, "the packet fits its 32,000 character limit: " + srv.toString().length());
        int cap = Config.ownWard().serverLoadedCap() + 7, buffer = RiftConfig.own().bufferTicks() + 3;
        int range = GadgetConfig.get(GadgetConfig.MAGNET_RANGE[1]) + 1;
        long upkeep = GadgetConfig.get(GadgetConfig.MAGNET_UPKEEP) + 5;
        boolean claims = !GadgetConfig.get(GadgetConfig.MAGNET_CLAIMS);
        srv.getAsJsonObject("ward").addProperty("serverLoadedCap", cap);
        srv.getAsJsonObject("rift").addProperty("bufferTicks", buffer);
        JsonObject g = srv.getAsJsonObject("gadget");
        g.addProperty(String.join(".", GadgetConfig.MAGNET_RANGE[1].getPath()), range);
        g.addProperty(String.join(".", GadgetConfig.MAGNET_UPKEEP.getPath()), upkeep);
        g.addProperty(String.join(".", GadgetConfig.MAGNET_CLAIMS.getPath()), claims);
        g.addProperty(String.join(".", GadgetConfig.MAGNET_INTERVAL.getPath()), "not a number"); // ignored: keeps our own
        int interval = GadgetConfig.get(GadgetConfig.MAGNET_INTERVAL);
        try {
            TuningSync.use(srv);
            h.assertTrue(Config.ward().serverLoadedCap() == cap, "ward cap from the server");
            h.assertTrue(RiftConfig.get().bufferTicks() == buffer, "Rift bufferTicks from the server");
            h.assertTrue(GadgetConfig.get(GadgetConfig.MAGNET_RANGE[1]) == range, "magnet range from the server");
            h.assertTrue(GadgetConfig.get(GadgetConfig.MAGNET_UPKEEP) == upkeep, "magnet upkeep from the server");
            h.assertTrue(GadgetConfig.get(GadgetConfig.MAGNET_CLAIMS) == claims, "magnet respectClaims from the server");
            h.assertTrue(GadgetConfig.get(GadgetConfig.MAGNET_INTERVAL) == interval, "a bad value keeps our own");
        } finally {
            TuningSync.clear();
        }
        h.assertTrue(Config.ward().serverLoadedCap() == cap - 7, "back to our own ward numbers");
        h.assertTrue(RiftConfig.get().bufferTicks() == buffer - 3, "back to our own Rift numbers");
        h.assertTrue(GadgetConfig.get(GadgetConfig.MAGNET_RANGE[1]) == range - 1, "back to our own gadget numbers");
        h.succeed();
    }

    /** Saved OP above the store's (lowered) capacity is clamped to it when the block loads. */
    static void energyClampedOnLoad(GameTestHelper h) {
        clamps(h, new BlockPos(1, 1, 1), RiftCharge.BLOCK_LIST.get(0).get(), ChargerTile.class, t -> t.opStorage);
        clamps(h, new BlockPos(3, 1, 1), Gadgets.MAGNETS.get(1).get(), MagnetTile.class, t -> t.energy);
        clamps(h, new BlockPos(5, 1, 1), RiftVaults.BLOCKS.get(VaultLogic.DRAKE).get(), VaultTile.class, t -> t.energy);
        clamps(h, new BlockPos(7, 1, 1), RiftVaults.TERMINAL.get(), RiftTerminalTile.class, t -> t.energy);
        clamps(h, new BlockPos(1, 1, 3), RiftContent.CRYSTALS.get(RiftLogic.WYVERN).get(), RiftCrystalTile.class, t -> (OPStorage) t.cap(null)); // #167
        h.succeed();
    }

    /** Saves the block with three times its capacity (as a block saved before the capacity was lowered), then loads it. */
    private static <T extends TileBCore> void clamps(GameTestHelper h, BlockPos at, Block block, Class<T> type, Function<T, OPStorage> store) {
        h.setBlock(at, block);
        T tile = h.getBlockEntity(at, type);
        OPStorage s = store.apply(tile);
        long cap = s.getMaxOPStored();
        s.setCapacity(cap * 3);
        s.modifyEnergyStored(cap * 3);
        CompoundTag saved = new CompoundTag();
        tile.writeExtraNBT(saved);
        s.setCapacity(cap);
        tile.readExtraNBT(saved);
        h.assertTrue(s.getOPStored() == cap, type.getSimpleName() + ": loaded " + s.getOPStored() + " OP into a " + cap + " OP store");
        // a store under its capacity loads as saved
        s.modifyEnergyStored(-cap / 2);
        long half = s.getOPStored();
        CompoundTag under = new CompoundTag();
        tile.writeExtraNBT(under);
        tile.readExtraNBT(under);
        h.assertTrue(s.getOPStored() == half, type.getSimpleName() + ": " + half + " OP under the capacity is kept");
    }
}
