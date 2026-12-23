package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.weave.WeaveCard;
import dev.restjack.draconicascension.weave.WeaveLogic;
import dev.restjack.draconicascension.weave.WeaveSides;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Network view: the colours in use (left; click one to name it) and the threads (right, #189; click one to pick it in the list). */
final class WeaveNetView extends GuiElement<WeaveNetView> implements BackgroundRender {
    private final WeaveView view;
    static final int ROW_C = 10, ROW_K = 12, HEAD = 11;
    private double mx = -1, my = -1;
    private int scrollC, scrollK;

    WeaveNetView(WeaveView view, @NotNull GuiParent<?> parent) {
        super(parent);
        this.view = view;
        setTooltip(() -> {
            int c = colourAt(mx, my);
            if (c >= 0) return channelTip(c);
            int k = threadAtMouse(mx, my);
            if (k >= 0) {
                JsonObject o = view.sideObj(6 + k);
                return view.withHints(List.of(view.tk.translate("head.thread2", view.blockName(o), view.threadWhere(6 + k)),
                        Component.literal(WeaveView.gs(o, "p")).withStyle(ChatFormatting.DARK_GRAY)), KeyHints.of().click(WeaveView.HK + "hint.edit_thread"));
            }
            return List.of();
        });
    }

    private double half() {
        return Math.floor((xSize() - 4) / 2);
    }

    /** The colours with any end on the network, in channel order. */
    private List<Integer> colours() {
        List<Integer> l = new ArrayList<>();
        for (int dye : WeaveLogic.ORDER) if (view.usedOnNet(dye) || view.channel(dye) > 0 || !view.channelName(dye).isEmpty()) l.add(dye);
        return l;
    }

    private int rowsC() {
        return (int) ((ySize() - HEAD - 2) / ROW_C);
    }

    private int rowsK() {
        return (int) ((ySize() - HEAD - 2) / ROW_K);
    }

    private int colourAt(double x, double y) {
        if (!isMouseOver() || x < xMin() || x >= xMin() + half()) return -1;
        int k = (int) Math.floor((y - yMin() - HEAD - 1) / ROW_C);
        List<Integer> l = colours();
        return k >= 0 && k < rowsC() && k + scrollC < l.size() ? l.get(k + scrollC) : -1;
    }

    private int threadAtMouse(double x, double y) {
        double x0 = xMin() + half() + 4;
        if (!isMouseOver() || x < x0 || x >= xMax()) return -1;
        int k = (int) Math.floor((y - yMin() - HEAD - 1) / ROW_K);
        return k >= 0 && k < rowsK() && k + scrollK < view.threadCount() ? k + scrollK : -1;
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        mx = mouseX;
        my = mouseY;
        double hw = half(), x0 = xMin(), x1 = xMin() + hw + 4;
        FlatButton.rounded(r, x0, yMin(), hw, ySize(), ListColours.bg(), ListColours.edge()); // #201
        FlatButton.rounded(r, x1, yMin(), hw, ySize(), ListColours.bg(), ListColours.edge());
        r.drawString(Texts.trim(r.font(), view.tk.translate("net.colours").getString(), (int) hw - 6), x0 + 3, yMin() + 2, ListColours.dim(), false);
        r.drawString(Texts.trim(r.font(), view.tk.translate("net.threads", view.threadCount(), view.i("rmax")).getString(), (int) hw - 6), x1 + 3, yMin() + 2, ListColours.dim(), false);
        // colours
        List<Integer> cols = colours();
        scrollC = Math.clamp(scrollC, 0, Math.max(0, cols.size() - rowsC()));
        int hc = colourAt(mouseX, mouseY);
        if (cols.isEmpty()) wrap(r, view.tk.translate("net.none").getString(), x0 + 3, yMin() + HEAD + 2, (int) hw - 6);
        for (int k = 0; k < rowsC() && k + scrollC < cols.size(); k++) {
            int dye = cols.get(k + scrollC);
            double y = yMin() + HEAD + 1 + k * ROW_C;
            boolean picked = dye == view.naming;
            if (picked) {
                r.rect(x0 + 1, y, hw - 2, ROW_C, ListColours.picked());
                r.rect(x0 + 1, y, 2, ROW_C, ListColours.pickedBar());
            } else if (dye == hc) r.rect(x0 + 1, y, hw - 2, ROW_C, ListColours.hover());
            FlatButton.rounded(r, x0 + 4, y + 1, 7, 7, 0xFF000000 | WeaveView.dyeRgb(dye), FlatButton.darker(0xFF000000 | WeaveView.dyeRgb(dye)));
            String v = colourUse(dye);
            int vw = r.font().width(v);
            r.drawString(v, x0 + hw - 3 - vw, y + 1, picked ? ListColours.pickedDim() : ListColours.value(), false);
            String name = view.channelName(dye).isEmpty() ? WeaveCard.colourName(dye).getString() : view.channelName(dye);
            r.drawString(Texts.trim(r.font(), name, (int) (hw - 20 - vw)), x0 + 13, y + 1, picked ? ListColours.pickedText() : ListColours.text(), false);
        }
        // #189: the threads
        int nt = view.threadCount();
        scrollK = Math.clamp(scrollK, 0, Math.max(0, nt - rowsK()));
        int hk = threadAtMouse(mouseX, mouseY);
        if (nt == 0) wrap(r, view.tk.translate("threads.none.net", view.i("rrange")).getString(), x1 + 3, yMin() + HEAD + 2, (int) hw - 6);
        for (int k = 0; k < rowsK() && k + scrollK < nt; k++) {
            int idx = k + scrollK, row = 6 + idx;
            double y = yMin() + HEAD + 1 + k * ROW_K;
            boolean picked = row == view.side;
            if (picked) {
                r.rect(x1 + 1, y, hw - 2, ROW_K, ListColours.picked());
                r.rect(x1 + 1, y, 2, ROW_K, ListColours.pickedBar());
            } else if (idx == hk) r.rect(x1 + 1, y, hw - 2, ROW_K, ListColours.hover());
            int first = -1;
            String mode = "";
            for (int t : WeaveView.TAB_ORDER) if (first < 0 && view.mode(row, t) != WeaveSides.OFF) {
                int d = WeaveSides.hasIn(view.mode(row, t)) ? WeaveSides.IN : WeaveSides.OUT;
                first = WeaveView.gi(view.dir(row, t, d), "c");
                mode = view.tk.translate("st.part", view.colourWord(first), view.tk.translate("st.type." + WeaveView.TYPE_IDS[t]), view.dirName(d).getString().toLowerCase(Locale.ROOT)).getString();
            }
            if (first >= 0) FlatButton.rounded(r, x1 + 4, y + 2, 7, 7, 0xFF000000 | WeaveView.dyeRgb(first), FlatButton.darker(0xFF000000 | WeaveView.dyeRgb(first)));
            if (mode.isEmpty()) mode = view.tk.translate("off").getString();
            int mw = Math.min(r.font().width(mode), (int) (hw / 2));
            r.drawString(Texts.trim(r.font(), mode, mw), x1 + hw - 3 - mw, y + 2, picked ? ListColours.pickedDim() : ListColours.value(), false);
            String what = view.blockName(view.sideObj(row)).getString();
            r.drawString(Texts.trim(r.font(), what, (int) (hw - 20 - mw)), x1 + 13, y + 2, view.threadGone(row) ? 0xFFE04040 : picked ? ListColours.pickedText() : ListColours.text(), false);
        }
    }

    /** Text wrapped to {@code w}, as many lines as fit (#187: the old empty text was cut off). */
    private void wrap(GuiRender r, String text, double x, double y, int w) {
        List<FormattedCharSequence> lines = r.font().split(Component.literal(text), w);
        for (int k = 0; k < lines.size() && y + k * 10 + 9 <= yMax(); k++) r.drawString(lines.get(k), (float) x, (float) (y + k * 10), ListColours.dim(), false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int c = colourAt(mouseX, mouseY);
        if (c >= 0) {
            view.nameColour(c);
            if (view.naming >= 0) view.openSettings(); // the name box is in Settings
            UiSounds.Client.click();
            return true;
        }
        int k = threadAtMouse(mouseX, mouseY);
        if (k < 0) return false;
        view.side = 6 + k; // #189: pick the thread in the list
        view.netView = false;
        view.showRow(view.side);
        view.popups.closePopups();
        UiSounds.Client.click();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!isMouseOver()) return false;
        int d = scrollY > 0 ? -1 : 1;
        if (mouseX < xMin() + half()) scrollC += d;
        else scrollK += d;
        return true;
    }

    /** "redstone 15 · items": what a colour carries on the network. */
    private String colourUse(int dye) {
        boolean red = false, item = false, fluid = false, energy = false;
        if (view.s.has("use")) for (JsonElement e : view.s.getAsJsonArray("use")) {
            JsonObject u = e.getAsJsonObject();
            if (u.get("c").getAsInt() != dye) continue;
            switch (u.get("k").getAsString()) {
                case WeaveCard.ITEM -> item = true;
                case WeaveCard.FLUID -> fluid = true;
                case WeaveCard.ENERGY -> energy = true;
                default -> red = true;
            }
        }
        List<String> l = new ArrayList<>();
        if (red) l.add(view.tk.translate("use.red", view.channel(dye)).getString());
        if (item) l.add(view.tk.translate("st.type.items").getString());
        if (fluid) l.add(view.tk.translate("st.type.fluids").getString());
        if (energy) l.add(view.tk.translate("st.type.energy").getString());
        return String.join(" · ", l);
    }
    private List<Component> channelTip(int dye) {
        List<Component> tip = new ArrayList<>(List.of(view.colourLabel(dye).copy().withStyle(ChatFormatting.GOLD)));
        if (view.channel(dye) > 0) tip.add(view.tk.translate("channel.value", view.channel(dye)).withStyle(GadgetView.value()));
        if (view.s.has("use")) for (boolean out : new boolean[]{false, true}) {
            List<Component> who = new ArrayList<>();
            for (var e : view.s.getAsJsonArray("use")) {
                JsonObject u = e.getAsJsonObject();
                if (u.get("c").getAsInt() != dye || u.get("o").getAsBoolean() != out) continue;
                String b = u.get("b").getAsString();
                MutableComponent n = b.isEmpty() ? view.tk.translate("nothing") : Component.translatable(b);
                n = view.tk.translate("use.kind", n, view.tk.translate("st.type." + switch (u.get("k").getAsString()) {
                    case WeaveCard.ITEM -> "items";
                    case WeaveCard.FLUID -> "fluids";
                    case WeaveCard.ENERGY -> "energy";
                    default -> WeaveView.TYPE_IDS[WeaveView.REDSTONE];
                }));
                if (u.get("w").getAsBoolean()) n = view.tk.translate("use.wireless", n);
                if (u.get("h").getAsBoolean()) n = view.tk.translate("use.here", n);
                who.add(n);
            }
            if (who.isEmpty()) continue;
            MutableComponent line = view.tk.translate(out ? "use.takes" : "use.sends").withStyle(out ? ChatFormatting.GOLD : ChatFormatting.AQUA);
            for (int k = 0; k < who.size() && k < 6; k++) line.append(k == 0 ? " " : ", ").append(who.get(k));
            if (who.size() > 6) line.append(view.tk.translate("use.more", who.size() - 6));
            tip.add(line);
        }
        tip.add(view.tk.translate("channel.info").withStyle(ChatFormatting.GRAY));
        tip.addAll(GadgetView.hints(KeyHints.of().click(WeaveView.HK + "hint.name_colour")));
        return tip;
    }
}
