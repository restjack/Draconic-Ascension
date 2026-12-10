package dev.restjack.draconicascension.tank.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiFluidTank;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.SliderState;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.UiFont;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.tank.TankFilterCard;
import dev.restjack.draconicascension.tank.TankLogic;
import dev.restjack.draconicascension.tank.TankMenu;
import dev.restjack.draconicascension.tank.TankTile;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.AnchorPopup;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberBox;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatRow;
import dev.restjack.draconicascension.ui.FlatSlots;
import dev.restjack.draconicascension.ui.SlotRole;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.SidesNet;
import dev.restjack.draconicascension.ui.SidesPicker;
import dev.restjack.draconicascension.ui.SidesPopup;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.XpPanel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Rift Tank screen (#11), 280 x 236. Three pages over one area: Fluids (a row per fluid slot: the fluid, its fill bar,
 * lock and overflow; click a row to pick it for empty buckets), Channel (key colours, scope, Open Vault, tank mode,
 * comparator, alert, Spill, liquid XP and the level history) and Filter (the Fluid Filter Card's list). Right of the
 * page: bucket In / Out, then the upgrade and card slots (#259: the ones the tier lacks are drawn locked). Side column:
 * Sides (the shared 3D sides picker with Off / In / Out / Both, #182), Settings (#259: also what the tank shows and the
 * unit), Info. All state comes from the tile's {@code view} JSON; every click is one JSON action ({@link TankTile#PKT_ACT}).
 */
public class TankScreen extends ContainerGuiProvider<TankMenu> {
    private static final String P = "screen.draconicascension.rift_tank.";
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.rift_tank");
    /** #210: the line under the open page tab (the tank's blue). */
    private static final int TAB_LINE = 0xFF3A8FB7;
    private static final int W = 280, H = 236, PAGE_X = 5, PAGE_Y = 30, PAGE_W = W - 52, PAGE_H = 96, ROW = 18;
    /** #280: the fluid list sits this far inside the page box; the slot columns start level with its first row. */
    static final int LIST_INSET = 2, SLOT_Y = PAGE_Y + LIST_INSET;
    private static final String[] PAGES = {"fluids", "channel", "filter"};
    private static final String[] SCOPES = {"public", "team", "personal"};
    private static final String[] MODES = {"normal", "drain", "cauldron"};
    private static final String[] OVERFLOWS = {"stop", "void", "spill"};
    private static final String[] UNITS = {"mb", "b", "kb"};

    private TankTile tile;
    private int page;
    private String raw = "";
    private JsonObject view = new JsonObject();
    private Supplier<Component> flash;
    private long flashUntil;
    /** #259: the When full menu of a fluid row, and the row it is for. */
    private final AnchorPopup overflowPop = AnchorPopup.of(120, 14 + 3 * 14 + 4);
    private int overflowRow = -1;

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        // #270 (#241): the flat window, not Brandon's Core's bevelled frame; the side column already has the flat tab
        return FlatWindow.root(gui);
    }

    // ------------------------------------------------------------------ view and actions

    private JsonObject v() {
        String s = tile.view.get();
        if (!s.equals(raw)) {
            raw = s;
            try {
                view = JsonParser.parseString(s).getAsJsonObject();
            } catch (RuntimeException e) {
                view = new JsonObject();
            }
            // a refusal from the server ("No team to share with") replaces the click's own message
            String msg = view.has("msg") ? view.get("msg").getAsString() : "";
            if (!msg.isEmpty()) show(tr("err." + msg));
        }
        return view;
    }

    private int num(String k, int d) {
        JsonElement e = v().get(k);
        return e == null || !e.isJsonPrimitive() ? d : e.getAsInt();
    }

    private long big(String k) {
        JsonElement e = v().get(k);
        return e == null || !e.isJsonPrimitive() ? 0 : e.getAsLong();
    }

    private boolean flag(String k) {
        JsonElement e = v().get(k);
        return e != null && e.isJsonPrimitive() && e.getAsBoolean();
    }

    private JsonArray arr(String k) {
        JsonElement e = v().get(k);
        return e != null && e.isJsonArray() ? e.getAsJsonArray() : new JsonArray();
    }

    private int arrInt(String k, int i) {
        JsonArray a = arr(k);
        return i < a.size() ? a.get(i).getAsInt() : -1;
    }

    private boolean linked() {
        return flag("lk");
    }

    /** Sends one action: {@code kv} is key, value pairs. */
    private void send(String a, Object... kv) {
        JsonObject o = new JsonObject();
        o.addProperty("a", a);
        for (int i = 0; i + 1 < kv.length; i += 2) {
            Object val = kv[i + 1];
            if (val instanceof Number n) o.addProperty((String) kv[i], n);
            else if (val instanceof Boolean b) o.addProperty((String) kv[i], b);
            else o.addProperty((String) kv[i], String.valueOf(val));
        }
        String json = o.toString();
        tile.sendPacketToServer(out -> out.writeString(json), TankTile.PKT_ACT);
    }

    private void show(Component c) {
        flash = () -> c;
        flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS;
    }

    private static MutableComponent tr(String k, Object... args) {
        return TOOLKIT.translate(k, args);
    }

    private String amount(long mb) {
        return TankLogic.amount(mb, num("unit", TankLogic.UNIT_B));
    }

    private static Fluid fluid(@Nullable String id) {
        Identifier i = id == null ? null : Identifier.tryParse(id);
        return i == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.getOptional(i).orElse(Fluids.EMPTY);
    }

    private static Fluid fluidOf(JsonObject s, String k) {
        return fluid(s.has(k) ? s.get(k).getAsString() : null);
    }

    private static Component fluidName(Fluid f) {
        return f == Fluids.EMPTY ? tr("empty") : f.getFluidType().getDescription();
    }

    /** A dye's colour; #259: an unset one is the list box fill (it was a dark square on the light theme). */
    private static int dye(int c) {
        return c < 0 || c > 15 ? ListColours.bg() : 0xFF000000 | DyeColor.byId(c).getTextureDiffuseColor();
    }

    private static Component dyeName(int c) {
        return c < 0 || c > 15 ? tr("unset") : Component.translatable("color.minecraft." + DyeColor.byId(c).getName());
    }

    private static <E extends GuiElement<?>> E at(E e, GuiElement<?> p, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(p.get(LEFT), x)).constrain(TOP, relative(p.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    private GuiButton button(GuiElement<?> p, double x, double y, double w, Supplier<Component> label, Supplier<List<Component>> tip,
                             Runnable click, @Nullable Runnable back) {
        Supplier<List<Component>> full = back == null ? tip : () -> {
            List<Component> t = new ArrayList<>(tip.get());
            t.addAll(ScreenKit.hints(KeyHints.cycle()));
            return t;
        };
        GuiButton b = FlatButton.create(p, label).setTooltip(full).onPress(click); // #210: flat
        if (back != null) b.onPress(back, 1);
        return at(b, p, x, y, w, 12);
    }

    private GuiElement<?> pageBox(GuiElement<?> root, int index) {
        Box box = new Box(root);
        at(box, root, PAGE_X, PAGE_Y, PAGE_W, PAGE_H);
        box.setEnabled(() -> page == index);
        return box;
    }

    // ------------------------------------------------------------------ build

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<TankMenu> screenAccess) {
        gui.initStandardGui(W, H);
        TankMenu menu = screenAccess.getMenu();
        tile = menu.tile;
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        // #210: the flat look (style guide 1b): side column, windows, buttons, tabs, slots, status box
        SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, info);
        SidesPopup sidesWin = SidesPopup.create().flat(true);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        side.toggle(() -> FieldCrystalClient.TEX.get(SidesPopup.ICON), sidesWin::isOpen, () -> sidesWin.tip(sides(), faceCodes()), sidesWin::toggle);
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        // Page tabs (flat text tabs sitting on the page box, #210); #259: the tab row holds pages only (#112), so what the
        // tank shows and the unit moved to Settings.
        for (int p = 0; p < PAGES.length; p++) {
            int pi = p;
            GuiButton b = FlatButton.tab(root, () -> tr("page." + PAGES[pi]), () -> TAB_LINE).setToggleMode(() -> page == pi)
                    .setTooltip(() -> List.of(tr("page." + PAGES[pi]), tr("page." + PAGES[pi] + ".info").withStyle(ChatFormatting.GRAY)))
                    // #286: no click message: it put the grey page name over the state (red "Not linked" and its
                    // stripe) for 2 s; the status box holds the state only (style guide, "Status box"), the tab shows the page
                    .onPress(() -> page = pi);
            at(b, root, PAGE_X + p * 52, 15, 50, 15);
        }

        buildFluids(pageBox(root, 0));
        buildChannel(pageBox(root, 1));
        buildFilter(pageBox(root, 2));

        // Slots: bucket In and Out (#259: a faint bucket while empty); the upgrade slot (the shared Upgrade art) and the card
        // slots in the column beside them. A slot the tier lacks is drawn locked. #280: both columns start at SLOT_Y, in line
        // with the first fluid row (they sat 2 px above it, at the page box's top), and keep the rows' 18 px step.
        int sx = W - 44;
        FlatSlots flatSlots = FlatSlots.under(root);
        at(new GhostBucket(root, TankTile.SLOT_IN), root, sx, SLOT_Y, 18, 18);
        at(new GhostBucket(root, TankTile.SLOT_OUT), root, sx, SLOT_Y + 26, 18, 18);
        GuiSlots in = flatSlots.add(GuiSlots.singleSlot(root, screenAccess, menu.bucketIn));
        in.setTooltip(() -> List.of(tr("slot.in"), tr("slot.in.info").withStyle(ChatFormatting.GRAY)));
        Constraints.placeInside(in, root, Constraints.LayoutPos.TOP_LEFT, sx, SLOT_Y);
        GuiSlots out = flatSlots.add(GuiSlots.singleSlot(root, screenAccess, menu.bucketOut));
        out.setTooltip(() -> List.of(tr("slot.out"), tr("slot.out.info").withStyle(ChatFormatting.GRAY)));
        Constraints.placeInside(out, root, Constraints.LayoutPos.TOP_LEFT, sx, SLOT_Y + 26);
        for (int k = 0; k < 1 + TankLogic.CARD_SLOTS; k++) {
            int slot = TankTile.SLOT_UPGRADE + k;
            GuiSlots g = flatSlots.add(GuiSlots.singleSlot(root, screenAccess, menu.extra, k));
            if (k == 0) g.setEmptyIcon(FieldCrystalClient.TEX.get(SlotRole.UPGRADE.icon()));
            g.setEnabled(() -> tile.slotUsable(slot)).setTooltip(() -> slotTip(slot));
            Constraints.placeInside(g, root, Constraints.LayoutPos.TOP_LEFT, sx + 20, SLOT_Y + k * ROW);
            at(new LockedSlot(root), root, sx + 20, SLOT_Y + k * ROW, 18, 18).setEnabled(() -> !tile.slotUsable(slot)).setTooltip(() -> slotTip(slot));
        }

        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(flatSlots::add);
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_CENTER, 0, -7);
        TOOLKIT.playerInvTitle(playInv.container());
        // #210: the soft status box, one row: the state (or a click's message), the channel and its tank count
        at(SoftStatus.create(root, this::statusRow, null).setTooltip(this::statusTip), root, 5, PAGE_Y + PAGE_H + 1, W - 10, 14);

        // last: the windows lie over everything
        sidesWin.attach(TOOLKIT, root, sides(), this::show);
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 170, SidePanel.TITLE + 13 + SidePanel.ROW * 3 + 4 + 13 + SidePanel.ROW * 2, this::show);
        SidePanel.flatHeading(sb, 0, 0, 140, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        // #270 (#248): Sounds and Beams are flat switches with their name, as on every flat Settings window
        SidePanel.flatToggleRow(sb, 0, 13 + SidePanel.ROW, () -> flag("slosh"), () -> setting("slosh", 1), tr("slosh"),
                () -> List.of(tr(flag("slosh") ? "slosh.on" : "slosh.off"), tr("slosh.info").withStyle(ChatFormatting.GRAY)));
        SidePanel.flatToggleRow(sb, 0, 13 + SidePanel.ROW * 2, () -> flag("beam"), () -> setting("beam", 1), tr("beam"),
                () -> List.of(tr(flag("beam") ? "beam.on" : "beam.off"), tr("beam.info").withStyle(ChatFormatting.GRAY)));
        // #259: what the tank shows and the unit, as labelled rows (they sat unlabelled in the tab row)
        int ty = 13 + SidePanel.ROW * 3 + 4;
        SidePanel.flatHeading(sb, 0, ty, 160, tr("settings.fluids"));
        rowLabel(sb, 0, ty + 15, () -> tr("show.row"));
        button(sb, 90, ty + 13, 70, this::showLabel, this::showTip, () -> setting("show", 1), () -> setting("show", -1));
        rowLabel(sb, 0, ty + 15 + SidePanel.ROW, () -> tr("unit"));
        button(sb, 90, ty + 13 + SidePanel.ROW, 70, () -> tr("unit." + UNITS[Math.floorMod(num("unit", 1), 3)]),
                () -> List.of(tr("unit"), tr("unit.info").withStyle(ChatFormatting.GRAY)),
                () -> {
                    send("unit", "d", 1);
                    show(tr("msg.unit"));
                }, () -> {
                    send("unit", "d", -1);
                    show(tr("msg.unit"));
                });
        overflowMenu(overflowPop.attach(TOOLKIT, root, () -> tr("overflow.title", overflowRow + 1)));
        // #204: the Info window grows to its parts in both fonts; #272: what it does, then its numbers in a stats card
        info.stats(this::infoStats).guide("rift_tank").info(TOOLKIT, root, 210, 0, this::infoLines, com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette.BG::text, this::show);
    }

    /** "Auto", or the shown slot's fluid ("Lava"), trimmed to the button. */
    private Component showLabel() {
        int sh = num("show", 0);
        if (sh <= 0) return tr("show.auto");
        JsonArray slots = arr("slots");
        Fluid f = sh <= slots.size() ? fluidOf(slots.get(sh - 1).getAsJsonObject(), "f") : Fluids.EMPTY;
        return f == Fluids.EMPTY ? tr("show.slot", sh) : Component.literal(Texts.trim(UiFont.current(),
                fluidName(f).getString(), 64));
    }

    private List<Component> showTip() {
        int sh = num("show", 0);
        return List.of(tr("show"), (sh <= 0 ? tr("show.auto.info") : tr("show.slot.info", sh)).withStyle(ChatFormatting.GRAY));
    }

    /** #272: the Info window's text, what the tank does (the block tooltip's line). */
    private List<Component> infoLines() {
        return List.of(Component.translatable("tooltip.draconicascension.rift_tank.what"));
    }

    /**
     * #272: the Info window's numbers, a stats card (they were gold "Label: value" lines, #259 / #242): card slots, the
     * most per side, the dimensions it reaches (and the fee away from home when it reaches all), channel energy, owner.
     */
    private List<StatRows.Row> infoStats() {
        List<StatRows.Row> l = new ArrayList<>();
        l.add(StatRows.row(tr("info.cards"), Component.literal(String.valueOf(num("cards", 1)))));
        l.add(StatRows.row(tr("info.rate"), Component.literal(NumberFormat.full(num("maxrate", 0)) + " mB/t")));
        boolean all = flag("crosses");
        l.add(StatRows.row(tr("info.dims"), tr(all ? "info.dims.all" : "info.dims.no")));
        if (all) l.add(StatRows.row(tr("info.fee"), tr("info.fee.value", num("cost", 0))));
        l.add(StatRows.row(tr("info.energy"), Component.literal(NumberFormat.shortNum(big("op")) + " / " + NumberFormat.op(Math.max(1, big("opcap"))))));
        l.add(StatRows.row(tr("info.owner"), Component.literal(v().has("own") ? v().get("own").getAsString() : "-")));
        return l;
    }

    // ------------------------------------------------------------------ Fluids page

    private void buildFluids(GuiElement<?> box) {
        FluidList list = at(new FluidList(box), box, LIST_INSET, LIST_INSET, PAGE_W - 2 * LIST_INSET, PAGE_H - 2 * LIST_INSET);
        // #259: the shared 2 px flat scroll bar at the list's right edge (was a 1 px line drawn by hand)
        FlatButton.Bar bar = FlatButton.scrollBar(box, Axis.Y);
        at(bar.container(), box, PAGE_W - 6, 2, 4, PAGE_H - 4);
        bar.container().setEnabled(() -> list.maxScroll() > 0);
        bar.slider().setSliderState(new SliderState() {
            @Override public double getPos() { return list.maxScroll() == 0 ? 0 : list.scroll / (double) list.maxScroll(); }
            @Override public void setPos(double pos) { list.scroll = (int) Math.round(pos * list.maxScroll()); }
            @Override public double sliderRatio() { return Math.min(1, list.visible() / (double) Math.max(1, arr("slots").size())); }
            @Override public double scrollSpeed() { return 1.0 / Math.max(1, list.maxScroll()); }
            @Override public boolean canScroll(Axis axis) { return list.maxScroll() > 0; }
        }).setScrollableElement(list);
    }

    /** #259: the When full width: the longest word (Stop / Void / Spill) in the screen's font, a caret, padding. */
    private static int overflowCellW(net.minecraft.client.gui.Font font) {
        int w = 0;
        for (String o : OVERFLOWS) w = Math.max(w, font.width(tr("overflow." + o).getString()));
        return w + 15;
    }

    /**
     * One row per fluid slot; click a row to pick it, the lock and When full cells to change them. #259: the lock cell is
     * the HD lock / open lock, the When full cell names the choice and opens a small menu; the flat scroll bar beside it.
     */
    private class FluidList extends GuiElement<FluidList> implements BackgroundRender {
        private int scroll, hover = -1, hoverCell;

        FluidList(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(this::tip);
        }

        private int visible() {
            return Math.max(1, (int) (ySize() / ROW));
        }

        int maxScroll() {
            return linked() ? Math.max(0, arr("slots").size() - visible()) : 0;
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            double x = xMin(), y = yMin();
            JsonArray slots = arr("slots");
            scroll = Math.clamp(scroll, 0, maxScroll());
            hover = -1;
            if (!linked()) {
                // #259: the hint wraps (it was trimmed to one line)
                double ly = y + 3;
                for (var line : r.font().split(tr("not_linked.hint"), (int) xSize() - 6)) {
                    r.drawString(line, x + 3, ly, ListColours.dim(), false);
                    ly += 10;
                }
                return;
            }
            double w = xSize() - (maxScroll() > 0 ? 6 : 0); // room for the scroll bar
            int ow = overflowCellW(r.font());
            double lockX = x + w - ow - 16, ofX = x + w - ow - 1;
            long cap = Math.max(1, big("cap"));
            int pick = num("pick", 0);
            for (int k = 0; k < visible() && scroll + k < slots.size(); k++) {
                int i = scroll + k;
                JsonObject s = slots.get(i).getAsJsonObject();
                double ry = y + k * ROW;
                boolean over = mx >= x && mx < x + w && my >= ry && my < ry + ROW;
                if (over) {
                    hover = i;
                    hoverCell = mx >= ofX ? 2 : mx >= lockX - 1 ? 1 : 0;
                }
                // #210: the picked row lavender with the green bar, hover light grey; flat cells
                if (i == pick) {
                    r.rect(x, ry, w, ROW - 1, ListColours.picked());
                    r.rect(x, ry + 1, 2, ROW - 3, ListColours.pickedBar());
                } else if (over) r.rect(x, ry, w, ROW - 1, ListColours.hover());
                Fluid f = fluidOf(s, "f"), lock = fluidOf(s, "lk");
                Fluid shown = f != Fluids.EMPTY ? f : lock;
                FlatButton.slot(r, x, ry);
                double bx = x + 20, bw = lockX - 3 - bx;
                FlatButton.track(r, bx, ry + 4, bw, 10);
                long a = s.get("a").getAsLong();
                if (shown != Fluids.EMPTY) {
                    drawFluid(r, shown, x + 2, ry + 2, 14, 14, f == Fluids.EMPTY ? 0x60 : 0xFF);
                    if (a > 0) drawFluid(r, shown, bx + 1, ry + 5, (bw - 2) * Math.min(1, a / (double) cap), 8, 0xFF);
                }
                String text = Texts.trim(r.font(), s.has("raw") ? tr("raw").getString() : fluidName(shown).getString() + "  " + amount(a), (int) bw - 4);
                // #259: white with a shadow on the fluid fill only; on the empty track the list's text colour, no shadow
                double fill = shown != Fluids.EMPTY && a > 0 ? (bw - 2) * Math.min(1, a / (double) cap) : 0;
                drawOnFill(r, text, bx + 3, ry + 5, bx + 1 + fill);
                boolean locked = s.has("lk");
                FlatButton.face(r, lockX, ry + 2, 14, 14, over && hoverCell == 1, false, true);
                r.texRect(FlatButton.hdSprite(locked ? "lock" : "lock_open"), lockX + 2, ry + 4, 10, 10);
                int of = Math.floorMod(s.get("of").getAsInt(), 3);
                int oc = FlatButton.face(r, ofX, ry + 2, ow, 14, over && hoverCell == 2, of != 0, true);
                r.drawString(tr("overflow." + OVERFLOWS[of]).getString(), ofX + 4, ry + 5, oc, false);
                FlatButton.CARET.draw(r, ofX + ow - 10, ry + 5, oc);
            }
        }

        /**
         * #259: a fluid row's words over its bar: the part over the fluid fill (left of {@code fillEnd}) white with a
         * shadow, the rest in {@code ListColours.text()} with none, so "Empty 0 B" reads on the light track.
         */
        private void drawOnFill(GuiRender r, String text, double x, double y, double fillEnd) {
            int tw = r.font().width(text);
            if (fillEnd <= x) {
                r.drawString(text, x, y, ListColours.text(), false);
                return;
            }
            if (fillEnd >= x + tw) {
                r.drawString(text, x, y, 0xFFFFFFFF, true);
                return;
            }
            r.pushScissorRect(x - 1, y - 1, fillEnd - x + 1, 10);
            r.drawString(text, x, y, 0xFFFFFFFF, true);
            r.popScissor();
            r.pushScissorRect(fillEnd, y - 1, x + tw + 1 - fillEnd, 10);
            r.drawString(text, x, y, ListColours.text(), false);
            r.popScissor();
        }

        private List<Component> tip() {
            JsonArray slots = arr("slots");
            if (hover < 0 || hover >= slots.size()) return List.of();
            JsonObject s = slots.get(hover).getAsJsonObject();
            List<Component> t = new ArrayList<>();
            if (hoverCell == 1) {
                t.add(tr(s.has("lk") ? "lock.on" : "lock.off"));
                t.add(tr("lock.info").withStyle(ChatFormatting.GRAY));
                t.addAll(ScreenKit.hints(KeyHints.of().click(P + "hint.lock")));
                return t;
            }
            if (hoverCell == 2) {
                int of = Math.floorMod(s.get("of").getAsInt(), 3);
                t.add(tr("overflow").append(": ").append(tr("overflow." + OVERFLOWS[of]).withStyle(ChatFormatting.GOLD)));
                t.add(tr("overflow." + OVERFLOWS[of] + ".info").withStyle(ChatFormatting.GRAY));
                t.addAll(ScreenKit.hints(KeyHints.of().click(P + "hint.overflow")));
                return t;
            }
            t.add(tr("slot", hover + 1).append(": ").append(fluidName(fluidOf(s, "f"))));
            long a = s.get("a").getAsLong(), cap = Math.max(1, big("cap"));
            t.add(Component.literal(NumberFormat.full(a) + " / " + NumberFormat.full(cap) + " mB (" + TankLogic.percent(a, cap) + "%)")
                    .withStyle(ChatFormatting.AQUA));
            long rate = s.get("r").getAsLong();
            if (rate != 0) t.add(tr(rate > 0 ? "rate.in" : "rate.out", NumberFormat.full(Math.abs(rate))).withStyle(ChatFormatting.GRAY));
            if (hover == num("pick", 0)) t.add(tr("picked").withStyle(ChatFormatting.DARK_GRAY));
            else t.addAll(ScreenKit.hints(KeyHints.of().click(P + "pick")));
            return t;
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver() || hover < 0) return false;
            switch (hoverCell) {
                case 1 -> {
                    send("lock", "i", hover);
                    show(tr("msg.lock", hover + 1));
                }
                case 2 -> {
                    // #259: a small menu of the three choices at the cell
                    overflowRow = hover;
                    GuiElement<?> root = getModularGui().getRoot();
                    overflowPop.openAt(mx - root.xMin() - overflowPop.width() + 20, my - root.yMin() + 8);
                }
                default -> {
                    send("pick", "i", hover);
                    show(tr("msg.picked", hover + 1));
                }
            }
            return true;
        }
    }

    /** #259: the When full menu: Stop, Void, Spill as list rows, the row's choice picked; a click sets it and closes. */
    private void overflowMenu(GuiElement<?> pop) {
        GuiElement<?> list = at(FlatButton.box(pop), pop, 3, 14, overflowPop.width() - 6, 3 * 14 + 2);
        for (int o = 0; o < OVERFLOWS.length; o++) {
            int oi = o;
            GuiButton row = FlatRow.create(list, () -> tr("overflow." + OVERFLOWS[oi]), () -> overflowOf(overflowRow) == oi, () -> true)
                    .setTooltip(() -> List.of(tr("overflow." + OVERFLOWS[oi]), tr("overflow." + OVERFLOWS[oi] + ".info").withStyle(ChatFormatting.GRAY)))
                    .onPress(() -> {
                        int cur = overflowOf(overflowRow);
                        if (overflowRow >= 0 && cur >= 0 && cur != oi) {
                            send("of", "i", overflowRow, "d", Math.floorMod(oi - cur, OVERFLOWS.length) == 1 ? 1 : -1);
                            show(tr("msg.overflow", overflowRow + 1));
                        }
                        overflowPop.close();
                    });
            at(row, list, 1, 1 + o * 14, overflowPop.width() - 8, 14);
        }
    }

    /** The When full choice of fluid slot {@code i}, or -1. */
    private int overflowOf(int i) {
        JsonArray slots = arr("slots");
        return i < 0 || i >= slots.size() ? -1 : Math.floorMod(slots.get(i).getAsJsonObject().get("of").getAsInt(), OVERFLOWS.length);
    }

    private static void drawFluid(GuiRender r, Fluid f, double x, double y, double w, double h, int alpha) {
        if (w <= 0) return;
        var sprite = GuiFluidTank.getStillTexture(f);
        if (sprite == null) return;
        Material m = Material.fromSprite(sprite);
        int col = (GuiFluidTank.getColour(f) & 0xFFFFFF) | alpha << 24;
        r.tileSprite(m.renderType(GuiRender::texColType), x, y, x + w, y + h, m.sprite(), col);
    }

    // ------------------------------------------------------------------ Channel page

    private void buildChannel(GuiElement<?> box) {
        new Label(box, () -> tr("key")).place(box, 3, 4);
        for (int c = 0; c < 3; c++) {
            int ci = c;
            GuiButton b = button(box, 34 + c * 15, 2, 13, Component::empty, () -> List.of(tr("key.colour", ci + 1).append(": ")
                            .append(dyeName(arrInt("key", ci))), tr("key.colour.info").withStyle(ChatFormatting.GRAY)),
                    () -> colour(ci, 1), () -> colour(ci, -1));
            new Swatch(b, () -> arrInt("key", ci)).place(b);
        }
        button(box, 82, 2, 52, () -> tr("scope." + SCOPES[Math.floorMod(num("sc", 2), 3)]), () -> List.of(tr("scope").append(": ")
                        .append(tr("scope." + SCOPES[Math.floorMod(num("sc", 2), 3)]).withStyle(ChatFormatting.GOLD)),
                tr("scope." + SCOPES[Math.floorMod(num("sc", 2), 3)] + ".info").withStyle(ChatFormatting.GRAY)),
                () -> setting("scope", 1), () -> setting("scope", -1));
        button(box, 136, 2, 44, () -> tr("vault"), () -> List.of(tr("vault"), tr("vault.info").withStyle(ChatFormatting.GRAY)), () -> {
            send("vault");
            show(tr("msg.vault"));
        }, null);
        button(box, 182, 2, 42, () -> tr("unlink"), () -> List.of(tr("unlink"), tr("unlink.info").withStyle(ChatFormatting.GRAY)), () -> {
            send("unlink");
            show(tr("msg.unlink"));
        }, null);

        new Label(box, () -> tr("mode")).place(box, 3, 20);
        button(box, 34, 18, 52, () -> tr("mode." + MODES[Math.floorMod(num("mode", 0), 3)]), () -> List.of(tr("mode").append(": ")
                        .append(tr("mode." + MODES[Math.floorMod(num("mode", 0), 3)]).withStyle(ChatFormatting.GOLD)),
                tr("mode." + MODES[Math.floorMod(num("mode", 0), 3)] + ".info").withStyle(ChatFormatting.GRAY)),
                () -> setting("mode", 1), () -> setting("mode", -1));
        button(box, 88, 18, 60, () -> num("cmp", 0) == 0 ? tr("cmp.all") : tr("cmp.slot", num("cmp", 0)),
                () -> List.of(tr("cmp"), tr("cmp.info", num("sig", 0)).withStyle(ChatFormatting.GRAY)),
                () -> setting("cmp", 1), () -> setting("cmp", -1));
        button(box, 150, 18, 36, () -> tr("sort"), () -> List.of(tr("sort"), tr("sort.info").withStyle(ChatFormatting.GRAY)),
                () -> setting("sort", 1), null);

        new Label(box, () -> tr("alert")).place(box, 3, 36);
        button(box, 34, 34, 26, () -> tr(flag("al") ? "on" : "off"), () -> List.of(tr("alert"), tr("alert.info").withStyle(ChatFormatting.GRAY)),
                () -> setting("alert", 1), null).setToggleMode(() -> flag("al"));
        button(box, 62, 34, 40, () -> tr(flag("ab") ? "alert.above" : "alert.below"), () -> List.of(tr("alert.dir.info").withStyle(ChatFormatting.GRAY)),
                () -> setting("adir", 1), null);
        button(box, 104, 34, 30, () -> Component.literal(num("apct", 90) + "%"), () -> List.of(tr("alert.pct.info").withStyle(ChatFormatting.GRAY)),
                () -> setting("apct", 1), () -> setting("apct", -1));

        new Label(box, () -> tr("spill")).place(box, 140, 36);
        for (int c = 0; c < 3; c++) {
            int ci = c;
            GuiButton b = button(box, 166 + c * 15, 34, 13, Component::empty, () -> List.of(tr("spill").append(": ")
                            .append(dyeName(arrInt("spill", ci))), tr("spill.info").withStyle(ChatFormatting.GRAY)),
                    () -> spill(ci, 1), () -> spill(ci, -1));
            new Swatch(b, () -> arrInt("spill", ci)).place(b);
        }
        button(box, 212, 34, 12, () -> UiFont.pixel("x"), () -> List.of(tr("spill.clear")), () -> setting("spillclear", 1), null);

        XpPanel.build(TOOLKIT, box, 2, 50, 110, new XpPanel.Host() {
            @Override
            public long xp() {
                return big("xp");
            }

            @Override
            public long tank() {
                return Math.max(1, big("xpcap"));
            }

            @Override
            public boolean editable() {
                if (!linked()) show(tr("not_linked"));
                return linked();
            }

            @Override
            public void say(Component message) {
                show(message);
            }

            @Override
            public void send(int op, int levels) {
                TankScreen.this.send("xp", "op", op, "n", levels);
            }

            @Override
            public @Nullable Component comparator() {
                return null;
            }
        }, true); // #210: flat
        at(new History(box), box, 116, 50, PAGE_W - 118, 44);
    }

    private void colour(int i, int d) {
        send("col", "i", i, "d", d);
        show(tr("msg.col", i + 1));
    }

    private void spill(int i, int d) {
        send("spill", "i", i, "d", d);
        show(tr("msg.spill"));
    }

    private void setting(String a, int d) {
        send(a, "d", d);
        show(tr("msg." + a));
    }

    /** The level of every fluid slot over the last hour (one sample a minute, #17). */
    private class History extends GuiElement<History> implements BackgroundRender {
        History(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> List.of(tr("history"), tr("history.info").withStyle(ChatFormatting.GRAY)));
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            double x = xMin(), y = yMin(), w = xSize(), h = ySize();
            FlatButton.rounded(r, x, y, w, h, ListColours.bg(), ListColours.edge()); // #259: the flat list box
            JsonArray hist = arr("hist"), slots = arr("slots");
            double step = (w - 4) / (TankLogic.SAMPLES - 1.0);
            for (int i = 0; i < hist.size(); i++) {
                JsonObject s = i < slots.size() ? slots.get(i).getAsJsonObject() : null;
                Fluid f = s == null ? Fluids.EMPTY : fluidOf(s, "f");
                int col = f == Fluids.EMPTY ? ListColours.dim() : 0xFF000000 | GuiFluidTank.getColour(f);
                if (f.isSame(Fluids.LAVA)) col = 0xFFFF7A1A;
                col = ListColours.on(col); // #259: darkened to read on the light list box
                JsonArray row = hist.get(i).getAsJsonArray();
                for (int k = 0; k < row.size(); k++) {
                    int p = row.get(k).getAsInt();
                    if (p <= 0) continue;
                    r.rect(x + 2 + k * step, y + h - 2 - (h - 4) * p / 100.0, Math.max(1, step), 1, col);
                }
            }
            r.drawString(tr("history.short").getString(), x + 3, y + 2, ListColours.dim(), false);
            // #287: an empty graph says why (not linked, or nothing stored all hour), wrapped under the "1 h" label
            int[][] rows = new int[hist.size()][];
            for (int i = 0; i < hist.size(); i++) {
                JsonArray row = hist.get(i).getAsJsonArray();
                rows[i] = new int[row.size()];
                for (int k = 0; k < row.size(); k++) rows[i][k] = row.get(k).getAsInt();
            }
            String note = TankLogic.historyNote(linked(), rows);
            if (note == null) return;
            var lines = r.font().split(tr("history." + note), (int) w - 6);
            for (int i = 0; i < Math.min(lines.size(), (int) ((h - 14) / 10)); i++)
                r.drawString(lines.get(i), x + 3, y + 13 + i * 10, ListColours.dim(), false);
        }
    }

    // ------------------------------------------------------------------ Filter page

    private void buildFilter(GuiElement<?> box) {
        button(box, 2, 2, 60, () -> tr(filterAllow() ? "filter.allow" : "filter.block"),
                () -> List.of(tr("filter.mode"), tr(filterAllow() ? "filter.allow.info" : "filter.block.info").withStyle(ChatFormatting.GRAY)),
                () -> filter("fmode", -1), null);
        button(box, 64, 2, 70, () -> tr("filter.add"), () -> List.of(tr("filter.add"), tr("filter.add.info").withStyle(ChatFormatting.GRAY)),
                () -> filter("fadd", -1), null);
        at(FlatButton.box(box), box, 2, 16, PAGE_W - 4, PAGE_H - 18); // #259: the rounded list box (was sharp corners)
        at(new FilterList(box), box, 2, 16, PAGE_W - 4, PAGE_H - 18);
    }

    private @Nullable JsonObject filterView() {
        JsonElement e = v().get("filter");
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
    }

    private boolean filterAllow() {
        JsonObject f = filterView();
        return f == null || f.get("allow").getAsBoolean();
    }

    private void filter(String a, int i) {
        if (filterView() == null) {
            show(tr("msg.no_filter"));
            return;
        }
        send(a, "i", i);
        show(tr("msg." + a));
    }

    private class FilterList extends GuiElement<FilterList> implements BackgroundRender {
        private int hover = -1;

        FilterList(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> hover < 0 ? List.of() : ScreenKit.hints(KeyHints.of().click(P + "filter.remove")));
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            double x = xMin(), y = yMin(), w = xSize();
            hover = -1;
            JsonObject f = filterView();
            if (f == null) {
                r.drawString(Texts.trim(r.font(), tr("filter.none").getString(), (int) w - 6), x + 3, y + 3, ListColours.dim(), false);
                return;
            }
            JsonArray l = f.getAsJsonArray("list");
            if (l.isEmpty()) r.drawString(Texts.trim(r.font(), tr("filter.empty").getString(), (int) w - 6), x + 3, y + 3, ListColours.dim(), false);
            double cw = (w - 4) / 2;
            for (int i = 0; i < l.size(); i++) {
                double cx = x + 2 + (i % 2) * cw, cy = y + 2 + (i / 2) * 11;
                boolean over = mx >= cx && mx < cx + cw && my >= cy && my < cy + 11;
                if (over) {
                    hover = i;
                    r.rect(cx, cy, cw, 11, ListColours.hover());
                }
                r.drawString(Texts.trim(r.font(), TankFilterCard.describe(l.get(i).getAsString()).getString(), (int) cw - 4),
                        cx + 2, cy + 2, ListColours.text(), false);
            }
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver() || hover < 0) return false;
            filter("fdel", hover);
            return true;
        }
    }

    // ------------------------------------------------------------------ sides (#182)

    private int[] faceCodes() {
        int[] c = new int[6];
        JsonArray s = arr("sides");
        for (int f = 0; f < 6; f++) c[f] = f < s.size() ? s.get(f).getAsInt() : TankLogic.IN;
        return c;
    }

    private SidesPicker picker;

    /** Off / In / Out / Both by world side, the same states as the Rift Vault; Shift-click a side changes its rate. */
    private SidesPicker sides() {
        if (picker != null) return picker;
        picker = SidesPicker.world(SideControl.VAULT, new SidesPicker.Host() {
            @Override
            public int code(int side) {
                return faceCodes()[side];
            }

            @Override
            public boolean change(int side, int code, boolean back) {
                if (NumberBox.ctrl() && !NumberBox.shift()) {
                    send("sfluid", "i", side, "d", back ? -1 : 1);
                    show(tr("msg.side_fluid", sideName(side)));
                    return true;
                }
                if (NumberBox.shift()) {
                    send("rate", "i", side, "d", back ? -1 : 1, "big", NumberBox.ctrl());
                    show(tr("msg.rate", sideName(side)));
                    return true;
                }
                send("side", "i", side, "v", code);
                return true;
            }

            @Override
            public void say(Component message) {
                show(message);
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return tr("side." + SideControl.VAULT.code(mode));
            }

            @Override
            public Component detail(int side) {
                int rate = arrInt("rates", side);
                JsonArray sf = arr("sfl");
                String f = side < sf.size() ? sf.get(side).getAsString() : "";
                Identifier id = f.isEmpty() ? null : Identifier.tryParse(f);
                Component what = id == null ? tr("side.any_fluid") : fluidName(BuiltInRegistries.FLUID.getOptional(id).orElse(Fluids.EMPTY));
                return tr("side.rate", rate < 0 ? "?" : NumberFormat.full(rate)).append(" \u00b7 ").append(what);
            }

            @Override
            public List<Component> notes() {
                List<Component> n = new ArrayList<>();
                n.add(tr("sides.info"));
                n.addAll(ScreenKit.hints(KeyHints.of().shiftClick(P + "hint.rate_up").shiftRightClick(P + "hint.rate_down")
                        .ctrlShiftClick(P + "hint.rate_big").ctrlClick(P + "hint.side_fluid")));
                if (num("mode", 0) == TankLogic.DRAIN) n.add(tr("sides.drain"));
                return n;
            }
        }).look(SidesPicker.Look.theme(0xFF3A8FB7)).at(tile::getBlockPos, SidesNet.Flow.FLUIDS);
        return picker;
    }

    private static Component sideName(int side) {
        return Component.translatable("ui.draconicascension.sides.face." + Direction.from3DDataValue(side).getName());
    }

    // ------------------------------------------------------------------ small parts

    /** #259: a Settings row's name, left of its button. */
    private static void rowLabel(GuiElement<?> body, double x, double y, Supplier<Component> text) {
        at(new GuiText(body, text).setTextColour(GuiToolkit.Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                body, x, y, 86, 9);
    }

    /** #259: a slot's tooltip: the upgrade slot (the shared Upgrade role), a card slot, or a slot the tier lacks. */
    private List<Component> slotTip(int slot) {
        int tier = tile.tier();
        if (slot == TankTile.SLOT_UPGRADE) {
            boolean open = TankLogic.upgradeSlotOpen(tier);
            return List.of(Component.translatable(SlotRole.UPGRADE.lineKey(), tr("slot.upgrade.effect")),
                    tr(open ? "slot.upgrade.info" : "slot.upgrade.top").withStyle(ChatFormatting.GRAY));
        }
        int j = slot - TankTile.SLOT_CARD, n = Math.min(TankLogic.CARD_SLOTS, tile.tuning().cardSlots()[TankLogic.tier(tier)]);
        if (!tile.slotUsable(slot)) return List.of(tr("slot.card.locked", j + 1), tr("slot.card.locked.info", n).withStyle(ChatFormatting.GRAY));
        List<Component> t = new ArrayList<>(List.of(tr("slot.card", j + 1), tr("slot.card.info").withStyle(ChatFormatting.GRAY)));
        if (!TankLogic.cardSlotOpen(tile.tuning(), tier, j)) t.add(tr("slot.card.over", n).withStyle(ChatFormatting.GOLD));
        return t;
    }

    /** #259: a slot the tier lacks: the flat slot, faded, with the HD lock. */
    private static class LockedSlot extends GuiElement<LockedSlot> implements BackgroundRender {
        LockedSlot(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            FlatButton.rounded(r, xMin(), yMin(), 18, 18, FlatButton.cardFill(), FlatButton.edge());
            r.texRect(FlatButton.hdSprite("lock"), xMin() + 4, yMin() + 4, 10, 10, 0xA0FFFFFF);
        }
    }

    /** #259: a faint bucket in an empty bucket slot (In / Out), so the slot says what it takes. Drawn under the slot's item. */
    private class GhostBucket extends GuiElement<GhostBucket> implements BackgroundRender {
        private static final ItemStack BUCKET = new ItemStack(Items.BUCKET);
        private final int slot;

        GhostBucket(@NotNull GuiParent<?> parent, int slot) {
            super(parent);
            this.slot = slot;
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            if (!tile.items.getStackInSlot(slot).isEmpty()) return;
            double x = xMin() + 1, y = yMin() + 1;
            r.renderItem(BUCKET, x, y, 16);
            // a cover in the flat slot's own fill (FlatButton.slot) fades the bucket; a step up so it lies over the item
            r.pose().pushPose();
            r.pose().translate(0, 0, 1);
            r.rect(x, y, 16, 16, BCConfig.darkMode ? 0xB022242C : 0xB0D3D6E2);
            r.pose().popPose();
        }
    }

    /** A page backing. */
    private static class Box extends GuiElement<Box> implements BackgroundRender {
        Box(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            FlatButton.rounded(r, xMin(), yMin(), xSize(), ySize(), FlatButton.cardFill(), FlatButton.edge()); // #210
        }
    }

    private static class Label extends GuiElement<Label> implements BackgroundRender {
        private final Supplier<Component> text;

        Label(@NotNull GuiParent<?> parent, Supplier<Component> text) {
            super(parent);
            this.text = text;
        }

        void place(GuiElement<?> p, double x, double y) {
            at(this, p, x, y, 30, 9);
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            r.drawString(Texts.trim(r.font(), text.get().getString(), (int) xSize()), xMin(), yMin(), ListColours.dim(), false);
        }
    }

    /** A dye colour square inside a key button. */
    private static class Swatch extends GuiElement<Swatch> implements BackgroundRender {
        private final java.util.function.IntSupplier colour;

        Swatch(@NotNull GuiParent<?> parent, java.util.function.IntSupplier colour) {
            super(parent);
            this.colour = colour;
        }

        void place(GuiElement<?> b) {
            at(this, b, 2, 2, 9, 8);
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            int c = colour.getAsInt();
            if (c < 0 || c > 15) {
                // #259: unset: the list box colours and a grey "?" in the pixel font, on both themes
                FlatButton.rounded(r, xMin(), yMin(), xSize(), ySize(), ListColours.bg(), ListColours.edge());
                Component q = UiFont.pixel("?");
                r.drawString(q, xMin() + (xSize() - r.font().width(q)) / 2.0 + 0.5, yMin(), ListColours.dim(), false);
                return;
            }
            r.rect(xMin(), yMin(), xSize(), ySize(), dye(c));
        }
    }

    private String statusKey() {
        return TankLogic.STATUS_KEYS[Math.clamp(num("st", 1), 0, TankLogic.STATUS_KEYS.length - 1)];
    }

    private StatusState statusState() {
        return TankLogic.statusState(num("st", 1));
    }

    /** #210: the status row: a click's message for a moment, else the state word (its icon in front) · channel · tank count. */
    private Component statusRow() {
        if (flash != null && ScreenClock.millis() < flashUntil) return flash.get();
        MutableComponent row = StatusBox.paint(Component.literal(StatusBox.prefixed(tr("status." + statusKey()).getString(), statusState())), statusState());
        // #280: the channel words in the box's text colour (the list grey did not read on the green tint)
        if (linked()) row.append(StatusBox.detail(Component.literal("  \u00b7  " + (v().has("name") ? v().get("name").getAsString() : "") + "  "
                + tr("tanks", num("members", 1)).getString())));
        return row;
    }

    private List<Component> statusTip() {
        return List.of(StatusBox.paint(tr("status." + statusKey()), statusState()), tr("status." + statusKey() + ".info").withStyle(ChatFormatting.GRAY));
    }

    public static class Screen extends DaContainerScreen<TankMenu> {
        private final TankScreen view;

        public Screen(TankMenu menu, Inventory inv, Component title) {
            this(menu, inv, title, new TankScreen());
        }

        private Screen(TankMenu menu, Inventory inv, Component title, TankScreen view) {
            super(menu, inv, view);
            this.view = view;
            getModularGui().setGuiTitle(title);
        }

        /** Screen export (#210): opens page {@code p} (0 Fluids, 1 Channel, 2 Filter). */
        public void exportPage(int p) {
            view.page = Math.clamp(p, 0, PAGES.length - 1);
        }
    }
}
