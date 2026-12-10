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
 * Characters used as icons: the TrueType provider skips {@code + × • ± ∞ −}, so they come from the pixel font at
 * their usual size; Roboto has no ticks, crosses, hourglass or arrows at all, so those fall through to the pixel font
 * too. A minus or plus button label written as a hyphen goes through {@link #pixel(String)}.
 * <p>
 * The game's font provider is private in {@link Font}, so it is read once by reflection; if that fails the pixel font
 * is used and the option does nothing. Draconic Evolution's, vanilla's and Jade's text stay pixel.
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
        int s = (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale());
        return BY_SCALE[Math.max(1, Math.min(6, s))];
    }
    /** Always the pixel font, also on a smooth screen (font/pixel.json: a reference to minecraft:default). */
    public static final FontDescription PIXEL = new FontDescription.Resource(Identifier.fromNamespaceAndPath(MODID, "pixel"));

    private static @Nullable Font smooth;
    private static boolean failed;

    private UiFont() {
    }

    /** True while the client option asks for smooth text (and the smooth font could be made). */
    public static boolean smoothOn() {
        return LookConfig.smoothText() && smoothFont() != null;
    }

    /** The font a DA screen opened now uses: the smooth font with the option on, else the game's font. */
    public static Font current() {
        Font f = LookConfig.smoothText() ? smoothFont() : null;
        return f != null ? f : Minecraft.getInstance().font;
    }

    /** The smooth font when the option is on, else null (= keep the game's font). */
    public static @Nullable Font override() {
        return LookConfig.smoothText() ? smoothFont() : null;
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
        if (smooth != null || failed) return smooth;
        try {
            Field f = Font.class.getDeclaredField("provider");
            f.setAccessible(true);
            Font.Provider base = (Font.Provider) f.get(Minecraft.getInstance().font);
            // The provider lives as long as the game and follows resource reloads, so this Font never goes stale.
            smooth = new Font(new Font.Provider() {
                @Override
                public GlyphSource glyphs(FontDescription d) {
                    return base.glyphs(FontDescription.DEFAULT.equals(d) ? smoothForScale() : d);
                }

                @Override
                public EffectGlyph effect() {
                    return base.effect();
                }
            });
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed = true;
        }
        return smooth;
    }
}
