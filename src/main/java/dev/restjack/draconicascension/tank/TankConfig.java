package dev.restjack.draconicascension.tank;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The {@code [riftTank]} section of config/draconicascension-server.toml (#11): per tier the fluids a channel holds, mB
 * per fluid, card slots, the fastest side, the other-dimension cost and the energy buffer; the Push / Pull cost. SERVER
 * config, so screens and tooltips show the server's numbers. Raising a number grows channels; lowering one never
 * deletes fluid.
 */
public final class TankConfig {
    private TankConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    private static final ModConfigSpec.IntValue[] FLUIDS = new ModConfigSpec.IntValue[4], CARDS = new ModConfigSpec.IntValue[4],
            RATE = new ModConfigSpec.IntValue[4], CROSS = new ModConfigSpec.IntValue[4];
    private static final ModConfigSpec.LongValue[] MB = new ModConfigSpec.LongValue[4], BUFFER = new ModConfigSpec.LongValue[4];
    private static final ModConfigSpec.IntValue PER_BUCKET, INTERVAL;

    static {
        TankLogic.Tuning d = TankLogic.DEFAULT;
        B.comment("Rift Tanks: tanks with the same three colours, scope and tier share their fluids.", ConfigFiles.LIVE,
                "Raising a number grows every channel; lowering one never deletes fluid.").push("riftTank");
        for (int t = 0; t < 4; t++) {
            B.push(TankLogic.TIER_NAMES[t]);
            FLUIDS[t] = B.comment("Fluids a channel of this tier holds (one per slot).").defineInRange("fluids", d.fluids()[t], 1, 64);
            MB[t] = B.comment("mB each fluid slot holds.").defineInRange("mbPerFluid", d.mbPerFluid()[t], 1000L, TankLogic.MAX_MB_PER_FLUID);
            CARDS[t] = B.comment("Card slots in the tank.").defineInRange("cardSlots", d.cardSlots()[t], 0, 4);
            RATE[t] = B.comment("Most mB the Push / Pull card moves through one side each tick (pipes are not limited).").defineInRange("maxRate", d.maxRate()[t], 250, 1_000_000);
            CROSS[t] = B.comment("OP per mB a tank pays when it is in another dimension than its channel's first tank.",
                    "-1 = this tier's channels stay in one dimension.").defineInRange("otherDimensionCost", d.crossCost()[t], -1, 1_000_000);
            BUFFER[t] = B.comment("The tank's energy buffer in OP (for the Push / Pull card and the other-dimension cost).")
                    .defineInRange("energyBuffer", d.buffer()[t], 0L, Long.MAX_VALUE / 4);
            B.pop();
        }
        PER_BUCKET = B.comment("OP the Push / Pull card uses for each bucket it moves.").defineInRange("pushPullPerBucket", d.opPerBucket(), 0, 1_000_000);
        INTERVAL = B.comment("Ticks between Push / Pull rounds.").defineInRange("pushPullInterval", d.pushInterval(), 1, 200);
        B.pop();
    }

    private static volatile TankLogic.Tuning tuning = TankLogic.DEFAULT;

    public static TankLogic.Tuning tuning() {
        return tuning;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER && ConfigFiles.SERVER.isLoaded()) tuning = read();
    }

    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) tuning = TankLogic.DEFAULT;
    }

    private static TankLogic.Tuning read() {
        int[] f = new int[4], c = new int[4], r = new int[4], x = new int[4];
        long[] mb = new long[4], buf = new long[4];
        for (int t = 0; t < 4; t++) {
            f[t] = FLUIDS[t].get();
            mb[t] = MB[t].get();
            c[t] = CARDS[t].get();
            r[t] = RATE[t].get();
            x[t] = CROSS[t].get();
            buf[t] = BUFFER[t].get();
        }
        return new TankLogic.Tuning(f, mb, c, r, x, buf, PER_BUCKET.get(), INTERVAL.get());
    }
}
