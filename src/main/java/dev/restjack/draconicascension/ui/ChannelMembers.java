package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenKit;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * The shared members and roles list of a channel (#93), from the Rift Crystal's Channel page: the owner first, then
 * every listed player with their role. Click a player for the next role (Manager, Member, Blocked, Remove), right-click
 * to go back ({@link ChannelRoles}). Only managers may change roles; the host checks and says why not.
 * <p>
 * Rows come from the server as {@code u} (player id), {@code n} (name) and {@code r} (role number). Client only,
 * Brandon's Core screens. Needs about 130 px wide; rows are 11 px. The Permissions side button (#86) may take this list
 * later.
 */
public final class ChannelMembers {
    /** Blocked role (dark-theme value; through {@link ListColours#on} on the list, #177). */
    private static final int BAD = 0xFFFF6060, ROLE_W = 52;

    /** What a screen gives the members list. */
    public interface Host {
        /** The rows, newest from the server. */
        JsonArray members();

        /** May this player change roles here? When not, say why and return false. */
        boolean mayManage();

        /** Tell the player something (the screen's status line). */
        void say(Component message);

        /** Send the new role for a row ({@link ChannelRoles#REMOVE} takes the player off the list). */
        void setRole(JsonObject row, int role);
    }

    private final Host host;
    private final GuiList<Integer> list;

    private ChannelMembers(Host host, GuiList<Integer> list) {
        this.host = host;
        this.list = list;
    }

    /** Builds the list in a list box ({@link ListColours}) at (x, y), {@code w} x {@code h} inside {@code page}, with its scroll bar to the right. */
    public static ChannelMembers build(GuiToolkit tk, GuiElement<?> page, double x, double y, double w, double h, Supplier<Component> empty, Host host) {
        return build(tk, page, x, y, w, h, empty, host, false);
    }

    /** As {@link #build(GuiToolkit, GuiElement, double, double, double, double, Supplier, Host)}; {@code flat}: the flat scroll bar (#210, #196). */
    public static ChannelMembers build(GuiToolkit tk, GuiElement<?> page, double x, double y, double w, double h, Supplier<Component> empty, Host host,
                                       boolean flat) {
        GuiRectangle frame = new GuiRectangle(page).rectangle(ListColours::bg, ListColours::edge);
        frame.constrain(LEFT, relative(page.get(LEFT), x)).constrain(TOP, relative(page.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        GuiList<Integer> l = new GuiList<Integer>(frame).setItemSpacing(0);
        ChannelMembers cm = new ChannelMembers(host, l);
        l.setDisplayBuilder((parent, k) -> cm.new Row(parent, k));
        Constraints.bind(l, frame, 1);
        ChannelList.Note note = new ChannelList.Note(frame, empty);
        note.constrain(LEFT, relative(frame.get(LEFT), 4)).constrain(TOP, relative(frame.get(TOP), 6))
                .constrain(WIDTH, literal(w - 8)).constrain(HEIGHT, literal(9));
        note.setEnabled(() -> l.getList().isEmpty());
        GuiElement<?> sc;
        com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlider slider;
        if (flat) {
            var bar = FlatButton.scrollBar(page, Axis.Y);
            sc = bar.container();
            slider = bar.slider();
        } else {
            var scroll = tk.vanillaScrollBar(page, Axis.Y);
            sc = scroll.container();
            slider = scroll.slider();
        }
        sc.constrain(LEFT, relative(page.get(LEFT), x + w + 1)).constrain(TOP, relative(page.get(TOP), y))
                .constrain(WIDTH, literal(9)).constrain(HEIGHT, literal(h));
        slider.setSliderState(l.scrollState()).setScrollableElement(l);
        cm.refresh();
        return cm;
    }

    /** Call when new rows arrive. */
    public void refresh() {
        int n = host.members().size();
        if (list.getList().size() == n) return;
        list.getList().clear();
        for (int k = 0; k < n; k++) list.getList().add(k);
        list.markDirty();
    }

    private JsonObject at(int k) {
        JsonArray l = host.members();
        return k >= 0 && k < l.size() && l.get(k).isJsonObject() ? l.get(k).getAsJsonObject() : null;
    }

    /** A listed player and role. */
    private final class Row extends GuiElement<Row> implements BackgroundRender {
        private final int k;

        Row(@NotNull GuiParent<?> parent, int k) {
            super(parent);
            this.k = k;
            constrain(HEIGHT, literal(11));
            setTooltip(() -> {
                JsonObject o = at(k);
                if (o == null) return List.of();
                String key = ChannelRoles.key(ChannelList.num(o, "r", ChannelRoles.BLOCKED));
                List<Component> tip = new ArrayList<>(List.of(Component.literal(ChannelList.str(o, "n")), ChannelList.tr(ChatFormatting.YELLOW, "role." + key),
                        ChannelList.tr(ChatFormatting.GRAY, "role." + key + ".info")));
                if (!owner(o)) tip.addAll(ScreenKit.hints(KeyHints.of().click(ChannelList.P + "role.cycle").rightClick(KeyHints.BACK)));
                return tip;
            });
        }

        /** The owner's row: always the first, role 0. */
        private boolean owner(JsonObject o) {
            return k == 0 && ChannelList.num(o, "r", -1) == ChannelRoles.OWNER;
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            JsonObject o = at(k);
            if (o == null || !isMouseOver()) return false;
            ChannelList.click();
            if (!host.mayManage()) return true;
            if (owner(o)) {
                host.say(ChannelList.tr("role.owner_fixed").withColor(BAD & 0xFFFFFF));
                return true;
            }
            int nr = ChannelRoles.next(ChannelList.num(o, "r", ChannelRoles.BLOCKED), button == 1);
            o.addProperty("r", nr); // shown at once; the server's next state confirms it
            host.setRole(o, nr);
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            JsonObject o = at(k);
            if (o == null) return;
            double x = xMin(), y = yMin(), w = xSize();
            if (isMouseOver()) r.rect(x, y, w, ySize(), ListColours.hover());
            // the full name is in the tooltip
            r.drawString(Texts.trim(r.font(), ChannelList.str(o, "n"), (int) w - ROW_GAP), x + 3, y + 2, ListColours.text(), false);
            int role = ChannelList.num(o, "r", ChannelRoles.BLOCKED);
            String shown = ChannelList.tr("role." + ChannelRoles.shown(role, k == 0)).getString();
            // a long role word is trimmed; the tooltip names the role in full (#177)
            // #210: each role its own colour (ChannelRoles.colour); a row a click just set to Remove stays red
            int c = ChannelRoles.colour(k == 0 || role != ChannelRoles.REMOVE ? role : ChannelRoles.BLOCKED);
            ChannelList.drawRight(r, r.font(), shown, x + w - ROLE_W - 2, y + 2, ROLE_W, c == 0 ? ListColours.text() : ListColours.on(c));
        }
    }

    /** Room the role column and the gaps take from the name. */
    private static final int ROW_GAP = ROLE_W + 8;
}
