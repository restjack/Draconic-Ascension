package dev.restjack.draconicascension.riftmagnet;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/** Rift Magnet rules with no Minecraft types, so the unit test can load them. Tier 0 Wyvern, 1 Draconic, 2 Chaotic. */
public final class MagnetLogic {
    private MagnetLogic() {}

    public static final int FILTER_OFF = 0, FILTER_ALLOW = 1, FILTER_DENY = 2;
    public static final int RS_IGNORE = 0, RS_HIGH = 1, RS_LOW = 2;
    public static final int FILTER_MAX = 32, ENTRY_MAX = 100;
    /** Liquid XP: 20 mB per XP point, the common rate (Ender IO, Mekanism, Create Enchantment Industry...). */
    public static final int MB_PER_XP = 20;

    public static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    /**
     * A filter entry as typed: "minecraft:cobblestone" (item), "@create" (every item of a mod) or "#c:ores" (item tag).
     * A bare "stone" means "minecraft:stone". Returns null for anything that can't be an entry.
     */
    public static String normalize(String raw) {
        if (raw == null) return null;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty() || s.length() > ENTRY_MAX) return null;
        char kind = s.charAt(0);
        String body = kind == '#' || kind == '@' ? s.substring(1) : s;
        if (body.isEmpty() || !body.matches("[a-z0-9_.\\-/:]+")) return null;
        if (kind == '@') return body.contains(":") ? null : s;
        int colon = body.indexOf(':');
        if (colon != body.lastIndexOf(':') || colon == 0 || colon == body.length() - 1) return null;
        if (colon < 0) body = "minecraft:" + body;
        return kind == '#' ? "#" + body : body;
    }

    /** Does one item match any entry? {@code hasTag} answers "is this item in tag x" (x without the '#'). */
    public static boolean matches(List<String> entries, String itemId, Predicate<String> hasTag) {
        String mod = itemId.substring(0, Math.max(0, itemId.indexOf(':')));
        for (String e : entries) {
            if (e.startsWith("#")) {
                if (hasTag.test(e.substring(1))) return true;
            } else if (e.startsWith("@")) {
                if (e.substring(1).equals(mod)) return true;
            } else if (e.equals(itemId)) return true;
        }
        return false;
    }

    public static boolean allowed(int mode, boolean matched) {
        return switch (mode) {
            case FILTER_ALLOW -> matched;
            case FILTER_DENY -> !matched;
            default -> true;
        };
    }

    public static boolean redstoneAllows(int mode, boolean signal) {
        return switch (mode) {
            case RS_HIGH -> signal;
            case RS_LOW -> !signal;
            default -> true;
        };
    }

    /** A player threw it less than {@code delay} ticks ago: leave it, so a player can drop items next to the magnet. */
    public static boolean thrownRecently(boolean thrownByPlayer, int age, int delay) {
        return thrownByPlayer && age < delay;
    }

    /** OP per tick while on: base x tier (1..3) x range blocks / 8 (at least 1), so a big area costs more to hold. */
    public static long upkeep(long base, int tier, int range) {
        return base * (tier + 1) * Math.max(1, range / 8);
    }

    /** How many of {@code wanted} things at {@code each} OP the buffer can pay for. */
    public static int affordable(long energy, long each, int wanted) {
        if (each <= 0) return wanted;
        return (int) Math.max(0, Math.min(wanted, energy / each));
    }

    /** XP points the player still needs to reach the next level (at least 1). */
    public static int toNextLevel(int needForLevel, float progress) {
        return Math.max(1, needForLevel - (int) (progress * needForLevel));
    }

    /** mB of liquid XP for points, clamped to int. */
    public static int mb(long points) {
        return (int) Math.min(Integer.MAX_VALUE, points * MB_PER_XP);
    }
}
