package dev.restjack.draconicascension.chaoscrop;

import com.brandon3055.brandonscore.api.power.OPStorage;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** #266: the Chaos Crux and Chaos Planter Feeder light near the power threshold. */
public final class ChaosLightGameTests {
    private ChaosLightGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("chaos_light_holds_near_threshold", DAGameTests.AIR_5x4x5, 300, ChaosLightGameTests::holds));
    }

    /**
     * The buffer goes from enough for one tick to empty and back at every power check (every 10 ticks) for 100 ticks:
     * the light turns on once and stays on (before #266 it flipped at every check). Then the buffer stays empty: the
     * light stays on {@link CropLogic#LIGHT_HOLD} ticks after the last check with power, then goes off. Two writes in all.
     */
    static void holds(GameTestHelper h) {
        BlockPos crux = new BlockPos(1, 1, 2), feeder = new BlockPos(3, 1, 2);
        h.setBlock(crux, ChaosCrop.CRUX.get());
        h.setBlock(feeder, ChaosCrop.FEEDER.get());
        OPStorage[] stores = {h.getBlockEntity(crux, ChaosCruxTile.class).opStorage, h.getBlockEntity(feeder, ChaosFeederTile.class).opStorage};
        BlockPos[] at = {crux, feeder};
        String[] names = {"crux", "feeder"};
        long op = CropConfig.tuning().opPerTick();
        BlockState[] last = {h.getBlockState(crux), h.getBlockState(feeder)};
        int[] writes = new int[2], ticks = {0};
        long[] lastPoweredCheck = {Long.MIN_VALUE};
        boolean[] done = {false};
        h.onEachTick(() -> {
            if (done[0]) return;
            int t = ticks[0]++;
            for (int i = 0; i < 2; i++) {
                BlockState s = h.getBlockState(at[i]);
                if (s != last[i]) writes[i]++;
                last[i] = s;
            }
            long g = h.getLevel().getGameTime();
            if (g % 10 != 5) return; // the tiles check at g % 10 == 0: change the buffer half way between checks
            boolean flapping = t < 100;
            if (lastPoweredCheck[0] != Long.MIN_VALUE) { // the light now shows the check 5 ticks ago
                long sinceLastPower = (g - 5) - lastPoweredCheck[0];
                for (int i = 0; i < 2; i++) {
                    boolean on = h.getBlockState(at[i]).getValue(ChaosCruxBlock.POWERED);
                    h.assertTrue(on == sinceLastPower < CropLogic.LIGHT_HOLD, names[i] + " light " + sinceLastPower + " ticks after power (t " + t + "): " + on);
                }
                if (!flapping && sinceLastPower >= CropLogic.LIGHT_HOLD + 20) {
                    for (int i = 0; i < 2; i++) h.assertValueEqual(writes[i], 2, names[i] + " block state writes (on once, off once)");
                    done[0] = true;
                    h.succeed();
                    return;
                }
            }
            long check = g + 5;
            boolean power = flapping && (check / 10) % 2 == 0;
            for (OPStorage st : stores) ChaosCrop.setOp(st, power ? op : 0);
            if (power) lastPoweredCheck[0] = check;
        });
    }
}
