package dev.restjack.draconicascension.ui;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Number format (#99): up to 3 significant digits with k / M / G / T / P / E (999, 1.2k, 4.1k, 1.25M), the full value
 * with commas in the tooltip, the energy unit for amounts and the unit per tick for rates. Rules: STYLE-GUIDE section 3,
 * "Numbers and units". Plain Java (no client classes): Jade, chat and the server use it too.
 * <p>
 * This is the one formatter for DA's own text; the old per-block helpers (num, shortNum, shortNumber, sn, ...) are gone.
 * <p>
 * #301: the energy unit is the player's choice, RF (default) or OP ({@link EnergyUnit}); this class holds the one
 * current unit. The client sets it from its config ({@code client.EnergyLanguage}); a dedicated server keeps the default,
 * so server code sends numbers and lang tokens, not finished unit text.
 */
public final class NumberFormat {
    /** The energy unit of this game: the client's choice, the default elsewhere (#301). */
    private static volatile EnergyUnit unit = EnergyUnit.DEFAULT;

    /** k = thousand, M = million, G, T, P; E only because a long reaches 9.2E. */
    private static final String[] SUFFIX = {"", "k", "M", "G", "T", "P", "E"};
    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);
    private static final MathContext THREE = new MathContext(3, RoundingMode.HALF_UP);

    private NumberFormat() {}

    /** Short form, up to 3 significant digits, no trailing zeros: 999, 1.2k, 4.1k, 12.5k, 125k, 1.25M, 4M, -1.5k. */
    public static String shortNum(long v) {
        if (v > -1000 && v < 1000) return Long.toString(v);
        BigDecimal a = BigDecimal.valueOf(v).abs();
        int unit = 0;
        while (a.compareTo(THOUSAND) >= 0 && unit < SUFFIX.length - 1) {
            a = a.movePointLeft(3);
            unit++;
        }
        a = a.round(THREE);
        // 999,500 rounds to 1000k: move up to 1M
        if (a.compareTo(THOUSAND) >= 0 && unit < SUFFIX.length - 1) {
            a = a.movePointLeft(3).round(THREE);
            unit++;
        }
        return (v < 0 ? "-" : "") + a.stripTrailingZeros().toPlainString() + SUFFIX[unit];
    }

    /**
     * #205, #236, #277: an item count small enough for its slot: the most exact form that fits in {@code room} px as
     * {@code width} measures, never rounded up (cut down). In order: the number as it is ("64"); 3, 2, then 1 digits
     * with k / M / G ... ("1.5k", "85k", "1M"); then a part of the next step up, 2 then 1 digits (".2k" for 256,
     * ".6M" for 654,321). With Minecraft's font in a 17 px room (a slot count with vanilla's shadow, #277): 0-99 as
     * they are, 100-999 ".1k" to ".9k", 1,000-9,999 "1k" to "9k", 10k-99k "10k" to "99k", then ".1M" to ".9M", "1M" ...
     * When nothing fits, the most exact form (a little wider). The exact number is in the slot's tooltip.
     */
    public static String slotCount(long v, java.util.function.ToIntFunction<String> width, int room) {
        String plain = Long.toString(v);
        if (v < 1000 && width.applyAsInt(plain) <= room) return plain;
        if (v < 100) return plain; // too narrow a room: nothing shorter
        BigDecimal a = BigDecimal.valueOf(v);
        int unit = 0;
        while (a.compareTo(THOUSAND) >= 0 && unit < SUFFIX.length - 1) {
            a = a.movePointLeft(3);
            unit++;
        }
        String first = null;
        if (unit > 0) for (int digits = 3; digits >= 1; digits--) {
            String s = a.round(new MathContext(digits, RoundingMode.DOWN)).stripTrailingZeros().toPlainString() + SUFFIX[unit];
            if (width.applyAsInt(s) <= room) return s;
            if (first == null) first = s;
        }
        // 100 and up of a step (256, 654k): a part of the next step, ".2k", ".65M"
        if (a.compareTo(BigDecimal.valueOf(100)) >= 0 && unit < SUFFIX.length - 1) {
            BigDecimal part = a.movePointLeft(3);
            for (int digits = 2; digits >= 1; digits--) {
                String s = part.round(new MathContext(digits, RoundingMode.DOWN)).stripTrailingZeros().toPlainString().substring(1) + SUFFIX[unit + 1];
                if (width.applyAsInt(s) <= room) return s;
            }
        }
        return first != null ? first : plain;
    }

    /** Full value with thousands commas, for tooltips: 4,100. */
    public static String full(long v) {
        return String.format(Locale.ROOT, "%,d", v);
    }

    /** The current energy unit (#301). */
    public static EnergyUnit unit() {
        return unit;
    }

    /** Sets the energy unit (the client's config, #301); null gives the default. */
    public static void setUnit(EnergyUnit u) {
        unit = u == null ? EnergyUnit.DEFAULT : u;
    }

    /** The amount unit: "RF" or "OP" (#301). */
    public static String amountUnit() {
        return unit.amount();
    }

    /** The rate unit: "RF/t" or "OP/t" (#301). */
    public static String rateUnit() {
        return unit.rate();
    }

    /** {@code text} with its lang unit tokens ({@link EnergyUnit}) swapped for the current unit. */
    public static String expand(String text) {
        return unit.expand(text);
    }

    /** Short energy amount: "1.2M RF". */
    public static String op(long v) {
        return shortNum(v) + " " + unit.amount();
    }

    /** Short energy rate: "4.1k RF/t". */
    public static String opt(long v) {
        return shortNum(v) + " " + unit.rate();
    }

    /** Full energy amount for tooltips: "4,100 RF". */
    public static String fullOp(long v) {
        return full(v) + " " + unit.amount();
    }

    /** Full energy rate for tooltips: "4,100 RF/t". */
    public static String fullOpt(long v) {
        return full(v) + " " + unit.rate();
    }

    /**
     * At most one decimal, no trailing ".0", "." as the mark in every language: 5, 13.3, 0.4, -1.5 (#176). The one
     * helper for factors, rates and counts that need a tenth (Solar nights, Grinder kills, Generator fuel, Ward heat,
     * Monitor ratio, Fusion energy factor).
     */
    public static String decimal(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return String.valueOf(v);
        BigDecimal d = BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros();
        if (d.signum() == 0) return "0";
        return d.toPlainString();
    }

    /** Whole percent, no space: "45%". */
    public static String percent(double p) {
        return Math.round(p) + "%";
    }

    /**
     * Time, up to two units, a space before each unit: "30 s", "1 min 30 s", "5 min", "3 h 5 min", "2 h", "2 d 4 h".
     * The second unit is left out when it is 0. Below 0 shows "0 s". STYLE-GUIDE section 3 (#99, #146).
     */
    public static String duration(long seconds) {
        long s = Math.max(0, seconds);
        if (s < 60) return s + " s";
        if (s < 3600) return two(s / 60, "min", s % 60, "s");
        if (s < 86_400) return two(s / 3600, "h", s / 60 % 60, "min");
        return two(s / 86_400, "d", s / 3600 % 24, "h");
    }

    /** One unit only, rounded down, for tight spots (list columns, small boxes): "30 s", "5 min", "3 h", "2 d" (#146). */
    public static String durationShort(long seconds) {
        long s = Math.max(0, seconds);
        if (s < 60) return s + " s";
        if (s < 3600) return s / 60 + " min";
        if (s < 86_400) return s / 3600 + " h";
        return s / 86_400 + " d";
    }

    /**
     * {@link #duration} for a tick count (20 ticks = 1 s), rounded up to whole seconds, so a countdown never shows
     * "0 s" while it is still running (#146).
     */
    public static String durationTicks(long ticks) {
        return duration(ticks <= 0 ? 0 : (ticks + 19) / 20);
    }

    /**
     * A short setting time in ticks, to the tick: "0.05 s", "0.25 s", "1 s", "2.5 s"; a minute or more as
     * {@link #duration}. For intervals and delays a player sets in ticks (#146).
     */
    public static String seconds(long ticks) {
        long t = Math.max(0, ticks);
        if (t >= 1200) return duration(t / 20);
        return BigDecimal.valueOf(t, 0).divide(BigDecimal.valueOf(20)).stripTrailingZeros().toPlainString() + " s";
    }

    private static String two(long big, String bigUnit, long small, String smallUnit) {
        return small == 0 ? big + " " + bigUnit : big + " " + bigUnit + " " + small + " " + smallUnit;
    }
}
