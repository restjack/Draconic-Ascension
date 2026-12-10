package dev.restjack.draconicascension.ui;

/**
 * The energy unit in DA's own text (#301): RF (default) or OP, a client choice ({@code [units] energyUnit} in
 * {@code draconicascension-client.toml}). The same energy at 1:1; only the name changes. Draconic Evolution's own
 * screens keep OP.
 * <p>
 * The one source of the unit: {@link NumberFormat#op} / {@link NumberFormat#opt} and the Jade helpers use
 * {@link NumberFormat#unit()}, and lang values never write the unit: they write a token that DA's language layer
 * ({@link UnitLanguage}, kept up to date on the client by {@code client.EnergyLanguage}) swaps for the current unit when
 * the text is shown. So a chat line built on the server still shows the player's own choice.
 * <ul>
 * <li>{@code {E}} an amount: RF / OP</li>
 * <li>{@code {E/t}} a rate per tick: RF/t / OP/t</li>
 * <li>{@code {E/s}} a rate per second: RF/s / OP/s</li>
 * </ul>
 * Plain Java (no client classes): the server and the unit tests use it too.
 */
public enum EnergyUnit {
    RF("RF"),
    OP("OP");

    /** The default: RF, the unit most players know (owner, #301). */
    public static final EnergyUnit DEFAULT = RF;
    /** The lang tokens. */
    public static final String AMOUNT_TOKEN = "{E}", RATE_TOKEN = "{E/t}", PER_SECOND_TOKEN = "{E/s}";

    private final String amount;

    EnergyUnit(String amount) {
        this.amount = amount;
    }

    /** "RF" / "OP". */
    public String amount() {
        return amount;
    }

    /** "RF/t" / "OP/t". */
    public String rate() {
        return amount + "/t";
    }

    /** "RF/s" / "OP/s". */
    public String perSecond() {
        return amount + "/s";
    }

    /** True when {@code text} holds a unit token. */
    public static boolean hasToken(String text) {
        return text != null && text.indexOf("{E") >= 0;
    }

    /** {@code text} with every unit token swapped for this unit: "%s {E/t}" gives "%s RF/t". */
    public String expand(String text) {
        if (!hasToken(text)) return text;
        return text.replace(RATE_TOKEN, rate()).replace(PER_SECOND_TOKEN, perSecond()).replace(AMOUNT_TOKEN, amount);
    }

    /**
     * A lang value as shown ({@code UnitLanguage}): a value of one of DA's own keys (any key with DA's mod id in it) with
     * its tokens filled in; other mods' values as they are.
     */
    public String expand(String key, String value) {
        return ours(key) ? expand(value) : value;
    }

    /** True for a key of DA's own namespace. */
    public static boolean ours(String key) {
        return key != null && key.contains("draconicascension");
    }

    /** The unit for a saved name, the default for anything else. */
    public static EnergyUnit of(String name) {
        for (EnergyUnit u : values()) if (u.name().equalsIgnoreCase(name)) return u;
        return DEFAULT;
    }
}
