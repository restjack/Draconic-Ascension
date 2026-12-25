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
        return List.of(new DAGameTests.Test("bucket_card_needs_build_rights", DAGameTests.AIR_9x5x9, 100, BucketCardGameTests::buildRights));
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
}
