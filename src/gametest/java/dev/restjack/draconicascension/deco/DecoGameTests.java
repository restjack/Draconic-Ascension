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
                new DAGameTests.Test("deco_crystal_light_shape_kept", DAGameTests.AIR_5x4x5, 40, DecoGameTests::lightShape),
                new DAGameTests.Test("deco_energy_trim_joins", DAGameTests.AIR_5x4x5, 40, DecoGameTests::trimJoins),
                new DAGameTests.Test("deco_trophy_pedestal_holds_and_drops", DAGameTests.AIR_5x4x5, 40, DecoGameTests::pedestal),
                new DAGameTests.Test("deco_trophy_pedestal_old_save_claimed", DAGameTests.AIR_5x4x5, 40, DecoGameTests::pedestalOldSave),
                new DAGameTests.Test("deco_trophy_pedestal_placer_owns", DAGameTests.AIR_5x4x5, 40, DecoGameTests::pedestalPlacerOwns));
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

    /** The inverted light is dark until a signal lights it; the inverted lamp is lit until a signal turns it off. */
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
