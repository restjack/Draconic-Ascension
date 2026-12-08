package dev.restjack.draconicascension.ui;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Number format (#99): up to 3 significant digits with k / M / G / T / P / E (999, 1.2k, 4.1k, 1.25M), the full value
 * with commas in the tooltip, OP for amounts and OP/t for rates. Rules: STYLE-GUIDE section 3, "Numbers and units".
 * Plain Java (no client classes): Jade, chat and the server use it too.
 * <p>
 * This is the one formatter for DA's own text; the old per-block helpers (num, shortNum, shortNumber, sn, ...) are gone.
 */
public final class NumberFormat {
    /** Energy amount unit. */
    public static final String OP = "OP";
    /** Energy rate unit (per tick). Never OP/s, RF or FE in DA's own text. */
    public static final String OPT = "OP/t";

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

    /** Full value with thousands commas, for tooltips: 4,100. */
    public static String full(long v) {
        return String.format(Locale.ROOT, "%,d", v);
    }

    /** Short energy amount: "1.2M OP". */
    public static String op(long v) {
        return shortNum(v) + " " + OP;
    }

    /** Short energy rate: "4.1k OP/t". */
    public static String opt(long v) {
        return shortNum(v) + " " + OPT;
    }

    /** Full energy amount for tooltips: "4,100 OP". */
    public static String fullOp(long v) {
        return full(v) + " " + OP;
    }

    /** Full energy rate for tooltips: "4,100 OP/t". */
    public static String fullOpt(long v) {
        return full(v) + " " + OPT;
    }

    /** Whole percent, no space: "45%". */
    public static String percent(double p) {
        return Math.round(p) + "%";
    }

    /** Time with a space before the unit: "30 s", "5 min", "2 h", "3 h 5 min". */
    public static String duration(long seconds) {
        long s = Math.max(0, seconds);
        if (s < 60) return s + " s";
        long min = s / 60;
        if (min < 60) return min + " min";
        return min % 60 == 0 ? min / 60 + " h" : min / 60 + " h " + min % 60 + " min";
    }
}
