package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * A drop-down pick list with a search box (#433; first on the Draconic Enchanter). A menu button ({@link #button},
 * the picked entry's name and a caret) opens the list under it in an {@link AnchorPopup}: a search box on top, then
 * the entries as {@link FlatRow}s, the picked one lavender. Typing filters the rows ({@link PickSearch}: every word
 * in the name, the id or the extra search texts). An entry that can't be picked is grey with a short note on the
 * right; a click on it calls {@code onRefused} (the screen says why) and the list stays open. A click on a usable row
 * picks it and closes the list; Enter picks the first usable match; Esc, the x or a click outside closes it. The mouse
 * wheel scrolls; the flat scroll mark shows where. Each row's tooltip comes from the screen.
 * <p>
 * The screen owns the entries and the pick; this part only shows them, so a later screen can reuse it as it is. Call
 * {@link #attach} last in the screen's build, so the list lies over everything. Client only, Brandon's Core.
 * <p>
 * #434: an optional small toggle right of the search box ({@link #option}), e.g. the Enchanter library's "Fits item"
 * filter; the screen keeps its state and filters its entries itself.
 */
public final class DropPicker {
    /**
     * One row: {@code id} (what {@code picked} and the pick name), the shown {@code name}, a short {@code note} on the
     * right (null: none), {@code usable} false for a grey row, and more texts the search looks in (the mod's name).
     */
    public record Entry(String id, Component name, @Nullable Component note, boolean usable, List<String> search) {
        /** Every text the search looks in: the name, the id, then {@link #search}. */
        public List<String> texts() {
            java.util.ArrayList<String> t = new java.util.ArrayList<>(search.size() + 2);
            t.add(name.getString());
            t.add(id);
            t.addAll(search);
            return t;
        }
    }

    /** Row height in the list, as the other pop-up pick lists (Tank's When full, Weave's saved designs). */
    public static final int ROW = 14;
    /** The search box's top and height inside the window (under the title band). */
    private static final int FIELD_Y = 14, FIELD_H = 12, LIST_Y = FIELD_Y + FIELD_H + 2;
    private static final String K = "ui.draconicascension.drop_picker.";

    private final AnchorPopup pop;
    private final int w, rows;
    private Supplier<List<Entry>> entries = List::of;
    private Supplier<String> picked = () -> "";
    private Consumer<Entry> onPick = e -> {}, onRefused = e -> {};
    private Function<Entry, List<Component>> tooltip = e -> List.of(e.name());
    private Supplier<Component> title = Component::empty, empty = () -> Component.translatable(K + "empty");
    /** #434: the optional toggle right of the search box (null: none). */
    private @Nullable Supplier<Component> optLabel;
    private Supplier<Boolean> optOn = () -> false;
    private Runnable optClick = () -> {};
    private Supplier<List<Component>> optTip = List::of;
    private int optW;
    /** #465: usable rows' notes in the row's text colour, not grey (the Enchanter's library: learned level lit). */
    private boolean litNotes;
    private @Nullable GuiElement<?> root;
    private @Nullable GuiTextField field;
    private String query = "";
    private int scroll;
    private List<Entry> lastAll;
    private String lastQuery;
    private List<Entry> shown = List.of();

    private DropPicker(int w, int rows) {
        this.w = w;
        this.rows = rows;
        this.pop = AnchorPopup.of(w, height(rows));
    }

    /** A list window {@code w} px wide showing {@code rows} rows at a time. */
    public static DropPicker of(int w, int rows) {
        return new DropPicker(w, rows);
    }

    /** The window's height for {@code rows} rows: title band, search box, the list, a 3 px margin. */
    public static int height(int rows) {
        return LIST_Y + rows * ROW + 2 + 3;
    }

    /** All entries, usable and not (read each frame; return the same list while nothing changed, it is cached by identity). */
    public DropPicker entries(Supplier<List<Entry>> entries) {
        this.entries = entries;
        return this;
    }

    /** The id of the picked entry (lavender in the list). */
    public DropPicker picked(Supplier<String> picked) {
        this.picked = picked;
        return this;
    }

    /** A usable row was picked (the list closes). */
    public DropPicker onPick(Consumer<Entry> onPick) {
        this.onPick = onPick;
        return this;
    }

    /** A grey row was clicked (the list stays open): the screen says why. */
    public DropPicker onRefused(Consumer<Entry> onRefused) {
        this.onRefused = onRefused;
        return this;
    }

    /** A row's tooltip. */
    public DropPicker tooltip(Function<Entry, List<Component>> tooltip) {
        this.tooltip = tooltip;
        return this;
    }

    /** The window's title. */
    public DropPicker title(Supplier<Component> title) {
        this.title = title;
        return this;
    }

    /** The text in the list when there are no entries at all (a search that finds nothing says so itself). */
    public DropPicker emptyText(Supplier<Component> empty) {
        this.empty = empty;
        return this;
    }

    /** #465: a usable row's note (right side) in the row's text colour instead of grey; a grey row's note stays grey. Call before {@link #attach}. */
    public DropPicker litNotes() {
        this.litNotes = true;
        return this;
    }

    /**
     * #434: a toggle {@code width} px wide right of the search box: {@code label}, the house word toggle (green when on, red corner when off), a
     * click runs {@code click}. Call before {@link #attach}.
     */
    public DropPicker option(int width, Supplier<Component> label, Supplier<Boolean> on, Runnable click, Supplier<List<Component>> tip) {
        this.optW = Math.max(16, Math.min(width, w / 2));
        this.optLabel = label;
        this.optOn = on;
        this.optClick = click;
        this.optTip = tip;
        return this;
    }

    public boolean isOpen() {
        return pop.isOpen();
    }

    public void close() {
        pop.close();
        if (field != null) field.setFocus(false);
    }

    /** Opens the list with its top left at (x, y) from the screen's top left, the search empty and the pick in view. */
    public void openAt(double x, double y) {
        query = "";
        List<Entry> s = shown();
        int at = -1;
        for (int i = 0; i < s.size(); i++) if (s.get(i).id().equals(picked.get())) at = i;
        scroll = PickSearch.scrollTo(at, rows, s.size());
        pop.openAt(x, y);
        if (field != null) field.setFocus(true);
    }

    /** Opens the list under {@code b} (a control on the screen given to {@link #attach}). */
    public void openBelow(GuiElement<?> b) {
        if (root == null) return;
        openAt(b.xMin() - root.xMin(), b.yMax() - root.yMin() + 1);
    }

    /** Screen export only: open at (x, y) with {@code text} typed in the search. */
    public void exportOpen(double x, double y, String text) {
        openAt(x, y);
        query = text == null ? "" : text;
        scroll = 0;
        if (field != null) field.setFocus(false);
    }

    /** #465, screen export only: open under {@code b} (as {@link #openBelow}), the search box not focused. */
    public void exportOpenBelow(GuiElement<?> b) {
        openBelow(b);
        if (field != null) field.setFocus(false);
    }

    /** The menu button: {@code label} (the picked name) and a caret; a click opens the list under it. */
    public GuiButton button(GuiElement<?> parent, Supplier<Component> label) {
        GuiButton b = FlatButton.menu(parent, label, null);
        b.onPress(() -> {
            if (isOpen()) close();
            else openBelow(b);
        });
        return b;
    }

    /** The entries the search lets through, in order. */
    public List<Entry> shown() {
        List<Entry> all = entries.get();
        if (all != lastAll || !query.equals(lastQuery)) {
            lastAll = all;
            lastQuery = query;
            shown = PickSearch.filter(all, query, Entry::texts);
        }
        return shown;
    }

    private @Nullable Entry row(int i) {
        List<Entry> s = shown();
        scroll = PickSearch.clampScroll(scroll, rows, s.size());
        int k = scroll + i;
        return k >= 0 && k < s.size() ? s.get(k) : null;
    }

    private void click(@Nullable Entry e) {
        if (e == null) return;
        if (e.usable()) {
            close();
            onPick.accept(e);
        } else onRefused.accept(e);
    }

    /** Adds the window to {@code root} (the screen's root). Call last. */
    public void attach(GuiToolkit tk, GuiElement<?> root) {
        this.root = root;
        GuiElement<?> box = pop.attach(tk, root, title);
        new EscKey(box, this::close);

        var tf = FlatButton.flatField(box);
        int fieldW = optLabel == null ? w - 6 : w - 6 - optW - 2;
        place(tf.container(), box, 3, FIELD_Y, fieldW, FIELD_H);
        if (optLabel != null) {
            Supplier<Component> label = optLabel;
            GuiButton opt = FlatButton.create(box, label).setTooltip(optTip).onPress(() -> {
                optClick.run();
                scroll = 0;
            });
            UiIcons.Client.wordLook(opt, optOn); // the house toggle: green when on, red corner when off
            place(opt, box, 3 + fieldW + 2, FIELD_Y, optW, FIELD_H);
        }
        field = tf.field().setMaxLength(64).setSuggestion(() -> Component.translatable(K + "search")).setSuggestionShadow(false)
                .setEnterPressed(() -> {
                    for (Entry e : shown())
                        if (e.usable()) {
                            click(e);
                            return;
                        }
                });
        field.setTextState(TextState.create(() -> query, v -> {
            query = v;
            scroll = 0;
        }));
        tf.container().setTooltip(() -> List.of(Component.translatable(K + "search"),
                Component.translatable(K + "search.info").withStyle(net.minecraft.ChatFormatting.GRAY)));

        ListBox list = new ListBox(box);
        place(list, box, 3, LIST_Y, w - 6, rows * ROW + 2);
        for (int i = 0; i < rows; i++) {
            int ri = i;
            GuiButton r = FlatRow.create(list, () -> {
                        Entry e = row(ri);
                        return e == null ? Component.empty() : e.name();
                    }, () -> {
                        Entry e = row(ri);
                        return e != null && e.id().equals(picked.get());
                    }, () -> {
                        Entry e = row(ri);
                        return e != null && e.usable();
                    }, () -> {
                        Entry e = row(ri);
                        return e == null ? null : e.note();
                    }, litNotes)
                    .setTooltip(() -> {
                        Entry e = row(ri);
                        return e == null ? List.of() : tooltip.apply(e);
                    })
                    .onPress(() -> click(row(ri)));
            r.setEnabled(() -> row(ri) != null);
            place(r, list, 1, 1 + i * ROW, w - 6 - 6, ROW);
        }
        place(new GuiText(list, () -> query.isBlank() ? empty.get() : Component.translatable(K + "no_match"))
                .setTextColour(ListColours::dim).setShadow(false).setAlignment(Align.LEFT).setWrap(true).setTrim(false), list, 6, 4, w - 18, 18)
                .setEnabled(() -> shown().isEmpty());
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    /** The list's box ({@link FlatButton#box} colours) with the flat scroll mark; the wheel scrolls it. */
    private final class ListBox extends GuiElement<ListBox> implements BackgroundRender {
        ListBox(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            FlatButton.rounded(r, xMin(), yMin(), xSize(), ySize(), ListColours.bg(), ListColours.edge());
            List<Entry> s = shown();
            scroll = PickSearch.clampScroll(scroll, rows, s.size());
            ScrollMark.drawFlat(r, xMax() - 4, yMin() + 1, ROW, rows, s.size(), scroll);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (!isMouseOver() && !isMouseOverChild()) return false;
            int n = shown().size();
            if (n <= rows) return true;
            scroll = PickSearch.clampScroll(scroll + (scrollY > 0 ? -1 : 1), rows, n);
            return true;
        }

        private boolean isMouseOverChild() {
            for (GuiElement<?> c : getChildren()) if (c.isEnabled() && c.isMouseOver()) return true;
            return false;
        }
    }

    /** Esc while the list is open closes it and keeps the screen open (the search box lets Esc through). */
    private static final class EscKey extends GuiElement<EscKey> {
        private final Runnable close;

        EscKey(@NotNull GuiParent<?> parent, Runnable close) {
            super(parent);
            this.close = close;
        }

        @Override
        public boolean keyPressed(int key, int scancode, int modifiers) {
            if (key != GLFW.GLFW_KEY_ESCAPE) return false;
            close.run();
            return true;
        }
    }
}
