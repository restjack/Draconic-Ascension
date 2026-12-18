package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import dev.restjack.draconicascension.LookConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.function.Supplier;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Smooth screen text (#79): the font DA's own screens draw their text with. With the client option
 * {@code [screens] smoothText} on ({@link LookConfig#smoothText()}), it is a {@link Font} that draws the game's default
 * font from DA's TrueType font ({@code assets/draconicascension/font/ui.json}: Roboto, Apache 2.0, licence next to it);
 * off, it is the game's pixel font. Client only.
 * <p>
 * Every DA screen gets it through its base class ({@link DaScreen}, {@link DaContainerScreen}; the plain vanilla Light
 * Shape screen passes it to its {@code Screen} constructor), so the screen measures and draws with the same font. Code
 * that measures text outside an element ({@code Texts.trim} on a font it holds) asks {@link #current()}, never
 * {@code Minecraft.getInstance().font}.
 * <p>
 * Characters used as icons (#568): ticks, crosses, the hourglass, stars, the house, arrows ... come from DA's own
 * glyph sheet ({@code textures/font/icons_<8 N>.png}, {@code tools/make_font_icons.py}), the first provider of every
 * DA font, so they are crisp and as bold as the text in both looks. With the option off, a DA screen draws the pixel
 * font through {@code font/pixel_N.json} (the game's font plus that sheet), not the game's font itself, so it gets
 * the same icons; letters look the same as before. The TrueType provider skips {@code + × ± ∞ −}, so they come from
 * the pixel font at their usual size. A minus or plus button label written as a hyphen goes through
 * {@link #pixel(String)}.
 * <p>
 * The game's font provider is private in {@link Font}, so it is read once by reflection; if that fails the game's font
 * is used (pixel, without DA's icons) and the option does nothing. Draconic Evolution's, vanilla's and Jade's text
 * stay pixel.
 */
public final class UiFont {
    /** DA's TrueType font (font/ui.json). */
    public static final FontDescription SMOOTH = new FontDescription.Resource(Identifier.fromNamespaceAndPath(MODID, "ui"));
    /**
     * The smooth font drawn at the real size for each GUI scale (1 to 6): {@code font/ui_N.json} has oversample N, so one
     * glyph pixel is one screen pixel (oversample 6 shrank 6x and blurred). GUI scale 2 is {@code ui.json}.
     */
    private static final FontDescription[] BY_SCALE = new FontDescription[7];

    static {
        for (int k = 1; k <= 6; k++)
            BY_SCALE[k] = k == 2 ? SMOOTH : new FontDescription.Resource(Identifier.fromNamespaceAndPath(MODID, "ui_" + k));
    }

    /** The smooth font for the game's GUI scale now. */
    private static FontDescription smoothForScale() {
        return BY_SCALE[guiScale()];
    }
    /**
     * Always the pixel font, also on a smooth screen (font/pixel.json: DA's icon sheet, then a reference to
     * minecraft:default). On a DA screen it is drawn at the GUI scale's own sheet ({@link #pixelForScale}).
     */
    public static final FontDescription PIXEL = new FontDescription.Resource(Identifier.fromNamespaceAndPath(MODID, "pixel"));
    /** The pixel font with the icon sheet for each GUI scale (1 to 6): {@code font/pixel_N.json}, scale 2 = {@link #PIXEL}. */
    private static final FontDescription[] PIXEL_BY_SCALE = new FontDescription[7];

    static {
        for (int k = 1; k <= 6; k++)
            PIXEL_BY_SCALE[k] = k == 2 ? PIXEL : new FontDescription.Resource(Identifier.fromNamespaceAndPath(MODID, "pixel_" + k));
    }

    private static int guiScale() {
        int s = (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale());
        return Math.max(1, Math.min(6, s));
    }

    /** The pixel font for the game's GUI scale now. */
    private static FontDescription pixelForScale() {
        return PIXEL_BY_SCALE[guiScale()];
    }

    private static @Nullable Font smooth;
    private static @Nullable Font pixelIcons;
    private static boolean failed;

    private UiFont() {
    }

    /**
     * The font a DA screen opened now uses: the smooth font with the option on, else the pixel font with DA's icons
     * (#568); the game's font only if neither could be made.
     */
    public static Font current() {
        Font f = override();
        return f != null ? f : Minecraft.getInstance().font;
    }

    /** The smooth font when the option is on, else the pixel font with DA's icons; null (= the game's font) if that failed. */
    public static @Nullable Font override() {
        return LookConfig.smoothText() ? smoothFont() : pixelFont();
    }

    /** {@code text} drawn in the pixel font on every screen: icon-like labels ("-" on a minus button). */
    public static MutableComponent pixel(String text) {
        return Component.literal(text).withStyle(s -> s.withFont(PIXEL));
    }

    /**
     * Makes every text draw of {@code gui} use {@code font} (null = the game's font): a first, empty child of the root
     * sets Brandon's Core's font override on each frame's {@link GuiRender} before anything else draws, and the
     * overlay (tooltips) after it uses the same render. Call it in the screen's constructor, before the GUI is built,
     * so the hook is the root's first child; it moves itself back to the front if something got there first.
     */
    public static void install(ModularGui gui, Supplier<@Nullable Font> font) {
        GuiElement<?> root = gui.getRoot();
        Hook hook = new Hook(root, font);
        Constraints.bind(hook, root);
    }

    private static final class Hook extends GuiElement<Hook> implements BackgroundRender {
        private final Supplier<@Nullable Font> font;

        Hook(GuiElement<?> parent, Supplier<@Nullable Font> font) {
            super(parent);
            this.font = font;
        }

        @Override
        public double getBackgroundDepth() {
            return 0;
        }

        @Override
        public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
            render.overrideFont(font.get());
            if (getParent() instanceof GuiElement<?> p && !p.getChildren().isEmpty() && p.getChildren().getFirst() != this)
                p.sendChildToIndex(this, 0);
        }
    }

    private static @Nullable Font smoothFont() {
        if (smooth == null && !failed) smooth = wrap(true);
        return smooth;
    }

    private static @Nullable Font pixelFont() {
        if (pixelIcons == null && !failed) pixelIcons = wrap(false);
        return pixelIcons;
    }

    /**
     * A font over the game's font provider that draws the default font as DA's smooth font ({@code smoothDefault}) or
     * as the pixel font with DA's icons, and {@link #PIXEL} with the GUI scale's icon sheet. Null if reflection failed.
     */
    private static @Nullable Font wrap(boolean smoothDefault) {
        try {
            Field f = Font.class.getDeclaredField("provider");
            f.setAccessible(true);
            Font.Provider base = (Font.Provider) f.get(Minecraft.getInstance().font);
            // The provider lives as long as the game and follows resource reloads, so this Font never goes stale.
            return new Font(new Font.Provider() {
                @Override
                public GlyphSource glyphs(FontDescription d) {
                    if (FontDescription.DEFAULT.equals(d)) return base.glyphs(smoothDefault ? smoothForScale() : pixelForScale());
                    return base.glyphs(PIXEL.equals(d) ? pixelForScale() : d);
                }

                @Override
                public EffectGlyph effect() {
                    return base.effect();
                }
            });
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed = true;
            return null;
        }
    }
}
