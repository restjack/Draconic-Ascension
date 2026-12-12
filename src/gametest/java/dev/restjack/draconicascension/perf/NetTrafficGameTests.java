package dev.restjack.draconicascension.perf;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.bench.PerfPlan;
import dev.restjack.draconicascension.generator.CompactGeneratorTile;
import dev.restjack.draconicascension.repair.RepairStationTile;
import dev.restjack.draconicascension.showcase.DevShowcase;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * #448: what DA blocks send to players. Each server kind of the per-kind bench ({@link PerfPlan}, the 200-of-each
 * world) is built here {@link #UNITS} times, left to settle, then counted for {@link #COUNT} ticks with
 * {@link PerfBench}: tile sync packets and block updates (to everyone who has the chunk) and screen syncs (to a player
 * with that block's screen open), packets and bytes. Some kinds are then set to work (fuel, a damaged tool) and
 * counted again. One table row per kind goes to the log and {@code da-perf.txt} ("DA-NET"); the budget is checked.
 */
public final class NetTrafficGameTests {
    private NetTrafficGameTests() {}

    static final int UNITS = 20, WARM = 40, COUNT = 100;

    /**
     * The budget (#448), per unit: idle, nothing changes, so nothing is sent; a block that shows a live value (a clock,
     * a gauge) may send one small packet a second. Working: at most 2 packets and 100 bytes a second, unless what it
     * shows moves faster. A screen open: at most 2 KB a second.
     */
    static final double IDLE_PACKETS = 1.0, IDLE_BYTES = 40, WORK_PACKETS = 2.0, WORK_BYTES = 100, SCREEN_BYTES = 2048;

    /** Kinds that also run a working count, and how they are set to work. */
    static final Map<String, Consumer<BlockEntity>> WORK = work();

    private static Map<String, Consumer<BlockEntity>> work() {
        Map<String, Consumer<BlockEntity>> m = new LinkedHashMap<>();
        m.put("compact_generators", be -> {
            if (be instanceof CompactGeneratorTile g) g.items.setStackInSlot(0, new ItemStack(Items.COAL, 64));
        });
        m.put("repair_stations", be -> {
            if (be instanceof RepairStationTile r) {
                r.energy.modifyEnergyStored(r.energy.getMaxOPStored() - r.energy.getOPStored());
                ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
                sword.setDamageValue(2000);
                r.items.setStackInSlot(0, sword);
            }
        });
        return m;
    }

    public static List<DAGameTests.Test> tests() {
        int kinds = kinds().size(), steps = kinds * (WARM + COUNT + 4) + WORK.size() * (WARM + COUNT + 4);
        return List.of(new DAGameTests.Test("perf_net_traffic", DAGameTests.AIR_40x12x30, steps + 100, NetTrafficGameTests::run),
                new DAGameTests.Test("net_monitor_last_seen_sent_once", DAGameTests.AIR_5x4x5, 400, NetTrafficGameTests::monitorLastSeen),
                new DAGameTests.Test("perf_net_flappers", DAGameTests.AIR_40x12x30, 4 * (FLAP + 15) + 100, NetTrafficGameTests::flappers),
                new DAGameTests.Test("net_grinder_strike_near_only", DAGameTests.AIR_5x4x5, 100, NetTrafficGameTests::grinderNear));
    }

    /** The server kinds that place blocks (not the empty baseline, not the client-only lance beams). */
    static List<PerfPlan.Kind> kinds() {
        return PerfPlan.kinds().stream().filter(k -> k.server() && !k.variants().isEmpty()).toList();
    }

    /** One kind built in the test plot: its blocks and its block entities. */
    record Built(PerfPlan.Kind kind, List<BlockPos> blocks, List<BlockEntity> tiles) {}

    /** One row of the table. */
    record Row(String kind, int units, int tiles, PerfBench.Window idle, PerfBench.Window work) {}

    static void run(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 0; x < 40; x++) for (int z = 0; z < 30; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "da-test-net"));
        BlockPos min = h.absolutePos(BlockPos.ZERO), max = h.absolutePos(new BlockPos(39, 11, 29));
        BlockPos lo = new BlockPos(Math.min(min.getX(), max.getX()), 0, Math.min(min.getZ(), max.getZ()));
        BlockPos hi = new BlockPos(Math.max(min.getX(), max.getX()), 0, Math.max(min.getZ(), max.getZ()));
        List<Row> rows = new ArrayList<>();
        GameTestSequence seq = h.startSequence();
        for (PerfPlan.Kind k : kinds()) {
            Built[] b = new Built[1];
            PerfBench.Window[] idle = new PerfBench.Window[1], work = new PerfBench.Window[1];
            // a bound kind (Rift channel, Weave links) is working from the start: its one count is a working count
            boolean bound = k.work() == PerfPlan.Work.BIND;
            seq.thenExecute(() -> b[0] = build(h, k, player))
                    .thenIdle(WARM)
                    .thenExecute(() -> start(h, b[0], lo, hi, bound ? "work" : "idle"))
                    .thenIdle(COUNT)
                    .thenExecute(() -> (bound ? work : idle)[0] = PerfBench.stop());
            Consumer<BlockEntity> setUp = WORK.get(k.name());
            if (setUp != null) {
                seq.thenExecute(() -> b[0].tiles().forEach(setUp))
                        .thenIdle(WARM)
                        .thenExecute(() -> start(h, b[0], lo, hi, "work"))
                        .thenIdle(COUNT)
                        .thenExecute(() -> work[0] = PerfBench.stop());
            }
            seq.thenExecute(() -> {
                h.assertTrue((idle[0] != null || bound) && (setUp == null && !bound || work[0] != null), "another test took the perf bench (perf tests must run alone)");
                rows.add(new Row(k.name(), UNITS, b[0].tiles().size(), idle[0], work[0]));
                for (int i = b[0].blocks().size() - 1; i >= 0; i--)
                    level.setBlock(b[0].blocks().get(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            });
        }
        seq.thenExecute(() -> report(h, rows)).thenSucceed();
    }

    /** {@link #UNITS} units of the kind on a grid of 5 by 4 at its spacing, bound like the bench world when it binds. */
    static Built build(GameTestHelper h, PerfPlan.Kind k, FakePlayer player) {
        ServerLevel level = h.getLevel();
        var src = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput();
        int s = Math.max(2, k.spacing());
        List<BlockPos> blocks = new ArrayList<>();
        for (int i = 0; i < UNITS; i++) {
            BlockPos at = h.absolutePos(new BlockPos(2 + (i % 5) * s, 1, 2 + (i / 5) * s));
            for (PerfPlan.Part p : k.unit(i)) {
                BlockPos q = at.offset(p.dx(), p.dy(), p.dz());
                String line = "setblock " + q.getX() + " " + q.getY() + " " + q.getZ() + " " + p.block();
                try {
                    level.getServer().getCommands().getDispatcher().execute(line, src);
                } catch (Exception e) {
                    h.fail(k.name() + ": " + line + ": " + e.getMessage());
                }
                blocks.add(q);
            }
        }
        if (k.work() == PerfPlan.Work.BIND) {
            BlockPos a = blocks.getFirst(), c = blocks.getFirst();
            for (BlockPos q : blocks) {
                a = new BlockPos(Math.min(a.getX(), q.getX()), Math.min(a.getY(), q.getY()), Math.min(a.getZ(), q.getZ()));
                c = new BlockPos(Math.max(c.getX(), q.getX()), Math.max(c.getY(), q.getY()), Math.max(c.getZ(), q.getZ()));
            }
            DevShowcase.bind(level, a, c, player);
        }
        List<BlockEntity> tiles = new ArrayList<>();
        for (BlockPos q : blocks) {
            BlockEntity be = level.getBlockEntity(q);
            if (be != null) tiles.add(be);
        }
        return new Built(k, blocks, tiles);
    }

    private static void start(GameTestHelper h, Built b, BlockPos lo, BlockPos hi, String what) {
        Map<String, List<BlockEntity>> groups = new LinkedHashMap<>();
        groups.put(b.kind().name(), b.tiles());
        PerfBench.Window w = PerfBench.start("net_" + b.kind().name() + "_" + what, h.getLevel(), groups, lo, hi);
        for (BlockPos q : b.blocks()) w.watch(b.kind().name(), q);
    }

    /** Per unit and second: {packets, bytes, screen packets, screen bytes}. */
    static double[] rates(PerfBench.Window w, String kind, int units) {
        double per = w.ticks() / 20.0 * units;
        return new double[]{(w.syncPackets(kind) + w.blockUpdates(kind)) / per, (w.syncBytes(kind) + w.updateBytes(kind)) / per,
                w.screenPackets(kind) / per, w.screenBytes(kind) / per};
    }

    private static void report(GameTestHelper h, List<Row> rows) {
        StringBuilder sb = new StringBuilder("DA-NET #448: per unit and second; 200 units = the bench world's count of the kind\n");
        sb.append("DA-NET | kind | tiles/unit | idle packets/s | idle B/s | work packets/s | work B/s | screen open B/s | 200 units KB/s (idle / work) | busiest screen value\n");
        List<String> over = new ArrayList<>();
        for (Row r : rows) {
            double[] i = r.idle() == null ? null : rates(r.idle(), r.kind(), r.units());
            double[] w = r.work() == null ? null : rates(r.work(), r.kind(), r.units());
            double screen = Math.max(i == null ? 0 : i[3], w == null ? 0 : w[3]) * r.units() / Math.max(1, r.tiles()); // one open screen = one tile
            String busiest = (r.work() != null ? r.work() : r.idle()).busiestScreenValue(r.kind());
            sb.append(String.format("DA-NET | %s | %.1f | %s | %s | %s | %s | %.0f | %s / %s | %s%n", r.kind(), (double) r.tiles() / r.units(),
                    i == null ? "-" : String.format("%.2f", i[0]), i == null ? "-" : String.format("%.1f", i[1]), w == null ? "-" : String.format("%.2f", w[0]), w == null ? "-" : String.format("%.1f", w[1]), screen,
                    i == null ? "-" : String.format("%.2f", i[1] * 200 / 1024), w == null ? "-" : String.format("%.2f", w[1] * 200 / 1024), busiest.isEmpty() ? "-" : busiest));
            if (i != null && (i[0] > IDLE_PACKETS || i[1] > IDLE_BYTES)) over.add(r.kind() + " idle " + String.format("%.2f packets/s, %.1f B/s", i[0], i[1]));
            if (w != null && (w[0] > WORK_PACKETS || w[1] > WORK_BYTES)) over.add(r.kind() + " working " + String.format("%.2f packets/s, %.1f B/s", w[0], w[1]));
            if (screen > SCREEN_BYTES) over.add(r.kind() + " screen open " + String.format("%.0f B/s", screen));
            // #462: these screens get their energy store every 4 ticks (was every tick: 1022 and 1290 B/s)
            if (SCREEN_CAPS_EVERY_FEW.contains(r.kind()) && screen > 1000) over.add(r.kind() + " screen open " + String.format("%.0f B/s (#462: energy every 4 ticks)", screen));
        }
        sb.append("DA-NET over the budget: ").append(over.isEmpty() ? "none" : String.join("; ", over)).append('\n');
        PerfGameTests.note(sb.toString());
        List<String> unexpected = over.stream().filter(o -> KNOWN_OVER.stream().noneMatch(o::startsWith)).toList();
        h.assertTrue(unexpected.isEmpty(), "over the #448 network budget: " + unexpected);
    }

    /**
     * #448 fix: a Crystal Network Monitor watching a loaded core no longer sends "last seen" every second (it is shown
     * only when the core is not loaded). While the core is read the shown time stays put; once the core is gone it
     * becomes the saved last-seen time, so the screen says "last seen ... ago" as before.
     */
    static void monitorLastSeen(GameTestHelper h) {
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "da-test-seen"));
        BlockPos at = new BlockPos(1, 1, 1), core = new BlockPos(3, 1, 3);
        h.setBlock(at, dev.restjack.draconicascension.DAContent.CORE_MONITOR.get());
        var m = h.getBlockEntity(at, dev.restjack.draconicascension.monitor.TileCoreMonitor.class);
        h.setBlock(core, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                net.minecraft.resources.Identifier.parse("draconicascension:drake_compact_energy_core")));
        m.linkScreen(net.minecraft.core.GlobalPos.of(h.getLevel().dimension(), h.absolutePos(core)), p);
        h.assertTrue(!m.switchedOff(), "a monitor linked to a Compact Energy Core watches it whatever Draconic's coreMonitor switch says");
        long[] shown = new long[1], seen = new long[1];
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(m.loaded.get() && m.lastSeen.get() > 0, "the monitor never read the core"))
                .thenExecute(() -> {
                    shown[0] = m.seenShown.get();
                    seen[0] = m.lastSeen.get();
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    h.assertTrue(m.lastSeen.get() > seen[0], "last seen is still kept up to date (saved)");
                    h.assertValueEqual(m.seenShown.get(), shown[0], "the shown time, not sent while the core is read");
                    h.setBlock(core, Blocks.AIR);
                })
                .thenWaitUntil(() -> h.assertTrue(!m.loaded.get(), "the monitor never saw the core go"))
                .thenExecute(() -> h.assertValueEqual(m.seenShown.get(), m.lastSeen.get(), "the shown time once the core is gone"))
                .thenSucceed();
    }

    /** #462: kinds whose open screen gets the energy store every few ticks ({@link dev.restjack.draconicascension.ScreenCapRate}). */
    static final List<String> SCREEN_CAPS_EVERY_FEW = List.of("solar_crystals", "repair_stations");

    /** #462: ticks of each flapper count in {@link #flappers}. */
    static final int FLAP = 60;

    /**
     * #462: blocks that can change state every tick send one small value, not a block update with the whole block
     * entity: Field Crystals on a redstone clock (stopped by redstone, then not), Weave I/Os whose lever is flipped every
     * few ticks (the jewels light and go out), and Compact Generators at a full buffer that something draws from now
     * and then (they stay lit instead of flipping their lit block state). Rift Crystals send their HUD (status and
     * flow) as one small value too. Each count goes to the log as "DA-NET #462 flapper".
     */
    static void flappers(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 0; x < 40; x++) for (int z = 0; z < 30; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "da-test-flap"));
        BlockPos min = h.absolutePos(BlockPos.ZERO), max = h.absolutePos(new BlockPos(39, 11, 29));
        BlockPos lo = new BlockPos(Math.min(min.getX(), max.getX()), 0, Math.min(min.getZ(), max.getZ()));
        BlockPos hi = new BlockPos(Math.max(min.getX(), max.getX()), 0, Math.max(min.getZ(), max.getZ()));
        Map<String, PerfPlan.Kind> byName = new LinkedHashMap<>();
        for (PerfPlan.Kind k : kinds()) byName.put(k.name(), k);
        GameTestSequence seq = h.startSequence();
        // Field Crystals: run only with a signal; a redstone block under each comes and goes every 3 ticks
        flap(h, seq, byName.get("field_crystals"), player, lo, hi, b -> b.tiles().forEach(be -> {
            CompoundTag t = new CompoundTag();
            t.putInt("fc_red", dev.restjack.draconicascension.fieldcrystal.FieldLogic.RS_NEED_SIGNAL);
            ((dev.restjack.draconicascension.fieldcrystal.FieldCrystalTile) be).readExtraNBT(t);
        }), (b, tick) -> {
            if (tick % 3 == 0) for (BlockEntity be : b.tiles())
                level.setBlock(be.getBlockPos().below(), (tick / 3) % 2 == 0 ? Blocks.REDSTONE_BLOCK.defaultBlockState() : Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        }, (b, w) -> {
            h.assertValueEqual(w.blockUpdates("field_crystals"), 0L, "Field Crystal block updates on a redstone clock (#462: one small value instead)");
            h.assertTrue(w.syncPackets("field_crystals") >= b.tiles().size() * 10L, "the redstone stop still reaches the client: " + w.syncPackets("field_crystals"));
        });
        // Weave: the levers flip every 4 ticks, so the I/Os' red channel goes on and off
        flap(h, seq, byName.get("weave"), player, lo, hi, b -> {}, (b, tick) -> {
            if (tick % 4 != 0) return;
            for (BlockPos q : b.blocks()) {
                var st = level.getBlockState(q);
                if (st.getBlock() instanceof net.minecraft.world.level.block.LeverBlock)
                    level.setBlock(q, st.setValue(net.minecraft.world.level.block.LeverBlock.POWERED, (tick / 4) % 2 == 1), Block.UPDATE_ALL);
            }
        }, (b, w) -> {
            h.assertValueEqual(w.blockUpdates("weave"), 0L, "Weave block updates when the jewels light and go out (#462: one small value instead)");
            h.assertTrue(w.syncPackets("weave") > 0, "the lit colours still reach the client");
        });
        // Compact Generators: full, with coal; 1000 OP drawn every 3 ticks, so each makes OP one tick in three
        flap(h, seq, byName.get("compact_generators"), player, lo, hi, b -> b.tiles().forEach(be -> {
            CompactGeneratorTile g = (CompactGeneratorTile) be;
            g.items.setStackInSlot(0, new ItemStack(Items.COAL, 64));
            g.opStorage.modifyEnergyStored(g.opStorage.getMaxOPStored() - g.opStorage.getOPStored());
        }), (b, tick) -> {
            if (tick % 3 == 0) for (BlockEntity be : b.tiles()) ((CompactGeneratorTile) be).opStorage.modifyEnergyStored(-1000);
        }, (b, w) -> h.assertTrue(w.blockUpdates("compact_generators") <= b.tiles().size(),
                "a Compact Generator drawn from now and then stays lit (#462: was a lit flip every few ticks): " + w.blockUpdates("compact_generators") + " block updates"));
        // Rift Crystals on the bench channel: the HUD (status and flow) goes as its own small value, not the block entity
        flap(h, seq, byName.get("rift_crystals"), player, lo, hi, b -> {}, (b, tick) -> {}, (b, w) -> {
            for (BlockEntity be : b.tiles()) {
                String hud = ((dev.restjack.draconicascension.rift.RiftCrystalTile) be).hudSync();
                h.assertTrue(hud.split("\\|", 5).length == 5, "the Rift Crystal's HUD value is sent: '" + hud + "'");
            }
            h.assertTrue(w.syncPackets("rift_crystals") == 0 || w.syncBytes("rift_crystals") / w.syncPackets("rift_crystals") < 120,
                    "Rift Crystal sync packets are small: " + w.syncBytes("rift_crystals") + " B in " + w.syncPackets("rift_crystals"));
        });
        seq.thenSucceed();
    }

    private interface Flip { void at(Built b, int tick); }

    private interface Check { void of(Built b, PerfBench.Window w); }

    /** One flapper: build, set up, settle, then count {@link #FLAP} ticks of flips at the tiles only (not the levers). */
    private static void flap(GameTestHelper h, GameTestSequence seq, PerfPlan.Kind k, FakePlayer player, BlockPos lo, BlockPos hi,
                             Consumer<Built> setUp, Flip flip, Check check) {
        Built[] b = new Built[1];
        PerfBench.Window[] w = new PerfBench.Window[1];
        int[] tick = {0};
        seq.thenExecute(() -> {
                    b[0] = build(h, k, player);
                    setUp.accept(b[0]);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    Map<String, List<BlockEntity>> groups = new LinkedHashMap<>();
                    groups.put(k.name(), b[0].tiles());
                    w[0] = PerfBench.start("net_flap_" + k.name(), h.getLevel(), groups, lo, hi);
                    tick[0] = 0;
                })
                .thenExecuteFor(FLAP, () -> flip.at(b[0], tick[0]++))
                .thenExecute(() -> {
                    PerfBench.Window got = PerfBench.stop();
                    h.assertTrue(got == w[0], "another test took the perf bench (perf tests must run alone)");
                    int whole = PerfBench.BLOCK_UPDATE + PerfBench.blockEntityBytes(b[0].tiles().getFirst()); // what one block update with the block entity costs
                    PerfGameTests.note(String.format("DA-NET #462 flapper %s: %d block updates (%d B), %d sync packets (%d B) in %d ticks, %d tiles; one block update with the block entity: %d B%n",
                            k.name(), got.blockUpdates(k.name()), got.updateBytes(k.name()), got.syncPackets(k.name()), got.syncBytes(k.name()), got.ticks(), b[0].tiles().size(), whole));
                    check.of(b[0], got);
                    for (int i = b[0].blocks().size() - 1; i >= 0; i--)
                        h.getLevel().setBlock(b[0].blocks().get(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    int floor = h.absolutePos(BlockPos.ZERO).getY(); // the Field Crystals' redstone blocks back to the stone floor
                    for (BlockEntity be : b[0].tiles())
                        if (be.getBlockPos().getY() - 1 == floor) h.getLevel().setBlock(be.getBlockPos().below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                });
    }

    /** #462: a Mob Grinder's strike animation goes only to players close enough to see it (64 blocks), not to the whole chunk's watchers. */
    static void grinderNear(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(2, 1, 2));
        FakePlayer near = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "da-test-near"));
        FakePlayer far = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "da-test-far"));
        near.setPos(at.getX() + 20, at.getY(), at.getZ());
        far.setPos(at.getX() + 100, at.getY(), at.getZ());
        List<net.minecraft.server.level.ServerPlayer> got = dev.restjack.draconicascension.grinder.MobGrinderTile.strikeWatchers(List.of(near, far), at);
        h.assertTrue(got.size() == 1 && got.getFirst() == near, "only the near player gets the strike: " + got.size());
        h.succeed();
    }

    /**
     * Over the budget on purpose or with a follow-up issue (docs/BENCH.md, "Network traffic (#448)"), as "kind idle",
     * "kind working" or "kind screen". Powered statues: the jaw opens and shuts every 10 ticks, a visible animation
     * (2 block updates of 14 bytes a second).
     */
    static final List<String> KNOWN_OVER = List.of("statues_powered idle");
}
