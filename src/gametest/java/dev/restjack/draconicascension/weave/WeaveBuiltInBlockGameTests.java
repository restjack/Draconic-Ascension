package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.companion.CompanionChargerTile;
import dev.restjack.draconicascension.companion.CompanionData;
import dev.restjack.draconicascension.companion.CompanionLoop;
import dev.restjack.draconicascension.companion.CompanionRules;
import dev.restjack.draconicascension.companion.Companions;
import dev.restjack.draconicascension.fieldcrystal.FieldCrystalTile;
import dev.restjack.draconicascension.fieldcrystal.FieldCrystals;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import dev.restjack.draconicascension.solar.SolarCrystalTile;
import dev.restjack.draconicascension.solar.SolarCrystals;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * #669 part 2: the Solar Crystal, the Field Crystal and the Companion Charger on the Crystal Weave. Each links to a
 * Weave Relay with the Binder, its port works over the Weave (a lamp at a linked Weave I/O, or a redstone block there),
 * and breaking it drops the link on both ends. The switch is held on for these tests only
 * ({@link WeaveBuiltIns#holdOnForTest}); the shared config is never changed.
 */
public final class WeaveBuiltInBlockGameTests {
    private WeaveBuiltInBlockGameTests() {}

    private static final int RED = DyeColor.RED.getId();

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("weave_builtin_solar", DAGameTests.AIR_9x5x9, 200, WeaveBuiltInBlockGameTests::solar),
                new DAGameTests.Test("weave_builtin_field", DAGameTests.AIR_9x5x9, 200, WeaveBuiltInBlockGameTests::field),
                new DAGameTests.Test("weave_builtin_charger", DAGameTests.AIR_9x5x9, 200, WeaveBuiltInBlockGameTests::charger),
                new DAGameTests.Test("weave_builtin_field_reload", DAGameTests.AIR_9x5x9, 200, WeaveBuiltInBlockGameTests::fieldReload), // #682
                new DAGameTests.Test("weave_builtin_switch_off_power", DAGameTests.AIR_9x5x9, 200, WeaveBuiltInBlockGameTests::switchOff), // #682
                new DAGameTests.Test("weave_builtin_click_ids", DAGameTests.AIR_9x5x9, 40, WeaveBuiltInBlockGameTests::clickIds)); // #685
    }

    /** A Chaotic Relay at (1,1,4) linked to an I/O at (4,1,4) whose east side lights a lamp on red. */
    private static WeaveTile[] lampNet(GameTestHelper h, BlockPos lamp) {
        WeaveTile relay = WeaveGameTests.place(h, false, 3, new BlockPos(1, 1, 4));
        WeaveTile io = WeaveGameTests.place(h, true, 0, new BlockPos(4, 1, 4));
        h.setBlock(lamp, Blocks.REDSTONE_LAMP);
        io.test().sideForTest(Direction.EAST, true, RED);
        relay.test().linkForTest(io);
        return new WeaveTile[]{relay, io};
    }

    /**
     * A Creative Solar Crystal (always making power) linked to the Relay: its Producing port on red lights the lamp.
     * Breaking it drops the link on the Relay and the lamp goes out.
     */
    static void solar(GameTestHelper h) {
        WeaveBuiltIns.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        BlockPos at = new BlockPos(1, 1, 1), lamp = new BlockPos(5, 1, 4);
        h.setBlock(at, SolarCrystals.CREATIVE.get());
        SolarCrystalTile s = h.getBlockEntity(at, SolarCrystalTile.class);
        WeaveTile relay = lampNet(h, lamp)[0];
        link(h, relay, p, s.getBlockPos(), "the Relay lists the Solar Crystal");
        h.assertValueEqual(s.weaveRelay(), relay.getBlockPos(), "the Solar Crystal lists the Relay");
        // its link is saved on the block
        CompoundTag tag = new CompoundTag();
        s.writeExtraNBT(tag);
        h.assertValueEqual(tag.getLong("sc_weave").orElse(0L), relay.getBlockPos().asLong(), "the link is saved");
        relay.test().portForTest(p, 0, WeaveBuiltIns.SOLAR_PRODUCING, RED);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(s.output.get() > 0, "the Creative crystal makes power"))
                .thenWaitUntil(() -> h.assertTrue(WeaveGameTests.lit(h, lamp), "lamp not lit by Producing"))
                .thenExecute(() -> h.assertValueEqual(relay.test().portState(0, WeaveBuiltIns.SOLAR_PRODUCING)[2], 15, "the port reads 15"))
                .thenExecute(() -> {
                    h.destroyBlock(at);
                    h.assertTrue(relay.builtInLinks().isEmpty(), "the broken Solar Crystal left the Relay");
                })
                .thenWaitUntil(() -> h.assertFalse(WeaveGameTests.lit(h, lamp), "the lamp goes out with the crystal"))
                .thenExecute(WeaveBuiltIns::releaseForTest)
                .thenSucceed();
    }

    /**
     * A Field Crystal set to "Without signal" linked to the Relay, its Control port on red; the I/O reads red from a
     * redstone block on its west side. The block placed: the Weave's signal stops the field; removed: it runs again.
     * Breaking the Relay makes the crystal forget it.
     */
    static void field(GameTestHelper h) {
        WeaveBuiltIns.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        BlockPos at = new BlockPos(1, 1, 1), redstone = new BlockPos(3, 1, 4);
        h.setBlock(at, FieldCrystals.BLOCK_LIST.get(0).get());
        FieldCrystalTile f = h.getBlockEntity(at, FieldCrystalTile.class);
        CompoundTag mode = new CompoundTag();
        mode.putInt("red", FieldLogic.RS_NEED_NO_SIGNAL);
        f.readItemSettings(mode);
        h.assertValueEqual(f.redstoneMode(), FieldLogic.RS_NEED_NO_SIGNAL, "Control: Without signal");
        WeaveTile relay = WeaveGameTests.place(h, false, 0, new BlockPos(1, 1, 4));
        WeaveTile io = WeaveGameTests.place(h, true, 0, new BlockPos(4, 1, 4));
        io.test().sideForTest(Direction.WEST, false, RED); // redstone In on red
        relay.test().linkForTest(io);
        relay.test().builtInForTest(p, f.getBlockPos());
        h.assertValueEqual(f.weaveRelay(), relay.getBlockPos(), "the Field Crystal lists the Relay");
        relay.test().portForTest(p, 0, WeaveBuiltIns.FIELD_CONTROL, RED);
        h.startSequence()
                .thenWaitUntil(() -> h.assertFalse(f.redstoneStopped(), "no signal yet: the field runs"))
                .thenExecute(() -> h.setBlock(redstone, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> h.assertValueEqual(f.weaveControl(), 15, "the Weave gives the control port 15"))
                .thenWaitUntil(() -> h.assertTrue(f.redstoneStopped(), "the Weave's signal stops the field"))
                .thenExecute(() -> h.setBlock(redstone, Blocks.AIR))
                .thenWaitUntil(() -> h.assertValueEqual(f.weaveControl(), 0, "the signal lets go"))
                .thenWaitUntil(() -> h.assertFalse(f.redstoneStopped(), "the field runs again"))
                .thenExecute(() -> {
                    h.destroyBlock(new BlockPos(1, 1, 4));
                    h.assertTrue(f.weaveRelay() == null, "the Field Crystal forgot the broken Relay");
                    h.assertValueEqual(f.weaveControl(), 0, "and has no Weave signal");
                })
                .thenExecute(WeaveBuiltIns::releaseForTest)
                .thenSucceed();
    }

    /**
     * #682: a Field Crystal linked to a Relay, its Control port on red, red on (a redstone block at the I/O). The
     * crystal's chunk unloads and loads again while the Relay stays loaded and no pass runs: the crystal comes back as a
     * new block entity from its save (no Weave power, as in play) and must get its 15 back.
     */
    static void fieldReload(GameTestHelper h) {
        WeaveBuiltIns.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        BlockPos at = new BlockPos(1, 1, 1);
        FieldCrystalTile f = fieldOnRed(h, p, at);
        WeaveTile relay = h.getBlockEntity(new BlockPos(1, 1, 4), WeaveTile.class);
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(f.weaveControl(), 15, "the Weave gives the control port 15"))
                .thenExecute(() -> {
                    // the chunk unloads and loads again: the block entity is saved, dropped and made new from the save
                    net.minecraft.server.level.ServerLevel sl = h.getLevel();
                    BlockPos abs = h.absolutePos(at);
                    CompoundTag tag = new CompoundTag();
                    f.writeExtraNBT(tag);
                    f.onChunkUnloaded();
                    FieldCrystalTile copy = new FieldCrystalTile(abs, sl.getBlockState(abs));
                    copy.readExtraNBT(tag);
                    sl.setBlockEntity(copy);
                    h.assertTrue(sl.getBlockEntity(abs) == copy, "the new block entity is in place");
                    h.assertValueEqual(copy.weaveRelay(), relay.getBlockPos(), "the link came back from the save");
                    h.assertValueEqual(copy.weaveControl(), 0, "a new block entity starts with no Weave power");
                })
                .thenWaitUntil(() -> h.assertValueEqual(h.getBlockEntity(at, FieldCrystalTile.class).weaveControl(), 15,
                        "the reloaded Field Crystal gets its Weave power back"))
                .thenExecute(WeaveBuiltIns::releaseForTest)
                .thenSucceed();
    }

    /**
     * #682: the same Field Crystal with red on. The switch goes off (the test-only override, never the shared config):
     * the Relay's next pass gives it 0, and the Binder can still unlink it. On again, the power comes back first.
     */
    static void switchOff(GameTestHelper h) {
        WeaveBuiltIns.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        BlockPos at = new BlockPos(1, 1, 1);
        FieldCrystalTile f = fieldOnRed(h, p, at);
        WeaveTile relay = h.getBlockEntity(new BlockPos(1, 1, 4), WeaveTile.class);
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(f.weaveControl(), 15, "the Weave gives the control port 15"))
                .thenExecute(() -> WeaveBuiltIns.withSwitchForTest(false, () -> {
                    relay.test().passForTest();
                    h.assertValueEqual(f.weaveControl(), 0, "switch off: the Relay gives the crystal 0");
                    h.assertValueEqual(f.weaveRelay(), relay.getBlockPos(), "the link stays saved");
                }))
                .thenWaitUntil(() -> h.assertValueEqual(f.weaveControl(), 15, "switch on again: the power comes back"))
                .thenExecute(() -> WeaveBuiltIns.withSwitchForTest(false, () -> {
                    relay.test().builtInForTest(p, f.getBlockPos());
                    h.assertTrue(relay.builtInLinks().isEmpty(), "switch off: the Binder unlinks on the Relay");
                    h.assertTrue(f.weaveRelay() == null, "and on the crystal");
                    h.assertValueEqual(f.weaveControl(), 0, "which has no Weave power left");
                }))
                .thenExecute(WeaveBuiltIns::releaseForTest)
                .thenSucceed();
    }

    /**
     * #685: Relay screen clicks name a built-in block by its row id, not its place in the list. Two Field Crystals
     * linked; one player unlinks the first. A second player's screen still shows the old list and clicks Unlink on the
     * second: the second goes, not a block that moved up. A click on a block that is gone changes nothing.
     */
    static void clickIds(GameTestHelper h) {
        WeaveBuiltIns.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        BlockPos at1 = new BlockPos(1, 1, 1), at2 = new BlockPos(3, 1, 1), at3 = new BlockPos(5, 1, 1);
        for (BlockPos at : List.of(at1, at2, at3)) h.setBlock(at, FieldCrystals.BLOCK_LIST.get(0).get());
        WeaveTile relay = WeaveGameTests.place(h, false, 3, new BlockPos(1, 1, 4));
        relay.test().builtInForTest(p, h.absolutePos(at1));
        relay.test().builtInForTest(p, h.absolutePos(at2));
        relay.test().builtInForTest(p, h.absolutePos(at3));
        h.assertValueEqual(relay.builtInLinks().size(), 3, "three Field Crystals linked");
        int id1 = relay.test().builtInId(0), id2 = relay.test().builtInId(1);
        h.assertTrue(id1 != id2, "each link has its own id");
        var bi = relay.screenState(p).getAsJsonArray("bi");
        h.assertValueEqual(bi.get(1).getAsJsonObject().get("id").getAsInt(), id2, "the screen gets the second block's id");
        relay.test().builtInClick(p, "bunlink", id1, -1); // the first player unlinks block 1
        relay.test().builtInClick(p, "bunlink", id2, -1); // the second player's screen still shows the old list
        h.assertValueEqual(relay.builtInLinks(), List.of(h.absolutePos(at3)), "the clicked block went, not the one that moved up");
        relay.test().builtInClick(p, "bon", id1, WeaveBuiltIns.FIELD_CONTROL);
        relay.test().builtInClick(p, "bunlink", id2, -1);
        h.assertValueEqual(relay.builtInLinks(), List.of(h.absolutePos(at3)), "clicks on blocks that are gone do nothing");
        h.assertValueEqual(relay.test().portState(0, WeaveBuiltIns.FIELD_CONTROL)[0], 0, "and turn no other block's port on");
        WeaveBuiltIns.releaseForTest();
        h.succeed();
    }

    /** A Field Crystal at {@code at} linked to a Relay at (1,1,4), its Control port on red; red is on (a redstone block at the I/O's west side). */
    private static FieldCrystalTile fieldOnRed(GameTestHelper h, ServerPlayer p, BlockPos at) {
        h.setBlock(at, FieldCrystals.BLOCK_LIST.get(0).get());
        FieldCrystalTile f = h.getBlockEntity(at, FieldCrystalTile.class);
        WeaveTile relay = WeaveGameTests.place(h, false, 0, new BlockPos(1, 1, 4));
        WeaveTile io = WeaveGameTests.place(h, true, 0, new BlockPos(4, 1, 4));
        io.test().sideForTest(Direction.WEST, false, RED); // redstone In on red
        relay.test().linkForTest(io);
        link(h, relay, p, f.getBlockPos(), "the Relay lists the Field Crystal");
        relay.test().portForTest(p, 0, WeaveBuiltIns.FIELD_CONTROL, RED);
        h.setBlock(new BlockPos(3, 1, 4), Blocks.REDSTONE_BLOCK);
        return f;
    }

    /**
     * A powered Companion Charger with a seed linked to the Relay: its Growing port on red lights the lamp; the seed taken
     * out, the lamp goes out. Breaking the charger drops the link on the Relay.
     */
    static void charger(GameTestHelper h) {
        // the unit test checks the port's rule by these names (WeaveBuiltInsTest.chargerGrowing)
        h.assertValueEqual(java.util.Arrays.stream(CompanionChargerTile.Status.values()).map(Enum::name).toList(),
                List.of("EMPTY", "GROWING", "UPGRADING", "NEEDS_MATERIAL", "NO_POWER", "NO_SPACE", "LIMIT", "REFUSED"), "the charger's statuses");
        WeaveBuiltIns.holdOnForTest();
        ServerPlayer p = WeaveGameTests.player(h);
        BlockPos at = new BlockPos(1, 1, 1), lamp = new BlockPos(5, 1, 4);
        h.setBlock(at, Companions.CHARGER.get());
        CompanionChargerTile c = h.getBlockEntity(at, CompanionChargerTile.class);
        WeaveTile relay = lampNet(h, lamp)[0];
        link(h, relay, p, c.getBlockPos(), "the Relay lists the charger");
        h.assertValueEqual(c.weaveRelay(), relay.getBlockPos(), "the charger lists the Relay");
        relay.test().portForTest(p, 0, WeaveBuiltIns.CHARGER_GROWING, RED);
        c.opStorage.modifyEnergyStored(c.opStorage.getMaxOPStored() - c.opStorage.getOPStored());
        c.insert(p, CompanionLoop.stack(CompanionLoop.SEED,
                new CompanionData(UUID.randomUUID(), 0, 0F, "", Optional.of(p.getUUID()), p.getName().getString(), CompanionRules.Role.FOLLOW)));
        h.assertTrue(c.held() != null, "the seed went in");
        h.startSequence()
                .thenWaitUntil(() -> h.assertValueEqual(c.status(), CompanionChargerTile.Status.GROWING, "the charger regrows"))
                .thenWaitUntil(() -> h.assertTrue(WeaveGameTests.lit(h, lamp), "lamp not lit by Growing"))
                .thenExecute(() -> c.takeOut(p))
                .thenWaitUntil(() -> h.assertFalse(WeaveGameTests.lit(h, lamp), "empty: the lamp goes out"))
                .thenExecute(() -> {
                    h.destroyBlock(at);
                    h.assertTrue(relay.builtInLinks().isEmpty(), "the broken charger left the Relay");
                })
                .thenExecute(WeaveBuiltIns::releaseForTest)
                .thenSucceed();
    }

    /**
     * Links the built-in block at {@code at} to the Relay and checks the Relay lists it. All GameTests run at once side by
     * side, so another test's block (a running Ward Crystal, a pedestal) can protect this test's ground: a failed link
     * names which check refused it, so a clash with another test is told apart from a real fault.
     */
    private static void link(GameTestHelper h, WeaveTile relay, ServerPlayer p, BlockPos at, String what) {
        relay.test().builtInForTest(p, at);
        if (relay.builtInLinks().equals(List.of(at))) return;
        net.minecraft.server.level.ServerLevel sl = h.getLevel();
        String why = "switch on " + WeaveBuiltIns.enabled()
                + ", node " + (WeaveBuiltIns.at(sl, at) != null)
                + ", Relay edit " + relay.mayEdit(p)
                + ", may interact " + sl.mayInteract(p, at)
                + ", foreign Ward " + WeaveThreadOps.foreignWard(sl, at, p)
                + ", claims " + dev.restjack.draconicascension.pedestal.PedestalTravel.blocked(sl, at, p.getUUID(), true, false)
                + ", distance squared " + relay.getBlockPos().distSqr(at);
        h.fail(what + ": the link was refused (" + why + "), links " + relay.builtInLinks());
    }
}
