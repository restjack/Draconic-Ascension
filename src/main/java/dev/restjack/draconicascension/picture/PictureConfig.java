package dev.restjack.draconicascension.picture;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-client.toml (job 08): each player's own settings for point pictures. Client only;
 * a server never reads it. Changes apply when the file is saved.
 */
public final class PictureConfig {
    private PictureConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.CLIENT;
    private static final ModConfigSpec.BooleanValue ENABLED, ON_PORTALS;
    private static final ModConfigSpec.IntValue WIDTH, MAX_PER_SERVER, MAX_DISK_MB, MAX_LOADED, STALE_DAYS;

    static {
        B.comment("Point pictures: pictures of where pedestal and tablet points lead, taken on this computer and kept here (never sent anywhere).", ConfigFiles.LIVE).push("pictures");
        ENABLED = B.comment("Take and show pictures at all.").define("enabled", true);
        ON_PORTALS = B.comment("Show the picture on open portals (else only in the screens and wheels).").define("onPortals", true);
        WIDTH = B.comment("Picture width in pixels for new pictures (height is 2/3 of it). Bigger looks sharper, uses more disk and video memory.")
                .defineInRange("width", 192, 96, 384);
        MAX_PER_SERVER = B.comment("At most this many pictures per server or world; the least recently seen are deleted first.",
                        "Checked when you join a world and after each new picture.")
                .defineInRange("maxPerServer", 400, 10, 5000);
        MAX_DISK_MB = B.comment("At most this many MB of pictures for all servers and worlds together (checked like maxPerServer).").defineInRange("maxDiskMB", 64, 8, 4096);
        MAX_LOADED = B.comment("At most this many pictures in video memory at once; the least recently drawn are unloaded.")
                .defineInRange("maxLoaded", 32, 4, 256);
        STALE_DAYS = B.comment("A picture older than this many days gets an \"old\" badge (0 = never).").defineInRange("staleDays", 14, 0, 365);
        B.pop();
    }

    public static boolean enabled() {
        return get(ENABLED, true);
    }

    public static boolean onPortals() {
        return get(ON_PORTALS, true);
    }

    public static int width() {
        return get(WIDTH, 192);
    }

    public static int maxPerServer() {
        return get(MAX_PER_SERVER, 400);
    }

    public static long maxDiskBytes() {
        return get(MAX_DISK_MB, 64) * 1024L * 1024L;
    }

    public static int maxLoaded() {
        return get(MAX_LOADED, 32);
    }

    public static int staleDays() {
        return get(STALE_DAYS, 14);
    }

    private static <T> T get(ModConfigSpec.ConfigValue<T> v, T def) {
        try {
            return ConfigFiles.CLIENT.isLoaded() ? v.get() : def;
        } catch (RuntimeException e) {
            return def;
        }
    }
}
