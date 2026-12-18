package dev.restjack.draconicascension.bench;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.laserdrill.LaserFilter;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryRestoreSettings;
import dev.restjack.draconicascension.quarry.QuarrySides;
import dev.restjack.draconicascension.quarry.QuarryTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Dev tool (#591): the {@code quarries_working} kinds' jobs, on the server thread, after {@link PerfWorld#place} built
 * the multiblocks ({@link PerfPlan#QUARRY_JOBS}). Each Chaotic quarry gets two Extra Heads (3 heads) and a full buffer.
 * A miner gets a stone mound on its area, a Filter that voids everything it mines (so it never waits for room) and the
 * mound marked as its box, then Start. The restoring one gets a stone wall round its area (the pit), three chests of
 * stone set to Both, the Restore module, Fill with Dirt and stone, the pit marked as its box, then the Restore button
 * pressed twice (the cost, then the start): a Restore-only fill, drawn in the teal swarm. The mound and the pit are
 * {@link PerfPlan#quarryHeight} high for this quarry's speed, so the work lasts the whole step. Everything is set on
 * the tiles through the quarry's own setup calls; the config files are never changed.
 */
public final class BenchQuarries {
    private BenchQuarries() {}

    static final String EXTRA_HEAD = "quarry_module_extra_head", FILTER = "item_drake_laser_filter", RESTORE = "item_wyvern_laser_restore";

    /** Sets up and starts every quarry of the layout at {@code origin}. Returns how many are at work. */
    public static int start(ServerLevel level, BlockPos origin) {
        int working = 0;
        for (PerfPlan.QuarryJob j : PerfPlan.QUARRY_JOBS) {
            List<String> refused = new ArrayList<>();
            QuarryTile t = start(level, origin, j, refused);
            boolean atWork = t != null && t.jobOn.get() && t.running.get();
            if (atWork) working++;
            if (!atWork || !refused.isEmpty())
                DraconicAscension.LOG.warn("Perf bench (#591): the quarry at {} {} ({}): {}", j.x(), j.z(), atWork ? "at work" : "NOT at work",
                        String.join(", ", refused));
        }
        return working;
    }

    private static QuarryTile start(ServerLevel level, BlockPos origin, PerfPlan.QuarryJob j, List<String> refused) {
        BlockPos c = origin.offset(j.x(), 0, j.z());
        if (!(level.getBlockEntity(c) instanceof QuarryTile t)) {
            refused.add("no controller");
            return null;
        }
        double rate = QuarryMath.speed(t.tuning(), t.tier()) * QuarryMath.headsFactor(QuarryMath.HEADS[t.tier()], t.extraHeadPercent());
        int high = PerfPlan.quarryHeight(rate);
        BlockPos a = origin.offset(j.areaX(), 0, j.areaZ()), b = a.offset(PerfPlan.QUARRY_SIDE - 1, high - 1, PerfPlan.QUARRY_SIDE - 1);
        BlockState stone = Blocks.STONE.defaultBlockState();
        if (j.restore()) { // the pit: a wall one block round the area, the level ground the fill builds up to
            for (int x = -1; x <= PerfPlan.QUARRY_SIDE; x++)
                for (int z = -1; z <= PerfPlan.QUARRY_SIDE; z++)
                    if (x < 0 || z < 0 || x == PerfPlan.QUARRY_SIDE || z == PerfPlan.QUARRY_SIDE)
                        for (int y = 0; y < high; y++) level.setBlock(a.offset(x, y, z), stone, Block.UPDATE_CLIENTS);
            int stacks = (PerfPlan.QUARRY_SIDE * PerfPlan.QUARRY_SIDE * high + 63) / 64;
            for (int[] o : PerfPlan.QUARRY_CHESTS) {
                BlockPos at = c.offset(o[0], o[1], o[2]);
                level.setBlock(at, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
                if (level.getBlockEntity(at) instanceof Container box)
                    for (int i = 0; i < box.getContainerSize() && stacks > 0; i++, stacks--) box.setItem(i, new ItemStack(Items.STONE, 64));
            }
        } else { // the mound it digs
            for (int x = 0; x < PerfPlan.QUARRY_SIDE; x++)
                for (int z = 0; z < PerfPlan.QUARRY_SIDE; z++)
                    for (int y = 0; y < high; y++) level.setBlock(a.offset(x, y, z), stone, Block.UPDATE_CLIENTS);
        }
        t.checkFormed(); // forms now, not on its next look
        if (!t.isFormed()) refused.add("not formed");
        put(t, EXTRA_HEAD, refused);
        put(t, EXTRA_HEAD, refused);
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        if (j.restore()) {
            put(t, RESTORE, refused);
            for (int[] o : PerfPlan.QUARRY_CHESTS) note(refused, "chest side", t.stepSide(null, QuarrySides.key(o[0], o[1], o[2]), 1)); // Out to Both
            note(refused, "fill with", t.setRestore(null, t.restoreSettings().withFillWith(QuarryRestoreSettings.FILL_DIRT_STONE)));
            note(refused, "box", t.markBox(null, a, b));
            String ask = t.fillArea(null);
            if (!"fill.ask".equals(ask)) refused.add("restore cost: " + ask);
            note(refused, "restore", t.fillArea(null));
        } else {
            put(t, FILTER, refused);
            note(refused, "filter", t.useFilter(null, new LaserFilter.Filter(true, LaserFilter.VOID, List.of())));
            note(refused, "box", t.markBox(null, a, b));
            note(refused, "start", t.start(null));
        }
        return t;
    }

    private static void note(List<String> refused, String what, String no) {
        if (no != null) refused.add(what + ": " + no);
    }

    private static void put(QuarryTile t, String item, List<String> refused) {
        ItemStack st = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, item)));
        note(refused, item, t.insertModule(null, st));
    }

    /** Clears every block the jobs may have left (mounds, the pit's wall and fill, the chests, emptied first so nothing drops). */
    public static void clear(ServerLevel level, BlockPos origin) {
        BlockState air = Blocks.AIR.defaultBlockState();
        for (PerfPlan.QuarryJob j : PerfPlan.QUARRY_JOBS) {
            if (j.restore())
                for (int[] o : PerfPlan.QUARRY_CHESTS) {
                    BlockPos at = origin.offset(j.x() + o[0], o[1], j.z() + o[2]);
                    if (level.getBlockEntity(at) instanceof Container box) box.clearContent();
                    level.setBlock(at, air, Block.UPDATE_ALL);
                }
            int[] r = PerfPlan.quarryArea(j);
            for (int x = r[0]; x <= r[3]; x++)
                for (int z = r[2]; z <= r[5]; z++)
                    for (int y = r[1]; y <= r[4]; y++) {
                        BlockPos p = origin.offset(x, y, z);
                        if (!level.getBlockState(p).isAir()) level.setBlock(p, air, Block.UPDATE_CLIENTS);
                    }
        }
    }
}
