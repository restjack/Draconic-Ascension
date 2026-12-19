package dev.restjack.draconicascension.perf;

import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.datamanager.IManagedData;
import com.brandon3055.draconicevolution.blocks.energynet.rendering.ENetFXHandler;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase;
import com.brandon3055.draconicevolution.blocks.reactor.tileentity.TileReactorCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyPylon;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileGenerator;
import com.brandon3055.draconicevolution.network.CrystalUpdateBatcher;
import com.brandon3055.draconicevolution.network.DraconicNetwork;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.bench.DePlan;
import dev.restjack.draconicascension.bench.PerfPlan;
import dev.restjack.draconicascension.bench.PerfWorld;
import dev.restjack.draconicascension.showcase.DevShowcase;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

/**
 * #518: every Draconic Evolution kind of the perf bench ({@link DePlan}) built as the benches build it
 * ({@link PerfWorld#place}, {@link PerfWorld#bind}, {@link PerfWorld#work}) far from the other tests: no setblock line
 * fails and every unit is ready or at work. Then it is measured like DA's blocks ({@link PerfBench}: sync packets and
 * block updates for {@link #COUNT} ticks, each tile's own tick for {@link #TIME} ticks) plus what PerfBench cannot
 * see: Draconic's crystal effect updates ({@code CrystalUpdateBatcher}, every 10 ticks to each player near the crystal),
 * found by watching each crystal's server effect handler. Then it is cleared: nothing is left in its box, no item
 * dropped. One block of lines per kind goes to the log and {@code da-perf.txt} ("DA-DE"). Measure only: no budget.
 */
public final class DeBenchGameTests {
    private DeBenchGameTests() {}

    static final int WARM = 40, COUNT = 100, TIME = 40;
    /** Where the scenes are built (chunks), far from the test grid and the quarry test (#591); force-loaded for the test. */
    static final int CX = 31_000, CZ = 31_000;

    public static List<DAGameTests.Test> tests() {
        int ticks = kinds().size() * (WARM + COUNT + TIME + 12) + 200;
        return List.of(new DAGameTests.Test("perf_de_scenes", DAGameTests.AIR_5x4x5, ticks, DeBenchGameTests::run));
    }

    /** Every Draconic kind, the client-only side-by-side scene too (it must build and clear as well). */
    static List<PerfPlan.Kind> kinds() {
        return PerfPlan.kinds().stream().filter(k -> k.work() == PerfPlan.Work.DE).toList();
    }

    static void run(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "da-test-de"));
        int x0 = CX << 4, z0 = CZ << 4;
        List<long[]> forced = new ArrayList<>();
        int[] all = null;
        for (PerfPlan.Kind k : kinds()) {
            int[] b = PerfPlan.box(k);
            if (all == null) all = b.clone();
            else for (int i = 0; i < 6; i++) all[i] = i < 3 ? Math.min(all[i], b[i]) : Math.max(all[i], b[i]);
        }
        int[] area = all;
        BlockPos[] origin = new BlockPos[1];
        GameTestSequence seq = h.startSequence().thenExecute(() -> {
            for (int cx = (x0 + area[0] - 16) >> 4; cx <= (x0 + area[3] + 16) >> 4; cx++)
                for (int cz = (z0 + area[2] - 16) >> 4; cz <= (z0 + area[5] + 16) >> 4; cz++) {
                    level.setChunkForced(cx, cz, true);
                    level.getChunk(cx, cz);
                    forced.add(new long[]{cx, cz});
                }
            origin[0] = new BlockPos(x0, level.getHeight(Heightmap.Types.WORLD_SURFACE, x0, z0), z0);
        });
        StringBuilder out = new StringBuilder("DA-DE #518: Draconic Evolution scenes of the perf bench, per tile and second; "
                + "crystal effects per player near the crystals\n");
        for (PerfPlan.Kind k : kinds()) scene(h, seq, k, player, origin, out);
        seq.thenExecute(() -> {
            for (long[] c : forced) level.setChunkForced((int) c[0], (int) c[1], false);
            PerfGameTests.note(out.toString());
        }).thenSucceed();
    }

    private static void scene(GameTestHelper h, GameTestSequence seq, PerfPlan.Kind k, FakePlayer player, BlockPos[] origin, StringBuilder out) {
        ServerLevel level = h.getLevel();
        DePlan.Scene s = DePlan.scene(k);
        int[] b = PerfPlan.box(k);
        BlockPos[] box = new BlockPos[2];
        Map<String, List<BlockEntity>> groups = new LinkedHashMap<>();
        Crystals fx = new Crystals();
        Synced synced = new Synced();
        Map<String, List<BlockPos>> still = new LinkedHashMap<>();
        PerfBench.Window[] counted = new PerfBench.Window[1];
        int[] atWork = {0};
        seq.thenExecute(() -> {
                    box[0] = origin[0].offset(b[0], b[1], b[2]);
                    box[1] = origin[0].offset(b[3], b[4], b[5]);
                    h.assertValueEqual(PerfWorld.place(level, k, origin[0]), 0, k.name() + ": setblock lines that failed");
                    h.assertValueEqual(PerfWorld.present(level, k, origin[0]), PerfPlan.layout(k).size(), k.name() + ": blocks in place");
                    PerfWorld.bind(level, k, origin[0], player);
                    atWork[0] = PerfWorld.work(level, k, origin[0]);
                    h.assertValueEqual(atWork[0], s.units(), k.name() + ": units " + (s.working() ? "at work" : "ready") + " after the build");
                })
                .thenIdle(WARM)
                .thenExecute(() -> {
                    groups.clear();
                    still.clear();
                    // a block entity with no ticker never sends its dirty values on a tick: its own row, block updates only
                    for (BlockEntity be : DevShowcase.tiles(level, box[0], box[1])) {
                        if (ticks(level, be)) groups.computeIfAbsent(group(be), x -> new ArrayList<>()).add(be);
                        else still.computeIfAbsent(group(be) + " (no tick)", x -> new ArrayList<>()).add(be.getBlockPos());
                    }
                    for (String g : still.keySet()) groups.put(g, List.of());
                    PerfBench.Window w = PerfBench.start("de_" + k.name(), level, groups, box[0], box[1]);
                    still.forEach((g, l) -> l.forEach(q -> w.watch(g, q)));
                })
                .thenExecuteFor(COUNT, () -> {
                    fx.sample(groups);
                    synced.sample(groups);
                })
                .thenExecute(() -> {
                    counted[0] = PerfBench.stop();
                    PerfBench.startTiming("de_" + k.name() + "_time", level, groups, box[0], box[1]);
                })
                .thenExecuteFor(TIME, PerfBench::timeTicks)
                .thenExecute(() -> {
                    PerfBench.Window timed = PerfBench.stop();
                    h.assertTrue(counted[0] != null && timed != null, "another test took the perf bench (perf tests must run alone)");
                    String state = state(level, s, groups);
                    report(out, k, s, counted[0], timed, fx, synced, state, still);
                    if ((s.type() == DePlan.Type.CRYSTALS || s.type() == DePlan.Type.DE_SIDE) && s.working())
                        h.assertTrue(fx.entries > 0, k.name() + ": no crystal effect update in a working network (no energy flowing?)");
                    if (s.type() == DePlan.Type.REACTOR && s.working())
                        h.assertTrue(state.contains("RUNNING"), k.name() + ": the reactor stopped running: " + state);
                    if (s.type() == DePlan.Type.GENERATORS_PLAIN) // the capacitor under each takes what it makes
                        h.assertTrue(state.contains(s.units() + " of " + s.units() + " generators active"), k.name() + ": generators stopped: " + state);
                    PerfWorld.clear(level, k, origin[0]);
                    for (BlockPos p : BlockPos.betweenClosed(box[0], box[1]))
                        h.assertTrue(level.getBlockState(p).isAir(), k.name() + ": left after the clear at " + p.subtract(origin[0]) + ": " + level.getBlockState(p));
                    List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, new AABB(box[0].getX(), box[0].getY(), box[0].getZ(),
                            box[1].getX() + 1, box[1].getY() + 1, box[1].getZ() + 1).inflate(3));
                    h.assertTrue(items.isEmpty(), k.name() + ": items dropped by the clear: " + items);
                });
    }

    /** A tile's row: the block's id path (Draconic's own), or "da:" and the path for DA's sources, sinks and Rift Crystals. */
    static String group(BlockEntity be) {
        Identifier id = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());
        return id.getNamespace().equals("draconicevolution") ? id.getPath() : "da:" + id.getPath();
    }

    /** What the scene's main tiles say after the counts: the reactor's state and numbers, the core's fill, crafts, lit generators. */
    static String state(ServerLevel level, DePlan.Scene s, Map<String, List<BlockEntity>> groups) {
        List<String> out = new ArrayList<>();
        for (List<BlockEntity> l : groups.values())
            for (BlockEntity be : l) {
                if (be instanceof TileReactorCore r)
                    out.add(String.format("reactor %s, %.0f C, field %.0f%%, saturation %.0f%%", r.reactorState.get(), r.temperature.get(),
                            100 * r.shieldCharge.get() / Math.max(1, r.maxShieldCharge.get()), 100.0 * r.saturation.get() / Math.max(1, r.maxSaturation.get())));
                else if (be instanceof TileEnergyCore c) out.add(String.format("core tier %d active %s, %.1f%% full", c.tier.get(), c.active.get(), 100 * c.fillPercent.get()));
                else if (be instanceof TileEnergyPylon p) out.add("pylon " + p.ioMode.get() + " " + p.lastTickRate() + " OP/t");
                else if (be instanceof TileFusionCraftingCore f)
                    out.add("fusion " + f.getFusionState() + (f.isCrafting() ? " crafting " + Math.round(100 * f.progress.get()) + "%" : "")
                            + (f.getOutputStack().isEmpty() ? "" : " made " + f.getOutputStack().getCount()));
            }
        List<BlockEntity> gens = groups.getOrDefault("generator", List.of());
        if (!gens.isEmpty()) out.add(gens.stream().filter(be -> ((TileGenerator) be).active.get()).count() + " of " + gens.size() + " generators active");
        List<BlockEntity> crystals = new ArrayList<>();
        for (List<BlockEntity> l : groups.values()) for (BlockEntity be : l) if (be instanceof TileCrystalBase) crystals.add(be);
        if (!crystals.isEmpty()) {
            long stored = 0;
            for (BlockEntity be : crystals) stored += ((TileCrystalBase) be).getEnergyStored();
            out.add(crystals.size() + " crystals hold " + stored + " OP");
        }
        return String.join("; ", out);
    }

    /** True when the block entity has a ticker in this world (Draconic's injectors and structure blocks have none). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static boolean ticks(ServerLevel level, BlockEntity be) {
        return be.getBlockState().getTicker(level, (net.minecraft.world.level.block.entity.BlockEntityType) be.getType()) != null;
    }

    private static void report(StringBuilder sb, PerfPlan.Kind k, DePlan.Scene s, PerfBench.Window c, PerfBench.Window t, Crystals fx, Synced synced,
                               String state, Map<String, List<BlockPos>> still) {
        double secs = c.ticks() / 20.0;
        sb.append(String.format("DA-DE %s: %d units; level tick median %.3f ms, mean %.3f ms, max %.3f ms; server tick median %.3f ms; "
                        + "all tiles: %.0f sync packets/s (%.0f B/s), %.1f block updates/s (%.0f B/s); state: %s%n", k.name(), s.units(),
                c.medianLevelMs(), c.meanLevelMs(), c.maxLevelMs(), c.medianServerMs(), c.totalSync() / secs, bytes(c, true) / secs,
                c.totalUpdates() / secs, bytes(c, false) / secs, state.isEmpty() ? "-" : state));
        if (fx.crystals > 0)
            sb.append(String.format("DA-DE %s crystal effects: %d crystals, %.1f updates/s in %.1f packets/s, %.0f B/s to each player near them%n",
                    k.name(), fx.crystals, fx.entries / secs, fx.packets / secs, fx.bytes / secs));
        for (String g : c.groups.keySet()) {
            if (still.containsKey(g)) {
                int n = still.get(g).size();
                sb.append(String.format("DA-DE %s | %s | tiles %d | no tick | updates %.3f /tile/s, %.1f B/tile/s%n", k.name(), g, n,
                        c.blockUpdates(g) / secs / n, c.updateBytes(g) / secs / n));
                continue;
            }
            int n = c.tiles(g);
            sb.append(String.format("DA-DE %s | %s | tiles %d | tick %.0f ns/tile | sync %.2f /tile/s, %.1f B/tile/s | updates %.3f /tile/s, %.1f B/tile/s"
                            + " | screen open %.0f B/s | busiest synced: %s%n", k.name(), g, n, t.tickNs(g), c.syncPackets(g) / secs / n,
                    c.syncBytes(g) / secs / n, c.blockUpdates(g) / secs / n, c.updateBytes(g) / secs / n, c.screenBytes(g) / secs / n, synced.busiest(g, secs * n)));
        }
    }

    private static long bytes(PerfBench.Window w, boolean sync) {
        long sum = 0;
        for (String g : w.groups.keySet()) sum += sync ? w.syncBytes(g) : w.updateBytes(g);
        return sum;
    }

    /** Tile-synced values dirty at each count, per row and value name (which value makes the sync packets). */
    static final class Synced {
        final Map<String, Map<String, Long>> byName = new HashMap<>();

        void sample(Map<String, List<BlockEntity>> groups) {
            for (var g : groups.entrySet())
                for (BlockEntity be : g.getValue()) {
                    if (!(be instanceof TileBCore t) || t.isRemoved()) continue;
                    for (int i = 0; i < 256; i++) {
                        IManagedData d = t.getDataManager().getDataByIndex(i);
                        if (d == null) break;
                        if (d.flags().syncTile && d.isDirty(false)) byName.computeIfAbsent(g.getKey(), x -> new TreeMap<>()).merge(d.getName(), 1L, Long::sum);
                    }
                }
        }

        /** The three busiest values of a row, per tile and second. */
        String busiest(String group, double tileSeconds) {
            Map<String, Long> m = byName.get(group);
            if (m == null || m.isEmpty()) return "-";
            return m.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(3)
                    .map(e -> String.format("%s %.2f/s", e.getKey(), e.getValue() / tileSeconds)).reduce((a, x) -> a + ", " + x).orElse("-");
        }
    }

    /**
     * Draconic's crystal effect updates: every 10 ticks each crystal's server effect handler compares its flows and
     * energy with what it last sent and, when they changed (energy by more than 100 OP), queues one entry for every
     * player who has the chunk; {@code CrystalUpdateBatcher} sends each player one packet a tick with all entries. The
     * handler keeps what it last sent (its private maps and last energy), so a change of those between two ticks is
     * one queued entry. Bytes: the entry as Draconic writes it, plus one packet header per tick that has any.
     */
    static final class Crystals {
        record Snap(long energy, List<Map<Object, Object>> maps) {}

        final Map<BlockEntity, Snap> last = new HashMap<>();
        static final Map<Class<?>, List<Field>> FIELDS = new HashMap<>();
        long entries, packets, bytes;
        int crystals;

        void sample(Map<String, List<BlockEntity>> groups) {
            int now = 0, count = 0;
            for (List<BlockEntity> l : groups.values())
                for (BlockEntity be : l) {
                    if (!(be instanceof TileCrystalBase t) || t.isRemoved()) continue;
                    count++;
                    Snap s = snap(t.getFxHandler());
                    Snap was = last.put(be, s);
                    if (was == null || was.equals(s)) continue;
                    now++;
                    entries++;
                    bytes += entryBytes(t, was, s);
                }
            crystals = count;
            if (now > 0) {
                packets++;
                bytes += 1 + 1 + 1 + 1 + DraconicNetwork.CHANNEL_NAME.toString().length() + 1 + 2; // frame, flags, id, channel, type, count
            }
        }

        private static List<Field> fields(Class<?> c) {
            return FIELDS.computeIfAbsent(c, x -> {
                List<Field> out = new ArrayList<>();
                for (Class<?> k = x; k != null && k != ENetFXHandler.class && k != Object.class; k = k.getSuperclass())
                    for (Field f : k.getDeclaredFields()) {
                        if (Modifier.isStatic(f.getModifiers())) continue;
                        if (Map.class.isAssignableFrom(f.getType()) || f.getType() == long.class) {
                            f.setAccessible(true);
                            out.add(f);
                        }
                    }
                return out;
            });
        }

        @SuppressWarnings("unchecked")
        static Snap snap(ENetFXHandler<?> h) {
            long energy = 0;
            List<Map<Object, Object>> maps = new ArrayList<>();
            try {
                for (Field f : fields(h.getClass())) {
                    if (f.getType() == long.class) energy = f.getLong(h);
                    else maps.add(new HashMap<>((Map<Object, Object>) f.get(h)));
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("cannot read a crystal's effect handler", e);
            }
            return new Snap(energy, maps);
        }

        private static long entryBytes(TileCrystalBase t, Snap was, Snap now) {
            CrystalUpdateBatcher.BatchedCrystalUpdate u = new CrystalUpdateBatcher.BatchedCrystalUpdate(t.getIDHash(), now.energy);
            for (int m = 0; m < now.maps.size(); m++)
                for (var e : now.maps.get(m).entrySet())
                    if (m >= was.maps.size() || !Objects.equals(was.maps.get(m).get(e.getKey()), e.getValue()))
                        u.indexToFlowMap.put((Integer) e.getKey() + m * CrystalUpdateBatcher.BatchedCrystalUpdate.RECEIVER_OFFSET, (Byte) e.getValue());
            return PerfBench.bytes(t, u::writeData).length;
        }
    }
}
