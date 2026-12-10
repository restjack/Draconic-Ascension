package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.BCConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.ToIntFunction;

/**
 * The item count on a slot (#236, #237), for container screens with flat slots (Rift Vault, Rift Charger). Call
 * {@link #draw} from the screen's {@code renderSlotContents} in place of the vanilla count.
 * <ul>
 *     <li>#236: a count takes at most {@link #ROOM} px, so the counts of two slots side by side keep a 1 px gap
 *     ({@link #gap}); a wider count is cut short ({@link NumberFormat#slotCount}: "85k", ".2k"). The tooltip has the
 *     exact number.</li>
 *     <li>#237: on the light theme the count is the dark text colour with a light shadow, so it reads on the light slot
 *     fill and over dark items. The dark theme keeps Minecraft's white count with its dark shadow.</li>
 * </ul>
 * Client only, but {@link #text} and {@link #gap} are plain logic for tests.
 */
public final class SlotCount {
    private SlotCount() {}

    /** Slot pitch: slots side by side are 18 px apart. */
    public static final int PITCH = 18;
    /**
     * Widest count, as the font measures it (the glyphs plus 1 px after each, which the shadow fills). 17 keeps a 1 px
     * gap to the next count with the shadow; 16 would push every 10k-99k count ("85k" is 17 px) to ".08M".
     */
    public static final int ROOM = 17;
    /** Dark text on the light theme (the flat text colour) and its light shadow. */
    public static final int LIGHT_INK = 0xFF2E3142, LIGHT_SHADOW = 0xFFFAFBFE;

    /** The count's text, or null when nothing shows (a stack of 1). */
    public static @Nullable String text(long count, ToIntFunction<String> width) {
        return count == 1 ? null : NumberFormat.slotCount(count, width, ROOM);
    }

    /**
     * The clear px between a count {@code w} wide and the count of the slot left of it, both right-aligned as Minecraft
     * draws them (the text ends at the slot's x + 17; the shadow fills the 1 px after the last glyph).
     */
    public static int gap(int w) {
        return PITCH - w;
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
        int tx = x + 17 - font.width(s), ty = y + 9;
        if (BCConfig.darkMode || s.indexOf('\u00a7') >= 0) { // a coloured count (vanilla's yellow drag limit) keeps vanilla's look
            g.text(font, s, tx, ty, 0xFFFFFFFF, true);
        } else {
            g.text(font, s, tx + 1, ty + 1, LIGHT_SHADOW, false);
            g.text(font, s, tx, ty, LIGHT_INK, false);
        }
    }
}
