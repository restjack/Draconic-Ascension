package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The {@code [weave]} section of config/draconicascension-server.toml (#80): the Crystal Weave's tier numbers and the
 * clock guard. SERVER config, so tooltips and screens show the server's numbers; read once per load into
 * {@link #tuning()}. It had a file of its own ({@code draconicascension-weave.toml}) until #80 joined it to the server
 * file (#134); {@code ConfigMove} moves an old file's values in once, at the same paths.
 */
public final class WeaveConfig {
    private WeaveConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    private static final ModConfigSpec.IntValue[] COLOURS = new ModConfigSpec.IntValue[4],
            REMOTES = new ModConfigSpec.IntValue[4], LINKS = new ModConfigSpec.IntValue[4], RANGE = new ModConfigSpec.IntValue[4],
            REMOTE_RANGE = new ModConfigSpec.IntValue[4], ENERGY = new ModConfigSpec.IntValue[4];
    private static final ModConfigSpec.IntValue CLOCK, THREAD_SPEED, THREAD_CHECK, LOGIC_CAP;
    /** #192: default seconds between thread protection checks. */
    static final int DEFAULT_CHECK_SECONDS = 5;

    static {
        WeaveLogic.Tuning d = WeaveLogic.DEFAULT;
        B.comment("Crystal Weave: Weave Relays and Weave I/Os carry redstone channels between crystals.", ConfigFiles.LIVE,
                "The tier limits are checked when a link or thread is made or a colour is picked: what is already set up stays.").push("weave");
        for (int t = 0; t < 4; t++) {
            B.push(WeaveLogic.TIER_NAMES[t]);
            COLOURS[t] = B.comment("Channel colours this tier can use (in the fixed colour order: red, blue, green, yellow, ...).")
                    .defineInRange("colours", d.colours()[t], 1, 16);
            REMOTES[t] = B.comment("Weave Threads a Weave I/O or Tap may have (#189: each joins it to one face of a block further away; made with the Crystal Binder).",
                    "The key kept its old name from the Wireless Cards.").defineInRange("wirelessCards", d.remotes()[t], 0, 32);
            LINKS[t] = B.comment("Links to other Weave crystals.").defineInRange("links", d.links()[t], 1, 32);
            RANGE[t] = B.comment("Longest link to another Weave crystal, in blocks (the shorter range of the two ends counts).")
                    .defineInRange("range", d.range()[t], 4, 256);
            REMOTE_RANGE[t] = B.comment("Farthest block a Weave Thread reaches from its I/O or Tap, in blocks.").defineInRange("remoteRange", d.remoteRange()[t], 1, 64);
            ENERGY[t] = B.comment("Energy (OP; 1 OP = 1 FE) one energy end moves every 10 ticks at Max speed (#81).")
                    .defineInRange("energyPerMove", WeaveLogic.ENERGY_PER_MOVE[t], 1, WeaveLogic.ENERGY_MAX);
            B.pop();
        }
        CLOCK = B.comment("Clock guard: an Out side whose output would change more than this many times in one second is held until the next second (0 = off).")
                .defineInRange("clockLimit", d.clockLimit(), 0, 20);
        THREAD_SPEED = B.comment("Fastest speed a Weave Thread moves items and fluids at: 0 Max (as a side), 1 Half, 2 Quarter, 3 Slow.",
                        "Threads are slower than a Tap on the machine by default.")
                .defineInRange("threadSpeed", d.threadSpeed(), WeaveSides.MAX, WeaveSides.SLOW);
        THREAD_CHECK = B.comment("Seconds between checks that a Weave Thread's block is not protected (another team's claim or Ward Crystal, #192).",
                        "A protected thread stops until the next check finds it free. A Ward Crystal turning on or off is seen within a second.")
                .defineInRange("threadCheckSeconds", DEFAULT_CHECK_SECONDS, 1, 60);
        LOGIC_CAP = B.comment("Weave Logic Cards (#670) run on one network in one pass, in a fixed order; cards past this give nothing (feature switch weaveLogic).")
                .defineInRange("logicCardsPerPass", WeaveGates.DEFAULT_CAP, 1, WeaveGates.CAP_MAX);
        B.pop();
    }

    private static volatile WeaveLogic.Tuning tuning = WeaveLogic.DEFAULT;
    private static volatile int checkTicks = WeaveThreads.checkTicks(DEFAULT_CHECK_SECONDS);
    private static volatile int[] energy = WeaveLogic.ENERGY_PER_MOVE.clone();

    /** #81: energy per move at Max for a crystal of {@code tier} (a Creative crystal moves more). */
    public static int energyPerMove(int tier, boolean creative) {
        return WeaveLogic.energyPerMove(energy, tier, creative);
    }

    private static volatile int logicCap = WeaveGates.DEFAULT_CAP;

    /** #670: logic cards run per network per pass. */
    public static int logicCap() {
        return logicCap;
    }

    /** #192: ticks between thread protection checks. */
    public static int threadCheckTicks() {
        return checkTicks;
    }

    public static WeaveLogic.Tuning tuning() {
        return tuning;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER && ConfigFiles.SERVER.isLoaded()) {
            tuning = read();
            checkTicks = WeaveThreads.checkTicks(THREAD_CHECK.get());
            int[] en = new int[4];
            for (int t = 0; t < 4; t++) en[t] = ENERGY[t].get();
            energy = en;
            logicCap = LOGIC_CAP.get();
        }
    }

    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) {
            tuning = WeaveLogic.DEFAULT;
            checkTicks = WeaveThreads.checkTicks(DEFAULT_CHECK_SECONDS);
            energy = WeaveLogic.ENERGY_PER_MOVE.clone();
            logicCap = WeaveGates.DEFAULT_CAP;
        }
    }

    private static WeaveLogic.Tuning read() {
        int[][] v = new int[5][4];
        for (int t = 0; t < 4; t++) {
            v[0][t] = COLOURS[t].get();
            v[1][t] = REMOTES[t].get();
            v[2][t] = LINKS[t].get();
            v[3][t] = RANGE[t].get();
            v[4][t] = REMOTE_RANGE[t].get();
        }
        return new WeaveLogic.Tuning(v[0], v[1], v[2], v[3], v[4], CLOCK.get(), THREAD_SPEED.get());
    }
}
