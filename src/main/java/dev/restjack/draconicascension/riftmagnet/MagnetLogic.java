package dev.restjack.draconicascension.riftmagnet;

import dev.restjack.draconicascension.ui.StatusState;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/** Rift Magnet rules with no Minecraft types, so the unit test can load them. */
public final class MagnetLogic {

    /**
     * Tiers on the DA scale (#121), the same numbers as the Rift tiers and the Compact Energy Core (#116). Never saved: a
     * magnet's tier is its block id ({@code <tier>_rift_magnet}), so Drake came in below Wyvern without moving saved data
     * (MIGRATIONS.md, "New lower tier", way 2). Before #121 the code counted 0 Wyvern, 1 Draconic, 2 Chaotic, and passed
     * that number to the Rift as if it were a Rift tier (one tier low, #145).
     */
    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;
    /** Tier names as they start the block ids, by tier. */
    public static final List<String> TIER_NAMES = List.of("drake", "wyvern", "draconic", "chaotic");

    /** The tier of a magnet block id path ({@code wyvern_rift_magnet}), or -1 when it is not a magnet id. */
    public static int tierOfId(String path) {
        for (int t = 0; t < TIER_NAMES.size(); t++) if (path.equals(TIER_NAMES.get(t) + "_rift_magnet")) return t;
        return -1;
    }

    /** A magnet below Chaotic can be fusion-upgraded to the next tier. */
    public static boolean canUpgrade(int tier) {
        return tier < CHAOTIC;
    }

    /** The tier the magnet draws from a Rift channel as ({@code RiftApi.Access}): its own, the scales are the same (#121). */
    public static int riftTier(int tier) {
        return clamp(tier, DRAKE, CHAOTIC);
    }

    /**
     * The status box state (#101) of a magnet's state code ({@code MagnetTile.state()}): pulling = working, buffer full
     * or a channel with nothing to give = waiting, switched off / redstone / no power source = stopped.
     */
    public static StatusState statusState(String state) {
        return switch (state) {
            case "running" -> StatusState.WORKING;
            case "full", "no_channel_power" -> StatusState.WAITING;
            default -> StatusState.STOPPED;
        };
    }

    /** Lang key start of the screen's and Jade's status words. */
    public static final String SUM = "screen.draconicascension.rift_magnet.sum.";

    /**
     * #487: the status words' lang key for a state code (not "running": that line has numbers) and the saved redstone
     * int: a redstone stop says what the Control panel says ("Off (Always off)", "Waiting for redstone (needs a signal)").
     */
    public static String summaryKey(String state, int rs) {
        return "redstone".equals(state) ? dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.stopKey(rs) : SUM + state;
    }

    /** #487: {@link #statusState(String)}, with a redstone stop coloured as the Control panel colours it. */
    public static StatusState statusState(String state, int rs) {
        return "redstone".equals(state) ? dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.stopState(rs) : statusState(state);
    }

    private MagnetLogic() {}

    public static final int FILTER_OFF = 0, FILTER_ALLOW = 1, FILTER_DENY = 2;
    /** Saved redstone ints (#98: {@code RedstoneControl.STANDARD}; Always off is the new 3). */
    public static final int RS_IGNORE = 0, RS_HIGH = 1, RS_LOW = 2, RS_ALWAYS_OFF = 3;
    public static final int FILTER_MAX = 32, ENTRY_MAX = 100;

    /**
     * M2: may the magnet not pull from this chunk? {@code respect} is the server config. An owned magnet skips another
     * team's claim and a foreign active ward; an unowned one skips any claimed or warded chunk.
     */
    public static boolean forbidden(boolean respect, boolean hasOwner, boolean claimed, boolean ownClaim, boolean anyWard, boolean foreignWard) {
        if (!respect) return false;
        if (!hasOwner) return claimed || anyWard;
        return claimed && !ownClaim || foreignWard;
    }

    public static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    /** The shared filter syntax (#120): item ids, {@code @mod}, {@code #tag}, at most {@link #FILTER_MAX} entries. */
    public static final dev.restjack.draconicascension.ui.FilterList.Syntax SYNTAX =
            dev.restjack.draconicascension.ui.FilterList.ITEMS.withMax(FILTER_MAX);

    /**
     * A newly typed filter entry, in the shared syntax (#120): "minecraft:cobblestone", "@create", "#c:ores"; a bare
     * "stone" means "minecraft:stone" and "#ores" means "#c:ores". Null for anything that can't be an entry.
     */
    public static String entry(String raw) {
        return dev.restjack.draconicascension.ui.FilterList.parse(raw, SYNTAX).entry();
    }

    /**
     * Reads a <b>saved</b> entry (kept as it was before #120 so no old entry is lost on load): "minecraft:cobblestone"
     * (item), "@create" (every item of a mod) or "#c:ores" (item tag). A bare "stone" means "minecraft:stone", a bare
     * "#logs" "#minecraft:logs". Returns null for anything that can't be an entry. New typed entries use {@link #entry}.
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
        return dev.restjack.draconicascension.ui.FilterList.matches(entries, itemId, hasTag);
    }

    /** The saved ints 0 off, 1 allow, 2 deny are {@link dev.restjack.draconicascension.ui.FilterList.Mode#of}'s. */
    public static boolean allowed(int mode, boolean matched) {
        return dev.restjack.draconicascension.ui.FilterList.allows(dev.restjack.draconicascension.ui.FilterList.Mode.of(mode), matched);
    }

    public static boolean redstoneAllows(int mode, boolean signal) {
        return dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.runs(mode, signal);
    }

    /** A player threw it less than {@code delay} ticks ago: leave it, so a player can drop items next to the magnet. */
    public static boolean thrownRecently(boolean thrownByPlayer, int age, int delay) {
        return thrownByPlayer && age < delay;
    }

    /**
     * OP per tick while on for the full cube of {@code reach}: base x tier factor x reach / 8 (at least 1). The factor is
     * Wyvern 1, Draconic 2, Chaotic 3 (as before #121) and Drake 1/2, so a Drake magnet pays half the base.
     */
    public static long upkeep(long base, int tier, int reach) {
        long halves = tier <= DRAKE ? 1 : 2L * tier; // the factor in halves
        return (base * halves * Math.max(1, reach / 8) + 1) / 2; // rounded up, so a Drake magnet never runs free unless base is 0
    }

    // ------------------------------------------------------------------ area box (radius + offset per axis, like the Field Crystal)

    /**
     * Clamp a box in place: radius 0..reach on each axis, then the offset so no edge is more than {@code reach} blocks
     * from the magnet. Box per axis = offset - radius .. offset + radius. The shared box rule (#109,
     * {@link dev.restjack.draconicascension.ui.BoxPicker}, reach limits).
     */
    public static void clampBox(int[] radius, int[] offset, int reach) {
        dev.restjack.draconicascension.ui.BoxPicker.clamp(radius, offset, dev.restjack.draconicascension.ui.BoxPicker.Limits.reach(reach));
    }

    /** The box an old save's single range stood for: a cube of that radius around the magnet (offset 0). */
    public static int[] radiusFromRange(int range, int reach) {
        int r = clamp(range, 0, reach);
        return new int[]{r, r, r};
    }

    /** "17x5x9": blocks along X, Y, Z. */
    public static String size(int[] radius) {
        return dev.restjack.draconicascension.ui.BoxPicker.size(radius);
    }

    /** Blocks in the box: (2rx+1)(2ry+1)(2rz+1). */
    public static long volume(int[] radius) {
        return dev.restjack.draconicascension.ui.BoxPicker.volume(radius);
    }

    /**
     * Upkeep for a box: the full-cube upkeep scaled by the box's share of the full cube's volume, rounded up, so the
     * full box costs what the old full range did and a smaller box is cheaper (never below 1 OP/t unless base is 0).
     */
    public static long upkeep(long base, int tier, int reach, int[] radius) {
        long full = upkeep(base, tier, reach);
        if (full <= 0) return 0;
        long cube = 2L * reach + 1, fullVolume = cube * cube * cube;
        return Math.max(1, (long) Math.ceil(full * (double) volume(radius) / fullVolume));
    }

    /** How many of {@code wanted} things at {@code each} OP the buffer can pay for. */
    public static int affordable(long energy, long each, int wanted) {
        if (each <= 0) return wanted;
        return (int) Math.max(0, Math.min(wanted, energy / each));
    }
}
