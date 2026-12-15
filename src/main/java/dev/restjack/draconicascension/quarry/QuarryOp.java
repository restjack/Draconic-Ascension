package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.EnergyUnit;
import dev.restjack.draconicascension.ui.NumberFormat;

/**
 * #519: the Crystal Quarry's energy words. Kept apart from {@link QuarryInfoText} so plain unit tests can load it (no
 * game classes).
 */
public final class QuarryOp {
    private QuarryOp() {}

    /**
     * #519: the quarry's energy is always written in OP, like its OP bar, Draconic Evolution and the owner's word for it,
     * whatever the client's RF / OP choice ({@link EnergyUnit}) says. Short amount: "1.2M OP".
     */
    public static String op(long v) {
        return NumberFormat.shortNum(v) + " " + EnergyUnit.OP.amount();
    }

    /** #519: a short rate in OP: "4.1k OP/t". */
    public static String opt(long v) {
        return NumberFormat.shortNum(v) + " " + EnergyUnit.OP.rate();
    }

    /** #519: a full amount in OP for tooltips and the status line: "4,100 OP". */
    public static String fullOp(long v) {
        return NumberFormat.full(v) + " " + EnergyUnit.OP.amount();
    }

    /** #519: a full rate in OP: "4,100 OP/t". */
    public static String fullOpt(long v) {
        return NumberFormat.full(v) + " " + EnergyUnit.OP.rate();
    }
}
