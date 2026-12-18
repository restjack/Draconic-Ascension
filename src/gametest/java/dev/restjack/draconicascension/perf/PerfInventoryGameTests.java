package dev.restjack.draconicascension.perf;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.bench.PerfPlan;
import dev.restjack.draconicascension.bench.PerfWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #382: the per-kind performance check's GameTests.
 * <ul>
 *   <li>{@code perf_kinds_place}: every {@link PerfPlan} kind's setblock lines parse and put their blocks in place
 *       (each distinct unit once, on a test plot), so the client bench and the server check build what they say.</li>
 *   <li>{@code perf_inventory_current}: makes docs/PERF-INVENTORY.md from the registries (every DA block and item:
 *       draws, ticks, bench kind), writes it to {@code build/perf-inventory/PERF-INVENTORY.md}, and fails when a block
 *       or item that ticks or draws is in no kind and not in {@link PerfPlan#SKIPPED}, or when docs/ is out of date.</li>
 * </ul>
 * Files are read from the checkout, found by walking up from the server's folder (as ShowcaseGameTests does).
 */
public final class PerfInventoryGameTests {
    private PerfInventoryGameTests() {}

    static final String DOC = "docs/PERF-INVENTORY.md";
    static final String OUT = "build/perf-inventory/PERF-INVENTORY.md";
    static final String SOURCES = "src/main/java";
    static final String ITEM_MODELS = "src/main/resources/assets/draconicascension/items";

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("perf_kinds_place", DAGameTests.AIR_40x12x30, 20, PerfInventoryGameTests::kindsPlace),
                new DAGameTests.Test("perf_inventory_current", DAGameTests.AIR_5x4x5, 20, PerfInventoryGameTests::inventoryCurrent),
                new DAGameTests.Test("perf_bench_quarries_working", DAGameTests.AIR_5x4x5, 400, PerfInventoryGameTests::quarriesWorking)); // #591
    }

    /** #591: where perf_bench_quarries_working builds (chunks, far from the test grid; its chunks are force-loaded for the test). */
    static final int QUARRY_CX = 29_000, QUARRY_CZ = 29_000;

    /**
     * #591: the bench's {@code quarries_working} kind built and started as the benches do ({@link PerfWorld#place},
     * {@link PerfWorld#work}) on the flat test world, far from the other tests: every quarry is at work; the miners mine
     * with all three heads at once, the restoring one fills its pit (the heads said to put land back). Then the kind is
     * cleared: nothing is left in its box. The quarries use the run folder's config as they find it; nothing is changed.
     */
    static void quarriesWorking(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PerfPlan.Kind k = PerfPlan.kinds().stream().filter(x -> x.name().equals("quarries_working")).findFirst().orElseThrow();
        int[] b = PerfPlan.box(k);
        int x0 = QUARRY_CX << 4, z0 = QUARRY_CZ << 4;
        List<long[]> forced = new ArrayList<>();
        BlockPos[] origin = new BlockPos[1];
        int[] working = {0};
        h.startSequence()
                .thenExecute(() -> {
                    for (int cx = (x0 + b[0]) >> 4; cx <= (x0 + b[3]) >> 4; cx++)
                        for (int cz = (z0 + b[2]) >> 4; cz <= (z0 + b[5]) >> 4; cz++) {
                            level.setChunkForced(cx, cz, true);
                            level.getChunk(cx, cz);
                            forced.add(new long[]{cx, cz});
                        }
                    origin[0] = new BlockPos(x0, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x0, z0), z0);
                    h.assertValueEqual(PerfWorld.place(level, k, origin[0]), 0, "setblock lines that failed");
                    working[0] = PerfWorld.work(level, k, origin[0]);
                    h.assertValueEqual(working[0], PerfPlan.QUARRY_JOBS.size(), "quarries at work right after the build");
                })
                .thenWaitUntil(() -> {
                    for (PerfPlan.QuarryJob j : PerfPlan.QUARRY_JOBS) {
                        var t = (dev.restjack.draconicascension.quarry.QuarryTile) level.getBlockEntity(origin[0].offset(j.x(), 0, j.z()));
                        h.assertTrue(t != null, "a controller at " + j);
                        h.assertValueEqual(t.activeHeads(), 3, "heads in use at " + j);
                        var st = t.stateNow();
                        long[] at = t.headBlocksNow();
                        boolean[] rest = t.headsRestoringNow();
                        if (j.restore()) {
                            h.assertValueEqual(st, dev.restjack.draconicascension.quarry.QuarryMath.State.RESTORING, "the restoring quarry's state");
                            boolean any = false;
                            for (int i = 0; i < rest.length; i++) any |= rest[i] && at[i] != dev.restjack.draconicascension.quarry.QuarryFrame.NO_HEAD;
                            h.assertTrue(any, "a head of the restoring quarry is said to put land back");
                        } else {
                            h.assertValueEqual(st, dev.restjack.draconicascension.quarry.QuarryMath.State.RUNNING, "a miner's state at " + j);
                            h.assertValueEqual(t.heads(), 3, "heads at work at " + j);
                            int busy = 0;
                            for (int i = 0; i < at.length; i++) if (at[i] != dev.restjack.draconicascension.quarry.QuarryFrame.NO_HEAD && !rest[i]) busy++;
                            h.assertValueEqual(busy, 3, "heads mining at once at " + j);
                        }
                    }
                })
                .thenExecute(() -> {
                    PerfWorld.clear(level, k, origin[0]);
                    for (int x = b[0]; x <= b[3]; x++)
                        for (int z = b[2]; z <= b[5]; z++)
                            for (int y = b[1]; y <= b[4]; y++) {
                                BlockPos p = origin[0].offset(x, y, z);
                                h.assertTrue(level.getBlockState(p).isAir(), "left after the clear at " + p.subtract(origin[0]) + ": " + level.getBlockState(p));
                            }
                    for (long[] c : forced) level.setChunkForced((int) c[0], (int) c[1], false);
                })
                .thenSucceed();
    }

    private static Path root(GameTestHelper helper) {
        for (Path p = Path.of("").toAbsolutePath(); p != null; p = p.getParent())
            if (Files.isRegularFile(p.resolve("tools/run_client_bench.py"))) return p;
        helper.assertTrue(false, "no tools/run_client_bench.py above " + Path.of("").toAbsolutePath());
        return null;
    }

    // ------------------------------------------------------------------ perf_kinds_place

    /** Each kind's distinct units (variants x tiers, and the first unit) on a grid, checked, then cleared. */
    static void kindsPlace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(1, 1, 1));
        var src = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput();
        var dispatcher = level.getServer().getCommands().getDispatcher();
        List<String> bad = new ArrayList<>();
        int checked = 0;
        for (PerfPlan.Kind k : PerfPlan.kinds()) {
            if (k.variants().isEmpty()) continue;
            int distinct = k.variants().size() * k.tiers().size() + (k.first() != null ? 1 : 0);
            List<BlockPos> placed = new ArrayList<>();
            for (int i = 0; i < distinct; i++) {
                BlockPos at = base.offset((i % 7) * 5, 0, (i / 7) * 5);
                for (PerfPlan.Part p : k.unit(i)) {
                    BlockPos q = at.offset(p.dx(), p.dy(), p.dz());
                    String line = "setblock " + q.getX() + " " + q.getY() + " " + q.getZ() + " " + p.block();
                    try {
                        dispatcher.execute(line, src);
                    } catch (Exception e) {
                        bad.add(k.name() + ": " + line + ": " + e.getMessage());
                        continue;
                    }
                    Block want = BuiltInRegistries.BLOCK.getValue(PerfWorld.blockId(p.block()));
                    if (want == Blocks.AIR) bad.add(k.name() + ": " + p.block() + " names no block");
                    else if (level.getBlockState(q).getBlock() != want) bad.add(k.name() + ": " + p.block() + " not in place, found " + level.getBlockState(q));
                    placed.add(q);
                    checked++;
                }
            }
            for (int i = placed.size() - 1; i >= 0; i--) level.setBlock(placed.get(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        helper.assertTrue(checked > 100, "only " + checked + " blocks placed");
        helper.assertTrue(bad.isEmpty(), "bench kinds that do not build:\n  " + String.join("\n  ", bad));
        helper.succeed();
    }

    // ------------------------------------------------------------------ perf_inventory_current

    /** One row: id, what it draws, how it ticks, and the bench column. */
    record Row(String id, Set<String> draws, Set<String> ticks, String bench, boolean needsBench) {}

    private static final Pattern BER = Pattern.compile("registerBlockEntityRenderer\\(\\s*([A-Za-z_][\\w.]*)\\.([A-Z_][A-Z0-9_]*)\\.get\\(\\)");

    /** The block entity type ids with a renderer: the {@code registerBlockEntityRenderer(Holder.FIELD.get(), ...)} lines in the sources. */
    static Set<String> rendererTypes(Path root) throws IOException {
        Set<String> out = new TreeSet<>();
        try (Stream<Path> files = Files.walk(root.resolve(SOURCES))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String text = Files.readString(f, StandardCharsets.UTF_8);
                Matcher m = BER.matcher(text);
                while (m.find()) out.add(typeId(text, m.group(1), m.group(2)));
            }
        }
        return out;
    }

    /** The registry id of the block entity type in {@code holder.field}, the holder class found from the file's imports or package. */
    static String typeId(String text, String holder, String field) {
        String fqcn = holder;
        if (!holder.contains(".")) {
            Matcher imp = Pattern.compile("(?m)^import\\s+([\\w.]+\\." + holder + ");").matcher(text);
            Matcher pkg = Pattern.compile("(?m)^package\\s+([\\w.]+);").matcher(text);
            if (imp.find()) fqcn = imp.group(1);
            else if (pkg.find()) fqcn = pkg.group(1) + "." + holder;
        }
        try {
            Object h = Class.forName(fqcn).getField(field).get(null);
            BlockEntityType<?> type = (BlockEntityType<?>) ((Supplier<?>) h).get();
            return String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type));
        } catch (ReflectiveOperationException | ClassCastException e) {
            throw new IllegalStateException("cannot read " + fqcn + "." + field + ": " + e, e);
        }
    }

    /** True when a class between {@code c} and {@code base} (not base) declares a method named {@code name} with {@code params} parameters. */
    static boolean declares(Class<?> c, Class<?> base, String name, int params) {
        for (Class<?> k = c; k != null && k != base; k = k.getSuperclass())
            for (Method m : k.getDeclaredMethods())
                if (m.getName().equals(name) && m.getParameterCount() == params && !m.isSynthetic()) return true;
        return false;
    }

    static List<Row> blockRows(ServerLevel level, Set<String> berTypes) {
        List<Row> rows = new ArrayList<>();
        Map<String, List<String>> covered = PerfPlan.covered();
        for (Identifier key : new TreeSet<>(BuiltInRegistries.BLOCK.keySet())) {
            if (!key.getNamespace().equals(MODID)) continue;
            Block block = BuiltInRegistries.BLOCK.getValue(key);
            BlockState state = block.defaultBlockState();
            Set<String> draws = new TreeSet<>(), ticks = new TreeSet<>();
            if (block instanceof EntityBlock eb) {
                for (BlockState st : block.getStateDefinition().getPossibleStates()) { // some blocks have a block entity in some states only
                    BlockEntity be = eb.newBlockEntity(BlockPos.ZERO, st);
                    if (be == null) continue;
                    if (berTypes.contains(String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType())))) draws.add("BER");
                    if (castTicker(eb, level, st, be.getType())) ticks.add("block entity");
                }
            }
            if (declares(block.getClass(), Block.class, "animateTick", 4)) draws.add("particles");
            if (declares(block.getClass(), BlockBehaviour.class, "tick", 4)) ticks.add("scheduled");
            if (block.getStateDefinition().getPossibleStates().stream().anyMatch(BlockState::isRandomlyTicking)) ticks.add("random");
            rows.add(row(key.getPath(), draws, ticks, covered.get(key.getPath())));
        }
        return rows;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean castTicker(EntityBlock eb, ServerLevel level, BlockState state, BlockEntityType type) {
        return eb.getTicker(level, state, type) != null;
    }

    static List<Row> itemRows(Path root) {
        List<Row> rows = new ArrayList<>();
        for (Identifier key : new TreeSet<>(BuiltInRegistries.ITEM.keySet())) {
            if (!key.getNamespace().equals(MODID)) continue;
            Item item = BuiltInRegistries.ITEM.getValue(key);
            if (item instanceof BlockItem bi && BuiltInRegistries.BLOCK.getKey(bi.getBlock()).equals(key)) continue; // its block's row
            Set<String> draws = new TreeSet<>(), ticks = new TreeSet<>();
            Path model = root.resolve(ITEM_MODELS).resolve(key.getPath() + ".json");
            try {
                if (Files.isRegularFile(model) && Files.readString(model, StandardCharsets.UTF_8).contains("\"minecraft:special\"")) draws.add("item renderer");
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            if (PerfPlan.effect(key.getPath()) != null) draws.add(PerfPlan.effect(key.getPath()));
            if (declares(item.getClass(), Item.class, "inventoryTick", 4)) ticks.add("in inventory");
            String kind = PerfPlan.itemKind(key.getPath());
            rows.add(row(key.getPath(), draws, ticks, kind == null ? null : List.of(kind)));
        }
        return rows;
    }

    private static Row row(String id, Set<String> draws, Set<String> ticks, List<String> kinds) {
        boolean needs = !draws.isEmpty() || !ticks.isEmpty();
        String bench;
        if (kinds != null && !kinds.isEmpty()) bench = "yes: " + String.join(", ", kinds);
        else if (PerfPlan.skipReason(id) != null) bench = "skipped: " + PerfPlan.skipReason(id);
        else bench = needs ? "MISSING" : "no (nothing to measure)";
        return new Row(id, draws, ticks, bench, needs);
    }

    static String cell(Set<String> s) {
        return s.isEmpty() ? "-" : String.join(", ", s);
    }

    /** The whole of docs/PERF-INVENTORY.md. */
    static String markdown(List<Row> blocks, List<Row> items, int blockItems) {
        StringBuilder b = new StringBuilder();
        b.append("# Performance inventory (#382)\n\n");
        b.append("Every Draconic Ascension block and item, from the game's registries: what it draws, how it ticks, and which\n");
        b.append("kind of the per-kind check measures it (`tools/run_client_bench.py --perf`, docs/BENCH.md). Made by the GameTest\n");
        b.append("`perf_inventory_current` (`src/gametest/.../perf/PerfInventoryGameTests.java`); do not edit by hand. When it\n");
        b.append("fails because this file is out of date, copy `build/perf-inventory/PERF-INVENTORY.md` over it. It also fails\n");
        b.append("when a block or item that draws or ticks is in no kind (`bench/PerfPlan.kinds()`) and not skipped with a reason\n");
        b.append("(`PerfPlan.SKIPPED`): such a row would say MISSING.\n\n");
        b.append("- Draws: `BER` a block entity renderer (drawn every frame), `particles` its own particles, `item renderer` a\n");
        b.append("  special item model, `beam` a client effect in the world (`PerfPlan.EFFECTS`: the one hand-kept list, since\n");
        b.append("  the registries can't show it). Plain block models (baked into the chunk mesh) are not listed.\n");
        b.append("- Ticks: `block entity` a block entity ticker, `scheduled` its own scheduled block tick, `random` random ticks,\n");
        b.append("  `in inventory` an item's tick while a player carries it.\n");
        b.append("- Bench: `yes` and the kinds that place it, `skipped` and why, or `no` when it neither draws nor ticks.\n\n");
        long bNeed = blocks.stream().filter(Row::needsBench).count(), iNeed = items.stream().filter(Row::needsBench).count();
        long bYes = blocks.stream().filter(r -> r.bench.startsWith("yes")).count(), iYes = items.stream().filter(r -> r.bench.startsWith("yes")).count();
        b.append("## Summary\n\n");
        b.append("| | Count | Draw or tick | In a bench kind |\n|---|---|---|---|\n");
        b.append("| Blocks | ").append(blocks.size()).append(" | ").append(bNeed).append(" | ").append(bYes).append(" |\n");
        b.append("| Items (not block items) | ").append(items.size()).append(" | ").append(iNeed).append(" | ").append(iYes).append(" |\n\n");
        b.append("The ").append(blockItems).append(" block items share their block's row.\n\n");
        table(b, "Blocks", "Block", blocks);
        table(b, "Items", "Item", items);
        return b.toString();
    }

    private static void table(StringBuilder b, String title, String first, List<Row> rows) {
        b.append("## ").append(title).append("\n\n| ").append(first).append(" | Draws | Ticks | Bench |\n|---|---|---|---|\n");
        for (Row r : rows) b.append("| `").append(r.id).append("` | ").append(cell(r.draws)).append(" | ").append(cell(r.ticks)).append(" | ").append(r.bench).append(" |\n");
        b.append("\n");
    }

    static void inventoryCurrent(GameTestHelper helper) {
        Path root = root(helper);
        try {
            List<Row> blocks = blockRows(helper.getLevel(), rendererTypes(root));
            List<Row> items = itemRows(root);
            int blockItems = (int) BuiltInRegistries.ITEM.keySet().stream().filter(k -> k.getNamespace().equals(MODID)).count() - items.size();
            String text = markdown(blocks, items, blockItems);
            Path out = root.resolve(OUT);
            Files.createDirectories(out.getParent());
            Files.writeString(out, text, StandardCharsets.UTF_8);
            List<String> missing = new ArrayList<>();
            for (Row r : blocks) if (r.bench.equals("MISSING")) missing.add("block " + r.id + " (draws " + cell(r.draws) + ", ticks " + cell(r.ticks) + ")");
            for (Row r : items) if (r.bench.equals("MISSING")) missing.add("item " + r.id + " (draws " + cell(r.draws) + ", ticks " + cell(r.ticks) + ")");
            helper.assertTrue(missing.isEmpty(), "blocks and items that draw or tick but are in no bench kind: add them to a kind in "
                    + "bench/PerfPlan.kinds(), or to PerfPlan.SKIPPED with a reason (#382):\n  " + String.join("\n  ", missing));
            Set<String> ids = new TreeSet<>();
            blocks.forEach(r -> ids.add(r.id));
            items.forEach(r -> ids.add(r.id));
            List<String> stale = new ArrayList<>();
            for (String key : PerfPlan.SKIPPED.keySet()) if (ids.stream().noneMatch(id -> id.matches(key))) stale.add("SKIPPED " + key);
            for (String key : PerfPlan.EFFECTS.keySet()) if (ids.stream().noneMatch(id -> id.matches(key))) stale.add("EFFECTS " + key);
            for (String key : PerfPlan.ITEM_KINDS.keySet()) if (ids.stream().noneMatch(id -> id.matches(key))) stale.add("ITEM_KINDS " + key);
            helper.assertTrue(stale.isEmpty(), "PerfPlan entries that match no DA block or item: " + stale);
            Path doc = root.resolve(DOC);
            String have = Files.isRegularFile(doc) ? Files.readString(doc, StandardCharsets.UTF_8).replace("\r\n", "\n") : "";
            helper.assertTrue(have.equals(text), DOC + " is out of date: copy " + OUT + " over it (#382)");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        helper.succeed();
    }
}
