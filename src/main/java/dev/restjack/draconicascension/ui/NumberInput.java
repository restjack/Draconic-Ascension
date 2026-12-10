package dev.restjack.draconicascension.ui;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.OptionalLong;

/**
 * Number input (#88): the shared steps for minus / plus buttons and the reading of typed values, the same on every
 * block (STYLE-GUIDE section 4).
 * <ul>
 *     <li>Numbers: Click 1, Shift-click 10, Ctrl-click 100, Ctrl+Shift-click 1000 (times the setting's unit, e.g.
 *     1k OP/t for rate caps).</li>
 *     <li>Item counts: Click 1, Shift-click 16, Ctrl-click 64, Ctrl+Shift-click jumps to the max (plus) or the min
 *     (minus).</li>
 *     <li>Typed values: "64", "1,000", "10k", "2.5M" (k M G T P E, any case), "-5"; "max" and "min"; "Unlimited" /
 *     "inf" / "∞" where the setting has no cap. Out of range snaps to the limit. Modelled on the Creative Rift Void
 *     Crystal's input (#128).</li>
 * </ul>
 * Plain Java: screens pass the held keys in. Every step and typed value is clamped to the setting's min / max here;
 * the server still checks what it receives. The text field for Brandon's Core screens is {@link NumberBox}.
 */
public final class NumberInput {
    /** Which step table a setting uses. */
    public enum Steps {
        /** Energy, percent, areas, priority ...: 1 / 10 / 100 / 1000. */
        NUMBERS,
        /** Item counts: 1 / 16 / 64, Ctrl+Shift jumps to the limit. */
        ITEMS
    }

    /** How a typed value was taken. */
    public enum Result {
        /** In range: set as typed. */
        SET,
        /** Out of range: set to the nearest limit. */
        SNAPPED,
        /** Could not be read (or empty): nothing changes. */
        BAD
    }

    /** A typed value: the result, the value to set (when not BAD), the number as read, and the text. */
    public record Typed(Result result, long value, long asked, String text) {
        public boolean ok() {
            return result != Result.BAD;
        }
    }

    /** Shared effect: Ctrl+Shift-click on an item count's plus. */
    public static final String TO_MAX = "ui.draconicascension.hint.to_max";
    /** Shared effect: Ctrl+Shift-click on an item count's minus. */
    public static final String TO_MIN = "ui.draconicascension.hint.to_min";
    /** Shared effect: Ctrl+Shift-click on an item count, when minus and plus share one tooltip. */
    public static final String TO_LIMIT = "ui.draconicascension.hint.to_limit";
    /** Shared effect: click the value to type it. */
    public static final String TYPE = "ui.draconicascension.hint.type";
    /** Status message: "Can't read "%s"" (the typed text). */
    public static final String MSG_BAD = "ui.draconicascension.number.bad";
    /** Status message: "%s is out of range: set to %s" (as typed, the value set). */
    public static final String MSG_SNAPPED = "ui.draconicascension.number.snapped";

    private static final long[] NUMBER_STEPS = {1, 10, 100, 1000};
    private static final long[] ITEM_STEPS = {1, 16, 64};
    private static final String SUFFIXES = "kmgtpe";

    private final Steps steps;
    private final long min, max;
    private long unit = 1;
    private String suffix = "";
    private boolean hasUnlimited;
    private long unlimited;

    private NumberInput(Steps steps, long min, long max) {
        if (min > max) throw new IllegalArgumentException("min " + min + " > max " + max);
        this.steps = steps;
        this.min = min;
        this.max = max;
    }

    /** A number setting from {@code min} to {@code max}: steps 1 / 10 / 100 / 1000. */
    public static NumberInput numbers(long min, long max) {
        return new NumberInput(Steps.NUMBERS, min, max);
    }

    /** An item count from {@code min} to {@code max}: steps 1 / 16 / 64, Ctrl+Shift to the limit. */
    public static NumberInput items(long min, long max) {
        return new NumberInput(Steps.ITEMS, min, max);
    }

    /** Steps are this many times the table (a unit-aware step: 1000 for "steps of 1k RF/t"). */
    public NumberInput unit(long unit) {
        if (unit < 1) throw new IllegalArgumentException("unit " + unit);
        this.unit = unit;
        return this;
    }

    /**
     * Shown after each step size in the hints: " ticks" gives "steps of 5 ticks". An energy unit is written as its lang
     * token (#301, {@link EnergyUnit}): " {E/t}" gives "steps of 1k RF/t" (or OP/t, the player's choice).
     */
    public NumberInput suffix(String suffix) {
        this.suffix = suffix == null ? "" : suffix;
        return this;
    }

    /** Typing "Unlimited", "inf" or "∞" sets {@code code} (the setting's own "no cap" value, often 0). */
    public NumberInput unlimited(long code) {
        this.hasUnlimited = true;
        this.unlimited = code;
        return this;
    }

    public Steps steps() { return steps; }
    public long min() { return min; }
    public long max() { return max; }
    public long unit() { return unit; }

    public long clamp(long v) {
        return Math.max(min, Math.min(max, v));
    }

    /**
     * The step for the held keys. For an item count, Ctrl+Shift is a jump to the limit and this returns the whole
     * range ({@code max - min}, at least 1).
     */
    public long step(boolean shift, boolean ctrl) {
        int i = ctrl ? (shift ? 3 : 2) : shift ? 1 : 0;
        if (steps == Steps.ITEMS && i == 3) return Math.max(1, saturatedSub(max, min));
        long[] table = steps == Steps.ITEMS ? ITEM_STEPS : NUMBER_STEPS;
        return saturatedMul(table[i], unit);
    }

    /** {@code value} after one minus ({@code dir < 0}) or plus ({@code dir > 0}) click with the held keys, clamped. */
    public long next(long value, int dir, boolean shift, boolean ctrl) {
        if (dir == 0) return clamp(value);
        if (steps == Steps.ITEMS && shift && ctrl) return dir > 0 ? max : min;
        long step = step(shift, ctrl);
        return clamp(dir > 0 ? saturatedAdd(value, step) : saturatedSub(value, step));
    }

    /** {@link #next(long, int, boolean, boolean)} for int settings (the min / max fit in an int). */
    public int next(int value, int dir, boolean shift, boolean ctrl) {
        return (int) next((long) value, dir, shift, ctrl);
    }

    /** A typed value for this setting: read, then clamped ("max", "min", and "Unlimited" when it has one). */
    public Typed typed(String text) {
        String t = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        if (t.equals("max")) return new Typed(Result.SET, max, max, text);
        if (t.equals("min")) return new Typed(Result.SET, min, min, text);
        if (hasUnlimited && unlimitedWord(t)) return new Typed(Result.SET, unlimited, unlimited, text);
        OptionalLong read = parse(text);
        if (read.isEmpty()) return new Typed(Result.BAD, 0, 0, text == null ? "" : text);
        long v = read.getAsLong(), c = clamp(v);
        return new Typed(c == v ? Result.SET : Result.SNAPPED, c, v, text);
    }

    /**
     * Reads a typed number: "2500", "1,000", "10k", "2.5M", "1 g", "-5" (commas, spaces and underscores ignored;
     * suffixes k M G T P E, any case). Rounded half up. Past the long range it stops at Long.MIN_VALUE / MAX_VALUE.
     * Empty when it can't be read.
     */
    public static OptionalLong parse(String text) {
        if (text == null) return OptionalLong.empty();
        String t = text.trim().toLowerCase(Locale.ROOT).replace(",", "").replace("_", "").replace(" ", "");
        if (t.isEmpty()) return OptionalLong.empty();
        int power = 0;
        int i = SUFFIXES.indexOf(t.charAt(t.length() - 1));
        if (i >= 0) {
            power = 3 * (i + 1);
            t = t.substring(0, t.length() - 1);
        }
        if (t.isEmpty() || !t.matches("[+-]?(\\d+\\.?\\d*|\\.\\d+)")) return OptionalLong.empty();
        BigDecimal v = new BigDecimal(t).movePointRight(power).setScale(0, RoundingMode.HALF_UP);
        if (v.compareTo(BigDecimal.valueOf(Long.MAX_VALUE)) > 0) return OptionalLong.of(Long.MAX_VALUE);
        if (v.compareTo(BigDecimal.valueOf(Long.MIN_VALUE)) < 0) return OptionalLong.of(Long.MIN_VALUE);
        return OptionalLong.of(v.longValueExact());
    }

    /** "unlimited", "inf", "infinite", "∞" (any case). */
    public static boolean unlimitedWord(String text) {
        if (text == null) return false;
        String t = text.trim().toLowerCase(Locale.ROOT);
        return t.equals("unlimited") || t.equals("inf") || t.equals("infinite") || t.equals("∞");
    }

    // ------------------------------------------------------------------ hints (#104 form)

    /**
     * Key hints for a minus ({@code dir < 0}) or plus ({@code dir > 0}) button, or for both when they share one
     * tooltip ({@code dir == 0}): "Click: steps of 1" ... "Ctrl+Shift-click: steps of 1000" (or "to the max").
     */
    public KeyHints hints(int dir) {
        KeyHints h = KeyHints.of()
                .click(KeyHints.STEPS, stepText(step(false, false)))
                .shiftClick(KeyHints.STEPS, stepText(step(true, false)))
                .ctrlClick(KeyHints.STEPS, stepText(step(false, true)));
        if (steps == Steps.ITEMS) h.ctrlShiftClick(dir > 0 ? TO_MAX : dir < 0 ? TO_MIN : TO_LIMIT);
        else h.ctrlShiftClick(KeyHints.STEPS, stepText(step(true, true)));
        return h;
    }

    /** Key hint for the value itself: "Click: type a value". */
    public static KeyHints typeHints() {
        return KeyHints.of().click(TYPE);
    }

    /** A step as the hints show it: "1", "16", "1k RF/t". */
    public String stepText(long step) {
        return NumberFormat.shortNum(step) + NumberFormat.expand(suffix);
    }

    // ------------------------------------------------------------------ long maths that stops at the ends

    private static long saturatedAdd(long a, long b) {
        long r = a + b;
        if (((a ^ r) & (b ^ r)) < 0) return b > 0 ? Long.MAX_VALUE : Long.MIN_VALUE;
        return r;
    }

    private static long saturatedSub(long a, long b) {
        long r = a - b;
        if (((a ^ b) & (a ^ r)) < 0) return b < 0 ? Long.MAX_VALUE : Long.MIN_VALUE;
        return r;
    }

    private static long saturatedMul(long a, long b) {
        long hi = Math.multiplyHigh(a, b), lo = a * b;
        if ((hi == 0 && lo >= 0) || (hi == -1 && lo < 0)) return lo;
        return (a < 0) == (b < 0) ? Long.MAX_VALUE : Long.MIN_VALUE;
    }
}
