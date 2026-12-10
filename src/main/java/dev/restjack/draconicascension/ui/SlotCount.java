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
 *     <li>#236: the count's shadow falls straight down ({@link #SHADOW_DX} 0, {@link #SHADOW_DY} 1) and takes no width,
 *     so a count can take {@link #ROOM} px and the counts of two slots side by side still keep a 1 px gap
 *     ({@link #gap}): 0-999 show in full. A wider count is cut short, never rounded up
 *     ({@link NumberFormat#slotCount}: "85k", ".6M"). The tooltip has the exact number.</li>
 *     <li>#237, #236: white with a dark shadow on the dark theme, the dark text colour with a light shadow on the light
 *     theme, so a count reads over light and dark items on both.</li>
 * </ul>
 * Client only, but {@link #text} and {@link #gap} are plain logic for tests.
 */
public final class SlotCount {
    private SlotCount() {}

    /** Slot pitch: slots side by side are 18 px apart. */
    public static final int PITCH = 18;
    /**
     * Widest count, as the font measures it (the glyphs plus 1 px after each). The shadow falls straight down, so that
     * last 1 px stays clear and 18 ("999") keeps a 1 px gap to the next count.
     */
    public static final int ROOM = 18;
    /** Count colour on the dark theme (Minecraft's white) and on the light theme (the flat text colour). */
    public static final int DARK_INK = 0xFFFFFFFF, LIGHT_INK = 0xFF2E3142;
    /** Shadow on the dark theme (Minecraft's own shadow of white) and on the light theme. */
    public static final int DARK_SHADOW = 0xFF3F3F3F, LIGHT_SHADOW = 0xFFFAFBFE;
    /** Shadow offset: straight down, no width. */
    public static final int SHADOW_DX = 0, SHADOW_DY = 1;

    /** The count's text, or null when nothing shows (a stack of 1). */
    public static @Nullable String text(long count, ToIntFunction<String> width) {
        return count == 1 ? null : NumberFormat.slotCount(count, width, ROOM);
    }

    /**
     * The clear px between a count {@code w} wide and the count of the slot left of it, both right-aligned as Minecraft
     * draws them (the text ends at the slot's x + 17; the shadow falls straight down, so the 1 px after the last glyph
     * stays clear).
     */
    public static int gap(int w) {
        return PITCH + 1 - w;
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
        if (s.indexOf('\u00a7') >= 0) { // a coloured count (vanilla's yellow drag limit) keeps vanilla's look
            g.text(font, s, tx, ty, DARK_INK, true);
        } else {
            boolean dark = BCConfig.darkMode;
            g.text(font, s, tx + SHADOW_DX, ty + SHADOW_DY, dark ? DARK_SHADOW : LIGHT_SHADOW, false);
            g.text(font, s, tx, ty, dark ? DARK_INK : LIGHT_INK, false);
        }
    }
}
