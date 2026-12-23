package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.weave.WeaveCard;
import dev.restjack.draconicascension.weave.WeaveSides;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/** The six side rows' fill, names and the greyed "can't" line; a click on a row picks it. Strips and chips lie on top. */
final class WeaveSideRows extends GuiElement<WeaveSideRows> implements BackgroundRender {
    private final WeaveView view;
    private double mx = -1, my = -1;

    WeaveSideRows(WeaveView view, @NotNull GuiParent<?> parent) {
        super(parent);
        this.view = view;
        setTooltip(() -> {
            if (footAt(mx, my) && view.threadCount() == 0) return List.of(view.tk.translate("threads.none.net", view.i("rrange"))); // #285
            int sd = rowAt(mx, my);
            return sd < 0 ? List.of() : rowTip(sd);
        });
    }

    private int rowAt(double x, double y) {
        int k = placeAt(x, y);
        if (k < 0) return -1;
        int sd = view.slotRow(k);
        return view.isRow(sd) && view.rowShown(sd) ? sd : -1;
    }

    /** #285: the mouse is on the threads line. */
    private boolean footAt(double x, double y) {
        int k = placeAt(x, y);
        return k >= 0 && view.slotRow(k) == WeaveView.HEADER;
    }

    /** The list place under the mouse, or -1. */
    private int placeAt(double x, double y) {
        int k = (int) Math.floor((y - yMin()) / WeaveView.ROW);
        return !isMouseOver() || x < xMin() || x >= xMax() || k < 0 || k >= WeaveView.SHOWN ? -1 : k;
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        mx = mouseX;
        my = mouseY;
        int hover = rowAt(mouseX, mouseY);
        view.hoverRow = hover;
        FlatButton.rounded(r, xMin() - 1, yMin() - 1, xSize() + 2, ySize() + 2, ListColours.bg(), ListColours.edge()); // #201
        for (int k = 0; k < WeaveView.SHOWN; k++) {
            int sd = view.slotRow(k);
            double y = yMin() + k * WeaveView.ROW;
            if (sd == WeaveView.HEADER) { // #189: "Threads 2/4 · up to 8 blocks"
                // #285: one line with its own room under a rule, clear of the list's bottom edge (the how-to is its tooltip)
                r.rect(xMin() + 2, y + SideRowLayout.FOOT_RULE_Y, xSize() - 4, 1, ListColours.edge());
                r.drawString(Texts.trim(r.font(), view.tk.translate("threads.head", view.threadCount(), view.i("rmax"), view.i("rrange")).getString(), (int) xSize() - 8),
                        xMin() + 4, y + SideRowLayout.FOOT_TEXT_Y, ListColours.text(), false);
                continue;
            }
            if (sd == WeaveView.TAP_FACE) { // a Tap: the face its items and fluids use
                r.drawString(Texts.trim(r.font(), view.tapFaceText().getString(), (int) xSize() - 8), xMin() + 4, y + 1, ListColours.text(), false);
                if (view.type != WeaveView.REDSTONE) r.drawString(Texts.trim(r.font(), view.tk.translate("tap.face.pick").getString(), (int) xSize() - 8),
                        xMin() + 4, y + 10, ListColours.dim(), false);
                continue;
            }
            if (!view.isRow(sd)) continue;
            boolean picked = sd == view.side, shown = view.rowShown(sd), gone = view.threadGone(sd);
            if (picked) {
                r.rect(xMin(), y, xSize(), WeaveView.ROW, ListColours.picked());
                r.rect(xMin(), y, 2, WeaveView.ROW, ListColours.pickedBar());
            } else if (sd == hover) r.rect(xMin(), y, xSize(), WeaveView.ROW, ListColours.hover());
            int text = picked ? ListColours.pickedText() : shown ? ListColours.text() : ListColours.dim();
            int dimc = picked ? ListColours.pickedDim() : ListColours.dim();
            if (view.thread(sd)) { // #189: "Furnace" over "top · 6 blocks"; red when its block is gone or replaced
                r.drawString(Texts.trim(r.font(), view.rowName(sd).getString(), WeaveView.STRIP_X - 6), xMin() + 4, y + 1, gone ? 0xFFE04040 : text, false);
                r.drawString(Texts.trim(r.font(), view.threadWhere(sd).getString(), WeaveView.STRIP_X - 6), xMin() + 4, y + 10, dimc, false);
            } else if (shown && !view.can(sd, view.type)) {
                // one line: the side, then why it can't ("Empty", "Grass Block · no items"), both centred in the row
                // #324: a line too long for the row ("Redstone Lamp · no items" in the pixel font) wraps: the block over "no items"
                r.drawString(WeaveCard.targetName(sd).getString(), xMin() + 4, y + 5, text, false);
                int room = WeaveIoLayout.cantRoom();
                String line = view.shortCant(sd, view.type).getString();
                if (SideRowLayout.cantLines(r.font().width(line), room, WeaveView.gs(view.sideObj(sd), "b").isEmpty()) == 1)
                    r.drawString(Texts.trim(r.font(), line, room), xMin() + WeaveView.STRIP_X, y + 5, dimc, false);
                else {
                    // #350: a long name drops its first words ("Compact Energy Core"); the row tooltip has it in full
                    r.drawString(SideRowLayout.cantName(view.blockName(view.sideObj(sd)).getString(), room, r.font()::width), xMin() + WeaveView.STRIP_X,
                            y + SideRowLayout.TOP_Y, dimc, false);
                    r.drawString(Texts.trim(r.font(), view.tk.translate("row.no_type.under", view.typeWord(view.type)).getString(), room), xMin() + WeaveView.STRIP_X,
                            y + SideRowLayout.UNDER_Y, dimc, false);
                }
            } else if (SideRowLayout.lines(false, view.type == WeaveView.REDSTONE, true, WeaveView.gs(view.sideObj(sd), "b").isEmpty()) == 1) {
                // #289: one line on every Redstone row, picked or not (the block is in the row tooltip and the line
                // under the list); #194: an empty side reads "Empty" on one line (under the strip on Redstone)
                r.drawString(WeaveCard.targetName(sd).getString(), xMin() + 4, y + SideRowLayout.ONE_Y, text, false);
                if (view.type != WeaveView.REDSTONE) r.drawString(view.tk.translate("row.empty").getString(), xMin() + WeaveView.STRIP_X, y + SideRowLayout.ONE_Y, dimc, false);
            } else {
                r.drawString(WeaveCard.targetName(sd).getString(), xMin() + 4, y + SideRowLayout.TOP_Y, text, false);
                r.drawString(Texts.trim(r.font(), view.blockName(view.sideObj(sd)).getString(), WeaveView.STRIP_X - 6), xMin() + 4, y + SideRowLayout.UNDER_Y, dimc, false);
            }
        }
        int n = view.rows().size();
        if (n > WeaveView.SHOWN) { // #201: a rounded thumb inside the list, only when it scrolls; darker under the mouse
            double h = Math.max(10, ySize() * WeaveView.SHOWN / (double) n), top = yMin() + 1 + (ySize() - 2 - h) * view.scroll / (double) (n - WeaveView.SHOWN);
            boolean over = isMouseOver() && mouseX >= xMax() - 6;
            FlatButton.rounded(r, xMax() - 5, top, 4, h, over ? ListColours.text() : ListColours.dim(), 0);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int sd = rowAt(mouseX, mouseY);
        if (sd < 0) return false;
        view.side = sd;
        view.popups.closePopups();
        UiSounds.Client.click();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!isMouseOver() || view.rows().size() <= WeaveView.SHOWN) return false;
        view.scroll += scrollY > 0 ? -1 : 1;
        view.popups.closePopups();
        return true;
    }

    private List<Component> rowTip(int sd) {
        Component head = view.thread(sd) ? view.tk.translate("head.thread2", view.blockName(view.sideObj(sd)), view.threadWhere(sd))
                : Component.empty().append(WeaveCard.targetName(sd)).append(" · ").append(view.blockName(view.sideObj(sd)));
        List<Component> t = new ArrayList<>(List.of(head));
        if (view.threadGone(sd)) t.add(view.tk.translate("thread.gone").withStyle(ChatFormatting.RED));
        if (!view.can(sd, view.type)) t.add(view.cantText(sd, view.type).copy().withStyle(ChatFormatting.GRAY));
        else {
            int m = view.mode(sd, view.type);
            if (m == WeaveSides.OFF) t.add(view.tk.translate("row.off", WeaveCard.typeName(view.type)).withStyle(ChatFormatting.GRAY));
            for (int d = 0; d < 2; d++) {
                if (!WeaveSides.has(m, d)) continue;
                JsonObject o = view.dir(sd, view.type, d);
                t.add(Component.empty().append(view.dirWord(d)).append(" ").append(view.colourLabel(WeaveView.gi(o, "c"))).withStyle(GadgetView.value()));
            }
        }
        t.addAll(GadgetView.hints(KeyHints.of().click(WeaveView.HK + "hint.pick_side")));
        return t;
    }
}
