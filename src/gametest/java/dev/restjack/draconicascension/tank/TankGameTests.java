package dev.restjack.draconicascension.tank;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;

/**
 * Rift Tanks (#11): two tanks with the same colours share their fluid through pipes; an unlinked tank takes nothing;
 * Drain only refuses fluid in; Cauldron mode fills the cauldron below. Each test uses its own colours, so their
 * channels never meet.
 */
public final class TankGameTests {
    private TankGameTests() {}


    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("rift_tank_shares_fluid", DAGameTests.AIR_9x5x9, 100, TankGameTests::shares),
                new DAGameTests.Test("rift_tank_unlinked_refuses", DAGameTests.AIR_9x5x9, 100, TankGameTests::unlinked),
                new DAGameTests.Test("rift_tank_drain_only", DAGameTests.AIR_9x5x9, 100, TankGameTests::drainOnly),
                new DAGameTests.Test("rift_tank_cauldron_mode", DAGameTests.AIR_9x5x9, 200, TankGameTests::cauldron),
                new DAGameTests.Test("rift_tank_side_fluid", DAGameTests.AIR_9x5x9, 100, TankGameTests::sideFluid),
                new DAGameTests.Test("rift_tank_shared_power", DAGameTests.AIR_9x5x9, 100, TankGameTests::sharedPower),
                new DAGameTests.Test("rift_tank_idle_no_save", DAGameTests.AIR_9x5x9, 100, TankGameTests::idleNoSave),
                new DAGameTests.Test("rift_tank_frozen_slot_thaws", DAGameTests.AIR_9x5x9, 100, TankGameTests::frozenThaws), // #675
                new DAGameTests.Test("rift_tank_sort_moves_settings", DAGameTests.AIR_9x5x9, 100, TankGameTests::sortMovesSettings)); // #675
    }

    static TankTile place(GameTestHelper h, int tier, BlockPos at) {
        h.setBlock(at, Tanks.block(tier));
        return h.getBlockEntity(at, TankTile.class);
    }

    static ResourceHandler<FluidResource> handler(GameTestHelper h, BlockPos at, Direction side) {
        return h.getLevel().getCapability(Capabilities.Fluid.BLOCK, h.absolutePos(at), side);
    }

    static int insert(ResourceHandler<FluidResource> r, FluidResource f, int mb) {
        try (Transaction tx = Transaction.openRoot()) {
            int in = r.insert(f, mb, tx);
            tx.commit();
            return in;
        }
    }

    static int extract(ResourceHandler<FluidResource> r, FluidResource f, int mb) {
        try (Transaction tx = Transaction.openRoot()) {
            int out = r.extract(f, mb, tx);
            tx.commit();
            return out;
        }
    }

    /** Water piped into tank A comes out of tank B, three blocks away; lava goes into its own slot. */
    static void shares(GameTestHelper h) {
        BlockPos a = new BlockPos(2, 1, 4), b = new BlockPos(6, 1, 4);
        TankTile ta = place(h, 0, a), tb = place(h, 0, b);
        ta.keyForTest(DyeColor.RED.getId(), DyeColor.RED.getId(), DyeColor.BLUE.getId());
        tb.keyForTest(DyeColor.RED.getId(), DyeColor.RED.getId(), DyeColor.BLUE.getId());
        tb.sideForTest(Direction.UP, TankLogic.OUT);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 5000) == 5000, "water not taken in");
                    h.assertTrue(insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.LAVA), 2000) == 2000, "lava not taken in");
                    h.assertTrue(extract(handler(h, b, Direction.UP), FluidResource.of(Fluids.WATER), 3000) == 3000, "water not shared");
                    h.assertTrue(extract(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 1000) == 0, "an In side gave fluid out");
                    var ch = ta.channel();
                    h.assertTrue(ch != null && ch == tb.channel(), "not one channel");
                    h.assertTrue(ch.store.drain(FluidResource.of(Fluids.WATER), Long.MAX_VALUE, true) == 2000, "water left: " + ch.store.drain(FluidResource.of(Fluids.WATER), Long.MAX_VALUE, true));
                    h.assertTrue(ch.members.size() == 2, "members: " + ch.members.size());
                })
                .thenSucceed();
    }

    static void unlinked(GameTestHelper h) {
        BlockPos a = new BlockPos(4, 1, 4);
        place(h, 0, a);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> h.assertTrue(insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 1000) == 0, "an unlinked tank took fluid"))
                .thenSucceed();
    }

    static void drainOnly(GameTestHelper h) {
        BlockPos a = new BlockPos(4, 1, 4);
        TankTile t = place(h, 1, a);
        t.keyForTest(DyeColor.GREEN.getId(), DyeColor.GREEN.getId(), DyeColor.GREEN.getId());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    t.modeForTest(TankLogic.DRAIN);
                    h.assertTrue(insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 1000) == 0, "drain only took fluid in");
                    t.modeForTest(TankLogic.NORMAL);
                    h.assertTrue(insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 1000) == 1000, "normal mode refused fluid");
                })
                .thenSucceed();
    }

    /** A side set to water takes only water and gives only water; another side still takes anything. */
    static void sideFluid(GameTestHelper h) {
        BlockPos a = new BlockPos(4, 1, 4);
        TankTile t = place(h, 1, a);
        t.keyForTest(DyeColor.CYAN.getId(), DyeColor.CYAN.getId(), DyeColor.CYAN.getId());
        t.sideForTest(Direction.UP, TankLogic.BOTH);
        t.sideFluidForTest(Direction.UP, "minecraft:water");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.LAVA), 1000) == 0, "a water side took lava");
                    h.assertTrue(insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 1000) == 1000, "a water side refused water");
                    h.assertTrue(insert(handler(h, a, Direction.NORTH), FluidResource.of(Fluids.LAVA), 1000) == 1000, "an any side refused lava");
                    h.assertTrue(extract(handler(h, a, Direction.UP), FluidResource.of(Fluids.LAVA), 1000) == 0, "a water side gave lava");
                    h.assertTrue(extract(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 1000) == 1000, "a water side kept its water");
                })
                .thenSucceed();
    }

    /** Energy put into one tank lands in the channel's pool, which every tank on it pays from. */
    static void sharedPower(GameTestHelper h) {
        BlockPos a = new BlockPos(2, 1, 4), b = new BlockPos(6, 1, 4);
        TankTile ta = place(h, 0, a), tb = place(h, 0, b);
        ta.keyForTest(DyeColor.LIME.getId(), DyeColor.LIME.getId(), DyeColor.LIME.getId());
        tb.keyForTest(DyeColor.LIME.getId(), DyeColor.LIME.getId(), DyeColor.LIME.getId());
        ta.opStorage.receiveOP(5000, false);
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> {
                    var ch = tb.channel();
                    h.assertTrue(ch != null && ch == ta.channel(), "not one channel");
                    h.assertTrue(ch.op == 5000, "pool: " + ch.op);
                    h.assertTrue(ta.opStorage.getOPStored() == 0, "tank kept its energy");
                    h.assertTrue(tb.status(ch) == ta.status(ch), "tanks disagree on power");
                })
                .thenSucceed();
    }

    static void cauldron(GameTestHelper h) {
        BlockPos a = new BlockPos(4, 2, 4), below = new BlockPos(4, 1, 4);
        h.setBlock(below, Blocks.CAULDRON);
        TankTile t = place(h, 0, a);
        t.keyForTest(DyeColor.YELLOW.getId(), DyeColor.BLACK.getId(), DyeColor.WHITE.getId());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    insert(handler(h, a, Direction.UP), FluidResource.of(Fluids.WATER), 4000);
                    t.modeForTest(TankLogic.CAULDRON);
                })
                .thenWaitUntil(() -> h.assertTrue(h.getBlockState(below).is(Blocks.WATER_CAULDRON), "cauldron not filled: " + h.getBlockState(below)))
                .thenExecute(() -> h.assertTrue(t.channel().store.drain(FluidResource.of(Fluids.WATER), Long.MAX_VALUE, true) == 3000, "water not taken from the channel"))
                .thenSucceed();
    }

    /**
     * #386: an idle channel no longer marks rift_tank.dat changed every minute; a real change, a new slot or a
     * transaction that moved fluid still does, a transaction that moved nothing does not.
     */
    static void idleNoSave(GameTestHelper h) {
        TankChannels d = new TankChannels();
        TankChannels.Channel c = new TankChannels.Channel("test386", 0, 2, 1000);
        c.owner = d;
        FluidResource water = FluidResource.of(Fluids.WATER);
        c.store.fill(water, 500, false);
        for (int i = 0; i < TankLogic.SAMPLES; i++) c.sample();
        h.assertTrue(d.isDirty(), "the first hour did not save");
        d.setDirty(false);
        for (int i = 0; i < 2 * TankLogic.SAMPLES + 3; i++) c.sample();
        h.assertFalse(d.isDirty(), "an idle channel saved");
        try (Transaction tx = Transaction.openRoot()) {
            c.journal.touch(tx);
            tx.commit();
        }
        h.assertFalse(d.isDirty(), "a transaction that moved nothing saved");
        try (Transaction tx = Transaction.openRoot()) {
            c.journal.touch(tx);
            c.store.fill(water, 100, false);
            tx.commit();
        }
        h.assertTrue(d.isDirty(), "a transaction that moved fluid did not save");
        d.setDirty(false);
        c.sample();
        h.assertTrue(d.isDirty(), "a new level did not save");
        for (int i = 0; i < TankLogic.SAMPLES; i++) c.sample();
        d.setDirty(false);
        c.store.grow(3);
        c.sample();
        h.assertTrue(d.isDirty(), "a new slot's history did not save");
        h.succeed();
    }

    /** A copy of a saved fluid with its id swapped for one no mod has, as if its mod were missing. */
    static Tag missing(Tag f) {
        if (f instanceof StringTag) return StringTag.valueOf("da_missing_mod:goo");
        CompoundTag c = ((CompoundTag) f).copy();
        for (String k : c.keySet()) if (c.get(k) instanceof StringTag st && st.value().contains(":")) c.putString(k, "da_missing_mod:goo");
        return c;
    }

    /**
     * #675: a slot frozen while its fluid's mod was missing is read again on the next load: water saved as frozen comes
     * back as water. A slot whose fluid still does not parse stays frozen and is written back as it was.
     */
    static void frozenThaws(GameTestHelper h) {
        HolderLookup.Provider reg = h.getLevel().registryAccess();
        TankChannels d = new TankChannels();
        TankChannels.Channel c = d.channel("test675_thaw", 0, TankLogic.DEFAULT);
        c.members.add("minecraft:overworld|0|64|0");
        c.store.fill(0, FluidResource.of(Fluids.WATER), 1000, false);
        c.store.fill(1, FluidResource.of(Fluids.LAVA), 500, false);
        CompoundTag root = d.save(reg);
        ListTag slots = ((CompoundTag) root.getList("channels").orElseThrow().get(0)).getList("slots").orElseThrow();
        CompoundTag water = slots.getCompoundOrEmpty(0).copy(), lava = slots.getCompoundOrEmpty(1).copy();
        h.assertTrue(water.contains("f"), "water was saved");
        lava.put("f", missing(lava.get("f")));
        // as saved after a start without the fluid's mod: the slot inside "raw"
        CompoundTag frozenWater = new CompoundTag();
        frozenWater.put("raw", water);
        CompoundTag frozenGoo = new CompoundTag();
        frozenGoo.put("raw", lava.copy());
        slots.set(0, frozenWater);
        slots.set(1, frozenGoo);
        TankChannels back = TankChannels.load(root, reg);
        TankStore.Slot<FluidResource> s0 = back.find("test675_thaw").store.slot(0), s1 = back.find("test675_thaw").store.slot(1);
        h.assertTrue(s0.raw == null, "the water slot is still frozen");
        h.assertTrue(FluidResource.of(Fluids.WATER).equals(s0.fluid) && s0.amount == 1000, "the water came back: " + s0.fluid + " " + s0.amount);
        h.assertTrue(s1.raw != null, "a fluid whose mod is still missing thawed");
        CompoundTag again = (CompoundTag) back.save(reg).getList("channels").orElseThrow().getCompoundOrEmpty(0).getList("slots").orElseThrow().get(1);
        h.assertTrue(lava.equals(again.get("raw")), "the frozen slot was not written back as it was: " + again);
        h.succeed();
    }

    /**
     * #675: Sort moves the per-slot settings with their fluid: tank A shows the lava slot, tank B's comparator reads it;
     * after Sort puts the lava first, both name slot 1 again.
     */
    static void sortMovesSettings(GameTestHelper h) {
        TankTile a = place(h, 0, new BlockPos(1, 1, 1)), b = place(h, 0, new BlockPos(5, 1, 5));
        a.keyForTest(DyeColor.BROWN.getId(), DyeColor.PINK.getId(), DyeColor.GRAY.getId());
        b.keyForTest(DyeColor.BROWN.getId(), DyeColor.PINK.getId(), DyeColor.GRAY.getId());
        var p = TankAccessGameTests.player(h, "da-sort");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    TankChannels.Channel ch = a.channel();
                    h.assertTrue(ch == b.channel(), "the tanks are not on one channel");
                    ch.store.fill(0, FluidResource.of(Fluids.WATER), 1000, false);
                    ch.store.fill(1, FluidResource.of(Fluids.LAVA), 3000, false);
                    com.google.gson.JsonObject show = new com.google.gson.JsonObject();
                    show.addProperty("a", "show");
                    a.act(p, show);
                    a.act(p, show);
                    com.google.gson.JsonObject cmp = new com.google.gson.JsonObject();
                    cmp.addProperty("a", "cmp");
                    b.act(p, cmp);
                    b.act(p, cmp);
                    h.assertValueEqual(a.settings().getIntOr("show", -1), 2, "A shows slot 2");
                    h.assertValueEqual(b.settings().getIntOr("cmp", -1), 2, "B reads slot 2");
                    com.google.gson.JsonObject sort = new com.google.gson.JsonObject();
                    sort.addProperty("a", "sort");
                    a.act(p, sort);
                    h.assertTrue(FluidResource.of(Fluids.LAVA).equals(ch.store.slot(0).fluid), "Sort did not put the lava first");
                    h.assertValueEqual(a.settings().getIntOr("show", -1), 1, "A's shown slot followed the lava");
                    h.assertValueEqual(b.settings().getIntOr("cmp", -1), 1, "B's comparator followed the lava");
                })
                .thenSucceed();
    }
}
