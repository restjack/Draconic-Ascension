package dev.restjack.draconicascension.rift.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import static dev.restjack.draconicascension.gadget.client.GadgetView.good;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.ChannelList;
import dev.restjack.draconicascension.ui.ChannelMembers;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.ControlPanel;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.ui.DaScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberBox;
import dev.restjack.draconicascension.ui.NumberInput;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.ui.LocateButton;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.SidesPicker;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.GuidePages;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.SidesPopup;
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.rift.RiftNode;
import dev.restjack.draconicascension.vault.RiftListLogic;
import dev.restjack.draconicascension.ui.UiSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Every Rift screen (rule 5): Fusion Conductor style like the Ward Crystal screen (Brandon's Core modular GUI, theme +
 * info + help top right, DE energy bar, 16 px icon toggles green = on / grey + red corner = off, a status line for every
 * click, tooltips everywhere). 312 x 236, fits 320 x 240. Pages: Link, Sides, Network, Channel, and Source / Void on a
 * Creative crystal (#172: the Rift Meter's Device page went with the Meter, #107). State comes from RiftNet as JSON; controls change the local copy at once and the server answers.
 */
final class RiftScreen extends DaScreen {
    private final View view;
    private int poll;

    RiftScreen(BlockPos pos) {
        this(new View(pos));
    }

    private RiftScreen(View view) {
        super(view);
        this.view = view;
        getModularGui().setGuiTitle(view.title());
    }

    @Override
    public void tick() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || view.closed
                || (!(mc.level.getBlockEntity(view.pos) instanceof RiftNode) || mc.player.distanceToSqr(view.pos.getCenter()) > 15 * 15)) {
            onClose();
            return;
        }
        super.tick();
        if (++poll % 10 == 0) view.send(view.pageName());
    }

    void receive(JsonObject msg) {
        view.receive(msg);
    }

    /**
     * Pages: tabs, then the two side-button pages (#86). EXTRAS (4) is gone (its parts moved to Settings / Info / the side);
     * DEVICE (5) went with the Rift Meter (#107, #172). The slot numbers stay so saved pages keep their place.
     */
    static final int CRYSTAL = 0, LINK = 0, SIDES = 1, NETWORK = 2, CHANNEL = 3, VOID = 6, SETTINGS = 7, INFO = 8;

    private static final class View implements GuiProvider {
        /** #487: the Control panel (crystals); the status line asks it first, so the status, the panel and the tab agree. */
        private ControlPanel control;
        private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.rift");
        /** The lang prefix of {@link #TOOLKIT}, with the dot. */
        private static final String P = "screen.draconicascension.rift.";
        /** #86: 293 wide (was 312; the hidden energy bar's 19 px strip is gone), so with the side tab it still fits 320. */
        private static final int W = 293, H = 236;
        /** Pages keep their old x numbers (content from 24); they are drawn this much further left. */
        private static final int SHIFT = 19;
        /** #248: the Settings page's comparator label and its Buffer fill / Flow pill ({@code ScreenTextFitTest} checks the words fit). */
        static final int CMP_LABEL_W = 60, CMP_PILL_W = 164;
        /** Flow colours (in / out) of the graph and the Network rows; box and text colours come from {@code ListColours} (#177). */
        private static final int IN_C = 0xFFC890FF, OUT_C = 0xFF4FF0E0;
        private static final String[] MODE_ICON = {"mode_in", "mode_out", "mode_both"};
        private static final String[] VIS_ICON = {UiIcons.SCOPE_PERSONAL.sprite(), UiIcons.SCOPE_TEAM.sprite(), UiIcons.SCOPE_PUBLIC.sprite()};
        private static final String[] BAL_ICON = {"bal_priority", "bal_rr", "bal_even", "bal_lowest"};
        private static final String[] ROLE_KEYS = {"owner", "manager", "member", "none"};
        private static int lastTab;

        final BlockPos pos;
        private JsonObject s = dev.restjack.draconicascension.ScreenPlaceholders.rift(); // #173: checked by ScreenPlaceholdersTest
        private boolean loaded, closed;
        private int tab;
        private Component flash;
        private long flashUntil;
        private String nameText = "", playerText = "";
        private GuiList<Integer> netRows;
        /** Shared channel parts (#93): the Link page's channel list and the Channel page's members and roles. */
        private ChannelList chanRows;
        private ChannelMembers roleRows;
        private boolean deleteArmed;

        View(BlockPos pos) {
            this.pos = pos;
            tab = lastTab;
            if (!tabs().contains(tab)) tab = tabs().get(0);
        }

        Component title() {
            var level = Minecraft.getInstance().level;
            if (level == null) return Component.translatable("screen.draconicascension.rift.remote");
            return level.getBlockState(pos).getBlock().getName();
        }

        /** 0 crystal; from the block before the first state arrives. (#172: an old Meter or Rift Cell turns into its new block before it can be clicked.) */
        private int kind() {
            if (s.has("kind")) return s.get("kind").getAsInt();
            var level = Minecraft.getInstance().level;
            return level != null && level.getBlockEntity(pos) instanceof RiftNode n ? n.riftKind() : 0;
        }

        /** A Creative Rift Crystal in Void mode (#128; from the state, or the tile before the first state arrives). */
        private boolean isVoid() {
            if (s.has("void")) return true;
            if (loaded) return false;
            var level = Minecraft.getInstance().level;
            return level != null && level.getBlockEntity(pos) instanceof dev.restjack.draconicascension.rift.RiftCrystalTile t && t.isVoid();
        }

        /** A Creative Rift Crystal: it has the Source / Void page (#128). */
        private boolean creative() {
            if (kind() != RiftLogic.KIND_CRYSTAL) return false;
            if (s.has("tier")) return i("tier") == RiftLogic.CREATIVE;
            var level = Minecraft.getInstance().level;
            return level != null && level.getBlockState(pos).getBlock() instanceof dev.restjack.draconicascension.rift.RiftCrystalBlock b && b.tier == RiftLogic.CREATIVE;
        }

        private List<Integer> tabs() {
            // #128: the Creative page (Source / Void) on every Creative Rift Crystal
            return creative() ? List.of(LINK, SIDES, NETWORK, CHANNEL, VOID) : List.of(LINK, SIDES, NETWORK, CHANNEL);
        }

        String pageName() {
            return tab == NETWORK ? "net" : tab == CHANNEL ? "chan" : "get";
        }

        // -------------------------------------------------------------------------------------- small helpers

        /** {@code tip} followed by its key hint lines (#104). */
        private static List<Component> withHints(List<Component> tip, KeyHints hints) {
            List<Component> out = new ArrayList<>(tip);
            out.addAll(ScreenKit.hints(hints));
            return out;
        }

        /** Number settings (#88): the shared steps and typed values, clamped to the server's own limits. */
        private static final NumberInput PRIO = NumberInput.numbers(-99, 99);

        /** Rate limit: steps of 1k OP/t from 1k up to the tier cap; "Unlimited" or the cap = follow the tier (0). */
        private NumberInput rateSpec() {
            long cap = Math.max(1, tierCap());
            return NumberInput.numbers(Math.min(1_000, cap), cap).unit(1_000).suffix(" " + dev.restjack.draconicascension.ui.EnergyUnit.RATE_TOKEN).unlimited(0);
        }

        private static MutableComponent tr(String key, Object... args) {
            return TOOLKIT.translate(key, args);
        }

        private static MutableComponent tr(ChatFormatting f, String key, Object... args) {
            return TOOLKIT.translate(key, args).withStyle(f);
        }

        private static String str(String key, Object... args) {
            return tr(key, args).getString();
        }

        private long l(String k) {
            return s.has(k) && !s.get(k).isJsonNull() ? s.get(k).getAsLong() : 0;
        }

        private int i(String k) {
            return s.has(k) && !s.get(k).isJsonNull() ? s.get(k).getAsInt() : 0;
        }

        private boolean b(String k) {
            return s.has(k) && !s.get(k).isJsonNull() && s.get(k).getAsBoolean();
        }

        private String t(String k) {
            return s.has(k) && !s.get(k).isJsonNull() ? s.get(k).getAsString() : "";
        }

        private JsonArray a(String k) {
            return s.has(k) && s.get(k).isJsonArray() ? s.getAsJsonArray(k) : new JsonArray();
        }

        private JsonObject tu() {
            return s.has("tu") ? s.getAsJsonObject("tu") : new JsonObject();
        }

        private boolean hasChannel() {
            return !t("ch").isEmpty();
        }

        private RiftLogic.Role role() {
            return hasChannel() ? RiftLogic.Role.of(i("role")) : RiftLogic.Role.NONE;
        }

        private static int th(String which) {
            boolean d = BCConfig.darkMode;
            return switch (which) {
                case "good" -> d ? 0xFF55E055 : 0xFF0F6A14;
                case "bad" -> d ? 0xFFFF6060 : 0xFF9A1010;
                case "amber" -> d ? 0xFFFFC040 : 0xFF7A4A00;
                default -> ListColours.dim(); // #179: the shared grey (was 0xFF8A8A8A on dark)
            };
        }

        private static MutableComponent onOff(boolean on) {
            return tr(on ? "on" : "off").withStyle(good(on));
        }

        private void say(Component c) {
            flash = c;
            flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS; // #159: the shared 2 s (was 5 s)
        }

        private void say(String kind, String key, Object... args) {
            say(tr(key, args).withColor(th(kind) & 0xFFFFFF));
        }

        /** A click before the first state from the server: say so instead of doing nothing. */
        private boolean notLoaded() {
            if (loaded) return false;
            say(ScreenKit.loading().copy().withColor(th("amber") & 0xFFFFFF));
            return true;
        }

        private boolean editable() {
            if (notLoaded()) return false;
            if (b("edit")) return true;
            say("bad", "msg.no_edit");
            return false;
        }

        private boolean manager() {
            if (notLoaded()) return false;
            if (!hasChannel()) {
                say("bad", "msg.no_channel");
                return false;
            }
            if (role().manage) return true;
            say("bad", "msg.not_manager");
            return false;
        }

        private static void click() {
            UiSounds.Client.click();
        }

        // -------------------------------------------------------------------------------------- build

        @Override
        public GuiElement<?> createRootElement(ModularGui gui) {
            return FlatWindow.root(gui); // #241: the flat window (style guide 1b)
        }

        @Override
        public void buildGui(ModularGui gui) {
            gui.initStandardGui(W, H);
            GuiElement<?> root = gui.getRoot();
            TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

            // #86 / #100: the header is the title only; theme, info and the guide moved to the side buttons' pages
            SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true); // #210: the flat look (style guide 1b)
            boolean crystal = kind() == RiftLogic.KIND_CRYSTAL;
            SidesPopup sidesWin = crystal ? SidesPopup.create().flat(true) : null;
            if (crystal) side.toggle(() -> FieldCrystalClient.TEX.get(SidesPopup.ICON), sidesWin::isOpen, () -> sidesWin.tip(sides(), faceCodes()), sidesWin::toggle);
            // #482: the shared Control tab (left click: the Control panel; right click: next mode)
            control = crystal ? side.control(ControlPanel.create(RedstoneControl.STANDARD, () -> i("red"), this::cycleRed,
                    () -> ControlPanel.signalAt(pos))) : null;
            if (crystal) side.toggle(icon(() -> "surge"), () -> i("surge") > 0,
                    () -> List.of(tr("surge"), tr(ChatFormatting.GRAY, "surge.info1", tu().has("sMult") ? RiftLogic.pct(tu().get("sMult").getAsDouble()) : "2",
                            NumberFormat.duration(tu().has("sSec") ? tu().get("sSec").getAsInt() : 0)), tr(ChatFormatting.GRAY, "surge.info2", tu().has("sFee") ? RiftLogic.pct(tu().get("sFee").getAsDouble()) : "0",
                            NumberFormat.duration(tu().has("sCd") ? tu().get("sCd").getAsInt() : 0)), surgeNow()), this::surge)
                    .setEnabled(() -> !isVoid());
            side.settings(() -> tab == SETTINGS, () -> openPage(SETTINGS));
            side.info(() -> tab == INFO, () -> openPage(INFO));

            var bar = TOOLKIT.createEnergyBar(root, null);
            bar.bar().setEnergy(() -> l("e")).setCapacity(() -> Math.max(1L, l("m")));
            place(bar.container(), root, 5, 16, 14, 216);
            bar.container().setTooltip(this::barTip);
            bar.bar().setTooltip(this::barTip);
            bar.container().setEnabled(() -> false); // a crystal's buffer is tiny; the channel's store lives in Compact Cores

            // #94: shared tab types (Flow, Network, Channel); Link, Device and Creative are this screen's own pages.
            // #171: slot 4 (the old Extras tab, #86) has no button; #172: nor slot 5 (the Meter's Device page). The slot
            // numbers stay so saved pages keep their place.
            // #210: text tabs with a line under the open one (were icon toggles with the red off corner)
            String[] tabKeys = TAB_KEYS;
            for (int k = 0; k < 7; k++) {
                if (k == 4 || k == 5) continue; // #171 / #172: no Extras or Device page
                int tb = k;
                GuiButton btn = FlatButton.tab(root, () -> tr("tab." + tabKeys[tb]), () -> TAB_LINE).setToggleMode(() -> tab == tb).onPress(() -> {
                    tab = tb;
                    fields.forEach(f -> f.setFocus(false));
                    lastTab = tb;
                    deleteArmed = false;
                    // #300: no click message: it put "Page: X" over the state for 2 s; the status box holds the state
                    // only (style guide, "Status box"; as the Rift Tank, #286), the tab shows the page
                    send(pageName());
                }).setTooltip(() -> List.of(tr("tab." + tabKeys[tb]), tr(ChatFormatting.GRAY, "tab." + tabKeys[tb] + ".info")));
                btn.setEnabled(() -> tabs().contains(tb));
                // the slot follows the order of this screen's tabs
                btn.constrain(LEFT, dynamic(() -> root.xMin() + 24 - SHIFT + tabX(tabs().indexOf(tb)))).constrain(TOP, relative(root.get(TOP), 16))
                        .constrain(WIDTH, dynamic(() -> (double) tabW(tb))).constrain(HEIGHT, literal(15));
            }
            // channel chip after the tabs: the sigil and the name only (#210: the in / out numbers are on the Network page)
            GuiElement<?> chip = new Chip(root);
            chip.constrain(LEFT, dynamic(() -> root.xMin() + 30 - SHIFT + tabX(tabs().size()))).constrain(TOP, relative(root.get(TOP), 16))
                    .constrain(RIGHT, relative(root.get(RIGHT), -5)).constrain(HEIGHT, literal(16));
            chip.setEnabled(() -> W - 5 - (30 - SHIFT + tabX(tabs().size())) >= 40);

            buildLink(root);
            buildSides(root);
            buildNetwork(root);
            buildChannel(root);
            buildSettings(root);
            buildInfo(root);
            buildVoid(root);

            // #210: the soft status box (state first, its colour tints the box); a long state wraps onto line 2
            GuiElement<?> status = SoftStatus.create(root, this::statusLine, this::summaryLine);
            place(status, root, 24 - SHIFT, 208, 283, 24);
            status.setTooltip(() -> List.of(tr("status"), statusLine(), Component.literal(String.join(" · ", summaryParts())).withStyle(ChatFormatting.GRAY),
                    tr(ChatFormatting.DARK_GRAY, "status.info1"), tr(ChatFormatting.DARK_GRAY, "status.info2")));
            // last, so its window lies over everything (#87)
            if (control != null) control.attach(this::say); // #482: over the page, under the other windows
            if (sidesWin != null) sidesWin.attach(TOOLKIT, root, sides(), c -> say(c.copy().withColor(th("good") & 0xFFFFFF)));
            send(pageName());
        }

        /** A side button's page (#86): Settings or Info; a second click goes back to the page you came from. */
        private int backTab = LINK;

        private void openPage(int which) {
            fields.forEach(f -> f.setFocus(false));
            deleteArmed = false;
            if (tab == which) {
                tab = tabs().contains(backTab) ? backTab : tabs().get(0);
            } else {
                if (tab != SETTINGS && tab != INFO) backTab = tab;
                tab = which;
            }
            // #300: no "Page: X" message here either (the side button shows its page as pressed)
            send(pageName());
        }

        private static final String[] TAB_KEYS = {"link", "sides", "network", "channel", "extras", "device", "void"};

        private int[] faceCodes() {
            int[] c = new int[6];
            for (int f = 0; f < 6; f++) c[f] = faceMode(f);
            return c;
        }

        private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
            e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                    .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
            return e;
        }

        private static Supplier<Material> icon(Supplier<String> name) {
            return () -> {
                String n = name.get();
                return FieldCrystalClient.TEX.get(n.contains("/") ? n : "rift/" + n);
            };
        }

        /** The open tab's line: the Rift purple. */
        private static final int TAB_LINE = 0xFF7A4FB8;

        /** #210: a tab's width: its word plus 6 px each side. */
        private static int tabW(int tb) {
            return dev.restjack.draconicascension.ui.UiFont.current().width(tr("tab." + TAB_KEYS[tb])) + 12;
        }

        /** #210: the left edge of the {@code n}-th shown tab (2 px apart). */
        private int tabX(int n) {
            int x = 0;
            List<Integer> t = tabs();
            for (int k = 0; k < n && k < t.size(); k++) x += tabW(t.get(k)) + 2;
            return x;
        }

        /** #210: a 16 px flat icon toggle: the picked blue with the icon when on, the plain button when off. */
        private GuiButton toggle(GuiElement<?> parent, double x, double y, Supplier<String> icon, Supplier<Boolean> state, Runnable press, Supplier<List<Component>> tip) {
            GuiButton button = FlatButton.icon(parent, icon(icon)).onPress(press).setToggleMode(state);
            button.setTooltip(tip);
            place(button, parent, x, y, 16, 16);
            return button;
        }

        /** #210: a pick-one row as one flat pill ({@link SegmentStrip}) with words. */
        private SegmentStrip strip(GuiElement<?> parent, double x, double y, double w, List<Supplier<Component>> words, java.util.function.IntSupplier picked,
                                   java.util.function.IntConsumer pick, java.util.function.IntFunction<List<Component>> tip) {
            return place(new SegmentStrip(parent, words, picked, pick, tip), parent, x, y, w, 14);
        }

        private static void inset(GuiRectangle r, GuiButton b) {
            r.constrain(LEFT, relative(b.get(LEFT), 1)).constrain(TOP, relative(b.get(TOP), 1))
                    .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1));
        }

        /** Plain button whose icon shows the mode: click = next, right-click = back. */
        private GuiButton cycle(GuiElement<?> parent, double x, double y, Supplier<String> icon, Runnable next, Runnable back, Supplier<List<Component>> tip) {
            GuiButton b = FlatButton.icon(parent, icon(icon)).setTooltip(tip).onPress(next, GuiButton.LEFT_CLICK).onPress(back, GuiButton.RIGHT_CLICK);
            place(b, parent, x, y, 16, 16);
            return b;
        }

        private GuiButton action(GuiElement<?> parent, double x, double y, String icon, Runnable press, Supplier<List<Component>> tip) {
            GuiButton b = FlatButton.icon(parent, icon(() -> icon)).setTooltip(tip).onPress(press, GuiButton.LEFT_CLICK).onPress(press, GuiButton.RIGHT_CLICK);
            place(b, parent, x, y, 16, 16);
            return b;
        }

        /** A flat word button, 11 px high, level with a line of text (#210). */
        private GuiButton textAction(GuiElement<?> parent, double x, double y, double w, Supplier<Component> word, Runnable press, Supplier<List<Component>> tip) {
            GuiButton b = FlatButton.create(parent, word).setTooltip(tip).onPress(press, GuiButton.LEFT_CLICK);
            place(b, parent, x, y, w, 11);
            return b;
        }

        private Label label(GuiElement<?> parent, double x, double y, double w, Supplier<Component> text, IntSupplier colour, int align) {
            return place(new Label(parent, text, colour, align, 1F), parent, x, y, w, 9);
        }

        private Label small(GuiElement<?> parent, double x, double y, double w, Supplier<Component> text, IntSupplier colour) {
            return place(new Label(parent, text, colour, 0, 1F), parent, x, y, w, 9);
        }

        /** A paragraph wrapped to its width at full size (never shrunk into micro text); the tooltip has all of it. */
        private Para para(GuiElement<?> parent, double x, double y, double w, int lines, Supplier<Component> text, IntSupplier colour) {
            Para pa = place(new Para(parent, text, colour), parent, x, y, w, lines * 10);
            pa.setTooltip(() -> List.of(text.get()));
            return pa;
        }

        private GuiElement<?> page(GuiElement<?> root, int which) {
            GuiElement<?> p = new GuiRectangle(root).setEnabled(() -> tab == which && (which >= SETTINGS || tabs().contains(which)));
            p.constrain(LEFT, relative(root.get(LEFT), -SHIFT)).constrain(TOP, relative(root.get(TOP), 0))
                    .constrain(RIGHT, relative(root.get(RIGHT), 0)).constrain(BOTTOM, relative(root.get(BOTTOM), 0));
            return p;
        }

        private GuiRectangle box(GuiElement<?> page, double x, double y, double w, double h) {
            GuiRectangle r = new GuiRectangle(page).rectangle(ListColours::bg, ListColours::edge);
            place(r, page, x, y, w, h);
            return r;
        }

        /** Every text field, so switching pages can take focus away (a hidden field must not keep eating keys). */
        private final List<GuiTextField> fields = new ArrayList<>();

        private GuiTextField field(GuiElement<?> page, double x, double y, double w, Supplier<String> get, java.util.function.Consumer<String> set, String hint,
                                   Supplier<List<Component>> tip) {
            var f = FlatButton.field(TOOLKIT, page, null); // #210: the flat field
            place(f.container(), page, x, y, w, 13);
            GuiTextField tf = f.field().setMaxLength(32);
            tf.setTextState(TextState.create(get, set));
            // the hint only inside an empty, unfocused field (BC draws a suggestion after any text, like a completion)
            tf.setSuggestion(() -> tf.getValue().isEmpty() && !tf.isFocused() ? tr(hint) : Component.empty());
            tf.setSuggestionColour(FlatButton::hint); // #235: the shared hint grey
            f.container().setTooltip(tip);
            fields.add(tf);
            return tf;
        }

        /** A typed-value box (#88) in this screen's field look; it joins {@link #fields} like the other text fields. */
        private void numberBox(GuiElement<?> page, double x, double y, Supplier<NumberInput> spec, java.util.function.LongSupplier current,
                               java.util.function.LongFunction<String> shown, java.util.function.Consumer<NumberInput.Typed> apply, Supplier<List<Component>> tip) {
            var f = FlatButton.flatten(NumberBox.create(TOOLKIT, page, spec, current, shown, apply)); // #210
            place(f.container(), page, x, y, 56, 13);
            f.container().setTooltip(tip);
            fields.add(f.field());
        }

        private <T> GuiList<T> list(GuiElement<?> page, double x, double y, double w, double h, java.util.function.BiFunction<GuiList<T>, T, ? extends GuiElement<?>> rows, Supplier<Component> empty) {
            GuiRectangle frame = box(page, x, y, w, h);
            GuiList<T> l = new GuiList<T>(frame).setDisplayBuilder(rows).setItemSpacing(0);
            Constraints.bind(l, frame, 1);
            label(frame, 4, 6, w - 8, empty, ListColours::dim, 0).setEnabled(() -> l.getList().isEmpty());
            var scroll = FlatButton.scrollBar(page, Axis.Y); // #210: the flat 2 px bar
            place(scroll.container(), page, x + w + 1, y, 9, h);
            scroll.slider().setSliderState(l.scrollState()).setScrollableElement(l);
            return l;
        }

        private static void fill(GuiList<Integer> l, int n) {
            if (l == null || l.getList().size() == n) return;
            l.getList().clear();
            for (int k = 0; k < n; k++) l.getList().add(k);
            l.markDirty();
        }

        // ============================================================================================ Link page (#8, #9, #10, #15)

        private void buildLink(GuiElement<?> root) {
            GuiElement<?> page = page(root, LINK);
            label(page, 24, 36, 180, () -> tr("channels", a("list").size()), () -> Palette.BG.text(), 0)
                    .setTooltip(() -> List.of(tr("channels.tip"), tr(ChatFormatting.GRAY, "channels.info1"), tr(ChatFormatting.GRAY, "channels.info2")));
            chanRows = ChannelList.build(TOOLKIT, page, 24, 47, 176, 157, () -> tr(loaded ? "channels.none" : "loading"), new ChannelList.Host() {
                @Override
                public JsonArray channels() {
                    return a("list");
                }

                @Override
                public String current() {
                    return t("ch");
                }

                @Override
                public void pick(JsonObject c) {
                    join(c);
                }
            }, true);

            GuiRectangle cur = box(page, 212, 36, 95, 54);
            // a long channel / owner name is trimmed here; the tooltip has it in full
            cur.setTooltip(() -> hasChannel()
                    ? List.of(tr("current"), Component.literal(t("chn")).withColor(i("chc")), tr(ChatFormatting.GRAY, "by", t("team").isEmpty() ? t("cho") : t("team")),
                    tr(ChatFormatting.GRAY, "current.info"))
                    : List.of(tr("current"), tr(ChatFormatting.GRAY, "current.info")));
            // #209: the channel's colour as text reads on the light list box too
            label(cur, 4, 3, 87, () -> hasChannel() ? Component.literal(t("chn")).withColor(ListColours.on(0xFF000000 | i("chc")) & 0xFFFFFF) : tr("no_channel"), () -> hasChannel() ? ListColours.text() : ListColours.dim(), 0).trim();
            small(cur, 4, 13, 87, () -> hasChannel() ? tr("by", t("team").isEmpty() ? t("cho") : t("team")) : tr("pick_left"), ListColours::dim).trim();
            small(cur, 4, 23, 87, () -> hasChannel() ? tr("role_is", str("role." + ROLE_KEYS[role().ordinal()])) : tr("pick_left2"), ListColours::dim);
            small(cur, 4, 33, 87, () -> hasChannel() ? tr("crystals_n", i("online"), i("members")) : Component.empty(), ListColours::dim);
            small(cur, 4, 43, 87, () -> hasChannel() ? tr("vis." + i("vis")) : Component.empty(), ListColours::dim);

            // mode (crystals): in / out / both, then leave and rename right beside them
            // #210: a pick-one choice, so one pill with words (In / Out / In/out), not three toggles
            strip(page, 212, 94, 95, List.of(() -> tr("mode_word.0"), () -> tr("mode_word.1"), () -> tr("mode_word.2")), () -> i("mode"), this::setMode,
                    md -> List.of(tr("mode." + md), tr(ChatFormatting.GRAY, "mode." + md + ".info"), tr(ChatFormatting.DARK_GRAY, "mode.need")))
                    .setEnabled(() -> kind() == RiftLogic.KIND_CRYSTAL && !isVoid());
            // #85: the button says what it does, with the name ("Leave MyNetwork"); #210: on the buttons row under the field
            action(page, 271, 142, UiIcons.LEAVE.sprite(), this::leave, () -> List.of(hasChannel() ? tr("leave.named", t("chn")) : tr("leave"), tr(ChatFormatting.GRAY, "leave.info"),
                    hasChannel() ? Component.empty() : tr(ChatFormatting.RED, "needs_channel"))).setDisabled(() -> !hasChannel());
            action(page, 289, 142, UiIcons.RENAME.sprite(), this::goRename, () -> List.of(tr("rename"), tr(ChatFormatting.GRAY, "rename.go"),
                    hasChannel() ? Component.empty() : tr(ChatFormatting.RED, "needs_channel"))).setDisabled(() -> !hasChannel());

            label(page, 212, 115, 95, () -> tr("new_channel"), () -> Palette.BG.text(), 0);
            field(page, 212, 126, 95, () -> nameText, v -> nameText = v, "new_name", () -> List.of(tr("new_name.tip"), tr(ChatFormatting.GRAY, "new_name.info")));
            action(page, 212, 142, UiIcons.NEW.sprite(), () -> create(false), () -> List.of(tr("create"), tr(ChatFormatting.GRAY, "create.info", tu().has("perP") ? tu().get("perP").getAsInt() : 0)));
            action(page, 230, 142, UiIcons.SCOPE_TEAM.sprite(), () -> create(true), () -> List.of(tr("create_team"), tr(ChatFormatting.GRAY, "create_team.info", tu().has("perT") ? tu().get("perT").getAsInt() : 0)));
            para(page, 212, 163, 95, 4, () -> tr("link.foot"), ListColours::dim);
        }

        /** The Link page's rename button: the Channel page, with its name field focused and filled with the current name. */
        private void goRename() {
            if (notLoaded()) return;
            if (!hasChannel()) {
                say("bad", "msg.no_channel");
                return;
            }
            tab = CHANNEL;
            fields.forEach(f -> f.setFocus(false));
            if (renameField != null) {
                renameField.setValue(t("chn"));
                renameField.setFocus(true);
            }
            say("good", "msg.rename_here");
            send("chan");
        }
        private void setMode(int m) {
            if (!editable()) return;
            s.addProperty("mode", m);
            say("good", "msg.mode", str("mode." + m));
            JsonObject o = new JsonObject();
            o.addProperty("v", m);
            send("mode", o);
        }

        private void leave() {
            if (!editable()) return;
            if (!hasChannel() && t("chId").isEmpty()) {
                say("bad", "msg.no_channel");
                return;
            }
            if (hasChannel()) say("amber", "msg.leaving.named", t("chn"));
            else say("amber", "msg.leaving");
            send("leave");
        }

        private void create(boolean team) {
            if (!editable()) return;
            String n = RiftLogic.cleanName(nameText);
            say("good", "msg.creating", n);
            JsonObject o = new JsonObject();
            o.addProperty("name", n);
            o.addProperty("team", team);
            send("create", o);
            nameText = "";
        }

        /** A row of the shared channel list was clicked: join that channel (#93: {@link ChannelList}). */
        private void join(JsonObject c) {
            String name = c.get("n").getAsString();
            if (c.get("id").getAsString().equals(t("ch"))) {
                say("amber", "msg.already", name);
                return;
            }
            if (!editable()) return;
            say("good", "msg.joining", name);
            JsonObject o = new JsonObject();
            o.addProperty("id", c.get("id").getAsString());
            send("join", o);
        }

        // ============================================================================================ Sides page (#11, #12, #28, #40, #58, #60)

        /**
         * The Flow page (was Sides, #86): the sides picker moved to the Sides side button and redstone to the Redstone
         * one; rate limit and priority on the left, the flow box on the right.
         */
        private void buildSides(GuiElement<?> root) {
            GuiElement<?> page = page(root, SIDES);
            int x = 24;
            // #210: "Rate 2M / max 8M", or "Rate: tier max 8M" (was "Rate cap (cap 8M OP/t)")
            label(page, x, 36, 120, () -> s.has("lim") && l("lim") > 0 ? tr("rate", NumberFormat.shortNum(l("lim")), NumberFormat.shortNum(tierCap()))
                    : tr("rate.tier", NumberFormat.shortNum(tierCap())), () -> Palette.BG.text(), 0)
                    .setTooltip(() -> List.of(tr("rate.tip"), tr(ChatFormatting.GRAY, "rate.info1", NumberFormat.shortNum(tierCap())), tr(ChatFormatting.GRAY, "rate.info2")));
            action(page, x, 48, UiIcons.MINUS.sprite(), () -> rate(-1), () -> withHints(List.of(tr("rate.down"), tr(ChatFormatting.GRAY, "rate.down.info")), rateSpec().hints(-1)));
            action(page, x + 18, 48, UiIcons.PLUS.sprite(), () -> rate(1), () -> withHints(List.of(tr("rate.up"), tr(ChatFormatting.GRAY, "rate.up.info")), rateSpec().hints(1)));
            action(page, x + 36, 48, "cmp_flow", this::rateReset, () -> List.of(tr("rate.reset"), tr(ChatFormatting.GRAY, "rate.reset.info")));
            numberBox(page, x + 56, 49.5, this::rateSpec, () -> l("lim") <= 0 ? tierCap() : l("lim"), NumberFormat::shortNum, this::rateTyped,
                    () -> withHints(List.of(tr("rate.tip"), tr(ChatFormatting.GRAY, "rate.type")), NumberInput.typeHints()));

            // #89: the label says which way wins; it greys out and the tooltip says why when priority has no effect
            label(page, x, 72, 120, () -> tr("prio", i("prio")), () -> prioUse().used() ? Palette.BG.text() : ListColours.dim(), 0)
                    .setTooltip(() -> List.of(tr("prio.tip"), prioUseLine(), tr(ChatFormatting.GRAY, "prio.info1"),
                            tr(ChatFormatting.GRAY, "prio.info.tie"), tr(ChatFormatting.GRAY, "prio.info.when"), tr(ChatFormatting.GRAY, "prio.info2")));
            action(page, x, 84, UiIcons.MINUS.sprite(), () -> prio(-1), () -> withHints(List.of(tr("prio.down")), PRIO.hints(-1)));
            action(page, x + 18, 84, UiIcons.PLUS.sprite(), () -> prio(1), () -> withHints(List.of(tr("prio.up")), PRIO.hints(1)));
            toggle(page, x + 36, 84, () -> "overflow", () -> b("over"), () -> flip("over", "overflow"),
                    () -> List.of(tr("overflow"), onOff(b("over")), tr(ChatFormatting.GRAY, "overflow.info1"), tr(ChatFormatting.GRAY, "overflow.info2")));
            numberBox(page, x + 56, 85.5, () -> PRIO, () -> i("prio"), Long::toString, t -> prioSet(t.value(), t),
                    () -> withHints(List.of(tr("prio.tip"), tr(ChatFormatting.GRAY, "prio.info2")), NumberInput.typeHints()));
            para(page, x, 110, 120, 4, () -> tr("sides.foot"), ListColours::dim);

            label(page, 150, 36, 157, () -> tr("flow"), () -> Palette.BG.text(), 0);
            GuiRectangle info = box(page, 150, 48, 157, 66);
            info.setTooltip(() -> List.of(tr("flow"), tr(ChatFormatting.GRAY, "flow.info"), tr(ChatFormatting.GRAY, "flow.info2")));
            label(info, 4, 3, 149, () -> tr("flow.channel", NumberFormat.shortNum(l("sent")), NumberFormat.shortNum(l("got"))), ListColours::text, 0);
            label(info, 4, 13, 149, () -> tr("flow.faces", NumberFormat.shortNum(l("sfin")), NumberFormat.shortNum(l("sfout"))), ListColours::text, 0);
            label(info, 4, 23, 149, () -> tr("flow.links", i("links"), i("maxLinks")), ListColours::text, 0);
            label(info, 4, 33, 149, () -> b("forb") ? tr("flow.forbidden") : tr("flow.allowed"), () -> b("forb") ? th("bad") : ListColours.dim(), 0);
            label(info, 4, 43, 149, () -> tr("flow.fee", feeLine()), ListColours::dim, 0);
            label(info, 4, 53, 149, () -> b("up") ? tr("flow.upgrade") : tr("flow.no_upgrade"), ListColours::dim, 0);
        }

        /** #89: does this crystal's priority do anything now (needs a channel, an output, Priority balancing or Overflow)? */
        private RiftLogic.PriorityUse prioUse() {
            return RiftLogic.priorityUse(hasChannel(), i("mode"), role().view ? i("bal") : -1, b("over"));
        }

        private Component prioUseLine() {
            RiftLogic.PriorityUse u = prioUse();
            if (u == RiftLogic.PriorityUse.UNKNOWN) return tr(ChatFormatting.GRAY, u.key());
            return tr(u.key(), str("bal." + i("bal"))).withStyle(good(u.used()));
        }

        private long tierCap() {
            JsonArray r = tu().has("rate") ? tu().getAsJsonArray("rate") : null;
            int tier = i("tier");
            return r == null || tier >= r.size() ? 0 : r.get(tier).getAsLong();
        }

        private String feeLine() {
            JsonObject t = tu();
            if (!t.has("base")) return "";
            if (t.get("model").getAsInt() == RiftLogic.FEE_FLAT) return str("fee.flat", NumberFormat.shortNum(t.get("flatS").getAsLong()), NumberFormat.shortNum(t.get("flatX").getAsLong()));
            return str("fee.pct", RiftLogic.pct(t.get("base").getAsDouble()), RiftLogic.pct(t.get("max").getAsDouble()), RiftLogic.pct(t.get("xdim").getAsDouble()));
        }

        private int faceMode(int f) {
            JsonArray a = a("faces");
            return f < a.size() ? a.get(f).getAsInt() : 0;
        }

        private SidesPicker sidesPicker;

        /** The Sides page's picker: the crystal's faces by world side, In / Out / Off. */
        private SidesPicker sides() {
            if (sidesPicker != null) return sidesPicker;
            sidesPicker = SidesPicker.world(SideControl.RIFT, new SidesPicker.Host() {
                @Override
                public int code(int side) {
                    return faceMode(side);
                }

                @Override
                public boolean change(int side, int code, boolean back) {
                    if (!editable()) return false;
                    JsonArray a = a("faces");
                    if (side < a.size()) a.set(side, new com.google.gson.JsonPrimitive(code));
                    JsonObject o = new JsonObject();
                    o.addProperty("i", side);
                    o.addProperty("v", code);
                    send("face", o);
                    return true;
                }

                @Override
                public void say(Component message) {
                    View.this.say(message.copy().withColor(th("good") & 0xFFFFFF));
                }

                @Override
                public Component info(SideControl.Mode mode) {
                    return tr("face_mode." + SideControl.RIFT.code(mode) + ".info");
                }

                @Override
                public List<Component> notes() {
                    return List.of(tr("faces.info2"), tr("faces.foot"));
                }
            }).look(SidesPicker.Look.theme(0xFF7A4FB8)).at(() -> pos, dev.restjack.draconicascension.ui.SidesNet.Flow.ENERGY); // 3D view (#182)
            return sidesPicker;
        }

        private void rate(int dir) {
            if (!editable()) return;
            long cap = tierCap(), cur = l("lim") <= 0 ? cap : l("lim");
            rateSet(rateSpec().next(cur, dir, NumberBox.shift(), NumberBox.ctrl()), null);
        }

        private void rateTyped(NumberInput.Typed t) {
            if (!editable()) return;
            if (!t.ok()) {
                say(NumberBox.message(t, NumberFormat::shortNum).copy().withColor(th("bad") & 0xFFFFFF));
                return;
            }
            rateSet(t.value(), t.result() == NumberInput.Result.SNAPPED ? t : null);
        }

        /** Sets the rate limit; at or above the tier cap (or 0) it follows the tier. */
        private void rateSet(long v, NumberInput.Typed snapped) {
            if (v <= 0 || v >= tierCap()) v = 0;
            s.addProperty("lim", v);
            if (snapped != null) say(NumberBox.message(snapped, NumberFormat::shortNum).copy().withColor(th("amber") & 0xFFFFFF));
            else say("good", "msg.rate", v == 0 ? str("rate.cap") : NumberFormat.shortNum(v));
            JsonObject o = new JsonObject();
            o.addProperty("v", v);
            send("rate", o);
        }

        private void rateReset() {
            if (!editable()) return;
            s.addProperty("lim", 0);
            say("good", "msg.rate", str("rate.cap"));
            JsonObject o = new JsonObject();
            o.addProperty("v", 0);
            send("rate", o);
        }

        private void prio(int d) {
            if (!editable()) return;
            prioSet(PRIO.next(i("prio"), d, NumberBox.shift(), NumberBox.ctrl()), null);
        }

        /** Sets the priority (a step, or a typed value {@code t}). */
        private void prioSet(long value, NumberInput.Typed t) {
            if (!editable()) return;
            if (t != null && !t.ok()) {
                say(NumberBox.message(t, Long::toString).copy().withColor(th("bad") & 0xFFFFFF));
                return;
            }
            int v = (int) PRIO.clamp(value);
            s.addProperty("prio", v);
            if (t != null && t.result() == NumberInput.Result.SNAPPED) say(NumberBox.message(t, Long::toString).copy().withColor(th("amber") & 0xFFFFFF));
            else say("good", "msg.prio", v);
            JsonObject o = new JsonObject();
            o.addProperty("v", v);
            send("prio", o);
        }

        private void flip(String key, String what) {
            if (!editable()) return;
            boolean v = !b(key);
            s.addProperty(key, v);
            say(v ? "good" : "amber", "msg.toggle", str(what), str(v ? "on_lower" : "off_lower"));
            send(key);
        }

        /** Redstone control (#98): the shared modes and words. */
        private RedstoneControl.Mode redMode() {
            return RedstoneControl.STANDARD.mode(i("red"));
        }

        private void cycleRed(int d) {
            if (!editable()) return;
            int v = RedstoneControl.STANDARD.step(i("red"), d);
            s.addProperty("red", v);
            say(RedstoneButton.said(redMode()));
            JsonObject o = new JsonObject();
            o.addProperty("d", d);
            send("red", o);
        }

        /** #248: a part of the comparator pill (0 buffer fill, 1 flow; the saved number is unchanged). */
        private void setCmp(int v) {
            if (!editable() || v == Math.floorMod(i("cmp"), 2)) return;
            s.addProperty("cmp", v);
            say("good", "msg.cmp", str("cmp." + v));
            send("cmp");
        }

        // ============================================================================================ Network page (#19, #39, #62)

        private void buildNetwork(GuiElement<?> root) {
            GuiElement<?> page = page(root, NETWORK);
            // totals on two lines (flow, then store + online) so neither is shrunk
            Supplier<List<Component>> totalsTip = () -> List.of(tr("totals"), tr(ChatFormatting.GRAY, "totals.info1"), tr(ChatFormatting.GRAY, "totals.info2"));
            label(page, 24, 35, 283, this::totals, () -> Palette.BG.text(), 0).setTooltip(totalsTip);
            label(page, 24, 45, 283, () -> hasChannel() ? tr("totals.line2", NumberFormat.shortNum(l("cs")), NumberFormat.shortNum(l("cc")), i("online"), i("members")) : Component.empty(),
                    () -> Palette.BG.text(), 0).setTooltip(totalsTip);
            String[] cols = {"ncol.where", "ncol.what", "ncol.in", "ncol.out", "ncol.state"};
            // #238: the same columns as NetRow (NetColumns), rows start 1 px inside the list
            for (int k = 0; k < cols.length; k++) {
                int c = k;
                label(page, NetColumns.headerX(k), 56, NetColumns.w(k), () -> tr(cols[c]), () -> Palette.BG.text(), c == NetColumns.IN || c == NetColumns.OUT ? 2 : 0);
            }
            netRows = list(page, 24, 66, 273, 90, (parent, k) -> new NetRow(parent, k), () -> tr(loaded ? (hasChannel() ? "net.none" : "no_channel") : "loading"));
            para(page, 24, 158, 283, 1, () -> tr("net.foot"), ListColours::dim);
            GuiElement<?> graph = new Graph(page);
            place(graph, page, 24, 168, 283, 36);
            graph.setTooltip(this::graphTip);
        }

        private Component totals() {
            if (!hasChannel()) return tr("no_channel");
            // #210: the status box's line 2 already shows this crystal's channel In / Out: say only the fees here
            if (flowInStatus()) return tr("totals.fees", NumberFormat.shortNum(l("fees")));
            return tr("totals.line", NumberFormat.shortNum(l("fin")), NumberFormat.shortNum(l("fout")), NumberFormat.shortNum(l("fees")));
        }

        private JsonObject member(int k) {
            JsonArray l = a("net");
            return k < l.size() ? l.get(k).getAsJsonObject() : null;
        }

        /** "Overworld 12 64 -30": the full place, the dimension named as in the Rift list (#269), not its raw path. */
        private static String where(JsonObject m) {
            return RiftListLogic.dimName(m.get("d").getAsString()) + " " + m.get("x").getAsInt() + " " + m.get("y").getAsInt() + " " + m.get("z").getAsInt();
        }

        /** "OW 17 4": the dimension shortened, x and z only; the full place is in the row's tooltip. */
        private static String whereShort(JsonObject m) {
            String d = m.get("d").getAsString();
            d = d.substring(d.indexOf(':') + 1);
            String tag = switch (d) {
                case "overworld" -> "OW";
                case "the_nether" -> "N";
                case "the_end" -> "E";
                default -> d.length() > 3 ? d.substring(0, 3) : d;
            };
            return tag + " " + m.get("x").getAsInt() + " " + m.get("z").getAsInt();
        }

        private String what(JsonObject m) {
            int k = m.get("k").getAsInt();
            if (k == RiftLogic.KIND_CRYSTAL) return str("tier." + m.get("t").getAsInt()) + " " + str("mode_short." + m.get("m").getAsInt());
            return str("kind." + RiftLogic.KIND_NAMES[k]);
        }

        /** The "What" column: the tier for a crystal, a short kind otherwise; the mode is in the row's tooltip (and its In / Out). */
        private String whatShort(JsonObject m) {
            int k = m.get("k").getAsInt();
            return k == RiftLogic.KIND_CRYSTAL ? str("tier." + m.get("t").getAsInt()) : str("what." + RiftLogic.KIND_NAMES[k]);
        }

        private static BlockPos posOf(JsonObject m) {
            return new BlockPos(m.get("x").getAsInt(), m.get("y").getAsInt(), m.get("z").getAsInt());
        }

        private boolean sameDim(JsonObject m) {
            var level = Minecraft.getInstance().level;
            return level != null && level.dimension().identifier().toString().equals(m.get("d").getAsString());
        }

        private void locate(JsonObject m) {
            if (!sameDim(m)) {
                say("amber", "msg.other_dim", where(m));
                return;
            }
            say(LocateButton.click(pos, posOf(m), Component.literal(what(m)))); // shared Locate (#91)
        }

        private void memberAction(JsonObject m, String a) {
            JsonObject o = new JsonObject();
            o.addProperty("d", m.get("d").getAsString());
            o.addProperty("x", m.get("x").getAsInt());
            o.addProperty("y", m.get("y").getAsInt());
            o.addProperty("z", m.get("z").getAsInt());
            say("good", "msg." + a + "_sent", where(m));
            send(a, o);
        }

        /** One member. Click = Locate (30 s); right-click = switch on / off; Shift-click = copy, Shift-right-click = paste. */
        private final class NetRow extends GuiElement<NetRow> implements BackgroundRender {
            private final int k;

            NetRow(@NotNull GuiParent<?> parent, int k) {
                super(parent);
                this.k = k;
                constrain(HEIGHT, literal(11));
                setTooltip(this::tip);
                setTooltipDelay(5);
            }

            private List<Component> tip() {
                JsonObject m = member(k);
                if (m == null) return List.of();
                List<Component> l = new ArrayList<>();
                l.add(tr(ChatFormatting.LIGHT_PURPLE, "row.member", what(m), where(m)));
                l.add(tr(ChatFormatting.GRAY, "row.owner", m.get("o").getAsString()));
                String st = RiftLogic.memberStatusCode(m);
                int rs = RiftLogic.memberRedstone(m); // #490: a redstone stop as the member's Control panel says it
                l.add(StatusBox.paint(Component.translatable(RiftLogic.statusKey(st, rs)), RiftLogic.statusState(st, rs))); // #102
                if (m.has("e")) l.add(tr(ChatFormatting.GOLD, "row.cell", NumberFormat.shortNum(m.get("e").getAsLong())));
                if (!m.get("en").getAsBoolean()) l.add(tr(ChatFormatting.RED, "row.switched_off"));
                if (!sameDim(m)) l.add(tr(ChatFormatting.GRAY, "row.no_locate"));
                KeyHints h = sameDim(m) ? LocateButton.hint(LocateButton.isOn(posOf(m))) : KeyHints.of();
                h.rightClick(P + "row.toggle");
                if (m.get("k").getAsInt() == RiftLogic.KIND_CRYSTAL) h.shiftClick(P + "row.copy").shiftRightClick(P + "row.paste");
                l.addAll(ScreenKit.hints(h));
                return l;
            }

            @Override
            public boolean mouseClicked(double mx, double my, int button) {
                JsonObject m = member(k);
                if (m == null || !isMouseOver()) return false;
                click();
                boolean shift = Minecraft.getInstance().hasShiftDown();
                if (button == 0 && shift) memberAction(m, "rcopy");
                else if (button == 1 && shift) memberAction(m, "rpaste");
                else if (button == 1) memberAction(m, "toggle");
                else if (button == 0) locate(m);
                return true;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                JsonObject m = member(k);
                if (m == null) return;
                double x = xMin(), y = yMin();
                boolean lit = sameDim(m) && LocateButton.isOn(posOf(m));
                if (isMouseOver()) r.rect(x, y, xSize(), ySize(), ListColours.hover());
                LocateButton.drawEye(r, x + 2, y + 1, lit, isMouseOver(), sameDim(m));
                Font font = r.font();
                int text = m.get("mine").getAsBoolean() ? ListColours.value() : ListColours.text();
                // only a 5-digit x and z together overflow the place column; then it is trimmed (the tooltip has it all)
                drawTrim(r, font, whereShort(m), x + NetColumns.x(NetColumns.WHERE), y + 2, NetColumns.w(NetColumns.WHERE), text, 0);
                drawFit(r, font, whatShort(m), x + NetColumns.x(NetColumns.WHAT), y + 2, NetColumns.w(NetColumns.WHAT), text, 0);
                drawFit(r, font, m.has("in") ? NumberFormat.shortNum(m.get("in").getAsLong()) : "—", x + NetColumns.x(NetColumns.IN), y + 2, NetColumns.w(NetColumns.IN), ListColours.on(IN_C), 2);
                drawFit(r, font, m.has("out") ? NumberFormat.shortNum(m.get("out").getAsLong()) : "—", x + NetColumns.x(NetColumns.OUT), y + 2, NetColumns.w(NetColumns.OUT), ListColours.on(OUT_C), 2);
                boolean ld = m.get("ld").getAsBoolean(), on = m.get("on").getAsBoolean(), en = m.get("en").getAsBoolean();
                // #210: the state word with its icon (#102), not only a colour
                StatusState state = !en || !ld ? StatusState.WAITING : on ? StatusState.WORKING : StatusState.STOPPED;
                String st = StatusBox.prefixed(!en ? str("state.off") : !ld ? str("state.unloaded") : on ? str("state.online") : str("state.offline"), state);
                drawFit(r, font, st, x + NetColumns.x(NetColumns.STATE), y + 2, NetColumns.w(NetColumns.STATE), StatusBox.onList(state), 0);
            }
        }

        private List<Component> graphTip() {
            long[] in = hist("hin"), out = hist("hout");
            long maxIn = 0, maxOut = 0, sumIn = 0, sumOut = 0;
            for (int k = 0; k < 60; k++) {
                maxIn = Math.max(maxIn, in[k]);
                maxOut = Math.max(maxOut, out[k]);
                sumIn += in[k];
                sumOut += out[k];
            }
            return List.of(tr("graph"), tr(ChatFormatting.LIGHT_PURPLE, "graph.in", NumberFormat.shortNum(sumIn / 60), NumberFormat.shortNum(maxIn)), tr(ChatFormatting.AQUA, "graph.out", NumberFormat.shortNum(sumOut / 60), NumberFormat.shortNum(maxOut)),
                    tr(ChatFormatting.GRAY, "graph.info"));
        }

        private long[] hist(String k) {
            long[] v = new long[60];
            JsonArray a = a(k);
            for (int j = 0; j < 60 && j < a.size(); j++) v[j] = a.get(j).getAsLong();
            return v;
        }

        /** #62: the last 60 s, one pair of bars per second (in violet, out cyan), oldest left. */
        private final class Graph extends GuiElement<Graph> implements BackgroundRender {
            Graph(@NotNull GuiParent<?> parent) {
                super(parent);
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                double x = xMin(), y = yMin(), w = xSize(), h = ySize();
                r.borderRect(x, y, w, h, 1, ListColours.bg(), ListColours.edge());
                long[] in = hist("hin"), out = hist("hout");
                long max = 1;
                for (int k = 0; k < 60; k++) max = Math.max(max, Math.max(in[k], out[k]));
                double colW = (w - 4) / 60.0, base = y + h - 2, top = h - 12;
                for (int k = 0; k < 60; k++) {
                    double cx = x + 2 + k * colW;
                    double hi = top * in[k] / max, ho = top * out[k] / max;
                    if (hi > 0) r.rect(cx, base - hi, Math.max(1, colW / 2 - 0.3), hi, IN_C);
                    if (ho > 0) r.rect(cx + colW / 2, base - ho, Math.max(1, colW / 2 - 0.3), ho, OUT_C);
                }
                boolean any = false;
                for (int k = 0; k < 60; k++) any |= in[k] > 0 || out[k] > 0;
                drawFit(r, r.font(), !hasChannel() ? str("no_channel") : any ? str("graph.scale", NumberFormat.shortNum(max)) : str("graph.none"), x + 3, y + 2, w - 40, ListColours.dim(), 0, 1F);
                drawFit(r, r.font(), str("graph.span"), x + 3, y + 2, w - 6, ListColours.dim(), 2, 1F);
            }
        }

        // ============================================================================================ Channel page (#9, #15, #21, #28-#31)

        private void buildChannel(GuiElement<?> root) {
            GuiElement<?> page = page(root, CHANNEL);
            Supplier<Boolean> off = () -> !hasChannel() || !role().manage;
            // row 1: the channel's name (filled in; edit it and press Rename or Enter), colour, sigil, visibility, balancing, keys
            renameField = field(page, 24, 36, 146, () -> renameText, v -> renameText = v, "rename_field",
                    () -> List.of(tr("rename_field.tip"), tr(ChatFormatting.GRAY, "rename_field.info")));
            renameField.setEnterPressed(this::rename);
            renameField.setEditable(() -> !off.get());
            manage(action(page, 174, 34, UiIcons.RENAME.sprite(), this::rename, () -> List.of(tr("rename"), tr(ChatFormatting.GRAY, "rename.info"))), off);
            manage(cycle(page, 192, 34, () -> UiIcons.COLOUR.sprite(), () -> colour(1), () -> colour(-1), () -> withHints(List.of(tr("colour"), tr(ChatFormatting.GRAY, "colour.info")), KeyHints.cycle())), off);
            manage(cycle(page, 210, 34, () -> "sigil_" + i("chi"), () -> sigil(1), () -> sigil(-1), () -> withHints(List.of(tr("icon"), tr(ChatFormatting.GRAY, "icon.info")), KeyHints.cycle())), off);
            manage(cycle(page, 228, 34, () -> VIS_ICON[i("vis")], () -> vis(1), () -> vis(-1),
                    () -> withHints(List.of(tr("vis"), tr(ChatFormatting.YELLOW, "vis." + i("vis")), tr(ChatFormatting.GRAY, "vis." + i("vis") + ".info")), KeyHints.cycle())), off);
            manage(cycle(page, 246, 34, () -> BAL_ICON[i("bal")], () -> bal(1), () -> bal(-1),
                    () -> withHints(List.of(tr("bal"), tr(ChatFormatting.YELLOW, "bal." + i("bal")), tr(ChatFormatting.GRAY, "bal." + i("bal") + ".info")), KeyHints.cycle())), off);

            // row 2: a player's name, then add / manager / remove / hand over, and delete at the end
            field(page, 24, 56, 146, () -> playerText, v -> playerText = v, "name_field", () -> List.of(tr("name_field.tip"), tr(ChatFormatting.GRAY, "name_field.info")));
            manage(action(page, 174, 54, "allow", () -> addRole(RiftLogic.Role.MEMBER), () -> List.of(tr("allow"), tr(ChatFormatting.GRAY, "allow.info"))), off);
            manage(action(page, 192, 54, "members", () -> addRole(RiftLogic.Role.MANAGER), () -> List.of(tr("make_manager"), tr(ChatFormatting.GRAY, "make_manager.info"))), off);
            manage(action(page, 210, 54, "deny", () -> addRole(RiftLogic.Role.NONE), () -> List.of(tr("deny"), tr(ChatFormatting.GRAY, "deny.info"))), off);
            manage(action(page, 232, 54, "crown", this::transfer, () -> List.of(tr("transfer"), tr(ChatFormatting.GRAY, "transfer.info"))), off);
            manage(action(page, 288, 54, UiIcons.DELETE.sprite(), this::delete, () -> List.of(tr("delete"), tr(ChatFormatting.RED, "delete.info1"), tr(ChatFormatting.GRAY, "delete.info2"))), off);

            label(page, 24, 74, 140, () -> tr("roles"), () -> Palette.BG.text(), 0)
                    .setTooltip(() -> List.of(tr("roles"), tr(ChatFormatting.GRAY, "roles.info1"), tr(ChatFormatting.GRAY, "roles.info2"), tr(ChatFormatting.GRAY, "roles.info3")));
            // #93: the members list takes the whole width (the channel log is gone). These controls are the channel's
            // permissions; they move to the Permissions side button with #86.
            roleRows = ChannelMembers.build(TOOLKIT, page, 24, 84, 273, 120, () -> tr(loaded ? (hasChannel() ? "roles.none" : "no_channel") : "loading"),
                    new ChannelMembers.Host() {
                        @Override
                        public JsonArray members() {
                            return a("roles");
                        }

                        @Override
                        public boolean mayManage() {
                            return manager();
                        }

                        @Override
                        public void say(Component message) {
                            View.this.say(message);
                        }

                        @Override
                        public void setRole(JsonObject o, int nr) {
                            JsonObject m = new JsonObject();
                            m.addProperty("u", o.get("u").getAsString());
                            m.addProperty("name", "");
                            m.addProperty("r", nr);
                            View.this.say("good", "msg.role_sending", o.get("n").getAsString(), str(nr == 0 ? "role.remove" : "role." + ROLE_KEYS[nr]));
                            send("role", m);
                        }
                    }, true);
        }

        /** Channel buttons are grey without a channel or for non-managers, and their tooltip says why. */
        private GuiButton manage(GuiButton b, Supplier<Boolean> off) {
            b.setDisabled(off);
            var tip = b.getTooltip();
            b.setTooltip(() -> {
                List<Component> l = new ArrayList<>(tip == null ? List.of() : tip.get());
                if (!hasChannel()) l.add(tr(ChatFormatting.RED, "needs_channel"));
                else if (!role().manage) l.add(tr(ChatFormatting.RED, "needs_manager"));
                return l;
            });
            return b;
        }
        private String renameText = "";
        private GuiTextField renameField;

        /** Rename the channel: only its label changes; every crystal stays on it (channels are kept by id). */
        private void rename() {
            if (!manager()) return;
            String n = renameField != null ? renameField.getValue() : renameText;
            if (n.isBlank()) {
                say("bad", "msg.type_name");
                return;
            }
            n = RiftLogic.cleanName(n);
            if (n.equals(t("chn"))) {
                say("amber", "msg.same_name", n);
                return;
            }
            JsonObject o = new JsonObject();
            o.addProperty("name", n);
            say("good", "msg.renaming", n);
            send("rename", o);
            if (renameField != null) renameField.setFocus(false);
        }

        private void colour(int d) {
            if (!manager()) return;
            int cur = 0;
            for (int k = 0; k < RiftLogic.COLOURS.length; k++) if (RiftLogic.COLOURS[k] == i("chc")) cur = k;
            int v = Math.floorMod(cur + d, RiftLogic.COLOURS.length);
            s.addProperty("chc", RiftLogic.COLOURS[v]);
            say(tr("msg.colour", v + 1).withColor(RiftLogic.COLOURS[v]));
            JsonObject o = new JsonObject();
            o.addProperty("v", v);
            send("colour", o);
        }

        private void sigil(int d) {
            if (!manager()) return;
            int v = Math.floorMod(i("chi") + d, RiftLogic.ICONS);
            s.addProperty("chi", v);
            say("good", "msg.icon", str("sigil." + v));
            JsonObject o = new JsonObject();
            o.addProperty("v", v);
            send("icon", o);
        }

        private void vis(int d) {
            if (!manager()) return;
            int v = Math.floorMod(i("vis") + d, 3);
            s.addProperty("vis", v);
            say("good", "msg.vis", str("vis." + v));
            JsonObject o = new JsonObject();
            o.addProperty("v", v);
            send("vis", o);
        }

        private void bal(int d) {
            if (!manager()) return;
            int v = Math.floorMod(i("bal") + d, 4);
            s.addProperty("bal", v);
            say("good", "msg.bal", str("bal." + v));
            JsonObject o = new JsonObject();
            o.addProperty("v", v);
            send("bal", o);
        }

        private void transfer() {
            if (!manager()) return;
            if (!b("isOwner")) {
                say("bad", "msg.owner_only");
                return;
            }
            if (playerText.isBlank()) {
                say("bad", "msg.type_player");
                return;
            }
            JsonObject o = new JsonObject();
            o.addProperty("name", playerText.trim());
            say("amber", "msg.transferring", playerText.trim());
            send("owner", o);
        }

        private void delete() {
            if (!manager()) return;
            if (!b("isOwner")) {
                say("bad", "msg.owner_only");
                return;
            }
            if (!deleteArmed) {
                deleteArmed = true;
                say("bad", "msg.delete_confirm", t("chn"));
                return;
            }
            deleteArmed = false;
            say("amber", "msg.deleting", t("chn"));
            send("delete");
        }

        private void addRole(RiftLogic.Role r) {
            if (!manager()) return;
            if (playerText.isBlank()) {
                say("bad", "msg.type_player");
                return;
            }
            JsonObject o = new JsonObject();
            o.addProperty("name", playerText.trim());
            o.addProperty("r", r == RiftLogic.Role.NONE ? 0 : r.ordinal());
            say("good", "msg.role_sending", playerText.trim(), str("role." + ROLE_KEYS[r.ordinal()]));
            send("role", o);
        }

        // ============================================================================================ Settings and Info pages (#86; were Extras, #95)

        /** Settings (side button): copy / paste / reset, theme and sky beam, chunk loading and the comparator. */
        private void buildSettings(GuiElement<?> root) {
            GuiElement<?> page = page(root, SETTINGS);
            boolean crystal = kind() == RiftLogic.KIND_CRYSTAL;
            // three groups, each a heading and one row of 16 px buttons; 30 px from heading to heading
            label(page, 24, 36, 283, () -> tr("settings"), () -> Palette.BG.text(), 0);
            if (crystal) {
                action(page, 24, 48, UiIcons.COPY.sprite(), this::copy, () -> List.of(tr("copy"), tr(ChatFormatting.GRAY, "copy.info1"), tr(ChatFormatting.GRAY, "copy.info2")))
                        .setEnabled(() -> !isVoid());
                action(page, 42, 48, UiIcons.PASTE.sprite(), this::paste, () -> List.of(tr("paste"), tr(ChatFormatting.GRAY, "paste.info1"), tr(ChatFormatting.GRAY, "paste.info2")))
                        .setEnabled(() -> !isVoid());
                action(page, 60, 48, UiIcons.RESET.sprite(), this::reset, () -> List.of(tr("reset"), tr(ChatFormatting.GRAY, "reset.info1"), tr(ChatFormatting.GRAY, "reset.info2")))
                        .setEnabled(() -> !isVoid());
                small(page, 82, 52, 200, () -> s.has("clip") ? tr("clip.has", str("tier." + s.getAsJsonObject("clip").get("t").getAsInt())) : tr("clip.empty"), ListColours::dim)
                        .setEnabled(() -> !isVoid());
            }

            label(page, 24, 72, 283, () -> tr("look"), () -> Palette.BG.text(), 0);
            // a 16 px button like the others, with Brandon's Core's theme icon; one theme for every screen
            GuiButton theme = FlatButton.icon(page, () -> FlatButton.hdSprite("theme")) // #210: the flat theme button
                    .setTooltip(() -> List.of(tr("theme"), Component.translatable(BCConfig.darkMode ? "screen.draconicascension.theme.light" : "screen.draconicascension.theme.dark").withStyle(ChatFormatting.GRAY)))
                    .onPress(() -> {
                        say(Component.translatable(BCConfig.darkMode ? "screen.draconicascension.theme.light" : "screen.draconicascension.theme.dark").withColor(th("good") & 0xFFFFFF));
                        BCConfig.modifyClientProperty("darkMode", e -> e.setBoolean(!BCConfig.darkMode));
                    });
            place(theme, page, 24, 84, 16, 16);
            small(page, 44, 88, 70, () -> tr("theme"), () -> Palette.BG.text());
            // #248: on / off settings are flat switches with their name (style guide 1b), as on every flat Settings window
            if (crystal) SidePanel.flatToggleRow(page, 120, 84, () -> b("beam"), () -> flip("beam", "beam"), tr("beam"),
                    () -> List.of(tr("beam"), onOff(b("beam")), tr(ChatFormatting.GRAY, "beam.info1"), tr(ChatFormatting.GRAY, "beam.info2")));

            if (!crystal) return;
            label(page, 24, 108, 283, () -> tr("options"), () -> Palette.BG.text(), 0);
            SidePanel.flatToggleRow(page, 24, 120, () -> b("load"), this::toggleLoad, tr("load"),
                    () -> List.of(tr("load"), onOff(b("load")), tr(ChatFormatting.GRAY, "load.info1", NumberFormat.shortNum(tu().has("loadCost") ? tu().get("loadCost").getAsLong() : 0)),
                            tr(ChatFormatting.GRAY, "load.info2"), tu().has("loadOk") && !tu().get("loadOk").getAsBoolean() ? tr(ChatFormatting.RED, "cfg_off") : b("lc") ? tr(ChatFormatting.GREEN, "load.now") : Component.empty()));
            // #248 (#214): a pick-one is a pill with words (Buffer fill / Flow), not a cycling icon
            Supplier<List<Component>> cmpTip = () -> List.of(tr("cmp"), tr(ChatFormatting.YELLOW, "cmp." + i("cmp")), tr(ChatFormatting.GRAY, "cmp.now", i("cmpOut")), tr(ChatFormatting.GRAY, "cmp.info"));
            small(page, 24, 142, CMP_LABEL_W, () -> tr("cmp"), () -> Palette.BG.text()).setTooltip(cmpTip);
            strip(page, 24 + CMP_LABEL_W + 4, 139, CMP_PILL_W, List.of(() -> tr("cmp.0"), () -> tr("cmp.1")), () -> Math.floorMod(i("cmp"), 2), this::setCmp, k -> cmpTip.get());
        }

        /** Info (side button): what the block does, its numbers (About), and the guide button (was the header's "?"). */
        private void buildInfo(GuiElement<?> root) {
            GuiElement<?> page = page(root, INFO);
            // the title is the header already: this column says what it does, then the guide right under it
            label(page, 24, 36, 120, () -> tr("info.what"), () -> Palette.BG.text(), 0);
            para(page, 24, 48, 120, 9, () -> tr("info.1").append(" ").append(tr("info.3")), ListColours::dim)
                    .setTooltip(this::infoTip);
            action(page, 24, 144, UiIcons.GUIDE.sprite(), this::openGuide, () -> List.of(tr("help"), tr(ChatFormatting.GRAY, "help.info")));
            small(page, 44, 148, 100, () -> tr("help"), () -> Palette.BG.text());
            if (kind() == RiftLogic.KIND_CRYSTAL) buildAbout(page, 150, 36);
        }

        /**
         * #272: the Guide button asks through {@link dev.restjack.draconicascension.ui.GuideNet}, as every Info window's does
         * (it was the Rift message "help"); the button sits on the Info page only, so it opens the Rift Crystal page.
         */
        private void openGuide() {
            SidePanel.openGuide(GuidePages.page("rift_crystal"), this::say);
        }

        /** About this crystal: tier, rate, reach, fees, buffer, owner. #95: alone in the right column now. */
        private void buildAbout(GuiElement<?> page, double x, double y) {
            label(page, x, y, 157, () -> tr("about"), () -> Palette.BG.text(), 0)
                    .setTooltip(() -> List.of(tr("about"), tr(ChatFormatting.GRAY, "about.info")));
            // #254: a StatRows card (name left, value right), as wide as the Flow box so the fee fits; only the owner's
            // name can be too long: it shows whole in the tooltip
            place(StatRows.create(page, this::aboutRows).setTooltip(() -> List.of(tr("about"), tr(ChatFormatting.GRAY, "about.info"),
                    tr(ChatFormatting.GRAY, "about.owner.line", t("own")))), page, x, y + 12, 157, StatRows.height(8));
        }

        private List<StatRows.Row> aboutRows() {
            JsonObject t = tu();
            int tier = i("tier");
            if (!t.has("range")) return List.of();
            int range = t.getAsJsonArray("range").get(Math.min(tier, 4)).getAsInt();
            boolean cross = t.getAsJsonArray("cross").get(Math.min(tier, 4)).getAsBoolean() || b("up");
            String tierFee = t.has("tfee") ? RiftLogic.pct(100 * t.getAsJsonArray("tfee").get(Math.min(tier, 4)).getAsDouble()) : "100";
            return List.of(
                    StatRows.row(tr("about.tier"), Component.literal(str("tier." + tier))),
                    StatRows.row(tr("about.rate"), Component.literal(NumberFormat.opt(tierCap()))),
                    StatRows.row(tr("about.range"), range == RiftLogic.RANGE_ANY ? tr("about.range_any")
                            : range == RiftLogic.RANGE_DIM ? tr("about.range_dim") : tr("about.range.blocks", range)),
                    StatRows.row(tr("about.cross"), tr(cross ? "about.cross.yes" : "about.cross.no")),
                    StatRows.row(tr("about.fee"), Component.literal(feeLine())),
                    StatRows.row(tr("about.tierfee"), Component.literal(tierFee + "%")),
                    StatRows.row(tr("about.buffer"), Component.literal(NumberFormat.op(l("m")))),
                    StatRows.row(tr("about.owner"), Component.literal(t("own"))));
        }

        private Component surgeNow() {
            if (i("surge") > 0) return tr(ChatFormatting.GREEN, "surge.on", NumberFormat.duration(i("surge")));
            if (i("cd") > 0) return tr(ChatFormatting.GOLD, "surge.cd", NumberFormat.duration(i("cd")));
            return tr(ChatFormatting.GRAY, "surge.ready");
        }

        private void surge() {
            if (!editable()) return;
            if (!hasChannel()) {
                say("bad", "msg.no_channel");
                return;
            }
            if (i("surge") > 0 || i("cd") > 0) {
                say("amber", i("surge") > 0 ? "msg.surging" : "msg.surge_wait", NumberFormat.duration(Math.max(i("surge"), i("cd"))));
                return;
            }
            say("good", "msg.surge_start");
            send("surge");
        }

        private void toggleLoad() {
            if (!editable()) return;
            if (tu().has("loadOk") && !tu().get("loadOk").getAsBoolean()) {
                say("bad", "msg.load_off_cfg");
                return;
            }
            flip("load", "load");
        }

        private void copy() {
            if (notLoaded()) return;
            say("good", "msg.copying");
            send("copy");
        }

        private void paste() {
            if (!editable()) return;
            if (!s.has("clip")) {
                say("bad", "msg.clip_empty");
                return;
            }
            say("good", "msg.pasting");
            send("paste");
        }

        private void reset() {
            if (!editable()) return;
            say("amber", "msg.resetting");
            send("reset");
        }

        // ============================================================================================ Creative page: Source / Void (#128)

        private String capText(long cap) {
            return cap <= 0 || cap >= RiftLogic.VOID_UNLIMITED ? str("void.unlimited") : NumberFormat.opt(cap);
        }

        /** The typed-value box writes the limit without the unit (it is in the tooltip and the line above). */
        private String capShort(long cap) {
            return cap <= 0 || cap >= RiftLogic.VOID_UNLIMITED ? str("void.unlimited") : NumberFormat.shortNum(cap);
        }

        private static final String[] VOID_LABEL = {"1k", "10k", "100k", "1M", "10M", "100M", "1G", "∞"};

        private void buildVoid(GuiElement<?> root) {
            GuiElement<?> page = page(root, VOID);
            // the switch: a pick-one choice (like radio buttons), so it uses the toggle look
            label(page, 24, 40, 60, () -> tr("creative.mode"), () -> Palette.BG.text(), 0)
                    .setTooltip(() -> List.of(tr("creative.mode"), tr(ChatFormatting.GRAY, "creative.mode.info")));
            // #210: Source / Void is a pick-one choice: one pill with the two words
            String[] kinds = {"source", "void"};
            strip(page, 86, 37, 124, List.of(() -> tr("creative.source"), () -> tr("creative.void")), () -> isVoid() ? 1 : 0, k -> setVoid(k == 1),
                    k -> withHints(List.of(tr("creative." + kinds[k]), onOff(isVoid() == (k == 1)), tr(ChatFormatting.GRAY, "creative." + kinds[k] + ".info1"),
                            tr(ChatFormatting.GRAY, "creative." + kinds[k] + ".info2")), KeyHints.of().click(P + "creative.pick")));

            // Source mode: what it does, wrapped at full size (#207: the third line was cut with "...")
            GuiElement<?> source = new GuiRectangle(page).setEnabled(() -> !isVoid());
            Constraints.bind(source, page);
            para(source, 24, 62, 283, 6, () -> tr("creative.source.foot1").append(" ").append(tr("creative.source.foot2")).append(" ")
                    .append(tr("creative.source.foot3")), ListColours::dim);

            // Void mode: intake limit, live numbers, resets
            GuiElement<?> v = new GuiRectangle(page).setEnabled(this::isVoid);
            Constraints.bind(v, page);
            // #210: the label only; the limit shows in the box beside it (and on the picked preset)
            label(v, 24, 58, 200, () -> tr("void.cap.tip"), () -> Palette.BG.text(), 0)
                    .setTooltip(() -> List.of(tr("void.cap.tip"), tr(ChatFormatting.GRAY, "void.cap.info1"), tr(ChatFormatting.GRAY, "void.cap.info2")));
            // the typed value: the shared number box (#88), "2.5M", "10k", "Unlimited"
            numberBox(v, 226, 56, () -> RiftLogic.VOID_INPUT, () -> l("vcap"), this::capShort, this::voidTyped,
                    () -> withHints(List.of(tr("void.type.tip"), tr(ChatFormatting.GRAY, "void.type.info")), NumberInput.typeHints()));
            action(v, 291, 54, UiIcons.RESET.sprite(), this::reset, () -> List.of(tr("reset"), tr(ChatFormatting.GRAY, "void.reset.info")));
            // presets: a pick-one choice too: the one in use green, the others grey + red corner
            // #210: the presets are one pick-one pill; none picked while a typed limit is in use
            List<Supplier<Component>> presetWords = new ArrayList<>();
            for (String w : VOID_LABEL) presetWords.add(() -> Component.literal(w));
            strip(v, 24, 73, 283, presetWords, () -> {
                for (int k = 0; k < RiftLogic.VOID_PRESETS.length; k++) if (l("vcap") == RiftLogic.VOID_PRESETS[k]) return k;
                return -1;
            }, k -> setVoidCap(RiftLogic.VOID_PRESETS[k]), kk -> {
                long val = RiftLogic.VOID_PRESETS[kk];
                return kk == 7 ? List.of(tr("void.preset", capText(val)), onOff(l("vcap") == val), tr(ChatFormatting.GRAY, "void.preset.inf"))
                        : withHints(List.of(tr("void.preset", capText(val)), onOff(l("vcap") == val)), KeyHints.of().click(P + "void.preset.info"));
            });

            GuiRectangle box = box(v, 24, 94, 245, 62);
            box.setTooltip(() -> List.of(tr("void.stats"), tr(ChatFormatting.GRAY, "void.stats.info")));
            label(box, 4, 4, 237, () -> tr("void.now", NumberFormat.shortNum(l("vlast"))), ListColours::value, 0);
            label(box, 4, 15.5, 237, () -> tr("void.avg", NumberFormat.shortNum(l("vavg"))), ListColours::text, 0);
            label(box, 4, 27, 237, () -> tr("void.peak", NumberFormat.shortNum(l("vpeak"))), ListColours::text, 0);
            label(box, 4, 38.5, 237, () -> tr("void.total", NumberFormat.shortNum(l("vtotal"))), ListColours::text, 0);
            label(box, 4, 50, 237, () -> tr("void.cmp", i("cmpOut")), ListColours::dim, 0);
            // #210: flat "Reset" word buttons level with the Peak and Total lines (were two unlabelled icons with red marks)
            textAction(v, 273, 94 + 26, 34, () -> tr("reset"), () -> resetVoid("vpeak"), () -> List.of(tr("void.rpeak"), tr(ChatFormatting.GRAY, "void.rpeak.info")));
            textAction(v, 273, 94 + 37.5, 34, () -> tr("reset"), () -> resetVoid("vtotal"), () -> List.of(tr("void.rtotal"), tr(ChatFormatting.GRAY, "void.rtotal.info")));
            for (int k = 1; k <= 4; k++) {
                int line = k;
                label(v, 24, 160 + (k - 1) * 11, 283, () -> tr("void.foot" + line), ListColours::dim, 0);
            }
        }

        /** The Source / Void switch (#128). */
        private void setVoid(boolean toVoid) {
            if (!editable()) return;
            if (isVoid() == toVoid) {
                say("amber", toVoid ? "msg.void_already" : "msg.source_already");
                return;
            }
            if (toVoid) {
                s.addProperty("void", true);
                s.addProperty("mode", RiftLogic.MODE_OUT);
            } else {
                s.remove("void");
                s.addProperty("mode", RiftLogic.MODE_IN);
            }
            say("good", toVoid ? "msg.void_on" : "msg.source_on");
            JsonObject o = new JsonObject();
            o.addProperty("v", toVoid);
            send("void", o);
        }

        private void setVoidCap(long v) {
            if (!editable()) return;
            s.addProperty("vcap", v);
            say("good", "msg.void_cap", capText(v));
            JsonObject o = new JsonObject();
            o.addProperty("v", v);
            send("vcap", o);
        }

        /** A limit typed in the shared box (#88): read and clamped by {@link RiftLogic#VOID_INPUT}. */
        private void voidTyped(NumberInput.Typed t) {
            long cap = RiftLogic.voidCapOf(t);
            if (cap < 0) {
                say("bad", "msg.void_bad", t.text().trim());
                return;
            }
            setVoidCap(cap);
            if (t.result() == NumberInput.Result.SNAPPED && cap > 0) say(NumberBox.message(t, this::capText).copy().withColor(th("amber") & 0xFFFFFF));
        }

        private void resetVoid(String what) {
            if (!editable()) return;
            s.addProperty(what, 0);
            say("amber", what.equals("vpeak") ? "msg.void_rpeak" : "msg.void_rtotal");
            send(what);
        }

        // ============================================================================================ text

        private List<Component> barTip() {
            return List.of(tr("bar"), tr(ChatFormatting.GRAY, "bar.info1", NumberFormat.shortNum(l("e")), NumberFormat.shortNum(l("m"))), tr(ChatFormatting.GRAY, "bar.info2"));
        }

        private List<Component> infoTip() {
            List<Component> out = new ArrayList<>(List.of(title(), tr(ChatFormatting.GRAY, "info.1"), tr(ChatFormatting.GRAY, "info.2"), tr(ChatFormatting.GRAY, "info.3"), tr(ChatFormatting.GRAY, "info.4")));
            if (kind() == RiftLogic.KIND_CRYSTAL) out.add(tr(ChatFormatting.GRAY, "info.prio")); // #89
            return out;
        }

        private Component statusLine() {
            if (!loaded) return tr("loading");
            if (flash != null && ScreenClock.millis() < flashUntil) return flash;
            String st = t("st");
            // #101: the server sends the state next to the reason; a screen export without it maps the code here
            MutableComponent idle = control == null ? null : control.idleLine(); // #487: the Control's state first
            if (idle != null) return idle;
            int rs = s.has("red") ? i("red") : 0;
            StatusState state = StatusState.of(s.has(StatusState.JSON) ? t(StatusState.JSON) : null, RiftLogic.statusState(st, rs));
            if (st.equals("no_channel") && tab == LINK) return StatusBox.paint(tr("pick_here"), state);
            if (creative() && !isVoid() && st.equals("running")) return StatusBox.paint(tr("source_running"), state); // #210: it makes power
            return StatusBox.paint(Component.translatable(RiftLogic.statusKey(st, rs)), state); // #487: a redstone stop as the Control panel says it
        }

        /**
         * The status box's bottom line, at full size: as many parts as fit, in this order. The tooltip has every part.
         * #210: counts, not the switches again (mode, chunk loading: they show on their own controls).
         */
        private Component summaryLine() {
            Font font = dev.restjack.draconicascension.ui.UiFont.current();
            String line = "";
            for (String p : summaryParts()) {
                String next = line.isEmpty() ? p : line + " · " + p;
                if (font.width(next) > 274) break;
                line = next;
            }
            return Component.literal(line);
        }

        /** Does the status box's line 2 show the channel's In / Out (a Rift Crystal on a channel, not a void)? #210 */
        private boolean flowInStatus() {
            return !isVoid() && kind() == RiftLogic.KIND_CRYSTAL && hasChannel();
        }

        private List<String> summaryParts() {
            List<String> w = new ArrayList<>();
            if (isVoid()) {
                // #210: not on the Void page, where the limit box and the presets already show it
                if (tab != VOID) w.add(str("void.short", capText(l("vcap"))));
                w.add(str("void.now", NumberFormat.shortNum(l("vlast"))));
            } else if (flowInStatus()) {
                w.add(t("chn"));
                w.add(Component.translatable("ui.draconicascension.flow", NumberFormat.shortNum(l("fin")), NumberFormat.shortNum(l("fout"))).getString());
                if (l("lim") > 0) w.add(str("rate", NumberFormat.shortNum(l("lim")), NumberFormat.shortNum(tierCap())));
            }
            if (hasChannel()) w.add(str("role." + ROLE_KEYS[role().ordinal()]));
            if (w.isEmpty()) w.add(str("no_channel"));
            return w;
        }

        /** The channel chip next to the tabs: sigil in colour + name (#210: the flow went to the status box's line 2). */
        private final class Chip extends GuiElement<Chip> implements BackgroundRender {
            Chip(@NotNull GuiParent<?> parent) {
                super(parent);
                setTooltip(() -> hasChannel() ? List.of(Component.literal(t("chn")).withColor(i("chc")), Component.translatable("ui.draconicascension.flow", NumberFormat.shortNum(l("fin")), NumberFormat.shortNum(l("fout"))).withStyle(ChatFormatting.GRAY),
                        tr(ChatFormatting.GRAY, "chip.info")) : List.of(tr("no_channel"), tr(ChatFormatting.GRAY, "pick")));
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                double x = xMin(), y = yMin();
                if (!hasChannel()) {
                    drawFit(r, r.font(), str(loaded ? "no_channel" : "loading"), x + 2, y + 4, xSize() - 4, th("dim"), 0, 1F);
                    return;
                }
                r.texRect(FieldCrystalClient.TEX.get("rift/sigil_" + i("chi")), x, y, 16, 16, 0xFF000000 | i("chc"));
                // #210: the name only (the flow is on the Network page), in a colour that reads on both themes (#209)
                drawTrim(r, r.font(), t("chn"), x + 19, y + 4, xSize() - 19, ListColours.on(0xFF000000 | i("chc")), 0);
            }
        }

        // ============================================================================================ network + state

        void send(String action) {
            send(action, new JsonObject());
        }

        private void send(String action, JsonObject msg) {
            msg.addProperty("a", action);
            if (!msg.has("page")) msg.addProperty("page", pageName());
            RiftClient.send(pos, msg);
        }

        void receive(JsonObject msg) {
            if (msg.has("closed")) {
                if (msg.has("say")) reply(msg.getAsJsonObject("say"));
                closed = true;
                return;
            }
            if (!msg.has("x") || msg.get("x").getAsInt() != pos.getX() || msg.get("y").getAsInt() != pos.getY() || msg.get("z").getAsInt() != pos.getZ()) return;
            // keep lists a page did not ask for
            for (String k : new String[]{"net", "hin", "hout", "roles"}) if (!msg.has(k) && s.has(k)) msg.add(k, s.get(k));
            s = msg;
            loaded = true;
            if (renameField != null && !renameField.isFocused() && !t("chn").equals(renameField.getValue())) renameField.setValue(t("chn"));
            if (tab < SETTINGS && !tabs().contains(tab)) tab = tabs().get(0);
            if (chanRows != null) chanRows.refresh();
            fill(netRows, a("net").size());
            if (roleRows != null) roleRows.refresh();
            if (msg.has("say")) reply(msg.getAsJsonObject("say"));
        }

        /** The server's answer: msg.<key> with its arguments; good / bad picked from the key. */
        private void reply(JsonObject r) {
            JsonArray a = r.getAsJsonArray("n");
            Object[] args = new Object[a.size()];
            for (int k = 0; k < args.length; k++) {
                String v = a.get(k).getAsString();
                args[k] = v;
            }
            String key = r.get("k").getAsString();
            boolean good = List.of("created", "joined", "left", "copied", "pasted", "reset", "renamed", "role_set", "owner_set",
                    "deleted", "member_on", "member_off", "surging").contains(key);
            say(good ? "good" : "bad", "msg." + key, args);
        }

        // ============================================================================================ text at full size (#177: trimmed, never scaled)

        static void drawFit(GuiRender r, Font font, String text, double x, double y, double w, int colour, int align) {
            drawFit(r, font, Component.literal(text), x, y, w, colour, align, 1F);
        }

        static void drawFit(GuiRender r, Font font, String text, double x, double y, double w, int colour, int align, float base) {
            drawFit(r, font, Component.literal(text), x, y, w, colour, align, base);
        }

        /** Names only (channel, player): full size, cut with "..." when too long; every caller has the full name in a tooltip. */
        static void drawTrim(GuiRender r, Font font, String text, double x, double y, double w, int colour, int align) {
            drawFit(r, font, text, x, y, w, colour, align);
        }

        /**
         * Text at {@code base} size (1, or bigger), never scaled down (#177): too long is trimmed with "..." ({@link Texts#trim});
         * the place that draws it has the full text in its tooltip ({@link Label} adds it itself). Align 0 left, 1 centre, 2 right.
         */
        static void drawFit(GuiRender r, Font font, Component text, double x, double y, double w, int colour, int align, float base) {
            if (font.width(text) == 0) return;
            if (font.width(text) * base > w) text = Texts.trim(font, text, (int) (w / base));
            double dw = font.width(text) * base;
            double dx = align == 2 ? x + w - dw : align == 1 ? x + (w - dw) / 2 : x;
            if (base == 1F) {
                r.drawString(text, dx, y, colour, false);
                return;
            }
            var pose = r.pose();
            pose.pushPose();
            pose.translate(dx, y, 0);
            pose.scale(base, base, 1);
            r.drawString(text, 0, 0, colour, false);
            pose.popPose();
        }

        /** True when {@link #drawFit} would trim the text. */
        static boolean cut(Font font, Component text, double w, float base) {
            return font.width(text) * base > w;
        }

        private static final class Para extends GuiElement<Para> implements BackgroundRender {
            private final Supplier<Component> text;
            private final IntSupplier colour;

            Para(@NotNull GuiParent<?> parent, Supplier<Component> text, IntSupplier colour) {
                super(parent);
                this.text = text;
                this.colour = colour;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                var lines = r.font().getSplitter().splitLines(text.get(), (int) xSize(), net.minecraft.network.chat.Style.EMPTY);
                int max = (int) (ySize() / 10);
                for (int k = 0; k < lines.size() && k < max; k++)
                    drawFit(r, r.font(), Component.literal(lines.get(k).getString()), xMin(), yMin() + k * 10, xSize(), colour.getAsInt(), 0, 1F);
            }
        }

        private static final class Label extends GuiElement<Label> implements BackgroundRender {
            private final Supplier<Component> text;
            private final IntSupplier colour;
            private final int align;
            private final float base;
            private boolean trim;

            Label(@NotNull GuiParent<?> parent, Supplier<Component> text, IntSupplier colour, int align, float base) {
                super(parent);
                this.text = text;
                this.colour = colour;
                this.align = align;
                this.base = base;
                // #177: a line cut with "..." shows in full on hover, above the box's own tooltip (an uncut line adds nothing)
                setTooltip(() -> {
                    Component c = text.get();
                    if (trim || !cut(font(), c, xSize(), base)) return List.of();
                    List<Component> tip = new ArrayList<>(List.of(c));
                    if (getParent() instanceof GuiElement<?> p && p.getTooltip() != null) tip.addAll(p.getTooltip().get());
                    return tip;
                });
            }

            /** For a line holding a name: cut with "..." instead of shrunk (the element's tooltip must have the full text). */
            Label trim() {
                trim = true;
                return this;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                Component c = text.get();
                Font font = r.font();
                if (trim) c = Texts.trim(font, c, (int) xSize());
                drawFit(r, font, c, xMin(), yMin(), xSize(), colour.getAsInt(), align, base);
            }
        }
    }
}
