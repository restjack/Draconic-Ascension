package dev.restjack.draconicascension.quarry.client;

import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiItemStack;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiScrolling;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlider;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import dev.restjack.draconicascension.laserdrill.client.DrillModuleGuide;
import dev.restjack.draconicascension.laserdrill.client.ModuleGuideLayout;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryModuleGuide;
import dev.restjack.draconicascension.quarry.QuarryModules;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.dynamic;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.match;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.BOTTOM;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.HEIGHT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.LEFT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.RIGHT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.TOP;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.WIDTH;

/**
 * #530: the Crystal Quarry's "All modules" window (its side button, under Control): every module kind the quarry takes
 * ({@link QuarryModuleGuide}), a row each, in the look of the Laser Drill module guide (#405, {@link DrillModuleGuide}):
 * icon and name, lowest tier and how many fit here, what it does, its power, and its state here (on, off, fits, or
 * greyed "needs Draconic or higher"). The list scrolls; a click on a row shows the module's recipes in JEI when JEI is
 * there. The Modules page stays the view of the fitted slots.
 */
final class QuarryModuleGuideWindow {
    private QuarryModuleGuideWindow() {}

    /** Inside: a row's padding, the icon (16) and its gap, the scrollbar (as the drill's guide). */
    private static final int PAD = ModuleGuideLayout.ROW_PAD, ICON = ModuleGuideLayout.ICON, GAP = ModuleGuideLayout.ICON_GAP,
            SCROLL_W = ModuleGuideLayout.SCROLL_W;

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(key, args);
    }

    private static boolean dark() {
        return BCConfig.darkMode;
    }

    /** Fills {@code body} (the window's inside, {@code w} wide) with the scrolling list. */
    static void build(GuiElement<?> body, QuarryTile tile, int w) {
        GuiScrolling scroll = new GuiScrolling(body);
        int listW = w - SCROLL_W - 1;
        scroll.constrain(LEFT, match(body.get(LEFT))).constrain(TOP, match(body.get(TOP)))
                .constrain(WIDTH, literal(listW)).constrain(BOTTOM, match(body.get(BOTTOM)));
        GuiElement<?> content = scroll.getContentElement();
        content.constrain(WIDTH, literal(listW));
        GuiSlider.ScrollBar bar = GuiSlider.vanillaScrollBar(body, Axis.Y);
        bar.container().constrain(TOP, match(scroll.get(TOP))).constrain(BOTTOM, match(scroll.get(BOTTOM)))
                .constrain(LEFT, relative(scroll.get(RIGHT), 1)).constrain(WIDTH, literal(SCROLL_W));
        bar.slider().setSliderState(scroll.scrollState(Axis.Y)).setScrollableElement(scroll);
        bar.container().setEnabled(() -> scroll.hiddenSize(Axis.Y) > 0);

        GuiElement<?> last = null;
        for (QuarryModules.Kind k : QuarryModuleGuide.kinds()) last = row(content, last, tile, k, listW);
    }

    private static GuiElement<?> row(GuiElement<?> content, @Nullable GuiElement<?> last, QuarryTile tile, QuarryModules.Kind k, int w) {
        ItemStack icon = icon(k);
        Row r = new Row(content, tile, k, icon);
        r.constrain(LEFT, match(content.get(LEFT)));
        r.constrain(TOP, last == null ? match(content.get(TOP)) : relative(last.get(BOTTOM), 2));
        r.constrain(WIDTH, literal(w));
        GuiRectangle hover = new GuiRectangle(r).fill(ModuleGuideLayout.HOVER).setEnabled(r::isMouseOver);
        Constraints.bind(hover, r);
        GuiRectangle rule = new GuiRectangle(r).fill(() -> ModuleGuideLayout.rule(dark()));
        rule.constrain(LEFT, relative(r.get(LEFT), PAD)).constrain(RIGHT, relative(r.get(RIGHT), -PAD))
                .constrain(BOTTOM, match(r.get(BOTTOM))).constrain(HEIGHT, literal(1));

        int textW = w - 2 * PAD;
        GuiItemStack gi = new GuiItemStack(r, icon).enableStackToolTip(false);
        gi.constrain(LEFT, relative(r.get(LEFT), PAD)).constrain(TOP, relative(r.get(TOP), PAD))
                .constrain(WIDTH, literal(ICON)).constrain(HEIGHT, literal(ICON));
        GuiText name = text(r, () -> tr("screen.draconicascension.quarry.module." + k.key), () -> name(tile, k), textW - ICON - GAP);
        name.constrain(LEFT, relative(gi.get(RIGHT), GAP)).constrain(TOP, relative(r.get(TOP), PAD));
        GuiText fits = text(r, () -> fitsLine(tile, k), () -> body(tile, k), textW - ICON - GAP);
        fits.constrain(LEFT, relative(gi.get(RIGHT), GAP)).constrain(TOP, relative(name.get(BOTTOM), 0));
        GuiText what = text(r, () -> line(QuarryModuleGuide.what(k, tile.effects())), () -> body(tile, k), textW);
        what.constrain(LEFT, relative(r.get(LEFT), PAD)).constrain(TOP, dynamic(() -> Math.max(gi.yMax(), fits.yMax()) + 1));
        GuiText cost = text(r, () -> line(QuarryModuleGuide.cost(k, tile.moduleCosts(), tile.tier())), () -> body(tile, k), textW);
        cost.constrain(LEFT, relative(r.get(LEFT), PAD)).constrain(TOP, relative(what.get(BOTTOM), 1));
        GuiText state = text(r, () -> tr(state(tile, k).key()), () -> stateColour(tile, k), textW);
        state.constrain(LEFT, relative(r.get(LEFT), PAD)).constrain(TOP, relative(cost.get(BOTTOM), 1));
        r.constrain(HEIGHT, dynamic(() -> state.yMax() - r.yMin() + PAD + 1));
        return r;
    }

    private static GuiText text(GuiElement<?> parent, Supplier<Component> text, Supplier<Integer> colour, int w) {
        GuiText t = new GuiText(parent, text).setTextColour(colour).setShadow(false).setAlignment(Align.LEFT).setWrap(true);
        t.constrain(WIDTH, literal(w));
        t.autoHeight();
        return t;
    }

    private static Component line(QuarryModuleGuide.Line l) {
        return tr(l.key(), l.args().toArray());
    }

    /** "Drake or higher. Up to 3 here." */
    private static Component fitsLine(QuarryTile tile, QuarryModules.Kind k) {
        Component tier = tr("tooltip.draconicascension.quarry.tier." + QuarryMath.TIER_NAMES[k.minTier]);
        QuarryModuleGuide.Line f = QuarryModuleGuide.fits(k, tile.tier());
        Object[] args = f.args().stream().map(a -> a instanceof String s ? (Object) tr("tooltip.draconicascension.quarry.tier." + s) : a).toArray();
        return tr(QuarryModuleGuide.KEY + "tier", tier, tr(f.key(), args));
    }

    private static QuarryModuleGuide.State state(QuarryTile tile, QuarryModules.Kind k) {
        return QuarryModuleGuide.state(k, tile.tier(), tile.fitted(), tile.modulesOff());
    }

    private static boolean greyed(QuarryTile tile, QuarryModules.Kind k) {
        return state(tile, k) == QuarryModuleGuide.State.NEEDS_TIER;
    }

    private static int name(QuarryTile tile, QuarryModules.Kind k) {
        return greyed(tile, k) ? ModuleGuideLayout.body(dark()) : ModuleGuideLayout.strong(dark());
    }

    private static int body(QuarryTile tile, QuarryModules.Kind k) {
        return ModuleGuideLayout.body(dark());
    }

    private static int stateColour(QuarryTile tile, QuarryModules.Kind k) {
        return switch (state(tile, k)) {
            case ON -> ModuleGuideLayout.fitted(dark());
            case OFF, FITS -> ModuleGuideLayout.carried(dark());
            case NEEDS_TIER -> ModuleGuideLayout.warn(dark());
        };
    }

    /** One item of each kind for its icon and the JEI click: the quarry's own item, or the lowest Laser Drill module of the kind. */
    private static final Map<QuarryModules.Kind, ItemStack> ICONS = new EnumMap<>(QuarryModules.Kind.class);

    static ItemStack icon(QuarryModules.Kind k) {
        if (ICONS.isEmpty()) {
            Map<QuarryModules.Kind, Integer> level = new EnumMap<>(QuarryModules.Kind.class);
            for (Item item : BuiltInRegistries.ITEM) {
                ItemStack s = new ItemStack(item);
                QuarryModules.Fit f = QuarryTile.fitOf(s);
                if (f == null || level.getOrDefault(f.kind(), Integer.MAX_VALUE) <= f.level()) continue;
                level.put(f.kind(), f.level());
                ICONS.put(f.kind(), s);
            }
        }
        return ICONS.getOrDefault(k, ItemStack.EMPTY);
    }

    /** A kind's row: the tooltip (name, state, Click: recipes) and a click that shows its recipes in JEI. */
    private static final class Row extends GuiElement<Row> {
        private final ItemStack icon;

        Row(GuiElement<?> parent, QuarryTile tile, QuarryModules.Kind kind, ItemStack icon) {
            super(parent);
            this.icon = icon;
            setTooltipDelay(10);
            setTooltip(() -> {
                List<Component> tip = new ArrayList<>();
                tip.add(tr("screen.draconicascension.quarry.module." + kind.key).withStyle(ChatFormatting.WHITE));
                tip.add(tr(state(tile, kind).key()).withStyle(ChatFormatting.GRAY));
                if (DrillModuleGuide.jeiRecipes != null && !icon.isEmpty())
                    tip.addAll(KeyHints.of().click("screen.draconicascension.module_guide.row.click").lines((key, a) -> Component.translatable(key, a).withStyle(ChatFormatting.GRAY)));
                return tip;
            });
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !isMouseOver() || DrillModuleGuide.jeiRecipes == null || icon.isEmpty()) return false;
            DrillModuleGuide.jeiRecipes.accept(icon.copy());
            return true;
        }
    }
}
