package dev.restjack.draconicascension.ui;

import java.util.List;
import java.util.function.BiFunction;

/**
 * Settings on a broken block's item (#106): every DA block that has settings keeps them on its item the same way, and
 * its item tooltip shows them in one line, "Saved settings: 3x3x3 box · 2 filter entries" (aqua), or "Saved settings:
 * back when placed" when the block has no short summary. The line sits after the block's stats and before its key
 * hints (STYLE-GUIDE section 3, "Saved settings").
 * <p>
 * The way the settings travel (one pattern for every block):
 * <ul>
 *     <li>The tile keeps {@code saveToItem() == false} and writes its settings into its own item data component in
 *     {@code collectImplicitComponents}, <b>only when they differ from a fresh block</b> (so untouched blocks still
 *     stack), and reads them back in {@code applyImplicitComponents}.</li>
 *     <li>The block's loot table copies that component ({@code minecraft:copy_components}, source block_entity), so a
 *     pickaxe, an explosion that drops it and the wrench ({@code Dismantle}) all give the same item.</li>
 *     <li>A tier item made by fusion takes the component from the item it was made from ({@code IFusionDataTransfer}).</li>
 *     <li>The owner never travels: whoever places it owns it. Positions of other blocks (links, picked machines) do not
 *     travel either: they mean nothing at the new place.</li>
 *     <li>Brandon's Core blocks ported from DE (Fusion Conductor) keep theirs the Brandon's Core way instead:
 *     {@code DataFlags.SAVE_BOTH} on each setting, read back when placed.</li>
 * </ul>
 * Plain Java (no Minecraft classes), like {@link KeyHints}: {@link #line} takes the caller's translate function, e.g.
 * {@code SavedSettings.line((k, a) -> Component.translatable(k, a), parts).withStyle(ChatFormatting.AQUA)}.
 */
public final class SavedSettings {
    private SavedSettings() {}

    /** "Saved settings: %s", the summary after it. */
    public static final String LINE = "ui.draconicascension.saved_settings";
    /** "Saved settings: back when placed", for a block with no short summary. */
    public static final String PLAIN = "ui.draconicascension.saved_settings.plain";
    /** "%s · %s": two summary parts in a row. */
    public static final String AND = "ui.draconicascension.saved_settings.and";
    /** Between summary parts, as {@link #AND} writes it in English. */
    public static final String SEPARATOR = " · ";

    /** A summary part: a lang key and its arguments ("%s filter entries", 2). */
    public record Part(String key, Object... args) {}

    public static Part part(String key, Object... args) {
        return new Part(key, args);
    }

    /**
     * The one tooltip line. No parts: the {@link #PLAIN} line. Parts: {@link #LINE} with the parts joined by
     * {@link #AND}, in the order given. {@code translatable} makes a text from a lang key and its arguments.
     */
    public static <T> T line(BiFunction<String, Object[], T> translatable, List<Part> parts) {
        if (parts.isEmpty()) return translatable.apply(PLAIN, new Object[0]);
        T joined = null;
        for (int i = parts.size() - 1; i >= 0; i--) {
            T one = translatable.apply(parts.get(i).key(), parts.get(i).args());
            joined = joined == null ? one : translatable.apply(AND, new Object[]{one, joined});
        }
        return translatable.apply(LINE, new Object[]{joined});
    }

    public static <T> T line(BiFunction<String, Object[], T> translatable, Part... parts) {
        return line(translatable, List.of(parts));
    }
}
