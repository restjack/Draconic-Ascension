package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.gadget.client.WeaveView.Tgt;
import dev.restjack.draconicascension.ui.AnchorPopup;
import dev.restjack.draconicascension.ui.ColourStrip;
import dev.restjack.draconicascension.ui.FilterEditor;
import dev.restjack.draconicascension.ui.FilterList;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.weave.WeaveCard;
import dev.restjack.draconicascension.weave.WeaveLogic;
import dev.restjack.draconicascension.weave.WeaveSides;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The Weave screen's popups (#667: moved out of {@link WeaveView}): the Colour, Filter, Speed and More windows over a
 * row's direction ({@link WeaveView#popTgt}), with the More window's Copy / Paste.
 */
final class WeavePopups {
    private final WeaveView view;

    WeavePopups(WeaveView view) {
        this.view = view;
    }

    /** Copy / Paste in the More window: the copied direction's settings, and whether it was items / fluids or redstone. */
    private @Nullable JsonObject clip;
    private boolean clipMoves;

    final AnchorPopup colourPop = AnchorPopup.of(ColourStrip.WIDTH + 34, 14 + ColourStrip.HEIGHT + 4 + 14 + 4 + 18);
    /** #189: the colour window's Name box. */
    private String cnameText = "";
    GuiTextField cnameField;
    final AnchorPopup filterPop = AnchorPopup.of(170, 92);
    final AnchorPopup speedPop = AnchorPopup.of(222, 14 + 4 * 12 + 26);
    final AnchorPopup morePop = AnchorPopup.of(196, 14 + 4 * 16 + 4);

    private String tagText = "";
    GuiTextField tagField;

    void closePopups() {
        view.designList.listPop.close(); // #318
        colourPop.close();
        filterPop.close();
        speedPop.close();
        morePop.close();
    }

    void openColour(int sd, int dir, double x, double y) {
        if (!view.ready()) return;
        view.side = sd;
        closePopups();
        view.popTgt = new Tgt(sd, view.type, dir);
        cnameText = view.channelName(WeaveView.gi(view.data(view.popTgt), "c"));
        colourPop.openAt(x - colourPop.width() / 2.0, y - 15 - colourPop.height() - 2); // #197: above the row, off the Filter row and status
    }

    void openFilter(Tgt t, double x, double y) {
        if (!view.ready()) return;
        closePopups();
        view.popTgt = t;
        tagText = "";
        filterPop.openAt(x - 40, y - filterPop.height() - 18);
    }

    void openSpeed(Tgt t, double x, double y) {
        if (!view.ready()) return;
        closePopups();
        view.popTgt = t;
        speedPop.openAt(x - 60, y - speedPop.height() - 18);
    }

    void openMore(Tgt t, double x, double y) {
        if (!view.ready()) return;
        closePopups();
        view.popTgt = t;
        morePop.openAt(x, y - morePop.height() - 18);
    }

    /** The four popups on the screen's root ({@link WeaveView#windows}). */
    void attach(GuiElement<?> root) {
        colourWindow(colourPop.attach(view.tk, root, () -> popTitle("colour.title")));
        filterWindow(filterPop.attach(view.tk, root, () -> popTitle("filter.title")));
        speedWindow(speedPop.attach(view.tk, root, () -> popTitle("speed.title")));
        moreWindow(morePop.attach(view.tk, root, () -> popTitle("more.title")));
    }

    /** "North · In", "Furnace · In" (a thread). */
    private Component popTitle(String key) {
        Tgt t = view.popTgt;
        if (t == null) return Component.empty();
        return view.tk.translate(key, view.tk.translate("where", view.rowName(t.row()), view.dirName(t.dir())));
    }

    private void colourWindow(GuiElement<?> box) {
        ColourStrip strip = new ColourStrip(box, WeaveLogic.ORDER, WeaveView::dyeRgb, () -> WeaveView.gi(view.data(view.popTgt), "c"), view::usedOnNet,
                dye -> WeaveLogic.slotOf(dye) >= view.i("cols"), this::pickColour, view::swatchTip);
        view.place(strip, box, 5, 14, ColourStrip.WIDTH, ColourStrip.HEIGHT);
        GuiButton same = FlatButton.create(box, () -> view.tk.translate("colour.same")).setTooltip(view::sameTip).onPress(() -> {
            int c = view.sameAsLinked();
            if (c >= 0) pickColour(c);
        });
        view.place(same, box, 5, 14 + ColourStrip.HEIGHT + 4, 80, 14);
        view.place(view.label(box, () -> view.tk.translate("colour.used"), Align.LEFT).setTextColour(() -> GadgetView.dim()).setTooltip(() -> List.of(view.tk.translate("colour.used.info"))),
                box, 89, 14 + ColourStrip.HEIGHT + 7, colourPop.width() - 93, 9);
        // #189: name the colour ("Raw ore"): every crystal on the network shows it on chips' tooltips, the status line and the Binder's messages
        int ny = 14 + ColourStrip.HEIGHT + 4 + 14 + 4;
        var tf = FlatButton.field(view.tk, box, null);
        view.place(tf.container(), box, 5, ny, colourPop.width() - 46, 14);
        tf.container().setTooltip(() -> List.of(view.tk.translate("colour.name"), view.tk.translate("colour.name.info").withStyle(ChatFormatting.GRAY)));
        cnameField = tf.field().setMaxLength(32).setEnterPressed(this::nameThisColour);
        cnameField.setTextState(TextState.create(() -> cnameText, v -> cnameText = v));
        view.place(FlatButton.create(box, () -> view.tk.translate("colour.name.set")).setTooltip(() -> List.of(view.tk.translate("colour.name"),
                view.tk.translate("colour.name.info").withStyle(ChatFormatting.GRAY))).onPress(this::nameThisColour), box, colourPop.width() - 38, ny, 33, 14);
    }

    /** #189: the Name box's text as the open colour's name on the network (empty: no name). */
    private void nameThisColour() {
        JsonObject d = view.data(view.popTgt);
        if (d == null || !view.mayEdit()) return;
        JsonObject m = new JsonObject();
        m.addProperty("v", cnameText.strip());
        m.addProperty("i", WeaveView.gi(d, "c"));
        view.send("cname", m);
        if (cnameField != null) cnameField.setFocus(false);
    }

    private void pickColour(int dye) {
        Tgt t = view.popTgt;
        colourPop.close();
        if (t == null) return;
        view.sendTo(t, "col", m -> m.addProperty("c", dye));
    }

    private void filterWindow(GuiElement<?> box) {
        List<Supplier<Component>> words = List.of(() -> view.tk.translate("fmo.1"), () -> view.tk.translate("fmo.2"), () -> view.tk.translate("fmo.0"));
        int[] codes = {1, 2, 0};
        SegmentStrip mode = new SegmentStrip(box, words, () -> {
            int m = WeaveView.gi(view.data(view.popTgt), "fmo");
            return m == 1 ? 0 : m == 2 ? 1 : 2;
        }, k -> view.sendTo(view.popTgt, "fmo", m -> m.addProperty("v", codes[k])), k -> List.of(view.tk.translate("fmo." + codes[k]),
                view.tk.translate("fmo." + codes[k] + ".info").withStyle(ChatFormatting.GRAY)));
        view.place(mode, box, 5, 14, 96, 12);
        view.place(new WeaveFilterSlots(view, box), box, 5, 30, 9 * 14, 14);
        view.place(view.label(box, view::filterLine, Align.LEFT).setTextColour(() -> GadgetView.dim()), box, 5, 47, filterPop.width() - 10, 9);
        var tf = FlatButton.field(view.tk, box, null);
        view.place(tf.container(), box, 5, 58, filterPop.width() - 40, 14);
        tf.container().setTooltip(() -> FilterEditor.typeTip(FilterList.ITEMS));
        tagField = tf.field().setMaxLength(64).setEnterPressed(this::addTag);
        tagField.setTextState(TextState.create(() -> tagText, v -> tagText = v));
        view.place(FlatButton.create(box, () -> view.tk.translate("filter.add")).setTooltip(() -> List.of(view.tk.translate("filter.add"),
                view.tk.translate("filter.add.info").withStyle(ChatFormatting.GRAY))).onPress(this::addTag), box, filterPop.width() - 33, 58, 28, 14);
        GuiButton held = FlatButton.create(box, () -> view.tk.translate("filter.held")).setTooltip(view::heldTip)
                .onPress(view::addHeld, GuiButton.LEFT_CLICK).onPress(view::nextHeld, GuiButton.RIGHT_CLICK);
        view.place(held, box, 5, 75, 40, 14);
        view.place(view.label(box, () -> view.tk.translate("filter.hint"), Align.LEFT).setTextColour(() -> GadgetView.dim()), box, 48, 78, filterPop.width() - 52, 9);
    }

    private void addTag() {
        String e = tagText.strip();
        if (e.isEmpty() || view.popTgt == null) return;
        var parsed = FilterList.parse(e, FilterList.ITEMS);
        if (!parsed.ok()) {
            view.say(Component.translatable(parsed.problem().key()));
            return;
        }
        view.sendTo(view.popTgt, "fadd", m -> m.addProperty("v", parsed.entry()));
        tagText = "";
        if (tagField != null) tagField.setFocus(false);
    }

    private void speedWindow(GuiElement<?> box) {
        view.place(new WeaveSpeedList(view, box), box, 3, 14, speedPop.width() - 6, 4 * 12);
        view.place(view.label(box, () -> view.tk.translate("speed.note1"), Align.LEFT).setTextColour(() -> GadgetView.dim()), box, 5, 14 + 4 * 12 + 3, speedPop.width() - 10, 9);
        view.place(view.label(box, () -> view.tk.translate("speed.note2"), Align.LEFT).setTextColour(() -> GadgetView.dim()), box, 5, 14 + 4 * 12 + 13, speedPop.width() - 10, 9);
    }

    private void moreWindow(GuiElement<?> box) {
        Supplier<Boolean> mv = () -> view.popTgt != null && view.moves(view.popTgt);
        Supplier<Boolean> red = () -> view.popTgt != null && !view.moves(view.popTgt);
        // items and fluids: Priority, Order, Face, Keep (an Out direction) and its Stock amount
        int y = 16;
        view.place(view.label(box, () -> view.tk.translate("opt.pr"), Align.LEFT).setEnabled(mv), box, 5, y + 3, 50, 9);
        GuiButton minus = FlatButton.create(box, () -> dev.restjack.draconicascension.ui.UiFont.pixel("-"))
                .setTooltip(() -> List.of(view.tk.translate("opt.pr"), view.tk.translate("opt.pr.down").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> view.sendTo(view.popTgt, "pr", m -> m.addProperty("v", Math.max(-9, WeaveView.gi(view.data(view.popTgt), "pr") - 1))));
        view.place(minus, box, 58, y, 14, 14).setEnabled(mv);
        view.place(view.label(box, () -> Component.literal(String.valueOf(WeaveView.gi(view.data(view.popTgt), "pr"))), Align.CENTER).setEnabled(mv), box, 72, y + 3, 18, 9);
        GuiButton plus = FlatButton.create(box, () -> dev.restjack.draconicascension.ui.UiFont.pixel("+"))
                .setTooltip(() -> List.of(view.tk.translate("opt.pr"), view.tk.translate("opt.pr.up").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> view.sendTo(view.popTgt, "pr", m -> m.addProperty("v", Math.min(9, WeaveView.gi(view.data(view.popTgt), "pr") + 1))));
        view.place(plus, box, 90, y, 14, 14).setEnabled(mv);
        view.place(view.label(box, () -> view.tk.translate("more.pr.hint"), Align.LEFT).setTextColour(() -> GadgetView.dim()).setEnabled(mv), box, 108, y + 3, 84, 9);
        y += 16;
        view.place(view.label(box, () -> view.tk.translate("more.order"), Align.LEFT).setEnabled(mv), box, 5, y + 3, 50, 9);
        SegmentStrip order = new SegmentStrip(box, List.of(() -> view.tk.translate("order.nearest"), () -> view.tk.translate("order.turns")),
                () -> WeaveView.gb(view.data(view.popTgt), "rr") ? 1 : 0, k -> view.sendTo(view.popTgt, "rr", m -> m.addProperty("v", k == 1)),
                k -> List.of(view.tk.translate(k == 0 ? "order.nearest" : "order.turns"), view.tk.translate(k == 0 ? "order.nearest.info" : "order.turns.info")
                        .withStyle(ChatFormatting.GRAY)));
        view.place(order, box, 58, y + 1, 110, 12).setEnabled(mv);
        y += 16;
        view.place(view.label(box, () -> view.tk.translate("opt.face"), Align.LEFT).setEnabled(mv), box, 5, y + 3, 50, 9);
        GuiButton face = FlatButton.create(box, this::faceText).setTooltip(this::faceTip)
                .onPress(() -> stepFace(1), GuiButton.LEFT_CLICK).onPress(() -> stepFace(-1), GuiButton.RIGHT_CLICK);
        view.place(face, box, 58, y, 64, 14).setEnabled(mv);
        GuiButton copy = FlatButton.create(box, () -> view.tk.translate("more.copy")).setTooltip(() -> List.of(view.tk.translate("more.copy"),
                view.tk.translate("more.copy.info").withStyle(ChatFormatting.GRAY))).onPress(this::copyDir);
        view.place(copy, box, 126, y, 32, 14).setEnabled(() -> view.popTgt != null);
        GuiButton paste = FlatButton.create(box, () -> view.tk.translate("more.paste")).setTooltip(this::pasteTip).onPress(this::pasteDir);
        view.place(paste, box, 160, y, 32, 14).setEnabled(() -> view.popTgt != null && clip != null && clipMoves == view.moves(view.popTgt));
        y += 16;
        // Keep (Stock) on an Out direction, and its amount
        GuiButton keep = FlatButton.create(box, () -> view.tk.translate(WeaveView.gb(view.data(view.popTgt), "keep") ? "keep.on" : "keep.off"))
                .setTooltip(() -> List.of(view.tk.translate("opt.keep"), view.tk.translate("opt.keep.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> view.sendTo(view.popTgt, "keep", null));
        view.place(keep, box, 5, y, 50, 14).setEnabled(() -> mv.get() && view.popTgt.dir() == WeaveSides.OUT && view.popTgt.type() != WeaveView.ENERGY); // #81: no Stock for energy
        GuiButton sk = FlatButton.create(box, view::stockText)
                .setTooltip(() -> view.withHints(List.of(view.tk.translate(popFluid() ? "opt.sk.fluid" : "opt.sk"), view.tk.translate(popFluid() ? "opt.sk.fluid.info" : "opt.sk.info")
                        .withStyle(ChatFormatting.GRAY)), KeyHints.of().click(WeaveView.HK + "hint.up").rightClick(WeaveView.HK + "hint.down").shiftClick(KeyHints.STEPS, 10)))
                .onPress(() -> view.sendTo(view.popTgt, "sk", m -> m.addProperty("big", GadgetView.shift())), GuiButton.LEFT_CLICK)
                .onPress(() -> view.sendTo(view.popTgt, "sk", m -> {
                    m.addProperty("d", -1);
                    m.addProperty("big", GadgetView.shift());
                }), GuiButton.RIGHT_CLICK);
        view.place(sk, box, 58, y, 64, 14).setEnabled(() -> mv.get() && WeaveView.gb(view.data(view.popTgt), "keep"));

        // redstone Out: Threshold, Toggle, Pulse, Delay
        String[] nums = {"th", "pu", "de"};
        for (int n = 0; n < 3; n++) {
            String k = nums[n];
            GuiButton b = FlatButton.create(box, () -> view.numText(k)).setTooltip(() -> view.optTip(k))
                    .onPress(() -> view.sendTo(view.popTgt, k, m -> m.addProperty("big", GadgetView.shift())), GuiButton.LEFT_CLICK)
                    .onPress(() -> view.sendTo(view.popTgt, k, m -> m.addProperty("d", -1)), GuiButton.RIGHT_CLICK);
            view.place(b, box, 5 + n * 62, 16, 60, 14).setEnabled(red);
        }
        GuiButton tog = FlatButton.create(box, () -> view.tk.translate(WeaveView.gb(view.data(view.popTgt), "tog") ? "tog.on" : "tog.off"))
                .setTooltip(() -> view.optTip("tog")).onPress(() -> view.sendTo(view.popTgt, "tog", null));
        view.place(tog, box, 5, 32, 60, 14).setEnabled(red);
        GuiButton rcopy = FlatButton.create(box, () -> view.tk.translate("more.copy")).setTooltip(() -> List.of(view.tk.translate("more.copy"),
                view.tk.translate("more.copy.info").withStyle(ChatFormatting.GRAY))).onPress(this::copyDir);
        view.place(rcopy, box, 126, 48, 32, 14).setEnabled(red);
        GuiButton rpaste = FlatButton.create(box, () -> view.tk.translate("more.paste")).setTooltip(this::pasteTip).onPress(this::pasteDir);
        view.place(rpaste, box, 160, 48, 32, 14).setEnabled(() -> red.get() && clip != null && !clipMoves);
    }

    boolean popFluid() {
        Tgt t = view.popTgt;
        if (t == null) return false;
        return t.type() == WeaveView.FLUIDS;
    }

    private void copyDir() {
        JsonObject d = view.data(view.popTgt);
        if (d == null) return;
        clip = new JsonObject();
        clipMoves = view.moves(view.popTgt);
        for (String k : new String[]{"fmo", "pr", "rr", "sp", "inv", "pw"}) if (d.has(k)) clip.add(k, d.get(k));
        if (d.has("fl")) clip.add("fl", d.get("fl").deepCopy());
    }

    private void pasteDir() {
        if (clip == null || view.popTgt == null) return;
        JsonObject p = clip.deepCopy();
        view.sendTo(view.popTgt, "paste", m -> m.add("p", p));
    }

    private List<Component> pasteTip() {
        List<Component> t = new ArrayList<>(List.of(view.tk.translate("more.paste")));
        t.add(view.tk.translate(clip == null ? "more.paste.empty" : "more.paste.info").withStyle(ChatFormatting.GRAY));
        return t;
    }

    private void stepFace(int d) {
        Tgt t = view.popTgt;
        JsonObject o = t == null ? null : view.typeObj(t.row(), t.type());
        if (o == null) return;
        int k = Math.floorMod(WeaveView.gi(o, "face") + d, 6);
        view.sendTo(t, "face", m -> m.addProperty("k", k));
    }

    private Component faceText() {
        Tgt t = view.popTgt;
        JsonObject o = t == null ? null : view.typeObj(t.row(), t.type());
        if (o == null) return Component.empty();
        int f = WeaveView.gi(o, "face");
        if (t.thread() ? f == WeaveView.gi(view.sideObj(t.row()), "fc") : f == Direction.values()[t.row()].getOpposite().ordinal()) return view.tk.translate(t.thread() ? "face.clicked" : "face.touching");
        return WeaveCard.targetName(f);
    }

    private List<Component> faceTip() {
        return view.withHints(List.of(view.tk.translate("opt.face"), faceText().copy().withStyle(GadgetView.value()),
                view.tk.translate("opt.face.both").withStyle(ChatFormatting.GRAY)), KeyHints.cycle());
    }
}
