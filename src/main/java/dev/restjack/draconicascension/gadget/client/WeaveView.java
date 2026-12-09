package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenPlaceholders;
import dev.restjack.draconicascension.ui.FilterEditor;
import dev.restjack.draconicascension.ui.FilterList;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SideSelect;
import dev.restjack.draconicascension.ui.SidesIso;
import dev.restjack.draconicascension.ui.SidesNet;
import dev.restjack.draconicascension.ui.SidesPicker;
import dev.restjack.draconicascension.ui.SidesPopup;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.weave.WeaveCard;
import dev.restjack.draconicascension.weave.WeaveLogic;
import dev.restjack.draconicascension.weave.WeaveTapBlock;
import dev.restjack.draconicascension.weave.WeaveTile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Weave Relay / Weave I/O / Weave Tap screen (#80, #185), 298 x 216 with the side column (#86: comparator colour and
 * Cards on the I/O, Settings with the owner lock, Info).
 * <ul>
 *     <li>Top: the name field (the network, or the colour picked in the channel list) and the links.</li>
 *     <li>Top left: the 3D sides view (#182) in select mode, with the six-side list beside it. Click a side: its
 *     settings show in the panel below. On a Tap the view has the Tap's block in the middle, and a click picks the
 *     face of that block the items or fluids use.</li>
 *     <li>Right: the network's colours, their strength and names, one sunken list.</li>
 *     <li>Panel: the picked side, with Redstone / Items / Fluids tabs. Line 1: mode, colour, then the value
 *     (redstone) or priority, round-robin and Stock (items, fluids). Line 2: Invert and the Out options (redstone),
 *     or face, Allow / Deny, the filter entries and add held (items, fluids).</li>
 *     <li>Cards (side column): the wireless cards in the view's place; the panel edits the picked card.</li>
 *     <li>Status box: state, then links, crystals and cards.</li>
 * </ul>
 */
final class WeaveView extends GadgetView {
    private static final int W = 298, H = 216, RX = 208, VIEW = 96, PY = 130, L1 = PY + 18, L2 = PY + 36;
    private static final int REDSTONE = 0, ITEMS = 1, FLUIDS = 2;
    private static final String[] TABS = {"tab.redstone", "tab.items", "tab.fluids"};
    /** Lang prefix of this screen's hint effects. */
    private static final String HK = "screen.draconicascension.weave.";

    /** The side a Tap faces (its block), or -1 for a Relay or I/O. From the block, so it is right before the first reply. */
    private final int tapSide;
    private int side = -1, type, cardAt, naming = -1; // naming: -1 = the network, else a dye id
    private boolean cardsView;
    private String text = "";
    private boolean touched;
    private GuiTextField field;

    WeaveView(BlockPos pos) {
        super(pos, "weave");
        var level = Minecraft.getInstance().level;
        BlockState st = level == null ? null : level.getBlockState(pos);
        tapSide = st != null && st.getBlock() instanceof WeaveTapBlock ? st.getValue(WeaveTapBlock.FACING).ordinal() : -1;
        if (tapSide >= 0) side = tapSide;
    }

    @Override
    JsonObject placeholder() {
        return ScreenPlaceholders.weave(DyeColor.RED.getId());
    }

    @Override
    boolean stillThere(BlockEntity be) {
        return be instanceof WeaveTile;
    }

    @Override int width() { return W; }
    @Override int height() { return H; }

    private boolean isTap() {
        return tapSide >= 0;
    }

    @Override
    void build(GuiElement<?> root) {
        // name field: the network, or the colour picked on the right
        place(label(root, this::nameLabel, Align.LEFT), root, 6, 17, 48, 9);
        var tf = tk.createTextField(root);
        place(tf.container(), root, 56, 14, 128, 14);
        tf.container().setTooltip(() -> List.of(nameLabel(), tk.translate("name.info").withStyle(ChatFormatting.GRAY),
                tk.translate("name.keys").withStyle(ChatFormatting.GRAY)));
        field = tf.field().setMaxLength(32).setEnterPressed(this::sendName);
        field.setTextState(TextState.create(() -> text, v -> {
            text = v;
            touched = true;
        }));
        place(iconButton(root, UiIcons.ADD.sprite(), this::sendName, () -> List.of(tk.translate("name.set"), tk.translate("name.set.info").withStyle(ChatFormatting.GRAY))),
                root, 186, 13, 16, 16);

        // Relay: what it is, in the view's place
        place(label(root, () -> tk.translate("relay.what"), Align.LEFT).setEnabled(() -> !b("io")), root, 6, 46, 200, 9);
        place(label(root, () -> tk.translate("relay.what2"), Align.LEFT).setEnabled(() -> !b("io")), root, 6, 57, 200, 9);

        // the 3D sides view (#182, #185) or the wireless cards
        GuiElement<?> view = isTap() ? tapPicker().element(root, 6, 32, 196, SidesPicker.Layout.FULL)
                : ioPicker().element(root, 6, 32, 196, SidesPicker.Layout.FULL);
        view.setEnabled(() -> b("io") && !cardsView);
        place(new CardList(root), root, 6, 32, 196, VIEW).setEnabled(() -> b("io") && cardsView);

        // channels
        place(label(root, () -> tk.translate("channels"), Align.LEFT).setTooltip(() -> List.of(tk.translate("channels"),
                tk.translate("channels.info").withStyle(ChatFormatting.GRAY), tk.translate("channels.keys").withStyle(ChatFormatting.GRAY))), root, RX, 32, W - RX - 6, 9);
        place(new ChannelList(root), root, RX, 42, W - RX - 6, WeaveLogic.COLOURS * ChannelList.ROW);

        panel(root);
        statusBox(root, 6, H - 28, W - 12, this::summary, this::second);
        faceWin.attach(tk, root, facePicker(), this::say);
    }

    // ------------------------------------------------------------------ the panel

    private void panel(GuiElement<?> root) {
        Supplier<Boolean> shown = () -> b("io") && part() != null;
        // header: "North · Chest" and the tabs
        place(label(root, this::panelHead, Align.LEFT).setTooltip(this::headTip).setEnabled(shown), root, 6, PY + 3, cardsView ? 196 : 90, 9);
        for (int k = 0; k < 3; k++) {
            int t = k;
            GuiButton tab = tk.createFlat3DButton(root, () -> tk.translate(TABS[t]).withStyle(type == t ? ChatFormatting.WHITE : ChatFormatting.GRAY))
                    .setTooltip(() -> List.of(tk.translate(TABS[t]), tk.translate(TABS[t] + ".info").withStyle(ChatFormatting.GRAY)))
                    .setToggleMode(() -> type == t).onPress(() -> tab(t));
            place(tab, root, 98 + (k == 0 ? 0 : 44 + (k - 1) * 30), PY, k == 0 ? 44 : 30, 14);
            tab.setEnabled(() -> b("io") && !cardsView);
        }

        // line 1: mode, colour, then value (redstone) or priority, round-robin, Stock (items, fluids)
        GuiButton mode = tk.createFlat3DButton(root, this::modeText).setTooltip(this::modeTip)
                .onPress(() -> partAct("mode", 1), GuiButton.LEFT_CLICK).onPress(() -> partAct("mode", -1), GuiButton.RIGHT_CLICK);
        place(mode, root, 6, L1, 40, 16);
        mode.setEnabled(() -> shown.get() && !(cardsView && !moving()));
        place(label(root, this::modeText, Align.CENTER).setTooltip(this::modeTip).setEnabled(() -> shown.get() && cardsView && !moving()), root, 6, L1 + 4, 40, 9);
        GuiButton col = tk.createFlat3DButton(root, null).setTooltip(this::colourTip)
                .onPress(() -> partAct("col", 1), GuiButton.LEFT_CLICK).onPress(() -> partAct("col", -1), GuiButton.RIGHT_CLICK);
        place(col, root, 48, L1, 16, 16);
        place(new GuiRectangle(col).fill(() -> 0xFF000000 | dyeRgb(gi(part(), "c"))), col, 3, 3, 10, 10);
        col.setEnabled(() -> shown.get() && (on() || cardsView));
        // redstone
        Supplier<Boolean> red = () -> shown.get() && !moving();
        place(label(root, this::valueText, Align.LEFT).setTooltip(this::valueTip).setEnabled(red), root, 68, L1 + 4, 40, 9);
        GuiButton auto = iconButton(root, UiIcons.AUTO.sprite(), () -> partAct("auto", 1), this::autoTip);
        place(auto, root, 112, L1, 16, 16);
        auto.setEnabled(() -> red.get() && !cardsView && !isTap() && gb(part(), "set"));
        // items and fluids
        Supplier<Boolean> mv = () -> shown.get() && moving();
        GuiButton pr = tk.createFlat3DButton(root, () -> tk.translate("pr.n", gi(part(), "pr")))
                .setTooltip(() -> moverTip("pr", Component.literal(String.valueOf(gi(part(), "pr"))).withStyle(value())))
                .onPress(() -> partAct("pr", 1), GuiButton.LEFT_CLICK).onPress(() -> partAct("pr", -1), GuiButton.RIGHT_CLICK);
        place(pr, root, 66, L1 + 1, 38, 14);
        pr.setEnabled(mv);
        GuiButton rr = toggle(root, () -> UiIcons.REFRESH.sprite(), () -> partAct("rr", 1), () -> gb(part(), "rr"),
                () -> moverTip("rr", onOff(gb(part(), "rr"))));
        place(rr, root, 106, L1, 16, 16);
        rr.setEnabled(mv);
        GuiButton sk = tk.createFlat3DButton(root, this::stockText)
                .setTooltip(() -> moverTip(fluid() ? "sk.fluid" : "sk", stockText().copy().withStyle(value())))
                .onPress(() -> partAct("sk", shift() ? 10 : 1), GuiButton.LEFT_CLICK).onPress(() -> partAct("sk", shift() ? -10 : -1), GuiButton.RIGHT_CLICK);
        place(sk, root, 124, L1 + 1, 40, 14);
        sk.setEnabled(() -> mv.get() && gi(part(), "fm") == WeaveLogic.STOCK && (on() || cardsView));
        place(label(root, this::valueText, Align.RIGHT).setTooltip(this::valueTip).setEnabled(mv), root, 166, L1 + 4, 18, 9);
        // a wireless card: take it out
        GuiButton take = iconButton(root, UiIcons.CLEAR.sprite(), () -> partAct("take", 1), () -> withHints(List.of(tk.translate("row.take"),
                tk.translate("row.take.info").withStyle(ChatFormatting.GRAY)), KeyHints.of()));
        place(take, root, 186, L1, 16, 16);
        take.setEnabled(() -> shown.get() && cardsView);

        // line 2, redstone: Invert, Toggle, threshold, pulse, delay
        GuiButton inv = toggle(root, () -> UiIcons.INVERT.sprite(), () -> partAct("inv", 1), () -> gb(part(), "inv"),
                () -> optTip("inv", onOff(gb(part(), "inv"))));
        place(inv, root, 6, L2, 16, 16);
        inv.setEnabled(() -> red.get() && (on() || cardsView));
        GuiButton tog = toggle(root, () -> UiIcons.REDSTONE_HIGH.sprite(), () -> partAct("tog", 1), () -> gb(part(), "tog"),
                () -> optTip("tog", onOff(gb(part(), "tog"))));
        place(tog, root, 24, L2, 16, 16);
        tog.setEnabled(this::redOut);
        String[] nums = {"th", "pu", "de"};
        for (int n = 0; n < 3; n++) {
            String k = nums[n];
            GuiButton b = tk.createFlat3DButton(root, () -> numText(k)).setTooltip(() -> optTip(k, Component.literal(numText(k).getString()).withStyle(value())))
                    .onPress(() -> partAct(k, shift() ? 10 : 1), GuiButton.LEFT_CLICK).onPress(() -> partAct(k, -1), GuiButton.RIGHT_CLICK);
            place(b, root, 44 + n * 40, L2 + 1, 38, 14);
            b.setEnabled(this::redOut);
        }

        // line 2, items and fluids: face, Allow / Deny, the filter entries, add held
        GuiButton face = iconButton(root, SidesPopup.ICON, this::openFace, this::faceTip);
        place(face, root, 6, L2, 16, 16);
        face.setEnabled(() -> mv.get() && !isTap());
        GuiButton fmo = tk.createFlat3DButton(root, this::filterWord).setTooltip(this::filterTip)
                .onPress(() -> {
                    if (shift()) partAct("fclr", 1);
                    else partAct("fmo", 1);
                }, GuiButton.LEFT_CLICK).onPress(() -> partAct("fmo", -1), GuiButton.RIGHT_CLICK);
        place(fmo, root, 24, L2 + 1, 30, 14);
        fmo.setEnabled(mv);
        place(new FilterSlots(root), root, 56, L2 + 1, FilterSlots.SLOT * WeaveLogic.CARD_FILTER_MAX, 14).setEnabled(mv);
        GuiButton add = iconButton(root, UiIcons.ADD.sprite(), this::addHeld, this::heldTip);
        add.onPress(this::nextHeld, GuiButton.RIGHT_CLICK);
        place(add, root, 186, L2, 16, 16);
        add.setEnabled(mv);
    }

    // ------------------------------------------------------------------ side column (#86)

    @Override
    void sideButtons(SideButtons side) {
        // I/O only: the comparator colour (Redstone output), then the wireless cards
        side.button(icon(() -> UiIcons.REDSTONE_OUTPUT.sprite()), this::cmpTip, () -> act("cmp", 1), () -> act("cmp", -1)).setEnabled(() -> b("io"));
        side.toggle(icon(() -> UiIcons.SLOT_UPGRADE.sprite()), () -> cardsView, this::cardsTip, this::flipCards).setEnabled(() -> b("io") && !isTap());
    }

    @Override
    int settingsHeight() {
        return super.settingsHeight() + 4 + 12 + SidePanel.ROW;
    }

    @Override
    void settings(GuiElement<?> body) {
        super.settings(body);
        SidePanel.heading(body, 0, 34, SETTINGS_W - 10, Component.translatable("ui.draconicascension.side.permissions"));
        GuiButton lock = toggle(body, () -> UiIcons.LOCK.sprite(), this::flipLock, () -> b("lock"), this::lockTip);
        place(lock, body, 0, 46, 16, 16);
        place(label(body, () -> lockTip().get(0), Align.LEFT), body, 20, 50, SETTINGS_W - 30, 9);
    }

    // ------------------------------------------------------------------ data

    private static int gi(@Nullable JsonObject o, String k) {
        return o != null && o.has(k) ? o.get(k).getAsInt() : 0;
    }

    private static boolean gb(@Nullable JsonObject o, String k) {
        return o != null && o.has(k) && o.get(k).getAsBoolean();
    }

    private static String gs(@Nullable JsonObject o, String k) {
        return o != null && o.has(k) ? o.get(k).getAsString() : "";
    }

    private JsonArray rows() {
        return s.getAsJsonArray("rows");
    }

    private @Nullable JsonObject row(int i) {
        JsonArray r = rows();
        return i >= 0 && i < r.size() ? r.get(i).getAsJsonObject() : null;
    }

    private int cardCount() {
        return Math.max(0, rows().size() - 6);
    }

    /** The row the panel edits (0..5 a side, 6 on a card). */
    private int sel() {
        return cardsView ? 6 + cardAt : side;
    }

    /** What the panel edits: the picked side's redstone, item or fluid part, or the picked card. */
    private @Nullable JsonObject part() {
        if (!b("io")) return null;
        if (cardsView) return cardAt < cardCount() ? row(6 + cardAt) : null;
        JsonObject r = row(side);
        if (r == null || type == REDSTONE) return r;
        String k = type == ITEMS ? "mi" : "mf";
        return r.has(k) ? r.getAsJsonObject(k) : null;
    }

    private boolean moving() {
        JsonObject p = part();
        return p != null && p.has("fm");
    }

    private boolean fluid() {
        return WeaveCard.FLUID.equals(gs(part(), "k"));
    }

    private boolean on() {
        return gb(part(), "on");
    }

    private boolean redOut() {
        JsonObject p = part();
        return p != null && !moving() && gb(p, "on") && gb(p, "out");
    }

    /** One part's state as a side state (#185: the face shows the summary of the three). */
    private static SideControl.Mode modeOf(@Nullable JsonObject p) {
        if (p == null || !gb(p, "on")) return SideControl.Mode.OFF;
        if (p.has("fm")) return gi(p, "fm") == WeaveLogic.IN ? SideControl.Mode.IN : SideControl.Mode.OUT;
        return gb(p, "out") ? SideControl.Mode.OUT : SideControl.Mode.IN;
    }

    private SideControl.Mode sideMode(int sd) {
        JsonObject r = row(sd);
        if (r == null) return SideControl.Mode.OFF;
        List<SideControl.Mode> m = new ArrayList<>(List.of(modeOf(r)));
        if (r.has("mi")) m.add(modeOf(r.getAsJsonObject("mi")));
        if (r.has("mf")) m.add(modeOf(r.getAsJsonObject("mf")));
        return SideSelect.summary(m);
    }

    private int channel(int dye) {
        return s.getAsJsonArray("ch").get(dye).getAsInt();
    }

    private String channelName(int dye) {
        return s.getAsJsonArray("cn").get(dye).getAsString();
    }

    static int dyeRgb(int dye) {
        return DyeColor.byId(dye).getTextureDiffuseColor() & 0xFFFFFF;
    }

    @Override
    void onReceive() {
        if (cardAt >= cardCount()) cardAt = Math.max(0, cardCount() - 1);
        if (cardsView && cardCount() == 0 && !b("io")) cardsView = false;
        if (side < 0 && b("io")) { // first data: the first side in use, else the one facing the player
            for (int d = 0; d < 6 && side < 0; d++) if (sideMode(d) != SideControl.Mode.OFF) side = d;
            if (side < 0) side = SidesPicker.towardViewer();
        }
        if (!touched && (field == null || !field.isFocused())) text = naming < 0 ? str("name") : channelName(naming);
    }

    // ------------------------------------------------------------------ the 3D views (#182, #185)

    private SidesPicker ioPicker;

    /** I/O: the crystal and its neighbours; a click picks a side for the panel. Each face shows its three parts as one state. */
    private SidesPicker ioPicker() {
        if (ioPicker != null) return ioPicker;
        ioPicker = SidesPicker.world(SideControl.VAULT, new SidesPicker.Host() {
            @Override
            public int code(int sd) {
                return SideControl.VAULT.code(sideMode(sd));
            }

            @Override
            public boolean change(int sd, int code, boolean back) {
                return false; // select mode: the panel changes things
            }

            @Override
            public void say(Component message) {
                WeaveView.this.say(message);
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return tk.translate("side." + mode.id);
            }

            @Override
            public @Nullable Component detail(int sd) {
                JsonObject r = row(sd);
                return r == null ? null : blockName(r);
            }

            @Override
            public List<Component> notes() {
                List<Component> n = new ArrayList<>();
                JsonObject r = null;
                n.add(tk.translate("side.note"));
                return n;
            }
        }).select(() -> cardsView ? -1 : side, sd -> {
            side = sd;
            cardsView = false;
        }).iso(SidesIso.MEDIUM).sceneSize(VIEW)
                .at(() -> pos, () -> type == ITEMS ? SidesNet.Flow.ITEMS : type == FLUIDS ? SidesNet.Flow.FLUIDS : SidesNet.Flow.REDSTONE);
        return ioPicker;
    }

    private SidesPicker tapPicker;

    /** Tap: its block in the middle; a click picks the face of that block the items or fluids use. */
    private SidesPicker tapPicker() {
        if (tapPicker != null) return tapPicker;
        tapPicker = SidesPicker.world(new SideControl(SideControl.Mode.OFF, SideControl.Mode.BOTH), facePickHost())
                .select(this::usedFace, this::pickFace).iso(SidesIso.MEDIUM).sceneSize(VIEW)
                .at(() -> pos.relative(Direction.values()[tapSide]), () -> type == FLUIDS ? SidesNet.Flow.FLUID_FACES : SidesNet.Flow.ITEM_FACES);
        return tapPicker;
    }

    /** The face of the target block the picked part uses (redstone: the face the Tap touches). */
    private int usedFace() {
        if (moving()) return gi(part(), "face");
        return isTap() ? Direction.values()[tapSide].getOpposite().ordinal() : -1;
    }

    private void pickFace(int f) {
        if (!moving()) {
            say("tap.face.redstone");
            return;
        }
        partAct("face", 1, m -> m.addProperty("k", f));
    }

    private SidesPicker.Host facePickHost() {
        return new SidesPicker.Host() {
            @Override
            public int code(int sd) {
                return usedFace() == sd ? 1 : 0;
            }

            @Override
            public boolean change(int sd, int code, boolean back) {
                return false;
            }

            @Override
            public void say(Component message) {
                WeaveView.this.say(message);
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return tk.translate(mode == SideControl.Mode.OFF ? "face.off" : "face.on");
            }

            @Override
            public List<Component> notes() {
                return List.of(tk.translate("face.note").withStyle(ChatFormatting.GRAY));
            }

            @Override
            public MutableComponent word(SideControl.Mode mode) {
                return tk.translate(mode == SideControl.Mode.OFF ? "face.word.off" : "face.word.on");
            }
        };
    }

    // the face an I/O side's or card's items or fluids use (#182 step 6): its target block in 3D, in a window
    private final SidesPopup faceWin = SidesPopup.create();
    private SidesPicker facePicker;

    private SidesPicker facePicker() {
        if (facePicker != null) return facePicker;
        facePicker = SidesPicker.world(new SideControl(SideControl.Mode.OFF, SideControl.Mode.BOTH), facePickHost())
                .select(this::usedFace, this::pickFace)
                .at(this::partTarget, () -> fluid() ? SidesNet.Flow.FLUID_FACES : SidesNet.Flow.ITEM_FACES);
        return facePicker;
    }

    private @Nullable BlockPos partTarget() {
        JsonObject p = part();
        return moving() ? new BlockPos(gi(p, "x"), gi(p, "y"), gi(p, "z")) : null;
    }

    private void openFace() {
        if (moving()) faceWin.toggle();
    }

    private List<Component> faceTip() {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("opt.face")));
        if (moving()) tip.add(WeaveCard.targetName(gi(part(), "face")).copy().withStyle(value()));
        tip.add(tk.translate("opt.face.info").withStyle(ChatFormatting.GRAY));
        tip.addAll(hints(KeyHints.of().click(HK + "hint.face")));
        return tip;
    }

    // ------------------------------------------------------------------ clicks

    private void act(String a, int d) {
        if (!ready()) return;
        if (!b("edit")) {
            say("locked", str("owner"));
            return;
        }
        JsonObject m = new JsonObject();
        m.addProperty("d", d);
        send(a, m);
        say(a + (d < 0 ? ".back" : ""));
    }

    private void partAct(String a, int d) {
        partAct(a, d, null);
    }

    /** A change to what the panel edits: row {@link #sel}, kind {@code t} (0 redstone or a card, 1 items, 2 fluids). */
    private void partAct(String a, int d, @Nullable Consumer<JsonObject> extra) {
        if (!ready()) return;
        if (!b("edit")) {
            say("locked", str("owner"));
            return;
        }
        if (part() == null) return;
        JsonObject m = new JsonObject();
        m.addProperty("i", sel());
        m.addProperty("t", cardsView ? 0 : type);
        m.addProperty("d", d < 0 ? -1 : 1);
        m.addProperty("big", Math.abs(d) >= 10);
        if (extra != null) extra.accept(m);
        send(a, m);
        say(a, where());
    }

    private void tab(int t) {
        type = t;
        say("tab", tk.translate(TABS[t]));
    }

    private void flipCards() {
        cardsView = !cardsView;
        say(cardsView ? "cards.on" : "cards.off", cardCount());
    }

    private void flipLock() {
        if (!ready()) return;
        if (!b("own")) {
            say("lock.owner_only");
            return;
        }
        send("lock");
        say(b("lock") ? "lock.off" : "lock.on");
    }

    private void nameColour(int dye) {
        if (!ready()) return;
        naming = naming == dye ? -1 : dye;
        touched = false;
        text = naming < 0 ? str("name") : channelName(naming);
        say(naming < 0 ? "naming.network" : "naming.colour", WeaveCard.colourName(dye));
    }

    private void sendName() {
        if (!ready()) return;
        if (!b("edit")) {
            say("locked", str("owner"));
            return;
        }
        JsonObject m = new JsonObject();
        m.addProperty("v", text);
        if (naming >= 0) m.addProperty("i", naming);
        send(naming < 0 ? "name" : "cname", m);
        touched = false;
        if (field != null) field.setFocus(false);
        say(text.isBlank() ? "name.cleared" : "name.saved", text);
    }

    @Override
    boolean escape() {
        if (field != null && field.isFocused()) {
            field.setFocus(false);
            touched = false;
            text = naming < 0 ? str("name") : channelName(naming);
            say("edit_cancelled");
            return true;
        }
        return false;
    }

    @Override
    boolean typing() {
        return field != null && field.isFocused();
    }

    // the "+ held" button: the held item (items) or the fluid in it (fluids), its mod, or one of its tags
    private final FilterEditor.HeldPicker heldItems = new FilterEditor.HeldPicker(FilterList.ITEMS);
    private int fluidChoice;
    private String fluidHeld = "";

    private static ItemStack hand() {
        var p = Minecraft.getInstance().player;
        return p == null ? ItemStack.EMPTY : p.getMainHandItem();
    }

    private List<String> fluidChoices() {
        var fs = net.neoforged.neoforge.transfer.fluid.FluidUtil.getFirstStackContained(hand());
        if (fs.isEmpty()) return List.of();
        var h = fs.getFluid().builtInRegistryHolder();
        String id = h.unwrapKey().map(k -> k.identifier().toString()).orElse("");
        if (!id.equals(fluidHeld)) {
            fluidHeld = id;
            fluidChoice = 0;
        }
        return FilterList.choices(id, h.tags().map(t -> t.location().toString()).toList(), FilterList.ITEMS);
    }

    private @Nullable String heldChoice() {
        if (!fluid()) return heldItems.current(hand());
        List<String> c = fluidChoices();
        return c.isEmpty() ? null : c.get(Math.floorMod(fluidChoice, c.size()));
    }

    private void addHeld() {
        String e = heldChoice();
        if (e == null) {
            say(fluid() ? "held.no_fluid" : "held.empty");
            return;
        }
        partAct("fadd", 1, m -> m.addProperty("v", e));
        say("fadd", FilterEditor.describe(e, FilterList.ITEMS));
    }

    private void nextHeld() {
        if (fluid()) fluidChoice++;
        else heldItems.next(hand());
        String e = heldChoice();
        say(e == null ? Component.translatable("ui.draconicascension.filter.held.empty")
                : tk.translate("held.next", FilterEditor.describe(e, FilterList.ITEMS)));
    }

    private List<Component> heldTip() {
        if (!fluid()) return heldItems.tooltip(hand());
        List<Component> tip = new ArrayList<>(List.of(tk.translate("held.fluid")));
        String e = heldChoice();
        tip.add(e == null ? tk.translate("held.no_fluid").withStyle(ChatFormatting.RED)
                : tk.translate("held.adds", FilterEditor.describe(e, FilterList.ITEMS)).withStyle(ChatFormatting.AQUA));
        tip.addAll(hints(KeyHints.of().click(FilterEditor.HINT_ADD).rightClick(FilterEditor.HINT_NEXT)));
        return tip;
    }

    // ------------------------------------------------------------------ text

    private Component nameLabel() {
        return naming < 0 ? tk.translate("name.network") : tk.translate("name.colour", WeaveCard.colourName(naming));
    }

    /** The block a row touches or reads, or "nothing". */
    private Component blockName(JsonObject c) {
        String b = gs(c, "b");
        return b.isEmpty() ? tk.translate("nothing") : Component.translatable(b);
    }

    /** "North" for a side, "Items card 2" for a card: the message's subject. */
    private Component where() {
        if (cardsView) {
            JsonObject c = part();
            return tk.translate("card.n", tk.translate("kind." + cardKind(c)), cardAt + 1);
        }
        return WeaveCard.targetName(Math.max(0, side));
    }

    private static String cardKind(@Nullable JsonObject c) {
        String k = gs(c, "k");
        return k.isEmpty() ? WeaveCard.REDSTONE : k;
    }

    private Component panelHead() {
        JsonObject p = part();
        if (p == null) return Component.empty();
        if (cardsView) return tk.translate("head.card", tk.translate("kind." + cardKind(p)), blockName(p));
        return tk.translate("head.side", WeaveCard.targetName(side), blockName(row(side)));
    }

    private List<Component> headTip() {
        List<Component> tip = new ArrayList<>(List.of(panelHead()));
        JsonObject p = part();
        if (p != null && !gs(p, "p").isEmpty()) tip.add(Component.literal(gs(p, "p")).withStyle(ChatFormatting.DARK_GRAY));
        tip.add(tk.translate(cardsView ? "head.card.info" : isTap() ? "head.tap.info" : "head.side.info").withStyle(ChatFormatting.GRAY));
        return tip;
    }

    private Component modeText() {
        JsonObject p = part();
        if (p == null) return Component.empty();
        if (moving()) {
            int code = cardsView ? gi(p, "fm") + 1 : WeaveLogic.partCode(gb(p, "on"), gi(p, "fm"));
            if (code == 0) return tk.translate("off").withStyle(ChatFormatting.GRAY);
            int m = code - 1;
            return tk.translate("fm." + m).withStyle(m == WeaveLogic.IN ? ChatFormatting.AQUA : m == WeaveLogic.OUT ? ChatFormatting.GOLD : ChatFormatting.GREEN);
        }
        if (!gb(p, "on")) return tk.translate("off").withStyle(ChatFormatting.GRAY);
        return tk.translate(gb(p, "out") ? "out" : "in").withStyle(gb(p, "out") ? ChatFormatting.GOLD : ChatFormatting.AQUA);
    }

    private List<Component> modeTip() {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("row.mode"), modeText()));
        JsonObject p = part();
        if (moving() && (on() || cardsView)) tip.add(tk.translate("fm." + gi(p, "fm") + ".info").withStyle(ChatFormatting.GRAY));
        String info = cardsView ? (moving() ? "row.mode.mover.info" : "row.mode.wireless.info") : moving() ? "row.mode.part.info" : "row.mode.info";
        tip.add(tk.translate(info).withStyle(ChatFormatting.GRAY));
        if (!(cardsView && !moving())) tip.addAll(hints(KeyHints.cycle()));
        return tip;
    }

    private List<Component> colourTip() {
        return withHints(List.of(tk.translate("row.colour"), WeaveCard.colourName(gi(part(), "c")).copy().withStyle(value()),
                tk.translate("row.colour.info").withStyle(ChatFormatting.GRAY)), KeyHints.cycle());
    }

    /** The value, or a mark when it can't work. */
    private Component valueText() {
        JsonObject p = part();
        if (p == null || !(on() || cardsView)) return Component.empty();
        if (gb(p, "broken")) return tk.translate("problem.short").withStyle(good(false));
        if (gb(p, "held")) return tk.translate("held.short").withStyle(ChatFormatting.GOLD);
        int v = gi(p, "v");
        String t = moving() ? NumberFormat.shortNum(v) : tk.translate("value.n", v).getString();
        return Component.literal(t).withStyle(v > 0 ? good(true) : ChatFormatting.GRAY);
    }

    private List<Component> valueTip() {
        JsonObject p = part();
        List<Component> tip = new ArrayList<>(List.of(tk.translate(moving() ? "row.value.moved" : "row.value"),
                Component.literal(String.valueOf(gi(p, "v"))).withStyle(value())));
        if (gb(p, "broken")) tip.add(tk.translate("problem.broken").withStyle(good(false)));
        if (gb(p, "held")) tip.add(tk.translate("problem.held").withStyle(ChatFormatting.GOLD));
        tip.add(tk.translate(moving() ? "row.value.moved.info" : "row.value.info").withStyle(ChatFormatting.GRAY));
        return tip;
    }

    private List<Component> autoTip() {
        return withHints(List.of(tk.translate("row.target.set"), tk.translate("row.target.auto").withStyle(ChatFormatting.GRAY)),
                KeyHints.of().click(HK + "hint.auto"));
    }

    private Component stockText() {
        if (!moving()) return Component.empty();
        int n = gi(part(), "sk");
        return tk.translate(fluid() ? "sk.mb" : "sk.n", NumberFormat.shortNum(n));
    }

    private Component filterWord() {
        int m = gi(part(), "fmo");
        return tk.translate("fmo." + m).withStyle(m == 0 ? ChatFormatting.GRAY : ChatFormatting.WHITE);
    }

    private List<String> filter() {
        List<String> l = new ArrayList<>();
        JsonObject p = part();
        if (p != null && p.has("fl")) for (var e : p.getAsJsonArray("fl")) l.add(e.getAsString());
        return l;
    }

    private List<Component> filterTip() {
        List<Component> tip = new ArrayList<>();
        tip.add(tk.translate("fmo"));
        if (!moving()) return tip;
        tip.add(tk.translate("fmo." + gi(part(), "fmo") + ".info").withStyle(value()));
        tip.add(tk.translate("fmo.count", filter().size(), WeaveLogic.CARD_FILTER_MAX).withStyle(ChatFormatting.GRAY));
        tip.add(tk.translate("fmo.info").withStyle(ChatFormatting.GRAY));
        tip.addAll(hints(KeyHints.cycle().shiftClick(HK + "hint.clear_filter")));
        return tip;
    }

    private List<Component> moverTip(String k, Component state) {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("opt." + k), state, tk.translate("opt." + k + ".info").withStyle(ChatFormatting.GRAY)));
        if (!k.equals("rr")) {
            KeyHints h = KeyHints.of().click(HK + "hint.up").rightClick(HK + "hint.down");
            if (k.startsWith("sk")) h.shiftClick(KeyHints.STEPS, 10);
            tip.addAll(hints(h));
        }
        return tip;
    }

    private Component numText(String k) {
        int v = gi(part(), k);
        if (k.equals("th")) return v == 0 ? tk.translate("th.off") : tk.translate("th.n", v);
        return v == 0 ? tk.translate(k + ".off") : tk.translate(k + ".n", v);
    }

    private List<Component> optTip(String k, Component state) {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("opt." + k), state, tk.translate("opt." + k + ".info").withStyle(ChatFormatting.GRAY)));
        if (!k.equals("tog") && !k.equals("inv")) {
            KeyHints h = KeyHints.of().click(HK + "hint.up").rightClick(HK + "hint.down");
            if (!k.equals("th")) h.shiftClick(KeyHints.STEPS, 10);
            tip.addAll(hints(h));
        }
        return tip;
    }

    private List<Component> channelTip(int dye) {
        List<Component> tip = new ArrayList<>(List.of(WeaveCard.colourName(dye).copy().withStyle(ChatFormatting.GOLD),
                tk.translate("channel.value", channel(dye)).withStyle(value())));
        if (!channelName(dye).isEmpty()) tip.add(Component.literal(channelName(dye)).withStyle(ChatFormatting.LIGHT_PURPLE));
        for (boolean out : new boolean[]{false, true}) {
            List<Component> who = new ArrayList<>();
            for (var e : s.getAsJsonArray("use")) {
                JsonObject u = e.getAsJsonObject();
                if (u.get("c").getAsInt() != dye || u.get("o").getAsBoolean() != out) continue;
                String b = u.get("b").getAsString();
                MutableComponent n = b.isEmpty() ? tk.translate("nothing") : Component.translatable(b);
                if (u.get("w").getAsBoolean()) n = tk.translate("use.wireless", n);
                if (u.get("h").getAsBoolean()) n = tk.translate("use.here", n);
                who.add(n);
            }
            if (who.isEmpty()) continue;
            MutableComponent line = tk.translate(out ? "use.takes" : "use.sends").withStyle(out ? ChatFormatting.GOLD : ChatFormatting.AQUA);
            for (int k = 0; k < who.size() && k < 6; k++) line.append(k == 0 ? " " : ", ").append(who.get(k));
            if (who.size() > 6) line.append(tk.translate("use.more", who.size() - 6));
            tip.add(line);
        }
        tip.add(tk.translate("channel.info").withStyle(ChatFormatting.GRAY));
        tip.addAll(hints(KeyHints.of().click(HK + "hint.name_colour")));
        return tip;
    }

    private List<Component> cmpTip() {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("cmp"), WeaveCard.colourName(i("cmp")).copy().withStyle(value()),
                tk.translate("cmp.info").withStyle(ChatFormatting.GRAY)));
        tip.addAll(hints(KeyHints.cycle()));
        return tip;
    }

    private List<Component> cardsTip() {
        return List.of(tk.translate("cards.title", cardCount(), i("rmax")), tk.translate("cards.info", i("rrange")).withStyle(ChatFormatting.GRAY));
    }

    private List<Component> linksTip() {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("links", i("links"), i("lmax")), tk.translate("links.info", i("range")).withStyle(ChatFormatting.GRAY)));
        for (var e : s.getAsJsonArray("lk")) {
            JsonObject l = e.getAsJsonObject();
            String b = l.get("b").getAsString(), n = l.get("n").getAsString();
            MutableComponent line = b.isEmpty() ? tk.translate(l.get("loaded").getAsBoolean() ? "links.gone" : "links.unloaded") : Component.translatable(b);
            line = Component.literal("- ").append(line).append(tk.translate("links.dist", l.get("d").getAsInt()));
            if (!n.isEmpty()) line.append(" \"" + n + "\"");
            if (!l.get("p").getAsString().isEmpty()) line.append(Component.literal("  " + l.get("p").getAsString()).withStyle(ChatFormatting.DARK_GRAY));
            tip.add(line.withStyle(l.get("ok").getAsBoolean() ? ChatFormatting.WHITE : ChatFormatting.RED));
        }
        if (s.getAsJsonArray("lk").isEmpty()) tip.add(tk.translate("links.none").withStyle(ChatFormatting.GOLD));
        return tip;
    }

    private List<Component> lockTip() {
        return List.of(tk.translate("toggle.lock"), onOff(b("lock")), tk.translate("toggle.lock.info").withStyle(ChatFormatting.GRAY));
    }

    @Override
    List<Component> infoTip() {
        boolean io = b("io");
        List<Component> t = new ArrayList<>(List.of(title(), tk.translate(isTap() ? "info.tap" : io ? "info.io" : "info.relay").withStyle(ChatFormatting.GRAY),
                tk.translate("info.numbers", i("lmax"), i("range"), i("cols")).withStyle(ChatFormatting.GRAY)));
        if (io && !isTap()) t.add(tk.translate("info.numbers.io", i("rmax"), i("rrange")).withStyle(ChatFormatting.GRAY));
        t.add(tk.translate(isTap() ? "info.tap.start1" : "info.start1").withStyle(ChatFormatting.GRAY));
        t.add(tk.translate("info.start2").withStyle(ChatFormatting.GRAY));
        t.add(tk.translate("info.start3").withStyle(ChatFormatting.GRAY));
        t.add(tk.translate("info.owner", str("owner").isEmpty() ? "-" : str("owner")).withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    private Component summary() {
        if (!b("edit")) return StatusBox.paint(tk.translate("locked", str("owner")), StatusState.STOPPED);
        int bad = 0, held = 0, on = 0, used = 0;
        for (var e : rows()) {
            JsonObject c = e.getAsJsonObject();
            List<JsonObject> parts = new ArrayList<>(List.of(c));
            if (c.has("mi")) parts.add(c.getAsJsonObject("mi"));
            if (c.has("mf")) parts.add(c.getAsJsonObject("mf"));
            for (JsonObject p : parts) {
                if (!gb(p, "on")) continue;
                used++;
                if (gb(p, "broken")) bad++;
                if (gb(p, "held")) held++;
            }
        }
        for (int d = 0; d < 16; d++) if (channel(d) > 0) on++;
        // #80: the same line as Jade (WeaveLogic.status), in the state's colour
        int links = i("links") == 0 && b("pair") ? 1 : i("links"); // #69: an In / Out pair in this I/O needs no link
        return StatusBox.text(WeaveLogic.status(b("io"), links, used, bad, held, on));
    }

    private Component second() {
        Component net = tk.translate("sum.net", i("links"), i("lmax"), i("net"));
        if (!b("io") || isTap()) return net;
        return Component.empty().append(net).append(" · ").append(tk.translate("sum.remotes", cardCount(), i("rmax")).withStyle(value()));
    }

    // ------------------------------------------------------------------ list parts

    /** The network's colours (#185): one sunken list, 9 px rows, swatch, name and strength; click a colour to name it. */
    private final class ChannelList extends GuiElement<ChannelList> implements BackgroundRender {
        static final int ROW = 9;
        private double mx = -1, my = -1;

        ChannelList(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                int dye = dyeAt(mx, my);
                return dye < 0 ? List.of() : channelTip(dye);
            });
        }

        private int dyeAt(double x, double y) {
            int k = (int) Math.floor((y - yMin()) / ROW);
            if (!isMouseOver() || x < xMin() || x >= xMax() || k < 0 || k >= Math.min(WeaveLogic.COLOURS, i("cols"))) return -1;
            return WeaveLogic.ORDER[k];
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            int n = Math.min(WeaveLogic.COLOURS, Math.max(1, i("cols")));
            r.borderRect(xMin(), yMin(), xSize(), n * ROW + 1, 1, ListColours.bg(), ListColours.edge());
            int hover = dyeAt(mouseX, mouseY);
            for (int k = 0; k < n; k++) {
                int dye = WeaveLogic.ORDER[k];
                double y = yMin() + k * ROW;
                if (dye == hover || dye == naming) r.rect(xMin() + 1, y + 1, xSize() - 2, ROW - 1, ListColours.hover());
                r.rect(xMin() + 3, y + 2.5, 5, 5, 0xFF000000 | dyeRgb(dye));
                String v = String.valueOf(channel(dye));
                int vw = r.font().width(v);
                r.drawString(v, xMax() - 3 - vw, y + 1, channel(dye) > 0 ? ListColours.value() : ListColours.dim(), false);
                String name = channelName(dye).isEmpty() ? WeaveCard.colourName(dye).getString() : channelName(dye);
                r.drawString(Texts.trim(r.font(), name, (int) (xSize() - 16 - vw)), xMin() + 11, y + 1, ListColours.text(), false);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int dye = dyeAt(mouseX, mouseY);
            if (dye < 0) return false;
            nameColour(dye);
            dev.restjack.draconicascension.ui.UiSounds.Client.click();
            return true;
        }
    }

    /** The wireless cards (side column: Cards), one row each; click a card to edit it in the panel. */
    private final class CardList extends GuiElement<CardList> implements BackgroundRender {
        static final int ROW = 12;
        private double mx = -1, my = -1;

        CardList(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                int k = cardAtMouse(mx, my);
                if (k < 0) return List.of();
                JsonObject c = row(6 + k);
                return withHints(List.of(tk.translate("head.card", tk.translate("kind." + cardKind(c)), blockName(c)),
                        Component.literal(gs(c, "p")).withStyle(ChatFormatting.DARK_GRAY)), KeyHints.of().click(HK + "hint.edit_card"));
            });
        }

        private int cardAtMouse(double x, double y) {
            int k = (int) Math.floor((y - yMin() - 1) / ROW);
            if (!isMouseOver() || x < xMin() || x >= xMax() || k < 0 || k >= cardCount()) return -1;
            return k;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            r.borderRect(xMin(), yMin(), xSize(), ySize(), 1, ListColours.bg(), ListColours.edge());
            if (cardCount() == 0) {
                r.drawString(Texts.trim(r.font(), tk.translate("wireless.none1").getString(), (int) xSize() - 8), xMin() + 4, yMin() + 4, ListColours.dim(), false);
                r.drawString(Texts.trim(r.font(), tk.translate("wireless.none2", i("rrange")).getString(), (int) xSize() - 8), xMin() + 4, yMin() + 14, ListColours.dim(), false);
                return;
            }
            int hover = cardAtMouse(mouseX, mouseY);
            int max = (int) ((ySize() - 2) / ROW);
            for (int k = 0; k < cardCount() && k < max; k++) {
                JsonObject c = row(6 + k);
                double y = yMin() + 1 + k * ROW;
                if (k == hover || k == cardAt) r.rect(xMin() + 1, y, xSize() - 2, ROW, ListColours.hover());
                if (k == cardAt) r.rect(xMin() + 1, y, 2, ROW, 0xFF46B35A);
                r.rect(xMin() + 5, y + 3, 6, 6, 0xFF000000 | dyeRgb(gi(c, "c")));
                String mode = (c.has("fm") ? tk.translate("fm." + gi(c, "fm")) : tk.translate("in")).getString();
                int mw = r.font().width(mode);
                r.drawString(mode, xMax() - 3 - mw, y + 2, ListColours.value(), false);
                String what = tk.translate("head.card", tk.translate("kind." + cardKind(c)), blockName(c)).getString();
                r.drawString(Texts.trim(r.font(), what, (int) (xSize() - 20 - mw)), xMin() + 14, y + 2, ListColours.text(), false);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int k = cardAtMouse(mouseX, mouseY);
            if (k < 0) return false;
            cardAt = k;
            say("card_picked", where());
            dev.restjack.draconicascension.ui.UiSounds.Client.click();
            return true;
        }
    }

    /** The picked part's filter entries (#185): an item's icon, or "@" / "#" for a mod or tag; click one to remove it. */
    private final class FilterSlots extends GuiElement<FilterSlots> implements BackgroundRender {
        static final int SLOT = 14;
        private double mx = -1, my = -1;

        FilterSlots(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> {
                int k = slotAt(mx, my);
                List<String> f = filter();
                if (k < 0) return List.of();
                if (k >= f.size()) return List.of(tk.translate("fslot.empty"), tk.translate("fslot.empty.info").withStyle(ChatFormatting.GRAY));
                return withHints(List.of(FilterEditor.describe(f.get(k), FilterList.ITEMS)), KeyHints.of().click(HK + "hint.remove_entry"));
            });
        }

        private int slotAt(double x, double y) {
            if (!isMouseOver()) return -1;
            int k = (int) Math.floor((x - xMin()) / SLOT);
            return k >= 0 && k < WeaveLogic.CARD_FILTER_MAX ? k : -1;
        }

        private ItemStack icon(String entry) {
            Identifier id = Identifier.tryParse(entry);
            if (id == null || entry.startsWith("@") || entry.startsWith("#")) return ItemStack.EMPTY;
            var item = BuiltInRegistries.ITEM.getOptional(id);
            if (item.isPresent() && item.get() != net.minecraft.world.item.Items.AIR) return new ItemStack(item.get());
            var fl = BuiltInRegistries.FLUID.getOptional(id);
            return fl.map(f -> new ItemStack(f.getBucket())).orElse(ItemStack.EMPTY);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            List<String> f = filter();
            int hover = slotAt(mouseX, mouseY);
            for (int k = 0; k < WeaveLogic.CARD_FILTER_MAX; k++) {
                double x = xMin() + k * SLOT;
                r.borderRect(x, yMin(), SLOT - 1, SLOT, 1, k == hover ? ListColours.hover() : ListColours.bg(), ListColours.edge());
                if (k >= f.size()) continue;
                ItemStack st = icon(f.get(k));
                if (!st.isEmpty()) r.renderItem(st, x + 1, yMin() + 1, 12);
                else {
                    String t = f.get(k).startsWith("#") ? "#" : f.get(k).startsWith("@") ? "@" : "?";
                    r.drawString(t, x + (SLOT - 1 - r.font().width(t)) / 2.0, yMin() + 3, ListColours.value(), false);
                }
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            int k = slotAt(mouseX, mouseY);
            if (k < 0) return false;
            if (k >= filter().size()) {
                say("fslot.empty.info");
                return true;
            }
            String e = filter().get(k);
            partAct("fdel", 1, m -> m.addProperty("k", k));
            say("fdel", FilterEditor.describe(e, FilterList.ITEMS));
            dev.restjack.draconicascension.ui.UiSounds.Client.click();
            return true;
        }
    }
}
