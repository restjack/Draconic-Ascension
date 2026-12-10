package dev.restjack.draconicascension.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.ToIntFunction;

/**
 * The item count on a slot (#236, #237, #277), for container screens with flat slots (Rift Vault, Rift Charger). Call
 * {@link #draw} from the screen's {@code renderSlotContents} in place of the vanilla count.
 * <ul>
 *     <li>#277: vanilla's look on both themes: white text with vanilla's own dark shadow, 1 px right and 1 px down. It
 *     reads over dark items (coal) on the light theme too. This replaces #237's dark text on the light theme and #236's
 *     straight-down shadow.</li>
 *     <li>#277: a count takes at most {@link #ROOM} px with the shadow, so the counts of two slots side by side keep a
 *     1 px gap ({@link #gap}). So 100-999 show cut short as ".1k" to ".9k" (256 shows ".2k"), and from 1,000 "1k",
 *     "85k", ".6M" ({@link NumberFormat#slotCount}), never rounded up. This replaces #236's "0-999 in full". The
 *     tooltip has the exact number.</li>
 * </ul>
 * Client only, but {@link #text} and {@link #gap} are plain logic for tests.
 */
public final class SlotCount {
    private SlotCount() {}

    /** Slot pitch: slots side by side are 18 px apart. */
    public static final int PITCH = 18;
    /**
     * Widest count, as the font measures it (the glyphs plus 1 px after each, which the shadow fills). 17 keeps a 1 px
     * gap to the next count; "999" is 18 px, so 100-999 show as ".1k" to ".9k". 16 would push every 10k-99k count
     * ("85k" is 17 px) to ".08M".
     */
    public static final int ROOM = 17;
    /** Count colour on both themes: Minecraft's white. The shadow is vanilla's own (a dark grey of the text colour). */
    public static final int INK = 0xFFFFFFFF;
    /** Vanilla's shadow offset: 1 px right and 1 px down. */
    public static final int SHADOW_DX = 1, SHADOW_DY = 1;

    /** The count's text, or null when nothing shows (a stack of 1). */
    public static @Nullable String text(long count, ToIntFunction<String> width) {
        return count == 1 ? null : NumberFormat.slotCount(count, width, ROOM);
    }

    /**
     * The clear px between a count {@code w} wide and the count of the slot left of it, both right-aligned as Minecraft
     * draws them (the text ends at the slot's x + 17; the shadow, {@link #SHADOW_DX} to the right, fills the 1 px after
     * the last glyph).
     */
    public static int gap(int w) {
        return PITCH + 1 - SHADOW_DX - w;
    }

    /** The font vanilla draws {@code stack}'s count with: the item's own count font, else {@code fallback}. */
    public static Font font(ItemStack stack, Font fallback) {
        Font f = net.neoforged.neoforge.client.extensions.common.IClientItemExtensions.of(stack).getFont(stack,
                net.neoforged.neoforge.client.extensions.common.IClientItemExtensions.FontContext.ITEM_COUNT);
        return f != null ? f : fallback;
    }

    /**
     * Draws {@code stack}'s count at the slot whose top left is ({@code x}, {@code y}). {@code countText}: the text a
     * caller already chose (vanilla's drag-split count), else the stack's own count is used.
     */
    public static void draw(GuiGraphicsExtractor g, Font font, ItemStack stack, int x, int y, @Nullable String countText) {
        if (stack.isEmpty()) return;
        String s = countText != null ? countText : text(stack.getCount(), font::width);
        if (s == null || s.isEmpty()) return;
        // vanilla's look on both themes (#277); a coloured count (vanilla's yellow drag limit) keeps its colour
        g.text(font, s, x + 17 - font.width(s), y + 9, INK, true);
    }
}
