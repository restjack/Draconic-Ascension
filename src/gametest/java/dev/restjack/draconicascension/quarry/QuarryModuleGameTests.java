package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.laserdrill.LaserFilter;
import dev.restjack.draconicascension.tank.TankTile;
import dev.restjack.draconicascension.tank.Tanks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.countIn;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #511 part 4a: the Crystal Quarry's modules (the Laser Drill's module items). Slots per tier and what is refused (one of
 * each, Fortune with Silk Touch, slots full, Creative built in), each module's effect on what is mined (Fortune, Silk
 * Touch, Shears, Liquid Void into a Rift Tank, Filter; old Ores only saves), the retired Muffler, the cost a block and the estimate,
 * the Creative switches, and the upgrade keeping the job and modules (extra modules held, never lost). Numbers for a test
 * go on its own block ({@link QuarryTile#testTuning}, {@link QuarryTile#testCosts}), never in the shared config.
 */
public final class QuarryModuleGameTests {
    private QuarryModuleGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_module_slots", box, 40, QuarryModuleGameTests::slots),
                new DAGameTests.Test("quarry_module_fortune", box, 200, QuarryModuleGameTests::fortune),
                new DAGameTests.Test("quarry_module_silk", box, 200, QuarryModuleGameTests::silk),
                new DAGameTests.Test("quarry_module_shears", box, 200, QuarryModuleGameTests::shears),
                new DAGameTests.Test("quarry_module_liquid_void", box, 300, QuarryModuleGameTests::liquidVoid),
                new DAGameTests.Test("quarry_module_filter", box, 200, QuarryModuleGameTests::filter),
                new DAGameTests.Test("quarry_ores_only_removed", box, 200, QuarryModuleGameTests::oresOnlyRemoved),
                new DAGameTests.Test("quarry_sound_volume", box, 40, QuarryModuleGameTests::soundVolume),
                new DAGameTests.Test("quarry_module_cost", box, 200, QuarryModuleGameTests::cost),
                new DAGameTests.Test("quarry_module_creative_switches", box, 40, QuarryModuleGameTests::creativeSwitches),
                new DAGameTests.Test("quarry_module_upgrade_keeps", box, 100, QuarryModuleGameTests::upgradeKeeps));
    }

    /** A Laser Drill module item by its id path, e.g. {@code item_chaotic_laser_fortune}. */
    static ItemStack module(GameTestHelper h, String path) {
        Identifier id = Identifier.fromNamespaceAndPath("draconicascension", path);
        h.assertTrue(BuiltInRegistries.ITEM.containsKey(id), "module item not registered: " + path);
        return new ItemStack(BuiltInRegistries.ITEM.getValue(id));
    }

    static void put(GameTestHelper h, QuarryTile t, String path) {
        ItemStack st = module(h, path);
        ok(h, t.insertModule(null, st), "put in " + path);
        h.assertTrue(st.isEmpty(), "the module item was used up");
    }

    /** A formed quarry of {@code tier} with fast numbers, a chest touching a casing, set to mine F's y 1. */
    static QuarryTile ready(GameTestHelper h, Site s, int tier, BlockPos chest) {
        QuarryTile t = build(h, s, tier, true);
        t.testTuning = fast(400);
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() - t.energy.getOPStored());
        h.setBlock(chest, Blocks.CHEST);
        laneToF(h, t, s, 1);
        return t;
    }

    static void runToEnd(GameTestHelper h, QuarryTile t, Runnable after) {
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenExecute(after)
                .thenSucceed();
    }

    // ------------------------------------------------------------------ slots and refusals

    /**
     * Slots 2 / 4 / 6 / 8 by tier, Creative none (built in). Drake takes two then says full; one of each kind; Silk Touch
     * refused next to Fortune and the other way round; a plain item is no module; Creative refuses (built in).
     */
    static void slots(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        h.assertValueEqual(QuarryModules.slots(QuarryMath.DRAKE), 2, "Drake slots");
        h.assertValueEqual(QuarryModules.slots(QuarryMath.WYVERN), 4, "Wyvern slots");
        h.assertValueEqual(QuarryModules.slots(QuarryMath.DRACONIC), 6, "Draconic slots");
        h.assertValueEqual(QuarryModules.slots(QuarryMath.CHAOTIC), 8, "Chaotic slots");
        h.assertValueEqual(QuarryModules.slots(QuarryMath.CREATIVE), 0, "Creative: built in");
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        put(h, t, "item_wyvern_laser_fortune");
        h.assertValueEqual(t.insertModule(null, module(h, "item_draconic_laser_fortune")), "module.has", "one Fortune only");
        h.assertValueEqual(t.insertModule(null, module(h, "item_drake_laser_silk")), "module.clash", "Silk Touch refused next to Fortune");
        put(h, t, "item_drake_laser_shears");
        ItemStack third = module(h, "item_drake_laser_filter");
        h.assertValueEqual(t.insertModule(null, third), "module.slots_full", "Drake: two slots");
        h.assertTrue(third.getCount() == 1, "a refused module is not used up");
        h.assertValueEqual(t.insertModule(null, new ItemStack(Items.DIAMOND)), "module.not_module", "a diamond is no module");
        h.assertValueEqual(t.fitted().size(), 2, "two fitted");
        // Silk Touch first: Fortune refused
        ok(h, t.takeModule(null, 0), "Fortune out");
        put(h, t, "item_drake_laser_silk");
        h.assertValueEqual(t.insertModule(null, module(h, "item_chaotic_laser_fortune")), "module.clash", "Fortune refused next to Silk Touch");
        // a Wyvern one takes four
        BlockPos other = s.controller().offset(0, 2, 0);
        h.setBlock(other, Quarries.CONTROLLERS.get(QuarryMath.WYVERN).get());
        QuarryTile w = h.getBlockEntity(other, QuarryTile.class);
        for (String m : new String[]{"item_drake_laser_shears", "item_drake_laser_liquid_void", "item_drake_laser_filter", "item_wyvern_laser_restore"})
            put(h, w, m);
        h.assertValueEqual(w.insertModule(null, module(h, "item_drake_laser_silk")), "module.slots_full", "Wyvern: four slots");
        h.setBlock(other.east(), Quarries.CONTROLLERS.get(QuarryMath.CREATIVE).get());
        QuarryTile c = h.getBlockEntity(other.east(), QuarryTile.class);
        h.assertValueEqual(c.insertModule(null, module(h, "item_drake_laser_shears")), "module.built_in", "Creative: built in");
        h.succeed();
    }

    // ------------------------------------------------------------------ effects

    /** Fortune III on 16 diamond ores: more than 16 diamonds (each ore has a 40% chance of one, so 16 ones is all but never). */
    static void fortune(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 16; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIAMOND_ORE);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, QuarryMath.CHAOTIC, chest);
        put(h, t, "item_chaotic_laser_fortune");
        h.assertValueEqual(t.activeModules().fortune(), 3, "Fortune III");
        runToEnd(h, t, () -> h.assertTrue(countIn(h, chest, Items.DIAMOND) > 16, "Fortune gave more: " + countIn(h, chest, Items.DIAMOND)));
    }

    /** Silk Touch: stone comes out as stone (not cobblestone), a diamond ore as the ore block. */
    static void silk(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 1, 0), Blocks.STONE);
        h.setBlock(s.inF(5, 1, 0), Blocks.DIAMOND_ORE);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, QuarryMath.DRAKE, chest);
        put(h, t, "item_drake_laser_silk");
        runToEnd(h, t, () -> {
            h.assertValueEqual(countIn(h, chest, Items.STONE), 4, "stone as stone");
            h.assertValueEqual(countIn(h, chest, Items.COBBLESTONE), 0, "no cobblestone");
            h.assertValueEqual(countIn(h, chest, Items.DIAMOND_ORE), 1, "the ore block");
        });
    }

    /** Shears: kept leaves come out as leaves (a pickaxe gets none). */
    static void shears(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 1, 0), leaves);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, QuarryMath.DRAKE, chest);
        put(h, t, "item_drake_laser_shears");
        runToEnd(h, t, () -> h.assertValueEqual(countIn(h, chest, Items.OAK_LEAVES), 4, "leaves cut as with shears"));
    }

    /**
     * Liquid Void with a Rift Tank touching a casing: four water sources set in stone go into the tank (a bucket each),
     * and the water is gone from the area; the stone is mined as usual.
     */
    static void liquidVoid(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryGameTests.fillF(h, s, 1, 2, Blocks.STONE);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(5 + i, 2, 5), Blocks.WATER);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, QuarryMath.CREATIVE, chest);
        laneToF(h, t, s, 2);
        BlockPos tankAt = s.backCasing().above();
        h.setBlock(tankAt, Tanks.block(0));
        TankTile tank = h.getBlockEntity(tankAt, TankTile.class);
        tank.keyForTest(DyeColor.PINK.getId(), DyeColor.YELLOW.getId(), DyeColor.LIGHT_GRAY.getId());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.switchModule(null, QuarryModules.Kind.LIQUID_VOID, true), "Liquid Void on");
                    ok(h, t.start(null), "Start");
                })
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenIdle(60) // flowing water left behind dries up
                .thenExecute(() -> {
                    h.assertValueEqual(t.testTanked, 4, "four buckets into the tank");
                    h.assertTrue(t.testVoided >= 4, "liquids cleared: " + t.testVoided);
                    var ch = tank.channel();
                    h.assertTrue(ch != null && ch.store.drain(FluidResource.of(Fluids.WATER), Long.MAX_VALUE, true) == 4000, "4,000 mB of water in the tank");
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++)
                            h.assertTrue(h.getBlockState(s.inF(x, 2, z)).getFluidState().isEmpty(), "water left at " + x + ", " + z);
                })
                .thenSucceed();
    }

    /** Filter: cobblestone set to Void is destroyed, the dirt goes to the chest. */
    static void filter(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 3; i++) h.setBlock(s.inF(i, 1, 0), Blocks.COBBLESTONE);
        for (int i = 3; i < 5; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, QuarryMath.DRAKE, chest);
        put(h, t, "item_drake_laser_filter");
        ok(h, t.useFilter(null, new LaserFilter.Filter(true, LaserFilter.CHEST, List.of(new LaserFilter.Rule(0, "minecraft:cobblestone", "", LaserFilter.VOID)))),
                "filter rules");
        runToEnd(h, t, () -> {
            h.assertValueEqual(countIn(h, chest, Items.COBBLESTONE), 0, "cobblestone voided");
            h.assertValueEqual(t.testFiltered, 3, "three voided");
            h.assertValueEqual(countIn(h, chest, Items.DIRT), 2, "dirt kept");
        });
    }

    /**
     * #533: Ores only is gone. A save with it on loads as a plain dig (every block mined) with the chat note due once;
     * a save from before the #511 follow-up with Restore on (which meant Ores only) does the same. The note is not saved
     * again once it is sent.
     */
    static void oresOnlyRemoved(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 6; i++) h.setBlock(s.inF(i, 1, 0), Blocks.STONE);
        h.setBlock(s.inF(1, 1, 0), Blocks.IRON_ORE);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, QuarryMath.WYVERN, chest);
        CompoundTag saved = t.save.data(false);
        saved.putBoolean("ores_only", true);
        t.save.load(saved, false);
        h.assertTrue(t.oresNoteDue(), "an old save with Ores only: the note is due");
        h.assertTrue(t.save.data(false).getBooleanOr("ores_note", false), "the note is kept until it is sent");
        // an old save (no restore_pass mark) with Restore on: that was Ores only, so the note too
        BlockPos other = s.controller().offset(0, 2, 0);
        h.setBlock(other, Quarries.CONTROLLERS.get(QuarryMath.WYVERN).get());
        QuarryTile old = h.getBlockEntity(other, QuarryTile.class);
        put(h, old, "item_wyvern_laser_restore");
        CompoundTag before = old.save.data(false);
        before.remove("restore_pass");
        old.save.load(before, false);
        h.assertTrue(old.oresNoteDue(), "an old save with Restore on: the note is due");
        h.setBlock(other, Blocks.AIR);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.FINISHED, "done"))
                .thenWaitUntil(() -> h.assertTrue(!t.oresNoteDue(), "the note was sent (no owner here: dropped)"))
                .thenExecute(() -> {
            h.assertBlockPresent(Blocks.AIR, s.inF(0, 1, 0));
            h.assertBlockPresent(Blocks.AIR, s.inF(1, 1, 0));
            h.assertTrue(countIn(h, chest, Items.COBBLESTONE) >= 5, "the stone is mined too");
            h.assertValueEqual(countIn(h, chest, Items.RAW_IRON), 1, "raw iron out");
        }).thenSucceed();
    }

    /**
     * #530: the Sound volume (in place of the Muffler module): full at first, each step quieter (50, 20, off, back to
     * full), the quarry's sounds at that share; kept in a save and on the dropped controller's data.
     */
    static void soundVolume(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        h.assertValueEqual((int) t.volume.get(), QuarryVolume.FULL, "full at first");
        h.assertTrue(t.volume(1F) == 1F, "full volume");
        ok(h, t.stepVolume(null, 1), "quieter");
        h.assertValueEqual((int) t.volume.get(), 50, "50%");
        ok(h, t.stepVolume(null, 1), "quieter");
        h.assertTrue(Math.abs(t.volume(1F) - 0.2F) < 1e-6, "its sounds at a fifth (the old Muffler)");
        CompoundTag saved = t.save.data(true);
        ok(h, t.stepVolume(null, 1), "off");
        h.assertTrue(t.volume(1F) == 0F, "off: silent");
        ok(h, t.stepVolume(null, -1), "louder");
        h.assertValueEqual((int) t.volume.get(), QuarryVolume.MUFFLED, "back to 20%");
        ok(h, t.stepVolume(null, 1), "off");
        t.save.load(saved.copy(), true);
        h.assertValueEqual((int) t.volume.get(), QuarryVolume.MUFFLED, "loaded from the controller's data");
        h.succeed();
    }

    // ------------------------------------------------------------------ cost

    /**
     * Fortune III (+30%) and Shears (+5%) on a Drake one: the screen's percent, the cost a block one chunk away, and the
     * estimate's energy; it mines what it can pay for and waits. Shears switched off: +30% only.
     */
    static void cost(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        for (int i = 0; i < 5; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        BlockPos chest = s.controller().offset(0, 0, 2);
        QuarryTile t = ready(h, s, QuarryMath.DRAKE, chest);
        t.testTuning = fast(40);
        t.testCosts = QuarryModules.Costs.DEFAULT;
        put(h, t, "item_chaotic_laser_fortune");
        put(h, t, "item_drake_laser_shears");
        h.assertValueEqual(t.modulePercent(), 35, "+30% and +5%");
        long base = QuarryMath.cost(t.testTuning, QuarryMath.DRAKE, 1), each = QuarryModules.withPercent(base, 35);
        h.assertValueEqual(each, 6_885L, "5,100 OP and 35%");
        QuarryMath.Plan p = t.planOf(t.setup());
        BlockPos at = h.absolutePos(s.controller());
        long est = QuarryMath.estimate(p, t.testTuning, QuarryMath.DRAKE, at.getX(), at.getY(), at.getZ()).op();
        h.assertValueEqual(QuarryModules.withPercent(est, t.modulePercent()), Math.round(est * 1.35), "the estimate includes the modules");
        t.energy.modifyEnergyStored(2 * each + 50 - t.energy.getOPStored());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> ok(h, t.start(null), "Start"))
                .thenWaitUntil(() -> h.assertValueEqual(t.stateNow(), QuarryMath.State.NO_POWER, "waits for power"))
                .thenExecute(() -> {
                    h.assertValueEqual(t.mined.get(), 2L, "two blocks paid for");
                    h.assertValueEqual(t.costPerBlock(), each, "the Jobs tab's cost a block");
                    ok(h, t.switchModule(null, QuarryModules.Kind.SHEARS, false), "Shears off");
                    h.assertValueEqual(t.modulePercent(), 30, "a module switched off costs nothing");
                    h.assertTrue(t.fitted().size() == 2, "and stays in its slot");
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ Creative

    /**
     * Creative: every module built in, all off on a new one; switched on one by one; Fortune on turns Silk Touch off and
     * the other way; still free.
     */
    static void creativeSwitches(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.CREATIVE, true);
        h.assertTrue(t.fitted().isEmpty(), "nothing fitted");
        h.assertValueEqual(QuarryModules.present(t.fitted(), t.tier()).size(), QuarryModules.Kind.used().size(), "every kind in use built in");
        h.assertTrue(t.activeModules().on().isEmpty(), "all off on a new one");
        ok(h, t.switchModule(null, QuarryModules.Kind.FORTUNE, true), "Fortune on");
        h.assertValueEqual(t.activeModules().fortune(), QuarryModules.MAX_FORTUNE, "Fortune III");
        ok(h, t.switchModule(null, QuarryModules.Kind.SILK, true), "Silk Touch on");
        h.assertTrue(t.activeModules().silk() && t.activeModules().fortune() == 0, "Silk Touch on turns Fortune off");
        ok(h, t.switchModule(null, QuarryModules.Kind.FORTUNE, true), "Fortune on again");
        h.assertTrue(!t.activeModules().silk() && t.activeModules().fortune() == 3, "Fortune on turns Silk Touch off");
        for (QuarryModules.Kind k : new QuarryModules.Kind[]{QuarryModules.Kind.SHEARS, QuarryModules.Kind.LIQUID_VOID,
                QuarryModules.Kind.FILTER, QuarryModules.Kind.RESTORE})
            ok(h, t.switchModule(null, k, true), k.key + " on");
        h.assertValueEqual(t.switchModule(null, QuarryModules.Kind.MUFFLER, true), "module.none", "no Muffler any more (#530)");
        h.assertValueEqual(t.activeModules().on().size(), 5, "five on (Fortune or Silk Touch, never both)");
        ok(h, t.switchModule(null, QuarryModules.Kind.RESTORE, false), "Restore off");
        h.assertTrue(!t.activeModules().restore(), "Restore off");
        h.assertValueEqual(QuarryModules.withPercent(QuarryMath.cost(QuarryMath.Tuning.DEFAULT, QuarryMath.CREATIVE, 3), t.modulePercent()), 0L, "still free");
        h.succeed();
    }

    // ------------------------------------------------------------------ upgrade

    /**
     * A Drake controller with a job and two modules is broken; the fusion upgrade copies its data onto a Wyvern item
     * (the item takes data from a fusion catalyst); placed, the Wyvern one has the job and both modules. A Wyvern's data
     * with four modules on a Drake controller: two kept, two held (never lost); on a Creative one all four are held.
     */
    static void upgradeKeeps(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        h.setBlock(s.inF(0, 1, 0), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(0.05);
        laneToF(h, t, s, 1);
        put(h, t, "item_wyvern_laser_fortune");
        put(h, t, "item_drake_laser_liquid_void");
        ok(h, t.switchModule(null, QuarryModules.Kind.LIQUID_VOID, false), "Liquid Void off");
        ServerLevel level = h.getLevel();
        BlockPos abs = h.absolutePos(s.controller());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.start(null), "Start");
                    ok(h, t.stop(null), "Stop");
                    BlockState st = level.getBlockState(abs);
                    ItemStack drop = dev.restjack.draconicascension.Dismantle.asWrench(() -> Block.getDrops(st, level, abs, level.getBlockEntity(abs))).getFirst(); // #579: the wrench keeps the modules
                    h.assertTrue(Quarries.CONTROLLER_ITEMS.get(QuarryMath.WYVERN).get()
                            instanceof com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer, "the controller item takes data from a fusion catalyst");
                    ItemStack wyvern = new ItemStack(Quarries.CONTROLLER_ITEMS.get(QuarryMath.WYVERN).get());
                    Quarries.carry(drop, wyvern);
                    h.setBlock(s.controller(), Blocks.AIR);
                    h.setBlock(s.controller(), Quarries.CONTROLLERS.get(QuarryMath.WYVERN).get());
                    QuarryTile up = h.getBlockEntity(s.controller(), QuarryTile.class);
                    up.applyComponentsFromItemStack(wyvern);
                    h.assertValueEqual(up.tier(), QuarryMath.WYVERN, "tier");
                    h.assertTrue(up.jobOn.get(), "the job is kept");
                    h.assertValueEqual(up.fitted().size(), 2, "both modules kept");
                    h.assertTrue(up.modulesOff().contains(QuarryModules.Kind.LIQUID_VOID), "the switches kept");
                    h.assertValueEqual(up.held.get(), 0, "nothing held");

                    // four modules on a Drake controller: two kept, two held
                    for (String m : new String[]{"item_drake_laser_shears", "item_drake_laser_filter"}) put(h, up, m);
                    CompoundTag four = up.save.data(true);
                    BlockPos other = s.controller().offset(0, 2, 0);
                    h.setBlock(other, Quarries.CONTROLLERS.get(QuarryMath.DRAKE).get());
                    QuarryTile down = h.getBlockEntity(other, QuarryTile.class);
                    down.save.load(four.copy(), true);
                    h.assertValueEqual(down.fitted().size(), 2, "two kept in the slots");
                    h.assertValueEqual(down.held.get(), 2, "two held, never lost");
                    h.assertTrue(down.pending().stream().allMatch(i -> QuarryTile.fitOf(i) != null), "the held ones are the modules");
                    h.setBlock(other.east(), Quarries.CONTROLLERS.get(QuarryMath.CREATIVE).get());
                    QuarryTile creative = h.getBlockEntity(other.east(), QuarryTile.class);
                    creative.save.load(four.copy(), true);
                    h.assertTrue(creative.fitted().isEmpty(), "Creative: built in");
                    h.assertValueEqual(creative.held.get(), 4, "all four held");
                })
                .thenSucceed();
    }
}
