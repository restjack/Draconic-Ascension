package dev.restjack.draconicascension.weave;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * #318: Weave design cards and the Crystal Binder's saved designs, in plain Java so the rules can be unit-tested. A card
 * or a list entry is a design tag ({@link WeaveDesigns#copyDesign}) as it is, plus its name ({@link #NAME}). Every key of the
 * design stays, so a version 2 design keeps the player's facing ({@code pf}, #319) and a version 1 design (no
 * {@code pf}) still pastes to the same world sides.
 * <p>
 * The game side wraps its tags in {@link Data}; the tests use a map.
 */
public final class WeaveDesignCard {
    private WeaveDesignCard() {}

    /** Longest design name. */
    public static final int NAME_MAX = 24;
    /** Most designs on one Binder. */
    public static final int LIST_MAX = 8;
    /** The design's name on a card or list entry. */
    public static final String NAME = "dn";

    /** The keys of a design tag this class reads (the rest it copies as they are). */
    private static final String VERSION = "v", NETWORK = "n";

    /** A design tag, as much as these rules need of it. {@link #copy} is a deep copy. */
    public interface Data {
        boolean has(String key);

        String str(String key, String def);

        int num(String key, int def);

        void putStr(String key, String value);

        void remove(String key);

        Data copy();
    }

    /** What a list change did; the lang key is {@code msg.draconicascension.weave.list.<key>}. */
    public enum Result {
        ADDED("added"), REPLACED("replaced"), RENAMED("renamed"), DELETED("deleted"), FULL("full"), TAKEN("taken"), NO_NAME("no_name"), GONE("gone");

        public final String key;

        Result(String key) {
            this.key = key;
        }

        public boolean ok() {
            return this == ADDED || this == REPLACED || this == RENAMED || this == DELETED;
        }
    }

    /** A typed name made safe: no control or formatting characters, trimmed, at most {@link #NAME_MAX} characters. */
    public static String cleanName(@Nullable String raw) {
        if (raw == null) return "";
        StringBuilder b = new StringBuilder();
        int[] cps = raw.codePoints().toArray();
        for (int i = 0; i < cps.length; i++) {
            if (cps[i] == '\u00a7') i++; // a formatting code: the sign and its letter
            else if (!Character.isISOControl(cps[i])) b.appendCodePoint(cps[i]);
        }
        String s = b.toString().strip();
        return s.length() > NAME_MAX ? s.substring(0, NAME_MAX).strip() : s;
    }

    /** The name a design shows: its own name, else its network name, else "" (the screen then names the block). */
    public static String shownName(Data d) {
        String n = d.str(NAME, "");
        return n.isEmpty() ? d.str(NETWORK, "") : n;
    }

    /** Can this version of the mod paste {@code d}? A design from a newer version (a higher {@code v}) is refused. */
    public static boolean readable(Data d) {
        return d.num(VERSION, 1) <= WeaveDesign.VERSION;
    }

    /** {@code design} as a card's (or a list entry's) data: a copy with every key, under {@code name} (cleaned; empty: none). */
    public static Data toCard(Data design, String name) {
        Data c = design.copy();
        String n = cleanName(name);
        if (n.isEmpty()) c.remove(NAME);
        else c.putStr(NAME, n);
        return c;
    }

    /** The design on a card, ready to paste or to keep: a copy, name included. Null when the card is blank. */
    public static @Nullable Data fromCard(@Nullable Data card) {
        return card == null || !card.has(VERSION) ? null : card.copy();
    }

    /** The name for a design saved with {@code typed}: the typed name, else the design's network name, else "Design N". */
    public static String nameFor(String typed, Data design, List<? extends Data> list) {
        String n = cleanName(typed);
        if (!n.isEmpty()) return n;
        n = cleanName(design.str(NETWORK, ""));
        if (!n.isEmpty()) return n;
        for (int k = 1; ; k++) {
            String d = "Design " + k;
            if (indexOf(list, d) < 0) return d;
        }
    }

    /** The row named {@code name} (any case), or -1. */
    public static int indexOf(List<? extends Data> list, String name) {
        String key = name.toLowerCase(Locale.ROOT);
        for (int i = 0; i < list.size(); i++) if (list.get(i).str(NAME, "").toLowerCase(Locale.ROOT).equals(key)) return i;
        return -1;
    }

    /** Saves {@code design} under {@code name} (already {@link #nameFor}): a design of that name is replaced, else it is added at the end. */
    public static <D extends Data> Result save(List<D> list, D design, String name) {
        int at = indexOf(list, name);
        @SuppressWarnings("unchecked") D entry = (D) toCard(design, name);
        if (at >= 0) {
            list.set(at, entry);
            return Result.REPLACED;
        }
        if (list.size() >= LIST_MAX) return Result.FULL;
        list.add(entry);
        return Result.ADDED;
    }

    /** Is row {@code i} still the one the screen showed as {@code expect}? */
    public static boolean same(List<? extends Data> list, int i, String expect) {
        return i >= 0 && i < list.size() && list.get(i).str(NAME, "").equals(expect);
    }

    /** Renames row {@code i} (shown as {@code expect}) to {@code name}; refused when another row has that name. */
    public static Result rename(List<? extends Data> list, int i, String expect, String name) {
        if (!same(list, i, expect)) return Result.GONE;
        String n = cleanName(name);
        if (n.isEmpty()) return Result.NO_NAME;
        int other = indexOf(list, n);
        if (other >= 0 && other != i) return Result.TAKEN;
        list.get(i).putStr(NAME, n);
        return Result.RENAMED;
    }

    /** Deletes row {@code i} (shown as {@code expect}). */
    public static Result delete(List<? extends Data> list, int i, String expect) {
        if (!same(list, i, expect)) return Result.GONE;
        list.remove(i);
        return Result.DELETED;
    }
}
