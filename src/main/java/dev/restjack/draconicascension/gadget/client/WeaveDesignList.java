package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.AnchorPopup;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.FlatRow;
import dev.restjack.draconicascension.weave.WeaveDesignCard;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * #318: the Weave screen's Saved designs window (#667: moved out of {@link WeaveView}): the Binder's saved designs, a
 * name box with Save, Paste / Rename / Delete, To card / From card.
 */
final class WeaveDesignList {
    private final WeaveView view;

    WeaveDesignList(WeaveView view) {
        this.view = view;
    }

    /** #318: the Saved designs window: the list, a name box with Save, Paste / Rename / Delete, To card / From card. */
    final AnchorPopup listPop = AnchorPopup.of(LIST_POP_W, 14 + LIST_BOX_H + 4 + 3 * (14 + 4));
    private static final int LIST_POP_W = 204, LIST_ROW = 14, LIST_BOX_H = WeaveDesignCard.LIST_MAX * LIST_ROW + 2;

    /** The picked saved design (-1: none) and its name when picked, so a click on a list that changed does nothing. */
    private int listPick = -1;
    private String listName = "";
    private GuiTextField listField;

    JsonArray savedList() {
        return view.s.has("dl") ? view.s.getAsJsonArray("dl") : new JsonArray();
    }

    private @Nullable JsonObject savedRow(int k) {
        JsonArray l = savedList();
        return k >= 0 && k < l.size() ? l.get(k).getAsJsonObject() : null;
    }

    /** The picked row, while it still has the name it had when picked. */
    private boolean picked() {
        JsonObject r = savedRow(listPick);
        return r != null && WeaveView.gs(r, "dn").equals(listName);
    }

    /** #351, screen export only: open the Saved designs window with row {@code row} picked (-1: none), after the sample state. */
    void exportList(int row) {
        JsonObject r = savedRow(row);
        listPick = r == null ? -1 : row;
        listName = r == null ? "" : WeaveView.gs(r, "dn");
        listText = listName;
        listPop.openAt((WeaveView.W - LIST_POP_W) / 2.0, 18);
    }

    void openList() {
        if (!view.ready()) return;
        if (!view.b("bind")) {
            view.say(view.tk.translate("list.no_binder"));
            return;
        }
        view.popups.closePopups();
        listPop.openAt((WeaveView.W - LIST_POP_W) / 2.0, 18);
    }

    void listWindow(GuiElement<?> box) {
        GuiElement<?> list = view.place(FlatButton.box(box), box, 3, 14, LIST_POP_W - 6, LIST_BOX_H);
        for (int k = 0; k < WeaveDesignCard.LIST_MAX; k++) {
            int row = k;
            GuiButton r = FlatRow.create(list, () -> savedName(savedRow(row)), () -> row == listPick && picked(), () -> true)
                    .setTooltip(() -> savedTip(row)).onPress(() -> pickSaved(row));
            r.setEnabled(() -> savedRow(row) != null);
            view.place(r, list, 1, 1 + k * LIST_ROW, LIST_POP_W - 8, LIST_ROW);
        }
        view.place(view.label(list, () -> view.tk.translate("list.empty"), Align.LEFT).setTextColour(() -> GadgetView.dim()).setWrap(true).setTrim(false),
                list, 6, 4, LIST_POP_W - 18, 18).setEnabled(() -> savedList().isEmpty());
        int y = 14 + LIST_BOX_H + 4;
        var tf = FlatButton.field(view.tk, box, () -> view.tk.translate("list.name.hint"));
        view.place(tf.container(), box, 3, y, LIST_POP_W - 6 - 50, 14);
        tf.container().setTooltip(() -> List.of(view.tk.translate("list.name"), view.tk.translate("list.name.info", WeaveDesignCard.NAME_MAX).withStyle(ChatFormatting.GRAY)));
        listField = tf.field().setMaxLength(WeaveDesignCard.NAME_MAX).setEnterPressed(() -> listSend("lsave", false));
        listField.setTextState(TextState.create(() -> listText, v -> listText = v));
        view.place(button(box, "list.save", () -> true, () -> listSend("lsave", false)), box, LIST_POP_W - 51, y, 48, 14);
        y += 18;
        int bw = (LIST_POP_W - 6 - 4) / 3;
        view.place(button(box, "list.paste", this::picked, () -> listSend("lpaste", true)), box, 3, y, bw, 14);
        view.place(button(box, "list.rename", this::picked, () -> listSend("lren", true)), box, 3 + bw + 2, y, bw, 14);
        view.place(button(box, "list.delete", this::picked, () -> listSend("ldel", true)), box, 3 + 2 * (bw + 2), y, LIST_POP_W - 6 - 2 * (bw + 2), 14);
        y += 18;
        int cw = (LIST_POP_W - 6 - 2) / 2;
        view.place(button(box, "list.to_card", () -> picked() && view.b("cb"), () -> listSend("lcard", true)), box, 3, y, cw, 14);
        view.place(button(box, "list.from_card", () -> view.b("cw"), () -> listSend("lfrom", false)), box, 3 + cw + 2, y, LIST_POP_W - 6 - cw - 2, 14);
    }

    /** The name box's text in the Saved designs window. */
    private String listText = "";

    /** A window button with its name, what it does and (greyed) why it can't. */
    GuiButton button(GuiElement<?> box, String key, Supplier<Boolean> can, Runnable press) {
        return FlatButton.create(box, () -> view.tk.translate(key)).onPress(() -> {
            if (can.get()) press.run();
            else view.say(view.tk.translate(key + ".cant"));
        }).setTooltip(() -> {
            List<Component> t = new ArrayList<>(List.of(view.tk.translate(key), view.tk.translate(key + ".info").withStyle(ChatFormatting.GRAY)));
            if (!can.get()) t.add(view.tk.translate(key + ".cant").withStyle(ChatFormatting.RED));
            return t;
        }).setDisabled(() -> !can.get());
    }

    private Component savedName(@Nullable JsonObject r) {
        if (r == null) return Component.empty();
        String n = WeaveView.gs(r, "dn");
        return n.isEmpty() ? Component.translatable(WeaveView.gs(r, "b")) : Component.literal(n);
    }

    private List<Component> savedTip(int k) {
        JsonObject r = savedRow(k);
        if (r == null) return List.of();
        return List.of(savedName(r), view.tk.translate("design.line", Component.translatable(WeaveView.gs(r, "b")), WeaveView.gi(r, "ns"), WeaveView.gi(r, "nt")).withStyle(ChatFormatting.GRAY),
                view.tk.translate(k == listPick && picked() ? "list.row.picked" : "list.row.pick").withStyle(ChatFormatting.GRAY));
    }

    private void pickSaved(int k) {
        JsonObject r = savedRow(k);
        if (r == null) return;
        listPick = k;
        listName = WeaveView.gs(r, "dn");
        listText = listName; // ready to rename
        view.say(view.tk.translate("list.picked", listName));
    }

    /** Sends a Saved designs action; {@code row}: it names the picked row. The typed name goes along as {@code v}. */
    private void listSend(String a, boolean row) {
        if (!view.ready()) return;
        JsonObject m = new JsonObject();
        if (row) {
            if (!picked()) {
                view.say(view.tk.translate("list.pick_first"));
                return;
            }
            m.addProperty("i", listPick);
            m.addProperty("n", listName);
        }
        m.addProperty("v", listText.strip());
        view.send(a, m);
        if (a.equals("ldel") || a.equals("lpaste")) listPick = -1;
        if (a.equals("lren")) listName = WeaveDesignCard.cleanName(listText);
        if (listField != null) listField.setFocus(false);
    }
}
