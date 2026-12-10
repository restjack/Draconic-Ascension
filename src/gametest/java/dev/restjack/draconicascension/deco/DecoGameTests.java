package dev.restjack.draconicascension.deco;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import dev.restjack.draconicascension.LoadMigrations;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.UUID;

/** Decorative blocks (issue #67): the four that do something. */
public final class DecoGameTests {
    private DecoGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("deco_crystal_light_redstone_off", DAGameTests.AIR_5x4x5, 40, DecoGameTests::lightRedstone),
                new DAGameTests.Test("deco_rift_lamp_redstone_on", DAGameTests.AIR_5x4x5, 40, DecoGameTests::lampRedstone),
                new DAGameTests.Test("deco_inverted_light_and_lamp", DAGameTests.AIR_5x4x5, 40, DecoGameTests::inverted),
                new DAGameTests.Test("deco_old_inverted_blocks_load_as_plain_in_other_mode", DAGameTests.AIR_5x4x5, 40, DecoGameTests::oldInvertedLoads),
                new DAGameTests.Test("deco_old_inverted_item_places_plain_block", DAGameTests.AIR_5x4x5, 40, DecoGameTests::oldInvertedItem),
                new DAGameTests.Test("deco_light_modes_with_and_without_signal", DAGameTests.AIR_5x4x5, 40, DecoGameTests::modes),
                new DAGameTests.Test("deco_lamp_sneak_use_cycles_mode", DAGameTests.AIR_5x4x5, 40, DecoGameTests::sneakCycles),
                new DAGameTests.Test("deco_lamp_item_looks_like_placed_lamp", DAGameTests.AIR_5x4x5, 40, DecoGameTests::lampItemLook),
                new DAGameTests.Test("deco_crystal_light_shape_kept", DAGameTests.AIR_5x4x5, 40, DecoGameTests::lightShape),
                new DAGameTests.Test("deco_energy_trim_joins", DAGameTests.AIR_5x4x5, 40, DecoGameTests::trimJoins),
                new DAGameTests.Test("deco_energy_trim_inside_corner", DAGameTests.AIR_5x4x5, 40, DecoGameTests::trimInsideCorner),
                new DAGameTests.Test("deco_energy_trim_outside_corner", DAGameTests.AIR_5x4x5, 40, DecoGameTests::trimOutsideCorner),
                new DAGameTests.Test("deco_stacked_gates_open_together", DAGameTests.AIR_5x4x5, 40, DecoGameTests::stackedGates),
                new DAGameTests.Test("deco_stacked_gates_join_rules", DAGameTests.AIR_5x4x5, 40, DecoGameTests::stackedGateRules),
                new DAGameTests.Test("deco_trophy_pedestal_holds_and_drops", DAGameTests.AIR_5x4x5, 40, DecoGameTests::pedestal),
                new DAGameTests.Test("deco_trophy_pedestal_old_save_claimed", DAGameTests.AIR_5x4x5, 40, DecoGameTests::pedestalOldSave),
                new DAGameTests.Test("deco_trophy_pedestal_placer_owns", DAGameTests.AIR_5x4x5, 40, DecoGameTests::pedestalPlacerOwns),
                new DAGameTests.Test("deco_always_on_lights_skip_clock_writes", DAGameTests.AIR_5x4x5, 80, DecoGameTests::alwaysOnClock));
    }

    /** A crystal light glows at 14 and goes dark (0) while a redstone block is next to it. */
    static void lightRedstone(GameTestHelper helper) {
        BlockPos floor = new BlockPos(2, 1, 2), pos = floor.above();
        helper.setBlock(floor, Blocks.STONE);
        helper.setBlock(pos, Deco.LIGHTS.get(2).get().defaultBlockState().setValue(CrystalLightBlock.FACING, Direction.UP));
        helper.assertTrue(helper.getBlockState(pos).getLightEmission() == 14, "a crystal light gives light 14");
        helper.setBlock(pos.east(), Blocks.REDSTONE_BLOCK);
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getBlockState(pos).getValue(CrystalLightBlock.POWERED), "powered");
            helper.assertTrue(helper.getBlockState(pos).getLightEmission() == 0, "a powered crystal light is dark");
        });
    }

    /** A Rift lamp is off until it gets a signal, then gives light 15. */
    static void lampRedstone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, Deco.LAMPS.get(0).get());
        helper.assertTrue(!helper.getBlockState(pos).getValue(RedstoneLampBlock.LIT), "off without a signal");
        helper.setBlock(pos.west(), Blocks.REDSTONE_BLOCK);
        helper.succeedWhen(() -> helper.assertTrue(helper.getBlockState(pos).getLightEmission() == 15, "lit lamp gives light 15"));
    }

    /**
     * The old inverted light is dark until a signal lights it; the old inverted lamp is lit until a signal turns it off
     * (#129: hidden blocks of the same class, in the other mode, until their chunk loads them as the plain block).
     */
    static void inverted(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1, 1, 2), light = floor.above(), lamp = new BlockPos(3, 1, 2);
        helper.setBlock(floor, Blocks.STONE);
        helper.setBlock(light, Deco.INVERTED_LIGHTS.get(0).get().defaultBlockState().setValue(CrystalLightBlock.FACING, Direction.UP));
        helper.setBlock(lamp, Deco.INVERTED_LAMPS.get(3).get());
        helper.assertTrue(helper.getBlockState(light).getLightEmission() == 0, "an inverted light is dark without a signal");
        helper.assertTrue(helper.getBlockState(lamp).getLightEmission() == 15, "an inverted lamp is lit without a signal");
        helper.setBlock(new BlockPos(2, 2, 2), Blocks.REDSTONE_BLOCK);
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.REDSTONE_BLOCK);
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getBlockState(light).getLightEmission() == 14, "a powered inverted light gives light 14");
            helper.assertTrue(helper.getBlockState(lamp).getLightEmission() == 0, "a powered inverted lamp is dark");
        });
    }

    /**
     * #129: placed old inverted lights and lamps load (chunk load: {@link LoadMigrations#convert} with the real lookup) as
     * the plain block of the same tier in the other mode, keeping facing, shape and signal, and light the same way.
     */
    static void oldInvertedLoads(GameTestHelper helper) {
        BlockPos floor = new BlockPos(1, 1, 1), light = floor.above(), rainbow = new BlockPos(3, 2, 1), lamp = new BlockPos(1, 1, 3), signal = new BlockPos(3, 1, 3);
        helper.setBlock(floor, Blocks.STONE);
        helper.setBlock(rainbow.below(), Blocks.STONE);
        int dodeca = LightShapes.KEYS.indexOf("dodecahedron");
        helper.setBlock(light, Deco.INVERTED_LIGHTS.get(2).get().defaultBlockState().setValue(CrystalLightBlock.FACING, Direction.UP)
                .setValue(CrystalLightBlock.SHAPE, dodeca));
        helper.setBlock(rainbow, Deco.INVERTED_LIGHTS.get(4).get().defaultBlockState().setValue(CrystalLightBlock.FACING, Direction.UP));
        helper.setBlock(lamp, Deco.INVERTED_LAMPS.get(1).get());
        helper.setBlock(signal, Deco.INVERTED_LAMPS.get(0).get().defaultBlockState().setValue(RedstoneLampBlock.LIT, true)); // saved with a signal
        int moved = LoadMigrations.convert(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), helper.absolutePos(new BlockPos(4, 3, 4)), LoadMigrations::moveOf);
        helper.assertTrue(moved == 4, "four old blocks moved, got " + moved);
        BlockState l = helper.getBlockState(light);
        helper.assertTrue(l.is(Deco.LIGHTS.get(2).get()), "the old Draconic inverted light is a Draconic Crystal Light");
        helper.assertTrue(l.getValue(LightMode.MODE) == LightMode.WITH_SIGNAL, "set to With signal");
        helper.assertTrue(l.getValue(CrystalLightBlock.FACING) == Direction.UP && l.getValue(CrystalLightBlock.SHAPE) == dodeca, "keeps facing and shape");
        helper.assertTrue(l.getLightEmission() == 0, "dark without a signal, as before");
        helper.assertTrue(helper.getBlockState(rainbow).is(Deco.LIGHTS.get(4).get()), "the rainbow one too");
        BlockState m = helper.getBlockState(lamp);
        helper.assertTrue(m.is(Deco.LAMPS.get(1).get()) && m.getValue(LightMode.MODE) == LightMode.WITHOUT_SIGNAL, "the old lamp is a Wyvern Rift Lamp, Without signal");
        helper.assertTrue(m.getLightEmission() == 15, "lit without a signal, as before");
        BlockState s = helper.getBlockState(signal);
        helper.assertTrue(s.is(Deco.LAMPS.get(0).get()) && s.getValue(RedstoneLampBlock.LIT), "keeps its signal");
        helper.assertTrue(s.getLightEmission() == 0, "dark with a signal, as before");
        helper.setBlock(new BlockPos(2, 2, 1), Blocks.REDSTONE_BLOCK); // next to the light
        helper.setBlock(new BlockPos(1, 1, 4), Blocks.REDSTONE_BLOCK); // next to the lamp
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getBlockState(light).getLightEmission() == 14, "a signal lights the moved light");
            helper.assertTrue(helper.getBlockState(lamp).getLightEmission() == 0, "a signal turns the moved lamp off");
        });
    }

    /** #129: an old inverted item (in a chest or hand) still places, as the plain block in the other mode. */
    static void oldInvertedItem(GameTestHelper helper) {
        FakePlayer p = fake(helper, "placer");
        BlockPos lamp = new BlockPos(1, 1, 2), light = new BlockPos(3, 2, 2);
        helper.setBlock(light.below(), Blocks.STONE);
        ItemStack lampItem = new ItemStack(Deco.INVERTED_LAMPS.get(3).get());
        helper.assertTrue(LightMode.ofItem(lampItem) == LightMode.WITHOUT_SIGNAL, "the old lamp item says Without signal");
        p.setItemInHand(InteractionHand.MAIN_HAND, lampItem);
        helper.placeAt(p, lampItem, lamp.below(), Direction.UP);
        BlockState placed = helper.getBlockState(lamp);
        helper.assertTrue(placed.is(Deco.LAMPS.get(3).get()) && placed.getValue(LightMode.MODE) == LightMode.WITHOUT_SIGNAL, "places a Chaotic Rift Lamp, Without signal");
        helper.assertTrue(placed.getLightEmission() == 15, "lit without a signal");
        ItemStack lightItem = new ItemStack(Deco.INVERTED_LIGHTS.get(0).get());
        LightShapeNet.setShape(lightItem, 3);
        p.setItemInHand(InteractionHand.MAIN_HAND, lightItem);
        helper.placeAt(p, lightItem, light.below(), Direction.UP);
        BlockState l = helper.getBlockState(light);
        helper.assertTrue(l.is(Deco.LIGHTS.get(0).get()) && l.getValue(LightMode.MODE) == LightMode.WITH_SIGNAL, "places a Drake Crystal Light, With signal");
        helper.assertTrue(l.getValue(CrystalLightBlock.SHAPE) == 3, "with the item's shape");
        helper.assertTrue(l.getLightEmission() == 0, "dark without a signal");
        helper.succeed();
    }

    /** #129: every light in every mode, without and then with a signal. */
    static void modes(GameTestHelper helper) {
        BlockPos floor = new BlockPos(0, 1, 0);
        LightMode[] modes = LightMode.values();
        BlockPos[] lights = new BlockPos[3], lamps = new BlockPos[3], lanterns = new BlockPos[3];
        for (int i = 0; i < 3; i++) {
            lights[i] = new BlockPos(i, 2, 0);
            lamps[i] = new BlockPos(i, 1, 2);
            lanterns[i] = new BlockPos(i, 2, 4);
            helper.setBlock(lights[i].below(), Blocks.STONE);
            helper.setBlock(lanterns[i].below(), Blocks.STONE);
            helper.setBlock(lights[i], Deco.LIGHTS.get(1).get().defaultBlockState().setValue(CrystalLightBlock.FACING, Direction.UP).setValue(LightMode.MODE, modes[i]));
            helper.setBlock(lamps[i], Deco.LAMPS.get(1).get().defaultBlockState().setValue(LightMode.MODE, modes[i]));
            helper.setBlock(lanterns[i], Deco.LANTERNS.get(1).get().defaultBlockState().setValue(LightMode.MODE, modes[i]));
        }
        int[] noSignal = {1, 0, 1}; // Always on, With signal, Without signal
        for (int i = 0; i < 3; i++) {
            helper.assertTrue(helper.getBlockState(lights[i]).getLightEmission() == 14 * noSignal[i], "light " + modes[i] + " without a signal");
            helper.assertTrue(helper.getBlockState(lamps[i]).getLightEmission() == 15 * noSignal[i], "lamp " + modes[i] + " without a signal");
            helper.assertTrue(helper.getBlockState(lanterns[i]).getLightEmission() == 15 * noSignal[i], "lantern " + modes[i] + " without a signal");
        }
        helper.assertTrue(Deco.LIGHTS.get(1).get().defaultBlockState().getValue(LightMode.MODE) == LightMode.WITHOUT_SIGNAL, "a new light: Without signal");
        helper.assertTrue(Deco.LAMPS.get(1).get().defaultBlockState().getValue(LightMode.MODE) == LightMode.WITH_SIGNAL, "a new lamp: With signal");
        helper.assertTrue(Deco.LANTERNS.get(1).get().defaultBlockState().getValue(LightMode.MODE) == LightMode.ALWAYS_ON, "a new lantern: Always on");
        for (int i = 0; i < 3; i++) { // a redstone block behind each: x = 3 is free on every row
            helper.setBlock(new BlockPos(i, 3, 0), Blocks.REDSTONE_BLOCK);
            helper.setBlock(new BlockPos(i, 1, 3), Blocks.REDSTONE_BLOCK);
            helper.setBlock(new BlockPos(i, 3, 4), Blocks.REDSTONE_BLOCK);
        }
        int[] withSignal = {1, 1, 0};
        helper.succeedWhen(() -> {
            for (int i = 0; i < 3; i++) {
                helper.assertTrue(helper.getBlockState(lights[i]).getLightEmission() == 14 * withSignal[i], "light " + modes[i] + " with a signal");
                helper.assertTrue(helper.getBlockState(lamps[i]).getLightEmission() == 15 * withSignal[i], "lamp " + modes[i] + " with a signal");
                helper.assertTrue(helper.getBlockState(lanterns[i]).getLightEmission() == 15 * withSignal[i], "lantern " + modes[i] + " with a signal");
            }
        });
    }

    /**
     * #264: a redstone clock next to an Always-on light and lantern writes no block state (each write remeshes the
     * section); a light and a lantern in the other modes still follow every flip. A mode change reads the signal again.
     * #293: the same for the Rift Lamp (an Always-on lamp above the clock, a With-signal lamp below it; vanilla's lamp
     * turns off 4 ticks late, so that one only has to follow the clock, not flip 20 times).
     */
    static void alwaysOnClock(GameTestHelper helper) {
        BlockPos clock = new BlockPos(2, 2, 2);
        BlockPos lightOn = clock.west(), lanternOn = clock.north(), lightWithout = clock.east(), lanternWith = clock.south();
        BlockPos lampOn = clock.above(), lampWith = clock.below();
        BlockPos[] watched = {lightOn, lanternOn, lightWithout, lanternWith, lampOn, lampWith};
        for (int i = 0; i < 4; i++) helper.setBlock(watched[i].below(), Blocks.STONE);
        BlockState lamp = Deco.LAMPS.get(1).get().defaultBlockState();
        helper.setBlock(lampOn, lamp.setValue(LightMode.MODE, LightMode.ALWAYS_ON));
        helper.setBlock(lampWith, lamp.setValue(LightMode.MODE, LightMode.WITH_SIGNAL));
        BlockState light = Deco.LIGHTS.get(1).get().defaultBlockState().setValue(CrystalLightBlock.FACING, Direction.UP);
        BlockState lantern = Deco.LANTERNS.get(1).get().defaultBlockState();
        helper.setBlock(lightOn, light.setValue(LightMode.MODE, LightMode.ALWAYS_ON));
        helper.setBlock(lanternOn, lantern.setValue(LightMode.MODE, LightMode.ALWAYS_ON));
        helper.setBlock(lightWithout, light.setValue(LightMode.MODE, LightMode.WITHOUT_SIGNAL));
        helper.setBlock(lanternWith, lantern.setValue(LightMode.MODE, LightMode.WITH_SIGNAL));
        BlockState[] last = new BlockState[watched.length];
        int[] writes = new int[watched.length], tick = {0}, flips = {0};
        for (int i = 0; i < watched.length; i++) last[i] = helper.getBlockState(watched[i]);
        helper.onEachTick(() -> {
            int t = tick[0]++;
            if (t < 40 && t % 2 == 0) { // a clock: on 2 ticks, off 2 ticks, 20 flips
                helper.setBlock(clock, (t / 2) % 2 == 0 ? Blocks.REDSTONE_BLOCK : Blocks.AIR);
                flips[0]++;
            }
            for (int i = 0; i < watched.length; i++) {
                BlockState s = helper.getBlockState(watched[i]);
                if (s != last[i]) writes[i]++;
                last[i] = s;
            }
        });
        helper.runAfterDelay(50, () -> {
            helper.assertValueEqual(flips[0], 20, "clock flips");
            helper.assertValueEqual(writes[0], 0, "block state writes of the Always-on light");
            helper.assertValueEqual(writes[1], 0, "block state writes of the Always-on lantern");
            helper.assertValueEqual(writes[2], 20, "block state writes of the Without-signal light");
            helper.assertValueEqual(writes[3], 20, "block state writes of the With-signal lantern");
            helper.assertTrue(helper.getBlockState(lightOn).getLightEmission() == 14, "the Always-on light stays lit");
            helper.assertTrue(helper.getBlockState(lanternOn).getLightEmission() == 15, "the Always-on lantern stays lit");
            helper.assertValueEqual(writes[4], 0, "block state writes of the Always-on lamp");
            helper.assertTrue(writes[5] >= 2, "the With-signal lamp follows the clock (writes: " + writes[5] + ")");
            helper.assertTrue(helper.getBlockState(lampOn).getLightEmission() == 15, "the Always-on lamp stays lit");
            helper.assertTrue(helper.getBlockState(lampWith).getLightEmission() == 0, "the With-signal lamp is dark after the clock stops");
            // the signal comes on while Always on (not stored), then a mode change reads it
            helper.setBlock(clock, Blocks.REDSTONE_BLOCK);
            helper.assertTrue(!helper.getBlockState(lightOn).getValue(CrystalLightBlock.POWERED), "Always on stores no signal");
            LightMode.set(helper.getLevel(), helper.absolutePos(lightOn), LightMode.WITHOUT_SIGNAL);
            LightMode.set(helper.getLevel(), helper.absolutePos(lanternOn), LightMode.WITH_SIGNAL);
            helper.assertTrue(helper.getBlockState(lightOn).getValue(CrystalLightBlock.POWERED), "mode change reads the light's signal");
            helper.assertTrue(helper.getBlockState(lightOn).getLightEmission() == 0, "Without signal, with a signal: dark");
            helper.assertTrue(helper.getBlockState(lanternOn).getValue(PillarLanternBlock.POWERED), "mode change reads the lantern's signal");
            helper.assertTrue(helper.getBlockState(lanternOn).getLightEmission() == 15, "With signal, with a signal: lit");
            helper.assertTrue(!helper.getBlockState(lampOn).getValue(RiftLampBlock.LIT), "Always-on lamp stores no signal");
            LightMode.set(helper.getLevel(), helper.absolutePos(lampOn), LightMode.WITHOUT_SIGNAL);
            helper.assertTrue(helper.getBlockState(lampOn).getValue(RiftLampBlock.LIT), "mode change reads the lamp's signal");
            helper.assertTrue(helper.getBlockState(lampOn).getLightEmission() == 0, "lamp Without signal, with a signal: dark");
            helper.succeed();
        });
    }

    /**
     * #222: every Rift Lamp item (each tier, plain and old inverted; no mode on the item, then each mode) places a lamp
     * that, with no signal, is lit exactly when the item's model is the lit one (items/<id>.json, picked by the item's
     * mode the way the client does).
     */
    static void lampItemLook(GameTestHelper helper) {
        FakePlayer p = fake(helper, "lamp-look");
        BlockPos at = new BlockPos(2, 1, 2);
        List<net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.level.block.Block, RiftLampBlock>> all = new java.util.ArrayList<>(Deco.LAMPS);
        all.addAll(Deco.INVERTED_LAMPS);
        int checked = 0;
        for (var holder : all) {
            String id = holder.getId().getPath();
            com.google.gson.JsonObject model;
            try (var in = DecoGameTests.class.getClassLoader().getResourceAsStream("assets/draconicascension/items/" + id + ".json")) {
                helper.assertTrue(in != null, "item model of " + id + " on the class path");
                model = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))
                        .getAsJsonObject().getAsJsonObject("model");
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
            for (int m = -1; m < LightMode.values().length; m++) {
                ItemStack stack = new ItemStack(holder.get());
                LightMode mode = m < 0 ? null : LightMode.values()[m];
                if (mode != null) LightMode.setOnItem(stack, mode);
                p.setItemInHand(InteractionHand.MAIN_HAND, stack);
                helper.placeAt(p, stack, at.below(), Direction.UP);
                BlockState placed = helper.getBlockState(at);
                helper.assertTrue(placed.getBlock() instanceof RiftLampBlock && !placed.getValue(RedstoneLampBlock.LIT), id + ": placed, no signal");
                boolean lit = placed.getLightEmission() == 15;
                com.google.gson.JsonObject pick = model.getAsJsonObject("fallback");
                if (mode != null)
                    for (var c : model.getAsJsonArray("cases"))
                        if (c.getAsJsonObject().get("when").getAsString().equals(mode.getSerializedName())) pick = c.getAsJsonObject().getAsJsonObject("model");
                boolean itemLit = pick.get("model").getAsString().endsWith("_on");
                helper.assertTrue(lit == itemLit, id + " (item mode " + mode + "): placed " + (lit ? "lit" : "off") + ", item looks " + (itemLit ? "lit" : "off"));
                helper.setBlock(at, Blocks.AIR);
                checked++;
            }
        }
        helper.assertTrue(checked == 32, "4 tiers x 2 lamp kinds x 4 item modes, got " + checked);
        helper.succeed();
    }

    /** #129: sneak + right-click with an empty hand steps a lamp's and a lantern's mode; a plain right-click does not. */
    static void sneakCycles(GameTestHelper helper) {
        BlockPos lamp = new BlockPos(1, 1, 2), lantern = new BlockPos(3, 2, 2);
        helper.setBlock(lantern.below(), Blocks.STONE);
        helper.setBlock(lamp, Deco.LAMPS.get(2).get());
        helper.setBlock(lantern, Deco.LANTERNS.get(2).get());
        FakePlayer p = fake(helper, "cycler");
        click(helper, p, lamp, false);
        helper.assertTrue(helper.getBlockState(lamp).getValue(LightMode.MODE) == LightMode.WITH_SIGNAL, "a plain click changes nothing");
        click(helper, p, lamp, true);
        helper.assertTrue(helper.getBlockState(lamp).getValue(LightMode.MODE) == LightMode.WITHOUT_SIGNAL, "With signal -> Without signal");
        helper.assertTrue(helper.getBlockState(lamp).getLightEmission() == 15, "and it lights up");
        click(helper, p, lamp, true);
        helper.assertTrue(helper.getBlockState(lamp).getValue(LightMode.MODE) == LightMode.ALWAYS_ON, "-> Always on (wraps round)");
        click(helper, p, lantern, true);
        helper.assertTrue(helper.getBlockState(lantern).getValue(LightMode.MODE) == LightMode.WITH_SIGNAL, "lantern: Always on -> With signal");
        helper.assertTrue(helper.getBlockState(lantern).getLightEmission() == 0, "dark without a signal");
        helper.succeed();
    }

    /** A light starts as the cube; a picked shape is set on the block, and a broken light drops an item that keeps it. */
    static void lightShape(GameTestHelper helper) {
        BlockPos floor = new BlockPos(2, 1, 2), pos = floor.above();
        helper.setBlock(floor, Blocks.STONE);
        helper.setBlock(pos, Deco.LIGHTS.get(1).get().defaultBlockState().setValue(CrystalLightBlock.FACING, Direction.UP));
        helper.assertTrue(helper.getBlockState(pos).getValue(CrystalLightBlock.SHAPE) == LightShapes.DEFAULT, "a new light is the cube");
        int dodeca = LightShapes.KEYS.indexOf("dodecahedron");
        helper.assertTrue(!LightShapeNet.setShape(helper.getLevel(), helper.absolutePos(floor), dodeca), "only a crystal light takes a shape");
        helper.assertTrue(LightShapeNet.setShape(helper.getLevel(), helper.absolutePos(pos), dodeca), "the shape is set");
        helper.assertTrue(helper.getBlockState(pos).getValue(CrystalLightBlock.SHAPE) == dodeca, "the block shows it");
        ItemStack stack = new ItemStack(Deco.LIGHTS.get(1).get());
        helper.assertTrue(LightShapeNet.shapeOf(stack) == LightShapes.DEFAULT, "an item without a shape places the cube");
        LightShapeNet.setShape(stack, 3);
        helper.assertTrue(LightShapeNet.shapeOf(stack) == 3, "the item keeps a picked shape");
        helper.getLevel().destroyBlock(helper.absolutePos(pos), true); // with drops (the helper's destroyBlock drops nothing)
        helper.succeedWhen(() -> {
            var drops = helper.getEntities(net.minecraft.world.entity.EntityType.ITEM);
            helper.assertTrue(drops.stream().anyMatch(e -> e.getItem().is(Deco.LIGHTS.get(1).get().asItem())
                    && LightShapeNet.shapeOf(e.getItem()) == dodeca), "the dropped light keeps its shape");
        });
    }

    /** Two floor trims side by side join; a trim whose block underneath goes away breaks. */
    static void trimJoins(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 2, 2), b = a.east();
        helper.setBlock(a.below(), Blocks.STONE);
        helper.setBlock(b.below(), Blocks.STONE);
        EnergyTrimBlock trim = Deco.TRIMS.get(1).get();
        helper.setBlock(a, trim.defaultBlockState());
        BlockState placed = trim.connect(trim.defaultBlockState(), helper.getLevel(), helper.absolutePos(b));
        helper.setBlock(b, placed);
        helper.assertTrue(helper.getBlockState(b).getValue(PipeBlock.WEST), "the new trim joins the one to its west");
        helper.assertTrue(helper.getBlockState(a).getValue(PipeBlock.EAST), "the old trim joined the new one to its east");
        helper.assertTrue(!helper.getBlockState(a).getValue(PipeBlock.UP), "never joins out of its plane");
        helper.setBlock(b.below(), Blocks.AIR);
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.AIR, b);
            helper.assertTrue(!helper.getBlockState(a).getValue(PipeBlock.EAST), "the trim left alone no longer joins east");
        });
    }

    /**
     * #295: a floor trim against a wall and a wall trim one block up join into one bend: the floor trim bends up (inside
     * corner), the wall trim's arm runs down to it. A wall trim of another tier does not join.
     */
    static void trimInsideCorner(GameTestHelper helper) {
        BlockPos floor = new BlockPos(2, 2, 2), wall = floor.above();
        helper.setBlock(floor.below(), Blocks.STONE);
        helper.setBlock(floor.south(), Blocks.STONE);
        helper.setBlock(wall.south(), Blocks.STONE);
        EnergyTrimBlock trim = Deco.TRIMS.get(2).get(), other = Deco.TRIMS.get(3).get();
        helper.setBlock(floor, trim.defaultBlockState());
        helper.setBlock(wall, trim.connect(trim.defaultBlockState().setValue(EnergyTrimBlock.FACING, Direction.NORTH),
                helper.getLevel(), helper.absolutePos(wall)));
        var level = helper.getLevel();
        helper.assertTrue(EnergyTrimBlock.kind(helper.getBlockState(floor), level, helper.absolutePos(floor), Direction.SOUTH) == TrimJoin.Kind.INNER,
                "the floor trim bends up the wall");
        helper.assertTrue(EnergyTrimBlock.kind(helper.getBlockState(floor), level, helper.absolutePos(floor), Direction.NORTH) == TrimJoin.Kind.NONE,
                "only on the wall side");
        helper.assertTrue(helper.getBlockState(wall).getValue(PipeBlock.DOWN), "the wall trim's arm runs down to the bend");
        helper.assertTrue(helper.getBlockState(wall).getLightEmission() == 7 && helper.getBlockState(floor).getLightEmission() == 7, "light 7 as before");
        helper.assertTrue(helper.getBlockState(floor).getCollisionShape(level, helper.absolutePos(floor)).isEmpty(), "still walk-through");
        helper.setBlock(wall, other.defaultBlockState().setValue(EnergyTrimBlock.FACING, Direction.NORTH));
        helper.assertTrue(EnergyTrimBlock.kind(helper.getBlockState(floor), level, helper.absolutePos(floor), Direction.SOUTH) == TrimJoin.Kind.NONE,
                "another tier does not bend");
        helper.assertTrue(!other.connect(helper.getBlockState(wall), level, helper.absolutePos(wall)).getValue(PipeBlock.DOWN),
                "nor join down");
        helper.succeed();
    }

    /**
     * #312: a trim on top of a block and one on its side join over the edge; a trim on the next face of a pillar joins
     * round it. Another tier does not join.
     */
    static void trimOutsideCorner(GameTestHelper helper) {
        BlockPos block = new BlockPos(2, 1, 2), top = block.above(), side = block.south(), round = block.east();
        helper.setBlock(block, Blocks.STONE);
        EnergyTrimBlock trim = Deco.TRIMS.get(0).get(), other = Deco.TRIMS.get(1).get();
        helper.setBlock(top, trim.defaultBlockState());
        helper.setBlock(side, trim.defaultBlockState().setValue(EnergyTrimBlock.FACING, Direction.SOUTH));
        helper.setBlock(round, trim.defaultBlockState().setValue(EnergyTrimBlock.FACING, Direction.EAST));
        var level = helper.getLevel();
        helper.assertTrue(EnergyTrimBlock.kind(helper.getBlockState(top), level, helper.absolutePos(top), Direction.SOUTH) == TrimJoin.Kind.OUTER,
                "the top trim wraps over the south edge");
        helper.assertTrue(EnergyTrimBlock.kind(helper.getBlockState(side), level, helper.absolutePos(side), Direction.UP) == TrimJoin.Kind.OUTER,
                "the side trim wraps up over it");
        helper.assertTrue(EnergyTrimBlock.kind(helper.getBlockState(side), level, helper.absolutePos(side), Direction.EAST) == TrimJoin.Kind.OUTER,
                "the south face trim wraps round to the east face");
        helper.assertTrue(EnergyTrimBlock.kind(helper.getBlockState(round), level, helper.absolutePos(round), Direction.SOUTH) == TrimJoin.Kind.OUTER,
                "and the east face trim round to the south face");
        helper.assertTrue(EnergyTrimBlock.kind(helper.getBlockState(top), level, helper.absolutePos(top), Direction.NORTH) == TrimJoin.Kind.NONE,
                "no trim on the north side");
        helper.assertTrue(helper.getBlockState(top).getCollisionShape(level, helper.absolutePos(top)).isEmpty(), "still walk-through");
        helper.setBlock(side, other.defaultBlockState().setValue(EnergyTrimBlock.FACING, Direction.SOUTH));
        helper.assertTrue(EnergyTrimBlock.kind(helper.getBlockState(top), level, helper.absolutePos(top), Direction.SOUTH) == TrimJoin.Kind.NONE,
                "another tier does not wrap");
        helper.succeed();
    }

    /** Sets a crystal gate the way placing it does: joined to the gates above and below. */
    private static void gate(GameTestHelper helper, BlockPos pos, int tier, Direction facing) {
        BlockState s = Deco.GATES.get(tier).get().defaultBlockState().setValue(CrystalGateBlock.FACING, facing);
        helper.setBlock(pos, CrystalGateBlock.connect(s, helper.getLevel(), helper.absolutePos(pos)));
    }

    /**
     * #311: two gates of the same tier and facing, stacked 1 wide and 2 high, join into one tall gate: both open when
     * either is used, both close again, and a redstone signal on one opens both. Breaking one leaves a normal gate.
     */
    static void stackedGates(GameTestHelper helper) {
        BlockPos low = new BlockPos(2, 1, 2), high = low.above();
        gate(helper, low, 1, Direction.NORTH);
        gate(helper, high, 1, Direction.NORTH);
        helper.assertTrue(helper.getBlockState(low).getValue(CrystalGateBlock.UP), "the bottom gate joins the one above");
        helper.assertTrue(helper.getBlockState(high).getValue(CrystalGateBlock.DOWN), "the top gate joins the one below");
        FakePlayer p = fake(helper, "gate");
        click(helper, p, low, false);
        for (BlockPos g : List.of(low, high))
            helper.assertTrue(helper.getBlockState(g).getValue(CrystalGateBlock.OPEN), "using the bottom gate opens both: " + g);
        helper.assertTrue(helper.getBlockState(low).getValue(CrystalGateBlock.FACING) == helper.getBlockState(high).getValue(CrystalGateBlock.FACING),
                "both swing the same way");
        helper.assertTrue(helper.getBlockState(low).getValue(CrystalGateBlock.UP) && helper.getBlockState(high).getValue(CrystalGateBlock.DOWN),
                "still one gate after opening");
        click(helper, p, high, false);
        for (BlockPos g : List.of(low, high))
            helper.assertTrue(!helper.getBlockState(g).getValue(CrystalGateBlock.OPEN), "using the top gate closes both: " + g);
        helper.setBlock(low.west(), Blocks.REDSTONE_BLOCK);
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getBlockState(low).getValue(CrystalGateBlock.OPEN), "the powered gate opens");
            helper.assertTrue(helper.getBlockState(high).getValue(CrystalGateBlock.OPEN), "and the one stacked on it");
            helper.assertTrue(helper.getBlockState(low).getValue(CrystalGateBlock.POWERED) && !helper.getBlockState(high).getValue(CrystalGateBlock.POWERED),
                    "each keeps its own signal");
        });
    }

    /**
     * #311: only the same tier and facing join; breaking one leaves a normal gate; a gate saved before #311 (no up /
     * down) loads as a single gate with its open state.
     */
    static void stackedGateRules(GameTestHelper helper) {
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(3, 1, 1), c = new BlockPos(1, 1, 3);
        gate(helper, a, 0, Direction.NORTH);
        gate(helper, a.above(), 2, Direction.NORTH);
        helper.assertTrue(!helper.getBlockState(a).getValue(CrystalGateBlock.UP), "another tier does not join");
        gate(helper, b, 0, Direction.NORTH);
        gate(helper, b.above(), 0, Direction.EAST);
        helper.assertTrue(!helper.getBlockState(b).getValue(CrystalGateBlock.UP), "another facing does not join");
        gate(helper, c, 3, Direction.SOUTH);
        gate(helper, c.above(), 3, Direction.SOUTH);
        helper.assertTrue(helper.getBlockState(c).getValue(CrystalGateBlock.UP), "joined");
        helper.setBlock(c.above(), Blocks.AIR);
        helper.assertTrue(!helper.getBlockState(c).getValue(CrystalGateBlock.UP), "breaking the top one leaves a normal gate");
        CompoundTag old = new CompoundTag();
        old.putString("Name", "draconicascension:chaotic_crystal_fence_gate");
        CompoundTag props = new CompoundTag();
        props.putString("facing", "west");
        props.putString("in_wall", "false");
        props.putString("open", "true");
        props.putString("powered", "false");
        old.put("Properties", props);
        BlockState loaded = BlockState.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
        helper.assertTrue(loaded.is(Deco.GATES.get(3).get()), "the old gate loads as the gate");
        helper.assertTrue(loaded.getValue(CrystalGateBlock.OPEN) && loaded.getValue(CrystalGateBlock.FACING) == Direction.WEST, "keeps open and facing");
        helper.assertTrue(!loaded.getValue(CrystalGateBlock.UP) && !loaded.getValue(CrystalGateBlock.DOWN), "and is a single gate");
        helper.succeed();
    }

    /** A pedestal keeps the item it was given, and drops it when broken. */
    static void pedestal(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, Deco.PEDESTALS.get(3).get());
        TrophyPedestalTile tile = helper.getBlockEntity(pos, TrophyPedestalTile.class);
        tile.setItem(new ItemStack(Items.DIAMOND_SWORD));
        helper.assertTrue(tile.item().is(Items.DIAMOND_SWORD), "holds the sword");
        helper.destroyBlock(pos);
        helper.succeedWhen(() -> helper.assertItemEntityPresent(Items.DIAMOND_SWORD));
    }

    // ------------------------------------------------------------------ #127 owner lock and spin toggle

    static FakePlayer fake(GameTestHelper helper, String role) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(helper.getLevel(), new GameProfile(id, "da-" + role + "-" + id.toString().substring(0, 6)));
    }

    /** A right-click on the pedestal the way the server does it: with the item, then (if passed on) with the empty hand. */
    static void click(GameTestHelper helper, FakePlayer p, BlockPos pos, boolean sneak) {
        BlockPos abs = helper.absolutePos(pos);
        p.setShiftKeyDown(sneak);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        var state = helper.getLevel().getBlockState(abs);
        ItemStack held = p.getMainHandItem();
        boolean suppressed = sneak && !held.isEmpty(); // vanilla: sneaking with an item uses the item, not the block
        if (!suppressed && !state.useItemOn(held, helper.getLevel(), p, InteractionHand.MAIN_HAND, hit).consumesAction())
            state.useWithoutItem(helper.getLevel(), p, hit);
        p.setShiftKeyDown(false);
    }

    /**
     * A pedestal saved before #127 (only its item, no owner, no spin key) loads with its item, spinning and unowned.
     * The first player to take claims it; after that a stranger can't take, put or toggle, the owner can.
     */
    static void pedestalOldSave(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, Deco.PEDESTALS.get(1).get());
        TrophyPedestalTile tile = helper.getBlockEntity(pos, TrophyPedestalTile.class);
        var regs = helper.getLevel().registryAccess();
        CompoundTag old = new CompoundTag();
        old.store("item", ItemStack.CODEC, RegistryOps.create(NbtOps.INSTANCE, regs), new ItemStack(Items.DRAGON_EGG));
        tile.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, regs, old));
        helper.assertTrue(tile.item().is(Items.DRAGON_EGG), "the old pedestal keeps its item");
        helper.assertTrue(tile.spins(), "an old pedestal spins");
        helper.assertTrue(tile.accessOwner() == null, "an old pedestal has no owner");

        FakePlayer first = fake(helper, "first"), stranger = fake(helper, "stranger");
        click(helper, first, pos, false);
        helper.assertTrue(tile.item().isEmpty(), "the first player took the item");
        helper.assertTrue(first.getInventory().contains(new ItemStack(Items.DRAGON_EGG)), "into their inventory");
        helper.assertValueEqual(tile.accessOwner(), first.getUUID(), "the first taker claimed it");

        first.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 2));
        click(helper, first, pos, false);
        helper.assertTrue(tile.item().is(Items.DIAMOND) && tile.item().getCount() == 1, "the owner put one diamond on");

        click(helper, stranger, pos, false);
        helper.assertTrue(tile.item().is(Items.DIAMOND), "a stranger can't take it");
        helper.assertTrue(!stranger.getInventory().contains(new ItemStack(Items.DIAMOND)), "the stranger got nothing");
        click(helper, stranger, pos, true);
        helper.assertTrue(tile.spins(), "a stranger can't stop the spin");

        first.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); // the toggle needs an empty hand
        click(helper, first, pos, true);
        helper.assertTrue(!tile.spins(), "the owner's sneak + right-click stops the spin");
        CompoundTag saved = tile.saveCustomOnly(regs);
        helper.assertTrue(!saved.getBooleanOr("spin", true), "spin off is saved");
        helper.assertTrue(saved.getStringOr("owner", "").equals(first.getUUID().toString()), "the owner is saved");
        click(helper, first, pos, true);
        helper.assertTrue(tile.spins(), "and on again");
        helper.succeed();
    }

    /** A pedestal placed by a player is theirs: a stranger with an item can't put it on the empty pedestal. */
    static void pedestalPlacerOwns(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        FakePlayer owner = fake(helper, "owner"), stranger = fake(helper, "stranger");
        ItemStack stack = new ItemStack(Deco.PEDESTALS.get(0).get());
        owner.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.placeAt(owner, stack, pos.below(), Direction.UP);
        TrophyPedestalTile tile = helper.getBlockEntity(pos, TrophyPedestalTile.class);
        helper.assertValueEqual(tile.accessOwner(), owner.getUUID(), "the placer owns it");
        stranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD));
        click(helper, stranger, pos, false);
        helper.assertTrue(tile.item().isEmpty(), "a stranger can't put an item on");
        helper.assertTrue(stranger.getMainHandItem().is(Items.EMERALD), "and keeps it");
        helper.succeed();
    }
}
