package dev.restjack.draconicascension.rift.client;

import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Direction;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import com.brandon3055.brandonscore.client.gui.modulargui.templates.ButtonRow;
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
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.rift.RiftNode;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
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
 * click, tooltips everywhere). 312 x 236, fits 320 x 240. One screen, pages by what it is for: a crystal (Link,
 * Sides, Network, Channel, Extras) or the Meter (Link, Device, Network, Channel). State comes from RiftNet as JSON; controls change the local copy at once and the server answers.
 */
final class RiftScreen extends ModularGuiScreen {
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

    static final int CRYSTAL = 0, LINK = 0, SIDES = 1, NETWORK = 2, CHANNEL = 3, EXTRAS = 4, DEVICE = 5, VOID = 6;

    private static final class View implements GuiProvider {
        private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.rift");
        /** The lang prefix of {@link #TOOLKIT}, with the dot. */
        private static final String P = "screen.draconicascension.rift.";
        private static final int W = 312, H = 236;
        private static final int LIST_BG = 0xFF1A1A1A, LIST_EDGE = 0xFF555555, LIST_TEXT = 0xFFD0D0D0, DIM = 0xFF8A8A8A, VALUE = 0xFF7FD8FF,
                IN_C = 0xFFC890FF, OUT_C = 0xFF4FF0E0;
        private static final String[] MODE_ICON = {"mode_in", "mode_out", "mode_both"};
        private static final String[] VIS_ICON = {"vis_private", "vis_team", "vis_public"};
        private static final String[] BAL_ICON = {"bal_priority", "bal_rr", "bal_even", "bal_lowest"};
        private static final String[] ROLE_KEYS = {"owner", "manager", "member", "none"};
        private static int lastTab;

        final BlockPos pos;
        private JsonObject s = new JsonObject();
        private boolean loaded, closed;
        private int tab;
        private Component flash;
        private long flashUntil;
        private String nameText = "", playerText = "";
        private GuiList<Integer> chanRows, netRows, roleRows, logRows;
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

        /** 0 crystal, 4 Meter; from the block before the first state arrives. */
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
            int k = kind();
            if (k == RiftLogic.KIND_CRYSTAL) {
                // #128: the Creative page (Source / Void) on every Creative Rift Crystal; Extras only in Source mode
                if (isVoid()) return List.of(LINK, SIDES, NETWORK, CHANNEL, VOID);
                return creative() ? List.of(LINK, SIDES, NETWORK, CHANNEL, EXTRAS, VOID) : List.of(LINK, SIDES, NETWORK, CHANNEL, EXTRAS);
            }
            return List.of(LINK, DEVICE, NETWORK, CHANNEL);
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
        private static final NumberInput PERCENT = NumberInput.numbers(0, 100);
        /** Flow alarm: steps of 1k OP/t (0 = off). */
        private static final NumberInput FLOW_BELOW = NumberInput.numbers(0, 1_000_000_000_000L).unit(1_000).suffix(" OP/t");

        /** Rate limit: steps of 1k OP/t from 1k up to the tier cap; "Unlimited" or the cap = follow the tier (0). */
        private NumberInput rateSpec() {
            long cap = Math.max(1, tierCap());
            return NumberInput.numbers(Math.min(1_000, cap), cap).unit(1_000).suffix(" OP/t").unlimited(0);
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

        private static ChatFormatting good(boolean on) {
            return on ? (BCConfig.darkMode ? ChatFormatting.GREEN : ChatFormatting.DARK_GREEN) : (BCConfig.darkMode ? ChatFormatting.RED : ChatFormatting.DARK_RED);
        }

        private static int th(String which) {
            boolean d = BCConfig.darkMode;
            return switch (which) {
                case "good" -> d ? 0xFF55E055 : 0xFF0F6A14;
                case "bad" -> d ? 0xFFFF6060 : 0xFF9A1010;
                case "amber" -> d ? 0xFFFFC040 : 0xFF7A4A00;
                default -> d ? 0xFF8A8A8A : 0xFF505050;
            };
        }

        private static MutableComponent onOff(boolean on) {
            return tr(on ? "on" : "off").withStyle(good(on));
        }

        private void say(Component c) {
            flash = c;
            flashUntil = System.currentTimeMillis() + 5000;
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
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
        }

        // -------------------------------------------------------------------------------------- build

        @Override
        public GuiElement<?> createRootElement(ModularGui gui) {
            GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
            GuiTexture bg = new GuiTexture(root.getContentElement(), BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
            Constraints.bind(bg, root.getContentElement());
            return root;
        }

        @Override
        public void buildGui(ModularGui gui) {
            gui.initStandardGui(W, H);
            GuiElement<?> root = gui.getRoot();
            TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

            ButtonRow buttons = ButtonRow.topRightInside(root, Direction.LEFT, 3, 3).setSpacing(1);
            buttons.addButton(e -> ScreenKit.themeButton(TOOLKIT, e, c -> say(c.copy().withColor(th("good") & 0xFFFFFF))));
            buttons.addButton(e -> TOOLKIT.createIconButton(e, 12, BCGuiTextures.getter("info_panel")).setTooltip(this::infoTip)
                    .onPress(() -> say("good", "msg.info")));
            buttons.addButton(e -> TOOLKIT.createIconButton(e, 12, () -> FieldCrystalClient.TEX.get("rift/help"))
                    .setTooltip(() -> List.of(tr("help"), tr(ChatFormatting.GRAY, "help.info")))
                    .onPress(() -> {
                        say("good", "msg.help");
                        JsonObject m = new JsonObject();
                        m.addProperty("page", tab == NETWORK ? "rift_network" : tab == CHANNEL ? "rift_channels" : kind() > 0 ? "rift_devices" : "rift_crystal");
                        send("help", m);
                    }));

            var bar = TOOLKIT.createEnergyBar(root, null);
            bar.bar().setEnergy(() -> l("e")).setCapacity(() -> Math.max(1L, l("m")));
            place(bar.container(), root, 5, 16, 14, 216);
            bar.container().setTooltip(this::barTip);
            bar.bar().setTooltip(this::barTip);
            bar.container().setEnabled(() -> false); // a crystal's buffer is tiny; the channel's store lives in Compact Cores

            String[] tabIcons = {"tab_link", "tab_sides", "tab_network", "tab_channel", "tab_extras", "tab_device", "tab_void"};
            String[] tabKeys = {"link", "sides", "network", "channel", "extras", "device", "void"};
            for (int k = 0; k < 7; k++) {
                int tb = k;
                // the slot follows the order of this screen's tabs
                GuiButton btn = toggle(root, 0, 16, () -> tabIcons[tb], () -> tab == tb, () -> {
                    tab = tb;
                    fields.forEach(f -> f.setFocus(false));
                    lastTab = tb;
                    deleteArmed = false;
                    say("good", "msg.page", str("tab." + tabKeys[tb]));
                    send(pageName());
                }, () -> List.of(tr("tab." + tabKeys[tb]), tr(ChatFormatting.GRAY, "tab." + tabKeys[tb] + ".info")));
                btn.setEnabled(() -> tabs().contains(tb));
                btn.constrain(LEFT, dynamic(() -> root.xMin() + 24 + 18 * Math.max(0, tabs().indexOf(tb))));
            }
            // channel chip next to the tabs (it starts after the last tab: a Creative crystal in Source mode has six)
            GuiElement<?> chip = new Chip(root);
            chip.constrain(LEFT, dynamic(() -> root.xMin() + 30 + 18 * tabs().size())).constrain(TOP, relative(root.get(TOP), 16))
                    .constrain(RIGHT, relative(root.get(RIGHT), -5)).constrain(HEIGHT, literal(16));

            buildLink(root);
            buildSides(root);
            buildNetwork(root);
            buildChannel(root);
            buildExtras(root);
            buildDevice(root);
            buildVoid(root);

            GuiRectangle status = new GuiRectangle(root).shadedRect(Palette.SubItem::accentLight, Palette.SubItem::accentDark, Palette.SubItem::fill);
            place(status, root, 24, 208, 283, 24);
            status.setTooltip(() -> List.of(tr("status"), statusLine(), Component.literal(String.join(" · ", summaryParts())).withStyle(ChatFormatting.GRAY),
                    tr(ChatFormatting.DARK_GRAY, "status.info1"), tr(ChatFormatting.DARK_GRAY, "status.info2")));
            place(new StatusText(status), status, 3, 3, 277, 19);
            send(pageName());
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

        /** 16 px toggle like the Conductor's: green with the icon when on; dimmed icon plus a red corner when off. */
        private GuiButton toggle(GuiElement<?> parent, double x, double y, Supplier<String> icon, Supplier<Boolean> state, Runnable press, Supplier<List<Component>> tip) {
            return toggle(parent, x, y, 16, state, press, tip, b -> Constraints.bind(new GuiTexture(b, icon(icon)), b));
        }

        /** The same toggle look around any content (an icon, or a short text for a pick-one choice). */
        private GuiButton toggle(GuiElement<?> parent, double x, double y, double w, Supplier<Boolean> state, Runnable press, Supplier<List<Component>> tip,
                                 java.util.function.Consumer<GuiButton> content) {
            GuiButton button = TOOLKIT.createFlat3DButton(parent, null).onPress(press).setToggleMode(state);
            button.setTooltip(tip);
            place(button, parent, x, y, w, 16);
            inset(new GuiRectangle(button).fill(0xB040C040).setEnabled(state), button);
            content.accept(button);
            inset(new GuiRectangle(button).fill(0x90202020).setEnabled(() -> !state.get()), button);
            new GuiRectangle(button).fill(0xFFD03030).setEnabled(() -> !state.get())
                    .constrain(RIGHT, relative(button.get(RIGHT), -1)).constrain(BOTTOM, relative(button.get(BOTTOM), -1))
                    .constrain(WIDTH, literal(4)).constrain(HEIGHT, literal(4));
            return button;
        }

        private static void inset(GuiRectangle r, GuiButton b) {
            r.constrain(LEFT, relative(b.get(LEFT), 1)).constrain(TOP, relative(b.get(TOP), 1))
                    .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1));
        }

        /** Plain button whose icon shows the mode: click = next, right-click = back. */
        private GuiButton cycle(GuiElement<?> parent, double x, double y, Supplier<String> icon, Runnable next, Runnable back, Supplier<List<Component>> tip) {
            GuiButton b = TOOLKIT.createFlat3DButton(parent, null).setTooltip(tip).onPress(next, GuiButton.LEFT_CLICK).onPress(back, GuiButton.RIGHT_CLICK);
            place(b, parent, x, y, 16, 16);
            Constraints.bind(new GuiTexture(b, icon(icon)), b);
            return b;
        }

        private GuiButton action(GuiElement<?> parent, double x, double y, String icon, Runnable press, Supplier<List<Component>> tip) {
            GuiButton b = TOOLKIT.createFlat3DButton(parent, null).setTooltip(tip).onPress(press, GuiButton.LEFT_CLICK).onPress(press, GuiButton.RIGHT_CLICK);
            place(b, parent, x, y, 16, 16);
            Constraints.bind(new GuiTexture(b, icon(() -> icon)), b);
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
            GuiElement<?> p = new GuiRectangle(root).setEnabled(() -> tab == which && tabs().contains(which));
            Constraints.bind(p, root);
            return p;
        }

        private GuiRectangle box(GuiElement<?> page, double x, double y, double w, double h) {
            GuiRectangle r = new GuiRectangle(page).rectangle(LIST_BG, LIST_EDGE);
            place(r, page, x, y, w, h);
            return r;
        }

        /** Every text field, so switching pages can take focus away (a hidden field must not keep eating keys). */
        private final List<GuiTextField> fields = new ArrayList<>();

        private GuiTextField field(GuiElement<?> page, double x, double y, double w, Supplier<String> get, java.util.function.Consumer<String> set, String hint,
                                   Supplier<List<Component>> tip) {
            var f = TOOLKIT.createTextField(page);
            place(f.container(), page, x, y, w, 13);
            GuiTextField tf = f.field().setMaxLength(32);
            tf.setTextState(TextState.create(get, set));
            // the hint only inside an empty, unfocused field (BC draws a suggestion after any text, like a completion)
            tf.setSuggestion(() -> tf.getValue().isEmpty() && !tf.isFocused() ? tr(hint) : Component.empty());
            tf.setTextColor(0xFFE8E8E8);
            f.container().setTooltip(tip);
            fields.add(tf);
            return tf;
        }

        /** A typed-value box (#88) in this screen's field look; it joins {@link #fields} like the other text fields. */
        private void numberBox(GuiElement<?> page, double x, double y, Supplier<NumberInput> spec, java.util.function.LongSupplier current,
                               java.util.function.LongFunction<String> shown, java.util.function.Consumer<NumberInput.Typed> apply, Supplier<List<Component>> tip) {
            var f = NumberBox.create(TOOLKIT, page, spec, current, shown, apply);
            place(f.container(), page, x, y, 56, 13);
            f.field().setTextColor(0xFFE8E8E8);
            f.container().setTooltip(tip);
            fields.add(f.field());
        }

        private <T> GuiList<T> list(GuiElement<?> page, double x, double y, double w, double h, java.util.function.BiFunction<GuiList<T>, T, ? extends GuiElement<?>> rows, Supplier<Component> empty) {
            GuiRectangle frame = box(page, x, y, w, h);
            GuiList<T> l = new GuiList<T>(frame).setDisplayBuilder(rows).setItemSpacing(0);
            Constraints.bind(l, frame, 1);
            label(frame, 4, 6, w - 8, empty, () -> DIM, 0).setEnabled(() -> l.getList().isEmpty());
            var scroll = TOOLKIT.vanillaScrollBar(page, Axis.Y);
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
            chanRows = list(page, 24, 47, 176, 157, (parent, k) -> new ChanRow(parent, k), () -> tr(loaded ? "channels.none" : "loading"));

            GuiRectangle cur = box(page, 212, 36, 95, 54);
            // a long channel / owner name is trimmed here; the tooltip has it in full
            cur.setTooltip(() -> hasChannel()
                    ? List.of(tr("current"), Component.literal(t("chn")).withColor(i("chc")), tr(ChatFormatting.GRAY, "by", t("team").isEmpty() ? t("cho") : t("team")),
                    tr(ChatFormatting.GRAY, "current.info"))
                    : List.of(tr("current"), tr(ChatFormatting.GRAY, "current.info")));
            label(cur, 4, 3, 87, () -> hasChannel() ? Component.literal(t("chn")).withColor(i("chc")) : tr("no_channel"), () -> hasChannel() ? 0xFFFFFFFF : DIM, 0).trim();
            small(cur, 4, 13, 87, () -> hasChannel() ? tr("by", t("team").isEmpty() ? t("cho") : t("team")) : tr("pick_left"), () -> DIM).trim();
            small(cur, 4, 23, 87, () -> hasChannel() ? tr("role_is", str("role." + ROLE_KEYS[role().ordinal()])) : tr("pick_left2"), () -> DIM);
            small(cur, 4, 33, 87, () -> hasChannel() ? tr("crystals_n", i("online"), i("members")) : Component.empty(), () -> DIM);
            small(cur, 4, 43, 87, () -> hasChannel() ? tr("vis." + i("vis")) : Component.empty(), () -> DIM);

            // mode (crystals): in / out / both, then leave and rename right beside them
            for (int m = 0; m < 3; m++) {
                int md = m;
                toggle(page, 212 + m * 18, 94, () -> MODE_ICON[md], () -> i("mode") == md, () -> setMode(md),
                        () -> List.of(tr("mode." + md), tr(ChatFormatting.GRAY, "mode." + md + ".info"), tr(ChatFormatting.DARK_GRAY, "mode.need")))
                        .setEnabled(() -> kind() == RiftLogic.KIND_CRYSTAL && !isVoid());
            }
            action(page, 268, 94, "ch_leave", this::leave, () -> List.of(tr("leave"), tr(ChatFormatting.GRAY, "leave.info"),
                    hasChannel() ? Component.empty() : tr(ChatFormatting.RED, "needs_channel"))).setDisabled(() -> !hasChannel());
            action(page, 291, 94, "ch_rename", this::goRename, () -> List.of(tr("rename"), tr(ChatFormatting.GRAY, "rename.go"),
                    hasChannel() ? Component.empty() : tr(ChatFormatting.RED, "needs_channel"))).setDisabled(() -> !hasChannel());

            label(page, 212, 115, 95, () -> tr("new_channel"), () -> Palette.BG.text(), 0);
            field(page, 212, 126, 95, () -> nameText, v -> nameText = v, "new_name", () -> List.of(tr("new_name.tip"), tr(ChatFormatting.GRAY, "new_name.info")));
            action(page, 212, 142, "ch_new", () -> create(false), () -> List.of(tr("create"), tr(ChatFormatting.GRAY, "create.info", tu().has("perP") ? tu().get("perP").getAsInt() : 0)));
            action(page, 230, 142, "vis_team", () -> create(true), () -> List.of(tr("create_team"), tr(ChatFormatting.GRAY, "create_team.info", tu().has("perT") ? tu().get("perT").getAsInt() : 0)));
            para(page, 212, 163, 95, 4, () -> tr("link.foot"), () -> DIM);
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
            say("amber", "msg.leaving");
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

        private JsonObject chan(int k) {
            JsonArray l = a("list");
            return k < l.size() ? l.get(k).getAsJsonObject() : null;
        }

        /** Channel rows: room for the name and owner columns together (a 6 px gap taken off), and the owner column. */
        private static final int CHAN_NAMES = 124;
        private JsonArray ownerFor;
        private int ownerW;

        /** The owner column's width for the current list (#103): the longest owner, but the name keeps at least 60 px. */
        private int ownerColumn(Font font) {
            JsonArray l = a("list");
            if (l != ownerFor) {
                List<String> names = new ArrayList<>(), owners = new ArrayList<>();
                for (var e : l) {
                    names.add(e.getAsJsonObject().get("n").getAsString());
                    owners.add(e.getAsJsonObject().get("o").getAsString());
                }
                ownerW = Texts.splitRight(font, CHAN_NAMES, names, owners, 60, 30);
                ownerFor = l;
            }
            return ownerW;
        }

        /** A channel: sigil in its colour, name, owner, visibility, members. Click = join. */
        private final class ChanRow extends GuiElement<ChanRow> implements BackgroundRender {
            private final int k;

            ChanRow(@NotNull GuiParent<?> parent, int k) {
                super(parent);
                this.k = k;
                constrain(HEIGHT, literal(12));
                setTooltip(this::tip);
                setTooltipDelay(5);
            }

            private List<Component> tip() {
                JsonObject c = chan(k);
                if (c == null) return List.of();
                List<Component> l = new ArrayList<>();
                l.add(Component.literal(c.get("n").getAsString()).withColor(c.get("c").getAsInt()));
                l.add(tr(ChatFormatting.GRAY, "by", c.get("o").getAsString()));
                l.add(tr(ChatFormatting.GRAY, "vis." + c.get("v").getAsInt()));
                l.add(tr(ChatFormatting.GRAY, "role_is", str("role." + ROLE_KEYS[c.get("r").getAsInt()])));
                l.add(tr(ChatFormatting.GRAY, "members", c.get("m").getAsInt()));
                boolean cur = c.get("id").getAsString().equals(t("ch"));
                if (cur) l.add(tr(ChatFormatting.YELLOW, "row.current"));
                else l.addAll(ScreenKit.hints(KeyHints.of().click(P + "row.join")));
                return l;
            }

            @Override
            public boolean mouseClicked(double mx, double my, int button) {
                JsonObject c = chan(k);
                if (c == null || !isMouseOver() || button != 0) return false;
                click();
                if (c.get("id").getAsString().equals(t("ch"))) {
                    say("amber", "msg.already", c.get("n").getAsString());
                    return true;
                }
                if (!editable()) return true;
                say("good", "msg.joining", c.get("n").getAsString());
                JsonObject o = new JsonObject();
                o.addProperty("id", c.get("id").getAsString());
                send("join", o);
                return true;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                JsonObject c = chan(k);
                if (c == null) return;
                double x = xMin(), y = yMin();
                boolean cur = c.get("id").getAsString().equals(t("ch"));
                if (cur) r.rect(x, y, xSize(), ySize(), 0x40A850FF);
                if (isMouseOver()) r.rect(x, y, xSize(), ySize(), 0x30FFFFFF);
                r.texRect(FieldCrystalClient.TEX.get("rift/sigil_" + c.get("i").getAsInt()), x + 1, y, 12, 12, 0xFF000000 | c.get("c").getAsInt());
                Font font = r.font();
                // #103: name and owner share 124 px, sized to the longest of each in the list; a name still too long is
                // trimmed with "...", and the row's tooltip has both in full
                int ow = ownerColumn(font);
                drawTrim(r, font, c.get("n").getAsString(), x + 15, y + 2, CHAN_NAMES - ow, cur ? VALUE : LIST_TEXT, 0);
                drawTrim(r, font, c.get("o").getAsString(), x + 15 + CHAN_NAMES - ow + 6, y + 2, ow, DIM, 0);
                r.texRect(FieldCrystalClient.TEX.get("rift/" + VIS_ICON[c.get("v").getAsInt()]), x + 147, y + 1, 10, 10, 0xFFFFFFFF);
                drawFit(r, font, String.valueOf(c.get("m").getAsInt()), x + 158, y + 2, 14, DIM, 2);
            }
        }

        // ============================================================================================ Sides page (#11, #12, #28, #40, #58, #60)

        private void buildSides(GuiElement<?> root) {
            GuiElement<?> page = page(root, SIDES);
            label(page, 24, 36, 120, () -> tr("faces"), () -> Palette.BG.text(), 0)
                    .setTooltip(() -> withHints(List.of(tr("faces"), tr(ChatFormatting.GRAY, "faces.info1"), tr(ChatFormatting.GRAY, "faces.info2")), KeyHints.cycle()));
            // the shared sides picker (#87): the crystal drawn as you see it, one arrow per side (saved ints unchanged:
            // 0 off, 1 push = Out, 2 pull = In)
            sides().element(page, 24, 47, 120, SidesPicker.Layout.DRAWING);

            // rate limit, priority, overflow
            label(page, 150, 36, 157, () -> tr("rate", s.has("lim") && l("lim") > 0 ? NumberFormat.shortNum(l("lim")) : tr("rate.cap").getString(), NumberFormat.shortNum(tierCap())), () -> Palette.BG.text(), 0)
                    .setTooltip(() -> List.of(tr("rate.tip"), tr(ChatFormatting.GRAY, "rate.info1", NumberFormat.shortNum(tierCap())), tr(ChatFormatting.GRAY, "rate.info2")));
            action(page, 150, 48, "minus", () -> rate(-1), () -> withHints(List.of(tr("rate.down"), tr(ChatFormatting.GRAY, "rate.down.info")), rateSpec().hints(-1)));
            action(page, 168, 48, "plus", () -> rate(1), () -> withHints(List.of(tr("rate.up"), tr(ChatFormatting.GRAY, "rate.up.info")), rateSpec().hints(1)));
            action(page, 186, 48, "cmp_flow", this::rateReset, () -> List.of(tr("rate.reset"), tr(ChatFormatting.GRAY, "rate.reset.info")));
            numberBox(page, 206, 49.5, this::rateSpec, () -> l("lim") <= 0 ? tierCap() : l("lim"), NumberFormat::shortNum, this::rateTyped,
                    () -> withHints(List.of(tr("rate.tip"), tr(ChatFormatting.GRAY, "rate.type")), NumberInput.typeHints()));

            // #89: the label says which way wins; it greys out and the tooltip says why when priority has no effect
            label(page, 150, 70, 157, () -> tr("prio", i("prio")), () -> prioUse().used() ? Palette.BG.text() : DIM, 0)
                    .setTooltip(() -> List.of(tr("prio.tip"), prioUseLine(), tr(ChatFormatting.GRAY, "prio.info1"),
                            tr(ChatFormatting.GRAY, "prio.info.tie"), tr(ChatFormatting.GRAY, "prio.info.when"), tr(ChatFormatting.GRAY, "prio.info2")));
            action(page, 150, 82, "minus", () -> prio(-1), () -> withHints(List.of(tr("prio.down")), PRIO.hints(-1)));
            action(page, 168, 82, "plus", () -> prio(1), () -> withHints(List.of(tr("prio.up")), PRIO.hints(1)));
            toggle(page, 186, 82, () -> "overflow", () -> b("over"), () -> flip("over", "overflow"),
                    () -> List.of(tr("overflow"), onOff(b("over")), tr(ChatFormatting.GRAY, "overflow.info1"), tr(ChatFormatting.GRAY, "overflow.info2")));
            numberBox(page, 206, 83.5, () -> PRIO, () -> i("prio"), Long::toString, t -> prioSet(t.value(), t),
                    () -> withHints(List.of(tr("prio.tip"), tr(ChatFormatting.GRAY, "prio.info2")), NumberInput.typeHints()));

            label(page, 150, 104, 157, () -> tr("controls"), () -> Palette.BG.text(), 0);
            cycle(page, 150, 116, () -> redMode().sprite(), () -> cycleRed(1), () -> cycleRed(-1),
                    () -> RedstoneButton.tooltip(redMode(), tr("red.signal", onOff(b("sig")).getString())));
            cycle(page, 168, 116, () -> i("cmp") == 0 ? "cmp_buffer" : "cmp_flow", () -> cycleCmp(), () -> cycleCmp(),
                    () -> List.of(tr("cmp"), tr(ChatFormatting.YELLOW, "cmp." + i("cmp")), tr(ChatFormatting.GRAY, "cmp.now", i("cmpOut")), tr(ChatFormatting.GRAY, "cmp.info")));

            GuiRectangle info = box(page, 150, 138, 157, 66);
            info.setTooltip(() -> List.of(tr("flow"), tr(ChatFormatting.GRAY, "flow.info"), tr(ChatFormatting.GRAY, "flow.info2")));
            label(info, 4, 3, 149, () -> tr("flow.channel", NumberFormat.shortNum(l("sent")), NumberFormat.shortNum(l("got"))), () -> LIST_TEXT, 0);
            label(info, 4, 13, 149, () -> tr("flow.faces", NumberFormat.shortNum(l("sfin")), NumberFormat.shortNum(l("sfout"))), () -> LIST_TEXT, 0);
            label(info, 4, 23, 149, () -> tr("flow.links", i("links"), i("maxLinks")), () -> LIST_TEXT, 0);
            label(info, 4, 33, 149, () -> b("forb") ? tr("flow.forbidden") : tr("flow.allowed"), () -> b("forb") ? th("bad") : DIM, 0);
            label(info, 4, 43, 149, () -> tr("flow.fee", feeLine()), () -> DIM, 0);
            label(info, 4, 53, 149, () -> b("up") ? tr("flow.upgrade") : tr("flow.no_upgrade"), () -> DIM, 0);
            para(page, 24, 174, 120, 3, () -> tr("sides.foot"), () -> DIM);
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
            }).look(SidesPicker.Look.theme(0xFF7A4FB8));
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

        private void cycleCmp() {
            if (!editable()) return;
            int n = kind() == RiftLogic.KIND_METER ? 3 : 2;
            int v = Math.floorMod(i("cmp") + 1, n);
            s.addProperty("cmp", v);
            say("good", "msg.cmp", str((kind() == RiftLogic.KIND_METER ? "mcmp." : "cmp.") + v));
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
            // row x + 15 / 106 / 156 / 188 / 222 (see NetRow), rows start 1 px inside the list
            double[] cx = {40, 131, 181, 213, 247}, cw = {88, 48, 30, 30, 48};
            for (int k = 0; k < cols.length; k++) {
                int c = k;
                label(page, cx[k], 56, cw[k], () -> tr(cols[c]), () -> Palette.BG.text(), c == 2 || c == 3 ? 2 : 0);
            }
            netRows = list(page, 24, 66, 273, 90, (parent, k) -> new NetRow(parent, k), () -> tr(loaded ? (hasChannel() ? "net.none" : "no_channel") : "loading"));
            para(page, 24, 158, 283, 1, () -> tr("net.foot"), () -> DIM);
            GuiElement<?> graph = new Graph(page);
            place(graph, page, 24, 168, 283, 36);
            graph.setTooltip(this::graphTip);
        }

        private Component totals() {
            if (!hasChannel()) return tr("no_channel");
            return tr("totals.line", NumberFormat.shortNum(l("fin")), NumberFormat.shortNum(l("fout")), NumberFormat.shortNum(l("fees")));
        }

        private JsonObject member(int k) {
            JsonArray l = a("net");
            return k < l.size() ? l.get(k).getAsJsonObject() : null;
        }

        private static String where(JsonObject m) {
            String d = m.get("d").getAsString();
            d = d.substring(d.indexOf(':') + 1);
            return d + " " + m.get("x").getAsInt() + " " + m.get("y").getAsInt() + " " + m.get("z").getAsInt();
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
                String st = m.has("st") ? m.get("st").getAsString() : "unloaded";
                if (!m.get("ld").getAsBoolean()) st = "unloaded";
                l.add(Component.translatable("hud.draconicascension.rift.status." + st).withColor(StatusBox.colour(RiftLogic.statusState(st))));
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
                if (isMouseOver()) r.rect(x, y, xSize(), ySize(), 0x30FFFFFF);
                LocateButton.drawEye(r, x + 2, y + 1, lit, isMouseOver(), sameDim(m));
                Font font = r.font();
                int text = m.get("mine").getAsBoolean() ? VALUE : LIST_TEXT;
                // only a 5-digit x and z together overflow the place column; then it is trimmed (the tooltip has it all)
                drawTrim(r, font, whereShort(m), x + 15, y + 2, 88, text, 0);
                drawFit(r, font, whatShort(m), x + 106, y + 2, 48, text, 0);
                drawFit(r, font, m.has("in") ? NumberFormat.shortNum(m.get("in").getAsLong()) : "—", x + 156, y + 2, 30, IN_C, 2);
                drawFit(r, font, m.has("out") ? NumberFormat.shortNum(m.get("out").getAsLong()) : "—", x + 188, y + 2, 30, OUT_C, 2);
                boolean ld = m.get("ld").getAsBoolean(), on = m.get("on").getAsBoolean(), en = m.get("en").getAsBoolean();
                String st = !en ? str("state.off") : !ld ? str("state.unloaded") : on ? str("state.online") : str("state.offline");
                drawFit(r, font, st, x + 222, y + 2, 48, !en ? 0xFFFFC040 : on ? 0xFF55E055 : 0xFFFF6060, 0);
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
                r.borderRect(x, y, w, h, 1, LIST_BG, LIST_EDGE);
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
                drawFit(r, r.font(), !hasChannel() ? str("no_channel") : any ? str("graph.scale", NumberFormat.shortNum(max)) : str("graph.none"), x + 3, y + 2, w - 40, DIM, 0, 1F);
                drawFit(r, r.font(), str("graph.span"), x + 3, y + 2, w - 6, DIM, 2, 1F);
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
            manage(action(page, 174, 34, "ch_rename", this::rename, () -> List.of(tr("rename"), tr(ChatFormatting.GRAY, "rename.info"))), off);
            manage(cycle(page, 192, 34, () -> "ch_colour", () -> colour(1), () -> colour(-1), () -> withHints(List.of(tr("colour"), tr(ChatFormatting.GRAY, "colour.info")), KeyHints.cycle())), off);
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
            manage(action(page, 288, 54, "ch_delete", this::delete, () -> List.of(tr("delete"), tr(ChatFormatting.RED, "delete.info1"), tr(ChatFormatting.GRAY, "delete.info2"))), off);

            label(page, 24, 74, 140, () -> tr("roles"), () -> Palette.BG.text(), 0)
                    .setTooltip(() -> List.of(tr("roles"), tr(ChatFormatting.GRAY, "roles.info1"), tr(ChatFormatting.GRAY, "roles.info2"), tr(ChatFormatting.GRAY, "roles.info3")));
            roleRows = list(page, 24, 84, 130, 120, (parent, k) -> new RoleRow(parent, k), () -> tr(loaded ? (hasChannel() ? "roles.none" : "no_channel") : "loading"));
            label(page, 166, 74, 141, () -> tr("log"), () -> Palette.BG.text(), 0).setTooltip(() -> List.of(tr("log"), tr(ChatFormatting.GRAY, "log.info")));
            logRows = list(page, 166, 84, 131, 120, (parent, k) -> new LogRow(parent, k), () -> tr(loaded ? (hasChannel() ? "log.none" : "no_channel") : "loading"));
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

        private JsonObject roleAt(int k) {
            JsonArray l = a("roles");
            return k < l.size() ? l.get(k).getAsJsonObject() : null;
        }

        /** A listed player and role; click = next role, right-click = back. Manager, Member, Blocked, then Remove (row goes). */
        private final class RoleRow extends GuiElement<RoleRow> implements BackgroundRender {
            private final int k;

            RoleRow(@NotNull GuiParent<?> parent, int k) {
                super(parent);
                this.k = k;
                constrain(HEIGHT, literal(11));
                setTooltip(() -> {
                    JsonObject o = roleAt(k);
                    if (o == null) return List.of();
                    int rr = o.get("r").getAsInt();
                    return withHints(List.of(Component.literal(o.get("n").getAsString()), tr(ChatFormatting.YELLOW, "role." + ROLE_KEYS[rr]), tr(ChatFormatting.GRAY, "role." + ROLE_KEYS[rr] + ".info")),
                            KeyHints.of().click(P + "role.cycle").rightClick(KeyHints.BACK));
                });
            }

            @Override
            public boolean mouseClicked(double mx, double my, int button) {
                JsonObject o = roleAt(k);
                if (o == null || !isMouseOver()) return false;
                click();
                if (!manager()) return true;
                if (o.get("r").getAsInt() == 0) {
                    say("bad", "msg.role_owner");
                    return true;
                }
                int[] cyc = {1, 2, 3, 0}; // 0 = remove from the list
                int cur = o.get("r").getAsInt(), idx = 0;
                for (int j = 0; j < cyc.length; j++) if (cyc[j] == cur) idx = j;
                int nr = cyc[Math.floorMod(idx + (button == 1 ? -1 : 1), cyc.length)];
                o.addProperty("r", nr);
                JsonObject m = new JsonObject();
                m.addProperty("u", o.get("u").getAsString());
                m.addProperty("name", "");
                m.addProperty("r", nr);
                say("good", "msg.role_sending", o.get("n").getAsString(), str(nr == 0 ? "role.remove" : "role." + ROLE_KEYS[nr]));
                send("role", m);
                return true;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                JsonObject o = roleAt(k);
                if (o == null) return;
                double x = xMin(), y = yMin();
                if (isMouseOver()) r.rect(x, y, xSize(), ySize(), 0x30FFFFFF);
                drawTrim(r, r.font(), o.get("n").getAsString(), x + 3, y + 2, 70, LIST_TEXT, 0); // full name in the tooltip
                int rr = RiftLogic.clamp(o.get("r").getAsInt(), 0, ROLE_KEYS.length - 1);
                drawFit(r, r.font(), str(o.get("r").getAsInt() == 0 && k > 0 ? "role.remove" : "role." + ROLE_KEYS[rr]), x + 75, y + 2, 52, rr == 3 ? 0xFFFF6060 : VALUE, 2);
            }
        }

        private String logAt(int k) {
            JsonArray l = a("log");
            int idx = l.size() - 1 - k; // newest first
            return idx >= 0 && idx < l.size() ? l.get(idx).getAsString() : null;
        }

        /** "time|actor|what|args": shown as "actor: what". */
        private String logText(String raw) {
            String[] p = raw.split("\\|");
            if (p.length < 3) return raw;
            Object[] args = new Object[Math.max(0, p.length - 3)];
            System.arraycopy(p, 3, args, 0, args.length);
            return p[1] + ": " + str("logk." + p[2], args);
        }

        private final class LogRow extends GuiElement<LogRow> implements BackgroundRender {
            private final int k;

            LogRow(@NotNull GuiParent<?> parent, int k) {
                super(parent);
                this.k = k;
                // as tall as its wrapped text: a log line is never cut off
                constrain(HEIGHT, dynamic(() -> 10.0 * lines().size()));
                setTooltip(() -> {
                    String raw = logAt(k);
                    if (raw == null) return List.of();
                    String[] p = raw.split("\\|");
                    long when = p.length > 0 ? parse(p[0]) : 0;
                    return List.of(Component.literal(logText(raw)), tr(ChatFormatting.GRAY, "log.when",
                            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(when), java.time.ZoneId.systemDefault()))));
                });
            }

            private static long parse(String s) {
                try {
                    return Long.parseLong(s);
                } catch (NumberFormatException e) {
                    return 0;
                }
            }

            private List<net.minecraft.util.FormattedCharSequence> lines() {
                String raw = logAt(k);
                if (raw == null) return List.of(net.minecraft.util.FormattedCharSequence.EMPTY);
                var l = Minecraft.getInstance().font.split(Component.literal(logText(raw)), Math.max(20, (int) xSize() - 6));
                return l.isEmpty() ? List.of(net.minecraft.util.FormattedCharSequence.EMPTY) : l;
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                String raw = logAt(k);
                if (raw == null) return;
                if (isMouseOver()) r.rect(xMin(), yMin(), xSize(), ySize(), 0x30FFFFFF);
                var l = lines();
                for (int j = 0; j < l.size(); j++) r.drawString(l.get(j), xMin() + 3, yMin() + 1 + j * 10, LIST_TEXT, false);
            }
        }

        // ============================================================================================ Extras page (#20, #35, #36, #55, #56, #61)

        private void buildExtras(GuiElement<?> root) {
            GuiElement<?> page = page(root, EXTRAS);
            label(page, 24, 36, 120, () -> tr("settings"), () -> Palette.BG.text(), 0);
            action(page, 24, 48, "ward_crystal/copy", this::copy, () -> List.of(tr("copy"), tr(ChatFormatting.GRAY, "copy.info1"), tr(ChatFormatting.GRAY, "copy.info2")));
            action(page, 42, 48, "ward_crystal/paste", this::paste, () -> List.of(tr("paste"), tr(ChatFormatting.GRAY, "paste.info1"), tr(ChatFormatting.GRAY, "paste.info2")));
            action(page, 60, 48, "ward_crystal/reset_all", this::reset, () -> List.of(tr("reset"), tr(ChatFormatting.GRAY, "reset.info1"), tr(ChatFormatting.GRAY, "reset.info2")));
            para(page, 80, 48, 70, 2, () -> s.has("clip") ? tr("clip.has", str("tier." + s.getAsJsonObject("clip").get("t").getAsInt())) : tr("clip.empty"), () -> DIM);

            label(page, 24, 70, 126, () -> tr("power"), () -> Palette.BG.text(), 0);
            toggle(page, 24, 82, () -> "surge", () -> i("surge") > 0, this::surge,
                    () -> List.of(tr("surge"), tr(ChatFormatting.GRAY, "surge.info1", tu().has("sMult") ? RiftLogic.pct(tu().get("sMult").getAsDouble()) : "2",
                            NumberFormat.duration(tu().has("sSec") ? tu().get("sSec").getAsInt() : 0)), tr(ChatFormatting.GRAY, "surge.info2", tu().has("sFee") ? RiftLogic.pct(tu().get("sFee").getAsDouble()) : "0",
                            NumberFormat.duration(tu().has("sCd") ? tu().get("sCd").getAsInt() : 0)), surgeNow()));
            toggle(page, 42, 82, () -> "chunk_load", () -> b("load"), this::toggleLoad,
                    () -> List.of(tr("load"), onOff(b("load")), tr(ChatFormatting.GRAY, "load.info1", NumberFormat.shortNum(tu().has("loadCost") ? tu().get("loadCost").getAsLong() : 0)),
                            tr(ChatFormatting.GRAY, "load.info2"), tu().has("loadOk") && !tu().get("loadOk").getAsBoolean() ? tr(ChatFormatting.RED, "cfg_off") : b("lc") ? tr(ChatFormatting.GREEN, "load.now") : Component.empty()));
            toggle(page, 60, 82, () -> "meter_flow", () -> b("beam"), () -> flip("beam", "beam"),
                    () -> List.of(tr("beam"), onOff(b("beam")), tr(ChatFormatting.GRAY, "beam.info1"), tr(ChatFormatting.GRAY, "beam.info2")));
            small(page, 80, 86, 76, this::surgeNow, () -> DIM);

            // Energy Core link (#55)
            GuiRectangle core = box(page, 24, 104, 126, 100);
            core.setTooltip(() -> List.of(tr("core"), tr(ChatFormatting.GRAY, "core.info1"), tr(ChatFormatting.GRAY, "core.info2")));
            label(core, 4, 4, 118, () -> tr("core"), () -> LIST_TEXT, 0);
            label(core, 4, 15, 118, () -> s.has("core") ? tr("core.fill", pctOf(a("core")), NumberFormat.shortNum(a("core").get(0).getAsLong())) : tr("core.none"), () -> s.has("core") ? VALUE : DIM, 0);
            label(core, 4, 31, 120, () -> tr("reserve.line"), () -> LIST_TEXT, 0);
            action(core, 4, 42, "minus", () -> step("res", -1), () -> withHints(List.of(tr("reserve.tip"), tr(ChatFormatting.GRAY, "reserve.info")), PERCENT.hints(-1)));
            action(core, 22, 42, "plus", () -> step("res", 1), () -> withHints(List.of(tr("reserve.tip"), tr(ChatFormatting.GRAY, "reserve.info")), PERCENT.hints(1)));
            small(core, 42, 46, 80, () -> i("res") <= 0 ? tr("reserve.none") : tr("reserve.value", i("res")), () -> VALUE);
            label(core, 4, 64, 120, () -> tr("emergency.line"), () -> LIST_TEXT, 0);
            action(core, 4, 75, "minus", () -> step("emg", -1), () -> withHints(List.of(tr("emergency.tip"), tr(ChatFormatting.GRAY, "emergency.info")), PERCENT.hints(-1)));
            action(core, 22, 75, "plus", () -> step("emg", 1), () -> withHints(List.of(tr("emergency.tip"), tr(ChatFormatting.GRAY, "emergency.info")), PERCENT.hints(1)));
            small(core, 42, 79, 80, () -> i("emg") >= 100 ? tr("emergency.none") : tr("emergency.value", i("emg")), () -> VALUE);

            buildAlerts(page, 160, 36);
            buildSlots(page, 160, 166);
        }

        // -------------------------------------------------------------------------------------- #53 item slots (rift/charging)

        /**
         * Charge / discharge slots (#53): both items with their fill, what they did last second, and a button that opens
         * the slot screen (a container, so items can be moved by hand). Clicking a slot opens it too.
         */
        private void buildSlots(GuiElement<?> page, double x, double y) {
            GuiRectangle box = box(page, x, y, 147, 38);
            box.setTooltip(() -> List.of(tr("slots"), tr(ChatFormatting.GRAY, "slots.info1"), tr(ChatFormatting.GRAY, "slots.info2")));
            label(box, 3, 3, 100, () -> tr("slots"), () -> LIST_TEXT, 0);
            for (int k = 0; k < 2; k++) place(new SlotView(box, k), box, 3 + k * 20, 16, 18, 18);
            // the open button sits top right so the two flow lines get the full width
            action(box, 128, 2, "rift_charge/page", this::openSlots, () -> List.of(tr("slots.open"), tr(ChatFormatting.GRAY, "slots.open.info")));
            small(box, 46, 19, 98, () -> slotLine(0), () -> DIM);
            small(box, 46, 28, 98, () -> slotLine(1), () -> DIM);
        }

        private JsonObject slot(int k) {
            JsonObject sl = s.has("slots") ? s.getAsJsonObject("slots") : new JsonObject();
            return sl.has("items") ? sl.getAsJsonArray("items").get(k).getAsJsonObject() : new JsonObject();
        }

        /** "In 1.2k OP/t" / "Out 640 OP/t" from last second, or what the slot is for when idle. */
        private Component slotLine(int k) {
            JsonObject sl = s.has("slots") ? s.getAsJsonObject("slots") : new JsonObject();
            long v = sl.has(k == 0 ? "out" : "in") ? sl.get(k == 0 ? "out" : "in").getAsLong() : 0;
            if (!slot(k).has("id")) return tr(k == 0 ? "slots.charge.empty" : "slots.discharge.empty");
            return tr(k == 0 ? "slots.charge.flow" : "slots.discharge.flow", NumberFormat.shortNum(v / 20));
        }

        private void openSlots() {
            if (!editable()) return;
            say("good", "msg.slots_open");
            dev.restjack.draconicascension.riftcharge.client.ChargeClient.openRiftSlots(pos);
        }

        /** One slot, drawn by hand (item icon + fill bar); click opens the slot screen. */
        private final class SlotView extends GuiElement<SlotView> implements BackgroundRender {
            private final int k;

            SlotView(GuiElement<?> parent, int k) {
                super(parent);
                this.k = k;
                setTooltip(() -> {
                    JsonObject it = slot(k);
                    List<Component> t = new ArrayList<>();
                    t.add(tr(k == 0 ? "slots.charge" : "slots.discharge"));
                    if (it.has("id")) {
                        t.add(Component.literal(it.get("n").getAsString()).withStyle(ChatFormatting.AQUA));
                        t.add(Component.literal(NumberFormat.shortNum(it.get("e").getAsLong()) + " / " + NumberFormat.shortNum(it.get("m").getAsLong()) + " OP").withStyle(ChatFormatting.GOLD));
                    } else {
                        t.add(tr(ChatFormatting.GRAY, k == 0 ? "slots.charge.empty" : "slots.discharge.empty"));
                    }
                    t.add(tr(ChatFormatting.DARK_GRAY, "slots.open.info"));
                    return t;
                });
            }

            @Override
            public boolean mouseClicked(double mouseX, double mouseY, int button) {
                if (!isMouseOver() || button != 0) return false;
                click();
                openSlots();
                return true;
            }

            @Override
            public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
                render.texRect(com.brandon3055.brandonscore.client.BCGuiTextures.getThemed("slot"), xMin(), yMin(), 18, 18);
                JsonObject it = slot(k);
                if (it.has("id")) {
                    var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(it.get("id").getAsString()));
                    render.renderItem(new net.minecraft.world.item.ItemStack(item), xMin() + 1, yMin() + 1);
                    long e = it.get("e").getAsLong(), m = it.get("m").getAsLong();
                    if (m > 0) {
                        render.rect(xMin() + 2, yMin() + 15, 14, 1, 0xFF333333);
                        render.rect(xMin() + 2, yMin() + 15, Math.max(1, 14 * Math.min(1, e / (double) m)), 1, e >= m ? 0xFF55E055 : VALUE);
                    }
                } else {
                    render.texRect(FieldCrystalClient.TEX.get(k == 0 ? "rift_charge/slot_charge" : "rift_charge/slot_discharge"), xMin() + 1, yMin() + 1, 16, 16, 0x80FFFFFF);
                }
                if (isMouseOver()) render.rect(xMin() + 1, yMin() + 1, 16, 16, 0x40FFFFFF);
            }
        }

        private void buildAlerts(GuiElement<?> page, double x, double y) {
            label(page, x, y, 147, () -> tr("alerts"), () -> Palette.BG.text(), 0)
                    .setTooltip(() -> List.of(tr("alerts"), tr(ChatFormatting.GRAY, "alerts.info1"), tr(ChatFormatting.GRAY, "alerts.info2")));
            String[] icons = {"al_dry", "al_offline", "al_source", "al_join"};
            for (int k = 0; k < 4; k++) {
                int bit = 1 << k, kk = k;
                toggle(page, x + k * 18, y + 12, () -> icons[kk], () -> (i("mutes") & bit) == 0, () -> mute(bit),
                        () -> List.of(tr("alert." + RiftLogic.AL_NAMES[kk]), onOff((i("mutes") & bit) == 0), tr(ChatFormatting.GRAY, "alert." + RiftLogic.AL_NAMES[kk] + ".info"),
                                tr(ChatFormatting.GRAY, "alerts.mine")));
            }
            GuiRectangle info = box(page, x, y + 34, 147, 92); // 8 lines; the #53 slots box sits under it
            info.setTooltip(() -> List.of(tr("about"), tr(ChatFormatting.GRAY, "about.info"), tr(ChatFormatting.GRAY, "about.owner", t("own"))));
            for (int k = 0; k < 8; k++) {
                int line = k;
                // only the owner's name (last line) can be too long: trimmed, full in the tooltip
                label(info, 3, 3 + k * 10.5, 141, () -> aboutLine(line), () -> line == 0 ? LIST_TEXT : DIM, 0).trim();
            }
        }

        private Component aboutLine(int k) {
            JsonObject t = tu();
            int tier = i("tier");
            if (!t.has("range")) return Component.empty();
            int range = t.getAsJsonArray("range").get(Math.min(tier, 4)).getAsInt();
            boolean cross = t.getAsJsonArray("cross").get(Math.min(tier, 4)).getAsBoolean() || b("up");
            return switch (kind() == RiftLogic.KIND_CRYSTAL ? k : k + 10) {
                case 0 -> tr("about.tier", str("tier." + tier));
                case 1 -> tr("about.rate", NumberFormat.shortNum(tierCap()));
                case 2 -> range == RiftLogic.RANGE_ANY ? tr("about.range_any") : range == RiftLogic.RANGE_DIM ? tr("about.range_dim") : tr("about.range", range);
                case 3 -> tr(cross ? "about.cross" : "about.no_cross");
                case 4 -> tr("about.fee", feeLine());
                case 5 -> tr("about.tierfee", t.has("tfee") ? RiftLogic.pct(100 * t.getAsJsonArray("tfee").get(Math.min(tier, 4)).getAsDouble()) : "100");
                case 6 -> tr("about.buffer", NumberFormat.shortNum(l("m")));
                case 7 -> tr("about.owner", t("own"));
                default -> Component.empty();
            };
        }

        private static String pctOf(JsonArray a) {
            long s = a.get(0).getAsLong(), m = a.get(1).getAsLong();
            return m <= 0 ? "0" : RiftLogic.pct(100.0 * s / m);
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

        private void step(String key, int d) {
            if (!editable()) return;
            int v = PERCENT.next(i(key), d, NumberBox.shift(), NumberBox.ctrl());
            s.addProperty(key, v);
            say("good", key.equals("res") ? "msg.reserve" : "msg.emergency", v >= 100 && key.equals("emg") ? str("off_lower") : v + "%");
            JsonObject o = new JsonObject();
            o.addProperty("v", v);
            send(key, o);
        }

        private void mute(int bit) {
            int m = i("mutes") ^ bit;
            s.addProperty("mutes", m);
            JsonObject o = new JsonObject();
            o.addProperty("v", bit);
            send("mute", o);
            say((m & bit) == 0 ? "good" : "amber", "msg.alert", str("alert." + RiftLogic.AL_NAMES[Integer.numberOfTrailingZeros(bit)]), str((m & bit) == 0 ? "on_lower" : "off_lower"));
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
            return cap <= 0 || cap >= RiftLogic.VOID_UNLIMITED ? str("void.unlimited") : NumberFormat.shortNum(cap) + " OP/t";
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
            String[] kinds = {"source", "void"};
            for (int k = 0; k < 2; k++) {
                boolean toVoid = k == 1;
                String kind = kinds[k];
                toggle(page, 86 + k * 62, 36, 60, () -> isVoid() == toVoid, () -> setVoid(toVoid),
                        () -> withHints(List.of(tr("creative." + kind), onOff(isVoid() == toVoid), tr(ChatFormatting.GRAY, "creative." + kind + ".info1"),
                                tr(ChatFormatting.GRAY, "creative." + kind + ".info2")), KeyHints.of().click(P + "creative.pick")),
                        b -> place(new Label(b, () -> tr("creative." + kind), () -> 0xFFFFFFFF, 1, 1F), b, 0, 4, 60, 9));
            }

            // Source mode: what it does
            GuiElement<?> source = new GuiRectangle(page).setEnabled(() -> !isVoid());
            Constraints.bind(source, page);
            for (int k = 1; k <= 3; k++) {
                int line = k;
                label(source, 24, 62 + (k - 1) * 11, 283, () -> tr("creative.source.foot" + line), () -> DIM, 0);
            }

            // Void mode: intake limit, live numbers, resets
            GuiElement<?> v = new GuiRectangle(page).setEnabled(this::isVoid);
            Constraints.bind(v, page);
            label(v, 24, 58, 200, () -> tr("void.cap", capText(l("vcap"))), () -> Palette.BG.text(), 0)
                    .setTooltip(() -> List.of(tr("void.cap.tip"), tr(ChatFormatting.GRAY, "void.cap.info1"), tr(ChatFormatting.GRAY, "void.cap.info2")));
            // the typed value: the shared number box (#88), "2.5M", "10k", "Unlimited"
            numberBox(v, 226, 56, () -> RiftLogic.VOID_INPUT, () -> l("vcap"), this::capShort, this::voidTyped,
                    () -> withHints(List.of(tr("void.type.tip"), tr(ChatFormatting.GRAY, "void.type.info")), NumberInput.typeHints()));
            action(v, 291, 54, "ward_crystal/reset_all", this::reset, () -> List.of(tr("reset"), tr(ChatFormatting.GRAY, "void.reset.info")));
            // presets: a pick-one choice too: the one in use green, the others grey + red corner
            for (int k = 0; k < RiftLogic.VOID_PRESETS.length; k++) {
                long val = RiftLogic.VOID_PRESETS[k];
                int kk = k;
                toggle(v, 24 + k * 35.5, 72, 33, () -> l("vcap") == val, () -> setVoidCap(val),
                        () -> kk == 7 ? List.of(tr("void.preset", capText(val)), onOff(l("vcap") == val), tr(ChatFormatting.GRAY, "void.preset.inf"))
                                : withHints(List.of(tr("void.preset", capText(val)), onOff(l("vcap") == val)), KeyHints.of().click(P + "void.preset.info")),
                        b -> place(new Label(b, () -> Component.literal(VOID_LABEL[kk]), () -> 0xFFFFFFFF, 1, 1F), b, 0, 4, 33, 9));
            }

            GuiRectangle box = box(v, 24, 94, 245, 62);
            box.setTooltip(() -> List.of(tr("void.stats"), tr(ChatFormatting.GRAY, "void.stats.info")));
            label(box, 4, 4, 237, () -> tr("void.now", NumberFormat.shortNum(l("vlast"))), () -> VALUE, 0);
            label(box, 4, 15.5, 237, () -> tr("void.avg", NumberFormat.shortNum(l("vavg"))), () -> LIST_TEXT, 0);
            label(box, 4, 27, 237, () -> tr("void.peak", NumberFormat.shortNum(l("vpeak"))), () -> LIST_TEXT, 0);
            label(box, 4, 38.5, 237, () -> tr("void.total", NumberFormat.shortNum(l("vtotal"))), () -> LIST_TEXT, 0);
            label(box, 4, 50, 237, () -> tr("void.cmp", i("cmpOut")), () -> DIM, 0);
            action(v, 273, 117, "void_rpeak", () -> resetVoid("vpeak"), () -> List.of(tr("void.rpeak"), tr(ChatFormatting.GRAY, "void.rpeak.info")));
            action(v, 273, 140, "void_rtotal", () -> resetVoid("vtotal"), () -> List.of(tr("void.rtotal"), tr(ChatFormatting.GRAY, "void.rtotal.info")));
            for (int k = 1; k <= 4; k++) {
                int line = k;
                label(v, 24, 160 + (k - 1) * 11, 283, () -> tr("void.foot" + line), () -> DIM, 0);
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

        // ============================================================================================ Device page (#32, #33, #37, #38, #40, #58)

        private void buildDevice(GuiElement<?> root) {
            GuiElement<?> page = page(root, DEVICE);
            label(page, 24, 36, 150, () -> tr("kind." + RiftLogic.KIND_NAMES[Math.max(1, kind())]), () -> Palette.BG.text(), 0);
            cycle(page, 24, 48, () -> redMode().sprite(), () -> cycleRed(1), () -> cycleRed(-1), () -> RedstoneButton.tooltip(redMode()));
            cycle(page, 42, 48, () -> i("cmp") == 1 ? "meter_flow" : i("cmp") == 2 ? "meter_count" : "meter_stored", this::cycleCmp, this::cycleCmp,
                    () -> List.of(tr("mcmp"), tr(ChatFormatting.YELLOW, "mcmp." + i("cmp")), tr(ChatFormatting.GRAY, "cmp.now", i("cmpOut")), tr(ChatFormatting.GRAY, "mcmp.info")))
                    .setEnabled(() -> kind() == RiftLogic.KIND_METER);
            action(page, 60, 48, "ward_crystal/reset_all", this::reset, () -> List.of(tr("reset"), tr(ChatFormatting.GRAY, "reset.dev")));

            // alarm
            GuiElement<?> al = new GuiRectangle(page).setEnabled(() -> kind() == RiftLogic.KIND_METER);
            Constraints.bind(al, page);
            // one row each: - + and the value beside them (full width, never shrunk)
            action(al, 24, 68, "minus", () -> stepLow(-1), () -> withHints(List.of(tr("alarm.low.tip"), tr(ChatFormatting.GRAY, "alarm.low.info")), PERCENT.hints(-1)));
            action(al, 42, 68, "plus", () -> stepLow(1), () -> withHints(List.of(tr("alarm.low.tip"), tr(ChatFormatting.GRAY, "alarm.low.info")), PERCENT.hints(1)));
            label(al, 62, 72, 114, () -> i("low") <= 0 ? tr("alarm.low_off") : tr("alarm.low", i("low")), () -> Palette.BG.text(), 0)
                    .setTooltip(() -> List.of(tr("alarm.low.tip"), tr(ChatFormatting.GRAY, "alarm.low.info")));
            // flow below X (0 = off): steps of 1k OP/t (#88)
            action(al, 24, 86, "minus", () -> stepFlow(-1), () -> withHints(List.of(tr("alarm.flow.tip"), tr(ChatFormatting.GRAY, "alarm.flow.step")), FLOW_BELOW.hints(-1)));
            action(al, 42, 86, "plus", () -> stepFlow(1), () -> withHints(List.of(tr("alarm.flow.tip"), tr(ChatFormatting.GRAY, "alarm.flow.step")), FLOW_BELOW.hints(1)));
            label(al, 62, 90, 114, () -> l("fb") <= 0 ? tr("alarm.flow_off") : tr("alarm.flow", NumberFormat.shortNum(l("fb"))), () -> Palette.BG.text(), 0)
                    .setTooltip(() -> List.of(tr("alarm.flow.tip"), tr(ChatFormatting.GRAY, "alarm.flow.info")));
            toggle(al, 24, 104, () -> "alarm_sound", () -> b("snd"), () -> flip("snd", "alarm.sound"), () -> List.of(tr("alarm.sound"), onOff(b("snd")), tr(ChatFormatting.GRAY, "alarm.sound.info")));
            toggle(al, 42, 104, () -> "alarm_redstone", () -> b("rso"), () -> flip("rso", "alarm.rs"), () -> List.of(tr("alarm.rs"), onOff(b("rso")), tr(ChatFormatting.GRAY, "alarm.rs.info")));
            toggle(al, 60, 104, () -> "al_offline", () -> b("off"), () -> flip("off", "alarm.off"), () -> List.of(tr("alarm.off"), onOff(b("off")), tr(ChatFormatting.GRAY, "alarm.off.info")));
            toggle(al, 78, 104, () -> "al_source", () -> b("src"), () -> flip("src", "alarm.src"), () -> List.of(tr("alarm.src"), onOff(b("src")), tr(ChatFormatting.GRAY, "alarm.src.info")));
            label(al, 24, 126, 150, () -> b("al") ? tr("alarm.ringing") : tr("alarm.quiet"), () -> b("al") ? th("bad") : th("good"), 0);

            // live numbers (all devices)
            GuiRectangle info = box(page, 180, 36, 127, 168);
            info.setTooltip(() -> hasChannel() ? List.of(tr("dev.live"), Component.literal(t("chn")).withColor(i("chc")), tr(ChatFormatting.GRAY, "dev.live.info"))
                    : List.of(tr("dev.live"), tr(ChatFormatting.GRAY, "dev.live.info")));
            for (int k = 0; k < 8; k++) {
                int line = k;
                // line 0 is the channel name: trimmed if long, full in the tooltip
                label(info, 3, 3 + k * 11, 121, () -> devLine(line), () -> line == 0 ? LIST_TEXT : VALUE, 0).trim();
            }
            para(page, 24, 140, 150, 3, () -> tr("dev.foot." + RiftLogic.KIND_NAMES[Math.max(1, kind())]), () -> DIM);
            buildAlertsSmall(page);
        }

        private void buildAlertsSmall(GuiElement<?> page) {
            String[] icons = {"al_dry", "al_offline", "al_source", "al_join"};
            label(page, 24, 176, 150, () -> tr("alerts"), () -> Palette.BG.text(), 0)
                    .setTooltip(() -> List.of(tr("alerts"), tr(ChatFormatting.GRAY, "alerts.info1"), tr(ChatFormatting.GRAY, "alerts.info2")));
            for (int k = 0; k < 4; k++) {
                int bit = 1 << k, kk = k;
                toggle(page, 24 + k * 18, 186, () -> icons[kk], () -> (i("mutes") & bit) == 0, () -> mute(bit),
                        () -> List.of(tr("alert." + RiftLogic.AL_NAMES[kk]), onOff((i("mutes") & bit) == 0), tr(ChatFormatting.GRAY, "alert." + RiftLogic.AL_NAMES[kk] + ".info"),
                                tr(ChatFormatting.GRAY, "alerts.mine")));
            }
        }

        private Component devLine(int k) {
            if (!hasChannel()) return k == 0 ? tr("no_channel") : Component.empty();
            return switch (k) {
                case 0 -> Component.literal(t("chn")).withColor(i("chc"));
                case 1 -> tr("dev.in", NumberFormat.shortNum(l("fin")));
                case 2 -> tr("dev.out", NumberFormat.shortNum(l("fout")));
                case 3 -> tr("dev.fees", NumberFormat.shortNum(l("fees")));
                case 4 -> tr("dev.store", NumberFormat.shortNum(l("cs")), NumberFormat.shortNum(l("cc")));
                case 5 -> tr("dev.online", i("online"), i("members"));
                case 6 -> b("al") ? tr("dev.alarm_on") : tr("dev.alarm_off");
                case 7 -> tr("dev.cmp", i("cmpOut"));
                default -> Component.empty();
            };
        }

        private void stepFlow(int d) {
            if (!editable()) return;
            long v = FLOW_BELOW.next(l("fb"), d, NumberBox.shift(), NumberBox.ctrl());
            s.addProperty("fb", v);
            say("good", v <= 0 ? "msg.flow_off" : "msg.flow", NumberFormat.shortNum(v));
            JsonObject o = new JsonObject();
            o.addProperty("v", v);
            send("fb", o);
        }

        private void stepLow(int d) {
            if (!editable()) return;
            int v = PERCENT.next(i("low"), d, NumberBox.shift(), NumberBox.ctrl());
            s.addProperty("low", v);
            say("good", "msg.low", v);
            JsonObject o = new JsonObject();
            o.addProperty("v", v);
            send("low", o);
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
            if (flash != null && System.currentTimeMillis() < flashUntil) return flash;
            String st = t("st");
            // #101: the server sends the state next to the reason; a screen export without it maps the code here
            StatusState state = StatusState.of(s.has(StatusState.JSON) ? t(StatusState.JSON) : null, RiftLogic.statusState(st));
            if (st.equals("no_channel") && tab == LINK) return StatusBox.paint(tr("pick_here"), state);
            return StatusBox.paint(Component.translatable("hud.draconicascension.rift.status." + st), state);
        }

        /**
         * The status box's bottom line, at full size: as many parts as fit, in this order (the channel name is in the chip
         * at the top). The tooltip has every part.
         */
        private Component summaryLine() {
            Font font = Minecraft.getInstance().font;
            String line = "";
            for (String p : summaryParts()) {
                String next = line.isEmpty() ? p : line + " · " + p;
                if (font.width(next) > 277) break;
                line = next;
            }
            return Component.literal(line);
        }

        private List<String> summaryParts() {
            List<String> w = new ArrayList<>();
            if (isVoid()) {
                w.add(str("void.short", capText(l("vcap"))));
                w.add(str("void.now", NumberFormat.shortNum(l("vlast"))));
            } else if (kind() == RiftLogic.KIND_CRYSTAL) {
                w.add(str("mode." + i("mode")));
                w.add(l("lim") > 0 ? NumberFormat.shortNum(l("lim")) + " OP/t" : str("rate.cap") + " " + NumberFormat.shortNum(tierCap()) + " OP/t");
                if (b("load")) w.add(str("w.loaded"));
            } else if (kind() > 0) w.add(str("kind." + RiftLogic.KIND_NAMES[kind()]));
            if (hasChannel()) w.add(str("role." + ROLE_KEYS[role().ordinal()]));
            if (w.isEmpty()) w.add(str("no_channel"));
            return w;
        }

        /** Top: the last click or what the block is doing; bottom: the summary. A status too long for one line wraps onto both. */
        private final class StatusText extends GuiElement<StatusText> implements BackgroundRender {
            StatusText(@NotNull GuiParent<?> parent) {
                super(parent);
            }

            @Override
            public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
                int colour = Palette.SubItem.text();
                var lines = r.font().split(statusLine(), (int) xSize());
                for (int k = 0; k < lines.size() && k < 2; k++) r.drawString(lines.get(k), xMin(), yMin() + k * 10, colour, false);
                if (lines.size() < 2) r.drawString(summaryLine(), xMin(), yMin() + 10, colour, false);
            }
        }

        /** The channel chip next to the tabs: sigil in colour + name + flow. */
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
                // flow at full size on the right; the name gets the rest (trimmed if long, full in the tooltip)
                String flow = "▲" + NumberFormat.shortNum(l("fin")) + " ▼" + NumberFormat.shortNum(l("fout"));
                int fw = r.font().width(flow);
                r.drawString(flow, x + xSize() - fw, y + 4, Palette.BG.text(), false);
                drawTrim(r, r.font(), t("chn"), x + 19, y + 4, xSize() - 19 - fw - 6, 0xFF000000 | i("chc"), 0);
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
            for (String k : new String[]{"net", "hin", "hout", "roles", "log"}) if (!msg.has(k) && s.has(k)) msg.add(k, s.get(k));
            JsonArray oldLog = a("log");
            s = msg;
            // log rows are as tall as their wrapped text: rebuild when the entries change, not only their count
            if (logRows != null && !oldLog.equals(a("log"))) logRows.markDirty();
            loaded = true;
            if (renameField != null && !renameField.isFocused() && !t("chn").equals(renameField.getValue())) renameField.setValue(t("chn"));
            if (!tabs().contains(tab)) tab = tabs().get(0);
            fill(chanRows, a("list").size());
            fill(netRows, a("net").size());
            fill(roleRows, a("roles").size());
            fill(logRows, a("log").size());
            if (msg.has("say")) reply(msg.getAsJsonObject("say"));
        }

        /** The server's answer: msg.<key> with its arguments; good / bad picked from the key. */
        private void reply(JsonObject r) {
            JsonArray a = r.getAsJsonArray("n");
            Object[] args = new Object[a.size()];
            for (int k = 0; k < args.length; k++) {
                String v = a.get(k).getAsString();
                args[k] = v.startsWith("alert.") ? str(v) : v;
            }
            String key = r.get("k").getAsString();
            boolean good = List.of("created", "joined", "left", "copied", "pasted", "reset", "renamed", "role_set", "owner_set",
                    "deleted", "muted", "unmuted", "member_on", "member_off", "surging").contains(key);
            say(good ? "good" : "bad", "msg." + key, args);
        }

        // ============================================================================================ scaled text (same as the Ward screen)

        static void drawFit(GuiRender r, Font font, String text, double x, double y, double w, int colour, int align) {
            drawFit(r, font, Component.literal(text), x, y, w, colour, align, 1F);
        }

        static void drawFit(GuiRender r, Font font, String text, double x, double y, double w, int colour, int align, float base) {
            drawFit(r, font, Component.literal(text), x, y, w, colour, align, base);
        }

        /** Names only (channel, player): full size, cut with "..." when too long; every caller has the full name in a tooltip. */
        static void drawTrim(GuiRender r, Font font, String text, double x, double y, double w, int colour, int align) {
            text = Texts.trim(font, text, w);
            drawFit(r, font, text, x, y, w, colour, align);
        }

        static void drawFit(GuiRender r, Font font, Component text, double x, double y, double w, int colour, int align, float base) {
            int tw = font.width(text);
            if (tw == 0) return;
            float scale = (float) Math.min(base, w / tw);
            double dw = tw * scale;
            double dx = align == 2 ? x + w - dw : align == 1 ? x + (w - dw) / 2 : x;
            double dy = y + (9 - 9 * scale) / 2 * (base < 1 ? 0 : 1);
            var pose = r.pose();
            pose.pushPose();
            pose.translate(dx, dy, 0);
            pose.scale(scale, scale, 1);
            r.drawString(text, 0, 0, colour, false);
            pose.popPose();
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
