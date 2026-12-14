package dev.restjack.draconicascension.compat;

import java.util.List;

/**
 * Which JEI Information page an item shows: one page per item family, shared by all its tiers. The family is the item
 * id with "item_" and the tier prefix taken off; the text is lang key {@code jei.draconicascension.info.<family>}.
 * No JEI or Minecraft types, so JeiInfoTest can check every item has a page.
 */
public final class JeiInfo {
    public static final String KEY = "jei.draconicascension.info.";
    private static final List<String> TIERS = List.of("drake_", "wyvern_", "draconic_", "chaotic_", "creative_", "rainbow_");
    private static final List<String> DRAKE_GEAR = List.of("bow", "chestpiece", "pickaxe", "sword");

    /**
     * #380: extra mod names for JEI's "@" search, so "@da" finds DA items as well as "@draconic". JEI matches "@" text
     * anywhere inside the mod name, mod id and these aliases (lower case, spaces removed); "draconicascension" has no
     * "da" in it, so without this "@da" missed DA. Aliases are search-only: JEI does not show them in tooltips.
     */
    public static final List<String> MOD_ALIASES = List.of("da");

    private JeiInfo() {}

    /**
     * The family of item id path {@code path}, or null when it has its own info page (the Fusion Conductor) or none
     * (an old id kept only for old saves, {@link dev.restjack.draconicascension.Migrations#hidden}, #129).
     */
    public static String family(String path) {
        if (path.equals("fusion_conductor") || dev.restjack.draconicascension.Migrations.hidden(path)) return null;
        String p = path.startsWith("item_") ? path.substring(5) : path;
        if (p.startsWith("polished_") || p.startsWith("chiseled_")) p = p.substring(9);
        for (String t : TIERS) if (p.startsWith(t)) { p = p.substring(t.length()); break; }
        if (p.startsWith("quarry_module_")) return "quarry_module"; // #511 part 4b: one page for the quarry's own modules
        if (p.startsWith("stone")) return "deco_stone"; // the decorative building set: polished, bricks, tiles, stairs, slabs
        return DRAKE_GEAR.contains(p) ? "drake_gear" : p;
    }
}
