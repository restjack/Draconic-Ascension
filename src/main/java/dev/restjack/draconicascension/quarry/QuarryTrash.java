package dev.restjack.draconicascension.quarry;

import java.util.List;

/**
 * #580: the Filter module's Trash switch, plain Java (unit tested). The Filter could already destroy drops (its Void
 * boxes, copied from a Laser Drill), so Trash is its clear "junk away" mode rather than a new module: switched on (on
 * the Modules page, off on a new quarry), the usual junk blocks below are destroyed instead of stored, with no drill
 * needed. A Filter box that names a drop still decides for it (a box set to Chest keeps cobblestone, for example).
 * <p>
 * Restore needs dirt and stone from the storage ({@link QuarryRestoreSettings#haveGroup}), so while the Restore module
 * is on, Trash never destroys dirt, grass, stone, cobblestone, deepslate or cobbled deepslate. Everything the Filter
 * destroys (its Void boxes and Trash) counts as "trashed" on the Jobs card.
 */
public final class QuarryTrash {
    private QuarryTrash() {}

    private static final String MC = "minecraft:";
    /** The junk Trash destroys: what the quarry digs out of the usual stone and soil (without Silk Touch). */
    public static final List<String> LIST = List.of(MC + "cobblestone", MC + "cobbled_deepslate", MC + "dirt", MC + "gravel",
            MC + "diorite", MC + "andesite", MC + "granite", MC + "tuff", MC + "netherrack");

    /** Does Trash destroy item {@code id}: on the list, and not dirt or stone the Restore module needs ({@code restoreOn}). */
    public static boolean trashes(String id, boolean restoreOn) {
        if (!LIST.contains(id)) return false;
        return !(restoreOn && kept(id));
    }

    /** Dirt or stone (the blocks Restore puts back), kept while Restore is on. */
    public static boolean kept(String id) {
        return QuarryRestoreSettings.haveGroup(id) >= 0;
    }

    /** The items on {@link #LIST} Restore keeps (for the screen's note), in list order. */
    public static List<String> keptForRestore() {
        return LIST.stream().filter(QuarryTrash::kept).toList();
    }
}
