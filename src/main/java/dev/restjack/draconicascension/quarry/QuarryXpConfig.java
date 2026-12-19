package dev.restjack.draconicascension.quarry;

import net.neoforged.neoforge.common.ModConfigSpec;

/** #581: the server config's {@code [crystalQuarry.xpCollector]} section for {@link QuarryXp}. */
final class QuarryXpConfig {
    private QuarryXpConfig() {}

    private static ModConfigSpec.BooleanValue enabled;
    private static final ModConfigSpec.IntValue[] SIZE = new ModConfigSpec.IntValue[QuarryMath.TIERS];

    /** Inside {@code [crystalQuarry]}. */
    static void define(ModConfigSpec.Builder b) {
        b.comment("XP Collector module (#581): the XP of mined blocks (ores without Silk Touch) goes into the controller's XP tank",
                "(or the Rift Output's Rift Tank). Without the module no XP is kept.").push("xpCollector");
        enabled = b.comment("Keep XP with the XP Collector module (on by default, #599; a config file that already has a value keeps it).",
                "Off: the module does nothing and uses no power.").define("enabled", true);
        String tank = "XP tank size in points (20 mB of liquid XP a point).";
        SIZE[QuarryMath.DRAKE] = b.comment(tank).defineInRange("tankDrake", QuarryXp.TANK[QuarryMath.DRAKE], 0, 100_000_000);
        SIZE[QuarryMath.WYVERN] = b.comment(tank).defineInRange("tankWyvern", QuarryXp.TANK[QuarryMath.WYVERN], 0, 100_000_000);
        SIZE[QuarryMath.DRACONIC] = b.comment(tank).defineInRange("tankDraconic", QuarryXp.TANK[QuarryMath.DRACONIC], 0, 100_000_000);
        SIZE[QuarryMath.CHAOTIC] = b.comment(tank).defineInRange("tankChaotic", QuarryXp.TANK[QuarryMath.CHAOTIC], 0, 100_000_000);
        SIZE[QuarryMath.CREATIVE] = b.comment(tank).defineInRange("tankCreative", QuarryXp.TANK[QuarryMath.CREATIVE], 0, 100_000_000);
        b.pop();
    }

    /** #599: the switch's default in the spec (GameTests; a written config file keeps its own value). */
    static boolean enabledDefault() {
        return enabled == null || enabled.getDefault();
    }

    static void read() {
        int[] s = new int[QuarryMath.TIERS];
        for (int t = 0; t < s.length; t++) s[t] = SIZE[t] == null ? QuarryXp.TANK[t] : SIZE[t].get();
        QuarryXp.set(enabled != null && enabled.get(), s);
    }
}
