package dev.restjack.draconicascension.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Smooth screen text test (look switch, 2026-12-06): a {@link Font} that draws the game's default font from DA's TrueType
 * font ({@code assets/draconicascension/font/ui.json}, Roboto) instead of the pixel font. Brandon's Core screens take it
 * through {@code GuiRender.overrideFont}. Text with its own font (icons, other mods' fonts) is passed through unchanged.
 * <p>
 * The game's font provider is private in {@link Font}, so it is read once by reflection; if that fails the pixel font
 * is used and the switch does nothing.
 */
public final class SmoothFont {
    private static final FontDescription UI = new FontDescription.Resource(Identifier.fromNamespaceAndPath(MODID, "ui"));
    /** The look switch: false = the game's pixel font. Session only (test), not saved. */
    public static boolean enabled;
    private static @Nullable Font font;
    private static boolean failed;

    private SmoothFont() {
    }

    /** The smooth font when the switch is on, else null (= keep the game's font). */
    public static @Nullable Font active() {
        return enabled ? get() : null;
    }

    private static @Nullable Font get() {
        if (font != null || failed) return font;
        try {
            Field f = Font.class.getDeclaredField("provider");
            f.setAccessible(true);
            Font.Provider base = (Font.Provider) f.get(Minecraft.getInstance().font);
            // The provider object lives as long as the game and follows resource reloads, so this Font never goes stale.
            Font smooth = new Font(new Font.Provider() {
                @Override
                public net.minecraft.client.gui.GlyphSource glyphs(FontDescription d) {
                    return base.glyphs(FontDescription.DEFAULT.equals(d) ? UI : d);
                }

                @Override
                public net.minecraft.client.gui.font.glyphs.EffectGlyph effect() {
                    return base.effect();
                }
            });
            smooth.enableTextTextureLinearFiltering = true;
            font = smooth;
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed = true;
        }
        return font;
    }
}
