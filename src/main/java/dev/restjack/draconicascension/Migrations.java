package dev.restjack.draconicascension;

import dev.restjack.draconicascension.deco.DecoIds;
import dev.restjack.draconicascension.ui.MessageStyle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Load migrations for what {@link Renames} does not cover (#145): a block, slot or setting that goes away loads as its new
 * form, and nothing in an old save is lost. Plain Java (no Minecraft classes) so unit tests can load it; the world side is
 * {@link LoadMigrations}. How to use it, with the test template and the tier rule: {@code docs/ui/MIGRATIONS.md}.
 * <ul>
 *   <li><b>Only the id changes</b>: a line in {@link Renames}, not here.</li>
 *   <li><b>Block to block + state</b> (no block entity): a line in {@link #BLOCKS}. The old id stays registered as a hidden
 *       block of the new block's class, and {@link LoadMigrations} swaps it for the new block when its chunk loads.</li>
 *   <li><b>Block with a block entity into another block with a block entity</b> (#107, Rift Meter into the Monitor): a
 *       line in {@link #HANDOVERS}. The old block and tile stay registered, hidden; {@link LoadMigrations} swaps the block
 *       when its chunk loads and the old tile hands its data to the new one ({@link LoadMigrations.HandsOver},
 *       {@link LoadMigrations.TakesOver}). The old item id becomes an alias of the new item (item register only).</li>
 *   <li><b>Block with a block entity</b>: a {@link Renames} line plus the new tile's own load code (see
 *       {@code CompactCoreTile.adoptLegacy} for the Rift Cell). When the old <i>item</i> must keep a mode that its
 *       data can't tell (a fresh item has no data): a line in {@link #MERGES} instead (#128).</li>
 *   <li><b>Setting to setting</b>: {@link #setting} in the tile's read code.</li>
 *   <li><b>Removed slot</b>: {@link #rehome} (world side: {@link LoadMigrations#moveOrDrop}) in the tile's read code.</li>
 *   <li><b>New lower tier</b>: saved tier ints never change meaning; see {@link #tierOf}.</li>
 *   <li><b>Client setting moved to another section</b> (#130, the Vault's message switches to {@code [screens]}): a
 *       plain mapping here ({@link #vaultMessages}); the config class moves it once and resets the old keys.</li>
 *   <li><b>Saved keys of a removed feature</b> in world data (e.g. the Rift channel log, #93): a line in
 *       {@link #DROPPED}; the data's own load step removes them ({@link #dropped}).</li>
 * </ul>
 * Keep every line forever: a world saved before the change needs it to load.
 */
public final class Migrations {
    private Migrations() {}

    /**
     * A removed block's new form: the block {@code to} (a path in our namespace, or a full id) with these state values.
     * Other state values of the old block that the new one also has (facing, waterlogged, ...) are kept.
     */
    public record BlockMove(String to, Map<String, String> state) {}

    private static final Map<String, BlockMove> BLOCKS = new LinkedHashMap<>();

    /**
     * A block with a block entity merged into another block of the same tile type, in a mode (#128). The old block id
     * becomes a registry alias of {@code to} (block register only), so a placed block keeps its tile and every saved
     * value; the tile's load code spots the old data and sets {@code mode}. The old item stays registered, hidden, and
     * places {@code to} in {@code mode} (a fresh item carries no data to tell the mode by).
     */
    public record Merge(String to, String mode) {}

    private static final Map<String, Merge> MERGES = new LinkedHashMap<>();

    /**
     * Blocks with a block entity that load as another block with a block entity (#107): old path to new path. Each is also
     * a {@link #BLOCKS} line (no state values), so it is hidden and the chunk-load swap finds it.
     */
    private static final Map<String, String> HANDOVERS = new LinkedHashMap<>();

    /** Saved keys of a removed feature, by the data they sit in (#93). Dropped on load; nothing reads them again. */
    private static final Map<String, List<String>> DROPPED = new LinkedHashMap<>();

    static {
        // Phase 2 removals (#65) add their lines here.

        // #129: the inverted lights are the plain light with a redstone mode (mode names: RedstoneControl.LIGHT)
        for (String t : DecoIds.LIGHT_TIERS) {
            var id = t.equals(DecoIds.RAINBOW) ? DecoIds.rainbowIds() : DecoIds.ids(t);
            block(id.get("inv_light"), id.get("light"), "mode=with_signal");
            if (id.containsKey("inv_lamp")) block(id.get("inv_lamp"), id.get("lamp"), "mode=without_signal");
        }

        // #128: the Creative Rift Void Crystal is the Creative Rift Crystal in Void mode
        merge("creative_rift_void_crystal", "creative_rift_crystal", "void");

        // #93: the channel log is off every screen (owner); a saved channel's old "log" lines are dropped on load.
        // Who changed what goes to the server log instead, behind [auditLog] riftChannels (AuditLog).
        drop("rift_channel", "log");

        // #107: the Rift Meter merged into the Monitor (the Core Monitor block): a placed Meter becomes a Monitor set to its
        // channel (its tile hands over channel, alarms, redstone and owner); its item id is an alias of the Monitor item
        handover("rift_meter", "core_monitor");

        // #95: the Rift Crystal's chat alerts are gone (the Rift Meter gets chat later, #96); the players' alert mutes
        // in the Rift data file are dropped on load (RiftData step 3)
        drop("rift_data", "mutes");
    }

    static void drop(String data, String... keys) {
        List<String> l = DROPPED.computeIfAbsent(data, k -> new ArrayList<>());
        for (String k : keys) {
            if (l.contains(k)) throw new IllegalStateException("Dropped twice: " + data + "." + k);
            l.add(k);
        }
    }

    /**
     * The saved keys a removed feature left in {@code data} (e.g. "rift_channel"): the data's own load step removes them,
     * so they are not written again. Empty when nothing was dropped.
     */
    public static List<String> dropped(String data) {
        return List.copyOf(DROPPED.getOrDefault(data, List.of()));
    }

    /** Adds a handover line (#107): {@code oldPath} (a block with a tile) loads as {@code newPath}, its tile's data handed over. */
    static void handover(String oldPath, String newPath) {
        block(oldPath, newPath);
        if (HANDOVERS.put(oldPath, newPath) != null) throw new IllegalStateException("Handover listed twice: " + oldPath);
    }

    /** Every handover, read-only (old path -> new path). */
    public static Map<String, String> handovers() {
        return Collections.unmodifiableMap(HANDOVERS);
    }

    /** Every old path handed over to {@code currentPath} (for its item register alias). */
    public static List<String> handedOverInto(String currentPath) {
        List<String> out = new ArrayList<>();
        for (var e : HANDOVERS.entrySet()) if (e.getValue().equals(currentPath)) out.add(e.getKey());
        return out;
    }

    static void merge(String oldPath, String newPath, String mode) {
        if (Renames.table().containsKey(oldPath) || BLOCKS.containsKey(oldPath)) throw new IllegalStateException("Already moved: " + oldPath);
        if (MERGES.put(oldPath, new Merge(newPath, mode)) != null) throw new IllegalStateException("Merge listed twice: " + oldPath);
    }

    /** The merge of an old block id (a path in our namespace), or null. */
    public static Merge merge(String oldPath) {
        return MERGES.get(oldPath);
    }

    /** Every merge, read-only (old path -> new block and mode). */
    public static Map<String, Merge> merges() {
        return Collections.unmodifiableMap(MERGES);
    }

    /** Every old path merged into {@code currentPath} (for its block register alias). */
    public static List<String> mergedInto(String currentPath) {
        List<String> out = new ArrayList<>();
        for (var e : MERGES.entrySet()) if (e.getValue().to().equals(currentPath)) out.add(e.getKey());
        return out;
    }

    /** Adds a line: {@code oldPath} loads as {@code newPath} with {@code state} values written as "name=value". */
    static void block(String oldPath, String newPath, String... state) {
        if (Renames.table().containsKey(oldPath)) throw new IllegalStateException("Already a plain rename in Renames: " + oldPath);
        if (BLOCKS.put(oldPath, new BlockMove(newPath, parseState(state))) != null) throw new IllegalStateException("Block move listed twice: " + oldPath);
    }

    /** The new form of a removed block (a path in our namespace), or null if it never moved. */
    public static BlockMove block(String oldPath) {
        return BLOCKS.get(oldPath);
    }

    /**
     * True for an old id that is only kept so old saves load (a moved block and its item, a merged block's item): no creative tab, no recipe,
     * no JEI entry or Information page. #542: so is a retired quarry module's item
     * ({@link dev.restjack.draconicascension.quarry.QuarryModules#retiredItem}).
     */
    public static boolean hidden(String path) {
        return BLOCKS.containsKey(path) || MERGES.containsKey(path) || dev.restjack.draconicascension.quarry.QuarryModules.retiredItem(path);
    }

    /** Every block move, read-only (old path -> new form). */
    public static Map<String, BlockMove> blocks() {
        return Collections.unmodifiableMap(BLOCKS);
    }

    /** "name=value" pairs as a map, in order. Throws on a malformed pair so a bad line fails the unit test. */
    public static Map<String, String> parseState(String... pairs) {
        Map<String, String> out = new LinkedHashMap<>();
        for (String p : pairs) {
            int eq = p.indexOf('=');
            if (eq <= 0 || eq == p.length() - 1) throw new IllegalArgumentException("Not name=value: " + p);
            if (out.put(p.substring(0, eq), p.substring(eq + 1)) != null) throw new IllegalArgumentException("Set twice: " + p);
        }
        return Collections.unmodifiableMap(out);
    }

    /**
     * A saved setting whose old value may be gone: {@code pairs} are old, new, old, new, ... Values not listed keep their
     * number if they are still valid ({@code 0 <= saved < count}), anything else becomes {@code fallback}.
     * Example: a Sensor watch list that drops "energy level" (5): {@code setting(saved, 6, WATCH_DEFAULT, 5, WATCH_DEFAULT)}.
     */
    public static int setting(int saved, int count, int fallback, int... pairs) {
        if (pairs.length % 2 != 0) throw new IllegalArgumentException("pairs must be old, new, old, new, ...");
        for (int i = 0; i < pairs.length; i += 2) if (pairs[i] == saved) return pairs[i + 1];
        return saved >= 0 && saved < count ? saved : fallback;
    }

    /**
     * Items from a removed slot: each is offered to {@code insert} (puts it in the kept slots, returns what did not fit).
     * Returns everything that did not fit, for the caller to drop. Nothing is thrown away here.
     */
    public static <T> List<T> rehome(List<T> removed, UnaryOperator<T> insert, Predicate<T> isEmpty) {
        List<T> left = new ArrayList<>();
        for (T stack : removed) {
            if (isEmpty.test(stack)) continue;
            T rest = insert.apply(stack);
            if (!isEmpty.test(rest)) left.add(rest);
        }
        return left;
    }

    /**
     * New lower tier without renumbering. A ladder whose saved ints did not start at Drake (0 Drake, 1 Wyvern,
     * 2 Draconic, 3 Chaotic) keeps every saved int's meaning and gives a new tier the next free int. {@code codeToTier}
     * lists, per saved int, the DA tier it means. Example, a Wyvern-based ladder that gains Drake:
     * {@code tierOf(saved, 1, 2, 3, 0)}: 0 stays Wyvern, 1 Draconic, 2 Chaotic, and Drake is saved as 3.
     * An int outside the list (a broken save) reads as what 0 means, the tier the ladder always had.
     */
    public static int tierOf(int saved, int... codeToTier) {
        return saved >= 0 && saved < codeToTier.length ? codeToTier[saved] : codeToTier[0];
    }

    /** The reverse of {@link #tierOf}: the int to save for a DA tier, or -1 if the ladder has no such tier. */
    public static int codeOf(int tier, int... codeToTier) {
        for (int i = 0; i < codeToTier.length; i++) if (codeToTier[i] == tier) return i;
        return -1;
    }

    /**
     * #130: the Rift Vault's own "Status line" and "Pop-up hints" switches ({@code [riftVault] statusLine, popupHints} in
     * the client file) became the DA-wide {@code [screens] messages}. The style an old pair meant, or null when the pair
     * is at its defaults (line off, pop-ups on), so there is nothing to move. The style is what the old screen showed:
     * each one showed when its switch was on or the other's was off (so both off showed both).
     */
    public static MessageStyle vaultMessages(boolean statusLine, boolean popupHints) {
        if (!statusLine && popupHints) return null;
        return MessageStyle.of(statusLine || !popupHints, popupHints || !statusLine);
    }
}
