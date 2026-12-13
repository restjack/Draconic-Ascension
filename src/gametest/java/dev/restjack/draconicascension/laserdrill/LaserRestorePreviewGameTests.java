package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.vault.VaultStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.drill;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.install;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.u;

/**
 * #478: Restore's preview. The preview is the fill run dry ({@link LaserDrillRestore#preview}) and the items counted as
 * the fill's supply takes them ({@link RestorePlan#plan}), so what it says is what a fill then puts down: block by block
 * kind, and the spots short of an item. Each test has its own player, seed copy and limits (tests run side by side; no
 * global config is changed).
 */
public final class LaserRestorePreviewGameTests {
    private LaserRestorePreviewGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_restore_preview_matches_fill", DAGameTests.AIR_9x5x9, 20, LaserRestorePreviewGameTests::matchesFill),
                new DAGameTests.Test("laser_restore_preview_short", DAGameTests.AIR_9x5x9, 20, LaserRestorePreviewGameTests::shortOfBlocks),
                new DAGameTests.Test("laser_restore_preview_surface", DAGameTests.AIR_9x5x9, 20, LaserRestorePreviewGameTests::surface),
                new DAGameTests.Test("laser_restore_preview_area_count", DAGameTests.AIR_9x5x9, 40, LaserRestorePreviewGameTests::areaCount),
                new DAGameTests.Test("laser_restore_preview_vault", DAGameTests.AIR_9x5x9, 20, LaserRestorePreviewGameTests::vault),
                new DAGameTests.Test("laser_restore_area_no_holes", DAGameTests.AIR_9x5x9, 20, LaserRestorePreviewGameTests::areaNoHoles), // #486
                new DAGameTests.Test("perf_laser_restore_preview", DAGameTests.AIR_5x4x5, PERF_LIMIT, LaserRestorePreviewGameTests::perf)); // #486
    }

    /** The test area: columns x 2 to 6, z 5 to 7 (relative), a stone floor at y 0, air over it to y 4. */
    private static List<int[]> area(GameTestHelper h) {
        List<int[]> cols = new ArrayList<>();
        for (int x = 2; x <= 6; x++)
            for (int z = 5; z <= 7; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                for (int y = 1; y <= 4; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                BlockPos a = h.absolutePos(new BlockPos(x, 0, z));
                cols.add(new int[]{a.getX(), a.getZ()});
            }
        return cols;
    }

    /** A Wyvern drill with a Restore module, full of energy. */
    private static ItemStack restoreDrill() {
        ItemStack st = drill(1, LaserDrillMath.capacity(u(), 1), false);
        install(st, LaserModuleGameTests.module("wyvern_laser_restore"));
        return st;
    }

    /** The seed: grass at relative y 3, stone under it (Dirt and stone: grass on top, then dirt). */
    private static SeedTerrain.Source grassSeed(GameTestHelper h) {
        return new LaserRestoreGameTests.FakeSource(new LaserRestoreGameTests.FakeCopy(h, 3, true, null, null, Blocks.IRON_ORE), LaserRestore.Verdict.OK, false);
    }

    private static LaserDrillRestore.Preview preview(GameTestHelper h, FakePlayer p, SeedTerrain.Source src, List<int[]> cols, LaserRestore.Settings set) {
        int y0 = h.absolutePos(BlockPos.ZERO).getY();
        return LaserDrillRestore.preview(h.getLevel(), p, LaserDrills.of(p), src, cols, y0, y0 + 4, set, LaserDrillRestore.HOLE_MAX, null, 0);
    }

    /** The real fill with the drill's own supply (store, inventory, Vault), no energy asked; what it put down by block id. */
    private static Map<String, Integer> fill(GameTestHelper h, FakePlayer p, ItemStack stack, SeedTerrain.Source src, List<int[]> cols,
                                             LaserRestore.Settings set, LaserDrillRestore.Done[] done) {
        int y0 = h.absolutePos(BlockPos.ZERO).getY();
        List<LaserDrillRestore.Placed> put = new ArrayList<>();
        done[0] = LaserDrillRestore.fill(h.getLevel(), p, LaserDrills.of(p), src, cols, y0, y0 + 4, set, LaserDrillRestore.supply(p, stack, 1),
                LaserDrillRestore.NO_COST, 100_000, null, 0, new ArrayList<>(), put);
        Map<String, Integer> out = new LinkedHashMap<>();
        for (LaserDrillRestore.Placed q : put) out.merge(BuiltInRegistries.BLOCK.getKey(q.state().getBlock()).toString(), 1, Integer::sum);
        return out;
    }

    private static Map<String, Integer> kinds(RestorePlan.Result r) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (RestorePlan.Kind k : r.kinds()) out.put(k.block(), k.count());
        return out;
    }

    /**
     * With enough blocks, the preview's count is what the fill then puts down, kind by kind (15 grass, 30 dirt); the
     * preview places and takes nothing, and its supply line counts the store and the inventory.
     */
    static void matchesFill(GameTestHelper h) {
        ItemStack stack = restoreDrill();
        FakePlayer p = player(h, stack);
        List<int[]> cols = area(h);
        SeedTerrain.Source src = grassSeed(h);
        p.getInventory().add(new ItemStack(Items.DIRT, 64));
        LaserDrillRestore.setStore(stack, LaserRestore.Store.EMPTY.plus("minecraft:dirt", 10));
        LaserRestore.Settings set = LaserRestore.Settings.DEFAULT;
        LaserDrillRestore.Preview v = preview(h, p, src, cols, set);
        RestorePlan.Result r = LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), v.spots());
        h.assertValueEqual(r.total(), 45, "three spots a column");
        h.assertValueEqual(v.shown().size(), 45, "every spot shown");
        h.assertValueEqual(kinds(r), Map.of("minecraft:dirt", 30, "minecraft:grass_block", 15), "grass on top, dirt under it");
        h.assertTrue(!r.isShort() && r.haveStore() == 10 && r.haveInventory() == 64 && !r.vault(), "you have 74 (store 10, inventory 64)");
        h.assertTrue(h.getBlockState(new BlockPos(2, 1, 5)).isAir() && p.getInventory().countItem(Items.DIRT) == 64
                && LaserDrillRestore.store(stack).total() == 10, "the preview places and takes nothing");
        LaserDrillRestore.Done[] d = new LaserDrillRestore.Done[1];
        Map<String, Integer> placed = fill(h, p, stack, src, cols, set, d);
        h.assertValueEqual(placed, kinds(r), "the fill puts down what the preview said");
        h.assertValueEqual(d[0].placed(), r.total(), "as many blocks");
        h.assertValueEqual(p.getInventory().countItem(Items.DIRT) + LaserDrillRestore.store(stack).total(), 74 - 45, "one item a block");
        h.assertValueEqual(LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), preview(h, p, src, cols, set).spots()).total(), 0,
                "filled: nothing left to preview");
        h.succeed();
    }

    /**
     * Short of blocks: the store's dirt first, then the inventory's, as the fill takes them; the grass spots take a
     * grass block when the dirt is gone. The preview's "short" is the fill's "missing", and the rest is what it puts down.
     */
    static void shortOfBlocks(GameTestHelper h) {
        ItemStack stack = restoreDrill();
        FakePlayer p = player(h, stack);
        List<int[]> cols = area(h);
        SeedTerrain.Source src = grassSeed(h);
        LaserDrillRestore.setStore(stack, LaserRestore.Store.EMPTY.plus("minecraft:dirt", 10));
        p.getInventory().add(new ItemStack(Items.DIRT, 20));
        p.getInventory().add(new ItemStack(Items.GRASS_BLOCK, 5));
        LaserRestore.Settings set = LaserRestore.Settings.DEFAULT;
        RestorePlan.Result r = LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), preview(h, p, src, cols, set).spots());
        h.assertValueEqual(r.total(), 45, "45 spots");
        h.assertTrue(r.isShort() && r.shortBy() == 10, "10 short");
        h.assertTrue(r.haveStore() == 10 && r.haveInventory() == 25, "store 10, inventory 25 (dirt and grass blocks)");
        LaserDrillRestore.Done[] d = new LaserDrillRestore.Done[1];
        Map<String, Integer> placed = fill(h, p, stack, src, cols, set, d);
        h.assertValueEqual(d[0].missing(), r.shortBy(), "the fill misses as many as the preview said");
        h.assertValueEqual(d[0].placed(), r.total() - r.shortBy(), "and puts down the rest");
        h.assertValueEqual(placed, Map.of("minecraft:dirt", 30, "minecraft:grass_block", 5), "30 dirt, then 5 grass from grass blocks");
        h.succeed();
    }

    /**
     * #477's biome surface: a desert's sand and sandstone in the preview as the fill puts them down; Topsoil 1 counts
     * only the top layer, as the fill fills it. The same rules, so the same numbers.
     */
    static void surface(GameTestHelper h) {
        ItemStack stack = restoreDrill();
        FakePlayer p = player(h, stack);
        List<int[]> cols = area(h);
        SeedTerrain.Source src = new LaserRestoreGameTests.FakeSource(new LaserRestoreGameTests.SurfaceCopy(h, 3, Blocks.SAND, Blocks.SANDSTONE, 2,
                net.minecraft.world.level.biome.Biomes.DESERT), LaserRestore.Verdict.OK, false);
        p.getInventory().add(new ItemStack(Items.SAND, 64));
        p.getInventory().add(new ItemStack(Items.SANDSTONE, 64));
        LaserRestore.Settings topsoil = new LaserRestore.Settings(LaserRestore.DIRT_STONE, true, 1, false, false, false);
        RestorePlan.Result top = LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), preview(h, p, src, cols, topsoil).spots());
        h.assertValueEqual(kinds(top), Map.of("minecraft:sand", 15), "Topsoil 1: the sand on top only");
        LaserRestore.Settings set = LaserRestore.Settings.DEFAULT;
        RestorePlan.Result r = LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), preview(h, p, src, cols, set).spots());
        LaserDrillRestore.Done[] d = new LaserDrillRestore.Done[1];
        Map<String, Integer> placed = fill(h, p, stack, src, cols, set, d);
        h.assertTrue(r.total() > 15 && placed.equals(kinds(r)), "the desert's blocks as the fill puts them: " + kinds(r) + " / " + placed);
        h.succeed();
    }

    /**
     * Area mode: the box's count, worked a share a tick ({@link LaserDrillRestore#stepAreaCount}, as the job works
     * chunk by chunk), comes to what a fill of the box puts down. A new box starts a new count; the same box keeps it.
     */
    static void areaCount(GameTestHelper h) {
        ItemStack stack = restoreDrill();
        FakePlayer p = player(h, stack);
        List<int[]> cols = area(h);
        LaserDrills.State s = LaserDrills.of(p);
        s.restoreSource = grassSeed(h);
        BlockPos a = h.absolutePos(new BlockPos(2, 1, 5)), b = h.absolutePos(new BlockPos(6, 4, 7));
        String dim = h.getLevel().dimension().identifier().toString();
        LaserRestore.Area box = new LaserRestore.Area(dim, new LaserRestore.Corner(a.getX(), a.getY(), a.getZ()),
                new LaserRestore.Corner(b.getX(), b.getY(), b.getZ()), 0, 0, List.of(), 0, 0, 0, 0, "");
        RestorePlan.AreaCount c = new RestorePlan.AreaCount(box);
        h.assertTrue(!c.done() && c.percent() < 100, "counting");
        for (int i = 0; i < 64 && !c.done(); i++) LaserDrillRestore.stepAreaCount(h.getLevel(), p, stack, s, c, i);
        h.assertTrue(c.done() && c.percent() == 100 && c.skipped == 0, "counted, every chunk loaded");
        p.getInventory().add(new ItemStack(Items.DIRT, 64));
        RestorePlan.Result r = LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), c.spots);
        h.assertValueEqual(kinds(r), Map.of("minecraft:dirt", 30, "minecraft:grass_block", 15), "the box: 15 grass, 30 dirt");
        h.assertTrue(c.sameBox(box) && !c.sameBox(new LaserRestore.Area(dim, box.a(), new LaserRestore.Corner(b.getX(), b.getY(), b.getZ() + 1), 0, 0,
                List.of(), 0, 0, 0, 0, "")), "a new box is a new count");
        LaserDrillRestore.Done[] d = new LaserDrillRestore.Done[1];
        Map<String, Integer> placed = fill(h, p, stack, s.restoreSource, cols, LaserRestore.Settings.DEFAULT, d);
        h.assertValueEqual(placed, kinds(r), "the fill of the box puts down what the count said");
        h.succeed();
    }

    /** #476's Vault: the preview counts what the linked Vault holds of the blocks the fill can use (Chest on), and none with Chest off. */
    static void vault(GameTestHelper h) {
        ItemStack stack = LaserRestoreVaultGameTests.drillWithLink(false);
        FakePlayer p = player(h, stack);
        VaultStorage st = LaserRestoreVaultGameTests.vault(h, p);
        LaserRestoreVaultGameTests.put(st, Items.DIRT, 50);
        LaserRestoreVaultGameTests.put(st, Items.SAND, 7); // not used by these spots: not counted
        List<int[]> cols = area(h);
        SeedTerrain.Source src = grassSeed(h);
        LaserRestoreVaultGameTests.chest(stack, true);
        RestorePlan.Result r = LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), preview(h, p, src, cols, LaserRestore.Settings.DEFAULT).spots());
        h.assertTrue(r.vault() && r.haveVault() == 50 && r.haveStore() == 0 && r.haveInventory() == 0, "Vault 50 (the sand not counted)");
        h.assertTrue(!r.isShort(), "50 dirt in the Vault cover the 45 spots");
        h.assertValueEqual(LaserRestoreVaultGameTests.count(st, Items.DIRT), 50L, "the preview takes nothing from the Vault");
        LaserRestoreVaultGameTests.chest(stack, false);
        RestorePlan.Result off = LaserDrillRestore.plan(p, stack, (LaserDrillItem) stack.getItem(), preview(h, p, src, cols, LaserRestore.Settings.DEFAULT).spots());
        h.assertTrue(!off.vault() && off.haveVault() == 0 && off.isShort() && off.shortBy() == 45, "Chest off: no Vault, all 45 short");
        h.succeed();
    }
    /**
     * #486: in Area mode a use marks box corners, not the hand grid, so the held tick ({@link LaserDrillRestore#highlight})
     * sends no hand-grid holes: one empty list clears what was shown, then nothing; the grid's plan clears too. The area
     * box's count still goes once a first corner is marked. Area off first, to show the same aim has holes.
     */
    static void areaNoHoles(GameTestHelper h) {
        ItemStack stack = drill(3, LaserDrillMath.capacity(u(), 3), false); // Chaotic: Area is there
        install(stack, LaserModuleGameTests.module("wyvern_laser_restore"));
        LaserDrillRestore.setSettings(stack, LaserRestore.Settings.DEFAULT);
        FakePlayer p = player(h, stack);
        area(h);
        LaserDrills.State s = LaserDrills.of(p);
        s.restoreSource = grassSeed(h);
        s.areaLimits = LaserRestoreAreaGameTests.LIM;
        LaserDrillGameTests.aim(h, p, new BlockPos(4, 0, 6));
        List<CustomPacketPayload> sent = new ArrayList<>();
        // Area off: the hand grid's holes and plan go out (#489: once its count is done, a share a tick)
        held(h, p, stack, s, sent);
        h.assertTrue(holes(sent) != null && !holes(sent).isEmpty(), "Area off: the grid's holes are sent: " + sent);
        h.assertTrue(gridPlan(sent) != null && gridPlan(sent).total() > 0, "Area off: the grid's plan is sent");
        // Area on: one empty list clears the glow, and the grid's plan clears
        LaserDrillRestore.setSettings(stack, LaserRestore.Settings.DEFAULT.withArea(true));
        h.assertTrue(LaserRestoreArea.on(stack), "Area on");
        sent.clear();
        s.holesAt = Long.MIN_VALUE; // the next held tick works it out again
        LaserDrillRestore.highlight(h.getLevel(), p, stack, 3, s, true, sent::add);
        h.assertTrue(holes(sent) != null && holes(sent).isEmpty(), "Area on: an empty list clears the shown holes: " + sent);
        h.assertTrue(gridPlan(sent) != null && gridPlan(sent).total() == 0, "Area on: the grid's plan clears");
        // a first corner marked: the box is counted, still no hand-grid hole
        BlockPos corner = h.absolutePos(new BlockPos(2, 1, 5));
        h.assertValueEqual(LaserRestoreArea.mark(p, stack, corner, LaserRestoreAreaGameTests.LIM), LaserRestoreArea.Mark.FIRST, "first corner");
        for (int i = 0; i < 3; i++) {
            sent.clear();
            s.holesAt = Long.MIN_VALUE;
            LaserDrillRestore.highlight(h.getLevel(), p, stack, 3, s, true, sent::add);
            h.assertTrue(holes(sent) == null, "Area on: no holes sent at all: " + sent);
            h.assertTrue(gridPlan(sent) == null, "Area on: no grid plan");
        }
        h.assertTrue(s.areaCount != null, "the area box is counted");
        h.assertTrue(sent.stream().anyMatch(q -> q instanceof LaserDrillNet.Plan pl && pl.area()), "the box's count is sent");
        h.succeed();
    }

    /** #489: held ticks until the hand grid's count is done (it takes a share of the grid a tick). */
    private static void held(GameTestHelper h, FakePlayer p, ItemStack stack, LaserDrills.State s, List<CustomPacketPayload> sent) {
        int i = 0;
        do LaserDrillRestore.highlight(h.getLevel(), p, stack, 3, s, true, sent::add);
        while (s.gridCount != null && ++i < 100);
    }

    /** The spots of the last Holes packet in {@code sent}, or null when none was sent. */
    private static @org.jetbrains.annotations.Nullable List<Long> holes(List<CustomPacketPayload> sent) {
        List<Long> out = null;
        for (CustomPacketPayload q : sent) if (q instanceof LaserDrillNet.Holes hs) out = hs.spots();
        return out;
    }

    /** The last hand-grid (not area) plan in {@code sent}, or null when none was sent. */
    private static RestorePlan.@org.jetbrains.annotations.Nullable Result gridPlan(List<CustomPacketPayload> sent) {
        RestorePlan.Result out = null;
        for (CustomPacketPayload q : sent) if (q instanceof LaserDrillNet.Plan pl && !pl.area()) out = pl.result();
        return out;
    }
    // ------------------------------------------------------------------ #486: what the preview costs the server

    /** Where the perf check runs: chunk (PERF_CX, PERF_CZ) and up, far from every other test and from #438's. */
    static final int PERF_CX = 31_000, PERF_CZ = 31_000, PERF_SIDE = 64, PERF_HIGH = 32;
    /**
     * Ticks timed with Restore off and with the hand grid; area counts timed; the most ticks kept a case; the test's
     * tick limit (the test server runs flat out, so the wait for the seed copies is thousands of ticks).
     */
    static final int PERF_TICKS = 400, PERF_ROUNDS = 5, PERF_KEEP = 20_000, PERF_LIMIT = 200_000;
    /** #489: the target for one player (logged, not asserted: timing on a shared build server is noisy); the aim moved every this many ticks. */
    static final double TARGET_MEAN_MS = 1.0, TARGET_MAX_MS = 5.0;
    static final int PERF_MOVE = 5;

    /** One case's tick times: every tick, and the working ticks (the ones that did the case's work). */
    private static final class Times {
        final long[] all = new long[PERF_KEEP], work = new long[PERF_KEEP];
        int n, w;

        void add(long dt, boolean working) {
            if (n < all.length) all[n++] = dt;
            if (working && w < work.length) work[w++] = dt;
        }

        static String stats(long[] t, int n) {
            if (n == 0) return "none";
            long sum = 0, max = 0;
            for (int i = 0; i < n; i++) {
                sum += t[i];
                max = Math.max(max, t[i]);
            }
            long[] s = java.util.Arrays.copyOf(t, n);
            java.util.Arrays.sort(s);
            return String.format(java.util.Locale.ROOT, "mean %.3f ms, median %.3f ms, max %.3f ms", sum / 1e6 / n, s[n / 2] / 1e6, max / 1e6);
        }

        /** Mean over every tick, ms. */
        double mean() {
            long sum = 0;
            for (int i = 0; i < n; i++) sum += all[i];
            return n == 0 ? 0 : sum / 1e6 / n;
        }

        /** The longest tick, ms, from tick {@code from} on (1: past the first, which loads classes and asks the seed check). */
        double max(int from) {
            long max = 0;
            for (int i = from; i < n; i++) max = Math.max(max, all[i]);
            return max / 1e6;
        }

        /** #489: against the target for one player: under 1 ms a tick on average, no tick over about 5 ms. */
        String target(String what) {
            boolean met = mean() < TARGET_MEAN_MS && max(1) <= TARGET_MAX_MS;
            int at = 1;
            for (int i = 1; i < n; i++) if (all[i] > all[at]) at = i;
            int over = 0;
            StringBuilder overAt = new StringBuilder();
            for (int i = 1; i < n; i++)
                if (all[i] / 1e6 > TARGET_MAX_MS && over++ < 8) overAt.append(overAt.isEmpty() ? " at " : ", ").append(i);
            return String.format(java.util.Locale.ROOT,
                    "DA-PERF laser_restore_preview target %s: mean %.3f ms, max %.3f ms (tick %d; %d ticks over %.0f ms%s; first tick %.3f ms): %s%n",
                    what, mean(), max(1), at, over, TARGET_MAX_MS, overAt, n == 0 ? 0 : all[0] / 1e6, met ? "met" : "OVER (mean < " + TARGET_MEAN_MS + " ms, max <= " + TARGET_MAX_MS + " ms)");
        }

        String line(String what, String working) {
            return String.format(java.util.Locale.ROOT, "DA-PERF laser_restore_preview %s: %d ticks, %d working (%s): working %s; every tick %s%n",
                    what, n, w, working, stats(work, w), stats(all, n));
        }
    }

    /**
     * #486, the server cost of #478's preview ({@link LaserDrillRestore#highlight}, the work a held drill does a tick for
     * a real player), on real seed copies (seed 486, made off the server thread before the timing starts) far from the
     * other tests, with the Creative drill (15x15 grid). Each tick timed: (1) Restore off, 400 ticks; (2) Restore on,
     * aiming straight down at the ground: the 15x15 grid's dry run (36 high: 4 under the aim's grid, 24 over), #489: a
     * share a tick ({@link RestorePlan#SPOTS_PER_TICK}), again every 10 ticks, 400 ticks; (2b) #489: the same with the
     * aim a block over every 5 ticks, 200 ticks; (3) Area mode, a first corner marked and the aim at the far corner: a
     * 64x64 box 32 high counted chunk by chunk (#489: {@link RestorePlan#AREA_SPOTS_PER_TICK} spot checks a tick, was
     * 8,192), counted 5 times. #489: each case's mean and longest tick are logged against the target (one player: under
     * 1 ms a tick on average, no tick over about 5 ms); the asserts check only the work's shape. The flat test world
     * is air where the seed has deepslate, so nearly every spot is one to fill: the heaviest case. The numbers go to the
     * log and {@code da-perf.txt} ("DA-PERF laser_restore_preview"). Timing on a shared build server is noisy.
     */
    static void perf(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ItemStack stack = new ItemStack(LaserDrills.CREATIVE.get()); // free, 15x15: the cost measured is the world's
        LaserDrillBuiltIn.fill(stack);
        LaserModules.setOn(stack, LaserModules.RESTORE, false);
        LaserDrillRestore.setSettings(stack, LaserRestore.Settings.DEFAULT);
        FakePlayer p = player(h, stack);
        LaserDrills.State s = LaserDrills.of(p);
        LaserRestore.Limits lim = new LaserRestore.Limits(PERF_SIDE, LaserRestore.AREA_COLUMNS, LaserRestore.AREA_BLOCKS, LaserRestore.AREA_UNDO);
        s.areaLimits = lim;
        s.restoreSource = LaserRestoreAreaGameTests.realSource(level, 486L);
        int tier = ((LaserDrillItem) stack.getItem()).tier;
        int chunks = PERF_SIDE / 16, x0 = PERF_CX << 4, z0 = PERF_CZ << 4;
        List<long[]> forced = new ArrayList<>();
        int[] top = {0}, gridSpots = {0}, areaSpots = {0}, holesSent = {0}, rounds = {0}, gridSteps = {0}, gridCounts = {0}, maxSteps = {0}, steps = {0};
        long[] movedAt = {Long.MIN_VALUE}, lag = {0}, moves = {0}, movedTo = {0, 0};
        Times off = new Times(), grid = new Times(), moving = new Times(), area = new Times(), areaRefresh = new Times();
        Times gridKinds = new Times(), gridHoles = new Times(), gridAll = new Times();
        java.util.function.Consumer<CustomPacketPayload> sink = q -> {
            if (q instanceof LaserDrillNet.Holes hs) holesSent[0] = hs.spots().size();
            if (q instanceof LaserDrillNet.Plan pl && pl.area()) areaSpots[0] = pl.result().total();
            if (q instanceof LaserDrillNet.Plan pl && !pl.area()) gridSpots[0] = Math.max(gridSpots[0], pl.result().total());
        };
        h.startSequence()
                .thenExecute(() -> { // set up, untimed: the box's chunks and a ring around them loaded
                    for (int cx = PERF_CX - 1; cx <= PERF_CX + chunks; cx++)
                        for (int cz = PERF_CZ - 1; cz <= PERF_CZ + chunks; cz++) {
                            level.setChunkForced(cx, cz, true);
                            level.getChunk(cx, cz);
                            forced.add(new long[]{cx, cz});
                        }
                    top[0] = level.getHeight(Heightmap.Types.WORLD_SURFACE, x0 + 8, z0 + 8);
                    p.snapTo(x0 + 8.5, top[0] + 3, z0 + 8.5, 0F, 90F); // straight down at the ground
                })
                .thenWaitUntil(() -> { // the seed copies made (off the server thread), untimed
                    boolean ready = true;
                    for (long[] c : forced) {
                        int cx = (int) c[0], cz = (int) c[1];
                        boolean inBox = cx >= PERF_CX && cx < PERF_CX + chunks && cz >= PERF_CZ && cz < PERF_CZ + chunks;
                        ready &= s.restoreSource.copy(cx, cz) != null && (!inBox || s.restoreSource.verdict(level, cx, cz) != null);
                    }
                    h.assertTrue(ready, "seed copies being made");
                })
                .thenWaitUntil(() -> { // (1) Restore off
                    long t0 = System.nanoTime();
                    LaserDrillRestore.highlight(level, p, stack, tier, s, true, sink);
                    off.add(System.nanoTime() - t0, true);
                    h.assertTrue(off.n >= PERF_TICKS, "Restore off");
                })
                .thenExecute(() -> {
                    h.assertTrue(holesSent[0] == 0 && gridSpots[0] == 0, "Restore off: nothing sent");
                    LaserModules.setOn(stack, LaserModules.RESTORE, true);
                    s.holesAt = Long.MIN_VALUE;
                })
                .thenWaitUntil(() -> { // (2) the 15x15 grid, counted a share a tick, again every 10 ticks
                    LaserDrillRestore.GridCount before = s.gridCount;
                    long beforeAt = s.gridAt;
                    long t0 = System.nanoTime();
                    LaserDrillRestore.highlight(level, p, stack, tier, s, true, sink);
                    long dt = System.nanoTime() - t0;
                    boolean working = before != null || s.gridCount != null || s.gridAt != beforeAt;
                    grid.add(dt, working);
                    if (working) {
                        gridSteps[0]++;
                        steps[0]++;
                    }
                    if (s.gridCount == null && working) { // a count done this tick
                        gridCounts[0]++;
                        maxSteps[0] = Math.max(maxSteps[0], steps[0]);
                        steps[0] = 0;
                    }
                    h.assertTrue(grid.n >= PERF_TICKS, "the grid");
                })
                .thenExecute(() -> {
                    h.assertTrue(gridSpots[0] > 15 * 15 && holesSent[0] > 0, "the grid has spots to fill: " + gridSpots[0]);
                    // #489: structure only: the 15x15 grid is counted over a few ticks, and again about every 10 ticks
                    h.assertTrue(maxSteps[0] > 1 && maxSteps[0] < LaserDrillRestore.HOLE_TICKS, "a count takes a few ticks: " + maxSteps[0]);
                    h.assertTrue(gridCounts[0] >= PERF_TICKS / LaserDrillRestore.HOLE_TICKS / 2, "counted again and again: " + gridCounts[0]);
                    s.gridAt = Long.MIN_VALUE;
                })
                .thenWaitUntil(() -> { // (2b) #489: the aim moves a block every PERF_MOVE ticks: each move is counted at once
                    if (moving.n % PERF_MOVE == 0) {
                        int dx = (moving.n / PERF_MOVE) % 2;
                        p.snapTo(x0 + 8.5 + dx, top[0] + 3, z0 + 8.5, 0F, 90F);
                        movedTo[0] = x0 + 8 + dx;
                        movedAt[0] = moving.n;
                        movedTo[1] = level.getGameTime();
                    }
                    long t0 = System.nanoTime();
                    LaserDrillRestore.highlight(level, p, stack, tier, s, true, sink);
                    moving.add(System.nanoTime() - t0, true);
                    if (movedAt[0] != Long.MIN_VALUE && s.gridCount == null && s.gridAim != null && s.gridAim.centre().getX() == movedTo[0]
                            && s.gridAt >= movedTo[1]) {
                        lag[0] = Math.max(lag[0], moving.n - movedAt[0]); // ticks from the move to its plan sent (1: the same tick)
                        moves[0]++;
                        movedAt[0] = Long.MIN_VALUE;
                    }
                    h.assertTrue(moving.n >= PERF_TICKS / 2, "the aim moving");
                })
                .thenExecute(() -> {
                    h.assertTrue(moves[0] >= PERF_TICKS / 2 / PERF_MOVE / 2, "the moved aim's grid is counted: " + moves[0]);
                    h.assertTrue(lag[0] <= LaserDrillRestore.HOLE_TICKS, "a moved aim's plan within half a second: " + lag[0] + " ticks");
                    // the split, on the same grid: the dry run with every spot's kind (#478) against the holes alone,
                    // which stop at the first HOLE_MAX spots (the highlight before #478)
                    int[] win = LaserRestore.window(top[0], 7, level.getMinY(), level.getMaxY());
                    List<int[]> cols = LaserRestore.columns(x0 + 8, z0 + 8, 7);
                    LaserRestore.Settings rs = LaserDrillRestore.effective(stack);
                    for (int i = 0; i < PERF_TICKS / 10; i++) {
                        long t0 = System.nanoTime();
                        LaserDrillRestore.preview(level, p, s, s.restoreSource, cols, win[0], win[1], rs, LaserDrillRestore.HOLE_MAX, null, 0);
                        long t1 = System.nanoTime();
                        LaserDrillRestore.holes(level, p, s, s.restoreSource, cols, win[0], win[1], rs, LaserDrillRestore.HOLE_MAX, null, 0);
                        long t2 = System.nanoTime();
                        LaserDrillRestore.holes(level, p, s, s.restoreSource, cols, win[0], win[1], rs, Integer.MAX_VALUE, null, 0);
                        gridKinds.add(t1 - t0, true);
                        gridHoles.add(t2 - t1, true);
                        gridAll.add(System.nanoTime() - t2, true);
                    }
                    LaserRestoreAreaGameTests.note(gridKinds.line("grid 15x15 dry run alone", "every spot and its kind, as #478"));
                    LaserRestoreAreaGameTests.note(gridAll.line("grid 15x15 holes alone", "every spot, no kinds"));
                    LaserRestoreAreaGameTests.note(gridHoles.line("grid 15x15 holes to " + LaserDrillRestore.HOLE_MAX, "as before #478"));
                    LaserDrillRestore.setSettings(stack, LaserRestore.Settings.DEFAULT.withArea(true));
                    p.snapTo(x0 + PERF_SIDE - 0.5, top[0] + 3, z0 + PERF_SIDE - 0.5, 0F, 90F); // the far corner: the ground at top - 1
                    LaserRestoreArea.Mark m = LaserRestoreArea.mark(p, stack, new BlockPos(x0, top[0] + PERF_HIGH - 2, z0), lim);
                    h.assertValueEqual(m, LaserRestoreArea.Mark.FIRST, "the first corner");
                    s.holesAt = Long.MIN_VALUE;
                })
                .thenWaitUntil(() -> { // (3) Area mode: the 64x64 box counted, PERF_ROUNDS times
                    RestorePlan.AreaCount c = s.areaCount;
                    int todo = c == null ? -1 : c.todo.size(), col = c == null ? 0 : c.col;
                    boolean counting = c != null && !c.done();
                    long before = s.holesAt;
                    long t0 = System.nanoTime();
                    LaserDrillRestore.highlight(level, p, stack, tier, s, true, sink);
                    long dt = System.nanoTime() - t0;
                    area.add(dt, counting && (c.todo.size() != todo || c.col != col));
                    if (s.holesAt != before) areaRefresh.add(dt, true);
                    if (s.areaCount != null && s.areaCount.done() && s.holesAt != before) { // its plan sent: count the same box again
                        if (++rounds[0] < PERF_ROUNDS) s.areaCount = new RestorePlan.AreaCount(s.areaCount.box);
                    }
                    h.assertTrue(rounds[0] >= PERF_ROUNDS, "counting the box");
                })
                .thenExecute(() -> {
                    h.assertTrue(holesSent[0] == 0, "#486: no hand-grid holes in Area mode");
                    h.assertTrue(areaSpots[0] > PERF_SIDE * PERF_SIDE, "the box has spots to fill: " + areaSpots[0]);
                    LaserRestoreAreaGameTests.note(off.line("restore off", "every tick"));
                    LaserRestoreAreaGameTests.note(grid.line("grid 15x15", "the count's share, " + RestorePlan.SPOTS_PER_TICK + " spot checks; "
                            + gridCounts[0] + " counts of " + gridSpots[0] + " spots, " + maxSteps[0] + " ticks each at most"));
                    LaserRestoreAreaGameTests.note(moving.line("grid 15x15 aim moving", "the aim a block over every " + PERF_MOVE
                            + " ticks; its plan sent " + lag[0] + " ticks after a move at most"));
                    LaserRestoreAreaGameTests.note(area.line("area 64x64x" + PERF_HIGH, "a share of a chunk counted, " + RestorePlan.AREA_SPOTS_PER_TICK
                            + " spot checks; " + PERF_ROUNDS + " counts of " + areaSpots[0] + " spots"));
                    LaserRestoreAreaGameTests.note(off.target("restore off"));
                    LaserRestoreAreaGameTests.note(grid.target("grid 15x15"));
                    LaserRestoreAreaGameTests.note(moving.target("grid 15x15 aim moving"));
                    LaserRestoreAreaGameTests.note(area.target("area 64x64x" + PERF_HIGH));
                    LaserRestoreAreaGameTests.note(areaRefresh.line("area refresh", "every 10 ticks: the aim, the box and its plan sent"));
                    for (long[] c : forced) level.setChunkForced((int) c[0], (int) c[1], false);
                })
                .thenSucceed();
    }
}
