package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.weave.WeaveGates;
import dev.restjack.draconicascension.weave.WeaveLogicCardItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * #670: the I/O's Logic view (side column, in the view's place like the Network view): its logic slots, one row per
 * card. A row has the gate, input A, input B (when the gate has one), the output colour, the number (Timer period,
 * Counter target, Compare op and value) and Take; under them what the card reads and gives now. A click steps a part
 * forward, a right-click back (Shift: the number by 10). Cards go in with a right-click on the I/O.
 */
final class WeaveLogicView extends GuiElement<WeaveLogicView> implements BackgroundRender {
    private final WeaveView view;
    static final int HEAD = 11, ROW = 22;
    /** A row's parts, left to right; their x and width from the row's left edge. */
    enum Part { GATE, A, B, OUT, OP, NUM, TAKE }
    private static final int GATE_X = 3, GATE_W = 52, A_X = 60, B_X = 82, ARROW_X = 101, OUT_X = 110, CHIP_W = 18,
            OP_X = 134, OP_W = 20, NUM_X = 156, NUM_W = 62, TAKE_W = 36;
    private double mx = -1, my = -1;
    private int scroll;

    WeaveLogicView(WeaveView view, @NotNull GuiParent<?> parent) {
        super(parent);
        this.view = view;
        setTooltip(this::tip);
    }

    private JsonArray cards() {
        return view.s.has("lg") ? view.s.getAsJsonArray("lg") : new JsonArray();
    }

    private int rows() {
        return (int) ((ySize() - HEAD - 2) / ROW);
    }

    private record Hit(int card, Part part) {}

    private Hit hit(double x, double y) {
        if (!isMouseOver()) return null;
        int k = (int) Math.floor((y - yMin() - HEAD - 1) / ROW);
        JsonArray l = cards();
        if (k < 0 || k >= rows() || k + scroll >= l.size()) return null;
        int card = k + scroll;
        double ry = y - (yMin() + HEAD + 1 + k * ROW), rx = x - xMin();
        if (ry > 12) return new Hit(card, null);
        WeaveGates.Gate g = gate(l.get(card).getAsJsonObject());
        if (rx >= GATE_X && rx < GATE_X + GATE_W) return new Hit(card, Part.GATE);
        if (rx >= A_X && rx < A_X + CHIP_W) return new Hit(card, Part.A);
        if (g.usesB() && rx >= B_X && rx < B_X + CHIP_W) return new Hit(card, Part.B);
        if (rx >= OUT_X && rx < OUT_X + CHIP_W) return new Hit(card, Part.OUT);
        if (g == WeaveGates.Gate.COMPARE && rx >= OP_X && rx < OP_X + OP_W) return new Hit(card, Part.OP);
        if (g.hasNumber() && rx >= NUM_X && rx < NUM_X + NUM_W && !(g == WeaveGates.Gate.COMPARE && WeaveView.gi(l.get(card).getAsJsonObject(), "b") >= 0))
            return new Hit(card, Part.NUM);
        if (rx >= xSize() - 3 - TAKE_W && rx < xSize() - 3) return new Hit(card, Part.TAKE);
        return new Hit(card, null);
    }

    private static WeaveGates.Gate gate(JsonObject c) {
        return WeaveGates.Gate.byId(c.has("g") ? c.get("g").getAsString() : "and");
    }

    private static WeaveGates.Settings settings(JsonObject c) {
        return new WeaveGates.Settings(gate(c), WeaveView.gi(c, "a"), WeaveView.gi(c, "b"), WeaveView.gi(c, "o"), WeaveView.gi(c, "n"), WeaveView.gi(c, "op"));
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        mx = mouseX;
        my = mouseY;
        double x0 = xMin(), w = xSize();
        FlatButton.rounded(r, x0, yMin(), w, ySize(), ListColours.bg(), ListColours.edge());
        JsonArray l = cards();
        int slots = view.i("gslots");
        String head = view.tk.translate("logic.head", l.size(), slots).getString();
        r.drawString(Texts.trim(r.font(), head, (int) w / 2), x0 + 3, yMin() + 2, ListColours.dim(), false);
        Component right = !view.b("gon") ? view.tk.translate("logic.switched_off") : view.tk.translate("logic.add");
        String rs = Texts.trim(r.font(), right.getString(), (int) w / 2 - 6);
        r.drawString(rs, x0 + w - 3 - r.font().width(rs), yMin() + 2, view.b("gon") ? ListColours.dim() : 0xFFE04040, false);
        scroll = Math.clamp(scroll, 0, Math.max(0, l.size() - rows()));
        if (l.isEmpty()) {
            List<net.minecraft.util.FormattedCharSequence> lines = r.font().split(view.tk.translate(slots == 0 ? "logic.no_slots" : "logic.empty"), (int) w - 8);
            for (int k = 0; k < lines.size() && yMin() + HEAD + 4 + k * 10 + 9 <= yMax(); k++)
                r.drawString(lines.get(k), (float) (x0 + 4), (float) (yMin() + HEAD + 4 + k * 10), ListColours.dim(), false);
            return;
        }
        Hit h = hit(mouseX, mouseY);
        for (int k = 0; k < rows() && k + scroll < l.size(); k++) {
            int card = k + scroll;
            JsonObject c = l.get(card).getAsJsonObject();
            WeaveGates.Settings s = settings(c);
            double y = yMin() + HEAD + 1 + k * ROW;
            if (k > 0) r.rect(x0 + 2, y - 1, w - 4, 1, ListColours.edge());
            // the gate box
            box(r, x0 + GATE_X, y + 1, GATE_W, h, card, Part.GATE, WeaveLogicCardItem.gateName(s.gate()).getString());
            chip(r, x0 + A_X, y + 1, s.a(), "A", h, card, Part.A);
            if (s.gate().usesB()) chip(r, x0 + B_X, y + 1, s.b(), "B", h, card, Part.B);
            r.drawString("→", x0 + ARROW_X, y + 2, ListColours.text(), false);
            chip(r, x0 + OUT_X, y + 1, s.out(), "", h, card, Part.OUT);
            if (s.gate() == WeaveGates.Gate.COMPARE) {
                box(r, x0 + OP_X, y + 1, OP_W, h, card, Part.OP, WeaveGates.OP_SIGNS[s.op()]);
                if (s.b() < 0) box(r, x0 + NUM_X, y + 1, NUM_W, h, card, Part.NUM, String.valueOf(s.n()));
                else r.drawString(Texts.trim(r.font(), view.tk.translate("logic.vs_b").getString(), NUM_W), x0 + NUM_X + 2, y + 2, ListColours.dim(), false);
            } else if (s.gate().hasNumber())
                box(r, x0 + NUM_X, y + 1, NUM_W, h, card, Part.NUM, s.gate() == WeaveGates.Gate.TIMER ? dev.restjack.draconicascension.ui.NumberFormat.seconds(s.n()) : view.tk.translate("logic.target", s.n()).getString());
            if (view.mayEdit()) box(r, x0 + w - 3 - TAKE_W, y + 1, TAKE_W, h, card, Part.TAKE, view.tk.translate("logic.take").getString());
            // line 2: what it reads and gives now
            int state = WeaveView.gi(c, "state");
            String now = stateText(c, s).getString();
            int colour = state >= 2 ? 0xFFE04040 : state == 1 ? 0xFFE0A030 : WeaveView.gi(c, "v") > 0 ? ListColours.value() : ListColours.dim();
            r.drawString(Texts.trim(r.font(), now, (int) w - 8), x0 + 4, y + 12, colour, false);
        }
    }

    /** A clickable box with {@code text} in it. */
    private void box(GuiRender r, double x, double y, int w, Hit h, int card, Part p, String text) {
        boolean hover = h != null && h.card == card && h.part == p;
        FlatButton.rounded(r, x, y, w, 10, hover ? ListColours.hover() : ListColours.bg(), ListColours.edge());
        String t = Texts.trim(r.font(), text, w - 4);
        r.drawString(t, x + (w - r.font().width(t)) / 2.0, y + 1, ListColours.text(), false);
    }

    /** A colour chip (a dash in it when empty), with a letter before it. */
    private void chip(GuiRender r, double x, double y, int dye, String letter, Hit h, int card, Part p) {
        boolean hover = h != null && h.card == card && h.part == p;
        if (!letter.isEmpty()) r.drawString(letter, x, y + 1, ListColours.dim(), false);
        double cx = x + 7;
        if (hover) r.rect(cx - 1, y - 1, 12, 12, ListColours.hover());
        if (dye < 0) {
            FlatButton.rounded(r, cx, y, 10, 10, ListColours.bg(), ListColours.edge());
            r.drawString("-", cx + 3, y + 1, ListColours.dim(), false);
        } else FlatButton.rounded(r, cx, y, 10, 10, 0xFF000000 | WeaveView.dyeRgb(dye), FlatButton.darker(0xFF000000 | WeaveView.dyeRgb(dye)));
    }

    /** "reads 15 and 0 · on", "count 2 of 4 · off", "next turn in 7 ticks · on", or why it does not run. */
    private Component stateText(JsonObject c, WeaveGates.Settings s) {
        int state = WeaveView.gi(c, "state");
        if (state == 3) return view.tk.translate("logic.st.switched_off");
        if (state == 2) return view.tk.translate("logic.st.capped", view.i("gcap"));
        MutableComponent out = view.tk.translate(WeaveView.gi(c, "v") > 0 ? "logic.st.on" : "logic.st.off").copy();
        Component reads = s.gate().usesB() && s.b() >= 0 ? view.tk.translate("logic.st.reads2", WeaveView.gi(c, "va"), WeaveView.gi(c, "vb"))
                : view.tk.translate("logic.st.reads", WeaveView.gi(c, "va"));
        Component mid = switch (s.gate()) {
            case COUNTER -> view.tk.translate("logic.st.count", WeaveView.gi(c, "cnt"), s.n());
            case TIMER -> WeaveView.gi(c, "next") >= 0 ? view.tk.translate("logic.st.next", dev.restjack.draconicascension.ui.NumberFormat.seconds(WeaveView.gi(c, "next"))) : view.tk.translate("logic.st.stopped");
            case LATCH -> view.tk.translate(c.has("lt") && c.get("lt").getAsBoolean() ? "logic.st.set" : "logic.st.reset");
            default -> null;
        };
        MutableComponent line = (s.gate() == WeaveGates.Gate.TIMER && s.b() < 0 ? Component.empty() : reads.copy().append(" · "));
        if (mid != null) line.append(mid).append(" · ");
        line.append(out);
        if (state == 1) line = Component.translatable("jade.draconicascension.weave.held", line); // the same words as Jade
        return line;
    }

    private List<Component> tip() {
        Hit h = hit(mx, my);
        if (h == null) return List.of();
        JsonObject c = cards().get(h.card).getAsJsonObject();
        WeaveGates.Settings s = settings(c);
        List<Component> tip = new ArrayList<>();
        if (h.part == null) {
            tip.add(WeaveLogicCardItem.describe(s).copy().withStyle(ChatFormatting.GOLD));
            tip.add(stateText(c, s));
            tip.add(Component.translatable("tooltip.draconicascension.weave_logic_card." + s.gate().id()).withStyle(ChatFormatting.GRAY));
            return tip;
        }
        KeyHints keys = view.mayEdit() ? KeyHints.cycle() : KeyHints.of();
        switch (h.part) {
            case GATE -> {
                tip.add(view.tk.translate("logic.gate"));
                tip.add(WeaveLogicCardItem.gateName(s.gate()).copy().withStyle(GadgetView.value()));
                tip.add(Component.translatable("tooltip.draconicascension.weave_logic_card." + s.gate().id()).withStyle(ChatFormatting.GRAY));
            }
            case A, B, OUT -> {
                String which = h.part == Part.A ? (s.gate() == WeaveGates.Gate.LATCH ? "set" : "a") : h.part == Part.OUT ? "out"
                        : switch (s.gate()) {
                            case TIMER -> "enable";
                            case COUNTER, LATCH -> "reset";
                            case COMPARE -> "other";
                            default -> "b";
                        };
                int dye = h.part == Part.A ? s.a() : h.part == Part.OUT ? s.out() : s.b();
                tip.add(view.tk.translate("logic.in." + which));
                tip.add((dye < 0 ? view.tk.translate("logic.none") : view.colourLabel(dye).copy()).withStyle(GadgetView.value()));
                if (dye >= 0) tip.add(view.tk.translate("channel.value", view.channel(dye)).withStyle(ChatFormatting.GRAY));
                tip.add(view.tk.translate("logic.in." + which + ".info").withStyle(ChatFormatting.GRAY));
            }
            case OP -> {
                tip.add(view.tk.translate("logic.op"));
                tip.add(Component.literal(WeaveGates.OP_SIGNS[s.op()]).withStyle(GadgetView.value()));
                tip.add(view.tk.translate("logic.op.info").withStyle(ChatFormatting.GRAY));
            }
            case NUM -> {
                String k = s.gate() == WeaveGates.Gate.TIMER ? "logic.period" : s.gate() == WeaveGates.Gate.COUNTER ? "logic.count" : "logic.value";
                tip.add(view.tk.translate(k));
                tip.add(Component.literal(String.valueOf(s.n())).withStyle(GadgetView.value()));
                tip.add(view.tk.translate(k + ".info").withStyle(ChatFormatting.GRAY));
                if (view.mayEdit()) keys = KeyHints.cycle().shiftClick(WeaveView.HK + "hint.step10");
            }
            case TAKE -> {
                tip.add(view.tk.translate("logic.take"));
                tip.add(view.tk.translate("logic.take.info").withStyle(ChatFormatting.GRAY));
                keys = KeyHints.of();
            }
        }
        return GadgetView.withHints(tip, keys);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Hit h = hit(mouseX, mouseY);
        if (h == null || h.part == null || !view.mayEdit() || !view.ready()) return h != null;
        int d = button == 1 ? -1 : 1;
        String a = switch (h.part) {
            case GATE -> "ggate";
            case A -> "ga";
            case B -> "gb";
            case OUT -> "gout";
            case OP -> "gop";
            case NUM -> "gn";
            case TAKE -> "gtake";
        };
        JsonArray all = cards();
        if (h.card < 0 || h.card >= all.size()) return true;
        JsonObject card = all.get(h.card).getAsJsonObject();
        JsonObject m = new JsonObject();
        m.addProperty("id", card.has("id") ? card.get("id").getAsInt() : -1); // #685: the card by its id, not its place
        m.addProperty("d", d);
        m.addProperty("big", GadgetView.shift());
        view.send(a, m);
        UiSounds.Client.click();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!isMouseOver()) return false;
        scroll += scrollY > 0 ? -1 : 1;
        return true;
    }

}
