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
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * The shared channel list (#93), based on the Rift Crystal's Link page: one row per Rift channel with its sigil in its
 * colour, the name, the owner (or team), Personal / Team / Public and the member count. The channel this block is on
 * has its own marker (#85): a green bar, a tick and a "Joined" badge, apart from the hover highlight. Click a row to
 * join it; the tooltip says so with the name ("Click: join MyNetwork", {@link ChannelJoin}). Optionally a "No channel"
 * row first, for blocks that may run without one ("Click: leave MyNetwork"). Rows come from the server in the {@link ChannelRows} shape; a column
 * whose key is missing is left out.
 * <p>
 * Used by the Rift Crystal's Link page and by {@link ChannelPicker} (Rift Charger, Compact Core storage, Rift Vault push
 * card, Rift Magnet, Portal Pedestal). Client only, Brandon's Core screens. Needs about 120 px wide; rows are 12 px.
 */
public final class ChannelList {
    static final String P = "ui.draconicascension.channel.";
    /** Key hint for a block's channel button that opens {@link ChannelPicker}: "pick from the channel list". */
    public static final String P_OPEN = "ui.draconicascension.channel.open";
    /** A channel with no colour of its own; box and text colours come from {@link ListColours} (#177). */
    private static final int NO_COLOUR = 0xC890FF;
    /** #85: the joined marker's colours (bar and tick, badge fill, badge text): green like a working state. */
    private static final int JOINED = 0xFF40C040, JOINED_BG = 0xFF1F4A1F, JOINED_TEXT = 0xFFB8F0B8;
    /** Width the visibility icon and the member count take at the right of a row (count: 20 px, "999" or "1.2k", #177). */
    private static final int RIGHT = 41, COUNT_W = 20;

    /** What a screen gives the list. */
    public interface Host {
        /** The rows, newest from the server ({@link ChannelRows} keys). */
        JsonArray channels();

        /** The id of the channel this block is on, "" for none. */
        String current();

        /** A row was clicked: {@code row} is a channel, or has an empty id for "No channel". */
        void pick(JsonObject row);

        /** Show a "No channel" row first. */
        default boolean offerNone() {
            return false;
        }

        /** The name of the channel this block is on, for "leave MyNetwork" ("" when unknown); default: from the rows. */
        default String currentName() {
            return ChannelJoin.nameOf(channels(), current());
        }
    }

    private final Host host;
    private final GuiList<Integer> list;
    private JsonArray ownerFor;
    private int ownerW;

    private ChannelList(Host host, GuiList<Integer> list) {
        this.host = host;
        this.list = list;
    }

    /**
     * Builds the list in a list box ({@link ListColours}) at (x, y), {@code w} x {@code h} inside {@code page}, with its scroll bar to the
     * right (10 px more). {@code empty} is the text shown while there are no channels (#415: under the "No channel" row
     * when there is one, {@link ChannelEmptyNote}).
     */
    public static ChannelList build(GuiToolkit tk, GuiElement<?> page, double x, double y, double w, double h, Supplier<Component> empty, Host host) {
        return build(tk, page, x, y, w, h, empty, host, false);
    }

    /** As {@link #build(GuiToolkit, GuiElement, double, double, double, double, Supplier, Host)}; {@code flat}: the flat scroll bar (#210, #196). */
    public static ChannelList build(GuiToolkit tk, GuiElement<?> page, double x, double y, double w, double h, Supplier<Component> empty, Host host,
                                    boolean flat) {
        GuiRectangle frame = new GuiRectangle(page).rectangle(ListColours::bg, ListColours::edge);
        place(frame, page, x, y, w, h);
        GuiList<Integer> l = new GuiList<Integer>(frame).setItemSpacing(0);
        ChannelList cl = new ChannelList(host, l);
        l.setDisplayBuilder((parent, k) -> cl.new Row(parent, k));
        Constraints.bind(l, frame, 1);
        // #415: the empty text shows while there are no channels, under the "No channel" row when the list has one
        boolean none = host.offerNone();
        int lines = ChannelEmptyNote.lines(none);
        place(new Note(frame, empty, lines), frame, ChannelEmptyNote.SIDE, ChannelEmptyNote.top(none), ChannelEmptyNote.width(w),
                (lines - 1) * ChannelEmptyNote.LINE + 9).setEnabled(() -> ChannelEmptyNote.shows(host.channels().size()));
        if (flat) {
            var bar = FlatButton.scrollBar(page, Axis.Y);
            place(bar.container(), page, x + w + 1, y, 9, h);
            bar.slider().setSliderState(l.scrollState()).setScrollableElement(l);
        } else {
            var scroll = tk.vanillaScrollBar(page, Axis.Y);
            place(scroll.container(), page, x + w + 1, y, 9, h);
            scroll.slider().setSliderState(l.scrollState()).setScrollableElement(l);
        }
        cl.refresh();
        return cl;
    }

    /** Call when new rows arrive: the list gets one entry per row (plus "No channel"). */
    public void refresh() {
        int n = host.channels().size() + (host.offerNone() ? 1 : 0);
        if (list.getList().size() == n) return;
        list.getList().clear();
        for (int k = 0; k < n; k++) list.getList().add(k);
        list.markDirty();
    }

    /** Redraw every row (the rows changed but not their count). */
    public void markDirty() {
        list.markDirty();
    }

    /** Row {@code k}: a channel, the "No channel" row (empty id), or null past the end. */
    JsonObject row(int k) {
        if (host.offerNone()) {
            if (k == 0) {
                JsonObject none = new JsonObject();
                none.addProperty(ChannelRows.ID, "");
                return none;
            }
            k--;
        }
        JsonArray l = host.channels();
        return k >= 0 && k < l.size() && l.get(k).isJsonObject() ? l.get(k).getAsJsonObject() : null;
    }

    static String str(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() ? "" : e.getAsString();
    }

    static int num(JsonObject o, String key, int fallback) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() ? fallback : e.getAsInt();
    }

    static MutableComponent tr(String key, Object... args) {
        return Component.translatable(P + key, args);
    }

    static MutableComponent tr(ChatFormatting f, String key, Object... args) {
        return tr(key, args).withStyle(f);
    }

    /** The owner column's width for the current rows (#103): the longest owner, but the name keeps at least 60 px. */
    private int ownerColumn(Font font, int names) {
        JsonArray l = host.channels();
        if (l != ownerFor) {
            List<String> ns = new ArrayList<>(), os = new ArrayList<>();
            boolean any = false;
            for (var e : l) {
                if (!e.isJsonObject()) continue;
                ns.add(str(e.getAsJsonObject(), ChannelRows.NAME));
                String o = str(e.getAsJsonObject(), ChannelRows.OWNER);
                os.add(o);
                any |= !o.isEmpty();
            }
            ownerW = any ? Texts.splitRight(font, names, ns, os, 60, 30) : 0;
            ownerFor = l;
        }
        return ownerW;
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    static void click() {
        UiSounds.Client.click();
    }

    /**
     * Text at full size, right-aligned in {@code w}: trimmed with "..." when too long, never scaled (#177). The row's
     * tooltip has it in full.
     */
    static void drawRight(GuiRender r, Font font, String text, double x, double y, double w, int colour) {
        String shown = Texts.trim(font, text, w);
        r.drawString(shown, x + w - font.width(shown), y, colour, false);
    }

    /**
     * #85: the "Joined" badge with its tick, right-aligned to {@code right} on the 12 px row at {@code y};
     * returns its width. Drawn before the name, so the name and owner columns shrink by it on that row only.
     * {@code word} false (#207): the tick alone, for a name that would be trimmed beside the word; the green bar and
     * the tick still mark the row, and its tooltip says it is the joined channel.
     */
    private static int badge(GuiRender r, Font font, double right, double y, boolean word) {
        String text = word ? tr("joined").getString() : "";
        int w = word ? badgeWidth(font) : 3 + 5 + 3;
        double x = right - w;
        r.rect(x, y + 1, w, 10, JOINED_BG);
        // the tick: a 5 x 4 pixel check mark
        double tx = x + 3, ty = y + 4;
        r.rect(tx, ty + 2, 1, 1, JOINED);
        r.rect(tx + 1, ty + 3, 1, 1, JOINED);
        r.rect(tx + 2, ty + 2, 1, 1, JOINED);
        r.rect(tx + 3, ty + 1, 1, 1, JOINED);
        r.rect(tx + 4, ty, 1, 1, JOINED);
        if (word) r.drawString(text, x + 10, y + 2, JOINED_TEXT, false);
        return w;
    }

    /** The full "Joined" badge's width (tick and word). */
    private static int badgeWidth(Font font) {
        return 3 + 5 + 2 + font.width(tr("joined").getString()) + 3;
    }

    /** One line of dim text (the empty list's note); #415: or two, split at a word gap ({@link Texts#twoLines}). */
    static final class Note extends GuiElement<Note> implements BackgroundRender {
        private final Supplier<Component> text;
        private final int lines;

        Note(@NotNull GuiParent<?> parent, Supplier<Component> text) {
            this(parent, text, 1);
        }

        Note(@NotNull GuiParent<?> parent, Supplier<Component> text, int lines) {
            super(parent);
            this.text = text;
            this.lines = lines;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            if (lines < 2) {
                r.drawString(Texts.trim(r.font(), text.get(), (int) xSize()), xMin(), yMin(), ListColours.dim(), false);
                return;
            }
            String[] ls = Texts.twoLines(r.font(), text.get().getString(), xSize());
            for (int i = 0; i < ls.length; i++)
                r.drawString(ls[i], xMin(), yMin() + i * ChannelEmptyNote.LINE, ListColours.dim(), false);
        }
    }

    /** A channel: sigil in its colour, name, owner, visibility, members. Click = pick. */
    private final class Row extends GuiElement<Row> implements BackgroundRender {
        private final int k;

        Row(@NotNull GuiParent<?> parent, int k) {
            super(parent);
            this.k = k;
            constrain(HEIGHT, literal(12));
            setTooltip(this::tip);
            setTooltipDelay(5);
        }

        private boolean none(JsonObject c) {
            return str(c, ChannelRows.ID).isEmpty();
        }

        private ChannelJoin.Action action(JsonObject c) {
            return ChannelJoin.of(str(c, ChannelRows.ID), str(c, ChannelRows.NAME), host.current(), host.currentName());
        }

        private List<Component> tip() {
            JsonObject c = row(k);
            if (c == null) return List.of();
            List<Component> l = new ArrayList<>();
            if (none(c)) {
                l.add(tr("none"));
                l.add(tr(ChatFormatting.GRAY, "none.info"));
            } else {
                l.add(Component.literal(str(c, ChannelRows.NAME)).withColor(num(c, ChannelRows.COLOUR, NO_COLOUR)));
                if (!str(c, ChannelRows.OWNER).isEmpty()) l.add(tr(ChatFormatting.GRAY, "by", str(c, ChannelRows.OWNER)));
                if (c.has(ChannelRows.VIS)) l.add(tr(ChatFormatting.GRAY, "vis." + Math.floorMod(num(c, ChannelRows.VIS, 0), 3)));
                if (c.has(ChannelRows.ROLE)) l.add(tr(ChatFormatting.GRAY, "your_role", tr("role." + ChannelRoles.key(num(c, ChannelRows.ROLE, 3)))));
                if (c.has(ChannelRows.MEMBERS)) l.add(tr(ChatFormatting.GRAY, "members", num(c, ChannelRows.MEMBERS, 0)));
            }
            ChannelJoin.Action a = action(c);
            if (a.joined()) l.add(tr(ChatFormatting.GREEN, none(c) ? "current.none" : "current"));
            else l.addAll(ScreenKit.hints(KeyHints.of().click(P + a.key(), a.name())));
            return l;
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            JsonObject c = row(k);
            if (c == null || !isMouseOver() || button != 0) return false;
            click();
            host.pick(c);
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            JsonObject c = row(k);
            if (c == null) return;
            double x = xMin(), y = yMin(), w = xSize();
            boolean cur = action(c).joined();
            if (isMouseOver()) r.rect(x, y, w, ySize(), ListColours.hover());
            Font font = r.font();
            // #85: the joined row's own marker: a green bar at the left and a tick-and-"Joined" badge (see badge())
            if (cur) r.rect(x, y, 1, ySize(), JOINED);
            if (none(c)) {
                int bw = cur ? badge(r, font, x + w - 3, y, true) : 0;
                r.drawString(Texts.trim(font, tr("none").getString(), (int) w - 18 - bw), x + 15, y + 2, cur ? ListColours.value() : ListColours.dim(), false);
                return;
            }
            int colour = num(c, ChannelRows.COLOUR, NO_COLOUR);
            r.texRect(FieldCrystalClient.TEX.get("rift/sigil_" + Math.floorMod(num(c, ChannelRows.SIGIL, 0), dev.restjack.draconicascension.rift.RiftLogic.ICONS)), x + 1, y, 12, 12, 0xFF000000 | colour);
            boolean right = c.has(ChannelRows.VIS) || c.has(ChannelRows.MEMBERS);
            // #103: name and owner share the room left of the icons, sized to the longest of each in the list; a name
            // still too long is trimmed with "...", and the row's tooltip has both in full
            int names = (int) w - 15 - (right ? RIGHT : 3);
            int ow = ownerColumn(font, names);
            int nameW = ow > 0 ? names - ow - 6 : names;
            if (cur) {
                // #85: the badge takes its room from the owner column (names stay in line with the other rows); when
                // that is too narrow the owner is left out on this row (it is in the tooltip) and the name gives way.
                // #207: a name that would still be trimmed beside the word keeps its room: the badge shows the tick only
                String name = str(c, ChannelRows.NAME);
                boolean word = (ow > 0 && ow - badgeWidth(font) - 2 >= 20) || font.width(name) <= names - badgeWidth(font) - 2;
                int bw = badge(r, font, x + 15 + names, y, word) + 2;
                if (word && ow > 0 && ow - bw >= 20) ow -= bw;
                else {
                    ow = 0;
                    nameW = names - bw;
                }
            }
            r.drawString(Texts.trim(font, str(c, ChannelRows.NAME), nameW), x + 15, y + 2, cur ? ListColours.value() : ListColours.text(), false);
            if (ow > 0) r.drawString(Texts.trim(font, str(c, ChannelRows.OWNER), ow), x + 15 + nameW + 6, y + 2, ListColours.dim(), false);
            if (c.has(ChannelRows.VIS))
                r.texRect(UiIcons.Client.material(UiIcons.scope(num(c, ChannelRows.VIS, 0))), x + w - RIGHT + 8, y + 1, 10, 10, 0xFFFFFFFF);
            if (c.has(ChannelRows.MEMBERS))
                drawRight(r, font, NumberFormat.shortNum(num(c, ChannelRows.MEMBERS, 0)), x + w - COUNT_W - 2, y + 2, COUNT_W, ListColours.dim());
        }
    }
}
