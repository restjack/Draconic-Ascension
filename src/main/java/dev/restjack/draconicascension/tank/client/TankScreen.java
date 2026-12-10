package dev.restjack.draconicascension.tank.client;

import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiFluidTank;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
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
import dev.restjack.draconicascension.ui.DaContainerScreen;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberBox;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatSlots;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.SidePanel;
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
 * page: bucket In / Out, then the upgrade and card slots. Side column: Sides (the shared 3D sides picker with Off / In /
 * Out / Both, #182), Settings, Info. All state comes from the tile's {@code view} JSON; every click is one JSON action
 * ({@link TankTile#PKT_ACT}).
 */
public class TankScreen extends ContainerGuiProvider<TankMenu> {
    private static final String P = "screen.draconicascension.rift_tank.";
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.rift_tank");
    /** #210: the line under the open page tab (the tank's blue). */
    private static final int TAB_LINE = 0xFF3A8FB7;
    private static final int W = 280, H = 236, PAGE_X = 5, PAGE_Y = 30, PAGE_W = W - 52, PAGE_H = 96, ROW = 18;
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

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
        GuiTexture bg = new GuiTexture(root.getContentElement(), BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
        Constraints.bind(bg, root.getContentElement());
        return root;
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
        flashUntil = System.currentTimeMillis() + StatusBox.FLASH_MS;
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

    private static int dye(int c) {
        return c < 0 || c > 15 ? 0xFF404040 : 0xFF000000 | DyeColor.byId(c).getTextureDiffuseColor();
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

        // Page tabs (flat text tabs sitting on the page box, #210) and the unit button.
        for (int p = 0; p < PAGES.length; p++) {
            int pi = p;
            GuiButton b = FlatButton.tab(root, () -> tr("page." + PAGES[pi]), () -> TAB_LINE).setToggleMode(() -> page == pi)
                    .setTooltip(() -> List.of(tr("page." + PAGES[pi]), tr("page." + PAGES[pi] + ".info").withStyle(ChatFormatting.GRAY)))
                    .onPress(() -> {
                        page = pi;
                        show(tr("page." + PAGES[pi]));
                    });
            at(b, root, PAGE_X + p * 52, 15, 50, 15);
        }
        button(root, PAGE_X + 158, 16, 44, this::showLabel, this::showTip, () -> setting("show", 1), () -> setting("show", -1));
        button(root, PAGE_X + PAGE_W - 24, 16, 24, () -> tr("unit." + UNITS[Math.floorMod(num("unit", 1), 3)]),
                () -> List.of(tr("unit"), tr("unit.info").withStyle(ChatFormatting.GRAY)),
                () -> send("unit", "d", 1), () -> send("unit", "d", -1));

        buildFluids(pageBox(root, 0));
        buildChannel(pageBox(root, 1));
        buildFilter(pageBox(root, 2));

        // Slots: bucket In and Out; the upgrade slot and the card slots in the column beside them.
        int sx = W - 44;
        FlatSlots flatSlots = FlatSlots.under(root);
        GuiSlots in = flatSlots.add(GuiSlots.singleSlot(root, screenAccess, menu.bucketIn));
        in.setTooltip(() -> List.of(tr("slot.in"), tr("slot.in.info").withStyle(ChatFormatting.GRAY)));
        Constraints.placeInside(in, root, Constraints.LayoutPos.TOP_LEFT, sx, PAGE_Y);
        GuiSlots out = flatSlots.add(GuiSlots.singleSlot(root, screenAccess, menu.bucketOut));
        out.setTooltip(() -> List.of(tr("slot.out"), tr("slot.out.info").withStyle(ChatFormatting.GRAY)));
        Constraints.placeInside(out, root, Constraints.LayoutPos.TOP_LEFT, sx, PAGE_Y + 26);
        GuiSlots extra = flatSlots.add(new GuiSlots(root, screenAccess, menu.extra, 1));
        extra.setTooltip(() -> List.of(tr("slot.cards"), tr("slot.upgrade.info").withStyle(ChatFormatting.GRAY),
                tr("slot.cards.info", num("cards", 1)).withStyle(ChatFormatting.GRAY)));
        Constraints.placeInside(extra, root, Constraints.LayoutPos.TOP_LEFT, sx + 20, PAGE_Y - 4);

        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(flatSlots::add);
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_CENTER, 0, -7);
        TOOLKIT.playerInvTitle(playInv.container());
        // #210: the soft status box, one row: the state (or a click's message), the channel and its tank count
        at(SoftStatus.create(root, this::statusRow, null).setTooltip(this::statusTip), root, 5, PAGE_Y + PAGE_H + 1, W - 10, 14);

        // last: the windows lie over everything
        sidesWin.attach(TOOLKIT, root, sides(), this::show);
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 150, SidePanel.TITLE + 13 + SidePanel.ROW * 3 + 4, this::show);
        SidePanel.flatHeading(sb, 0, 0, 140, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        button(sb, 0, 13 + SidePanel.ROW + 2, 140, () -> tr(flag("slosh") ? "slosh.on" : "slosh.off"),
                () -> List.of(tr("slosh"), tr("slosh.info").withStyle(ChatFormatting.GRAY)), () -> setting("slosh", 1), null);
        button(sb, 0, 13 + SidePanel.ROW * 2 + 2, 140, () -> tr(flag("beam") ? "beam.on" : "beam.off"),
                () -> List.of(tr("beam"), tr("beam.info").withStyle(ChatFormatting.GRAY)), () -> setting("beam", 1), null);
        // #204: the Info window grows to its text in both fonts
        GuiElement<?> ib = info.attach(TOOLKIT, root, 210, () -> SidePanel.windowHeight(infoLines(), 202, SidePanel.TITLE + 60), this::show);
        SidePanel.textFill(ib, this::infoLines, com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette.BG::text);
    }

    /** "Auto", or the shown slot's fluid ("Lava"), trimmed to the button. */
    private Component showLabel() {
        int sh = num("show", 0);
        if (sh <= 0) return tr("show.auto");
        JsonArray slots = arr("slots");
        Fluid f = sh <= slots.size() ? fluidOf(slots.get(sh - 1).getAsJsonObject(), "f") : Fluids.EMPTY;
        return f == Fluids.EMPTY ? tr("show.slot", sh) : Component.literal(Texts.trim(UiFont.current(),
                fluidName(f).getString(), 38));
    }

    private List<Component> showTip() {
        int sh = num("show", 0);
        return List.of(tr("show"), (sh <= 0 ? tr("show.auto.info") : tr("show.slot.info", sh)).withStyle(ChatFormatting.GRAY));
    }

    private List<Component> infoLines() {
        List<Component> l = new ArrayList<>();
        l.add(line("info.cards", Component.literal(String.valueOf(num("cards", 1)))));
        l.add(line("info.rate", Component.literal(NumberFormat.full(num("maxrate", 0)) + " mB/t")));
        l.add(line("info.dims", tr(flag("crosses") ? "info.dims.yes" : "info.dims.no", num("cost", 0))));
        l.add(line("info.energy", Component.literal(NumberFormat.shortNum(big("op")) + " / " + NumberFormat.op(Math.max(1, big("opcap"))))));
        l.add(line("info.owner", Component.literal(v().has("own") ? v().get("own").getAsString() : "")));
        return l;
    }

    /**
     * "Cards: 4": #259 / #242 the label in gold through {@code ListColours.on} (as the Solar Crystal's, #209) and the value
     * in the window's own text colour, so both read on the light theme (were raw GOLD and GRAY, made for dark).
     */
    private static Component line(String label, Component value) {
        return Component.empty().append(tr(label).withColor(ListColours.on(0xFFFFAA00) & 0xFFFFFF)).append(": ").append(value.copy());
    }

    // ------------------------------------------------------------------ Fluids page

    private void buildFluids(GuiElement<?> box) {
        at(new FluidList(box), box, 2, 2, PAGE_W - 4, PAGE_H - 4);
    }

    /** One row per fluid slot; click a row to pick it, the lock and overflow cells to change them. */
    private class FluidList extends GuiElement<FluidList> implements BackgroundRender {
        private int scroll, hover = -1, hoverCell;

        FluidList(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(this::tip);
        }

        private int visible() {
            return Math.max(1, (int) (ySize() / ROW));
        }

        @Override
        public void renderBackground(GuiRender r, double mx, double my, float pt) {
            double x = xMin(), y = yMin(), w = xSize();
            JsonArray slots = arr("slots");
            scroll = Math.clamp(scroll, 0, Math.max(0, slots.size() - visible()));
            hover = -1;
            if (!linked()) {
                r.drawString(Texts.trim(r.font(), tr("not_linked.hint").getString(), (int) w - 6), x + 3, y + 3, ListColours.dim(), false);
                return;
            }
            long cap = Math.max(1, big("cap"));
            int pick = num("pick", 0);
            for (int k = 0; k < visible() && scroll + k < slots.size(); k++) {
                int i = scroll + k;
                JsonObject s = slots.get(i).getAsJsonObject();
                double ry = y + k * ROW;
                boolean over = mx >= x && mx < x + w && my >= ry && my < ry + ROW;
                if (over) {
                    hover = i;
                    hoverCell = mx >= x + w - 15 ? 2 : mx >= x + w - 29 ? 1 : 0;
                }
                // #210: the picked row lavender with the green bar, hover light grey; flat cells
                if (i == pick) {
                    r.rect(x, ry, w, ROW - 1, ListColours.picked());
                    r.rect(x, ry + 1, 2, ROW - 3, ListColours.pickedBar());
                } else if (over) r.rect(x, ry, w, ROW - 1, ListColours.hover());
                Fluid f = fluidOf(s, "f"), lock = fluidOf(s, "lk");
                Fluid shown = f != Fluids.EMPTY ? f : lock;
                FlatButton.slot(r, x, ry);
                double bx = x + 20, bw = w - 20 - 31;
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
                int lc = FlatButton.face(r, x + w - 29, ry + 3, 12, 12, over && hoverCell == 1, locked, true);
                r.drawString(locked ? "L" : "-", x + w - 23 - r.font().width(locked ? "L" : "-") / 2.0, ry + 5, lc, false);
                int of = Math.floorMod(s.get("of").getAsInt(), 3);
                int oc = FlatButton.face(r, x + w - 15, ry + 3, 12, 12, over && hoverCell == 2, of != 0, true);
                String ofw = tr("overflow." + OVERFLOWS[of] + ".short").getString();
                r.drawString(ofw, x + w - 9 - r.font().width(ofw) / 2.0, ry + 5, oc, false);
            }
            if (slots.size() > visible()) {
                double th = ySize() * visible() / slots.size();
                r.rect(x + w - 1, y + ySize() * scroll / slots.size(), 1, th, ListColours.dim());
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
                t.addAll(ScreenKit.hints(KeyHints.cycle()));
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
                    send("of", "i", hover, "d", button == 1 ? -1 : 1);
                    show(tr("msg.overflow", hover + 1));
                }
                default -> {
                    send("pick", "i", hover);
                    show(tr("msg.picked", hover + 1));
                }
            }
            return true;
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double sx, double sy) {
            if (!isMouseOver()) return false;
            scroll -= (int) Math.signum(sy);
            return true;
        }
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
        button(box, 212, 34, 12, () -> Component.literal("x"), () -> List.of(tr("spill.clear")), () -> setting("spillclear", 1), null);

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
            r.borderRect(x, y, w, h, 1, ListColours.bg(), ListColours.edge());
            JsonArray hist = arr("hist"), slots = arr("slots");
            double step = (w - 4) / (TankLogic.SAMPLES - 1.0);
            for (int i = 0; i < hist.size(); i++) {
                JsonObject s = i < slots.size() ? slots.get(i).getAsJsonObject() : null;
                Fluid f = s == null ? Fluids.EMPTY : fluidOf(s, "f");
                int col = f == Fluids.EMPTY ? ListColours.dim() : 0xFF000000 | GuiFluidTank.getColour(f);
                if (f.isSame(Fluids.LAVA)) col = 0xFFFF7A1A;
                JsonArray row = hist.get(i).getAsJsonArray();
                for (int k = 0; k < row.size(); k++) {
                    int p = row.get(k).getAsInt();
                    if (p <= 0) continue;
                    r.rect(x + 2 + k * step, y + h - 2 - (h - 4) * p / 100.0, Math.max(1, step), 1, col);
                }
            }
            r.drawString(tr("history.short").getString(), x + 3, y + 2, ListColours.dim(), false);
        }
    }

    // ------------------------------------------------------------------ Filter page

    private void buildFilter(GuiElement<?> box) {
        button(box, 2, 2, 60, () -> tr(filterAllow() ? "filter.allow" : "filter.block"),
                () -> List.of(tr("filter.mode"), tr(filterAllow() ? "filter.allow.info" : "filter.block.info").withStyle(ChatFormatting.GRAY)),
                () -> filter("fmode", -1), null);
        button(box, 64, 2, 70, () -> tr("filter.add"), () -> List.of(tr("filter.add"), tr("filter.add.info").withStyle(ChatFormatting.GRAY)),
                () -> filter("fadd", -1), null);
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
            r.borderRect(x, y, w, ySize(), 1, ListColours.bg(), ListColours.edge());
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
            r.rect(xMin(), yMin(), xSize(), ySize(), dye(c));
            if (c < 0) r.drawString("?", xMin() + 2, yMin(), 0xFFFFFFFF, false);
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
        if (flash != null && System.currentTimeMillis() < flashUntil) return flash.get();
        MutableComponent row = StatusBox.paint(Component.literal(StatusBox.prefixed(tr("status." + statusKey()).getString(), statusState())), statusState());
        if (linked()) row.append(Component.literal("  \u00b7  " + (v().has("name") ? v().get("name").getAsString() : "") + "  "
                + tr("tanks", num("members", 1)).getString()).withColor(ListColours.dim() & 0xFFFFFF));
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
