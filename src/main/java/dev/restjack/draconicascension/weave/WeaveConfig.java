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
            REMOTE_RANGE = new ModConfigSpec.IntValue[4];
    private static final ModConfigSpec.IntValue CLOCK;

    static {
        WeaveLogic.Tuning d = WeaveLogic.DEFAULT;
        B.comment("Crystal Weave: Weave Relays and Weave I/Os carry redstone channels between crystals.", ConfigFiles.LIVE,
                "The tier limits are checked when a link is made, a card is put in or a colour is picked: what is already set up stays.").push("weave");
        for (int t = 0; t < 4; t++) {
            B.push(WeaveLogic.TIER_NAMES[t]);
            COLOURS[t] = B.comment("Channel colours this tier can use (in the fixed colour order: red, blue, green, yellow, ...).")
                    .defineInRange("colours", d.colours()[t], 1, 16);
            REMOTES[t] = B.comment("Wireless Weave Cards a Weave I/O holds (each reads one block further away).").defineInRange("wirelessCards", d.remotes()[t], 0, 32);
            LINKS[t] = B.comment("Links to other Weave crystals.").defineInRange("links", d.links()[t], 1, 32);
            RANGE[t] = B.comment("Longest link to another Weave crystal, in blocks (the shorter range of the two ends counts).")
                    .defineInRange("range", d.range()[t], 4, 256);
            REMOTE_RANGE[t] = B.comment("Farthest block a wireless card in the I/O can read, in blocks.").defineInRange("remoteRange", d.remoteRange()[t], 1, 64);
            B.pop();
        }
        CLOCK = B.comment("Clock guard: an Out card whose output would change more than this many times in one second is held until the next second (0 = off).")
                .defineInRange("clockLimit", d.clockLimit(), 0, 20);
        B.pop();
    }

    private static volatile WeaveLogic.Tuning tuning = WeaveLogic.DEFAULT;

    public static WeaveLogic.Tuning tuning() {
        return tuning;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER && ConfigFiles.SERVER.isLoaded()) tuning = read();
    }

    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) tuning = WeaveLogic.DEFAULT;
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
        return new WeaveLogic.Tuning(v[0], v[1], v[2], v[3], v[4], CLOCK.get());
    }
}
