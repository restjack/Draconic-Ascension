package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.Map;

/**
 * #224: the Decorative Crystal: every style places in every tier (with its item, as a player does), the picker sets
 * the style, tier and options (and refuses what it should), the drop, the motion's block entity, the saved properties
 * and old saves.
 */
public final class DecoCrystalGameTests {
    private DecoCrystalGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("deco_crystal_every_style_and_tier_places", DAGameTests.AIR_9x5x9, 40, DecoCrystalGameTests::everyStyleAndTier),
                new DAGameTests.Test("deco_crystal_picker_sets_style_and_tier", DAGameTests.AIR_5x4x5, 40, DecoCrystalGameTests::picker),
                new DAGameTests.Test("deco_crystal_break_drops_only_itself", DAGameTests.AIR_5x4x5, 40, DecoCrystalGameTests::drops),
                new DAGameTests.Test("deco_crystal_motion_block_entity", DAGameTests.AIR_5x4x5, 40, DecoCrystalGameTests::motion),
                new DAGameTests.Test("deco_crystal_properties_saved_and_old_saves", DAGameTests.AIR_5x4x5, 40, DecoCrystalGameTests::saves));
    }

    private static ItemStack item(DecoCrystal.Style style, DecoCrystal.Tier tier) {
        ItemStack stack = new ItemStack(Deco.CRYSTAL.get());
        DecoCrystalNet.set(stack, DecoCrystalNet.STYLE, style.ordinal());
        DecoCrystalNet.set(stack, DecoCrystalNet.TIER, tier.ordinal());
        return stack;
    }

    /**
     * 6 styles x 4 tiers placed by a player with picked items, on floors and on walls: each keeps its style and tier,
     * stands on the clicked face, gives its light, has no block entity (still), and a hitbox smaller than the block.
     */
    static void everyStyleAndTier(GameTestHelper helper) {
        FakePlayer p = DecoGameTests.fake(helper, "crystal");
        int n = 0;
        for (DecoCrystal.Style style : DecoCrystal.Style.values())
            for (DecoCrystal.Tier tier : DecoCrystal.Tier.values()) {
                BlockPos support = new BlockPos(1 + (n % 4) * 2, 1, 1 + (n / 4) * 1);
                boolean wall = n % 2 == 1;
                Direction face = wall ? Direction.EAST : Direction.UP;
                helper.setBlock(support, Blocks.STONE);
                ItemStack stack = item(style, tier);
                p.setItemInHand(InteractionHand.MAIN_HAND, stack);
                helper.placeAt(p, stack, support, face);
                BlockPos at = support.relative(face);
                BlockState s = helper.getBlockState(at);
                String what = style.getSerializedName() + " " + tier.getSerializedName();
                helper.assertTrue(s.is(Deco.CRYSTAL.get()), what + " is placed: " + s);
                helper.assertTrue(s.getValue(DecoCrystalBlock.STYLE) == style && s.getValue(DecoCrystalBlock.TIER) == tier, what + " keeps style and tier: " + s);
                helper.assertTrue(s.getValue(DecoCrystalBlock.FACING) == face, what + " stands on the clicked face");
                helper.assertTrue(s.getValue(DecoCrystalBlock.MOTION) == DecoCrystal.Motion.STILL && helper.getLevel().getBlockEntity(helper.absolutePos(at)) == null,
                        what + ": still, no block entity");
                helper.assertTrue(s.getLightEmission() == DecoCrystal.LIGHT_LEVELS[DecoCrystal.DEFAULT_LIGHT], what + " gives light 10");
                AABB box = s.getShape(helper.getLevel(), helper.absolutePos(at)).bounds();
                helper.assertTrue(box.getXsize() < 1 && box.getZsize() < 1 || box.getYsize() < 1, what + ": hitbox is the crystal, not a full block: " + box);
                n++;
            }
        helper.succeed();
    }

    /**
     * The picker's server half: on a placed crystal (style, tier, then base, tilt, light, motion) and on the item in
     * hand; bad values, a block that is no crystal and a crystal out of reach are refused.
     */
    static void picker(GameTestHelper helper) {
        BlockPos floor = new BlockPos(2, 1, 2), pos = floor.above();
        helper.setBlock(floor, Blocks.STONE);
        helper.setBlock(pos, Deco.CRYSTAL.get().defaultBlockState());
        FakePlayer p = DecoGameTests.fake(helper, "crystal");
        Vec3 near = Vec3.atCenterOf(helper.absolutePos(pos.east()));
        p.setPos(near.x, near.y, near.z);
        BlockPos abs = helper.absolutePos(pos);
        helper.assertTrue(DecoCrystalNet.apply(p, new DecoCrystalNet.Set(DecoCrystalNet.STYLE, DecoCrystal.Style.WEAVE.ordinal(), -1, abs)), "style set");
        helper.assertTrue(DecoCrystalNet.apply(p, new DecoCrystalNet.Set(DecoCrystalNet.TIER, DecoCrystal.Tier.CHAOTIC.ordinal(), -1, abs)), "tier set");
        BlockState s = helper.getBlockState(pos);
        helper.assertTrue(s.getValue(DecoCrystalBlock.STYLE) == DecoCrystal.Style.WEAVE && s.getValue(DecoCrystalBlock.TIER) == DecoCrystal.Tier.CHAOTIC,
                "the block shows the picked style and tier: " + s);
        for (int what : new int[]{DecoCrystalNet.BASE, DecoCrystalNet.TILTED, DecoCrystalNet.LIGHT}) {
            int before = DecoCrystalNet.index(helper.getBlockState(pos), what);
            int next = (before + 1) % DecoCrystalNet.CHOICES.get(what).getPossibleValues().size();
            helper.assertTrue(DecoCrystalNet.apply(p, new DecoCrystalNet.Set(what, next, -1, abs)), "option " + what + " set");
            helper.assertTrue(DecoCrystalNet.index(helper.getBlockState(pos), what) == next, "option " + what + " shows");
        }
        helper.assertTrue(helper.getBlockState(pos).getLightEmission() == 15, "light: the next step after 10 is 15");
        helper.assertTrue(!DecoCrystalNet.apply(p, new DecoCrystalNet.Set(DecoCrystalNet.STYLE, 99, -1, abs)), "a bad style is refused");
        helper.assertTrue(!DecoCrystalNet.apply(p, new DecoCrystalNet.Set(42, 0, -1, abs)), "a bad choice is refused");
        helper.assertTrue(!DecoCrystalNet.apply(p, new DecoCrystalNet.Set(DecoCrystalNet.STYLE, 0, -1, helper.absolutePos(floor))), "stone takes no style");
        helper.assertTrue(!DecoCrystalNet.apply(p, new DecoCrystalNet.Set(DecoCrystalNet.STYLE, 0, -1, abs.offset(40, 0, 0))), "out of reach is refused");
        helper.assertTrue(helper.getBlockState(pos).getValue(DecoCrystalBlock.STYLE) == DecoCrystal.Style.WEAVE, "a refused pick changes nothing");
        // the item in hand
        ItemStack stack = new ItemStack(Deco.CRYSTAL.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.assertTrue(DecoCrystalNet.apply(p, new DecoCrystalNet.Set(DecoCrystalNet.STYLE, DecoCrystal.Style.CELESTIAL.ordinal(), 0, BlockPos.ZERO)), "item style");
        helper.assertTrue(DecoCrystalNet.apply(p, new DecoCrystalNet.Set(DecoCrystalNet.TIER, DecoCrystal.Tier.WYVERN.ordinal(), 0, BlockPos.ZERO)), "item tier");
        BlockState placed = DecoCrystalNet.stateOf(p.getMainHandItem());
        helper.assertTrue(placed.getValue(DecoCrystalBlock.STYLE) == DecoCrystal.Style.CELESTIAL && placed.getValue(DecoCrystalBlock.TIER) == DecoCrystal.Tier.WYVERN,
                "the item will place the picked style and tier");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Blocks.STONE));
        helper.assertTrue(!DecoCrystalNet.apply(p, new DecoCrystalNet.Set(DecoCrystalNet.STYLE, 0, 0, BlockPos.ZERO)), "a stone in hand takes no style");
        helper.succeed();
    }

    /** Breaking it (as a player in survival) drops one Decorative Crystal that keeps its choices, and nothing else. */
    static void drops(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos.below(), Blocks.STONE);
        BlockState s = Deco.CRYSTAL.get().defaultBlockState().setValue(DecoCrystalBlock.STYLE, DecoCrystal.Style.CHAOS)
                .setValue(DecoCrystalBlock.TIER, DecoCrystal.Tier.DRACONIC).setValue(DecoCrystalBlock.BASE, false)
                .setValue(DecoCrystalBlock.TILTED, true).setValue(DecoCrystalBlock.LIGHT, 0).setValue(DecoCrystalBlock.MOTION, DecoCrystal.Motion.BOB)
                .setValue(DecoCrystalBlock.FACING, Direction.NORTH);
        helper.setBlock(pos, s);
        helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
        helper.runAfterDelay(5, () -> {
            List<ItemStack> items = helper.getEntities(EntityType.ITEM).stream().map(ItemEntity::getItem).toList();
            helper.assertTrue(items.size() == 1 && items.get(0).is(Deco.CRYSTAL.get().asItem()) && items.get(0).getCount() == 1,
                    "one Decorative Crystal and nothing else: " + items);
            BlockState kept = DecoCrystalNet.stateOf(items.get(0));
            helper.assertTrue(kept.getValue(DecoCrystalBlock.STYLE) == DecoCrystal.Style.CHAOS && kept.getValue(DecoCrystalBlock.TIER) == DecoCrystal.Tier.DRACONIC
                    && !kept.getValue(DecoCrystalBlock.BASE) && kept.getValue(DecoCrystalBlock.TILTED) && kept.getValue(DecoCrystalBlock.LIGHT) == 0
                    && kept.getValue(DecoCrystalBlock.MOTION) == DecoCrystal.Motion.BOB, "the item keeps every choice: " + kept);
            helper.assertTrue(items.get(0).get(DataComponents.BLOCK_STATE).get(DecoCrystalBlock.FACING) == null, "but not the facing");
            helper.succeed();
        });
    }

    /** Only a moving crystal has a block entity: picking a motion adds it, picking Still removes it again. */
    static void motion(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, Deco.CRYSTAL.get().defaultBlockState());
        BlockPos abs = helper.absolutePos(pos);
        helper.assertTrue(helper.getLevel().getBlockEntity(abs) == null, "a still crystal has no block entity");
        helper.assertTrue(DecoCrystalNet.set(helper.getLevel(), abs, DecoCrystalNet.MOTION, DecoCrystal.Motion.SPIN.ordinal()), "spin set");
        helper.assertTrue(helper.getLevel().getBlockEntity(abs) instanceof DecoCrystalTile, "a spinning crystal has one");
        helper.assertTrue(DecoCrystalNet.set(helper.getLevel(), abs, DecoCrystalNet.MOTION, DecoCrystal.Motion.BOB.ordinal()), "bob set");
        helper.assertTrue(helper.getLevel().getBlockEntity(abs) instanceof DecoCrystalTile, "a bobbing crystal keeps it");
        helper.assertTrue(DecoCrystalNet.set(helper.getLevel(), abs, DecoCrystalNet.MOTION, DecoCrystal.Motion.STILL.ordinal()), "still set");
        helper.assertTrue(helper.getLevel().getBlockEntity(abs) == null, "still again: the block entity is gone");
        helper.succeed();
    }

    /**
     * Every choice is saved in the block state and loads back; a crystal saved with only some properties loads with the
     * defaults for the rest; and the deco blocks saved before #224 load as they were (the crystal only adds an id).
     */
    static void saves(GameTestHelper helper) {
        for (DecoCrystal.Style style : DecoCrystal.Style.values())
            for (DecoCrystal.Motion m : DecoCrystal.Motion.values()) {
                BlockState s = Deco.CRYSTAL.get().defaultBlockState().setValue(DecoCrystalBlock.STYLE, style).setValue(DecoCrystalBlock.MOTION, m)
                        .setValue(DecoCrystalBlock.TIER, DecoCrystal.Tier.values()[style.ordinal() % 4]).setValue(DecoCrystalBlock.FACING, Direction.SOUTH)
                        .setValue(DecoCrystalBlock.TILTED, true).setValue(DecoCrystalBlock.BASE, false).setValue(DecoCrystalBlock.LIGHT, 3);
                CompoundTag tag = NbtUtils.writeBlockState(s);
                helper.assertTrue(BlockState.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow() == s, "a saved crystal loads as it was: " + s);
            }
        BlockState partial = load("draconicascension:decorative_crystal", Map.of("style", "celestial", "tier", "wyvern"));
        helper.assertTrue(partial.getValue(DecoCrystalBlock.STYLE) == DecoCrystal.Style.CELESTIAL && partial.getValue(DecoCrystalBlock.TIER) == DecoCrystal.Tier.WYVERN
                && partial.getValue(DecoCrystalBlock.BASE) && partial.getValue(DecoCrystalBlock.MOTION) == DecoCrystal.Motion.STILL,
                "missing properties load as the defaults: " + partial);
        for (String t : DecoIds.TIERS)
            for (var e : DecoIds.ids(t).entrySet())
                helper.assertTrue(Deco.ALL.containsKey(e.getValue()), "every deco id is still registered: " + e.getValue());
        BlockState light = load("draconicascension:draconic_crystal_light", Map.of("facing", "north", "powered", "false", "shape", "3",
                "mode", "without_signal", "waterlogged", "false"));
        helper.assertTrue(light.is(Deco.LIGHTS.get(2).get()) && light.getValue(CrystalLightBlock.SHAPE) == 3, "a saved crystal light loads as it was");
        BlockState door = load("draconicascension:drake_crystal_door", Map.of("facing", "west", "half", "lower", "hinge", "left", "open", "true", "powered", "false"));
        helper.assertTrue(door.is(Deco.DOORS.get(0).get()), "a saved door loads as it was");
        helper.succeed();
    }

    private static BlockState load(String name, Map<String, String> properties) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name", name);
        CompoundTag props = new CompoundTag();
        properties.forEach(props::putString);
        tag.put("Properties", props);
        return BlockState.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
    }
}
