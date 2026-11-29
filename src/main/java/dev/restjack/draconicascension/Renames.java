package dev.restjack.draconicascension;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The one rename table: every id Draconic Ascension ever renamed, old path -> new path (both in our namespace). It drives
 * the registry aliases (so placed blocks, items in chests and inventories, and their data load as the new id) and the
 * legacy-namespace aliases ({@link DraconicAscension#aliasRenamed}, {@link DraconicAscension#aliasFrom}).
 * Plain Java on purpose (no Minecraft classes), so unit tests can load it. Every future rename is one line here. Keep the lines
 * forever: a world saved with an old id needs them to load it.
 * <p>
 * Chains are fine (rift_gate -> basic_rift_crystal -> drake_rift_crystal): {@link #current} follows them, and every
 * alias points straight at the final id.
 * <p>
 * No tier is stored as a string: blocks carry their tier in the id, tiles and item data store it as an int (0 = Drake),
 * so the Basic -> Drake rename needs no data conversion (checked 2026-11-29: no blockstate property, NBT or data
 * component holds a tier word; clipboards and the Link Card store the int too).
 */
public final class Renames {
    private Renames() {}

    private static final Map<String, String> TABLE = new LinkedHashMap<>();

    static {
        // DA 1.4.0 test builds (2026-11-28): Rift rework
        put("rift_gate", "basic_rift_crystal");
        put("rift_relay", "rift_meter");
        put("rift_alarm", "rift_meter");
        put("rift_cell", "wyvern_compact_energy_core"); // a placed Cell loads as an empty Wyvern core
        put("rift_binding_card", "rift_link_card");
        put("dimensional_binding_card", "rift_link_card");
        // DA 1.6.0 (2026-11-29): the lowest tier is Drake, not Basic (ladder Drake -> Wyvern -> Draconic -> Chaotic)
        for (String family : new String[]{"field_crystal", "ward_crystal", "rift_crystal", "rift_charger", "solar_crystal"})
            put("basic_" + family, "drake_" + family);
    }

    private static void put(String oldPath, String newPath) {
        if (TABLE.put(oldPath, newPath) != null) throw new IllegalStateException("Rename listed twice: " + oldPath);
    }

    /** The id a (possibly old) path has today: follows the table until it reaches a name that was never renamed. */
    public static String current(String path) {
        String p = path;
        for (int i = 0; i < 32 && TABLE.containsKey(p); i++) p = TABLE.get(p);
        return p;
    }

    /** Every old path that now means {@code currentPath} (direct and chained), oldest first. Empty if never renamed. */
    public static List<String> oldNames(String currentPath) {
        List<String> out = new ArrayList<>();
        for (String old : TABLE.keySet()) if (current(old).equals(currentPath)) out.add(old);
        return out;
    }

    /** The whole table, read-only (old path -> its direct new path). */
    public static Map<String, String> table() {
        return Collections.unmodifiableMap(TABLE);
    }
}
