package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.Dismantle;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.fast;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.itemsOnGround;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.laneToF;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #579: sneak + wrench picks the controller up with its modules, settings, queue, job and OP; placed again it has them
 * all back. Broken any other way, the modules drop as items and the rest stays on the dropped controller.
 */
public final class QuarryWrenchGameTests {
    private QuarryWrenchGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_wrench_round_trip", box, 100, QuarryWrenchGameTests::roundTrip),
                new DAGameTests.Test("quarry_wrench_break_drops_modules", box, 100, QuarryWrenchGameTests::breakDropsModules));
    }

    /** A Drake quarry with two modules, a queued job, a stopped job, and OP stored. */
    private static QuarryTile kitted(GameTestHelper h, Site s) {
        floor(h);
        for (int i = 0; i < 4; i++) h.setBlock(s.inF(i, 1, 0), Blocks.DIRT);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.testTuning = fast(0.05);
        t.energy.modifyEnergyStored(500_000L - t.energy.getOPStored());
        laneToF(h, t, s, 1);
        QuarryModuleGameTests.put(h, t, "item_wyvern_laser_fortune");
        QuarryModuleGameTests.put(h, t, "item_drake_laser_liquid_void");
        ok(h, t.switchModule(null, QuarryModules.Kind.LIQUID_VOID, false), "Liquid Void off");
        ok(h, t.queueAdd(null), "queued");
        return t;
    }

    static void roundTrip(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = kitted(h, s);
        ServerLevel level = h.getLevel();
        BlockPos abs = h.absolutePos(s.controller());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.start(null), "Start");
                    ok(h, t.stop(null), "Stop");
                    t.redstone.set((byte) 1);
                    long op = t.energy.getOPStored();
                    int queued = t.queued().size();
                    BlockState st = level.getBlockState(abs);
                    List<ItemStack> drops = Dismantle.asWrench(() -> {
                        List<ItemStack> d = Block.getDrops(st, level, abs, level.getBlockEntity(abs));
                        level.removeBlock(abs, false);
                        return d;
                    });
                    h.assertValueEqual(drops.size(), 1, "one stack: the controller");
                    h.assertTrue(itemsOnGround(h).isEmpty(), "nothing dropped on the ground");
                    h.assertValueEqual(QuarryTickets.heldBy(level, abs), 0, "no chunk held once picked up");
                    ItemStack drop = drops.getFirst();
                    CompoundTag data = drop.get(Quarries.DATA.get()).copyTag();
                    h.assertValueEqual(data.getCompound("mods").flatMap(m -> m.getList("items")).map(l -> l.size()).orElse(0), 2, "the modules on the item");
                    h.assertTrue(!data.contains("last_ground") && !data.contains("restore"), "no kept ground on the item");
                    h.setBlock(s.controller(), Quarries.CONTROLLERS.get(QuarryMath.DRAKE).get());
                    QuarryTile back = h.getBlockEntity(s.controller(), QuarryTile.class);
                    back.applyComponentsFromItemStack(drop);
                    h.assertValueEqual(back.fitted().size(), 2, "both modules back");
                    h.assertTrue(back.modulesOff().contains(QuarryModules.Kind.LIQUID_VOID), "the switch back");
                    h.assertTrue(back.jobOn.get() && !back.running.get(), "the job back, stopped");
                    h.assertValueEqual(back.queued().size(), queued, "the queue back");
                    h.assertValueEqual((int) back.redstone.get(), 1, "the redstone setting back");
                    h.assertValueEqual(back.energy.getOPStored(), op, "the OP back");
                })
                .thenSucceed();
    }

    static void breakDropsModules(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = kitted(h, s);
        ServerLevel level = h.getLevel();
        BlockPos abs = h.absolutePos(s.controller());
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    ok(h, t.start(null), "Start");
                    ok(h, t.stop(null), "Stop");
                    level.destroyBlock(abs, true); // drops first, then removed (an explosion and most block breakers alike)
                })
                .thenWaitUntil(() -> h.assertTrue(itemsOnGround(h).size() >= 3, "the controller and two modules drop"))
                .thenExecute(() -> {
                    List<ItemEntity> ground = itemsOnGround(h);
                    long modules = ground.stream().filter(e -> QuarryTile.fitOf(e.getItem()) != null).mapToInt(e -> e.getItem().getCount()).sum();
                    h.assertValueEqual(modules, 2L, "two modules on the ground, not more");
                    ItemStack ctl = ground.stream().map(ItemEntity::getItem)
                            .filter(i -> i.is(Quarries.CONTROLLER_ITEMS.get(QuarryMath.DRAKE).get())).findFirst().orElse(ItemStack.EMPTY);
                    h.assertTrue(!ctl.isEmpty(), "the controller drops");
                    CompoundTag data = ctl.get(Quarries.DATA.get()).copyTag();
                    h.assertTrue(data.getCompound("mods").map(m -> !m.contains("items")).orElse(true), "no modules on the item");
                    h.assertTrue(data.getBooleanOr("job", false), "the job stays on the item");
                    h.assertTrue(data.contains("queue"), "the queue stays on the item");
                    ground.forEach(ItemEntity::discard);
                })
                .thenSucceed();
    }
}
