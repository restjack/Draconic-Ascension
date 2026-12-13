package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import com.brandon3055.brandonscore.BCConfig;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.UiIcons;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.StatusBox;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Shared layout pieces for the gadget screens, matching the Field Crystal / Fusion Conductor look: Brandon's Core theme
 * background, the side column (#86: the view's buttons, Settings with the theme, Info with {@link #infoTip}), 16 px icon toggles (green = on, dimmed with a red corner = off), a status box
 * whose top line flashes what the last click did for 2 s. State is a JSON copy from GadgetNet; a click changes the local
 * copy at once, the server's reply replaces it.
 */
public abstract class GadgetView implements GuiProvider {
    final BlockPos pos;
    final GuiToolkit tk;
    /** The lang prefix of {@link #tk}, with the dot: "screen.draconicascension.rift_magnet.". */
    final String lang;
    /**
     * #275: the view's bare name ("compact_core", "weave"), as {@link dev.restjack.draconicascension.ui.GuidePages} keys it. The Info window's Guide row
     * looks its page up by this; the lang prefix ({@link #lang}) names no page, so passing it left every gadget view
     * without the row.
     */
    final String name;
    JsonObject s;
    boolean loaded;
    private Component flash;
    private long flashUntil;
    long flashAt;

    GadgetView(BlockPos pos, String name) {
        this.pos = pos;
        this.tk = new GuiToolkit("screen.draconicascension." + name);
        this.lang = "screen.draconicascension." + name + ".";
        this.name = name;
        this.s = placeholder();
    }

    abstract JsonObject placeholder();

    abstract boolean stillThere(BlockEntity be);

    abstract int width();

    abstract int height();

    abstract void build(GuiElement<?> root);

    abstract List<Component> infoTip();

    void onReceive() {}

    void tick() {}

    /** Esc while typing cancels the edit instead of closing the screen. */
    boolean escape() {
        return false;
    }

    /** Adds this view's state (page, sort, search...) to every message sent up, including "get". */
    void decorate(JsonObject msg) {}

    /** A key pressed while no text field has focus (number keys, Tab). True = used. */
    boolean keyPressed(int key) {
        return false;
    }

    /** A text field has focus: keys go to it, not to {@link #keyPressed}. */
    boolean typing() {
        return false;
    }

    /** No window background, heading or theme / info buttons (the pedestal's wheel): the darkened world shows behind. */
    boolean frameless() {
        return false;
    }

    /** Does the game pause behind this screen in single player (the tablet's wheel: no, so you can walk). */
    boolean pauses() {
        return true;
    }

    /** The screen closed (the tablet's wheel gives the movement keys back). */
    void closed() {}

    /** A key came up (the tablet's hold-to-pick wheel). True = used. */
    boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
        return false;
    }

    /** Is the screen still about something that exists: by default the block is there and within 15 blocks (job 07 hook). */
    boolean stillValid(Minecraft mc) {
        return mc.level != null && mc.player != null && stillThere(mc.level.getBlockEntity(pos)) && mc.player.distanceToSqr(pos.getCenter()) <= 15 * 15;
    }

    /** Sends a message up: by default the gadget screen packet with this block's position (job 07 hook: the tablet's own packet). */
    void transmit(JsonObject msg) {
        GadgetClient.send(pos, msg);
    }

    /** Is this state for this screen: by default the same block position (job 07 hook). */
    boolean accepts(JsonObject msg) {
        return msg.has("x") && msg.get("x").getAsInt() == pos.getX() && msg.get("y").getAsInt() == pos.getY() && msg.get("z").getAsInt() == pos.getZ();
    }

    Component title() {
        var level = Minecraft.getInstance().level;
        return level == null ? Component.empty() : level.getBlockState(pos).getBlock().getName();
    }

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        if (frameless()) return new GuiElement<>(gui);
        if (flat()) return FlatWindow.root(gui); // #241: a flat view sits in the flat window (style guide 1b)
        GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
        GuiTexture bg = new GuiTexture(root.getContentElement(), BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
        Constraints.bind(bg, root.getContentElement());
        return root;
    }

    @Override
    public void buildGui(ModularGui gui) {
        gui.initStandardGui(width(), height());
        if (!pauses()) gui.setPauseScreen(false);
        GuiElement<?> root = gui.getRoot();
        if (frameless()) {
            build(root);
            gui.onTick(this::tick);
            send("get");
            return;
        }
        tk.createHeading(root, gui.getGuiTitle(), true);
        // #86 / #100: title only in the header; the view's own buttons, then Settings and Info, in the side column
        SidePanel settings = SidePanel.create("settings"), info = SidePanel.create("info");
        settingsPanel = settings;
        SidePanel.pair(settings, info);
        settings.flat(flat());
        info.flat(flat());
        SideButtons side = SideButtons.of(tk, root, width(), 16).flat(flat());
        sideButtons(side);
        if (settingsIsTab()) side.settings(this::onSettingsTab, () -> {
            if (info.isOpen()) info.toggle();
            settingsTab();
        });
        else side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);
        build(root);
        // last: the windows lie over everything
        if (control != null) control.attach(this::say); // #482: the Control panel, under the other windows
        windows(root);
        if (!settingsIsTab()) settings(settings.attach(tk, root, SETTINGS_W, SidePanel.TITLE + settingsHeight() + 4, this::say));
        // #204 / #232: the window grows to its text (both fonts), never less than the view's own height; it scrolls past the screen's height
        Supplier<List<Component>> body = () -> {
            List<Component> tip = infoTip();
            return tip.isEmpty() ? tip : tip.subList(1, tip.size());
        };
        // #256: Info holds what it does (the text), its numbers (a stats card, where the view has them) and the Guide button
        if (hasInfoStats()) info.stats(this::infoStats);
        info.guide(name).info(tk, root, infoWidth() + 8, infoHeight(), body, Palette.BG::text, this::say);
        gui.onTick(this::tick);
        send("get");
    }

    // ------------------------------------------------------------------ side column (#86)

    /** Settings window width; its body is 8 less. */
    static final int SETTINGS_W = 180, INFO_H = 124;

    /** The Info window's text room at least; the window grows to its text (#204) and scrolls past the screen's height (#232). */
    int infoWidth() {
        return 232;
    }

    int infoHeight() {
        return INFO_H;
    }

    /** #256: the view shows numbers in its Info window ({@link #infoStats}). */
    boolean hasInfoStats() {
        return false;
    }

    /** #256: the Info window's numbers, a stats card under its text (names left, values right). */
    List<dev.restjack.draconicascension.ui.StatRows.Row> infoStats() {
        return List.of();
    }

    /** #194: this view uses the flat look (frames, side column, Settings rows); the Weave screens first. */
    boolean flat() {
        return false;
    }

    /** #482: the view's Control panel ({@link #control(SideButtons, dev.restjack.draconicascension.ui.RedstoneControl, java.util.function.IntSupplier, java.util.function.IntConsumer)}), or null. */
    private dev.restjack.draconicascension.ui.ControlPanel control;

    /**
     * #482: the shared Control tab in {@link #sideButtons}: {@code code} is the saved redstone int, {@code step} sends the
     * view's own step message; the signal is read at the block.
     */
    dev.restjack.draconicascension.ui.ControlPanel control(SideButtons side, dev.restjack.draconicascension.ui.RedstoneControl c,
                                                           java.util.function.IntSupplier code, java.util.function.IntConsumer step) {
        return control(side, c, code, step, () -> true);
    }

    /**
     * #491: as {@link #control(SideButtons, dev.restjack.draconicascension.ui.RedstoneControl, java.util.function.IntSupplier, java.util.function.IntConsumer)},
     * the tab shown only while {@code shown} holds, read from the view's own data (never the client world, which a screen
     * export doesn't have). While it is hidden, {@link #controlIdle} is null.
     */
    dev.restjack.draconicascension.ui.ControlPanel control(SideButtons side, dev.restjack.draconicascension.ui.RedstoneControl c,
                                                           java.util.function.IntSupplier code, java.util.function.IntConsumer step,
                                                           java.util.function.Supplier<Boolean> shown) {
        controlShown = shown;
        return control = side.control(dev.restjack.draconicascension.ui.ControlPanel.create(c, code, step,
                () -> dev.restjack.draconicascension.ui.ControlPanel.signalAt(pos)), shown);
    }

    /** #491: whether the Control tab shows (see the five-argument {@code control}). */
    private java.util.function.Supplier<Boolean> controlShown = () -> true;

    /**
     * #487: the Control's "Off" / "Waiting for redstone" line while it stops the block, from the same mode and signal as
     * the tab and the panel; null while it may run (or the view has no Control). Status lines ask this first.
     */
    @org.jetbrains.annotations.Nullable net.minecraft.network.chat.MutableComponent controlIdle() {
        return control == null || !controlShown.get() ? null : control.idleLine();
    }

    /** The view's side buttons above Settings and Info, in the house order: Sides, Redstone, Locate, block actions. */
    void sideButtons(SideButtons side) {}

    /** Windows of the view's own (a {@link dev.restjack.draconicascension.ui.SidesPopup}), attached before Settings and Info. */
    void windows(GuiElement<?> root) {}

    /**
     * #167: the view has a Settings tab (Pedestal, Tablet), which then holds the light / dark row too: the side Settings
     * button opens that tab (lit while it shows, a second click goes back) and there is no Settings window.
     */
    boolean settingsIsTab() {
        return false;
    }

    /** With {@link #settingsIsTab}: is the Settings tab showing. */
    boolean onSettingsTab() {
        return false;
    }

    /** With {@link #settingsIsTab}: the side Settings button was clicked (open the tab, or go back from it). */
    void settingsTab() {}

    /** The Settings window of the last build (null before). */
    private @org.jetbrains.annotations.Nullable SidePanel settingsPanel;

    /** Opens the Settings window (a view's control there was asked for from the main screen). */
    void openSettings() {
        if (settingsPanel != null && !settingsPanel.isOpen()) settingsPanel.toggle();
    }

    /** Height of {@link #settings}'s rows: by default "Look" and the theme row. */
    int settingsHeight() {
        return 12 + SidePanel.ROW;
    }

    /** The Settings window: "Look" and the light / dark row; a view adds its rows under them (y = 30 on) and grows {@link #settingsHeight}. */
    void settings(GuiElement<?> body) {
        if (flat()) {
            SidePanel.flatHeading(body, 0, 0, SETTINGS_W - 10, Component.translatable("ui.draconicascension.side.look"));
            SidePanel.flatThemeRow(body, 0, 13, this::say);
            return;
        }
        SidePanel.heading(body, 0, 0, SETTINGS_W - 10, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.themeRow(tk, body, 0, 12, this::say);
    }

    // ------------------------------------------------------------------ building blocks

    static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    GuiText label(GuiElement<?> parent, Supplier<Component> text, Align align) {
        return new GuiText(parent, text).setTextColour(Palette.BG::text).setShadow(false).setAlignment(align).setTrim(true);
    }

    /** 16 px toggle: green with the icon when on; dimmed icon plus a red corner when off. */
    GuiButton toggle(GuiElement<?> parent, Supplier<String> icon, Runnable press, Supplier<Boolean> state, Supplier<List<Component>> tip) {
        if (flat()) return FlatButton.icon(parent, icon(icon)).onPress(press).setToggleMode(state).setTooltip(tip); // #210: blue when on
        GuiButton button = tk.createFlat3DButton(parent, null).onPress(press).setToggleMode(state).setTooltip(tip);
        UiIcons.Client.toggleLook(button, state, () -> Constraints.bind(new GuiTexture(button, icon(icon)), button));
        return button;
    }

    /** The usual toggle tooltip: name, On/Off, what it does (keys toggle.KEY and toggle.KEY.info). */
    Supplier<List<Component>> toggleTip(String key, Supplier<Boolean> state) {
        return () -> List.of(tk.translate("toggle." + key), onOff(state.get()), tk.translate("toggle." + key + ".info").withStyle(ChatFormatting.GRAY));
    }

    /** Key hint lines (#104) for the end of a tooltip: grey, one per line, in the style guide's order. */
    static List<Component> hints(KeyHints h) {
        return ScreenKit.hints(h);
    }

    /** {@code tip} followed by its key hint lines. */
    static List<Component> withHints(List<Component> tip, KeyHints h) {
        List<Component> out = new ArrayList<>(tip);
        out.addAll(hints(h));
        return out;
    }

    private static void inset(GuiRectangle r, GuiButton b) {
        r.constrain(LEFT, relative(b.get(LEFT), 1)).constrain(TOP, relative(b.get(TOP), 1))
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1));
    }

    /** Plain button whose icon shows the mode: click = next, right-click = back. */
    GuiButton cycleButton(GuiElement<?> parent, Supplier<String> icon, Runnable next, Runnable back, Supplier<List<Component>> tip) {
        if (flat()) return FlatButton.icon(parent, icon(icon)).setTooltip(tip).onPress(next, GuiButton.LEFT_CLICK).onPress(back, GuiButton.RIGHT_CLICK);
        GuiButton b = tk.createFlat3DButton(parent, null).setTooltip(tip).onPress(next, GuiButton.LEFT_CLICK).onPress(back, GuiButton.RIGHT_CLICK);
        Constraints.bind(new GuiTexture(b, icon(icon)), b);
        return b;
    }

    /** Plain icon button that does one thing. */
    GuiButton iconButton(GuiElement<?> parent, String icon, Runnable press, Supplier<List<Component>> tip) {
        if (flat()) return FlatButton.icon(parent, icon(() -> icon)).setTooltip(tip).onPress(press);
        GuiButton b = tk.createFlat3DButton(parent, null).setTooltip(tip).onPress(press);
        Constraints.bind(new GuiTexture(b, icon(() -> icon)), b);
        return b;
    }

    /** One of our 16 px sprites: "gadget/x" by default, or a full path under textures/gui/ ("field_crystal/red_0"). */
    static Supplier<Material> icon(Supplier<String> name) {
        return () -> {
            String n = name.get();
            return FieldCrystalClient.TEX.get(n.contains("/") ? n : "gadget/" + n);
        };
    }

    /** The Conductor's status box: two lines, the top one shows the last click's message for 2 s. Hover shows both lines in full. */
    GuiElement<?> statusBox(GuiElement<?> root, int x, int y, int w, Supplier<Component> summary, Supplier<Component> second) {
        if (flat()) return softStatusBox(root, x, y, w, summary, second); // #210: the flat look's soft box
        GuiRectangle status = new GuiRectangle(root).shadedRect(Palette.SubItem::accentLight, Palette.SubItem::accentDark, Palette.SubItem::fill);
        status.setTooltip(() -> List.of(Component.translatable("screen.draconicascension.gadget.status"), clickMessages() ? flashOr(summary.get()) : summary.get(), second.get(),
                Component.translatable("screen.draconicascension.gadget.status.info").withStyle(ChatFormatting.GRAY)));
        place(status, root, x, y, w, 24);
        place(new GuiText(status, () -> clickMessages() ? flashOr(summary.get()) : loaded ? summary.get()
                : Component.translatable("screen.draconicascension.gadget.loading")).setTextColour(Palette.SubItem::text).setShadow(false)
                .setAlignment(Align.LEFT).setTrim(true), status, 3, 3, w - 6, 9);
        place(new GuiText(status, second).setTextColour(Palette.SubItem::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                status, 3, 13, w - 6, 9);
        return status;
    }

    /**
     * The status box as a soft panel (Weave screens): tinted by the state line's colour, rounded, a thin bar in that
     * colour on the left and no hard border. The state line starts with its icon (tick, hourglass, cross).
     */
    GuiElement<?> softStatusBox(GuiElement<?> root, int x, int y, int w, Supplier<Component> summary, Supplier<Component> second) {
        Supplier<Component> top = () -> clickMessages() ? flashOr(summary.get()) : loaded ? summary.get()
                : Component.translatable("screen.draconicascension.gadget.loading");
        java.util.function.IntSupplier tint = () -> {
            var c = top.get().getStyle().getColor();
            return c == null ? -1 : c.getValue();
        };
        SoftPanel status = new SoftPanel(root, tint);
        status.setTooltip(() -> List.of(Component.translatable("screen.draconicascension.gadget.status"), top.get(), second.get(),
                Component.translatable("screen.draconicascension.gadget.status.info").withStyle(ChatFormatting.GRAY)));
        place(status, root, x, y, w, 24);
        // #283: state colours lifted until they read on the tinted fill
        place(new GuiText(status, () -> StatusBox.softText(top.get(), tint.getAsInt())).setTextColour(Palette.SubItem::text).setShadow(false)
                .setAlignment(Align.LEFT).setTrim(true), status, StatusBox.SOFT_TEXT_X, 3, StatusBox.softTextW(w), 9);
        place(new GuiText(status, () -> StatusBox.softText(second.get(), tint.getAsInt())).setTextColour(Palette.SubItem::text).setShadow(false)
                .setAlignment(Align.LEFT).setTrim(true),
                status, StatusBox.SOFT_TEXT_X, 13, StatusBox.softTextW(w), 9);
        return status;
    }

    private static final class SoftPanel extends GuiElement<SoftPanel> implements com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender {
        private final java.util.function.IntSupplier tint;

        SoftPanel(GuiElement<?> parent, java.util.function.IntSupplier tint) {
            super(parent);
            this.tint = tint;
        }

        @Override
        public void renderBackground(com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender r, double mouseX, double mouseY, float partialTicks) {
            StatusBox.soft(r, xMin(), yMin(), xSize(), ySize(), tint.getAsInt());
        }
    }

    // ------------------------------------------------------------------ text

    /**
     * #187: the status box's top line shows the last click's message for 2 s. A view whose top line must always be
     * its state (the Weave screens) says false.
     */
    boolean clickMessages() {
        return true;
    }

    /** Green / red that stays readable on both themes' status box. Shared by every screen (#176). */
    public static ChatFormatting good(boolean on) {
        return on ? (BCConfig.darkMode ? ChatFormatting.GREEN : ChatFormatting.DARK_GREEN)
                : (BCConfig.darkMode ? ChatFormatting.RED : ChatFormatting.DARK_RED);
    }

    /** Header / empty-row grey for the hand-drawn lists: light enough on the dark theme, dark enough on the light grey one. */
    public static int dim() {
        return ListColours.dim(); // #177: one place for the list colours
    }

    /** Aqua / dark blue for a value in text, readable on both themes (#176: shared by every screen). */
    public static ChatFormatting value() {
        return BCConfig.darkMode ? ChatFormatting.AQUA : ChatFormatting.DARK_BLUE;
    }

    static MutableComponent onOff(boolean on) {
        return Component.translatable(on ? "screen.draconicascension.gadget.on" : "screen.draconicascension.gadget.off").withStyle(good(on));
    }

    void say(String key, Object... args) {
        say(tk.translate("msg." + key, args));
    }

    void say(Component message) {
        flash = message;
        flashAt = ScreenClock.millis();
        flashUntil = flashAt + StatusBox.FLASH_MS; // #160: the shared timer
    }

    Component flashOr(Component normal) {
        if (flash != null && ScreenClock.millis() < flashUntil) return flash;
        return loaded ? normal : Component.translatable("screen.draconicascension.gadget.loading");
    }

    /** True once the first data has arrived; before that a click only says the screen is still loading. */
    boolean ready() {
        if (!loaded) say(ScreenKit.loading());
        return loaded;
    }

    static boolean shift() {
        return Minecraft.getInstance().hasShiftDown();
    }

    int i(String k) {
        return s.has(k) ? s.get(k).getAsInt() : 0;
    }

    long l(String k) {
        return s.has(k) ? s.get(k).getAsLong() : 0;
    }

    boolean b(String k) {
        return s.has(k) && s.get(k).getAsBoolean();
    }

    String str(String k) {
        return s.has(k) ? s.get(k).getAsString() : "";
    }

    // ------------------------------------------------------------------ network

    void send(String action) {
        send(action, new JsonObject());
    }

    void send(String action, JsonObject msg) {
        decorate(msg);
        msg.addProperty("a", action);
        transmit(msg);
    }

    void receive(JsonObject msg) {
        if (!accepts(msg)) return;
        s = msg;
        loaded = true;
        onReceive();
    }
}
