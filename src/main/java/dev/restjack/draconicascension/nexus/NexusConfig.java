package dev.restjack.draconicascension.nexus;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * {@code [riftNexus]} in config/draconicascension-server.toml (#12): the Chaotic Rift Nexus's upkeep, buffer and resume
 * rule. Synced to players, so the screen and tooltip show the server's numbers. Outside a world: the defaults.
 */
public final class NexusConfig {
    private NexusConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    private static final ModConfigSpec.LongValue UPKEEP, BUFFER;
    private static final ModConfigSpec.IntValue RESUME;

    static {
        NexusLogic.Tuning d = NexusLogic.Tuning.DEFAULT;
        B.comment("Chaotic Rift Nexus: while linked, its owner's (and the owner's team's) Rift power, Vaults and Tanks reach across dimensions.",
                "The recipe and the link are behind the riftNexus feature switch.", ConfigFiles.LIVE).push("riftNexus");
        UPKEEP = B.comment("OP per tick while linked (taken once a second).").defineInRange("upkeepOpPerTick", d.upkeep(), 0L, 1_000_000_000_000L);
        BUFFER = B.comment("Energy buffer, OP.").defineInRange("bufferOP", d.buffer(), 1L, Long.MAX_VALUE / 4);
        RESUME = B.comment("A paused Nexus starts again once its buffer holds this many seconds of upkeep.").defineInRange("resumeSeconds", d.resumeSeconds(), 1, 3_600);
        B.pop();
    }

    private static volatile NexusLogic.Tuning tuning = NexusLogic.Tuning.DEFAULT;

    public static NexusLogic.Tuning tuning() {
        return tuning;
    }

    static void onUnload(ModConfigEvent.Unloading e) {
        if (e.getConfig().getSpec() == ConfigFiles.SERVER) tuning = NexusLogic.Tuning.DEFAULT;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() != ConfigFiles.SERVER || !ConfigFiles.SERVER.isLoaded()) return;
        tuning = new NexusLogic.Tuning(UPKEEP.get(), BUFFER.get(), RESUME.get());
        DraconicAscension.LOG.info("Rift Nexus config: upkeep {} OP/t, buffer {} OP, resume at {} s", tuning.upkeep(), tuning.buffer(), tuning.resumeSeconds());
    }
}
