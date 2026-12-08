package dev.restjack.draconicascension.sensor;

import dev.restjack.draconicascension.Migrations;
import dev.restjack.draconicascension.ui.FilterList;
import dev.restjack.draconicascension.ui.NumberInput;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.function.Predicate;

/**
 * Sensor rules (job 09, #118), free of Minecraft classes so they can be unit tested: which watch each tier has, the
 * range and scan-interval limits, how a value becomes a redstone strength, the time window, the filter entries, the
 * "Seen" list and the number inputs. The Sensor watches the world only (owner rule 12: energy is the Monitor's).
 */
public final class SensorLogic {
    private SensorLogic() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;

    /** What a sensor watches: one at a time. Saved as these ints, which never change meaning. */
    public static final int W_RAIN = 0, W_THUNDER = 1, W_TIME = 2, W_BOX = 3, W_WARD = 4;
    public static final String[] WATCH_KEYS = {"rain", "thunder", "time", "box", "ward"};
    /** The lowest tier that has each watch. */
    private static final int[] WATCH_TIER = {DRAKE, DRAKE, DRAKE, WYVERN, CHAOTIC};
    /**
     * The saved int of the removed Energy level watch (#118; energy to redstone is the Monitor family's, #107). Never
     * reuse it for another watch: an old save may hold it.
     */
    public static final int W_ENERGY_REMOVED = 5;
    /** The watch a sensor gets when its saved one is gone: a new sensor's. */
    public static final int W_DEFAULT = W_RAIN;

    /** Entity categories, one bit each. Items on the ground from Draconic. */
    public static final int CAT_PLAYERS = 1, CAT_HOSTILE = 2, CAT_PASSIVE = 4, CAT_ITEMS = 8;
    public static final String[] CAT_KEYS = {"players", "hostile", "passive", "items"};
    public static final int DEFAULT_CATS = CAT_PLAYERS | CAT_HOSTILE | CAT_PASSIVE;

    public static final int WEATHER_INTERVAL = 20, MAX_INTERVAL = 200, DEFAULT_INTERVAL = 20;
    public static final int COUNT_CAP = 999, COUNT_LIMIT = 64;
    public static final int FILTER_MAX = 16, ENTRY_MAX = 64, SEEN_MAX = 5;

    /** Config numbers; {@link #DEFAULT} until the file is loaded. */
    public record Tuning(int[] maxRange, int[] minInterval, int wardMinInterval, int wardMaxChunks) {
        public static final Tuning DEFAULT = new Tuning(new int[]{0, 8, 32, 64}, new int[]{20, 20, 10, 5}, 20, 64);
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
        return allowed(tier, watch) ? watch : W_DEFAULT;
    }

    /**
     * A saved watch as it loads (#118, {@link Migrations#setting}): the removed Energy level watch and broken values
     * become {@link #W_DEFAULT}; the sensor's other settings stay as they were.
     */
    public static int loadWatch(int saved) {
        return Migrations.setting(saved, WATCH_KEYS.length, W_DEFAULT, W_ENERGY_REMOVED, W_DEFAULT);
    }

    /** The lowest tier that has this watch (for "opens at Chaotic" on a locked row). */
    public static int watchTier(int watch) {
        return WATCH_TIER[clamp(watch, 0, WATCH_KEYS.length - 1)];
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
            default -> WEATHER_INTERVAL;
        };
    }

    /** The interval actually used: the setting, kept between the tier's minimum and 10 s. */
    public static int interval(Tuning t, int tier, int watch, int range, int setting) {
        if (isOnOff(watch)) return WEATHER_INTERVAL;
        int min = minInterval(t, tier, watch, range);
        return clamp(setting, min, Math.max(min, MAX_INTERVAL));
    }

    // ------------------------------------------------------------------ signal

    /** "On at" is 1..64 (a count). */
    public static int clampOn(int on) {
        return clamp(on, 1, COUNT_LIMIT);
    }

    /** "Full at" is from "On at" to 64. */
    public static int clampFull(int on, int full) {
        return clamp(full, clampOn(on), COUNT_LIMIT);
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

    /** Comparator (Draconic+): the raw value, read before Invert. Counts cap at 15. */
    public static int comparator(int watch, long value) {
        if (isOnOff(watch)) return value > 0 ? 15 : 0;
        return (int) Math.max(0, Math.min(15, value));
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

    /**
     * A typed filter entry as the server stores it: {@code p:Name}, {@code e:namespace:path} or {@code i:namespace:path};
     * null when it is not valid. No colon = a player name; an id = a mob type when one exists, else an item; the
     * prefixes {@code p:}, {@code e:}, {@code i:} force the kind ({@code e:zombie} means {@code minecraft:zombie}).
     * The shared filter syntax (#120, {@link FilterList#WORLD}).
     */
    public static String normalize(String raw, Predicate<String> isEntity, Predicate<String> isItem) {
        if (raw == null || raw.strip().length() > ENTRY_MAX) return null;
        return FilterList.parse(raw, FilterList.WORLD.withMax(FILTER_MAX), isEntity, isItem).entry();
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
        FilterList.Kind k = kind == 'p' ? FilterList.Kind.PLAYER : kind == 'e' ? FilterList.Kind.MOB : kind == 'i' ? FilterList.Kind.DROPPED : null;
        return k == null || FilterList.passesByKind(list, k, key);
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

    // ------------------------------------------------------------------ number inputs (#88)

    /** The number settings the screen sends as {@code {"a": key, "v": value}}; the server clamps each value. */
    public static final List<String> NUMBERS = List.of("from", "to", "range", "iv", "on", "full");

    /** From / To: the hour, 0..23. */
    public static NumberInput hours() {
        return NumberInput.numbers(0, 23);
    }

    /** Range: 1 to the tier's largest box radius. */
    public static NumberInput rangeInput(Tuning t, int tier) {
        return NumberInput.numbers(1, Math.max(1, maxRange(t, tier)));
    }

    /** Every: ticks from the tier's shortest scan to 10 s, steps of 5 ticks (0.25 s). */
    public static NumberInput intervalInput(Tuning t, int tier, int watch, int range) {
        int min = minInterval(t, tier, watch, range);
        return NumberInput.numbers(min, Math.max(min, MAX_INTERVAL)).unit(5).suffix(" ticks");
    }

    /** On at / Full at: entity counts 1..64. Full at starts at On at. */
    public static NumberInput levels(int from) {
        return NumberInput.numbers(clampOn(from), COUNT_LIMIT);
    }

    /** A typed hour: "6", "06", "6:00" or "18:30" (minutes dropped), plus what {@link NumberInput#typed} reads. */
    public static NumberInput.Typed typedHour(String text) {
        String t = text == null ? "" : text.strip();
        if (t.matches("\\d{1,2}:\\d{2}")) t = t.substring(0, t.indexOf(':'));
        return hours().typed(t);
    }

    /**
     * A typed scan interval in ticks for {@code in}: the screen shows seconds, so a plain number is seconds ("2",
     * "0.25", "2.5 s"); "10 ticks" or "10t" is ticks. "max" and "min" work.
     */
    public static NumberInput.Typed typedInterval(NumberInput in, String text) {
        String t = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        if (t.equals("max") || t.equals("min")) return in.typed(t);
        OptionalLong ticks = readTicks(t);
        if (ticks.isEmpty()) return new NumberInput.Typed(NumberInput.Result.BAD, 0, 0, text == null ? "" : text);
        long v = ticks.getAsLong(), c = in.clamp(v);
        return new NumberInput.Typed(c == v ? NumberInput.Result.SET : NumberInput.Result.SNAPPED, c, v, text);
    }

    /** "2", "2.5 s", "0.25s" (seconds) or "10 ticks", "10t" (ticks) as ticks; empty when it can't be read. */
    static OptionalLong readTicks(String text) {
        String t = text.replace(" ", "");
        boolean ticks = false;
        if (t.endsWith("ticks")) { ticks = true; t = t.substring(0, t.length() - 5); }
        else if (t.endsWith("tick")) { ticks = true; t = t.substring(0, t.length() - 4); }
        else if (t.endsWith("t")) { ticks = true; t = t.substring(0, t.length() - 1); }
        else if (t.endsWith("s")) t = t.substring(0, t.length() - 1);
        if (!t.matches("\\d{1,6}(\\.\\d*)?|\\.\\d+")) return OptionalLong.empty();
        BigDecimal v = new BigDecimal(t);
        if (!ticks) v = v.multiply(BigDecimal.valueOf(20));
        return OptionalLong.of(v.setScale(0, RoundingMode.HALF_UP).longValueExact());
    }

    // ------------------------------------------------------------------ misc

    public static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
