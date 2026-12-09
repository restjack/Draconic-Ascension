package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ScreenPlaceholders;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import dev.restjack.draconicascension.ui.UiIcons;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.weave.WeaveCard;
import dev.restjack.draconicascension.weave.WeaveLogic;
import dev.restjack.draconicascension.weave.WeaveTile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Weave Relay / Weave I/O screen (#80), 298 x 206 (side column #86: comparator colour, Settings with the owner lock, Info). Top: the name field (network, or the colour picked in the channel
 * table), the comparator colour, the owner lock and the links list. Left (I/O): page 1 the six sides (what each
 * touches, Off / In / Out, colour, value, options), later pages the wireless cards; under them the picked row's
 * Invert, threshold, toggle, pulse and delay. Right: the network's colours with their strength and name, and who sends
 * and takes each one. Status box at the bottom.
 */
final class WeaveView extends GadgetView {
    private static final int W = 298, H = 206, ROWS = 6, RX = 214, ROW_Y = 46;
    private int page, sel, naming = -1; // naming: -1 = the network, else a dye id
    private String text = "";
    private boolean touched;
    private GuiTextField field;

    WeaveView(BlockPos pos) {
        super(pos, "weave");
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

    @Override
    void build(GuiElement<?> root) {
        // name field: the network, or the colour picked on the right
        place(label(root, this::nameLabel, Align.LEFT), root, 6, 17, 70, 9);
        var tf = tk.createTextField(root);
        place(tf.container(), root, 76, 14, 112, 14);
        tf.container().setTooltip(() -> List.of(nameLabel(), tk.translate("name.info").withStyle(ChatFormatting.GRAY),
                tk.translate("name.keys").withStyle(ChatFormatting.GRAY)));
        field = tf.field().setMaxLength(32).setEnterPressed(this::sendName);
        field.setTextState(TextState.create(() -> text, v -> {
            text = v;
            touched = true;
        }));
        place(iconButton(root, UiIcons.ADD.sprite(), this::sendName, () -> List.of(tk.translate("name.set"), tk.translate("name.set.info").withStyle(ChatFormatting.GRAY))),
                root, 190, 13, 16, 16);

        // #86: the comparator colour is in the side column, the owner lock in Settings
        place(iconButton(root, UiIcons.REFRESH.sprite(), () -> say("links.count", s.getAsJsonArray("lk").size()), this::linksTip), root, 214, 13, 16, 16);

        // cards
        place(label(root, this::cardsHead, Align.LEFT).setEnabled(() -> b("io")), root, 6, 34, 140, 9);
        GuiButton prev = iconButton(root, UiIcons.PREV.sprite(), () -> turn(-1), () -> List.of(tk.translate("page.prev")));
        GuiButton next = iconButton(root, UiIcons.NEXT.sprite(), () -> turn(1), () -> List.of(tk.translate("page.next")));
        prev.setEnabled(() -> pages() > 1);
        next.setEnabled(() -> pages() > 1);
        place(prev, root, 168, 30, 16, 16);
        place(next, root, 186, 30, 16, 16);
        place(label(root, () -> tk.translate("relay.what"), Align.LEFT).setEnabled(() -> !b("io")), root, 6, 46, 200, 9);
        place(label(root, () -> tk.translate("relay.what2"), Align.LEFT).setEnabled(() -> !b("io")), root, 6, 57, 200, 9);
        place(label(root, () -> tk.translate("wireless.none1"), Align.LEFT).setEnabled(this::noCardsPage), root, 6, ROW_Y + 4, 200, 9);
        place(label(root, () -> tk.translate("wireless.none2", i("rrange")), Align.LEFT).setEnabled(this::noCardsPage), root, 6, ROW_Y + 15, 200, 9);
        for (int r = 0; r < ROWS; r++) row(root, r, ROW_Y + r * 18);

        // picked Out card's options
        int oy = ROW_Y + ROWS * 18 + 2;
        place(label(root, () -> selCard() == null ? Component.empty() : targetText(selCard()), Align.LEFT).setEnabled(this::hasSel), root, 6, oy + 4, 40, 9);
        GuiButton inv = toggle(root, () -> UiIcons.INVERT.sprite(), () -> act("inv", sel, 1), () -> selCard() != null && selCard().get("inv").getAsBoolean(), this::invTip);
        place(inv, root, 46, oy, 16, 16);
        inv.setEnabled(() -> hasSel() && !selMoves() && selCard().get("on").getAsBoolean());
        GuiButton tog = toggle(root, () -> "field_crystal/red_1", () -> act("tog", sel, 1), () -> selCard() != null && selCard().get("tog").getAsBoolean(),
                () -> optTip("tog", onOff(selCard() != null && selCard().get("tog").getAsBoolean())));
        place(tog, root, 64, oy, 16, 16);
        tog.setEnabled(this::selOut);
        moverOptions(root, oy);
        String[] nums = {"th", "pu", "de"};
        for (int n = 0; n < 3; n++) {
            String k = nums[n];
            GuiButton b = tk.createFlat3DButton(root, () -> numText(k)).setTooltip(() -> optTip(k, Component.literal(numText(k).getString()).withStyle(value())))
                    .onPress(() -> act(k, sel, shift() ? 10 : 1), GuiButton.LEFT_CLICK).onPress(() -> act(k, sel, -1), GuiButton.RIGHT_CLICK);
            place(b, root, 84 + n * 40, oy + 1, 38, 14);
            b.setEnabled(this::selOut);
        }

        // channels
        place(label(root, () -> tk.translate("channels"), Align.LEFT).setTooltip(() -> List.of(tk.translate("channels"),
                tk.translate("channels.info").withStyle(ChatFormatting.GRAY), tk.translate("channels.keys").withStyle(ChatFormatting.GRAY))), root, RX, 34, 90, 9);
        for (int slot = 0; slot < WeaveLogic.COLOURS; slot++) channelRow(root, slot, 45 + slot * 8);

        statusBox(root, 6, H - 28, W - 12, this::summary, this::second);
        faceWin.attach(tk, root, facePicker(), this::say);
    }

    // ------------------------------------------------------------------ side column (#86)

    @Override
    void sideButtons(SideButtons side) {
        // I/O only: the comparator colour (Redstone output)
        side.button(icon(() -> UiIcons.REDSTONE_OUTPUT.sprite()), this::cmpTip, () -> act("cmp", 1), () -> act("cmp", -1)).setEnabled(() -> b("io"));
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

    private void row(GuiElement<?> root, int r, int y) {
        java.util.function.Supplier<Boolean> shown = () -> b("io") && card(r) != null;
        java.util.function.Supplier<Boolean> active = () -> shown.get() && card(r).get("on").getAsBoolean();
        GuiButton target = tk.createFlat3DButton(root, () -> card(r) == null ? Component.empty() : rowLabel(card(r), 72))
                .setTooltip(() -> rowTip(r, "target")).onPress(() -> auto(r));
        place(target, root, 6, y, 76, 16);
        GuiButton mode = tk.createFlat3DButton(root, () -> card(r) == null ? Component.empty() : modeText(card(r)))
                .setTooltip(() -> rowTip(r, "mode")).onPress(() -> act("mode", idx(r), 1), GuiButton.LEFT_CLICK).onPress(() -> act("mode", idx(r), -1), GuiButton.RIGHT_CLICK);
        place(mode, root, 84, y, 26, 16);
        GuiButton col = tk.createFlat3DButton(root, null).setTooltip(() -> rowTip(r, "colour"))
                .onPress(() -> act("col", idx(r), 1), GuiButton.LEFT_CLICK).onPress(() -> act("col", idx(r), -1), GuiButton.RIGHT_CLICK);
        place(col, root, 112, y, 16, 16);
        place(new GuiRectangle(col).fill(() -> card(r) == null ? 0 : 0xFF000000 | dyeRgb(card(r).get("c").getAsInt())), col, 3, 3, 10, 10);
        var val = label(root, () -> valueText(r), Align.RIGHT).setTooltip(() -> rowTip(r, "value"));
        place(val, root, 128, y + 4, 18, 9);
        GuiButton pick = toggle(root, () -> UiIcons.SETTINGS.sprite(), () -> pick(r), () -> sel == idx(r), () -> rowTip(r, "pick"));
        place(pick, root, 150, y, 16, 16);
        GuiButton take = iconButton(root, UiIcons.CLEAR.sprite(), () -> take(r), () -> rowTip(r, "take"));
        place(take, root, 168, y, 16, 16);
        place(label(root, () -> problem(r), Align.LEFT).setTooltip(() -> rowTip(r, "problem")), root, 188, y + 4, 22, 9);
        for (GuiElement<?> e : List.<GuiElement<?>>of(target, mode)) e.setEnabled(shown);
        for (GuiElement<?> e : List.<GuiElement<?>>of(col, val, pick)) e.setEnabled(active);
        take.setEnabled(() -> shown.get() && idx(r) >= 6);
    }

    private void channelRow(GuiElement<?> root, int slot, int y) {
        int dye = WeaveLogic.ORDER[slot];
        java.util.function.Supplier<Boolean> shown = () -> slot < i("cols");
        GuiButton b = tk.createFlat3DButton(root, () -> channelText(dye)).setTooltip(() -> channelTip(dye)).onPress(() -> nameColour(dye));
        place(b, root, RX, y, W - RX - 6, 8);
        b.setEnabled(shown);
        place(new GuiRectangle(b).fill(() -> 0xFF000000 | dyeRgb(dye)), b, 1, 1, 6, 6);
    }

    // ------------------------------------------------------------------ data

    /** Rows: the six sides, then the wireless cards. */
    private List<JsonObject> cards() {
        List<JsonObject> out = new ArrayList<>();
        for (var e : s.getAsJsonArray("rows")) out.add(e.getAsJsonObject());
        return out;
    }

    private boolean noCardsPage() {
        return b("io") && page > 0 && cards().size() <= 6;
    }

    private int idx(int r) {
        return page * ROWS + r;
    }

    private JsonObject card(int r) {
        List<JsonObject> c = cards();
        return idx(r) < c.size() ? c.get(idx(r)) : null;
    }

    private JsonObject selCard() {
        List<JsonObject> c = cards();
        return sel < c.size() ? c.get(sel) : null;
    }

    private boolean hasSel() {
        return b("io") && selCard() != null;
    }

    private boolean selOut() {
        return hasSel() && !selMoves() && selCard().get("on").getAsBoolean() && selCard().get("out").getAsBoolean();
    }

    // ------------------------------------------------------------------ item and fluid cards (#69)

    private static boolean moves(JsonObject c) {
        return c != null && c.has("fm");
    }

    private boolean selMoves() {
        return hasSel() && moves(selCard());
    }

    private boolean selFluid() {
        return selMoves() && selCard().get("k").getAsString().equals(WeaveCard.FLUID);
    }

    /** Under the rows, for a picked item or fluid card: its face, round-robin, priority, Stock amount and filter. */
    private void moverOptions(GuiElement<?> root, int oy) {
        GuiButton face = iconButton(root, dev.restjack.draconicascension.ui.SidesPopup.ICON, this::openFace, this::faceTip);
        place(face, root, 46, oy, 16, 16);
        face.setEnabled(this::selMoves);
        GuiButton rr = toggle(root, () -> UiIcons.REFRESH.sprite(), () -> act("rr", sel, 1), () -> selMoves() && selCard().get("rr").getAsBoolean(),
                () -> moverTip("rr", onOff(selMoves() && selCard().get("rr").getAsBoolean())));
        place(rr, root, 64, oy, 16, 16);
        rr.setEnabled(this::selMoves);
        GuiButton pr = tk.createFlat3DButton(root, () -> selMoves() ? tk.translate("pr.n", selCard().get("pr").getAsInt()) : Component.empty())
                .setTooltip(() -> moverTip("pr", Component.literal(String.valueOf(selMoves() ? selCard().get("pr").getAsInt() : 0)).withStyle(value())))
                .onPress(() -> act("pr", sel, 1), GuiButton.LEFT_CLICK).onPress(() -> act("pr", sel, -1), GuiButton.RIGHT_CLICK);
        place(pr, root, 84, oy + 1, 38, 14);
        pr.setEnabled(this::selMoves);
        GuiButton sk = tk.createFlat3DButton(root, () -> selMoves() ? stockText() : Component.empty())
                .setTooltip(() -> moverTip(selFluid() ? "sk.fluid" : "sk", stockText().copy().withStyle(value())))
                .onPress(() -> act("sk", sel, shift() ? 10 : 1), GuiButton.LEFT_CLICK).onPress(() -> act("sk", sel, shift() ? -10 : -1), GuiButton.RIGHT_CLICK);
        place(sk, root, 124, oy + 1, 38, 14);
        sk.setEnabled(() -> selMoves() && selCard().get("fm").getAsInt() == WeaveLogic.STOCK);
        GuiButton fmo = tk.createFlat3DButton(root, () -> selMoves() ? filterWord() : Component.empty()).setTooltip(this::filterTip)
                .onPress(() -> {
                    if (shift()) act("fclr", sel, 1);
                    else act("fmo", sel, 1);
                }, GuiButton.LEFT_CLICK).onPress(() -> act("fmo", sel, -1), GuiButton.RIGHT_CLICK);
        place(fmo, root, 164, oy + 1, 26, 14);
        fmo.setEnabled(this::selMoves);
        GuiButton add = iconButton(root, UiIcons.ADD.sprite(), this::addHeld, this::heldTip);
        add.onPress(this::nextHeld, GuiButton.RIGHT_CLICK);
        place(add, root, 192, oy, 16, 16);
        add.setEnabled(this::selMoves);
    }

    private Component stockText() {
        if (!selMoves()) return Component.empty();
        int n = selCard().get("sk").getAsInt();
        return tk.translate(selFluid() ? "sk.mb" : "sk.n", dev.restjack.draconicascension.ui.NumberFormat.shortNum(n));
    }

    private Component filterWord() {
        int m = selCard().get("fmo").getAsInt();
        return tk.translate("fmo." + m).withStyle(m == 0 ? ChatFormatting.GRAY : ChatFormatting.WHITE);
    }

    private List<Component> filterTip() {
        List<Component> tip = new ArrayList<>();
        tip.add(tk.translate("fmo"));
        if (!selMoves()) return tip;
        tip.add(tk.translate("fmo." + selCard().get("fmo").getAsInt() + ".info").withStyle(value()));
        JsonArray f = selCard().getAsJsonArray("fl");
        tip.add(tk.translate("fmo.count", f.size(), WeaveLogic.CARD_FILTER_MAX).withStyle(ChatFormatting.GRAY));
        for (var e : f) tip.add(Component.literal("- ").append(dev.restjack.draconicascension.ui.FilterEditor.describe(e.getAsString(),
                dev.restjack.draconicascension.ui.FilterList.ITEMS)).withStyle(ChatFormatting.WHITE));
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

    // the "+ held" button: the held item (item card) or the fluid in it (fluid card), its mod, or one of its tags
    private final dev.restjack.draconicascension.ui.FilterEditor.HeldPicker heldItems =
            new dev.restjack.draconicascension.ui.FilterEditor.HeldPicker(dev.restjack.draconicascension.ui.FilterList.ITEMS);
    private int fluidChoice;
    private String fluidHeld = "";

    private static net.minecraft.world.item.ItemStack hand() {
        var p = net.minecraft.client.Minecraft.getInstance().player;
        return p == null ? net.minecraft.world.item.ItemStack.EMPTY : p.getMainHandItem();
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
        return dev.restjack.draconicascension.ui.FilterList.choices(id, h.tags().map(t -> t.location().toString()).toList(),
                dev.restjack.draconicascension.ui.FilterList.ITEMS);
    }

    private String heldChoice() {
        if (!selFluid()) return heldItems.current(hand());
        List<String> c = fluidChoices();
        return c.isEmpty() ? null : c.get(Math.floorMod(fluidChoice, c.size()));
    }

    private void addHeld() {
        String e = heldChoice();
        if (e == null) {
            say(selFluid() ? "held.no_fluid" : "held.empty");
            return;
        }
        if (!ready() || !b("edit")) {
            say("locked", str("owner"));
            return;
        }
        JsonObject m = new JsonObject();
        m.addProperty("i", sel);
        m.addProperty("v", e);
        send("fadd", m);
        say("fadd", dev.restjack.draconicascension.ui.FilterEditor.describe(e, dev.restjack.draconicascension.ui.FilterList.ITEMS));
    }

    private void nextHeld() {
        if (selFluid()) fluidChoice++;
        else heldItems.next(hand());
        String e = heldChoice();
        say(e == null ? Component.translatable("ui.draconicascension.filter.held.empty")
                : tk.translate("held.next", dev.restjack.draconicascension.ui.FilterEditor.describe(e, dev.restjack.draconicascension.ui.FilterList.ITEMS)));
    }

    private List<Component> heldTip() {
        if (!selFluid()) return heldItems.tooltip(hand());
        List<Component> tip = new ArrayList<>(List.of(tk.translate("held.fluid")));
        String e = heldChoice();
        tip.add(e == null ? tk.translate("held.no_fluid").withStyle(ChatFormatting.RED)
                : tk.translate("held.adds", dev.restjack.draconicascension.ui.FilterEditor.describe(e, dev.restjack.draconicascension.ui.FilterList.ITEMS)).withStyle(ChatFormatting.AQUA));
        tip.addAll(hints(KeyHints.of().click(dev.restjack.draconicascension.ui.FilterEditor.HINT_ADD).rightClick(dev.restjack.draconicascension.ui.FilterEditor.HINT_NEXT)));
        return tip;
    }

    // the face a card works on (#182 step 6): the 3D view of its target block, one face picked
    private final dev.restjack.draconicascension.ui.SidesPopup faceWin = dev.restjack.draconicascension.ui.SidesPopup.create();
    private dev.restjack.draconicascension.ui.SidesPicker facePicker;

    private dev.restjack.draconicascension.ui.SidesPicker facePicker() {
        if (facePicker != null) return facePicker;
        var control = new dev.restjack.draconicascension.ui.SideControl(dev.restjack.draconicascension.ui.SideControl.Mode.OFF,
                dev.restjack.draconicascension.ui.SideControl.Mode.BOTH);
        facePicker = dev.restjack.draconicascension.ui.SidesPicker.world(control, new dev.restjack.draconicascension.ui.SidesPicker.Host() {
            @Override
            public int code(int side) {
                return selMoves() && selCard().get("face").getAsInt() == side ? 1 : 0;
            }

            @Override
            public boolean change(int side, int code, boolean back) {
                if (!selMoves() || !b("edit")) return false;
                if (code != 1) return true; // a card always has one face: pick another to move it
                selCard().addProperty("face", side);
                JsonObject m = new JsonObject();
                m.addProperty("i", sel);
                m.addProperty("k", side);
                send("face", m);
                return true;
            }

            @Override
            public void say(Component message) {
                WeaveView.this.say(message);
            }

            @Override
            public Component info(dev.restjack.draconicascension.ui.SideControl.Mode mode) {
                return tk.translate(mode == dev.restjack.draconicascension.ui.SideControl.Mode.OFF ? "face.off" : "face.on");
            }

            @Override
            public List<Component> notes() {
                return List.of(tk.translate("face.note").withStyle(ChatFormatting.GRAY));
            }

            @Override
            public MutableComponent word(dev.restjack.draconicascension.ui.SideControl.Mode mode) {
                return tk.translate(mode == dev.restjack.draconicascension.ui.SideControl.Mode.OFF ? "face.word.off" : "face.word.on");
            }
        }).at(this::selTarget, () -> selFluid() ? dev.restjack.draconicascension.ui.SidesNet.Flow.FLUID_FACES : dev.restjack.draconicascension.ui.SidesNet.Flow.ITEM_FACES);
        return facePicker;
    }

    private BlockPos selTarget() {
        return selMoves() ? new BlockPos(selCard().get("x").getAsInt(), selCard().get("y").getAsInt(), selCard().get("z").getAsInt()) : null;
    }

    private void openFace() {
        if (selMoves()) faceWin.toggle();
    }

    private List<Component> faceTip() {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("opt.face")));
        if (selMoves()) tip.add(WeaveCard.targetName(selCard().get("face").getAsInt()).copy().withStyle(value()));
        tip.add(tk.translate("opt.face.info").withStyle(ChatFormatting.GRAY));
        tip.addAll(hints(KeyHints.of().click(HK + "hint.face")));
        return tip;
    }

    /** Page 1 the sides; then the wireless cards, six a page (one page with a hint while there are none). */
    private int pages() {
        if (!b("io") || i("rmax") <= 0) return 1;
        return 1 + Math.max(1, (cards().size() - 6 + ROWS - 1) / ROWS);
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
        if (sel >= cards().size()) sel = 0;
        if (page >= pages()) page = pages() - 1;
        if (!touched && (field == null || !field.isFocused())) text = naming < 0 ? str("name") : channelName(naming);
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

    private void act(String a, int i, int d) {
        if (!ready()) return;
        if (!b("edit")) {
            say("locked", str("owner"));
            return;
        }
        if (i < 0 || i >= cards().size()) return;
        JsonObject m = new JsonObject();
        m.addProperty("i", i);
        m.addProperty("d", d < 0 ? -1 : 1);
        m.addProperty("big", Math.abs(d) >= 10);
        send(a, m);
        say(a, i < cards().size() ? targetText(cards().get(i)) : Component.literal(String.valueOf(i + 1)));
    }

    private void take(int r) {
        act("take", idx(r), 1);
    }

    /** Click a side's name: it follows the block it touches again. */
    private void auto(int r) {
        JsonObject c = card(r);
        if (c == null || idx(r) >= 6 || !c.get("set").getAsBoolean()) return;
        act("auto", idx(r), 1);
    }

    private void pick(int r) {
        sel = idx(r);
        say("picked", targetText(card(r)));
    }

    private void turn(int d) {
        page = Math.floorMod(page + d, pages());
        say("page", page + 1, pages());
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

    // ------------------------------------------------------------------ text

    private Component nameLabel() {
        return naming < 0 ? tk.translate("name.network") : tk.translate("name.colour", WeaveCard.colourName(naming));
    }

    private Component cardsHead() {
        if (page == 0) return tk.translate("sides", page + 1, pages());
        return tk.translate("cards", Math.max(0, cards().size() - 6), i("rmax"), page + 1, pages());
    }

    private Component targetText(JsonObject c) {
        if (moves(c)) return tk.translate("kind." + c.get("k").getAsString());
        return WeaveCard.targetName(c.get("tg").getAsInt());
    }

    /** The block a row touches or reads, or "nothing". */
    private Component blockName(JsonObject c) {
        String b = c.get("b").getAsString();
        return b.isEmpty() ? tk.translate("nothing") : Component.translatable(b);
    }

    /** "North: Lever", trimmed to the button. */
    private Component rowLabel(JsonObject c, int w) {
        var font = dev.restjack.draconicascension.ui.UiFont.current();
        String t = Component.empty().append(targetText(c)).append(": ").append(blockName(c)).getString();
        return Component.literal(dev.restjack.draconicascension.ui.TextTrim.trim(font::width, t, w))
                .withStyle(c.get("on").getAsBoolean() ? ChatFormatting.WHITE : ChatFormatting.GRAY);
    }

    private Component modeText(JsonObject c) {
        if (moves(c)) {
            int m = c.get("fm").getAsInt();
            return tk.translate("fm." + m).withStyle(m == WeaveLogic.IN ? ChatFormatting.AQUA : m == WeaveLogic.OUT ? ChatFormatting.GOLD : ChatFormatting.GREEN);
        }
        if (!c.get("on").getAsBoolean()) return tk.translate("off").withStyle(ChatFormatting.GRAY);
        return tk.translate(c.get("out").getAsBoolean() ? "out" : "in").withStyle(c.get("out").getAsBoolean() ? ChatFormatting.GOLD : ChatFormatting.AQUA);
    }

    private Component valueText(int r) {
        JsonObject c = card(r);
        if (c == null) return Component.empty();
        String v = moves(c) ? dev.restjack.draconicascension.ui.NumberFormat.shortNum(c.get("v").getAsInt()) : String.valueOf(c.get("v").getAsInt());
        return Component.literal(v).withStyle(c.get("v").getAsInt() > 0 ? good(true) : ChatFormatting.GRAY);
    }

    private Component problem(int r) {
        JsonObject c = card(r);
        if (c == null) return Component.empty();
        if (c.get("on").getAsBoolean() && c.get("broken").getAsBoolean()) return tk.translate("problem.short").withStyle(good(false));
        if (c.get("on").getAsBoolean() && c.get("held").getAsBoolean()) return tk.translate("held.short").withStyle(ChatFormatting.GOLD);
        return Component.empty();
    }

    private Component numText(String k) {
        JsonObject c = selCard();
        int v = c == null ? 0 : c.get(k).getAsInt();
        if (k.equals("th")) return v == 0 ? tk.translate("th.off") : tk.translate("th.n", v);
        return v == 0 ? tk.translate(k + ".off") : tk.translate(k + ".n", v);
    }

    private Component channelText(int dye) {
        String n = channelName(dye);
        MutableComponent t = Component.literal(String.format("%2d ", channel(dye))).withStyle(channel(dye) > 0 ? good(true) : ChatFormatting.GRAY);
        return Component.literal("  ").append(t).append(n.isEmpty() ? WeaveCard.colourName(dye).copy() : Component.literal(n));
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

    private List<Component> rowTip(int r, String what) {
        JsonObject c = card(r);
        List<Component> tip = new ArrayList<>();
        tip.add(tk.translate("row." + what));
        if (c != null) switch (what) {
            case "target" -> {
                tip.add(Component.empty().append(targetText(c)).append(": ").append(blockName(c)).withStyle(value()));
                if (!c.get("p").getAsString().isEmpty()) tip.add(Component.literal(c.get("p").getAsString()).withStyle(ChatFormatting.DARK_GRAY));
                if (idx(r) < 6) tip.add(tk.translate(c.get("set").getAsBoolean() ? "row.target.set" : "row.target.auto").withStyle(ChatFormatting.GRAY));
            }
            case "mode" -> {
                tip.add(modeText(c));
                if (moves(c)) tip.add(tk.translate("fm." + c.get("fm").getAsInt() + ".info").withStyle(ChatFormatting.GRAY));
            }
            case "colour" -> tip.add(WeaveCard.colourName(c.get("c").getAsInt()).copy().withStyle(value()));
            case "value" -> tip.add(Component.literal(String.valueOf(c.get("v").getAsInt())).withStyle(value()));
            case "problem" -> {
                if (c.get("broken").getAsBoolean()) tip.add(tk.translate("problem.broken").withStyle(good(false)));
                if (c.get("held").getAsBoolean()) tip.add(tk.translate("problem.held").withStyle(ChatFormatting.GOLD));
            }
            default -> {}
        }
        boolean mv = moves(c);
        if (what.equals("value") && mv) tip.set(0, tk.translate("row.value.moved"));
        tip.add(tk.translate("row." + what + (what.equals("mode") && idx(r) >= 6 ? (mv ? ".mover" : ".wireless") : (what.equals("value") || what.equals("pick")) && mv ? ".moved" : "") + ".info").withStyle(ChatFormatting.GRAY));
        if (what.equals("colour")) tip.addAll(hints(KeyHints.cycle()));
        if (what.equals("mode") && (idx(r) < 6 || mv)) tip.addAll(hints(KeyHints.cycle()));
        if (what.equals("target") && c != null && idx(r) < 6 && c.get("set").getAsBoolean()) tip.addAll(hints(KeyHints.of().click(HK + "hint.auto")));
        return tip;
    }

    private List<Component> optTip(String k, Component state) {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("opt." + k), state, tk.translate("opt." + k + ".info").withStyle(ChatFormatting.GRAY)));
        if (!k.equals("tog")) {
            KeyHints h = KeyHints.of().click(HK + "hint.up").rightClick(HK + "hint.down");
            if (!k.equals("th")) h.shiftClick(KeyHints.STEPS, 10);
            tip.addAll(hints(h));
        }
        return tip;
    }

    private List<Component> invTip() {
        return optTip("inv", onOff(selCard() != null && selCard().get("inv").getAsBoolean()));
    }

    private List<Component> cmpTip() {
        List<Component> tip = new ArrayList<>(List.of(tk.translate("cmp"), WeaveCard.colourName(i("cmp")).copy().withStyle(value()),
                tk.translate("cmp.info").withStyle(ChatFormatting.GRAY)));
        tip.addAll(hints(KeyHints.cycle()));
        return tip;
    }

    /** Lang prefix of this screen's hint effects. */
    private static final String HK = "screen.draconicascension.weave.";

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
        return List.of(title(), tk.translate(io ? "info.io" : "info.relay").withStyle(ChatFormatting.GRAY),
                tk.translate("info.numbers", i("lmax"), i("range"), i("cols")).withStyle(ChatFormatting.GRAY),
                io ? tk.translate("info.numbers.io", i("rmax"), i("rrange")).withStyle(ChatFormatting.GRAY) : Component.empty(),
                tk.translate("info.start1").withStyle(ChatFormatting.GRAY), tk.translate("info.start2").withStyle(ChatFormatting.GRAY),
                tk.translate("info.start3").withStyle(ChatFormatting.GRAY),
                tk.translate("info.owner", str("owner").isEmpty() ? "-" : str("owner")).withStyle(ChatFormatting.DARK_GRAY));
    }

    private Component summary() {
        if (!b("edit")) return dev.restjack.draconicascension.ui.StatusBox.paint(tk.translate("locked", str("owner")), dev.restjack.draconicascension.ui.StatusState.STOPPED);
        int bad = 0, held = 0, on = 0, used = 0;
        for (JsonObject c : cards()) {
            if (!c.get("on").getAsBoolean()) continue;
            used++;
            if (c.get("broken").getAsBoolean()) bad++;
            if (c.get("held").getAsBoolean()) held++;
        }
        for (int d = 0; d < 16; d++) if (channel(d) > 0) on++;
        // #80: the same line as Jade (WeaveLogic.status), in the state's colour
        int links = i("links") == 0 && b("pair") ? 1 : i("links"); // #69: an In / Out card pair in this I/O needs no link
        return dev.restjack.draconicascension.ui.StatusBox.text(WeaveLogic.status(b("io"), links, used, bad, held, on));
    }

    private Component second() {
        Component net = tk.translate("sum.net", i("links"), i("lmax"), i("net"));
        if (!b("io")) return net;
        int cardsIn = Math.max(0, cards().size() - 6);
        return Component.empty().append(net).append("  ").append(tk.translate("sum.remotes", cardsIn, i("rmax")).withStyle(value()));
    }
}
