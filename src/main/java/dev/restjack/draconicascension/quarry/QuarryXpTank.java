package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.ResourceHandler;
import org.jetbrains.annotations.Nullable;
import static dev.restjack.draconicascension.quarry.QuarryMath.Part;

/**
 * A Crystal Quarry's XP tank (#581; #638: moved out of {@link QuarryTile}): the XP the mined blocks give, collected
 * into the tank, pushed to a tank or Rift Tank touching a casing, and taken out by the owner.
 */
final class QuarryXpTank {
    private final QuarryTile tile;

    QuarryXpTank(QuarryTile tile) {
        this.tile = tile;
    }

    /** #581: the XP of a block about to be mined with {@code tool}: to the Rift Tank, then the tank; the rest is lost. */
    void collectXp(ServerLevel sl, BlockPos p, BlockState bs, FakePlayer as, ItemStack tool) {
        if (!tile.xpOn()) return;
        int pts = bs.getExpDrop(sl, p, null, as, tool);
        if (pts > 0) addXp(sl, pts);
    }

    /** #581 (GameTests too): {@code pts} XP points in: the Rift Output's Rift Tank first, then the tank. */
    public void addXp(ServerLevel sl, int pts) {
        var rift = tile.liquids.riftTank(sl);
        if (rift != null && pts > 0) {
            long in = dev.restjack.draconicascension.laserdrill.LaserDrillMath.xpToTank(pts, rift.xp,
                    dev.restjack.draconicascension.tank.TankLogic.xpCap(dev.restjack.draconicascension.tank.TankConfig.tuning(), rift.tier));
            if (in > 0) {
                rift.xp += in;
                rift.changed();
                tile.testXpRift += (int) in;
                pts -= (int) in;
            }
        }
        int in = QuarryXp.fits(tile.xpStored, pts, tile.xpTank());
        tile.xpStored += in;
        tile.testXpLost += pts - in;
        if (in > 0) tile.setChanged();
    }

    /** #581: once a tick: the synced number; every {@link QuarryXp#PUSH_TICKS} liquid XP into a store on an Output or Both side. */
    void xpTick(ServerLevel sl) {
        if (tile.xpShown.get() != tile.xpStored) tile.xpShown.set(tile.xpStored);
        if (tile.xpStored <= 0 || Math.floorMod(sl.getGameTime() + tile.getBlockPos().asLong(), QuarryXp.PUSH_TICKS) != 0) return;
        var fluid = dev.restjack.draconicascension.ui.XpTanks.fluid();
        if (fluid == null) return;
        var res = net.neoforged.neoforge.transfer.fluid.FluidResource.of(fluid);
        for (var o : tile.outputs()) {
            if (tile.xpStored <= 0) break;
            if (!sl.isLoaded(o.getKey()) || !tile.sideMode(sl, o.getKey()).out()) continue;
            ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> h = sl.getCapability(Capabilities.Fluid.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            int mb = dev.restjack.draconicascension.ui.XpMath.mb(tile.xpStored);
            long took;
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                took = h.insert(res, mb, tx); // a look only: not committed
            }
            int pts = QuarryXp.pointsFor(took); // whole points only
            if (pts <= 0) continue;
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                int moved = QuarryXp.pointsFor(h.insert(res, pts * dev.restjack.draconicascension.ui.XpMath.MB_PER_POINT, tx));
                if (moved <= 0) continue;
                tx.commit();
                tile.xpStored -= moved;
                tile.testXpPushed += moved;
                tile.setChanged();
            }
        }
    }

    /** #581, server (GameTests too): {@code levels} levels (0 all) from the tank into the player. */
    public @Nullable String takeXp(@Nullable ServerPlayer p, int levels) {
        if (p == null) return tile.reply("xp.empty");
        if (!tile.mayEdit(p)) return tile.reply("locked");
        if (tile.xpStored <= 0) return tile.reply("xp.empty");
        int now = dev.restjack.draconicascension.ui.XpTanks.request(p, dev.restjack.draconicascension.ui.XpMath.TAKE, levels, tile.xpStored, Math.max(tile.xpTank(), tile.xpStored));
        if (now == tile.xpStored) return tile.reply("xp.empty");
        int took = tile.xpStored - now;
        tile.xpStored = now;
        tile.xpShown.set(tile.xpStored);
        tile.setChanged();
        return tile.ok("xp.took", NumberFormat.full(took));
    }

    /**
     * Part 4a Liquid Void: a source's bucket into (#576) the Rift Output's Rift Tank channel, else the first fluid store
     * touching a casing that takes all of it, else nowhere (voided); nothing for flowing liquid.
     */
    void toTank(ServerLevel sl, net.minecraft.world.level.material.FluidState fs) {
        if (!fs.isSource()) return;
        var res = net.neoforged.neoforge.transfer.fluid.FluidResource.of(fs.getType());
        var rift = tile.liquids.riftTank(sl);
        if (rift != null) {
            var h = dev.restjack.draconicascension.tank.TankTile.channelHandler(rift, sl);
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                if (h.insert(res, dev.restjack.draconicascension.laserdrill.LaserDrillTank.BUCKET, tx) == dev.restjack.draconicascension.laserdrill.LaserDrillTank.BUCKET) {
                    tx.commit();
                    rift.changed();
                    tile.testRiftTanked++;
                    return;
                }
            }
        }
        for (var o : tile.outputs()) {
            if (!sl.isLoaded(o.getKey()) || !tile.sideMode(sl, o.getKey()).out()) continue; // #517: liquids go only to Output or Both
            ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> h = sl.getCapability(Capabilities.Fluid.BLOCK, o.getKey(), o.getValue());
            if (h == null) continue;
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                if (h.insert(res, dev.restjack.draconicascension.laserdrill.LaserDrillTank.BUCKET, tx) < dev.restjack.draconicascension.laserdrill.LaserDrillTank.BUCKET)
                    continue; // not committed: nothing went in
                tx.commit();
            }
            tile.testTanked++;
            return;
        }
    }
}
