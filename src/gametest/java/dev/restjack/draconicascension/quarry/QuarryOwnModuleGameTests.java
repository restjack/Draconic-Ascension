package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.vault.VaultGameTests;
import dev.restjack.draconicascension.vault.VaultTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.boxInF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.countIn;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fillF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;
import static dev.restjack.draconicascension.quarry.QuarryModuleGameTests.module;
import static dev.restjack.draconicascension.quarry.QuarryModuleGameTests.runToEnd;

/**
 * #511 part 4b: the Crystal Quarry's own modules. Tier gates and stack limits, Speed / Efficiency on the rate and the
 * cost a block, the Ore Scanner's skip and map, Extra Heads (#520: one chunk shared, a strip each; the tickets; an old save),
 * Auto-Smelt, the top under sand kept (#530, was Safe Edges), Clean Cut, Mob Guard (torches, or a friendly ward), Lava to
 * Power and Rift Output; #530: the retired Overclock and Safe Edges never go in and come out of an old save. Numbers for a test go on its own block ({@link QuarryTile#testTuning},
 * {@link QuarryTile#testEffects}), never in the shared config.
 */
public final class QuarryOwnModuleGameTests {
    private QuarryOwnModuleGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_own_module_gates", box, 40, QuarryOwnModuleGameTests::gates),
                new DAGameTests.Test("quarry_own_module_speed", box, 200, QuarryOwnModuleGameTests::speed),
                new DAGameTests.Test("quarry_own_module_efficiency", box, 200, QuarryOwnModuleGameTests::efficiency),
                new DAGameTests.Test("quarry_own_module_retired", box, 40, QuarryOwnModuleGameTests::retired),
                new DAGameTests.Test("quarry_own_module_ore_scanner", box, 200, QuarryOwnModuleGameTests::oreScanner),
                new DAGameTests.Test("quarry_own_module_head_fee", box, 200, QuarryOwnModuleGameTests::headFee),
                new DAGameTests.Test("quarry_own_module_head_tickets", box, 400, QuarryOwnModuleGameTests::headTickets),
                new DAGameTests.Test("quarry_heads_old_save", box, 400, QuarryOwnModuleGameTests::headsOldSave), // #520
                new DAGameTests.Test("quarry_heads_break_fx", box, 400, QuarryOwnModuleGameTests::headsBreakFx), // #526
                new DAGameTests.Test("quarry_own_module_auto_smelt", box, 200, QuarryOwnModuleGameTests::autoSmelt),
                new DAGameTests.Test("quarry_top_under_sand_kept", box, 200, QuarryOwnModuleGameTests::topUnderSand),
                new DAGameTests.Test("quarry_own_module_clean_cut", box, 200, QuarryOwnModuleGameTests::cleanCut),
                new DAGameTests.Test("quarry_own_module_mob_guard", box, 200, QuarryOwnModuleGameTests::mobGuard),
                new DAGameTests.Test("quarry_own_module_mob_guard_ward", box, 200, QuarryOwnModuleGameTests::mobGuardWard),
                new DAGameTests.Test("quarry_own_module_lava_power", box, 200, QuarryOwnModuleGameTests::lavaPower),
                new DAGameTests.Test("quarry_own_module_rift_output", box, 200, QuarryOwnModuleGameTests::riftOutput),
                new DAGameTests.Test("quarry_own_module_rift_output_tank", box, 200, QuarryOwnModuleGameTests::riftOutputTank),
                new DAGameTests.Test("quarry_pick_up_items", box, 400, QuarryOwnModuleGameTests::pickUpItems));
    }

    static String id(QuarryModules.Kind k) {
        return "quarry_module_" + k.key;
    }

    static void put(GameTestHelper h, QuarryTile t, QuarryModules.Kind k) {
        QuarryModuleGameTests.put(h, t, id(k));
    }

    static String refused(GameTestHelper h, QuarryTile t, QuarryModules.Kind k) {
        ItemStack st = module(h, id(k));
        String no = t.insertModule(null, st);
        h.assertTrue(no == null || st.getCount() == 1, "a refused module is not used up");
        return no;
    }

    /** A formed quarry of {@code tier} with its power full, a chest at the back, nothing set yet. */
    static QuarryTile quarry(GameTestHelper h, Site s, int tier, double speed) {
        QuarryTile t = build(h, s, tier, true);
        t.testTuning = fast(speed);
        // the module costs this file's numbers are worked out from, not the run folder's server config: a config file
        // written before a default changed keeps its old value and would fail the cost checks
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        h.setBlock(s.backCasing().above(), Blocks.CHEST);
        return t;
    }

    static BlockPos chest(Site s) {
        return s.backCasing().above();
    }

    // ------------------------------------------------------------------ gates and stacks

    /**
     * Drake refuses the Wyvern+, Draconic+ and Chaotic-only modules (module.tier); Speed stacks 1 / 2 / 3 / 4 by tier, then
     * module.stack_full; Extra Head 1 at Draconic, 2 at Chaotic; a Chaotic with 4 Speed and 4 Efficiency is full.
     * Creative's built-in stacks count at the most.
     */
    static void gates(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile d = build(h, s, QuarryMath.DRAKE, true);
        for (QuarryModules.Kind k : List.of(QuarryModules.Kind.ORE_SCANNER, QuarryModules.Kind.AUTO_SMELT, QuarryModules.Kind.EXTRA_HEAD,
                QuarryModules.Kind.LAVA_POWER, QuarryModules.Kind.RIFT_OUTPUT))
            h.assertValueEqual(refused(h, d, k), "module.tier", "Drake refuses " + k.key);
        put(h, d, QuarryModules.Kind.SPEED);
        h.assertValueEqual(refused(h, d, QuarryModules.Kind.SPEED), "module.stack_full", "Drake: one Speed");
        put(h, d, QuarryModules.Kind.MOB_GUARD);
        h.assertValueEqual(refused(h, d, QuarryModules.Kind.CLEAN_CUT), "module.slots_full", "Drake: two slots");
        int[] want = {1, 2, 3, 4};
        int[] tiers = {QuarryMath.DRAKE, QuarryMath.WYVERN, QuarryMath.DRACONIC, QuarryMath.CHAOTIC};
        for (int i = 0; i < tiers.length; i++) {
            h.assertValueEqual(QuarryModules.Kind.SPEED.stackLimit(tiers[i]), want[i], "Speed stack at tier " + tiers[i]);
            h.assertValueEqual(QuarryModules.Kind.EFFICIENCY.stackLimit(tiers[i]), want[i], "Efficiency stack at tier " + tiers[i]);
        }
        // a Chaotic one: four Speed, four Efficiency, then full
        h.setBlock(s.controller(), Quarries.CONTROLLERS.get(QuarryMath.CHAOTIC).get());
        QuarryTile c = h.getBlockEntity(s.controller(), QuarryTile.class);
        c.testFeature = true;
        c.testEffects = QuarryModules.Effects.DEFAULT;
        put(h, c, QuarryModules.Kind.EXTRA_HEAD);
        put(h, c, QuarryModules.Kind.EXTRA_HEAD);
        h.assertValueEqual(refused(h, c, QuarryModules.Kind.EXTRA_HEAD), "module.stack_full", "Chaotic: two Extra Heads");
        ok(h, c.takeModule(null, 0), "Extra Head out");
        ok(h, c.takeModule(null, 0), "Extra Head out");
        for (int i = 0; i < 4; i++) put(h, c, QuarryModules.Kind.SPEED);
        h.assertValueEqual(refused(h, c, QuarryModules.Kind.SPEED), "module.stack_full", "Chaotic: four Speed");
        for (int i = 0; i < 4; i++) put(h, c, QuarryModules.Kind.EFFICIENCY);
        h.assertValueEqual(refused(h, c, QuarryModules.Kind.CLEAN_CUT), "module.slots_full", "Chaotic: eight slots full");
        h.assertValueEqual(c.activeModules().count(QuarryModules.Kind.SPEED), 4, "four Speed at work");
        // Draconic: one Extra Head (two heads)
        h.setBlock(s.controller(), Quarries.CONTROLLERS.get(QuarryMath.DRACONIC).get());
        QuarryTile dr = h.getBlockEntity(s.controller(), QuarryTile.class);
        dr.testFeature = true;
        put(h, dr, QuarryModules.Kind.EXTRA_HEAD);
        h.assertValueEqual(refused(h, dr, QuarryModules.Kind.EXTRA_HEAD), "module.stack_full", "Draconic: one Extra Head");
        h.assertValueEqual(dr.activeHeads(), 2, "Draconic: two heads");
        // Creative: stacks at the most once switched on
        h.setBlock(s.controller(), Quarries.CONTROLLERS.get(QuarryMath.CREATIVE).get());
        QuarryTile cr = h.getBlockEntity(s.controller(), QuarryTile.class);
        cr.testFeature = true;
        cr.testEffects = QuarryModules.Effects.DEFAULT;
        h.assertTrue(!cr.activeModules().has(QuarryModules.Kind.SPEED), "Creative: off at first");
        ok(h, cr.switchModule(null, QuarryModules.Kind.SPEED, true), "Creative Speed on");
        ok(h, cr.switchModule(null, QuarryModules.Kind.EXTRA_HEAD, true), "Creative Extra Head on");
        h.assertValueEqual(cr.switchModule(null, QuarryModules.Kind.OVERCLOCK, true), "module.none", "Creative has no Overclock (#530)");
        h.assertValueEqual(cr.activeModules().count(QuarryModules.Kind.SPEED), 4, "Creative Speed stacks four");
        h.assertValueEqual(cr.activeHeads(), 3, "Creative: three heads");
        h.succeed();
    }

    // ------------------------------------------------------------------ rate and cost

    /** Mines F's cobblestone at {@code speed} and checks the blocks mined in 20 ticks once it runs. */
    static void rate(GameTestHelper h, QuarryTile t, int min, int max, Runnable more) {
        long[] from = {0};
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertTrue(t.mined.get() > 0, "it mines"))
                .thenExecute(() -> from[0] = t.mined.get())
                .thenIdle(20)
                .thenExecute(() -> {
                    long n = t.mined.get() - from[0];
                    h.assertTrue(n >= min && n <= max, n + " blocks in 20 ticks (want " + min + " to " + max + ")");
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.RUNNING, "still running");
                    more.run();
                })
                .thenSucceed();
    }

    /** Drake at 1 block a tick, one Speed: +50% (30 in 20 ticks), the cost a block +50% (5,100 to 7,650: the power rule, 1.5x). */
    static void speed(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 3, Blocks.COBBLESTONE);
        QuarryTile t = quarry(h, s, QuarryMath.DRAKE, 20);
        t.testEffects = QuarryModules.Effects.DEFAULT;
        laneToF(h, t, s, 1);
        put(h, t, QuarryModules.Kind.SPEED);
        h.assertTrue(Math.abs(QuarryModules.speedFactor(t.effects(), t.activeModules()) - 1.5) < 1e-9, "one Speed: 1.5x");
        rate(h, t, 28, 32, () -> h.assertValueEqual(t.costPerBlock(), 7_650L, "the cost a block 1.5x"));
    }

    /** Drake at 1 block a tick, one Efficiency: -25% (15 in 20 ticks), the cost a block -20% (5,100 to 4,080). */
    static void efficiency(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 3, Blocks.COBBLESTONE);
        QuarryTile t = quarry(h, s, QuarryMath.DRAKE, 20);
        t.testEffects = QuarryModules.Effects.DEFAULT;
        laneToF(h, t, s, 1);
        put(h, t, QuarryModules.Kind.EFFICIENCY);
        rate(h, t, 13, 17, () -> h.assertValueEqual(t.costPerBlock(), 4_080L, "the cost a block -20%"));
    }

    /**
     * #530: Overclock, Safe Edges and the Laser Muffler never go in (module.retired.*, the item is not used up). An old
     * save of a Chaotic one with Overclock, Safe Edges, a Muffler (on) and a Speed: it loads with the Speed in its slot,
     * the three retired ones held (then into the chest, never lost), and the Sound volume at the Muffler's 20%.
     */
    static void retired(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile c = quarry(h, s, QuarryMath.CHAOTIC, 20);
        h.assertValueEqual(refused(h, c, QuarryModules.Kind.OVERCLOCK), "module.retired.overclock", "Overclock refused");
        h.assertValueEqual(refused(h, c, QuarryModules.Kind.SAFE_EDGES), "module.retired.safe_edges", "Safe Edges refused");
        ItemStack muffler = module(h, "item_drake_laser_muffler");
        h.assertValueEqual(c.insertModule(null, muffler), "module.retired.muffler", "the Muffler refused");
        h.assertTrue(muffler.getCount() == 1, "not used up");
        h.assertTrue(c.fitted().isEmpty(), "nothing went in");

        net.minecraft.nbt.CompoundTag old = c.save.data(false);
        net.minecraft.nbt.CompoundTag mods = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.ListTag items = new net.minecraft.nbt.ListTag();
        for (String id : new String[]{"quarry_module_overclock", "quarry_module_speed", "quarry_module_safe_edges", "item_drake_laser_muffler"})
            items.add(net.minecraft.nbt.StringTag.valueOf("draconicascension:" + id));
        mods.put("items", items);
        old.put("mods", mods);
        old.remove("vol");
        c.save.load(old, false);
        h.assertValueEqual(c.fitted().size(), 1, "only the Speed stays in");
        h.assertTrue(c.fitted().getFirst().kind() == QuarryModules.Kind.SPEED, "the Speed");
        h.assertValueEqual(c.held.get(), 3, "the three retired ones held, never lost");
        h.assertValueEqual((int) c.volume.get(), QuarryVolume.MUFFLED, "a Muffler on: the Sound volume at 20%");
        h.assertTrue(c.activeModules().on().equals(java.util.Set.of(QuarryModules.Kind.SPEED)), "only the Speed at work");
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(c.held.get(), 0, "they go to the chest"))
                .thenExecute(() -> {
                    h.assertValueEqual(countIn(h, chest(s), Quarries.MODULE_ITEMS.get(QuarryModules.Kind.OVERCLOCK).get()), 1, "Overclock in the chest");
                    h.assertValueEqual(countIn(h, chest(s), Quarries.MODULE_ITEMS.get(QuarryModules.Kind.SAFE_EDGES).get()), 1, "Safe Edges in the chest");
                    h.assertValueEqual(countIn(h, chest(s), module(h, "item_drake_laser_muffler").getItem()), 1, "the Muffler in the chest");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ Ore Scanner

    /**
     * Wyvern, a box over F's last row (stone only) and the next chunk south (two diamond ores): F's piece is scanned and
     * skipped (its stone stays); the south piece is mined; the map has both chunks with their states and ores.
     */
    static void oreScanner(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int x = 0; x < 4; x++) {
            h.setBlock(s.inF(x, 1, 15), Blocks.STONE);
            h.setBlock(s.inF(x, 1, 16), x % 2 == 0 ? Blocks.DIAMOND_ORE : Blocks.STONE);
        }
        QuarryTile t = quarry(h, s, QuarryMath.WYVERN, 400);
        boxInF(h, t, s, 0, 1, 15, 3, 1, 16);
        put(h, t, QuarryModules.Kind.ORE_SCANNER);
        long f = ChunkPos.pack(h.absolutePos(s.inF(0, 0, 15))), south = ChunkPos.pack(h.absolutePos(s.inF(0, 0, 16)));
        long[] first = {0};
        runToEnd(h, t, () -> {
            h.assertValueEqual(t.testScanned, 2, "two pieces scanned");
            for (int x = 0; x < 4; x++) h.assertBlockPresent(Blocks.STONE, s.inF(x, 1, 15));
            h.assertValueEqual(t.mined.get(), 4L, "only the south piece mined");
            h.assertValueEqual(countIn(h, chest(s), Items.DIAMOND), 2, "two diamonds");
            int[][] map = QuarryTile.mapOf(t.map.get());
            h.assertValueEqual(map.length, 2, "two pieces on the map");
            for (int[] p : map) {
                if (ChunkPos.pack(p[0], p[1]) == f) {
                    h.assertValueEqual(p[2], (int) QuarryTile.MAP_SKIPPED, "F skipped");
                    h.assertValueEqual(p[3], 0, "F: no ores");
                } else {
                    h.assertTrue(ChunkPos.pack(p[0], p[1]) == south, "the south chunk");
                    h.assertValueEqual(p[2], (int) QuarryTile.MAP_DONE, "south done");
                    h.assertValueEqual(p[3], 2, "south: two ores");
                }
            }
        });
    }

    // ------------------------------------------------------------------ Extra Head

    /** The box's column in the controller's own chunk, next to F (relative to F). */
    static int ownX(Site s) {
        return s.dir() == QuarryMath.EAST ? -1 : 16;
    }

    /**
     * Draconic with an Extra Head, a box of two blocks in the controller's chunk and two in F: the heads mine a piece each
     * side by side (the first two blocks from different chunks), each at its own fee (no fee in its own chunk, +2% in F),
     * both with the Extra Head's +10%.
     */
    static void headFee(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        int ox = ownX(s), fx = ox < 0 ? 0 : 15;
        for (int z = 0; z < 2; z++) {
            h.setBlock(s.inF(ox, 1, z), Blocks.DIRT);
            h.setBlock(s.inF(fx, 1, z), Blocks.DIRT);
        }
        QuarryTile t = quarry(h, s, QuarryMath.DRACONIC, 20);
        boxInF(h, t, s, Math.min(ox, fx), 1, 0, Math.max(ox, fx), 1, 1);
        put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        t.testLog = new ArrayList<>();
        long full = t.energy.getOPStored();
        QuarryModules.Costs c = t.moduleCosts();
        int pct = QuarryModules.percent(c, QuarryModules.Kind.EXTRA_HEAD, 1);
        h.assertValueEqual(pct, 10, "Extra Head +10%");
        long near = QuarryModules.withPercent(QuarryMath.cost(t.testTuning, QuarryMath.DRACONIC, 0), pct);
        long far = QuarryModules.withPercent(QuarryMath.cost(t.testTuning, QuarryMath.DRACONIC, 1), pct);
        runToEnd(h, t, () -> {
            h.assertValueEqual(t.mined.get(), 4L, "four mined");
            h.assertValueEqual(full - t.energy.getOPStored(), 2 * near + 2 * far, "each block pays its chunk's fee");
            h.assertTrue(near != far, "the fees differ");
            // #520: the heads share a chunk, each its own strip of it
            long a = ChunkPos.pack(t.testLog.get(0)), b = ChunkPos.pack(t.testLog.get(1));
            h.assertValueEqual(a, b, "the first two blocks from one chunk");
            h.assertTrue(t.testLog.get(0).getZ() != t.testLog.get(1).getZ(), "the first two blocks from two strips");
        });
    }

    /**
     * Draconic with an Extra Head and chunk loading on, a box over F's last row and the chunk south of it: #520 both heads
     * work in one chunk, so it holds two chunks (its own and the one being mined) and the extra head works its own
     * strip (the east half); then both go on to the south chunk; done: none.
     */
    static void headTickets(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int x = 0; x < 2; x++)
            for (int y = 1; y <= 3; y++)
                for (int z = 15; z <= 16; z++) h.setBlock(s.inF(x, y, z), Blocks.COBBLESTONE);
        QuarryTile t = quarry(h, s, QuarryMath.DRACONIC, 2);
        t.testTuning = fast(2).withLoading(true, false);
        boxInF(h, t, s, 0, 1, 15, 1, 3, 16);
        put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        ServerLevel level = h.getLevel();
        BlockPos owner = h.absolutePos(s.controller());
        long f = ChunkPos.pack(h.absolutePos(s.inF(0, 0, 15))), south = ChunkPos.pack(h.absolutePos(s.inF(0, 0, 16)));
        long[] first = {0};
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertTrue(t.mined.get() >= 2, "both heads at work"))
                .thenWaitUntil(() -> h.assertTrue(t.headStrip(1) != null, "the extra head has a strip"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.heads(), 2, "two heads");
                    h.assertValueEqual(t.heldChunks(), 2, "its own chunk and the one mined");
                    int[] pieces = t.headPieces();
                    h.assertValueEqual(pieces[1], pieces[0], "one piece for both");
                    QuarryMath.Part strip = t.headStrip(1);
                    int[] piece = QuarryTile.framePiece(t.frame.get());
                    h.assertTrue(strip != null && piece != null && strip.x0() > piece[0] && strip.x1() == piece[2], "the extra head's strip is the east half");
                    first[0] = ChunkPos.pack(piece[0] >> 4, piece[1] >> 4);
                    h.assertTrue(first[0] == f || first[0] == south, "a chunk of the box");
                    h.assertTrue(QuarryTickets.holds(level, owner, first[0]), "the chunk mined is held");
                    h.assertTrue(!QuarryTickets.holds(level, owner, first[0] == f ? south : f), "the other chunk not yet");
                })
                .thenWaitUntil(() -> h.assertTrue(QuarryTickets.holds(level, owner, first[0] == f ? south : f), "then the other chunk"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.heldChunks(), 2, "still two");
                    int[] pieces = t.headPieces();
                    h.assertValueEqual(pieces[1], pieces[0], "both on the other chunk");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenIdle(1)
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 12L, "all twelve mined");
                    h.assertValueEqual(t.heldChunks(), 0, "done: every chunk let go");
                })
                .thenSucceed();
    }

    /**
     * #520: a save from before the heads shared a chunk: the built-in head part way down F's last row, the Extra Head part
     * way down the chunk south of it (its own chunk, as heads worked then). Loaded, the Extra Head gives its piece back
     * and joins the built-in head's piece; the job carries on, both heads end up on the south chunk too, and every block
     * of the box is mined once.
     */
    static void headsOldSave(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int x = 0; x < 2; x++)
            for (int y = 1; y <= 3; y++)
                for (int z = 15; z <= 16; z++) h.setBlock(s.inF(x, y, z), Blocks.COBBLESTONE);
        QuarryTile t = quarry(h, s, QuarryMath.DRACONIC, 2);
        boxInF(h, t, s, 0, 1, 15, 1, 3, 16);
        put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertTrue(t.mined.get() >= 1, "it mined"))
                .thenExecute(() -> {
                    ok(h, t.stop(null), "Stop");
                    CompoundTag saved = t.save.data(false);
                    int i = saved.getIntOr("index", 0), top = saved.getIntOr("top", 0);
                    h.assertTrue(saved.contains("split"), "saved with the shared-chunk mark");
                    // the save as it was before #520: no mark, and the Extra Head on the other piece, its top layer part mined
                    saved.remove("split");
                    saved.remove("sdone");
                    net.minecraft.nbt.ListTag hs = new net.minecraft.nbt.ListTag();
                    hs.add(new net.minecraft.nbt.IntArrayTag(new int[]{1 - i, top, top, 1}));
                    saved.put("heads", hs);
                    saved.putInt("next", 2);
                    t.save.load(saved, false);
                    h.assertValueEqual(t.heads(), 2, "loaded: two heads");
                    int[] pieces = t.headPieces();
                    h.assertTrue(pieces[0] != pieces[1], "loaded: a piece each, as saved");
                    ok(h, t.start(null), "Start again");
                })
                .thenWaitUntil(() -> {
                    h.assertValueEqual(t.stateNow(), QuarryMath.State.RUNNING, "running again");
                    int[] pieces = t.headPieces();
                    h.assertValueEqual(pieces[1], pieces[0], "both heads on one piece");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 12L, "every block mined once");
                    for (int x = 0; x < 2; x++)
                        for (int y = 1; y <= 3; y++)
                            for (int z = 15; z <= 16; z++) h.assertBlockPresent(Blocks.AIR, s.inF(x, y, z));
                    h.assertValueEqual(countIn(h, chest(s), Items.COBBLESTONE), 12, "twelve in the chest");
                })
                .thenSucceed();
    }

    /**
     * #526: Draconic with an Extra Head mining two layers of F fast (2 blocks a tick a head). Each head's block is sent
     * (both heads in their own strip), and at most every {@link QuarryFrame#HEAD_GAP} ticks; break effects go at most
     * once every {@link QuarryFrame#BREAK_GAP} ticks a head, however fast it mines.
     */
    static void headsBreakFx(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 2, Blocks.COBBLESTONE);
        QuarryTile t = quarry(h, s, QuarryMath.DRACONIC, 40);
        boxInF(h, t, s, 0, 1, 0, 15, 2, 15);
        put(h, t, QuarryModules.Kind.EXTRA_HEAD);
        long[] from = {0};
        int[] sent = {0}, fx = {0};
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> {
                    long[] at = t.headBlocksNow();
                    h.assertValueEqual(at.length, 2, "a block for each head");
                    h.assertTrue(at[0] != QuarryFrame.NO_HEAD && at[1] != QuarryFrame.NO_HEAD, "both heads at work");
                    int z0 = h.absolutePos(s.inF(0, 0, 0)).getZ();
                    int a = BlockPos.getZ(at[0]) - z0, b = BlockPos.getZ(at[1]) - z0;
                    h.assertTrue(a >= 0 && a < 8 && b >= 8 && b < 16, "each head in its own strip: rows " + a + " and " + b);
                })
                .thenExecute(() -> {
                    from[0] = h.getLevel().getGameTime();
                    sent[0] = t.testHeadsSent;
                    fx[0] = t.testBreakFx;
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    long ticks = h.getLevel().getGameTime() - from[0];
                    int heads = t.testHeadsSent - sent[0], breaks = t.testBreakFx - fx[0];
                    h.assertTrue(t.mined.get() > 100, "it mined fast: " + t.mined.get());
                    h.assertTrue(heads >= 1 && heads <= ticks / QuarryFrame.HEAD_GAP + 1, heads + " head updates in " + ticks + " ticks");
                    h.assertTrue(breaks >= 2 && breaks <= 2 * (ticks / QuarryFrame.BREAK_GAP + 1), breaks + " break effects in " + ticks + " ticks");
                    ok(h, t.stop(null), "Stop");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ the other modules

    /** Wyvern, Auto-Smelt: four iron ores give four iron ingots, no raw iron. */
    static void autoSmelt(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int x = 0; x < 4; x++) h.setBlock(s.inF(x, 1, 0), Blocks.IRON_ORE);
        QuarryTile t = quarry(h, s, QuarryMath.WYVERN, 400);
        boxInF(h, t, s, 0, 1, 0, 3, 1, 0);
        put(h, t, QuarryModules.Kind.AUTO_SMELT);
        runToEnd(h, t, () -> {
            h.assertValueEqual(countIn(h, chest(s), Items.IRON_INGOT), 4, "four ingots");
            h.assertValueEqual(countIn(h, chest(s), Items.RAW_IRON), 0, "no raw iron");
            h.assertValueEqual(t.testSmelted, 4, "four smelted");
        });
    }

    /**
     * #530 (Safe Edges folded in): a box one block high, sand over two of its four blocks and nothing over the others; with
     * no module the two under the sand stay (nothing falls in), the other two are mined. Sand beside the edge (it can't
     * fall in) changes nothing.
     */
    static void topUnderSand(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int x = 0; x < 4; x++) h.setBlock(s.inF(x, 1, 0), Blocks.COBBLESTONE);
        h.setBlock(s.inF(0, 2, 0), Blocks.SAND);
        h.setBlock(s.inF(3, 2, 0), Blocks.GRAVEL);
        h.setBlock(s.inF(1, 1, 1), Blocks.SAND);
        QuarryTile t = quarry(h, s, QuarryMath.DRAKE, 400);
        boxInF(h, t, s, 0, 1, 0, 3, 1, 0);
        runToEnd(h, t, () -> {
            h.assertBlockPresent(Blocks.COBBLESTONE, s.inF(0, 1, 0));
            h.assertBlockPresent(Blocks.COBBLESTONE, s.inF(3, 1, 0));
            h.assertBlockPresent(Blocks.SAND, s.inF(0, 2, 0));
            h.assertBlockPresent(Blocks.GRAVEL, s.inF(3, 2, 0));
            for (int x = 1; x <= 2; x++) h.assertBlockPresent(Blocks.AIR, s.inF(x, 1, 0));
            h.assertValueEqual(t.testEdgeKept, 2, "two kept under the sand and gravel");
            h.assertValueEqual(t.mined.get(), 2L, "two mined");
        });
    }

    /** Drake, Clean Cut, a box one block high under gravel: each cobblestone mined goes back, so no gravel falls in. */
    static void cleanCut(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int x = 0; x < 4; x++) {
            h.setBlock(s.inF(x, 1, 0), Blocks.COBBLESTONE);
            h.setBlock(s.inF(x, 2, 0), Blocks.GRAVEL);
        }
        QuarryTile t = quarry(h, s, QuarryMath.DRAKE, 400);
        boxInF(h, t, s, 0, 1, 0, 3, 1, 0);
        put(h, t, QuarryModules.Kind.CLEAN_CUT);
        runToEnd(h, t, () -> {
            h.assertValueEqual(t.testCleanCut, 4, "four put back");
            for (int x = 0; x < 4; x++) {
                h.assertBlockPresent(Blocks.COBBLESTONE, s.inF(x, 1, 0));
                h.assertBlockPresent(Blocks.GRAVEL, s.inF(x, 2, 0));
            }
            h.assertValueEqual(countIn(h, chest(s), Items.COBBLESTONE), 0, "the cobblestone went back");
        });
    }

    /** Drake, Mob Guard, F's lane with 8 torches in the chest: a torch every 8 blocks on F's floor (4), 4 left. */
    static void mobGuard(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        h.setBlock(s.inF(0, 1, 0), Blocks.DIRT);
        QuarryTile t = quarry(h, s, QuarryMath.DRAKE, 400);
        laneToF(h, t, s, 1);
        put(h, t, QuarryModules.Kind.MOB_GUARD);
        h.getBlockEntity(chest(s), net.minecraft.world.level.block.entity.ChestBlockEntity.class).setItem(0, new ItemStack(Items.TORCH, 8));
        runToEnd(h, t, () -> {
            h.assertValueEqual(t.testTorches, 4, "four torches");
            for (int x = 4; x < 16; x += 8)
                for (int z = 4; z < 16; z += 8) h.assertBlockPresent(Blocks.TORCH, s.inF(x, 1, z));
            h.assertValueEqual(countIn(h, chest(s), Items.TORCH), 4, "four left");
            h.assertValueEqual(t.testWardLinked, 0, "no ward");
        });
    }

    /** Mob Guard under the owner's own Creative Ward Crystal: it links to the ward and lights nothing. */
    static void mobGuardWard(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        h.setBlock(s.inF(0, 1, 0), Blocks.DIRT);
        ServerPlayer p = VaultGameTests.player(h);
        BlockPos ward = s.inF(8, 1, 8);
        h.setBlock(ward, dev.restjack.draconicascension.ward.WardCrystals.CREATIVE.get());
        CompoundTag wt = new CompoundTag();
        wt.putString("wc_owner", p.getUUID().toString());
        h.getBlockEntity(ward, dev.restjack.draconicascension.ward.WardCrystalTile.class).readExtraNBT(wt);
        QuarryTile t = quarry(h, s, QuarryMath.DRAKE, 400);
        t.owner.placed(p);
        laneToF(h, t, s, 1);
        put(h, t, QuarryModules.Kind.MOB_GUARD);
        h.getBlockEntity(chest(s), net.minecraft.world.level.block.entity.ChestBlockEntity.class).setItem(0, new ItemStack(Items.TORCH, 8));
        runToEnd(h, t, () -> {
            h.assertValueEqual(t.testWardLinked, 1, "linked to the ward");
            h.assertValueEqual(t.testTorches, 0, "no torches");
            h.assertValueEqual(countIn(h, chest(s), Items.TORCH), 8, "all eight left");
        });
    }

    /** Draconic, Lava to Power, a box of four enclosed lava sources: each pumped for 20,000 OP less its cost as a block. */
    static void lavaPower(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int x = 3; x <= 8; x++)
            for (int z = 4; z <= 6; z++) h.setBlock(s.inF(x, 1, z), Blocks.STONE);
        for (int x = 4; x <= 7; x++) h.setBlock(s.inF(x, 1, 5), Blocks.LAVA);
        QuarryTile t = quarry(h, s, QuarryMath.DRACONIC, 400);
        t.testEffects = QuarryModules.Effects.DEFAULT;
        t.energy.modifyEnergyStored(1_000_000L - t.energy.getOPStored());
        boxInF(h, t, s, 4, 1, 5, 7, 1, 5);
        put(h, t, QuarryModules.Kind.LAVA_POWER);
        long each = QuarryModules.withPercent(QuarryMath.cost(t.testTuning, QuarryMath.DRACONIC, 1), t.moduleCosts().lavaPower());
        runToEnd(h, t, () -> {
            h.assertValueEqual(t.testLava, 4, "four lava sources pumped");
            for (int x = 4; x <= 7; x++) h.assertBlockPresent(Blocks.AIR, s.inF(x, 1, 5));
            h.assertValueEqual(t.energy.getOPStored(), 1_000_000L + 4 * (QuarryModules.Effects.DEFAULT.lavaOP() - each), "power gained");
        });
    }

    /**
     * Rift Output linked by sneak-using it on the owner's Rift Vault, then put in a Draconic quarry the same player owns
     * (no chest): the four dirt it mines go straight to the vault's channel.
     */
    static void riftOutput(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int x = 0; x < 4; x++) h.setBlock(s.inF(x, 1, 0), Blocks.DIRT);
        ServerPlayer p = VaultGameTests.player(h);
        BlockPos at = s.inF(8, 1, 8);
        VaultTile v = VaultGameTests.placeFresh(h, p, at);
        UUID channel = v.channelId();
        QuarryTile t = build(h, s, QuarryMath.DRACONIC, true);
        t.testTuning = fast(400);
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        t.owner.placed(p);
        boxInF(h, t, s, 0, 1, 0, 3, 1, 0);
        ItemStack mod = module(h, id(QuarryModules.Kind.RIFT_OUTPUT));
        p.setItemInHand(InteractionHand.MAIN_HAND, mod);
        p.setShiftKeyDown(true);
        BlockPos abs = h.absolutePos(at);
        mod.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(abs.getCenter(), Direction.UP, abs, false)));
        CompoundTag link = QuarryModuleItem.link(mod);
        h.assertTrue(link != null && channel.toString().equals(link.getStringOr("id", "")), "linked to the vault's channel");
        ok(h, t.insertModule(null, mod), "Rift Output in");
        h.assertTrue(t.riftLink() != null, "the quarry keeps the link");
        runToEnd(h, t, () -> {
            h.assertValueEqual(t.testRiftSent, 4, "four sent");
            long dirt = VaultGameTests.contents(VaultGameTests.storage(h, channel)).getOrDefault(ItemResource.of(Items.DIRT), 0L);
            h.assertValueEqual(dirt, 4L, "four dirt in the vault");
            h.assertValueEqual(t.held.get(), 0, "nothing held");
        });
    }

    /**
     * #576: Drain only with Rift Output linked to a Rift Tank (sneak + use on it): the three water sources go to that
     * tank's channel first, not to the tank touching a casing; the Vault link is not needed for liquids.
     */
    static void riftOutputTank(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 2, Blocks.DIRT);
        for (int x = 3; x <= 5; x++) h.setBlock(s.inF(x, 2, 5), Blocks.WATER);
        ServerPlayer p = VaultGameTests.player(h);
        BlockPos riftAt = s.inF(12, 3, 12);
        h.setBlock(riftAt, dev.restjack.draconicascension.tank.Tanks.block(0));
        var rift = h.getBlockEntity(riftAt, dev.restjack.draconicascension.tank.TankTile.class);
        rift.keyForTest(net.minecraft.world.item.DyeColor.LIME.getId(), net.minecraft.world.item.DyeColor.CYAN.getId(), net.minecraft.world.item.DyeColor.BROWN.getId());
        QuarryTile t = build(h, s, QuarryMath.DRACONIC, true);
        t.testTuning = fast(400);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        t.testEffects = QuarryModules.Effects.DEFAULT;
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        t.owner.placed(p);
        BlockPos nearAt = s.backCasing().above(); // a tank touching a casing (Out at first): second in line
        h.setBlock(nearAt, dev.restjack.draconicascension.tank.Tanks.block(0));
        var near = h.getBlockEntity(nearAt, dev.restjack.draconicascension.tank.TankTile.class);
        near.keyForTest(net.minecraft.world.item.DyeColor.PINK.getId(), net.minecraft.world.item.DyeColor.PINK.getId(), net.minecraft.world.item.DyeColor.GRAY.getId());
        boxInF(h, t, s, 2, 1, 3, 9, 2, 7);
        QuarryModuleGameTests.put(h, t, "item_drake_laser_liquid_void");
        var water = net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.WATER);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ItemStack mod = module(h, id(QuarryModules.Kind.RIFT_OUTPUT));
                    p.setItemInHand(InteractionHand.MAIN_HAND, mod);
                    p.setShiftKeyDown(true);
                    BlockPos abs = h.absolutePos(riftAt);
                    mod.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(abs.getCenter(), Direction.UP, abs, false)));
                    CompoundTag link = QuarryModuleItem.link(mod);
                    h.assertTrue(link != null && rift.channelKey().equals(link.getStringOr("tank", "")), "linked to the tank's channel");
                    h.assertTrue(link.getStringOr("id", "").isEmpty(), "no Vault link");
                    ok(h, t.insertModule(null, mod), "Rift Output in");
                    ok(h, t.setInfo(null, QuarryTile.INFO_DRAIN, true), "Drain only on");
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.testRiftTanked, 3, "three sources to the Rift Tank channel");
                    h.assertValueEqual(t.testTanked, 0, "none to the touching tank");
                    h.assertValueEqual(t.mined.get(), 0L, "nothing mined");
                    h.assertTrue(rift.channel().store.drain(water, Long.MAX_VALUE, true) == 3000, "3,000 mB in the linked channel");
                    h.assertTrue(near.channel().store.drain(water, Long.MAX_VALUE, true) == 0, "the touching tank stays empty");
                })
                .thenSucceed();
    }

    /**
     * #588: two diamonds lying in the piece being mined go to the chest (built in, no module) about once a second; an
     * item still under its pickup delay (just thrown by a player) stays where it is.
     */
    static void pickUpItems(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        fillF(h, s, 1, 1, Blocks.DIRT);
        QuarryTile t = quarry(h, s, QuarryMath.DRAKE, 0.5);
        boxInF(h, t, s, 2, 1, 2, 5, 1, 5);
        var lvl = h.getLevel();
        BlockPos a = h.absolutePos(s.inF(3, 2, 3)), b = h.absolutePos(s.inF(4, 2, 4));
        var loose = new net.minecraft.world.entity.item.ItemEntity(lvl, a.getX() + 0.5, a.getY() + 0.1, a.getZ() + 0.5, new ItemStack(Items.DIAMOND, 2));
        var thrown = new net.minecraft.world.entity.item.ItemEntity(lvl, b.getX() + 0.5, b.getY() + 0.1, b.getZ() + 0.5, new ItemStack(Items.EMERALD));
        loose.setDeltaMovement(0, 0, 0);
        thrown.setDeltaMovement(0, 0, 0);
        thrown.setPickUpDelay(6000);
        lvl.addFreshEntity(loose);
        lvl.addFreshEntity(thrown);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.testPickedUp, 2, "the two diamonds picked up"))
                .thenExecute(() -> {
                    h.assertTrue(!loose.isAlive(), "the diamonds are gone from the pit");
                    h.assertValueEqual(countIn(h, chest(s), Items.DIAMOND), 2, "two diamonds in the chest");
                    h.assertTrue(thrown.isAlive(), "the thrown emerald stays");
                    ok(h, t.stop(null), "Stop");
                    thrown.discard();
                })
                .thenSucceed();
    }
}
