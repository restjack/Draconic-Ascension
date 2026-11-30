package dev.restjack.draconicascension.sensor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Draconic Sensor rules (job 09), free of Minecraft classes so they can be unit tested: which watch each tier has, the
 * range and scan-interval limits, how a value becomes a redstone strength, the time window, the filter entries and the
 * "Seen" list.
 */
public final class SensorLogic {
    private SensorLogic() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;

    /** What a sensor watches: one at a time. */
    public static final int W_RAIN = 0, W_THUNDER = 1, W_TIME = 2, W_BOX = 3, W_WARD = 4, W_ENERGY = 5;
    public static final String[] WATCH_KEYS = {"rain", "thunder", "time", "box", "ward", "energy"};
    /** The lowest tier that has each watch. */
    private static final int[] WATCH_TIER = {DRAKE, DRAKE, DRAKE, WYVERN, CHAOTIC, CHAOTIC};

    /** Energy watch sources. */
    public static final int SRC_CORE = 0, SRC_REACTOR = 1, SRC_CHANNEL = 2;
    public static final String[] SRC_KEYS = {"core", "reactor", "channel"};

    /** Entity categories, one bit each. Items on the ground from Draconic. */
    public static final int CAT_PLAYERS = 1, CAT_HOSTILE = 2, CAT_PASSIVE = 4, CAT_ITEMS = 8;
    public static final String[] CAT_KEYS = {"players", "hostile", "passive", "items"};
    public static final int DEFAULT_CATS = CAT_PLAYERS | CAT_HOSTILE | CAT_PASSIVE;

    public static final int WEATHER_INTERVAL = 20, MAX_INTERVAL = 200, DEFAULT_INTERVAL = 20;
    public static final int COUNT_CAP = 999, COUNT_LIMIT = 64;
    public static final int FILTER_MAX = 16, ENTRY_MAX = 64, SEEN_MAX = 5;

    /** Config numbers; {@link #DEFAULT} until the file is loaded. */
    public record Tuning(int[] maxRange, int[] minInterval, int wardMinInterval, int wardMaxChunks, int energyMinInterval) {
        public static final Tuning DEFAULT = new Tuning(new int[]{0, 8, 32, 64}, new int[]{20, 20, 10, 5}, 20, 64, 10);
    }

    // ------------------------------------------------------------------ tiers and watches

    public static int tier(int t) {
        return clamp(t, DRAKE, CHAOTIC);
    }

    public static boolean allowed(int tier, int watch) {
        return watch >= 0 && watch < WATCH_KEYS.length && tier >= WATCH_TIER[watch];
    }

    /** The next (step 1) or previous (step -1) watch this tier has, wrapping round. */
    public static int nextWatch(int tier, int watch, int step) {
        int n = WATCH_KEYS.length, w = clamp(watch, 0, n - 1);
        for (int k = 0; k < n; k++) {
            w = Math.floorMod(w + (step < 0 ? -1 : 1), n);
            if (allowed(tier, w)) return w;
        }
        return W_RAIN;
    }

    /** A saved watch the tier no longer has (config, old item) falls back to Rain. */
    public static int validWatch(int tier, int watch) {
        return allowed(tier, watch) ? watch : W_RAIN;
    }

    public static boolean isCount(int watch) {
        return watch == W_BOX || watch == W_WARD;
    }

    public static boolean isOnOff(int watch) {
        return watch == W_RAIN || watch == W_THUNDER || watch == W_TIME;
    }

    public static boolean hasFilters(int tier) {
        return tier >= DRACONIC;
    }

    public static boolean hasComparator(int tier) {
        return tier >= DRACONIC;
    }

    public static boolean hasRift(int tier) {
        return tier >= CHAOTIC;
    }

    /** Categories this tier may switch on (Items on the ground from Draconic). */
    public static int catMask(int tier) {
        return tier >= DRACONIC ? 15 : tier >= WYVERN ? 7 : 0;
    }

    // ------------------------------------------------------------------ range and interval

    public static int maxRange(Tuning t, int tier) {
        return Math.max(0, t.maxRange()[tier(tier)]);
    }

    public static int range(Tuning t, int tier, int range) {
        int max = maxRange(t, tier);
        return max <= 0 ? 0 : clamp(range, 1, max);
    }

    /** Default box radius for a newly placed sensor: 8 (Wyvern) or 16, never above the tier's limit. */
    public static int defaultRange(Tuning t, int tier) {
        return range(t, tier, tier >= DRACONIC ? 16 : 8);
    }

    /** The shortest scan interval in ticks for this tier and watch (weather and time are fixed at 1 s). */
    public static int minInterval(Tuning t, int tier, int watch, int range) {
        int base = Math.max(1, t.minInterval()[tier(tier)]);
        return switch (watch) {
            case W_BOX -> range > 32 ? Math.max(base, 10) : base;
            case W_WARD -> Math.max(base, t.wardMinInterval());
            case W_ENERGY -> Math.max(base, t.energyMinInterval());
            default -> WEATHER_INTERVAL;
        };
    }

    /** The interval actually used: the setting, kept between the tier's minimum and 10 s. */
    public static int interval(Tuning t, int tier, int watch, int range, int setting) {
        if (isOnOff(watch)) return WEATHER_INTERVAL;
        int min = minInterval(t, tier, watch, range);
        return clamp(setting, min, Math.max(min, MAX_INTERVAL));
    }

    /** "1.0 s", "0.25 s". */
    public static String seconds(int ticks) {
        double s = ticks / 20.0;
        return (s == Math.floor(s) || ticks % 2 == 0 ? String.format(Locale.ROOT, "%.1f", s) : String.format(Locale.ROOT, "%.2f", s)) + " s";
    }

    // ------------------------------------------------------------------ signal

    /** Limits of the "On at" / "Full at" numbers: counts 1..64, energy 0..100 %. */
    public static int onMin(int watch) {
        return watch == W_ENERGY ? 0 : 1;
    }

    public static int levelMax(int watch) {
        return watch == W_ENERGY ? 100 : COUNT_LIMIT;
    }

    public static int clampOn(int watch, int on) {
        return clamp(on, onMin(watch), levelMax(watch));
    }

    public static int clampFull(int watch, int on, int full) {
        return clamp(full, clampOn(watch, on), levelMax(watch));
    }

    /**
     * The redstone strength for a value: 0 below {@code on}, 15 at {@code full} or more, a straight line from 1 to 15 in
     * between. {@code on == full} makes it a plain on / off switch.
     */
    public static int strength(long value, int on, int full) {
        if (value < on) return 0;
        if (full <= on || value >= full) return 15;
        return clamp(1 + (int) ((value - on) * 14 / (full - on)), 1, 15);
    }

    public static int output(int strength, boolean invert) {
        int s = clamp(strength, 0, 15);
        return invert ? 15 - s : s;
    }

    /** Comparator (Draconic+): the raw value, never inverted. Counts cap at 15, energy is % x 15 / 100 (1 as soon as any). */
    public static int comparator(int watch, long value) {
        if (isOnOff(watch)) return value > 0 ? 15 : 0;
        if (watch == W_ENERGY) return value <= 0 ? 0 : clamp((int) (value * 15 / 100), 1, 15);
        return (int) Math.max(0, Math.min(15, value));
    }

    /** Fill in percent, 0..100, rounded down (100 only when full). */
    public static int percent(long stored, long capacity) {
        if (capacity <= 0 || stored <= 0) return 0;
        if (stored >= capacity) return 100;
        return clamp((int) (stored * 100.0 / capacity), 0, 99);
    }

    // ------------------------------------------------------------------ time of day

    /** The hour on a 24 h clock (0 = midnight, 6 = sunrise) from the day clock (0 = 6:00). */
    public static int hour(long clock) {
        return (int) (Math.floorMod(clock + 6000, 24000L) / 1000);
    }

    /** True when the hour is in the window [from, to); it may wrap past midnight. from == to means all day. */
    public static boolean inWindow(int hour, int from, int to) {
        int h = Math.floorMod(hour, 24), f = Math.floorMod(from, 24), e = Math.floorMod(to, 24);
        if (f == e) return true;
        return f < e ? h >= f && h < e : h >= f || h < e;
    }

    // ------------------------------------------------------------------ filters

    private static final Pattern PLAYER = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    /**
     * A typed filter entry as the server stores it: {@code p:Name}, {@code e:namespace:path} or {@code i:namespace:path};
     * null when it is not valid. No colon = a player name; an id = a mob type when one exists, else an item; the
     * prefixes {@code p:}, {@code e:}, {@code i:} force the kind ({@code e:zombie} means {@code minecraft:zombie}).
     */
    public static String normalize(String raw, Predicate<String> isEntity, Predicate<String> isItem) {
        if (raw == null) return null;
        String s = raw.strip();
        if (s.isEmpty() || s.length() > ENTRY_MAX) return null;
        String low = s.toLowerCase(Locale.ROOT);
        if (low.startsWith("p:")) return player(s.substring(2).strip());
        if (low.startsWith("e:")) {
            String id = id(low.substring(2).strip());
            return id != null && isEntity.test(id) ? "e:" + id : null;
        }
        if (low.startsWith("i:")) {
            String id = id(low.substring(2).strip());
            return id != null && isItem.test(id) ? "i:" + id : null;
        }
        if (s.indexOf(':') < 0) return player(s);
        String id = id(low);
        if (id == null) return null;
        if (isEntity.test(id)) return "e:" + id;
        if (isItem.test(id)) return "i:" + id;
        return null;
    }

    private static String player(String name) {
        return PLAYER.matcher(name).matches() ? "p:" + name : null;
    }

    private static String id(String s) {
        String id = s.indexOf(':') < 0 ? "minecraft:" + s : s;
        return ID.matcher(id).matches() ? id : null;
    }

    /** 'p', 'e' or 'i'; '?' for anything else. */
    public static char kind(String entry) {
        return entry != null && entry.length() > 2 && entry.charAt(1) == ':' ? entry.charAt(0) : '?';
    }

    public static String value(String entry) {
        return kind(entry) == '?' ? "" : entry.substring(2);
    }

    /**
     * Does an entity of this kind ('p' player, 'e' mob, 'i' item) and key (player name or id) pass the list? A list entry
     * narrows only its own kind: with no entry of that kind everything of that kind passes.
     */
    public static boolean passes(List<String> list, char kind, String key) {
        boolean any = false;
        for (String e : list) {
            if (kind(e) != kind) continue;
            any = true;
            if (kind == 'p' ? value(e).equalsIgnoreCase(key) : value(e).equals(key)) return true;
        }
        return !any;
    }

    // ------------------------------------------------------------------ "Seen" list

    /** One "Seen" row: {@code text} is a player / custom name ({@code literal}) or a translation key; {@code time} game ticks. */
    public record Seen(String text, boolean literal, long time) {}

    /** Adds this scan's names (in the order found) to the front, one row per name, newest first, at most 5. */
    public static List<Seen> seen(List<Seen> old, List<Seen> found) {
        List<Seen> out = new ArrayList<>();
        for (Seen f : found) if (out.size() < SEEN_MAX && out.stream().noneMatch(o -> o.text().equals(f.text()))) out.add(f);
        for (Seen o : old) if (out.size() < SEEN_MAX && out.stream().noneMatch(x -> x.text().equals(o.text()))) out.add(o);
        return out;
    }

    // ------------------------------------------------------------------ screen steps

    /** How far one click on a -/+ button moves a number; {@code big} = with Shift. */
    public static int step(String what, boolean big) {
        return switch (what) {
            case "hour" -> big ? 6 : 1;
            case "range" -> big ? 8 : 1;
            case "interval" -> big ? 20 : 5;
            case "pct" -> big ? 10 : 1;
            default -> big ? 8 : 1; // counts
        };
    }

    // ------------------------------------------------------------------ misc

    public static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
