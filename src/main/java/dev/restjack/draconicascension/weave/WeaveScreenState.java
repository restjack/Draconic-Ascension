package dev.restjack.draconicascension.weave;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.weave.WeaveTile.Slot;
import dev.restjack.draconicascension.weave.WeaveTile.WeaveThread;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a Weave crystal's screen shows (#667: moved out of {@link WeaveTile}): the JSON {@link #screenState} sends to
 * the viewer, with each row's directions and what each side or thread can carry.
 */
final class WeaveScreenState {
    private final WeaveTile tile;

    WeaveScreenState(WeaveTile tile) {
        this.tile = tile;
    }

    JsonObject screenState(ServerPlayer viewer) {
        WeaveLogic.Tuning u = tile.tuning();
        boolean all = TeamAccess.seesAll(tile.owner, viewer);
        JsonObject o = new JsonObject();
        o.addProperty("x", tile.getBlockPos().getX());
        o.addProperty("y", tile.getBlockPos().getY());
        o.addProperty("z", tile.getBlockPos().getZ());
        o.addProperty("t", tile.tier);
        o.addProperty("io", tile.io);
        o.addProperty("tap", tile.tapSide());
        o.addProperty("edit", tile.mayEdit(viewer));
        o.addProperty("lock", tile.locked);
        o.addProperty("own", viewer.getUUID().equals(tile.owner) || TeamAccess.isOp(viewer));
        o.addProperty("owner", tile.ownerName);
        o.addProperty("all", all);
        o.addProperty("name", all ? tile.name : "");
        o.addProperty("links", tile.linkCount()); // #669: built-in blocks take link slots too
        o.addProperty("pair", tile.selfPair());
        o.addProperty("lmax", tile.linkMax());
        o.addProperty("range", u.range()[tile.tier]);
        o.addProperty("net", tile.netSize);
        o.addProperty("cols", u.colours()[tile.tier]);
        o.addProperty("rmax", u.remotes()[tile.tier]);
        o.addProperty("rrange", u.remoteRange()[tile.tier]);
        o.addProperty("cmp", tile.cmpColour);
        o.addProperty("red", tile.redstone); // #487: the Control
        o.addProperty("run", tile.running());
        o.addProperty("epm", WeaveConfig.energyPerMove(tile.tier, tile.creative)); // #81: energy per move at Max
        JsonArray lk = new JsonArray();
        for (BlockPos p : tile.links) {
            JsonObject l = new JsonObject();
            boolean loaded = tile.getLevel().isLoaded(p);
            BlockEntity be = loaded ? tile.getLevel().getBlockEntity(p) : null;
            l.addProperty("d", (int) Math.round(Math.sqrt(tile.getBlockPos().distSqr(p))));
            l.addProperty("ok", !loaded || be instanceof WeaveTile w && w.links.contains(tile.getBlockPos())); // #658: it links back
            l.addProperty("loaded", loaded);
            l.addProperty("b", be instanceof WeaveTile ? be.getBlockState().getBlock().getDescriptionId() : "");
            l.addProperty("n", be instanceof WeaveTile w && all ? w.name : "");
            l.addProperty("p", all ? p.toShortString() : "");
            lk.add(l);
        }
        o.add("lk", lk);
        o.add("bi", builtIns(all));
        // #187: the six sides, each with its three types, each with its In and Out direction
        JsonArray sd = new JsonArray();
        if (tile.io) for (int i = 0; i < 6; i++) {
            JsonObject side = new JsonObject();
            BlockPos at = tile.getBlockPos().relative(Direction.values()[i]);
            side.addProperty("b", tile.targetBlock(at));
            side.addProperty("can", canBits(i));
            JsonArray types = new JsonArray();
            for (int type = 0; type < WeaveSides.TYPES; type++) {
                JsonObject t = new JsonObject();
                Slot in = tile.parts[type][i][WeaveSides.IN], out = tile.parts[type][i][WeaveSides.OUT];
                t.addProperty("m", tile.sideMode(type, i));
                t.addProperty("set", in.set);
                t.addProperty("face", in.face);
                t.add("in", dirJson(in));
                t.add("out", dirJson(out));
                types.add(t);
            }
            side.add("t", types);
            sd.add(side);
        }
        // #189: the threads, as rows 6 and up in the same shape, with where they go
        if (tile.io) for (WeaveThread th : tile.threads) {
            JsonObject side = new JsonObject();
            side.addProperty("thr", true);
            side.addProperty("b", th.block);
            side.addProperty("now", tile.targetBlock(th.at));
            side.addProperty("fc", th.face);
            side.addProperty("d", (int) Math.round(Math.sqrt(tile.getBlockPos().distSqr(th.at))));
            side.addProperty("loaded", tile.getLevel().isLoaded(th.at));
            side.addProperty("p", all ? th.at.toShortString() : "");
            side.addProperty("can", threadCan(th));
            JsonArray types = new JsonArray();
            for (int type = 0; type < WeaveSides.TYPES; type++) {
                JsonObject t = new JsonObject();
                Slot in = th.parts[type][WeaveSides.IN], out = th.parts[type][WeaveSides.OUT];
                t.addProperty("m", th.mode(type));
                t.addProperty("set", true);
                t.addProperty("face", in.face);
                t.add("in", dirJson(in));
                t.add("out", dirJson(out));
                types.add(t);
            }
            side.add("t", types);
            sd.add(side);
        }
        o.add("sd", sd);
        o.addProperty("tspeed", u.threadSpeed());
        // who sends and who takes each colour, across the whole network (the Network view and the status line)
        JsonArray use = new JsonArray();
        for (WeaveTile t : WeaveNet.collect(tile)) {
            for (Slot sl : t.everything()) { // #669: a Relay's are its built-in ports
                JsonObject e = new JsonObject();
                e.addProperty("c", sl.s.colour());
                e.addProperty("o", sl.moves() ? !sl.takes() : sl.s.out());
                e.addProperty("k", sl.kind);
                e.addProperty("b", t.targetBlock(sl));
                e.addProperty("h", t == tile);
                e.addProperty("w", sl.thread);
                e.addProperty("v", sl.moves() ? (sl.takes() ? sl.reading : 0) : sl.s.out() ? sl.st.output : sl.reading);
                e.addProperty("bad", sl.broken);
                use.add(e);
            }
            for (WeaveGates.Card c : t.logic.cards) { // #670: a logic card takes its inputs and gives its output
                int[][] ends = {{c.s.a(), 0, c.st.readA}, {c.s.b(), 0, c.st.readB}, {c.s.out(), 1, c.st.output}};
                for (int[] e : ends) {
                    if (e[0] < 0) continue;
                    JsonObject j = new JsonObject();
                    j.addProperty("c", e[0]);
                    j.addProperty("o", e[1] == 0);
                    j.addProperty("k", WeaveCard.REDSTONE);
                    j.addProperty("b", "item.draconicascension.weave_logic_card");
                    j.addProperty("h", t == tile);
                    j.addProperty("w", false);
                    j.addProperty("v", e[2]);
                    j.addProperty("bad", t.logic.stateCode(c) >= 2);
                    use.add(j);
                }
            }
        }
        o.add("use", use);
        tile.logic.screen(o); // #670: the Logic view
        JsonArray ch = new JsonArray(), cn = new JsonArray();
        for (int i = 0; i < WeaveLogic.COLOURS; i++) {
            ch.add(tile.channels[i]);
            cn.add(all ? tile.chanNames[i] : "");
        }
        o.add("ch", ch);
        o.add("cn", cn);
        // #81: the viewer's Crystal Binder and its design, for the Settings window's Design rows
        ItemStack bound = Weave.binderOf(viewer, false);
        o.addProperty("bind", !bound.isEmpty());
        ItemStack source = Weave.designSource(viewer); // #318: a design card in a hand first
        CompoundTag dz = Weave.design(source);
        if (dz != null) {
            JsonObject dj = new JsonObject();
            dj.addProperty("n", WeaveDesignCard.shownName(new WeaveDesignCardItem.Nbt(dz)));
            dj.addProperty("card", WeaveDesignCardItem.isCard(source));
            dj.addProperty("b", dz.getStringOr("b", ""));
            dj.addProperty("ns", dz.getIntOr("ns", 0));
            dj.addProperty("nt", dz.getIntOr("nt", 0));
            dj.addProperty("keep", dz.getBooleanOr("keep", false));
            o.add("dz", dj);
        }
        // #318: the Binder's saved designs, and the design cards the viewer carries
        JsonArray dl = new JsonArray();
        for (WeaveDesignCardItem.Nbt e : Weave.designList(bound)) {
            JsonObject r = new JsonObject();
            r.addProperty("dn", e.str(WeaveDesignCard.NAME, ""));
            r.addProperty("b", e.str("b", ""));
            r.addProperty("ns", e.num("ns", 0));
            r.addProperty("nt", e.num("nt", 0));
            dl.add(r);
        }
        o.add("dl", dl);
        o.addProperty("cw", !WeaveDesignCardItem.cardToRead(viewer).isEmpty());
        o.addProperty("cb", !WeaveDesignCardItem.cardToWrite(viewer).isEmpty());
        return o;
    }

    /**
     * #669: the built-in blocks linked to this Relay, each with its fixed ports: the block, how far, whether it works
     * ({@code ok}: loaded, still linked back and the switch on; an unloaded one counts as fine), and per port its lang
     * key, type, direction (0 the block gives to the Weave), on, colour, value and broken.
     */
    private JsonArray builtIns(boolean all) {
        JsonArray bi = new JsonArray();
        for (WeaveTile.BuiltInLink b : tile.builtIns) {
            JsonObject l = new JsonObject();
            boolean loaded = tile.getLevel().isLoaded(b.at);
            l.addProperty("id", b.id); // #685: clicks name the block by it
            l.addProperty("b", tile.targetBlock(b.at));
            l.addProperty("d", (int) Math.round(Math.sqrt(tile.getBlockPos().distSqr(b.at))));
            l.addProperty("loaded", loaded);
            l.addProperty("ok", !loaded ? WeaveBuiltIns.enabled() : tile.nodeOf(b) != null);
            l.addProperty("sw", WeaveBuiltIns.enabled());
            l.addProperty("p", all ? b.at.toShortString() : "");
            JsonArray ports = new JsonArray();
            for (int k = 0; k < b.ports.length; k++) {
                Slot sl = b.ports[k];
                JsonObject q = new JsonObject();
                q.addProperty("k", b.kind.portKey(k));
                q.addProperty("t", b.kind.port(k).type());
                q.addProperty("dir", sl.dir);
                q.addProperty("on", sl.on);
                q.addProperty("c", sl.s.colour());
                q.addProperty("v", !sl.on ? 0 : sl.moves() ? (sl.takes() ? sl.reading : 0) : sl.s.out() ? sl.st.output : sl.reading);
                q.addProperty("broken", sl.on && sl.broken);
                q.addProperty("lone", tile.lone(sl));
                ports.add(q);
            }
            l.add("ports", ports);
            bi.add(l);
        }
        return bi;
    }

    /** #187: one direction of a side's type for the screen. */
    private JsonObject dirJson(Slot sl) {
        JsonObject c = new JsonObject();
        WeaveCard.Settings s = sl.s;
        c.addProperty("on", sl.on);
        c.addProperty("c", s.colour());
        c.addProperty("inv", s.invert());
        c.addProperty("th", s.threshold());
        c.addProperty("tog", s.toggle());
        c.addProperty("pu", s.pulse());
        c.addProperty("de", s.delay());
        c.addProperty("pw", sl.power);
        c.addProperty("sp", sl.pace());
        c.addProperty("v", !sl.on ? 0 : sl.moves() ? (sl.takes() ? sl.reading : 0) : s.out() ? sl.st.output : sl.reading);
        c.addProperty("held", sl.st.held);
        c.addProperty("broken", sl.broken);
        c.addProperty("prot", sl.broken && sl.guarded()); // #192
        c.addProperty("lone", tile.lone(sl));
        c.addProperty("far", tile.energyFar(sl)); // #228: its partner is over a link, and energy is local now
        c.addProperty("vblock", tile.vaultRefuses(sl));
        if (sl.moves()) {
            WeaveCard.Flow f = sl.flow;
            c.addProperty("pr", f.priority());
            c.addProperty("rr", f.roundRobin());
            c.addProperty("keep", f.mode() == WeaveLogic.STOCK);
            c.addProperty("sk", f.stock());
            c.addProperty("fmo", f.filterMode());
            JsonArray fl = new JsonArray();
            for (String e : f.filter()) fl.add(e);
            c.add("fl", fl);
        }
        return c;
    }

    /**
     * #187: which types the block on side {@code side} can take part in, as bits ({@link WeaveSides#REDSTONE} ...):
     * items or fluids when it has a handler on the face the side uses; redstone when it is air, gives or takes power,
     * or is a plain solid block (power goes through it). A type already on stays usable whatever the block.
     */
    int canBits(int side) {
        Direction d = Direction.values()[side];
        BlockPos p = tile.getBlockPos().relative(d);
        if (!tile.getLevel().isLoaded(p)) return WeaveSides.ALL_TYPES;
        BlockState st = tile.getLevel().getBlockState(p);
        int bits = 0;
        if (tile.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, p, Direction.values()[tile.parts[WeaveSides.ITEMS][side][0].face]) != null)
            bits |= 1 << WeaveSides.ITEMS;
        if (tile.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, p, Direction.values()[tile.parts[WeaveSides.FLUIDS][side][0].face]) != null)
            bits |= 1 << WeaveSides.FLUIDS;
        if (energyAt(p, tile.parts[WeaveSides.ENERGY][side][0].face)) bits |= 1 << WeaveSides.ENERGY; // #81
        if (st.isAir() || st.isSignalSource() || WeaveTile.guessMode(st, d) != 0 || bits == 0 && st.isRedstoneConductor(tile.getLevel(), p)) bits |= 1 << WeaveSides.REDSTONE;
        for (int type = 0; type < WeaveSides.TYPES; type++) if (tile.sideMode(type, side) != WeaveSides.OFF) bits |= 1 << type;
        return bits;
    }

    /**
     * #189: the types a thread's block can take part in, as bits: items or fluids when it has a handler on the face the
     * type uses; redstone when it gives power or carries it (a thread only reads). A type already on stays usable.
     */
    int threadCan(WeaveThread th) {
        if (!tile.getLevel().isLoaded(th.at)) return WeaveSides.ALL_TYPES;
        BlockState st = tile.getLevel().getBlockState(th.at);
        int bits = 0;
        if (tile.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, th.at, Direction.values()[th.parts[WeaveSides.ITEMS][0].face]) != null)
            bits |= 1 << WeaveSides.ITEMS;
        if (tile.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, th.at, Direction.values()[th.parts[WeaveSides.FLUIDS][0].face]) != null)
            bits |= 1 << WeaveSides.FLUIDS;
        if (energyAt(th.at, th.parts[WeaveSides.ENERGY][0].face)) bits |= 1 << WeaveSides.ENERGY; // #81
        if (st.isSignalSource() || bits == 0 && st.isRedstoneConductor(tile.getLevel(), th.at)) bits |= 1 << WeaveSides.REDSTONE;
        for (int type = 0; type < WeaveSides.TYPES; type++) if (th.mode(type) != WeaveSides.OFF) bits |= 1 << type;
        return bits;
    }

    /** #81: the block at {@code p} has energy storage (DE's OP or Forge Energy) on face {@code face}. */
    private boolean energyAt(BlockPos p, int face) {
        BlockEntity be = tile.getLevel().getBlockEntity(p);
        return be != null && com.brandon3055.brandonscore.utils.EnergyUtils.getStorage(be, Direction.values()[face]) != null;
    }
}
