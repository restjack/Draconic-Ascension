package dev.restjack.draconicascension.tank;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import java.util.List;

/** The Bucket Card makes a bucket's build checks: a player who may not build (Adventure mode) neither picks up nor pours. */
public final class BucketCardGameTests {
    private BucketCardGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("bucket_card_needs_build_rights", DAGameTests.AIR_9x5x9, 100, BucketCardGameTests::buildRights),
                new DAGameTests.Test("bucket_card_follows_sort_and_tank", DAGameTests.AIR_9x5x9, 100, BucketCardGameTests::followsSortAndTank)); // #675
    }

    static ItemStack card(TankTile t) {
        ItemStack card = new ItemStack(Tanks.BUCKET_CARD.get());
        CompoundTag d = new CompoundTag();
        d.putString("key", t.channelKey());
        d.putInt("tier", t.tier());
        d.putString("dim", t.getLevel().dimension().identifier().toString());
        d.putLong("pos", t.getBlockPos().asLong());
        card.set(Tanks.CARD_DATA.get(), CustomData.of(d));
        return card;
    }

    static long water(TankTile t) {
        return t.channel().store.drain(FluidResource.of(Fluids.WATER), Long.MAX_VALUE, true);
    }

    static void buildRights(GameTestHelper h) {
        BlockPos tankAt = new BlockPos(1, 1, 1), floor = new BlockPos(4, 1, 4), source = new BlockPos(6, 1, 6);
        TankTile t = TankGameTests.place(h, 0, tankAt);
        t.keyForTest(DyeColor.MAGENTA.getId(), DyeColor.LIME.getId(), DyeColor.CYAN.getId());
        h.setBlock(floor, Blocks.STONE);
        h.setBlock(source, Blocks.WATER);
        FakePlayer p = TankAccessGameTests.player(h, "da-card");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    t.channel().store.fill(FluidResource.of(Fluids.WATER), 4000, false);
                    ItemStack card = card(t);
                    p.setItemInHand(InteractionHand.MAIN_HAND, card);
                    BlockPos s = h.absolutePos(source);
                    p.snapTo(s.getX() + 0.5, s.getY() + 1.2, s.getZ() + 0.5, 0F, 90F); // looking straight down at the water
                    BlockPos f = h.absolutePos(floor);
                    UseOnContext onFloor = new UseOnContext(p, InteractionHand.MAIN_HAND,
                            new BlockHitResult(f.getCenter().add(0, 0.5, 0), Direction.UP, f, false));

                    p.getAbilities().mayBuild = false; // Adventure mode
                    p.setShiftKeyDown(false);
                    card.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
                    h.assertTrue(h.getBlockState(source).is(Blocks.WATER), "picked up water without build rights");
                    h.assertTrue(water(t) == 4000, "the channel got water without build rights: " + water(t));
                    p.setShiftKeyDown(true);
                    card.useOn(onFloor);
                    h.assertTrue(h.getBlockState(floor.above()).isAir(), "poured water without build rights");
                    h.assertTrue(water(t) == 4000, "the channel paid water without build rights: " + water(t));

                    p.getAbilities().mayBuild = true;
                    card.useOn(onFloor);
                    h.assertTrue(h.getBlockState(floor.above()).is(Blocks.WATER), "could not pour with build rights");
                    h.assertTrue(water(t) == 3000, "pouring took " + (4000 - water(t)));
                    p.setShiftKeyDown(false);
                    card.use(h.getLevel(), p, InteractionHand.MAIN_HAND);
                    h.assertTrue(!h.getBlockState(source).is(Blocks.WATER), "could not pick up with build rights");
                    h.assertTrue(water(t) == 4000, "picking up gave " + (water(t) - 3000));
                })
                .thenSucceed();
    }

    /**
     * #675: a card set to the lava slot still pours lava after Sort moved the lava to another slot. A card whose saved
     * tank is no longer on the channel (moved away) no longer counts as near it.
     */
    static void followsSortAndTank(GameTestHelper h) {
        BlockPos tankAt = new BlockPos(1, 1, 1), floor = new BlockPos(4, 1, 4), floor2 = new BlockPos(6, 1, 6);
        TankTile t = TankGameTests.place(h, 0, tankAt);
        t.keyForTest(DyeColor.ORANGE.getId(), DyeColor.BLUE.getId(), DyeColor.PURPLE.getId());
        h.setBlock(floor, Blocks.STONE);
        h.setBlock(floor2, Blocks.STONE);
        FakePlayer p = TankAccessGameTests.player(h, "da-card2");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    TankChannels.Channel ch = t.channel();
                    ch.store.fill(0, FluidResource.of(Fluids.WATER), 1000, false);
                    ch.store.fill(1, FluidResource.of(Fluids.LAVA), 3000, false);
                    ItemStack card = card(t);
                    CompoundTag d = card.get(Tanks.CARD_DATA.get()).copyTag();
                    d.putInt("slot", 1);
                    d.putString("f", "minecraft:lava");
                    card.set(Tanks.CARD_DATA.get(), CustomData.of(d));
                    p.setItemInHand(InteractionHand.MAIN_HAND, card);
                    BlockPos f = h.absolutePos(floor);
                    p.snapTo(f.getX() + 0.5, f.getY() + 1.2, f.getZ() + 0.5, 0F, 90F);
                    p.setShiftKeyDown(true);
                    ch.sort();
                    h.assertTrue(FluidResource.of(Fluids.LAVA).equals(ch.store.slot(0).fluid), "Sort did not put the lava first");
                    card.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(f.getCenter().add(0, 0.5, 0), Direction.UP, f, false)));
                    h.assertTrue(h.getBlockState(floor.above()).is(Blocks.LAVA), "the card did not pour its lava after Sort");
                    h.assertValueEqual(card.get(Tanks.CARD_DATA.get()).copyTag().getIntOr("slot", -1), 0, "the card's slot followed the lava");

                    // the tank the card was linked to is gone from its place: the card no longer works there
                    CompoundTag moved = card.get(Tanks.CARD_DATA.get()).copyTag();
                    moved.putLong("pos", h.absolutePos(tankAt.east(2)).asLong());
                    card.set(Tanks.CARD_DATA.get(), CustomData.of(moved));
                    h.assertFalse(BucketCard.linkedTankThere(ch, moved.getStringOr("dim", ""), h.absolutePos(tankAt.east(2))), "an empty spot counts as the tank");
                    h.assertTrue(BucketCard.linkedTankThere(ch, moved.getStringOr("dim", ""), h.absolutePos(tankAt)), "the tank's own spot does not count");
                    BlockPos f2 = h.absolutePos(floor2);
                    card.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(f2.getCenter().add(0, 0.5, 0), Direction.UP, f2, false)));
                    h.assertTrue(h.getBlockState(floor2.above()).isAir(), "poured near a spot the tank left");
                })
                .thenSucceed();
    }
}
