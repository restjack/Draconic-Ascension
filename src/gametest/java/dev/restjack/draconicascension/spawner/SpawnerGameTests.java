package dev.restjack.draconicascension.spawner;

import com.brandon3055.draconicevolution.blocks.tileentity.TileStabilizedSpawner;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Soul Spawner tiers (#16): reading Draconic Evolution's spawner without changing it. */
public final class SpawnerGameTests {
    private SpawnerGameTests() {}

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> list = new ArrayList<>();
        list.add(new DAGameTests.Test("soul_spawner_reads_de_spawner", DAGameTests.AIR_5x4x5, 40, SpawnerGameTests::readsDeSpawner));
        return list;
    }

    /** A Mob Soul of this mob type (DE's own item). */
    static ItemStack soul(EntityType<?> type) {
        ItemStack soul = new ItemStack(DEContent.MOB_SOUL.get());
        DEContent.MOB_SOUL.get().setEntity(BuiltInRegistries.ENTITY_TYPE.getKey(type), soul);
        return soul;
    }

    /** Places DE's spawner with a core tier (ordinal) and a soul. */
    static TileStabilizedSpawner deSpawner(GameTestHelper h, BlockPos pos, int tier, ItemStack soul) {
        h.setBlock(pos, DEContent.STABILIZED_SPAWNER.get());
        TileStabilizedSpawner t = h.getBlockEntity(pos, TileStabilizedSpawner.class);
        t.spawnerTier.set(TileStabilizedSpawner.SpawnerTier.values()[tier]);
        t.mobSoul.set(soul.copy());
        return t;
    }

    /** DeSpawnerRead gives the tier, a copy of the soul, the redstone flag and the delay; DE's tile is unchanged. */
    static void readsDeSpawner(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        TileStabilizedSpawner t = deSpawner(h, pos, 2, soul(EntityType.ZOMBIE));
        t.isPowered.set(true);
        t.spawnDelay.set((short) 123);
        h.assertTrue(DeSpawnerRead.isDeSpawner(h.getBlockState(pos).getBlock()), "DE's spawner not recognised");
        DeSpawnerRead r = DeSpawnerRead.of(t);
        h.assertTrue(r != null, "no read");
        h.assertValueEqual(r.tier(), 2, "tier");
        h.assertTrue(r.hasSoul() && r.soul().is(DEContent.MOB_SOUL.get()), "soul");
        h.assertValueEqual(DEContent.MOB_SOUL.get().getEntity(r.soul()), BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.ZOMBIE), "soul mob");
        h.assertTrue(r.powered(), "redstone flag");
        h.assertValueEqual(r.delay(), 123, "delay");
        // the read is a copy: changing it leaves DE's tile alone
        r.soul().setCount(0);
        h.assertTrue(!t.mobSoul.get().isEmpty(), "the read emptied DE's soul");
        h.assertValueEqual(t.spawnerTier.get(), TileStabilizedSpawner.SpawnerTier.DRACONIC, "DE's tier changed");
        h.assertTrue(t.isPowered.get(), "DE's redstone flag changed");
        h.assertTrue(DeSpawnerRead.of(null) == null, "a read of nothing");
        h.assertFalse(DeSpawnerRead.isDeSpawner(net.minecraft.world.level.block.Blocks.SPAWNER), "vanilla's spawner is not DE's");
        h.succeed();
    }
}
