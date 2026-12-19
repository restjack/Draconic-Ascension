package dev.restjack.draconicascension.shield.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.gadget.client.GadgetView;
import dev.restjack.draconicascension.shield.ShieldConfig;
import dev.restjack.draconicascension.shield.ShieldEnergy;
import dev.restjack.draconicascension.shield.ShieldGauntletItem;
import dev.restjack.draconicascension.shield.ShieldGauntlets;
import dev.restjack.draconicascension.shield.ShieldMath;
import dev.restjack.draconicascension.shield.ShieldNet;
import dev.restjack.draconicascension.shield.ShieldOptions;
import dev.restjack.draconicascension.shield.ShieldRules;
import dev.restjack.draconicascension.shield.ShieldService;
import dev.restjack.draconicascension.ui.DaScreen;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatWindow;
import dev.restjack.draconicascension.ui.NumberBox;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.NumberInput;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.UiFont;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.HEIGHT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.LEFT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.TOP;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.WIDTH;

/**
 * #506: the Shield Gauntlet's settings screen, in the flat look of the Laser Drill's settings (style guide 1b): flat
 * switches with their names, pills for pick-one choices, "-" / "+" with a type box for the size, a soft status box
 * that says what the shield does and what each click changed. Opened with the Shield settings key (Alt+G) for the worn
 * gauntlet, or a right-click with the gauntlet in the main hand (that one is edited). 264 x 202, game not paused.
 * <ul>
 *   <li><b>Shield</b>: Shield on, Reflect (Draconic and Chaotic, if the server allows it), Pulse on hit, Edge damage,
 *       My shots pass (#509: your own shots, and friends', go out through the shield, if the server allows it), Size (1
 *       up to the tier's radius; smaller drains less), Who passes (team and pets, pets, team, nobody).</li>
 *   <li><b>Look</b>: Your dome (Normal, Faint, Hidden: how you see your own dome) and Ground ring (off: no bright ring
 *       on the ground, and the dome fades out toward the ground, so it leaves no circle on the floor).</li>
 * </ul>
 * Every change goes to the server at once ({@link ShieldNet.Settings}); the server checks it and keeps it on the item
 * ({@link ShieldOptions}, {@code shield_reflect}, {@code shield_friends}). The screen shows its own copy, and takes the
 * item's values again a second after the last click (so a value the server changed shows).
 */
public final class ShieldScreen extends DaScreen {
    private final View view;

    private ShieldScreen(View view) {
        super(view);
        this.view = view;
        getModularGui().setGuiTitle(Component.translatable(View.P + "title"));
    }

    /** Opens the screen for the worn gauntlet ({@link ShieldService#TARGET_WORN}) or the one in the main hand. */
    public static void open(int target) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null || !mc.getConnection().hasChannel(ShieldNet.Settings.TYPE)) return;
        View v = new View(target, null);
        if (v.stack().isEmpty()) return;
        mc.setScreen(new ShieldScreen(v));
    }

    /** Screen export ({@link ShieldShots}): the screen for {@code stack}, nothing sent. */
    static ShieldScreen forExport(ItemStack stack) {
        return new ShieldScreen(new View(ShieldService.TARGET_WORN, stack));
    }

    @Override
    public void tick() {
        super.tick();
        if (view.stack().isEmpty()) {
            onClose();
            return;
        }
        view.tick();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (ShieldClient.OPTIONS.matches(event) && !view.typing()) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    static final class View implements GuiProvider {
        static final String P = "screen.draconicascension.shield.";
        private static final GuiToolkit TK = new GuiToolkit("screen.draconicascension.shield");
        static final int W = 264, H = 202, ROW = 18, COL_B = 132, PILL_X = 92;
        /** The item's values are taken again this many ticks after the last click. */
        private static final int RELOAD_TICKS = 20;

        private final int target;
        /** Export only: the gauntlet shown (no player there); null in play. */
        private final ItemStack fixed;
        private ShieldOptions o = ShieldOptions.DEFAULT;
        private boolean reflect;
        private int friends;
        private int sinceEdit = RELOAD_TICKS;
        private Component flash;
        private long flashUntil;
        private TypeBox box;

        View(int target, ItemStack fixed) {
            this.target = target;
            this.fixed = fixed;
            load();
        }

        /** Just a holder for the type box, so the screen can ask whether the player is typing. */
        private record TypeBox(com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField field) {}

        boolean typing() {
            return box != null && box.field().isFocused();
        }

        /** The gauntlet edited: the export's, the main hand's, or the worn one that works. */
        ItemStack stack() {
            if (fixed != null) return fixed;
            var p = Minecraft.getInstance().player;
            if (p == null) return ItemStack.EMPTY;
            ItemStack s = target == ShieldService.TARGET_MAIN_HAND ? p.getMainHandItem() : ShieldService.working(p);
            return s.getItem() instanceof ShieldGauntletItem ? s : ItemStack.EMPTY;
        }

        private int tier() {
            return stack().getItem() instanceof ShieldGauntletItem g ? g.tier : 0;
        }

        private int full() {
            return ShieldMath.radius(ShieldConfig.tuning(), tier());
        }

        private int size() {
            return ShieldMath.radius(ShieldConfig.tuning(), tier(), o.radius());
        }

        /** Takes the item's values. */
        private void load() {
            ItemStack s = stack();
            if (s.isEmpty()) return;
            o = ShieldOptions.of(s);
            reflect = Boolean.TRUE.equals(s.get(ShieldGauntlets.REFLECT.get()));
            friends = ShieldService.friends(s, ShieldConfig.combat());
        }

        void tick() {
            if (++sinceEdit == RELOAD_TICKS) load();
        }

        // ------------------------------------------------------------------ build

        @Override
        public GuiElement<?> createRootElement(ModularGui gui) {
            return FlatWindow.root(gui);
        }

        @Override
        public void buildGui(ModularGui gui) {
            gui.initStandardGui(W, H);
            gui.setPauseScreen(false);
            GuiElement<?> root = gui.getRoot();
            TK.createHeading(root, gui.getGuiTitle(), true);
            int x = 6, y = 16;
            SidePanel.flatHeading(root, x, y, W - 12, tr("group.shield"));
            y += 13;
            SidePanel.flatToggleRow(root, x, y, o::on, this::toggleOn, tr("toggle.on"), () -> tip("on", o.on(), tr("toggle.on.info")));
            // #602: greyed where the server or the tier can't reflect (Drake and Wyvern by default), like the Enchanter's Library
            SidePanel.flatToggleRow(root, x + COL_B, y, this::reflectShown, this::toggleReflect, tr("toggle.reflect"), this::reflectTip)
                    .setDisabled(() -> !reflectAllowed());
            y += ROW;
            SidePanel.flatToggleRow(root, x, y, this::pulseShown, this::togglePulse, tr("toggle.pulse"), this::pulseTip);
            SidePanel.flatToggleRow(root, x + COL_B, y, this::edgeShown, this::toggleEdge, tr("toggle.edge"), this::edgeTip);
            y += ROW;
            SidePanel.flatToggleRow(root, x, y, this::myShotsShown, this::toggleMyShots, tr("toggle.my_shots"), this::myShotsTip);
            y += ROW;
            sizeRow(root, x, y);
            y += ROW;
            label(root, x, y + 4, tr("friends"), this::friendsTip);
            List<Supplier<Component>> who = new ArrayList<>();
            for (String k : FRIENDS) who.add(() -> tr("friends." + k));
            place(new SegmentStrip(root, who, () -> friendsIndex(friends), this::setFriends, k -> friendsTip()), root, x + PILL_X, y + 2, W - 12 - PILL_X, 13);
            y += ROW + 2;
            SidePanel.flatHeading(root, x, y, W - 12, tr("group.look"));
            y += 13;
            label(root, x, y + 4, tr("look"), this::lookTip);
            List<Supplier<Component>> looks = new ArrayList<>();
            for (ShieldMath.DomeLook l : ShieldMath.DomeLook.values()) looks.add(() -> lookWord(l));
            place(new SegmentStrip(root, looks, () -> o.domeLook().ordinal(), this::setLook, k -> lookTip()), root, x + PILL_X, y + 2, 120, 13);
            y += ROW;
            SidePanel.flatToggleRow(root, x, y, o::ground, this::toggleGround, tr("toggle.ground"), () -> tip("ground", o.ground(), tr("toggle.ground.info")));
            place(SoftStatus.create(root, this::statusLine, this::secondLine)
                    .setTooltip(() -> List.of(tr("box"), statusLine().copy(), secondLine().copy(), tr("box.info").withStyle(ChatFormatting.GRAY))),
                    root, x, H - 30, W - 12, 24);
        }

        /** Size: "-", a type box with the radius, "+", and the tier's limit. */
        private void sizeRow(GuiElement<?> root, int x, int y) {
            label(root, x, y + 4, tr("size"), () -> sizeTip(false));
            place(FlatButton.create(root, () -> UiFont.pixel("-")).setTooltip(() -> sizeTip(false)).onPress(() -> step(-1)), root, x + PILL_X, y + 3, 13, 12);
            var tf = NumberBox.create(TK, root, this::spec, this::size, Long::toString, this::typed);
            FlatButton.flatten(tf);
            place(tf.container(), root, x + PILL_X + 15, y + 3, 26, 12);
            tf.container().setTooltip(() -> sizeTip(true));
            box = new TypeBox(tf.field());
            place(FlatButton.create(root, () -> UiFont.pixel("+")).setTooltip(() -> sizeTip(false)).onPress(() -> step(1)), root, x + PILL_X + 43, y + 3, 13, 12);
            place(new GuiText(root, () -> tr("size.of", full())).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                    .setTooltip(() -> sizeTip(false)), root, x + PILL_X + 60, y + 5, W - 12 - PILL_X - 60, 9);
        }

        // ------------------------------------------------------------------ changes

        private void send() {
            sinceEdit = 0;
            if (fixed != null) return;
            ClientPacketDistributor.sendToServer(new ShieldNet.Settings(target, o, reflect, friends));
        }

        private void toggleOn() {
            o = o.withOn(!o.on());
            send();
            say(o.on() ? "on.on" : "on.off");
        }

        private boolean reflectAllowed() {
            return ShieldMath.canReflect(ShieldConfig.combat(), tier());
        }

        private boolean reflectShown() {
            return reflect && reflectAllowed();
        }

        private void toggleReflect() {
            if (!ShieldConfig.combat().reflect()) {
                say("server_off");
                return;
            }
            if (!reflectAllowed()) {
                say("reflect.tier");
                return;
            }
            reflect = !reflect;
            send();
            say(reflect ? "reflect.on" : "reflect.off");
        }

        private boolean pulseShown() {
            return o.pulseOnHit() && ShieldConfig.combat().pulseOnHit();
        }

        private void togglePulse() {
            if (!ShieldConfig.combat().pulseOnHit()) {
                say("server_off");
                return;
            }
            o = o.withPulseOnHit(!o.pulseOnHit());
            send();
            say(o.pulseOnHit() ? "pulse.on" : "pulse.off");
        }

        private boolean edgeShown() {
            return o.edgeDamage() && ShieldConfig.edge().on();
        }

        private void toggleEdge() {
            if (!ShieldConfig.edge().on()) {
                say("server_off");
                return;
            }
            o = o.withEdgeDamage(!o.edgeDamage());
            send();
            say(o.edgeDamage() ? "edge.on" : "edge.off");
        }

        /**
         * #509: the server may switch the setting off (then your shots stop at the edge), or not stop outgoing shots at
         * all (then every shot goes out, and the switch shows on).
         */
        private boolean myShotsShown() {
            ShieldMath.Deflect d = ShieldConfig.deflect();
            return !d.outgoing() || d.myShots() && o.myShots();
        }

        private void toggleMyShots() {
            ShieldMath.Deflect d = ShieldConfig.deflect();
            if (!d.outgoing()) {
                say("my_shots.all_pass");
                return;
            }
            if (!d.myShots()) {
                say("server_off");
                return;
            }
            o = o.withMyShots(!o.myShots());
            send();
            say(o.myShots() ? "my_shots.on" : "my_shots.off");
        }

        private List<Component> myShotsTip() {
            ShieldMath.Deflect d = ShieldConfig.deflect();
            Component info = tr("toggle.my_shots.info");
            if (!d.outgoing()) return tip("my_shots", true, info, tr("msg.my_shots.all_pass"));
            return d.myShots() ? tip("my_shots", o.myShots(), info) : tip("my_shots", false, info, tr("msg.server_off"));
        }

        private void toggleGround() {
            o = o.withGround(!o.ground());
            send();
            say(o.ground() ? "ground.on" : "ground.off");
        }

        private NumberInput spec() {
            return NumberInput.items(1, full());
        }

        private void step(int dir) {
            int before = size(), after = (int) spec().next(before, dir, NumberBox.shift(), NumberBox.ctrl());
            setSize(before, after);
        }

        private void typed(NumberInput.Typed t) {
            Component m = NumberBox.message(t, Long::toString);
            if (!t.ok()) {
                say(m);
                return;
            }
            setSize(size(), (int) t.value());
            if (m != null) say(m);
        }

        private void setSize(int before, int after) {
            if (after == before) {
                say(after >= full() ? tr("msg.size_max", full()) : tr("msg.size_min"));
                return;
            }
            o = o.withRadius(after >= full() ? 0 : after);
            send();
            say(tr("msg.size", after, NumberFormat.full(drain(ShieldMath.Mode.STANDBY))));
        }

        private static final String[] FRIENDS = {"both", "pets", "team", "none"};
        private static final int[] FRIEND_BITS = {ShieldRules.Friends.BOTH, ShieldRules.Friends.PETS, ShieldRules.Friends.TEAM, ShieldRules.Friends.NONE};

        private static int friendsIndex(int bits) {
            for (int i = 0; i < FRIEND_BITS.length; i++) if (FRIEND_BITS[i] == (bits & ShieldRules.Friends.BOTH)) return i;
            return 3;
        }

        private void setFriends(int k) {
            if (FRIEND_BITS[k] == friends) return;
            friends = FRIEND_BITS[k];
            send();
            say(tr("msg.friends", tr("friends." + FRIENDS[k])));
        }

        private void setLook(int k) {
            if (k == o.look()) return;
            o = o.withLook(k);
            send();
            say(tr("msg.look", lookWord(ShieldMath.DomeLook.of(k))));
        }

        // ------------------------------------------------------------------ words

        static MutableComponent tr(String key, Object... args) {
            return Component.translatable(P + key, args);
        }

        /** The look words, by {@link ShieldMath.DomeLook} ordinal. */
        private static final String[] LOOKS = {"look.normal", "look.faint", "look.hidden"};

        private static Component lookWord(ShieldMath.DomeLook l) {
            return tr(LOOKS[l.ordinal()]);
        }

        private static MutableComponent onOff(boolean on) {
            return Component.translatable(on ? "screen.draconicascension.gadget.on" : "screen.draconicascension.gadget.off").withStyle(GadgetView.good(on));
        }

        /** A switch's tooltip: name, On / Off, what it does, and why it can't be used here (if so). */
        private List<Component> tip(String key, boolean on, Component info, Component... why) {
            List<Component> out = new ArrayList<>(List.of(tr("toggle." + key), onOff(on), info.copy().withStyle(ChatFormatting.GRAY)));
            for (Component w : why) out.add(w.copy().withStyle(GadgetView.good(false)));
            return out;
        }

        private List<Component> reflectTip() {
            Component info = tr("toggle.reflect.info", NumberFormat.full(ShieldConfig.combat().reflectCost()[Math.min(tier(), ShieldMath.TIERS - 1)]));
            if (!ShieldConfig.combat().reflect()) return tip("reflect", false, info, tr("msg.server_off"));
            if (!reflectAllowed()) return tip("reflect", false, info, cannotReflect());
            return tip("reflect", reflect, info);
        }

        /**
         * #602: why Reflect is grey on this tier: "The Drake Shield Gauntlet can't reflect. Draconic and up can.", the
         * lowest tier read from the config ({@link ShieldMath#lowestReflectTier}).
         */
        private Component cannotReflect() {
            int from = ShieldMath.lowestReflectTier(ShieldConfig.combat());
            if (from < 0) return tr("msg.server_off");
            return tr("toggle.reflect.cannot", tierWord(tier()), tierWord(from));
        }

        private static Component tierWord(int tier) {
            return Component.translatable("tier.draconicascension.injector." + ShieldMath.TIER_NAMES[Math.max(0, Math.min(tier, ShieldMath.TIERS - 1))]);
        }

        private List<Component> pulseTip() {
            Component info = tr("toggle.pulse.info", ShieldClient.PULSE.getTranslatedKeyMessage());
            return ShieldConfig.combat().pulseOnHit() ? tip("pulse", o.pulseOnHit(), info) : tip("pulse", false, info, tr("msg.server_off"));
        }

        private List<Component> edgeTip() {
            ShieldMath.Edge e = ShieldConfig.edge();
            Component info = tr("toggle.edge.info", NumberFormat.decimal(ShieldMath.edgeDamage(e, tier())), NumberFormat.full(ShieldMath.edgeCost(e, tier())));
            return e.on() ? tip("edge", o.edgeDamage(), info) : tip("edge", false, info, tr("msg.server_off"));
        }

        private long drain(ShieldMath.Mode mode) {
            ShieldMath.Tuning u = ShieldConfig.tuning();
            return ShieldMath.radiusDrain(ShieldMath.drain(u, tier(), mode), size(), full());
        }

        private List<Component> sizeTip(boolean typeBox) {
            ShieldMath.Tuning u = ShieldConfig.tuning();
            List<Component> out = new ArrayList<>();
            out.add(tr("size"));
            out.add(tr("size.now", size()).withStyle(GadgetView.value()));
            out.add(tr("size.info", NumberFormat.full(drain(ShieldMath.Mode.STANDBY)), NumberFormat.full(ShieldMath.drain(u, tier(), ShieldMath.Mode.STANDBY)))
                    .withStyle(ChatFormatting.GRAY));
            out.add(tr("size.limit", full()).withStyle(ChatFormatting.GRAY));
            out.addAll(ScreenKit.hints(typeBox ? NumberInput.typeHints() : spec().hints(0)));
            return out;
        }

        private List<Component> friendsTip() {
            return List.of(tr("friends"), tr("friends." + FRIENDS[friendsIndex(friends)]).withStyle(GadgetView.value()), tr("friends.info").withStyle(ChatFormatting.GRAY));
        }

        private List<Component> lookTip() {
            return List.of(tr("look"), lookWord(o.domeLook()).copy().withStyle(GadgetView.value()), tr("look.info").withStyle(ChatFormatting.GRAY));
        }

        /** The status box's first line: the last click's message for 2 s, else what the shield does now. */
        private Component statusLine() {
            if (flash != null && ScreenClock.millis() < flashUntil) return flash;
            ItemStack s = stack();
            Integer mode = s.get(ShieldGauntlets.MODE.get());
            if (!o.on()) return StatusBox.paint(tr("state.switched_off"), StatusState.STOPPED);
            if (ShieldEnergy.stored(s) <= 0) return StatusBox.paint(tr("state.no_charge"), StatusState.STOPPED);
            if (mode == null) return StatusBox.paint(tr("state.not_worn"), StatusState.WAITING);
            if ((mode & ShieldService.LOOK_BROKEN) != 0) return StatusBox.paint(tr("state.broken"), StatusState.WAITING);
            return switch (ShieldMath.Mode.of(mode & ShieldService.LOOK_MODE)) {
                case ACTIVE -> StatusBox.paint(tr("state.active"), StatusState.WORKING);
                case STANDBY -> StatusBox.paint(tr((mode & ShieldService.LOOK_PLANTED) != 0 ? "state.planted" : "state.standby"), StatusState.WORKING);
                case OFF -> StatusBox.paint(tr("state.no_charge"), StatusState.STOPPED);
            };
        }

        /** The second line: size and drain now. */
        private Component secondLine() {
            ItemStack s = stack();
            return tr("second", size(), NumberFormat.full(drain(ShieldMath.Mode.STANDBY)), NumberFormat.full(ShieldEnergy.stored(s)));
        }

        private void say(String key) {
            say(tr("msg." + key));
        }

        private void say(Component message) {
            flash = message;
            flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS;
        }

        // ------------------------------------------------------------------ layout helpers

        private static void label(GuiElement<?> root, double x, double y, Component text, Supplier<List<Component>> tip) {
            place(new GuiText(root, () -> text).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true).setTooltip(tip),
                    root, x, y, PILL_X - 4, 9);
        }

        private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
            e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                    .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
            return e;
        }
    }
}
