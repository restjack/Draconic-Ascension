package dev.restjack.draconicascension.perf;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.rift.RiftChannel;
import dev.restjack.draconicascension.rift.RiftContent;
import dev.restjack.draconicascension.rift.RiftCrystalTile;
import dev.restjack.draconicascension.rift.RiftEngine;
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.weave.Weave;
import dev.restjack.draconicascension.weave.WeaveTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Performance pass (#223): stress scenes that measure DA's server cost on the real tick, and guard the gains.
 * <ol>
 *   <li>{@code perf_every_block_idle}: a few of every DA block that has a block entity, placed and left alone.</li>
 *   <li>{@code perf_rift_channel}: one Creative Rift Crystal feeding 99 Drake crystals on one channel
 *       ({@code perf_rift_channel_600}: 599, #267).</li>
 *   <li>{@code perf_weave_clock}: 64 Weave I/Os in one network; a redstone clock on the first one, a lamp on each.</li>
 *   <li>{@code perf_quarry_working}: four Creative Crystal Quarries mining one chunk of cobblestone into chests (#511).</li>
 *   <li>{@code perf_chrono_working}: eight Chaotic Chrono Crystals (radius 2) each speeding up ten working furnaces and
 *   eight sweet berry bushes at 16x (#512).</li>
 * </ol>
 * Each scene counts sync packets and block updates for a window, then times the tiles' own tick. The numbers go to
 * the log ("DA-PERF") and to {@code da-perf.txt} in the GameTest server's folder. Each test has an environment of its
 * own (named after the test), so it runs in a batch of its own and no other test shares its ticks.
 */
public final class PerfGameTests {
    private PerfGameTests() {}

    static final int WARM = 60, COUNT = 100, TIME = 60;

    public static List<DAGameTests.Test> tests() {
        int max = WARM + COUNT + TIME + 80;
        return List.of(
                new DAGameTests.Test("perf_every_block_idle", DAGameTests.AIR_32x4x32, max, PerfGameTests::everyBlock),
                new DAGameTests.Test("perf_rift_channel", DAGameTests.AIR_32x4x32, max, h -> riftChannel(h, 100)),
                new DAGameTests.Test("perf_rift_channel_600", DAGameTests.AIR_32x4x32, max, h -> riftChannel(h, 600)), // #267
                new DAGameTests.Test("perf_weave_clock", DAGameTests.AIR_32x4x32, max, PerfGameTests::weaveClock),
                new DAGameTests.Test("perf_quarry_working", DAGameTests.AIR_32x4x32, max, PerfGameTests::quarryWorking), // #511
                new DAGameTests.Test("perf_chrono_working", DAGameTests.AIR_32x4x32, max, PerfGameTests::chronoWorking)); // #512
    }

    // ------------------------------------------------------------------ scenes

    /** Every DA block with a block entity, a few each, on a stone floor, two blocks apart. */
    static void everyBlock(GameTestHelper h) {
        floor(h);
        List<Block> types = new ArrayList<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals(DraconicAscension.MODID)) continue;
            if (b.defaultBlockState().hasBlockEntity()) types.add(b);
        }
        int each = Math.max(1, Math.min(6, 256 / Math.max(1, types.size())));
        Map<String, List<BlockEntity>> groups = new LinkedHashMap<>();
        int spot = 0;
        for (Block b : types) {
            String name = BuiltInRegistries.BLOCK.getKey(b).getPath();
            for (int k = 0; k < each && spot < 256; k++, spot++) {
                BlockPos at = new BlockPos(1 + (spot % 16) * 2, 1, 1 + (spot / 16) * 2);
                h.setBlock(at, b);
                BlockEntity be = h.getLevel().getBlockEntity(h.absolutePos(at));
                if (be != null) groups.computeIfAbsent(name, n -> new ArrayList<>()).add(be);
            }
        }
        run(h, "every_block_idle", () -> groups, null, w -> {
            // #223 guard: an idle block sends no sync packet a tick (Soul Spawners and Celestial Manipulators sent one
            // a tick before ManagedBytes); one a second is the most a block that shows a clock may send
            for (String g : groups.keySet()) {
                double perSecond = w.syncPackets(g) / (w.ticks() / 20.0) / w.tiles(g);
                h.assertTrue(perSecond <= 1.0, g + " sends " + perSecond + " sync packets a second while idle");
            }
        });
    }

    /**
     * One Creative Rift Crystal (Send) and {@code n - 1} Drake crystals (Receive) on one channel. 100: three blocks
     * apart; more (#267, the per-second peer scan): side by side, 30 to a row.
     */
    static void riftChannel(GameTestHelper h, int n) {
        floor(h);
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "da-test-perf"));
        String[] why = new String[1];
        RiftChannel ch = RiftEngine.INSTANCE.create(p, "da-test-perf-rift", false, why);
        if (ch == null) {
            h.fail("could not make a channel: " + why[0]);
            return;
        }
        List<BlockEntity> crystals = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            BlockPos at = n <= 100 ? new BlockPos(1 + (i % 10) * 3, 1, 1 + (i / 10) * 3) : new BlockPos(1 + i % 30, 1, 1 + i / 30);
            h.setBlock(at, RiftContent.CRYSTALS.get(i == 0 ? RiftLogic.CREATIVE : RiftLogic.DRAKE).get());
            RiftCrystalTile t = h.getBlockEntity(at, RiftCrystalTile.class);
            t.riftClaim(p);
            t.setChannel(ch.id, p);
            t.setMode(i == 0 ? RiftLogic.MODE_IN : RiftLogic.MODE_OUT);
            crystals.add(t);
        }
        Map<String, List<BlockEntity>> groups = new LinkedHashMap<>();
        groups.put("rift_crystal", crystals);
        run(h, n <= 100 ? "rift_channel" : "rift_channel_" + n, () -> groups, null, w -> {
            long online = crystals.stream().filter(b -> ((RiftCrystalTile) b).online()).count();
            note(String.format("DA-PERF rift_channel: %d of %d crystals online, status of the first sink: %s%n", online, crystals.size(),
                    ((RiftCrystalTile) crystals.get(1)).status()));
            int marked = secondCost(h, crystals, ch);
            // #267 guard: an idle channel (every sink full) changes nothing a second, so no crystal marks its chunk
            h.assertValueEqual(marked, 0, "idle crystals that marked their chunk for saving in one second");
        });
    }

    /**
     * #267: the per-second work of every crystal on the channel, called directly (median of 7 rounds after a warm-up):
     * the whole {@code second()}, the peer scan alone, and how many crystals' {@code second()} marked their chunk for
     * saving (every crystal before #267: setChanged every second, which also told the comparator neighbours). Returns that count.
     */
    static int secondCost(GameTestHelper h, List<BlockEntity> crystals, RiftChannel ch) {
        try {
            var second = RiftCrystalTile.class.getDeclaredMethod("second", net.minecraft.server.level.ServerLevel.class);
            var peers = RiftCrystalTile.class.getDeclaredMethod("peers", net.minecraft.server.level.ServerLevel.class, RiftChannel.class);
            second.setAccessible(true);
            peers.setAccessible(true);
            var sl = h.getLevel();
            long[] secNs = new long[8], scanNs = new long[8];
            int marked = 0;
            for (int r = 0; r < 8; r++) {
                int m = 0;
                for (BlockEntity be : crystals) {
                    var chunk = sl.getChunkAt(be.getBlockPos());
                    chunk.tryMarkSaved();
                    long t0 = System.nanoTime();
                    second.invoke(be, sl);
                    secNs[r] += System.nanoTime() - t0;
                    if (chunk.isUnsaved()) m++;
                }
                long t0 = System.nanoTime();
                for (BlockEntity be : crystals) peers.invoke(be, sl, ch);
                scanNs[r] = System.nanoTime() - t0;
                marked = m;
            }
            long[] a = java.util.Arrays.copyOfRange(secNs, 1, 8), b = java.util.Arrays.copyOfRange(scanNs, 1, 8);
            java.util.Arrays.sort(a);
            java.util.Arrays.sort(b);
            note(String.format("DA-PERF rift_channel %d crystals: one second of every crystal %.3f ms (%.0f ns each), peer scan %.3f ms; "
                    + "%d of %d marked their chunk in the last round%n", crystals.size(), a[3] / 1e6, (double) a[3] / crystals.size(), b[3] / 1e6, marked, crystals.size()));
            return marked;
        } catch (ReflectiveOperationException e) {
            h.fail("could not reach RiftCrystalTile.second / peers: " + e);
            return -1;
        }
    }

    /**
     * 64 Weave I/Os (Drake) linked in a chain, so one network. The first one reads red from its east side, where a
     * redstone block comes and goes every 4 ticks; every I/O gives red out of its west side into a lamp.
     */
    static void weaveClock(GameTestHelper h) {
        floor(h);
        int red = DyeColor.RED.getId();
        List<BlockEntity> ios = new ArrayList<>();
        WeaveTile last = null;
        for (int i = 0; i < 64; i++) {
            BlockPos at = new BlockPos(2 + (i % 8) * 4, 1, 1 + (i / 8) * 4);
            h.setBlock(at, Weave.IOS.get(0).get());
            WeaveTile t = h.getBlockEntity(at, WeaveTile.class);
            h.setBlock(at.west(), Blocks.REDSTONE_LAMP);
            t.test().sideForTest(Direction.WEST, true, red);
            if (i == 0) t.test().sideForTest(Direction.EAST, false, red);
            if (last != null) last.test().linkForTest(t);
            last = t;
            ios.add(t);
        }
        BlockPos clock = new BlockPos(3, 1, 1);
        int[] tick = {0};
        long[] passes = new long[2], strands = new long[2];
        Map<String, List<BlockEntity>> groups = new LinkedHashMap<>();
        groups.put("weave_io", ios);
        run(h, "weave_clock", () -> groups, () -> {
            if (tick[0] == WARM) { // the count window starts
                passes[0] = dev.restjack.draconicascension.weave.WeaveNet.passes();
                strands[0] = dev.restjack.draconicascension.weave.WeaveStrands.computed();
            }
            if (tick[0] == WARM + COUNT) { // and ends
                passes[1] = dev.restjack.draconicascension.weave.WeaveNet.passes();
                strands[1] = dev.restjack.draconicascension.weave.WeaveStrands.computed();
            }
            if (tick[0]++ % 4 == 0) h.setBlock(clock, (tick[0] / 4) % 2 == 0 ? Blocks.AIR : Blocks.REDSTONE_BLOCK);
        }, w -> {
            long n = passes[1] - passes[0], flips = COUNT / 4;
            note(String.format("DA-PERF weave_clock: %d network passes for %d clock flips (%.1f a flip)%n", n, flips, (double) n / flips));
            // #223 guard: one pass for the flip, one when the lamps answer (64 before the fix); a little room for timing
            h.assertTrue(n <= flips * 3, "Weave network passes " + n + " for " + flips + " flips: members are recomputing one by one again");
            // #661 guard: nothing about the links or settings changes, so the link channels are not worked out again
            long s = strands[1] - strands[0];
            note(String.format("DA-PERF weave_clock: %d link-channel computations in the window%n", s));
            h.assertTrue(s == 0, "Weave link channels computed " + s + " times while only redstone levels changed");
        });
    }

    /**
     * #511: four formed Creative Crystal Quarries side by side in the chunk next to the box's whole chunk (F), each
     * mining F (three layers of cobblestone) at 12 blocks a second into a chest above a casing. Their numbers are set
     * on the blocks (no shared config). Guard: a working quarry sends few sync packets (the job's chunk and the state
     * are block synced, the rest goes only to an open screen).
     */
    static void quarryWorking(GameTestHelper h) {
        floor(h);
        var site = dev.restjack.draconicascension.quarry.QuarryGameTests.site(h);
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++)
                for (int y = 1; y <= 3; y++) h.setBlock(site.inF(x, y, z), Blocks.COBBLESTONE);
        List<BlockEntity> quarries = new ArrayList<>();
        for (int k = 0; k < 4; k++) {
            BlockPos c = site.controller().offset(0, 0, -7 + 4 * k);
            var at = new dev.restjack.draconicascension.quarry.QuarryGameTests.Site(site.f(), c, site.dir());
            var t = dev.restjack.draconicascension.quarry.QuarryGameTests.build(h, at, dev.restjack.draconicascension.quarry.QuarryMath.CREATIVE, true);
            t.testTuning = dev.restjack.draconicascension.quarry.QuarryGameTests.fast(12);
            h.setBlock(at.backCasing().above(), Blocks.CHEST);
            dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF(h, t, at, 1);
            quarries.add(t);
        }
        Map<String, List<BlockEntity>> groups = new LinkedHashMap<>();
        groups.put("quarry_controller", quarries);
        boolean[] started = {false};
        run(h, "quarry_working", () -> groups, () -> {
            if (started[0]) return;
            started[0] = true;
            for (BlockEntity be : quarries) ((dev.restjack.draconicascension.quarry.QuarryTile) be).start(null);
        }, w -> {
            long mined = quarries.stream().mapToLong(b -> ((dev.restjack.draconicascension.quarry.QuarryTile) b).mined.get()).sum();
            note(String.format("DA-PERF quarry_working: %d blocks mined by %d quarries%n", mined, quarries.size()));
            h.assertTrue(mined > 0, "the quarries mined nothing");
            double perSecond = w.syncPackets("quarry_controller") / (w.ticks() / 20.0) / w.tiles("quarry_controller");
            h.assertTrue(perSecond <= 5.0, "a working quarry sends " + perSecond + " sync packets a second");
        });
    }

    /**
     * #512: eight Chaotic Chrono Crystals, radius 2, each in its own 5 x 5 cell: ten furnaces smelting (the two outer
     * columns, on the floor) and eight sweet berry bushes on dirt round it. The cells don't touch, so no crystal takes
     * another's blocks. The crystals' own tick (timed) includes the furnaces' extra ticks and the extra random ticks.
     */
    static void chronoWorking(GameTestHelper h) {
        floor(h);
        List<BlockEntity> crystals = new ArrayList<>(), furnaces = new ArrayList<>();
        for (int row = 0; row < 2; row++)
            for (int col = 0; col < 4; col++) {
                BlockPos c = new BlockPos(3 + 6 * col, 2, 6 + 12 * row);
                for (int dx = -2; dx <= 2; dx++)
                    for (int dz = -2; dz <= 2; dz++) {
                        BlockPos p = c.offset(dx, -1, dz);
                        if (Math.abs(dx) == 2) {
                            h.setBlock(p, Blocks.FURNACE);
                            var f = h.getBlockEntity(p, net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.class);
                            f.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.RAW_IRON, 64));
                            f.setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COAL, 64));
                            furnaces.add(f);
                        } else {
                            h.setBlock(p, Blocks.DIRT);
                            if (dx != 0 || dz != 0) h.setBlock(p.above(), Blocks.SWEET_BERRY_BUSH);
                        }
                    }
                h.setBlock(c, dev.restjack.draconicascension.chrono.Chronos.block(3));
                var t = h.getBlockEntity(c, dev.restjack.draconicascension.chrono.ChronoTile.class);
                t.testSwitch = true;
                t.radius.set((byte) 2);
                t.opStorage.modifyEnergyStored(t.opStorage.getMaxOPStored());
                crystals.add(t);
            }
        Map<String, List<BlockEntity>> groups = new LinkedHashMap<>();
        groups.put("chrono_crystal", crystals);
        run(h, "chrono_working", () -> groups, null, w -> {
            int machines = 0, growing = 0;
            for (BlockEntity be : crystals) {
                var t = (dev.restjack.draconicascension.chrono.ChronoTile) be;
                machines += t.machinesForTest();
                growing += t.growthForTest();
                h.assertValueEqual(t.state(), dev.restjack.draconicascension.chrono.ChronoLogic.RUNNING, "every crystal runs");
            }
            int made = furnaces.stream().mapToInt(f -> ((net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity) f).getItem(2).getCount()).sum();
            note(String.format("DA-PERF chrono_working: %d crystals at 16x speed up %d furnaces and %d growing blocks; %d iron ingots made%n",
                    crystals.size(), machines, growing, made));
            h.assertValueEqual(machines, furnaces.size(), "every furnace is sped up");
            double perSecond = w.syncPackets("chrono_crystal") / (w.ticks() / 20.0) / w.tiles("chrono_crystal");
            h.assertTrue(perSecond <= 2.0, "a working Chrono Crystal sends " + perSecond + " sync packets a second");
        });
    }

    // ------------------------------------------------------------------ the runner

    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 32; x++) for (int z = 0; z < 32; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
    }

    /**
     * Warms up, counts for {@link #COUNT} ticks, times for {@link #TIME} ticks, writes the numbers and hands the
     * count window to {@code guard} (the per-fix checks).
     */
    static void run(GameTestHelper h, String label, Supplier<Map<String, List<BlockEntity>>> groups, Runnable eachTick,
            java.util.function.Consumer<PerfBench.Window> guard) {
        Runnable each = eachTick == null ? () -> {} : eachTick;
        BlockPos min = h.absolutePos(BlockPos.ZERO), max = h.absolutePos(new BlockPos(31, 3, 31));
        BlockPos lo = new BlockPos(Math.min(min.getX(), max.getX()), 0, Math.min(min.getZ(), max.getZ()));
        BlockPos hi = new BlockPos(Math.max(min.getX(), max.getX()), 0, Math.max(min.getZ(), max.getZ()));
        PerfBench.Window[] counted = new PerfBench.Window[1];
        h.startSequence()
                .thenExecuteFor(WARM, each)
                .thenExecute(() -> PerfBench.start(label, h.getLevel(), groups.get(), lo, hi))
                .thenExecuteFor(COUNT, each)
                .thenExecute(() -> counted[0] = PerfBench.stop())
                .thenExecute(() -> PerfBench.startTiming(label, h.getLevel(), groups.get(), lo, hi))
                .thenExecuteFor(TIME, () -> {
                    each.run();
                    PerfBench.timeTicks();
                })
                .thenExecute(() -> {
                    PerfBench.Window timed = PerfBench.stop();
                    h.assertTrue(counted[0] != null && timed != null, "another test took the perf bench (perf tests must run alone)");
                    report(counted[0], timed);
                    guard.accept(counted[0]);
                })
                .thenSucceed();
    }

    private static void report(PerfBench.Window c, PerfBench.Window t) {
        StringBuilder sb = new StringBuilder();
        double secs = c.ticks() / 20.0;
        sb.append(String.format("DA-PERF scene %s: %d ticks counted; level tick median %.3f ms, mean %.3f ms, max %.3f ms; server tick median %.3f ms, mean %.3f ms%n",
                c.label, c.ticks(), c.medianLevelMs(), c.meanLevelMs(), c.maxLevelMs(), c.medianServerMs(), c.meanServerMs()));
        sb.append(String.format("DA-PERF %s total: %d sync packets/s, %d block updates/s%n", c.label,
                Math.round(c.totalSync() / secs), Math.round(c.totalUpdates() / secs)));
        for (String g : c.groups.keySet()) {
            int n = c.tiles(g);
            sb.append(String.format("DA-PERF %s | %s | tiles %d | tick %.0f ns/tile | sync %.2f /tile/s | updates %.2f /tile/s%n",
                    c.label, g, n, t.tickNs(g), c.syncPackets(g) / secs / n, c.blockUpdates(g) / secs / n));
        }
        note(sb.toString());
    }

    /** One more result line for the log and {@code da-perf.txt}. */
    static void note(String text) {
        DraconicAscension.LOG.info("\n{}", text);
        try {
            Files.writeString(Path.of("da-perf.txt"), text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            DraconicAscension.LOG.warn("could not write da-perf.txt: {}", e.toString());
        }
    }
}
