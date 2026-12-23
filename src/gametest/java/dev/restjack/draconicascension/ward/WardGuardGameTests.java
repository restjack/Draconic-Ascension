package dev.restjack.draconicascension.ward;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.List;
import java.util.UUID;

/**
 * #660: the Ward's griefing guard looks where the grief lands, not only where the mob stands: a mob just over the
 * chunk border is refused, one far off is not; a blaze's shot that lands in the ward is refused although the blaze
 * stands outside. #663: a Ward Crystal removed without a player leaves {@code /da ward list}.
 */
public final class WardGuardGameTests {
    private WardGuardGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("ward_grief_reach_and_shots", DAGameTests.AIR_32x4x32, 100, WardGuardGameTests::griefReach),
                new DAGameTests.Test("ward_removed_leaves_list", DAGameTests.AIR_32x4x32, 100, WardGuardGameTests::removedLeavesList));
    }

    /** rel (16, 1, 16) always lies in a chunk the 32 x 32 box holds whole. */
    private static WardCrystalTile placeWard(GameTestHelper h) {
        BlockPos rel = new BlockPos(16, 1, 16);
        h.setBlock(rel, WardCrystals.CREATIVE.get());
        WardCrystalTile t = h.getBlockEntity(rel, WardCrystalTile.class);
        CompoundTag owner = new CompoundTag();
        owner.putString("wc_owner", UUID.randomUUID().toString());
        owner.putString("wc_owner_name", "ward_guard_test");
        t.readExtraNBT(owner);
        return t;
    }

    static void griefReach(GameTestHelper h) {
        BlockPos zero = h.absolutePos(BlockPos.ZERO);
        WardCrystalTile ward = placeWard(h);
        BlockPos w = ward.getBlockPos();
        int minX = (w.getX() >> 4) << 4;
        // the side of the warded chunk with room in the box: one block past the border, and seven past it
        boolean west = minX - 7 >= zero.getX();
        BlockPos near = new BlockPos(west ? minX - 1 : minX + 16, w.getY(), w.getZ());
        BlockPos far = new BlockPos(west ? minX - 7 : minX + 22, w.getY(), w.getZ());
        BlockPos inside = new BlockPos(west ? minX + 1 : minX + 14, w.getY(), w.getZ());
        h.setBlock(inside.subtract(zero).below(), Blocks.STONE);
        boolean rule = h.getLevel().getGameRules().get(GameRules.MOB_GRIEFING);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(ward.active() && WardLogic.has(ward.opts(), WardLogic.GRIEF_PICK), "the ward is on with the guard"))
                .thenExecute(() -> {
                    Sheep nearMob = h.spawnWithNoFreeWill(EntityType.SHEEP, near.subtract(zero));
                    Sheep farMob = h.spawnWithNoFreeWill(EntityType.SHEEP, far.subtract(zero));
                    h.assertTrue((nearMob.blockPosition().getX() >> 4) != (w.getX() >> 4), "the near sheep stands outside the warded chunk");
                    h.assertFalse(EventHooks.canEntityGrief(h.getLevel(), nearMob), "a mob one block over the border may not grief the ward");
                    if (rule) h.assertTrue(EventHooks.canEntityGrief(h.getLevel(), farMob), "a mob seven blocks off may");

                    Blaze blaze = h.spawnWithNoFreeWill(EntityType.BLAZE, far.subtract(zero));
                    SmallFireball shot = new SmallFireball(h.getLevel(), blaze, new Vec3(west ? 1 : -1, 0, 0));
                    BlockPos hit = inside.below();
                    EventHooks.onProjectileImpact(shot, new BlockHitResult(Vec3.atCenterOf(hit).add(0, 0.5, 0), Direction.UP, hit, false));
                    h.assertFalse(EventHooks.canEntityGrief(h.getLevel(), blaze), "a blaze's shot that lands in the ward sets no fire");
                    BlockPos miss = far.below();
                    EventHooks.onProjectileImpact(shot, new BlockHitResult(Vec3.atCenterOf(miss).add(0, 0.5, 0), Direction.UP, miss, false));
                    if (rule) h.assertTrue(EventHooks.canEntityGrief(h.getLevel(), blaze), "a shot that lands outside is left alone");
                    nearMob.discard();
                    farMob.discard();
                    blaze.discard();
                })
                .thenSucceed();
    }

    static void removedLeavesList(GameTestHelper h) {
        WardCrystalTile ward = placeWard(h);
        BlockPos abs = ward.getBlockPos();
        String dim = h.getLevel().dimension().identifier().toString();
        var server = h.getLevel().getServer();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WardRegistry.get(server).all().stream().anyMatch(k -> k.pos().equals(abs) && k.dim().equals(dim)),
                        "the crystal is in the list"))
                .thenExecute(() -> h.setBlock(abs.subtract(h.absolutePos(BlockPos.ZERO)), Blocks.AIR)) // no player: as /setblock or a quarry
                .thenExecute(() -> h.assertTrue(WardRegistry.get(server).all().stream().noneMatch(k -> k.pos().equals(abs) && k.dim().equals(dim)),
                        "a crystal removed without a player leaves the list"))
                .thenSucceed();
    }
}
