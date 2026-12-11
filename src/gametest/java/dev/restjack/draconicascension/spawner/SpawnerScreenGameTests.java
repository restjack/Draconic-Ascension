package dev.restjack.draconicascension.spawner;

import com.brandon3055.brandonscore.blocks.BlockBCore;
import com.brandon3055.brandonscore.lib.IRSSwitchable;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;

import java.util.List;

import static dev.restjack.draconicascension.spawner.SpawnerGameTests.*;

/**
 * #227: the Soul Spawner's screen part: the redstone setting saved and loaded (old saves with and without a mode, the
 * item), the waiting reasons the status box shows, the screen's timer, and the {@code active} light hold.
 */
public final class SpawnerScreenGameTests {
    private SpawnerScreenGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("soul_spawner_redstone_saved_and_old_saves", DAGameTests.AIR_5x4x5, 40, SpawnerScreenGameTests::saves),
                new DAGameTests.Test("soul_spawner_redstone_on_item", DAGameTests.AIR_5x4x5, 40, SpawnerScreenGameTests::onItem),
                new DAGameTests.Test("soul_spawner_waiting_reasons", DAGameTests.AIR_9x5x9, 200, SpawnerScreenGameTests::reasons),
                new DAGameTests.Test("soul_spawner_active_holds_on_clock", DAGameTests.AIR_9x5x9, 300, SpawnerScreenGameTests::activeHolds));
    }

    private static ValueInput in(GameTestHelper h, CompoundTag tag) {
        return TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), tag);
    }

    /**
     * A saved Without signal (every spawner before #227) loads as Without signal; a save with no mode (the setting
     * missing) loads as Always on and runs with a signal; a saved With signal comes back.
     */
    static void saves(GameTestHelper h) {
        var regs = h.getLevel().registryAccess();
        BlockPos a = new BlockPos(0, 1, 0), b = new BlockPos(2, 1, 0), c = new BlockPos(2, 1, 2), d = new BlockPos(4, 1, 4);
        h.setBlock(a, block(0));
        SoulSpawnerTile old = tile(h, a);
        old.setSoul(soul(EntityType.PIG));
        old.setRSMode(IRSSwitchable.RSMode.ACTIVE_LOW); // what a spawner placed before #227 holds
        CompoundTag saved = old.saveCustomOnly(regs);
        CompoundTag data = saved.getCompound(BlockBCore.BC_MANAGED_DATA_FLAG).orElse(null);
        h.assertTrue(data != null && data.contains("rs_mode"), "the save holds the redstone mode: " + saved);

        h.setBlock(b, block(0));
        SoulSpawnerTile kept = tile(h, b);
        kept.loadCustomOnly(in(h, saved));
        h.assertValueEqual(kept.redstoneCode(), 2, "an old save's Without signal");

        CompoundTag none = saved.copy();
        none.getCompound(BlockBCore.BC_MANAGED_DATA_FLAG).ifPresent(m -> m.remove("rs_mode"));
        h.setBlock(c, block(0));
        SoulSpawnerTile plain = tile(h, c);
        plain.loadCustomOnly(in(h, none));
        h.assertValueEqual(plain.redstoneCode(), 0, "a save with no mode");
        h.assertValueEqual(plain.mobId(), old.mobId(), "the soul still loads");

        old.setRedstone(1);
        h.setBlock(d, block(0));
        SoulSpawnerTile with = tile(h, d);
        with.loadCustomOnly(in(h, old.saveCustomOnly(regs)));
        h.assertValueEqual(with.redstoneCode(), 1, "With signal saved and loaded");

        h.setBlock(c.north(), Blocks.REDSTONE_BLOCK);
        h.runAfterDelay(5, () -> {
            h.assertValueEqual(plain.gate(), SpawnerLogic.ST_RUNNING, "no saved mode: runs with a signal (Always on)");
            h.succeed();
        });
    }

    /** Broken in Without signal (the old default), the item keeps it; a fresh Always on spawner's item has no data. */
    static void onItem(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1), again = new BlockPos(3, 1, 3);
        h.setBlock(pos, block(0));
        tile(h, pos).setRSMode(IRSSwitchable.RSMode.ACTIVE_LOW);
        ItemStack item = Block.getDrops(h.getBlockState(pos), h.getLevel(), h.absolutePos(pos), tile(h, pos)).getFirst();
        h.assertTrue(item.get(SoulSpawners.SPAWNER_DATA.get()) != null, "Without signal is not the default: the item keeps it");
        h.setBlock(again, block(0));
        SoulSpawnerTile placed = tile(h, again);
        placed.applyComponentsFromItemStack(item);
        h.assertValueEqual(placed.redstoneCode(), 2, "Without signal from the item");
        h.setBlock(pos, Blocks.AIR);
        h.setBlock(pos, block(0));
        ItemStack fresh = Block.getDrops(h.getBlockState(pos), h.getLevel(), h.absolutePos(pos), tile(h, pos)).getFirst();
        h.assertTrue(fresh.get(SoulSpawners.SPAWNER_DATA.get()) == null, "a fresh spawner's item has data");
        h.succeed();
    }

    /**
     * The reasons the status box shows: no soul, redstone off, no power, a blocked mob ({@code blockedMobs}), too bright
     * (spawn rules on, a zombie over glowstone); running with a timer that only changes on a new delay. Cap reached and
     * no free spot: {@code soul_spawner_local_cap} and {@code soul_spawner_position_check_refuses}.
     */
    static void reasons(GameTestHelper h) {
        BlockPos pos = new BlockPos(4, 1, 4);
        SoulSpawnerTile t = spawner(h, pos, 0, EntityType.RABBIT, 0);
        var level = h.getLevel();
        t.setSoul(ItemStack.EMPTY);
        h.assertValueEqual(t.gate(), SpawnerLogic.ST_NO_SOUL, "no soul");
        t.setSoul(soul(EntityType.RABBIT));
        h.assertValueEqual(t.trySpawn(level).status(), SpawnerLogic.ST_NO_POWER, "no power");
        t.setRedstone(1); // With signal, and no signal
        h.assertValueEqual(t.gate(), SpawnerLogic.ST_OFF, "redstone off");
        t.tick();
        h.assertValueEqual((int) t.status.get(), SpawnerLogic.ST_OFF, "the synced status says redstone off");
        t.setRedstone(0);

        Object[] cfg = SpawnerConfig.swapForTest(SpawnerConfig.tuning(), List.of("minecraft:rabbit"));
        try {
            h.assertValueEqual(t.gate(), SpawnerLogic.ST_BLOCKED, "a blocked mob");
        } finally {
            SpawnerConfig.restoreForTest(cfg);
        }

        // too bright: spawn rules on, a zombie soul over a glowstone floor
        // (#353: the caps out of reach, as mobs in the tests next to this one count for them)
        SpawnerLogic.Tuning u = SpawnerConfig.tuning();
        int[] noCap = {OUT_OF_REACH, OUT_OF_REACH, OUT_OF_REACH};
        SpawnerLogic.Tuning rules = new SpawnerLogic.Tuning(u.minDelay(), u.maxDelay(), u.perSpawn(), noCap, u.opPerHealth(), u.buffer(),
                u.input(), new boolean[]{false, false, false}, OUT_OF_REACH, u.maxSpawnsPerTick(), u.obeyMobCap(), u.keepSeconds());
        onLitGlowstone(h, () -> { // #353: once the glowstone's light is there
            t.setSoul(soul(EntityType.ZOMBIE));
            t.opStorage.modifyEnergyStored(1_000_000);
            Object[] old = SpawnerConfig.swapForTest(rules, SpawnerConfig.blockedMobs());
            try {
                SoulSpawnerTile.SpawnResult r = t.trySpawn(level);
                h.assertValueEqual(r.made(), 0, "zombies made in the light");
                h.assertValueEqual(r.status(), SpawnerLogic.ST_LIGHT, "too bright");
            } finally {
                SpawnerConfig.restoreForTest(old);
            }

            // running: the timer is the game time of the next try, the same on every tick of the countdown
            t.setSoul(soul(EntityType.RABBIT));
            t.tick();
            h.assertValueEqual((int) t.status.get(), SpawnerLogic.ST_RUNNING, "running");
            long at = t.nextAt.get();
            h.assertTrue(at >= level.getGameTime(), "the next try is ahead: " + at);
            h.runAfterDelay(3, () -> {
                h.assertValueEqual(t.nextAt.get(), at, "the timer's value 3 ticks later");
                h.assertTrue(at - level.getGameTime() >= 0, "the countdown");
                h.killAllEntitiesOfClass(Rabbit.class);
                h.succeed();
            });
        });
    }

    /**
     * #227 (the #264 / #266 leftover): a redstone clock flips a Without signal spawner on and off every 5 ticks for 100
     * ticks. The light turns on once and stays on; once the signal stays, it goes off {@link SpawnerLogic#ACTIVE_HOLD}
     * ticks later. Two block state writes in all (before, one at every flip).
     */
    static void activeHolds(GameTestHelper h) {
        BlockPos pos = new BlockPos(4, 1, 4), lever = new BlockPos(5, 1, 4);
        SoulSpawnerTile t = spawner(h, pos, 0, EntityType.RABBIT, 2_000_000);
        t.setRedstone(2);
        int[] ticks = {0};
        long[] offSince = {-1};
        boolean[] done = {false};
        h.onEachTick(() -> {
            if (done[0]) return;
            int n = ticks[0]++;
            if (n < 100) {
                if (n % 5 == 0) h.setBlock(lever, (n / 5) % 2 == 0 ? Blocks.AIR : Blocks.REDSTONE_BLOCK);
                if (n > 2) h.assertTrue(h.getBlockState(pos).getValue(SoulSpawnerBlock.ACTIVE), "light went out on the clock at tick " + n);
                return;
            }
            if (n == 100) h.setBlock(lever, Blocks.REDSTONE_BLOCK);
            boolean lit = h.getBlockState(pos).getValue(SoulSpawnerBlock.ACTIVE);
            if (!lit && offSince[0] < 0) offSince[0] = n;
            if (n == 100 + SpawnerLogic.ACTIVE_HOLD + 20) {
                // the signal stays on from tick 95 (the clock's last flip): out about ACTIVE_HOLD ticks later
                h.assertTrue(offSince[0] >= 95 + SpawnerLogic.ACTIVE_HOLD - 3, "went out too soon: tick " + offSince[0]);
                h.assertTrue(!lit, "still lit with the signal on for good");
                h.assertValueEqual(t.activeWrites, 2, "block state writes (on once, off once)");
                h.killAllEntitiesOfClass(Rabbit.class);
                done[0] = true;
                h.succeed();
            }
        });
    }
}
