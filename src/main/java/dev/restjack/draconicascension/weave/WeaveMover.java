package dev.restjack.draconicascension.weave;

import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import dev.restjack.draconicascension.ui.FilterList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/**
 * Item and fluid cards (#69, Crystal Weave part 2), and a side's item or fluid part (#185, it works like a card on the
 * block that side touches): every {@link WeaveLogic#MOVE_TICKS} an In card takes from its
 * target and gives to the Out and Stock cards of the same type and colour on the Weave, in {@link WeaveLogic#order}
 * (#305: within one priority an equal share each first, then the rest nearest first; see {@link WeaveLogic#spread}).
 * A card never gives to its own block; ends that are unloaded or full are skipped. XP moves as the
 * {@code c:experience} fluid on a fluid card. Energy (#81) is local only (#228): it never crosses a link.
 */
final class WeaveMover {
    private WeaveMover() {}

    /** One card end: the card, its I/O and where it works. */
    record End(WeaveTile io, WeaveTile.Slot card) {
        BlockPos pos() {
            return card.at;
        }

        Direction face() {
            return Direction.values()[card.face];
        }
    }

    /** Moves for one In card or side direction; returns how much went (items, or mB). #187: at its own speed. */
    static int move(ServerLevel level, WeaveTile from, WeaveTile.Slot in, List<WeaveTile> net) {
        if (in.energy()) return (int) Math.min(Integer.MAX_VALUE, energy(level, from, in)); // #81; #228: local, so no net
        boolean fluid = in.fluid();
        int budget = WeaveSides.perMove(fluid, from.tier(), in.pace()); // #189: a thread at most at the thread speed; #190: a fluid at least a bucket
        return fluid ? run(level, Capabilities.Fluid.BLOCK, from, in, net, budget) : run(level, Capabilities.Item.BLOCK, from, in, net, budget);
    }

    private static <T extends Resource> int run(ServerLevel level, BlockCapability<ResourceHandler<T>, Direction> cap, WeaveTile from,
                                                WeaveTile.Slot in, List<WeaveTile> net, int budget) {
        boolean fluid = in.fluid();
        if (!level.isLoaded(in.at)) return 0;
        ResourceHandler<T> source = handler(level, cap, in, in.at, Direction.values()[in.face], from, fluid);
        if (source == null) return 0;
        List<End> ends = new java.util.ArrayList<>();
        for (WeaveTile t : net) {
            if (t.isRemoved() || !t.running()) continue; // #487: an I/O its Control stops takes nothing in (#669: a Relay's movers are its built-in ports)
            for (WeaveTile.Slot sl : t.movers()) // #185: cards and the sides' item / fluid parts
                if (sl.kind.equals(in.kind) && !sl.takes() && sl.s.colour() == in.s.colour() && !sl.at.equals(in.at) && !t.gone(sl)) // #189: never into a replaced block
                    ends.add(new End(t, sl));
        }
        if (ends.isEmpty()) return 0;
        BlockPos origin = from.getBlockPos();
        List<End> order = WeaveLogic.order(ends, e -> e.card().flow.priority(), e -> e.io().getBlockPos().distSqr(origin), in.flow.roundRobin(), in.turn);
        Predicate<T> takes = filter(in.flow);
        // #305: equal shares within a priority first, then the rest nearest first (round-robin as before)
        long moved = WeaveLogic.spread(order, e -> e.card().flow.priority(), budget, in.flow.roundRobin(), (e, offer) -> {
            if (!level.isLoaded(e.pos())) return 0;
            ResourceHandler<T> dest = handler(level, cap, e.card(), e.pos(), e.face(), e.io(), fluid);
            if (dest == null) return 0;
            Predicate<T> gives = takes.and(filter(e.card().flow));
            int limit = (int) Math.min(Integer.MAX_VALUE, offer);
            WeaveTile.Slot out = e.card();
            // #187: an Out end below Max takes at most its own speed per move window, from all In ends together
            // (#190: for fluids never under a bucket, see WeaveSides.perMove)
            boolean paced = out.pace() != WeaveSides.MAX;
            if (paced) {
                long win = Math.floorDiv(level.getGameTime(), WeaveLogic.MOVE_TICKS);
                if (out.gotWin != win) {
                    out.gotWin = win;
                    out.got = 0;
                }
                limit = Math.min(limit, WeaveSides.perMove(fluid, e.io().tier(), out.pace()) - out.got);
            }
            if (out.flow.mode() == WeaveLogic.STOCK) limit = Math.min(limit, WeaveLogic.stockRoom(out.flow.stock(), count(dest, gives)));
            if (limit <= 0) return 0;
            try (Transaction tx = Transaction.openRoot()) {
                int n = ResourceHandlerUtil.moveStacking(source, dest, gives, limit, tx);
                if (n <= 0) return 0;
                tx.commit();
                if (paced) out.got += n;
                e.io().noteTraffic(out.s.colour()); // #565: the Out end's jewel pulses too
                return n;
            }
        });
        if (moved > 0) in.turn++;
        return (int) moved;
    }

    /**
     * #81: an energy In end: takes energy from its block's face (DE's OP, or Forge Energy through Brandon's Core) and
     * gives it to the energy Out ends of its colour, in {@link WeaveLogic#order} and shared by {@link WeaveLogic#spread}
     * (#305), each at its own speed. No filter and
     * no Stock. Returns what moved.
     * <p>
     * #228: Weave energy is local. Only the Out ends on this same crystal (its sides and threads) count; links never
     * carry energy. Long range is for crystal links and Rift channels.
     */
    private static long energy(ServerLevel level, WeaveTile from, WeaveTile.Slot in) {
        if (!level.isLoaded(in.at)) return 0;
        IOPStorage source = storage(level, in.at, Direction.values()[in.face]);
        if (source == null) return 0;
        long budget = WeaveSides.perMoveEnergy(WeaveConfig.energyPerMove(from.tier(), from.creative()), in.pace());
        if (from.isRemoved() || !from.io()) return 0;
        List<End> ends = new java.util.ArrayList<>();
        for (WeaveTile.Slot sl : from.movers()) // #228: this crystal only
            if (sl.energy() && !sl.takes() && sl.s.colour() == in.s.colour() && !sl.at.equals(in.at) && !from.gone(sl)) ends.add(new End(from, sl));
        if (ends.isEmpty()) return 0;
        BlockPos origin = from.getBlockPos();
        List<End> order = WeaveLogic.order(ends, e -> e.card().flow.priority(), e -> e.io().getBlockPos().distSqr(origin), in.flow.roundRobin(), in.turn);
        // #305: equal shares within a priority first, then the rest nearest first (round-robin as before)
        long moved = WeaveLogic.spread(order, e -> e.card().flow.priority(), budget, in.flow.roundRobin(), (e, offer) -> {
            if (!level.isLoaded(e.pos())) return 0;
            IOPStorage dest = storage(level, e.pos(), e.face());
            if (dest == null || dest == source) return 0;
            WeaveTile.Slot out = e.card();
            long limit = offer;
            boolean paced = out.pace() != WeaveSides.MAX;
            if (paced) {
                long win = Math.floorDiv(level.getGameTime(), WeaveLogic.MOVE_TICKS);
                if (out.gotWin != win) {
                    out.gotWin = win;
                    out.got = 0;
                }
                limit = Math.min(limit, WeaveSides.perMoveEnergy(WeaveConfig.energyPerMove(e.io().tier(), e.io().creative()), out.pace()) - (long) out.got);
            }
            if (limit <= 0) return 0;
            long n = transfer(source, dest, limit);
            if (n > 0 && paced) out.got = (int) Math.min(Integer.MAX_VALUE, out.got + n);
            if (n > 0) e.io().noteTraffic(out.s.colour()); // #565
            return Math.max(0, n);
        });
        if (moved > 0) in.turn++;
        return moved;
    }

    /** #81: up to {@code limit} from {@code from} to {@code to}: what both can do, tried first, then done. */
    static long transfer(IOPStorage from, IOPStorage to, long limit) {
        long can = from.extractOP(limit, true);
        if (can <= 0) return 0;
        long room = to.receiveOP(can, true);
        if (room <= 0) return 0;
        long got = from.extractOP(room, false);
        long put = to.receiveOP(got, false);
        if (put < got) from.receiveOP(got - put, false); // the rest goes back
        return put;
    }

    /** #81: the energy storage on {@code face} of the block at {@code pos} (OP, or Forge Energy seen as OP), or null. */
    private static @Nullable IOPStorage storage(ServerLevel level, BlockPos pos, Direction face) {
        var be = level.getBlockEntity(pos);
        return be == null ? null : EnergyUtils.getStorage(be, face);
    }

    /**
     * The block's handler on {@code face}; a Rift Vault gives the I/O's owner's hand (its side setting doesn't stop an
     * I/O whose owner may use the channel).
     */
    @SuppressWarnings("unchecked")
    private static <T extends Resource> ResourceHandler<T> handler(ServerLevel level, BlockCapability<ResourceHandler<T>, Direction> cap,
                                                                   WeaveTile.Slot end, BlockPos pos, Direction face, WeaveTile io, boolean fluid) {
        if (end.node != null) return fluid ? null : (ResourceHandler<T>) io.portItems(end); // #669: only the built-in block's own store
        if (!fluid && level.getBlockEntity(pos) instanceof dev.restjack.draconicascension.vault.VaultTile v)
            return (ResourceHandler<T>) v.handlerFor(io.accessOwner(), face);
        return level.getCapability(cap, pos, face);
    }

    /** How much of what passes {@code p} a handler holds. */
    private static <T extends Resource> long count(ResourceHandler<T> h, Predicate<T> p) {
        long n = 0;
        for (int i = 0; i < h.size(); i++) {
            T r = h.getResource(i);
            if (!r.isEmpty() && p.test(r)) n += h.getAmountAsLong(i);
        }
        return n;
    }

    /** A card's filter as a test on a resource (an item's or fluid's id, mod and tags). */
    static <T extends Resource> Predicate<T> filter(WeaveCard.Flow f) {
        FilterList.Mode mode = FilterList.Mode.of(f.filterMode());
        if (mode == FilterList.Mode.OFF || f.filter().isEmpty() && mode == FilterList.Mode.DENY) return r -> true;
        return r -> {
            Holder<?> h = holder(r);
            if (h == null) return false;
            String id = h.unwrapKey().map(k -> k.identifier().toString()).orElse("");
            boolean listed = FilterList.matches(f.filter(), id, tag -> h.tags().anyMatch(t -> t.location().toString().equals(tag)));
            return FilterList.allows(mode, listed);
        };
    }

    private static @Nullable Holder<?> holder(Resource r) {
        if (r instanceof ItemResource i) return i.typeHolder();
        if (r instanceof FluidResource f) return f.typeHolder();
        return null;
    }
}
