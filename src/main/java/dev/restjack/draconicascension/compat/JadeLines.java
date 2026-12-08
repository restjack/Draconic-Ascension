package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Lines that many DA Jade providers show, in one wording (#105): stored energy, live flow and owner. Words and number
 * format from {@code docs/ui/STYLE-GUIDE.md} section 3; the redstone line is {@code RedstoneButton.jadeLine}. Uses the
 * shared {@code ui.draconicascension.*} lang keys, so Jade and screens can say the same thing from one key.
 */
public final class JadeLines {
    private JadeLines() {}

    /** "Stored: %s / %s OP (%s)". */
    public static final String STORED = "ui.draconicascension.stored";
    /** "In %s · Out %s OP/t". */
    public static final String FLOW = "ui.draconicascension.flow";
    /** "Owner: %s". */
    public static final String OWNER = "ui.draconicascension.owner";

    /** "Stored: 1.23M / 4M OP (31%)". */
    public static MutableComponent stored(long stored, long max) {
        long m = Math.max(1, max);
        return Component.translatable(STORED, NumberFormat.shortNum(stored), NumberFormat.shortNum(max), NumberFormat.percent(100.0 * stored / m));
    }

    /** "In 4.1k · Out 3.9k OP/t": live rates (#92). */
    public static MutableComponent flow(long in, long out) {
        return Component.translatable(FLOW, NumberFormat.shortNum(in), NumberFormat.shortNum(out));
    }

    /** "Owner: name", the name cut to {@link JadeText#NAME_CHARS}. */
    public static MutableComponent owner(String name) {
        return Component.translatable(OWNER, JadeText.fit(name, JadeText.NAME_CHARS));
    }
}
