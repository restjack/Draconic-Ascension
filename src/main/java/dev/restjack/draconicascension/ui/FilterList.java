package dev.restjack.draconicascension.ui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * The shared filter list (#120): one typed syntax, one matching rule and one Allow / Deny switch for every DA block
 * with a filter. The screen side is {@link FilterEditor}.
 * <p>
 * Entries, as saved (strings, so old saves load as they are):
 * <ul>
 *     <li>{@code minecraft:cobblestone}: one item ({@link Kind#ITEM}). Typed {@code stone} means {@code minecraft:stone}.</li>
 *     <li>{@code @create}: every item of a mod ({@link Kind#MOD}).</li>
 *     <li>{@code #c:ores}: every item with a tag ({@link Kind#TAG}). Typed {@code #ores} means {@code #c:ores} (the Rift
 *     Vault's rule).</li>
 *     <li>World filters (the Sensor) use kind prefixes: {@code p:Name} a player, {@code e:minecraft:zombie} a mob,
 *     {@code i:minecraft:stone} a dropped item.</li>
 * </ul>
 * Each block says which kinds it takes with a {@link Syntax}. Typed text is the fallback: screens add entries from the
 * held item first ({@link #choices}). Plain Java (no Minecraft classes): blocks, the server and unit tests use it.
 */
public final class FilterList {
    private FilterList() {}

    /** Longest typed entry. */
    public static final int MAX_LENGTH = 100;

    /** What an entry stands for. */
    public enum Kind {
        ITEM, MOD, TAG, PLAYER, MOB, DROPPED;

        /** Lang key of "Mod: %s", "Tag: %s", ... ({@link FilterEditor} uses it for entries with no item to name). */
        public String key() {
            return "ui.draconicascension.filter.kind." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** The switch. Saved ints are the block's own; {@link #of} reads the 0 off / 1 allow / 2 deny ints the Magnet saves. */
    public enum Mode {
        OFF, ALLOW, DENY;

        public static Mode of(int saved) {
            return saved == 1 ? ALLOW : saved == 2 ? DENY : OFF;
        }

        public String key() {
            return "ui.draconicascension.filter.mode." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** Which kinds a block takes, and how many entries. */
    public record Syntax(List<Kind> kinds, int max) {
        public boolean takes(Kind k) {
            return kinds.contains(k);
        }

        public Syntax withMax(int m) {
            return new Syntax(kinds, m);
        }
    }

    /** Item filters (Rift Magnet): ids, mods and tags. */
    public static final Syntax ITEMS = new Syntax(List.of(Kind.ITEM, Kind.MOD, Kind.TAG), 32);
    /** Only mods and tags (the Rift Vault's chips; its items go in boxes). */
    public static final Syntax MODS_AND_TAGS = new Syntax(List.of(Kind.MOD, Kind.TAG), 8);
    /** World filters (Sensor): players, mobs and dropped items. */
    public static final Syntax WORLD = new Syntax(List.of(Kind.PLAYER, Kind.MOB, Kind.DROPPED), 16);

    /** Why typed text is not an entry. */
    public enum Problem {
        /** Nothing typed. */
        EMPTY,
        /** Longer than {@link #MAX_LENGTH} (or the block's own limit). */
        TOO_LONG,
        /** A valid entry of a kind this block does not take (an item id in the Vault's tag box). */
        NOT_HERE,
        /** Not an entry at all. */
        BAD;

        public String key() {
            return "ui.draconicascension.filter.problem." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** The cleaned entry, or why there is none. */
    public record Parsed(String entry, Problem problem) {
        public boolean ok() {
            return entry != null;
        }

        static Parsed of(String e) {
            return new Parsed(e, null);
        }

        static Parsed no(Problem p) {
            return new Parsed(null, p);
        }
    }

    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern PATH = Pattern.compile("[a-z0-9_./-]+");
    private static final Pattern PLAYER = Pattern.compile("[A-Za-z0-9_]{1,16}");

    /** Typed text as an entry; ids are looked up only for world filters (see the other {@code parse}). */
    public static Parsed parse(String raw, Syntax syntax) {
        return parse(raw, syntax, id -> false, id -> false);
    }

    /**
     * Typed text as an entry this block takes. For world filters an id without a prefix is a mob when {@code isMob}
     * knows it, else a dropped item when {@code isItem} knows it, and text without a colon is a player name; with a
     * prefix ({@code e:zombie}) the id must be of that kind.
     */
    public static Parsed parse(String raw, Syntax syntax, Predicate<String> isMob, Predicate<String> isItem) {
        if (raw == null || raw.isBlank()) return Parsed.no(Problem.EMPTY);
        String s = raw.strip();
        if (s.length() > MAX_LENGTH) return Parsed.no(Problem.TOO_LONG);
        boolean world = syntax.takes(Kind.PLAYER) || syntax.takes(Kind.MOB) || syntax.takes(Kind.DROPPED);
        String low = s.toLowerCase(Locale.ROOT);
        char first = low.charAt(0);
        if (first == '@' || first == '#') {
            Kind k = first == '@' ? Kind.MOD : Kind.TAG;
            String e = first == '@' ? mod(low.substring(1)) : tag(low.substring(1));
            if (e == null) return Parsed.no(Problem.BAD);
            return syntax.takes(k) ? Parsed.of(e) : Parsed.no(Problem.NOT_HERE);
        }
        if (world) {
            if (low.startsWith("p:")) return player(s.substring(2).strip(), syntax);
            if (low.startsWith("e:")) return worldId(low.substring(2).strip(), Kind.MOB, "e:", isMob, syntax);
            if (low.startsWith("i:")) return worldId(low.substring(2).strip(), Kind.DROPPED, "i:", isItem, syntax);
            if (low.indexOf(':') < 0 && syntax.takes(Kind.PLAYER)) return player(s, syntax);
            String id = id(low);
            if (id == null) return Parsed.no(Problem.BAD);
            if (syntax.takes(Kind.MOB) && isMob.test(id)) return Parsed.of("e:" + id);
            if (syntax.takes(Kind.DROPPED) && isItem.test(id)) return Parsed.of("i:" + id);
            return Parsed.no(Problem.BAD);
        }
        String id = id(low);
        if (id == null) return Parsed.no(Problem.BAD);
        return syntax.takes(Kind.ITEM) ? Parsed.of(id) : Parsed.no(Problem.NOT_HERE);
    }

    private static Parsed player(String name, Syntax syntax) {
        if (!PLAYER.matcher(name).matches()) return Parsed.no(Problem.BAD);
        return syntax.takes(Kind.PLAYER) ? Parsed.of("p:" + name) : Parsed.no(Problem.NOT_HERE);
    }

    private static Parsed worldId(String body, Kind kind, String prefix, Predicate<String> known, Syntax syntax) {
        String id = id(body);
        if (id == null || !known.test(id)) return Parsed.no(Problem.BAD);
        return syntax.takes(kind) ? Parsed.of(prefix + id) : Parsed.no(Problem.NOT_HERE);
    }

    /** {@code namespace:path}; no namespace means {@code minecraft}. Null when not an id. */
    static String id(String s) {
        int colon = s.indexOf(':');
        String ns = colon < 0 ? "minecraft" : s.substring(0, colon), path = s.substring(colon + 1);
        return NAMESPACE.matcher(ns).matches() && PATH.matcher(path).matches() ? ns + ":" + path : null;
    }

    private static String mod(String body) {
        return NAMESPACE.matcher(body).matches() ? "@" + body : null;
    }

    /** {@code #namespace:path}; no namespace means {@code c} (the common tags). */
    private static String tag(String body) {
        if (body.isEmpty()) return null;
        String id = body.indexOf(':') < 0 ? "c:" + body : body;
        int colon = id.indexOf(':');
        String ns = id.substring(0, colon), path = id.substring(colon + 1);
        return NAMESPACE.matcher(ns).matches() && PATH.matcher(path).matches() ? "#" + ns + ":" + path : null;
    }

    /** The kind of a saved entry of a world filter (null for text that is none). */
    public static Kind kind(String entry) {
        return kind(entry, WORLD);
    }

    /**
     * The kind of a saved entry (null for text that is none). Kind prefixes count only when the block takes world
     * kinds, so an item of a mod called {@code e} stays an item on an item filter.
     */
    public static Kind kind(String entry, Syntax syntax) {
        if (entry == null || entry.isEmpty()) return null;
        if (entry.startsWith("@")) return Kind.MOD;
        if (entry.startsWith("#")) return Kind.TAG;
        boolean world = syntax.takes(Kind.PLAYER) || syntax.takes(Kind.MOB) || syntax.takes(Kind.DROPPED);
        if (world && entry.length() > 2 && entry.charAt(1) == ':') {
            switch (entry.charAt(0)) {
                case 'p': return Kind.PLAYER;
                case 'e': return Kind.MOB;
                case 'i': return Kind.DROPPED;
                default: break;
            }
        }
        return Kind.ITEM;
    }

    /** The entry without its {@code @}, {@code #} or kind prefix ("create", "c:ores", "Steve"). */
    public static String value(String entry) {
        return value(entry, WORLD);
    }

    public static String value(String entry, Syntax syntax) {
        Kind k = kind(entry, syntax);
        if (k == null) return "";
        return switch (k) {
            case MOD, TAG -> entry.substring(1);
            case PLAYER, MOB, DROPPED -> entry.substring(2);
            default -> entry;
        };
    }

    // ------------------------------------------------------------------ matching

    /**
     * Is an item on the list: its id is, its mod ({@code @mod}) is, or one of its tags ({@code #tag}) is. {@code hasTag}
     * answers "is this item in tag x" (x without the {@code #}). A longer mod id is a different mod.
     */
    public static boolean matches(Collection<String> entries, String itemId, Predicate<String> hasTag) {
        int colon = itemId.indexOf(':');
        String mod = colon < 0 ? "" : itemId.substring(0, colon);
        for (String e : entries) {
            if (e.startsWith("#")) {
                if (hasTag.test(e.substring(1))) return true;
            } else if (e.startsWith("@")) {
                if (e.substring(1).equals(mod)) return true;
            } else if (e.equals(itemId)) return true;
        }
        return false;
    }

    /** Does the switch let a thing through: Off lets everything, Allow only what is listed, Deny all but that. */
    public static boolean allows(Mode mode, boolean listed) {
        return switch (mode) {
            case ALLOW -> listed;
            case DENY -> !listed;
            default -> true;
        };
    }

    /**
     * World filters: does a thing of this kind ({@link Kind#PLAYER}, {@link Kind#MOB}, {@link Kind#DROPPED}) and key
     * (player name or id) pass? An entry narrows only its own kind: with no entry of that kind everything of it passes.
     * Player names ignore case.
     */
    public static boolean passesByKind(Collection<String> entries, Kind kind, String key) {
        boolean any = false;
        for (String e : entries) {
            if (kind(e) != kind) continue;
            any = true;
            String v = value(e);
            if (kind == Kind.PLAYER ? v.equalsIgnoreCase(key) : v.equals(key)) return true;
        }
        return !any;
    }

    // ------------------------------------------------------------------ editing

    /** What adding an entry did. */
    public enum Added {
        ADDED, ALREADY, FULL;

        public String key() {
            return "ui.draconicascension.filter.added." + name().toLowerCase(Locale.ROOT);
        }
    }

    /** Would {@code entry} go on the list: not when it is already there or the list has {@code max} entries. */
    public static Added check(Collection<String> entries, String entry, int max) {
        if (entries.contains(entry)) return Added.ALREADY;
        return entries.size() >= max ? Added.FULL : Added.ADDED;
    }

    /**
     * The held-item picker: what the held item can add, in this order: the item, its mod, then its tags (sorted).
     * Only kinds the block takes. {@code tags} without the {@code #}. A world filter (Sensor, #118) gets the item as a
     * dropped-item entry ({@code i:id}); {@link FilterEditor.HeldPicker} puts a spawn egg's mob in front.
     */
    public static List<String> choices(String itemId, Iterable<String> tags, Syntax syntax) {
        List<String> out = new ArrayList<>();
        if (itemId == null || itemId.isEmpty()) return out;
        if (syntax.takes(Kind.ITEM)) out.add(itemId);
        if (syntax.takes(Kind.DROPPED)) out.add("i:" + itemId);
        int colon = itemId.indexOf(':');
        if (syntax.takes(Kind.MOD) && colon > 0) out.add("@" + itemId.substring(0, colon));
        if (syntax.takes(Kind.TAG) && tags != null) {
            TreeSet<String> sorted = new TreeSet<>();
            for (String t : tags) if (t != null && !t.isEmpty()) sorted.add(t);
            for (String t : sorted) out.add("#" + t);
        }
        return out;
    }
}
