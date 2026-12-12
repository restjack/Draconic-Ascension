package dev.restjack.draconicascension.laserdrill.client;

import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.InfoPanel;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiContainer;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiItemStack;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiScrolling;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlider;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.capability.ModuleProvider;
import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.ModuleType;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleEntity;
import dev.restjack.draconicascension.DraconicAscension;
import com.brandon3055.draconicevolution.init.DEContent;
import com.brandon3055.draconicevolution.inventory.ModularItemMenu;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.laserdrill.LaserDrillBuiltIn;
import dev.restjack.draconicascension.laserdrill.LaserDrillConfig;
import dev.restjack.draconicascension.laserdrill.LaserDrillItem;
import dev.restjack.draconicascension.laserdrill.LaserModuleGuide;
import dev.restjack.draconicascension.laserdrill.LaserModules;
import dev.restjack.draconicascension.soulbound.Soulbound;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Consumer;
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
import static dev.restjack.draconicascension.laserdrill.client.ModuleGuideLayout.*;

/**
 * #405: a module guide on Draconic's module screen (Shift + C) while the item is a Laser Drill. DA side only, like #395's
 * {@link DrillConfigHint}: it listens for the screen's {@link ScreenEvent.Init.Post} and adds its own elements; nothing
 * in Draconic changes.
 * <ul>
 *   <li>A button under Draconic's "supported modules" icon (the right column of the window) shows or hides the guide;
 *       the choice is kept while the game runs.</li>
 *   <li>The guide is a side panel ({@link ModuleGuideLayout#place}: left of the window, else right, else over it and
 *       closed until the button opens it). It lists every module kind the drill takes (Draconic's module registry,
 *       the kinds the drill's host accepts), in #399's 7 groups ({@link LaserModuleGuide}): icon, name, tiers, grid
 *       size, one line on what it does, its power from the live [laserDrill.moduleCost] numbers (#400), and whether it
 *       is in the drill (and switched off) or in the player's inventory. It scrolls; clicking a row shows its recipes
 *       in JEI when JEI is there.</li>
 *   <li>#401: for the Creative Laser Drill it lists the kinds built into it, each "Built in" (or switched off), power
 *       none.</li>
 * </ul>
 * Draconic's screen is found by its menu ({@link ModularItemMenu}) and by its "supported modules" icon (by class name);
 * if that icon is missing (Draconic's layout changed) nothing is added, and if building fails the screen stays as
 * Draconic made it (one warning in the log). Text is in Draconic's theme colours (light and dark) and its
 * pixel font, like the rest of that screen.
 */
public final class DrillModuleGuide {
    private DrillModuleGuide() {}

    /** Shown or hidden (beside the window), kept while the game runs. */
    static boolean shown = true;
    /** JEI's "show the recipes of this stack", set while JEI's runtime is there ({@code compat.DAJei}). */
    public static @Nullable Consumer<ItemStack> jeiRecipes;

    public static void register() {
        NeoForge.EVENT_BUS.addListener(DrillModuleGuide::onInit);
    }

    private static void onInit(ScreenEvent.Init.Post event) {
        attach(event.getScreen(), 0);
    }

    /**
     * Adds the button and the guide to {@code s} if it is Draconic's module screen of a Laser Drill (again after a
     * resize, at the new size), the list scrolled to {@code scroll} (0 top, 1 bottom). Brandon's Core queues the
     * elements a screen builds until its first draw, so at the init event the window's parts can't be seen yet: this
     * adds a {@link Pending} hook that builds the guide when the window first draws (the guide shows from the next
     * frame). False when {@code s} is not such a screen.
     */
    public static boolean attach(Screen s, double scroll) {
        return attach(s, scroll, false);
    }

    /**
     * As {@link #attach(Screen, double)}; {@code openOver} opens the guide also where it would lie over the window
     * (closed there until the button is pressed in game). The screen export passes true, so its shots show the guide at
     * any GUI scale (#410).
     */
    public static boolean attach(Screen s, double scroll, boolean openOver) {
        if (openOver) trace = true; // the screen export: say in the log what the guide does (#410)
        if (!(s instanceof ModularGuiContainer<?> screen) || !(screen.getMenu() instanceof ModularItemMenu menu)) return false;
        trace("attach to " + s.getClass().getName());
        if (!(menu.hostStack.getItem() instanceof LaserDrillItem)) return false;
        GuiElement<?> root = screen.getModularGui().getRoot();
        removeOld(root); // added on an earlier init (a resize): built again at the new size
        new Pending(root, () -> {
            try {
                trace("first draw, build: " + build(screen, menu, root, scroll, openOver));
            } catch (RuntimeException | LinkageError e) {
                // Draconic's screen changed in a way this can't follow: the screen stays as Draconic made it
                if (!failed) DraconicAscension.LOG.warn("Laser Drill module guide: could not add it to Draconic's module screen", e);
                failed = true;
            }
        });
        return true;
    }

    /** #410: on in the screen export, so its log says how far the guide got. */
    private static boolean trace;

    private static void trace(String what) {
        if (trace) DraconicAscension.LOG.info("Laser Drill module guide (export trace): {}", what);
    }

    /** Set after the first failed build, so the log gets one warning. */
    private static boolean failed;


    /** Builds the guide once the window's parts are in place; false (nothing added) when its layout isn't the known one. */
    private static boolean build(ModularGuiContainer<?> screen, ModularItemMenu menu, GuiElement<?> root, double scrollTo, boolean openOver) {
        GuiElement<?> icon = find(root, DE_ICON_CLASS);
        if (icon == null) {
            trace("no " + DE_ICON_CLASS + " in " + root.getChildren().stream().map(c -> c.getClass().getSimpleName()).toList());
            return false; // Draconic's layout changed: show nothing rather than guess
        }
        // what sits beside the window: the Curios column on the left, the info panel on the right
        List<GuiElement<?>> left = new ArrayList<>(), right = new ArrayList<>();
        for (GuiElement<?> c : root.getChildren()) {
            if (c instanceof Guide) continue;
            if (c.xMax() <= root.xMin() + 0.5) left.add(c);
            else if (c.xMin() >= root.xMax() - 0.5 || c instanceof InfoPanel) right.add(c);
        }
        Supplier<Double> leftEdge = () -> edge(left, root.xMin(), true), rightEdge = () -> edge(right, root.xMax(), false);
        Place place = ModuleGuideLayout.place(screen.width, leftEdge.get(), rightEdge.get(), root.xSize());
        boolean over = place.side() == Side.OVER;
        trace("place " + place + " screen " + screen.width + " window " + root.xMin() + ".." + root.xMax() + " edges " + leftEdge.get() + "/" + rightEdge.get());
        boolean[] overOpen = {openOver};
        Supplier<Boolean> open = over ? () -> overOpen[0] : () -> shown;

        Guide guide = new Guide(root, menu, place.width());
        guide.setEnabled(() -> open.get() && menu.hostStack.getItem() instanceof LaserDrillItem);
        guide.constrain(WIDTH, literal(place.width()));
        dev.restjack.draconicascension.ui.SidePanel.markExportWindow(guide); // #410: the export picture holds the guide
        switch (place.side()) {
            case LEFT -> guide.constrain(RIGHT, dynamic(() -> leftEdge.get() - GAP)).constrain(TOP, match(root.get(TOP))).constrain(HEIGHT, match(root.get(HEIGHT)));
            case RIGHT -> guide.constrain(LEFT, dynamic(() -> rightEdge.get() + GAP)).constrain(TOP, match(root.get(TOP))).constrain(HEIGHT, match(root.get(HEIGHT)));
            case OVER -> guide.constrain(LEFT, relative(root.get(LEFT), PAD)).constrain(TOP, relative(root.get(TOP), TITLE_H + 2))
                    .constrain(HEIGHT, dynamic(() -> root.ySize() - TITLE_H - 2 - PAD));
        }

        // a child of the root's first child (the title), so it draws under Draconic's top row and the "supported
        // modules" popup that opens from it (a reorder of a just-made child is lost in Brandon's Core's queue, #229)
        Toggle toggle = new Toggle(root.getChildren().getFirst(), open);
        toggle.setEnabled(() -> menu.hostStack.getItem() instanceof LaserDrillItem);
        toggle.onPress(() -> {
            if (over) overOpen[0] = !overOpen[0];
            else shown = !shown;
        });
        toggle.constrain(LEFT, match(icon.get(LEFT))).constrain(TOP, relative(icon.get(BOTTOM), 1)).constrain(WIDTH, literal(12)).constrain(HEIGHT, literal(12));
        guide.scroll.scrollState(Axis.Y).setPos(scrollTo);
        if (trace) new Pending(root, () -> trace("next draw: guide enabled " + guide.isEnabled() + ", at " + guide.xMin() + "," + guide.yMin()
                + " size " + guide.xSize() + "x" + guide.ySize() + ", in root " + root.getChildren().contains(guide)
                + ", toggle at " + toggle.xMin() + "," + toggle.yMin() + " enabled " + toggle.isEnabled()));
        return true;
    }

    /** The left edge of {@code things} (or {@code start}), or the right edge for {@code left} false; hidden ones skipped. */
    private static double edge(List<GuiElement<?>> things, double start, boolean left) {
        double e = start;
        for (GuiElement<?> c : things) {
            if (!c.isEnabled() || c.xSize() <= 0) continue;
            e = left ? Math.min(e, c.xMin()) : Math.max(e, c.xMax());
        }
        return e;
    }

    private static @Nullable GuiElement<?> find(GuiElement<?> e, String simpleName) {
        for (GuiElement<?> c : e.getChildren()) {
            if (c.getClass().getSimpleName().equals(simpleName)) return c;
            GuiElement<?> f = find(c, simpleName);
            if (f != null) return f;
        }
        return null;
    }

    /** Takes out a guide and button added before (anywhere under {@code e}). */
    private static void removeOld(GuiElement<?> e) {
        for (GuiElement<?> c : List.copyOf(e.getChildren())) {
            if (c instanceof Guide || c instanceof Toggle || c instanceof Pending) e.removeChild(c);
            else removeOld(c);
        }
    }

    /**
     * Waits for the window's first draw: the root has put its queued parts in place just before, so the guide can find
     * them. It builds the guide once and takes itself out.
     */
    private static final class Pending extends GuiElement<Pending> implements BackgroundRender {
        private final Runnable build;
        private boolean done;

        Pending(GuiElement<?> parent, Runnable build) {
            super(parent);
            this.build = build;
            // #410: Brandon's Core skips drawing a child whose box misses the screen, and a 0 x 0 box at (0, 0) always
            // misses, so the hook never ran: give it a 1 x 1 box at the window's top left corner
            constrain(LEFT, match(parent.get(LEFT))).constrain(TOP, match(parent.get(TOP))).constrain(WIDTH, literal(1)).constrain(HEIGHT, literal(1));
        }

        @Override
        public double getBackgroundDepth() {
            return 0;
        }

        @Override
        public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
            if (done) return;
            done = true;
            getParent().removeChild(this);
            build.run();
        }
    }

    private static boolean dark() {
        return BCConfig.darkMode;
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(key, args);
    }

    // ### the button

    /** Shows or hides the guide; its own class so a second init finds it. */
    private static final class Toggle extends GuiButton {
        Toggle(GuiElement<?> parent, Supplier<Boolean> open) {
            super(parent);
            setToggleMode(open);
            GuiToolkit.addHoverHighlight(this);
            GuiItemStack icon = new GuiItemStack(this, new ItemStack(DEContent.MODULE_CORE.get())).enableStackToolTip(false);
            Constraints.bind(icon, this);
            jeiExclude();
            setTooltip(() -> {
                List<Component> tip = new ArrayList<>();
                tip.add(tr("screen.draconicascension.module_guide.button").withStyle(ChatFormatting.WHITE));
                tip.add(tr(open.get() ? "screen.draconicascension.module_guide.button.shown" : "screen.draconicascension.module_guide.button.hidden").withStyle(open.get() ? ChatFormatting.GREEN : ChatFormatting.RED));
                tip.add(tr("screen.draconicascension.module_guide.button.info").withStyle(ChatFormatting.GRAY));
                tip.addAll(KeyHints.of().click("screen.draconicascension.module_guide.button.click").lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)));
                return tip;
            });
            setTooltipDelay(5);
        }
    }

    // ### the guide

    /** One kind the drill takes: its type, the tiers there are (0 Drake to 3 Chaotic), its grid size and icon. */
    record Kind(ModuleType<?> type, List<Integer> tiers, String size, ItemStack icon) {
        String name() {
            return type.getName();
        }
    }

    /**
     * Every kind the drill's host takes, in guide order (any tier; tiers above the drill still show). #401
     * {@code builtIn} (the Creative drill): the kinds built into it, each at the tier it has.
     */
    static List<Kind> kinds(ModuleHost host, boolean builtIn) {
        Map<ModuleType<?>, List<Module<?>>> by;
        if (builtIn) {
            by = new java.util.LinkedHashMap<>();
            for (ModuleEntity<?> e : host.getModuleEntities()) {
                List<Module<?>> ms = by.computeIfAbsent(e.getModule().getType(), t -> new ArrayList<>());
                if (!ms.contains(e.getModule())) ms.add(e.getModule());
            }
        } else by = LaserModules.accepted(host);
        List<Kind> out = new ArrayList<>();
        int drill = host.getHostTechLevel().index;
        for (var e : by.entrySet()) {
            List<Module<?>> ms = e.getValue();
            TreeSet<Integer> tiers = new TreeSet<>();
            TreeSet<String> sizes = new TreeSet<>();
            for (Module<?> m : ms) {
                tiers.add(m.getModuleTechLevel().index);
                sizes.add(m.getProperties().getWidth() + "x" + m.getProperties().getHeight());
            }
            // the icon: the best tier this drill takes, else the lowest
            Module<?> pick = ms.getFirst();
            for (Module<?> m : ms) if (m.getModuleTechLevel().index <= drill) pick = m;
            String size = sizes.size() == 1 ? sizes.first() : sizes.first() + " - " + sizes.last();
            out.add(new Kind(e.getKey(), List.copyOf(tiers), size, new ItemStack(pick.getItem())));
        }
        out.sort(Comparator.comparingInt((Kind k) -> LaserModuleGuide.order(k.name())).thenComparing(Kind::name));
        return out;
    }

    /** How many of each kind are fitted and on, and carried; read once a tick. */
    static final class Snapshot {
        final Map<String, Integer> fitted = new HashMap<>(), carried = new HashMap<>();
        final Map<String, Boolean> on = new HashMap<>();
        int drillTier;
        /** #412: the drill's own tier (0 Drake to 3 Chaotic), for its size limit. */
        int drillItemTier;
        /** #401: the Creative drill: every kind built in. */
        boolean builtIn;

        void read(ModularItemMenu menu) {
            fitted.clear();
            carried.clear();
            on.clear();
            ItemStack drill = menu.hostStack;
            builtIn = LaserDrillBuiltIn.is(drill);
            drillItemTier = drill.getItem() instanceof LaserDrillItem d ? d.tier : 0;
            try (ModuleHost host = DECapabilities.getHost(drill)) {
                if (host != null) {
                    drillTier = host.getHostTechLevel().index;
                    for (ModuleEntity<?> e : host.getModuleEntities()) {
                        String t = e.getModule().getType().getName();
                        fitted.merge(t, 1, Integer::sum);
                        on.computeIfAbsent(t, k -> LaserModules.isOn(drill, host, k));
                    }
                }
            } catch (RuntimeException ignored) {
                // a drill whose data can't be read shows nothing fitted
            }
            Inventory inv = menu.inventory;
            for (int i = 0; i < inv.getContainerSize(); i++) count(inv.getItem(i));
            count(menu.getCarried());
        }

        private void count(ItemStack s) {
            if (s.isEmpty()) return;
            ModuleProvider p = s.getCapability(DECapabilities.Module.ITEM);
            if (p != null && p.getModule() != null) carried.merge(p.getModule().getType().getName(), s.getCount(), Integer::sum);
        }

        LaserModuleGuide.Status status(Kind k) {
            int f = fitted.getOrDefault(k.name(), 0);
            return new LaserModuleGuide.Status(f, on.getOrDefault(k.name(), true), carried.getOrDefault(k.name(), 0),
                    !k.tiers().isEmpty() && drillTier < k.tiers().getFirst(), builtIn && f > 0);
        }
    }

    /** The side panel; its own class so a second init finds it. */
    static final class Guide extends GuiElement<Guide> {
        final ModularItemMenu menu;
        final Snapshot snap = new Snapshot();
        final GuiScrolling scroll;

        Guide(GuiElement<?> parent, ModularItemMenu menu, int width) {
            super(parent);
            this.menu = menu;
            setOpaque(true);
            jeiExclude();
            snap.read(menu);
            GuiTexture bg = new GuiTexture(this, BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
            Constraints.bind(bg, this);

            List<Kind> kinds;
            try (ModuleHost host = DECapabilities.getHost(menu.hostStack)) {
                kinds = host == null ? List.of() : kinds(host, LaserDrillBuiltIn.is(menu.hostStack));
            }
            GuiText title = new GuiText(this, () -> tr("screen.draconicascension.module_guide.title", kinds.size()))
                    .setTextColour(() -> strong(dark())).setShadow(false).setAlignment(Align.LEFT).setTrim(true);
            title.constrain(LEFT, relative(get(LEFT), PAD)).constrain(TOP, relative(get(TOP), PAD + 1))
                    .constrain(WIDTH, literal(titleW(width))).constrain(HEIGHT, literal(9));

            scroll = new GuiScrolling(this);
            scroll.constrain(LEFT, relative(get(LEFT), PAD)).constrain(TOP, relative(get(TOP), TITLE_H))
                    .constrain(WIDTH, literal(listW(width))).constrain(BOTTOM, relative(get(BOTTOM), -PAD));
            GuiElement<?> content = scroll.getContentElement();
            content.constrain(WIDTH, literal(listW(width)));

            GuiSlider.ScrollBar bar = GuiSlider.vanillaScrollBar(this, Axis.Y);
            bar.container().constrain(TOP, match(scroll.get(TOP))).constrain(BOTTOM, match(scroll.get(BOTTOM)))
                    .constrain(LEFT, relative(scroll.get(RIGHT), 1)).constrain(WIDTH, literal(SCROLL_W));
            bar.slider().setSliderState(scroll.scrollState(Axis.Y)).setScrollableElement(scroll);
            bar.container().setEnabled(() -> scroll.hiddenSize(Axis.Y) > 0);

            GuiElement<?> last = null;
            int group = -1;
            for (Kind k : kinds) {
                int g = LaserModuleGuide.group(k.name());
                if (g != group) {
                    group = g;
                    last = header(content, last, LaserModuleGuide.GROUPS.get(g), width);
                }
                last = row(content, last, k, width);
            }
        }

        @Override
        public void tick(double mouseX, double mouseY) {
            snap.read(menu);
            super.tick(mouseX, mouseY);
        }

        private GuiElement<?> below(GuiElement<?> content, @Nullable GuiElement<?> last, GuiElement<?> e, int gap) {
            e.constrain(LEFT, match(content.get(LEFT)));
            e.constrain(TOP, last == null ? match(content.get(TOP)) : relative(last.get(BOTTOM), gap));
            return e;
        }

        private GuiElement<?> header(GuiElement<?> content, @Nullable GuiElement<?> last, LaserModuleGuide.Group g, int width) {
            GuiElement<?> h = new GuiElement<>(content);
            below(content, last, h, last == null ? 0 : 3);
            h.constrain(WIDTH, literal(listW(width))).constrain(HEIGHT, literal(12));
            GuiText t = new GuiText(h, tr(g.key())).setTextColour(() -> strong(dark())).setShadow(false).setAlignment(Align.LEFT).setTrim(true);
            t.constrain(LEFT, relative(h.get(LEFT), ROW_PAD)).constrain(TOP, relative(h.get(TOP), 1))
                    .constrain(WIDTH, literal(textW(width))).constrain(HEIGHT, literal(9));
            GuiRectangle line = new GuiRectangle(h).fill(() -> rule(dark()));
            line.constrain(LEFT, relative(h.get(LEFT), ROW_PAD)).constrain(RIGHT, relative(h.get(RIGHT), -ROW_PAD))
                    .constrain(BOTTOM, match(h.get(BOTTOM))).constrain(HEIGHT, literal(1));
            return h;
        }

        private GuiElement<?> row(GuiElement<?> content, @Nullable GuiElement<?> last, Kind k, int width) {
            Row r = new Row(content, k);
            below(content, last, r, 1);
            r.constrain(WIDTH, literal(listW(width)));
            GuiRectangle hover = new GuiRectangle(r).fill(HOVER).setEnabled(r::isMouseOver);
            Constraints.bind(hover, r);

            GuiItemStack icon = new GuiItemStack(r, k.icon()).enableStackToolTip(false);
            icon.constrain(LEFT, relative(r.get(LEFT), ROW_PAD)).constrain(TOP, relative(r.get(TOP), ROW_PAD))
                    .constrain(WIDTH, literal(ICON)).constrain(HEIGHT, literal(ICON));

            GuiText name = text(r, () -> k.type().getDisplayName().copy(), () -> strong(dark()), nameW(width));
            name.constrain(LEFT, relative(icon.get(RIGHT), ICON_GAP))
                    .constrain(TOP, dynamic(() -> r.yMin() + ROW_PAD + (name.ySize() <= 9 ? 4 : 0)));

            GuiText tiers = text(r, () -> tierLine(k), () -> body(dark()), textW(width));
            tiers.constrain(LEFT, relative(r.get(LEFT), ROW_PAD))
                    .constrain(TOP, dynamic(() -> Math.max(icon.yMax(), name.yMax()) + 1));
            GuiElement<?> prev = tiers;

            String what = LaserModuleGuide.whatKey(k.name());
            if (what != null) {
                GuiText w = text(r, () -> tr(what), () -> body(dark()), textW(width));
                w.constrain(LEFT, relative(r.get(LEFT), ROW_PAD)).constrain(TOP, relative(prev.get(BOTTOM), 1));
                prev = w;
            }
            if (LaserModules.AOE.equals(k.name())) {
                // #412: the AOE row says how wide this drill goes ("This drill: up to 9x9")
                GuiText lim = text(r, () -> limitLine(k), () -> body(dark()), textW(width));
                lim.constrain(LEFT, relative(r.get(LEFT), ROW_PAD)).constrain(TOP, relative(prev.get(BOTTOM), 1));
                prev = lim;
            }
            GuiText cost = text(r, () -> costLine(k), () -> body(dark()), textW(width));
            cost.constrain(LEFT, relative(r.get(LEFT), ROW_PAD)).constrain(TOP, relative(prev.get(BOTTOM), 1));

            GuiText status = text(r, () -> statusLine(k), () -> statusColour(k), textW(width));
            status.constrain(LEFT, relative(r.get(LEFT), ROW_PAD)).constrain(TOP, relative(cost.get(BOTTOM), 1));
            r.constrain(HEIGHT, dynamic(() -> status.yMax() - r.yMin() + ROW_PAD));
            return r;
        }

        private GuiText text(GuiElement<?> parent, Supplier<Component> text, Supplier<Integer> colour, int w) {
            GuiText t = new GuiText(parent, text).setTextColour(colour).setShadow(false).setAlignment(Align.LEFT).setWrap(true);
            t.constrain(WIDTH, literal(w));
            t.autoHeight();
            return t;
        }

        private Component tierLine(Kind k) {
            LaserModuleGuide.Line l = LaserModuleGuide.tiers(k.tiers());
            Object[] args = l.args().stream().map(t -> (Object) tierWord((Integer) t)).toArray();
            return tr("screen.draconicascension.module_guide.tiers_size", tr(l.key(), args), k.size());
        }

        private Component tierWord(int t) {
            return tr(LaserModuleGuide.tierKey(t)).withStyle(s -> s.withColor(tier(t, dark())));
        }

        /** #412: the drill's size limit, from the live config (the client's copy). */
        private Component limitLine(Kind k) {
            LaserModuleGuide.Line l = LaserModuleGuide.limit(k.name(), LaserDrillConfig.tuning(), snap.drillItemTier, snap.builtIn);
            return l == null ? Component.empty() : tr(l.key(), l.args().toArray());
        }

        private Component costLine(Kind k) {
            if (snap.builtIn) return tr("screen.draconicascension.module_guide.cost.none"); // #401: the Creative drill needs no energy
            LaserModuleGuide.Line l = LaserModuleGuide.cost(k.name(), LaserDrillConfig.moduleCosts(), LaserDrillConfig.extras(), soulboundOp(), k.tiers());
            Object[] args = l.args().stream().map(a -> a instanceof Long n ? (Object) NumberFormat.full(n) : a).toArray();
            return tr(l.key(), args);
        }

        private Component statusLine(Kind k) {
            LaserModuleGuide.Status s = snap.status(k);
            String key = LaserModuleGuide.statusKey(s);
            if (s.builtIn()) return tr(key);
            if (s.fitted() > 0) return tr(key, s.fitted(), s.carried());
            if (s.tooLow()) return tr(key, tierWord(k.tiers().getFirst()));
            return tr(key, s.carried());
        }

        private int statusColour(Kind k) {
            LaserModuleGuide.Status s = snap.status(k);
            if (s.fitted() > 0) return fitted(dark());
            if (s.tooLow()) return warn(dark());
            return s.carried() > 0 ? carried(dark()) : body(dark());
        }
    }

    /** The client has no server config in multiplayer: Soulbound's default then, as its own tooltip does. */
    private static long soulboundOp() {
        try {
            return ConfigFiles.SERVER.isLoaded() ? Soulbound.OP_PER_TRIGGER.get() : Soulbound.OP_PER_TRIGGER.getDefault();
        } catch (RuntimeException e) {
            return Soulbound.OP_PER_TRIGGER.getDefault();
        }
    }

    /** A module kind's row: its tooltip (the module's own text) and a click that shows its recipes in JEI. */
    private static final class Row extends GuiElement<Row> {
        private final Kind kind;

        Row(GuiElement<?> parent, Kind kind) {
            super(parent);
            this.kind = kind;
            setTooltipDelay(10);
            setTooltip(() -> {
                List<Component> tip = new ArrayList<>();
                tip.add(kind.type().getDisplayName().copy().withStyle(ChatFormatting.WHITE));
                String more = LaserModuleGuide.tooltipKey(kind.name());
                if (more != null) tip.add(tr(more).withStyle(ChatFormatting.GRAY));
                if (jeiRecipes != null) tip.addAll(KeyHints.of().click("screen.draconicascension.module_guide.row.click").lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)));
                return tip;
            });
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !isMouseOver() || jeiRecipes == null) return false;
            jeiRecipes.accept(kind.icon().copy());
            return true;
        }
    }
}
