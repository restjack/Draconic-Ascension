package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Side buttons (#86): a column of 18 px buttons in a tab on the window's right edge, in the Rift Vault's look (the
 * owner, 2026-12-08): vanilla's button sprite, a 12 px icon in the middle, a coloured edge while lit. The tab itself
 * uses the screen's theme background. Same order on every screen; a screen shows only the buttons it has:
 * <ol>
 *     <li>Sides (the in / out picker, {@link SidesPopup}), Redstone ({@link RedstoneControl}), Locate;</li>
 *     <li>the block's own actions (Vault sort / deposit / search, Rift surge);</li>
 *     <li>Settings (copy / paste / reset, theme, looks-only toggles, rarely used options) and Info (what it does, its
 *     numbers, the guide), always the last two.</li>
 * </ol>
 * The header keeps the title only (#100). Build: {@link #of}, then {@link #button} / {@link #toggle} top down. Client
 * only, Brandon's Core screens.
 */
public final class SideButtons {
    /** Button size, step between buttons (1 px apart, like the Vault's), the tab's frame. */
    public static final int SIZE = 18, STEP = 19, PAD = 3;
    /** Width of the tab; it starts 2 px inside the window's right edge. */
    public static final int TAB_W = SIZE + 2 * PAD, INSET = 2;
    /** Icons (STYLE-GUIDE section 2): the gear is the Rift Vault's, so Settings looks the same everywhere. */
    public static final String SETTINGS_ICON = UiIcons.SETTINGS.sprite();
    /** The gear's tint, the Vault's own ({@code VaultSkin.iconColour("settings")}), so both gears are one shade. */
    public static final int SETTINGS_TINT = 0xFFB0C4DE;
    /** A lit button's edge: the house "on" green. */
    public static final int LIT = 0xFF46B35A;

    private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button"),
            BUTTON_HOVER = Identifier.withDefaultNamespace("widget/button_highlighted");

    private final GuiElement<?> root;
    private final int x, top;
    /** The buttons top down; a hidden one takes no place (no hole in the column). */
    private final List<Button> buttons = new java.util.ArrayList<>();
    /** #198: flat buttons on a flat tab (Weave screens first). */
    private boolean flat;

    private final int windowW;
    /** The tab behind the column, made with the first button so it follows {@link #flat} (#241). */
    private GuiElement<?> tab;

    private SideButtons(GuiElement<?> root, int windowW, int top) {
        this.root = root;
        this.top = top;
        this.windowW = windowW;
        this.x = windowW - INSET + PAD;
    }

    /**
     * #241: the tab, once, before the first button so the buttons lie over it: the flat tab on a flat screen, Brandon's
     * Core's themed background on a bevelled one. A flat screen has no bevelled part behind its column.
     */
    private void makeTab() {
        if (tab != null) return;
        tab = flat ? new FlatTab(root) : new GuiTexture(root, BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
        tab.constrain(LEFT, relative(root.get(LEFT), windowW - INSET)).constrain(TOP, relative(root.get(TOP), top))
                .constrain(WIDTH, literal(TAB_W)).constrain(HEIGHT, dynamic(() -> (double) shown(buttons.size()) * STEP - 1 + 2 * PAD));
    }

    /**
     * #198: flat rounded buttons. A window button (Settings, Info) is filled in the accent colour while its window is
     * open; a view toggle (Network view) gets a bar on its left edge, so the two never look the same. Call before the
     * first button (#241: the tab is made then).
     */
    public SideButtons flat(boolean flat) {
        if (tab != null && flat != this.flat) throw new IllegalStateException("SideButtons.flat must be set before the first button");
        this.flat = flat;
        return this;
    }

    /**
     * The column on {@code root}, a window {@code windowW} wide; the tab starts {@code top} px below the window's top.
     * Call before the screen's pages so a pop-up window added later lies over it.
     */
    public static SideButtons of(GuiToolkit tk, GuiElement<?> root, int windowW, int top) {
        return new SideButtons(root, windowW, top);
    }

    /** A plain button: {@code click} on a left click, {@code back} on a right click (the same when null). */
    public GuiElement<?> button(Supplier<Material> icon, Supplier<List<Component>> tip, Runnable click, Runnable back) {
        return add(icon, () -> false, tip, click, back == null ? click : back);
    }

    /** A button with a coloured edge while {@code lit} holds (its page or window is showing, or it is running). */
    public GuiElement<?> toggle(Supplier<Material> icon, Supplier<Boolean> lit, Supplier<List<Component>> tip, Runnable click) {
        return add(icon, lit, tip, click, click);
    }

    /** As {@link #toggle}, with its own lit edge colour (Locate keeps its purple, #91 / #111). */
    public GuiElement<?> toggle(Supplier<Material> icon, Supplier<Boolean> lit, Supplier<List<Component>> tip, Runnable click, int litColour) {
        Button b = (Button) add(icon, lit, tip, click, click);
        b.litColour = litColour;
        return b;
    }

    /** The shared Settings button: lit while the Settings page shows. */
    public GuiElement<?> settings(Supplier<Boolean> open, Runnable click) {
        return window(add(() -> FieldCrystalClient.TEX.get(SETTINGS_ICON), SETTINGS_TINT, open,
                () -> List.of(Component.translatable("ui.draconicascension.side.settings"),
                        Component.translatable("ui.draconicascension.side.settings.info").withStyle(ChatFormatting.GRAY)), click, click));
    }

    /** The shared Info button: lit while the Info page shows. */
    public GuiElement<?> info(Supplier<Boolean> open, Runnable click) {
        return window(toggle(() -> flat ? FlatButton.hdSprite("info") : UiIcons.Client.material(UiIcons.INFO), open,
                () -> List.of(Component.translatable("ui.draconicascension.side.info"),
                        Component.translatable("ui.draconicascension.side.info.info").withStyle(ChatFormatting.GRAY)), click));
    }

    private static GuiElement<?> window(GuiElement<?> b) {
        ((Button) b).window = true;
        return b;
    }

    private GuiElement<?> add(Supplier<Material> icon, Supplier<Boolean> lit, Supplier<List<Component>> tip, Runnable click, Runnable back) {
        return add(icon, 0xFFFFFFFF, lit, tip, click, back);
    }

    private GuiElement<?> add(Supplier<Material> icon, int tint, Supplier<Boolean> lit, Supplier<List<Component>> tip, Runnable click, Runnable back) {
        makeTab();
        Button b = new Button(root, icon, tint, lit, click, back, () -> flat);
        int index = buttons.size();
        buttons.add(b);
        b.setTooltip(tip);
        b.constrain(LEFT, relative(root.get(LEFT), x)).constrain(TOP, dynamic(() -> root.yMin() + top + PAD + (double) shown(index) * STEP))
                .constrain(WIDTH, literal(SIZE)).constrain(HEIGHT, literal(SIZE));
        return b;
    }

    /** How many of the first {@code n} buttons are shown. */
    private int shown(int n) {
        int k = 0;
        for (int i = 0; i < n; i++) if (buttons.get(i).isEnabled()) k++;
        return k;
    }

    /**
     * #198 / #196: one flat side button drawn by hand (screens that draw their own column, the Rift Vault): {@code window}
     * buttons (Settings, Info) fill blue while their window is open; other lit buttons get a bar in {@code litColour}.
     */
    public static void drawFlat(GuiRender r, double x, double y, Material icon, int tint, boolean hover, boolean on, boolean window, int litColour) {
        boolean dark = BCConfig.darkMode;
        int fill = window && on ? (hover ? 0xFF6276D6 : 0xFF5568C8) : hover ? (dark ? 0xFF474A5A : 0xFFFAFBFE) : (dark ? 0xFF3A3C4A : 0xFFEBEDF4);
        FlatButton.rounded(r, x, y, SIZE, SIZE, fill, window && on ? 0xFF3F50A8 : (dark ? 0xFF5C6072 : 0xFF8E93AE));
        if (on && !window) r.rect(x + 1, y + 3, 2, SIZE - 6, litColour);
        r.texRect(icon, x + 3.0, y + 3.0, 12.0, 12.0, window && on && tint == SETTINGS_TINT ? 0xFFFFFFFF : tint);
    }

    /** #196: the flat tab behind a hand-drawn side column. */
    public static void drawFlatTab(GuiRender r, double x, double y, double w, double h) {
        boolean dark = BCConfig.darkMode;
        FlatButton.rounded(r, x, y, w, h, dark ? 0xFF2C2E38 : 0xFFD6D9E4, dark ? 0xFF5C6072 : 0xFF8E93AE);
    }

    /** The flat tab behind the column (#198). */
    private static final class FlatTab extends GuiElement<FlatTab> implements BackgroundRender {
        FlatTab(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            drawFlatTab(r, xMin(), yMin(), xSize(), ySize());
        }
    }

    /** One button: vanilla's button sprite (lighter on hover), the icon at 12 px, the lit edge. */
    private static final class Button extends GuiElement<Button> implements BackgroundRender {
        private final Supplier<Material> icon;
        private final int tint;
        private final Supplier<Boolean> lit;
        private final Runnable click, back;
        private int litColour = LIT;
        private boolean window;

        private final Supplier<Boolean> flat;

        Button(@NotNull GuiParent<?> parent, Supplier<Material> icon, int tint, Supplier<Boolean> lit, Runnable click, Runnable back, Supplier<Boolean> flat) {
            super(parent);
            this.flat = flat;
            this.icon = icon;
            this.tint = tint;
            this.lit = lit;
            this.click = click;
            this.back = back;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            int x = (int) xMin(), y = (int) yMin();
            boolean on = lit.get();
            if (flat.get()) {
                drawFlat(r, x, y, icon.get(), tint, isMouseOver(), on, window, litColour);
                return;
            }
            r.withExtraction(() -> r.guiGraphicsWrapper().blitSprite(RenderPipelines.GUI_TEXTURED, isMouseOver() || on ? BUTTON_HOVER : BUTTON, x, y, SIZE, SIZE));
            if (on) r.borderRect(x, y, SIZE, SIZE, 1, 0, litColour);
            r.texRect(icon.get(), x + 3.0, y + 3.0, 12.0, 12.0, tint);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver() || button != 0 && button != 1) return false;
            UiSounds.Client.click();
            (button == 0 ? click : back).run();
            return true;
        }
    }
}
