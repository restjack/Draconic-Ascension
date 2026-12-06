package dev.restjack.draconicascension.vault.client;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The vault screen's link to JEI's search field (run 2f), with no JEI types here: JEI is optional, and only
 * {@code compat.DAJeiVault} (loaded by JEI itself) fills these in once JEI's runtime is up. Without JEI both stay null
 * and the screen's search works on its own.
 */
public final class VaultJeiBridge {
    private VaultJeiBridge() {}

    /** JEI's current search text, or null without JEI. */
    public static volatile Supplier<String> getFilter;
    /** Sets JEI's search text, or null without JEI. */
    public static volatile Consumer<String> setFilter;
    /** Debug: JEI's view of a screen (its box, exclusion areas, filter), or null without JEI. */
    public static volatile java.util.function.Function<Object, String> describe;

    static String jeiText() {
        try {
            Supplier<String> g = getFilter;
            return g == null ? null : g.get();
        } catch (RuntimeException e) {
            return null;
        }
    }

    static void setJei(String text) {
        try {
            Consumer<String> s = setFilter;
            if (s != null) s.accept(text == null ? "" : text);
        } catch (RuntimeException ignored) {
            // JEI not ready: the vault's own search still works
        }
    }

    /**
     * Two-way sync, pure (unit-tested): given what each side shows now and what both showed after the last sync, the
     * text both should show, or null when nothing changed. A change on the vault's side wins a tie (the player is
     * typing there).
     */
    public static String sync(String vault, String jei, String last) {
        String v = vault == null ? "" : vault, j = jei == null ? "" : jei, l = last == null ? "" : last;
        if (!v.equals(l)) return v;
        if (!j.equals(l)) return j;
        return null;
    }
}
