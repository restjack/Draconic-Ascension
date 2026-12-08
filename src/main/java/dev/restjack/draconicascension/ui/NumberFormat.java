package dev.restjack.draconicascension.ui;

/**
 * Number format (#99): up to 3 significant digits with k / M / G / T / P (1.2k, 4.1k, 1.25M), the full value with
 * commas in the tooltip, OP for amounts and OP/t for rates. Rules: STYLE-GUIDE section 3, "Numbers and units".
 * Plain Java (no client classes): Jade, chat and the server use it too.
 * <p>
 * Starting class only (#144): the part itself is built in its issue.
 */
public final class NumberFormat {
    private NumberFormat() {}
}
