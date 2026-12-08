package dev.restjack.draconicascension.compat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Old shown names that still find an item in JEI's search (#137): a renamed item (#113, #119, #124, #131) and the
 * item that took over a removed one (#128, #129, #107). They are JEI search aliases: the old name finds the new item, and
 * JEI's tooltip can list them under "Search Aliases". The creative tab's own search does not see them.
 * <p>
 * Text is lang key {@code jei.draconicascension.alias.<name>} (JEI translates it). One alias per family covers every
 * tier (the old name without the tier word).
 * <p>
 * For a while only: keep them for two releases after the renames ship, then empty the two maps and remove the lang
 * lines (nothing in a save depends on them). Plain Java (no JEI or Minecraft types) so {@code OldNamesTest} can check
 * the keys.
 */
public final class OldNames {
    private OldNames() {}

    public static final String KEY = "jei.draconicascension.alias.";

    /** By exact item id path. */
    private static final Map<String, List<String>> PATHS = new LinkedHashMap<>();
    /** By family ({@link JeiInfo#family}): every tier of it. */
    private static final Map<String, List<String>> FAMILIES = new LinkedHashMap<>();

    static {
        FAMILIES.put("crystal_catalyst", List.of("crystal_catalyst"));          // #113: Crystal Network Monitor
        FAMILIES.put("chaos_feeder", List.of("chaos_feeder"));                  // #119: Chaos Planter Feeder
        FAMILIES.put("rift_terminal", List.of("rift_terminal"));                // #119: Vault Terminal
        FAMILIES.put("dislocator_pedestal", List.of("dislocator_pedestal"));    // #124: Portal Pedestal
        FAMILIES.put("dislocator_tablet", List.of("dislocator_tablet", "draconic_tablet")); // #124: Portal Tablet
        FAMILIES.put("rift_tablet", List.of("rift_tablet"));                    // #131: Vault Tablet
        FAMILIES.put("rift_colour_key", List.of("rift_colour_key"));            // #131: Vault Colour Key
        FAMILIES.put("crystal_light", List.of("inverted_crystal_light"));       // #129: the inverted light is a redstone mode
        FAMILIES.put("rift_lamp", List.of("inverted_rift_lamp"));               // #129: the inverted lamp is a redstone mode
        PATHS.put("creative_rift_crystal", List.of("creative_rift_void_crystal")); // #128: Void is a mode of the Creative Rift Crystal
        PATHS.put("core_monitor", List.of("core_monitor", "rift_meter"));          // #107: Monitor (the Rift Meter merged in)
    }

    /** Lang keys of the old names that find item id path {@code path}; empty for most items. */
    public static List<String> keys(String path) {
        List<String> out = new ArrayList<>();
        for (String s : PATHS.getOrDefault(path, List.of())) out.add(KEY + s);
        String family = JeiInfo.family(path);
        if (family != null) for (String s : FAMILIES.getOrDefault(family, List.of())) out.add(KEY + s);
        return out;
    }

    /** Every alias lang key, for the test. */
    public static List<String> allKeys() {
        List<String> out = new ArrayList<>();
        for (List<String> l : PATHS.values()) for (String s : l) out.add(KEY + s);
        for (List<String> l : FAMILIES.values()) for (String s : l) out.add(KEY + s);
        return out;
    }
}
