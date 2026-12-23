package dev.restjack.draconicascension.monitor;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberBox;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.NumberInput;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiFont;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.LongConsumer;
import java.util.function.LongFunction;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * #657 (split from {@link CoreMonitorGui}): the Monitor screen's building blocks. The status line's messages (every click
 * reports there), tooltips, the elements that show for one tab and one set of kinds (#107), the painted elements, the
 * pick-one strips, fields and number steppers, and the flat drawing helpers (#212). The pages are built in
 * {@link CoreMonitorGui}.
 */
abstract class MonitorGuiBase extends ContainerGuiProvider<CoreMonitorMenu> {
    static final String K = "screen.draconicascension.core_monitor.";
    static final int GOOD = 0xFF55FF55, BAD = 0xFFFF5555, AMBER = 0xFFFFAA00;

    TileCoreMonitor tile;
    GuiElement<?> root;
    /** Kinds the elements being built show for (0 = every kind). */
    int kindMask;
    final List<Pending> pendings = new ArrayList<>();
    final List<GuiTextField> fields = new ArrayList<>();
    /** The last click's message, its colour and until when it shows. */
    Component flash;
    int flashCol;
    long flashUntil;

    /** True while the page {@code t} is the one on screen. */
    abstract boolean shown(int t);

    // ### Status line (every click reports here)

    static MutableComponent tr(String key, Object... args) {
        return Component.translatable(K + key, args);
    }

    void say(int colour, Component message) {
        flash = message.copy();
        flashCol = colour;
        flashUntil = ScreenClock.millis() + StatusBox.FLASH_MS; // #148: the shared 2 s (was 4 s)
    }

    void good(String key, Object... args) { say(GOOD, tr(key, args)); }
    void bad(String key, Object... args) { say(BAD, tr(key, args)); }
    void amber(String key, Object... args) { say(AMBER, tr(key, args)); }

    /** Title line, then grey info lines. */
    static List<Component> tip(Component title, Component... info) {
        List<Component> out = new ArrayList<>();
        out.add(title);
        for (Component c : info) out.add(c.copy().withStyle(ChatFormatting.GRAY));
        return out;
    }

    /** Title, a coloured state line, then grey info lines. */
    static List<Component> tipState(Component title, Component state, Component... info) {
        List<Component> out = tip(title, info);
        out.add(1, state);
        return out;
    }

    static Component onOff(boolean on) {
        return StatusBox.word(tr(on ? "on" : "off"), StatusState.on(on));
    }

    /** Kind bit of the tile now. */
    int kindBit() {
        return 1 << tile.watch();
    }

    /** Builds elements that show only while the monitor watches one of {@code mask}'s kinds (#107). */
    void forKinds(int mask, Runnable build) {
        int was = kindMask;
        kindMask = mask;
        build.run();
        kindMask = was;
    }

    /** The enable rule of an element built now: its page (-1 = every page) and the kinds being built for. */
    Supplier<Boolean> visible(int onTab) {
        int km = kindMask;
        return () -> (onTab < 0 || shown(onTab)) && (km == 0 || (km & kindBit()) != 0);
    }

    // ### Building blocks

    @FunctionalInterface
    interface Painter {
        void paint(GuiRender r, double x, double y, double w, double h, boolean hover);
    }

    /** A drawn element at (x, y) relative to the window, shown on one tab (-1 = always). */
    GuiRectangle paint(int x, int y, int w, int h, int onTab, Painter p) {
        GuiRectangle e = new GuiRectangle(root) {
            @Override
            public void renderBackground(GuiRender r, double mx, double my, float pt) {
                p.paint(r, xMin(), yMin(), xSize(), ySize(), isMouseOver());
            }
        };
        if (onTab >= 0 || kindMask != 0) e.setEnabled(visible(onTab));
        Constraints.size(e, w, h);
        Constraints.placeInside(e, root, Constraints.LayoutPos.TOP_LEFT, x, y);
        return e;
    }

    /** A clickable drawn element. */
    GuiButton click(int x, int y, int w, int h, int onTab, Painter p, Runnable onPress) {
        GuiButton b = new GuiButton(root).onPress(onPress);
        if (onTab >= 0 || kindMask != 0) b.setEnabled(visible(onTab));
        Constraints.size(b, w, h);
        Constraints.placeInside(b, root, Constraints.LayoutPos.TOP_LEFT, x, y);
        GuiRectangle look = new GuiRectangle(b) {
            @Override
            public void renderBackground(GuiRender r, double mx, double my, float pt) {
                p.paint(r, xMin(), yMin(), xSize(), ySize(), b.isMouseOver());
            }
        };
        Constraints.bind(look, b);
        return b;
    }

    /**
     * #212: a pick-one row as one pill ({@link SegmentStrip}; was radio dots): each part reports "Group: choice" and has
     * a tooltip with the group's info line.
     */
    void strip(int x, int y, int w, int onTab, String group, String infoKey, String[] labels, IntSupplier selected, IntConsumer onPick) {
        List<Supplier<Component>> words = new ArrayList<>();
        for (String l : labels) words.add(() -> Component.literal(l));
        SegmentStrip strip = new SegmentStrip(root, words, selected, idx -> {
            onPick.accept(idx);
            good("msg.pick", group, labels[idx]);
        }, idx -> tipState(Component.literal(group + ": " + labels[idx]),
                tr(selected.getAsInt() == idx ? "selected" : "select").withStyle(selected.getAsInt() == idx ? ChatFormatting.GREEN : ChatFormatting.GOLD),
                tr(infoKey)));
        if (onTab >= 0 || kindMask != 0) strip.setEnabled(visible(onTab));
        Constraints.size(strip, w, 13);
        Constraints.placeInside(strip, root, Constraints.LayoutPos.TOP_LEFT, x, y);
    }

    GuiTextField input(int x, int y, int w, int onTab, String value, int maxLength, Supplier<List<Component>> tooltip) {
        var f = FlatButton.flatField(root); // #212: the flat field; #283: no unused colours
        f.container().setEnabled(visible(onTab));
        f.container().setTooltip(tooltip);
        f.field().setMaxLength(maxLength).setTextState(TextState.simpleState(value));
        Constraints.size(f.container(), w, 12);
        Constraints.placeInside(f.container(), root, Constraints.LayoutPos.TOP_LEFT, x, y);
        fields.add(f.field());
        return f.field();
    }

    /** A value the player just changed: shown at once, until the synced value catches up (or 3 s pass). */
    static final class Pending {
        final LongSupplier saved;
        long local;
        boolean set;
        long until;

        Pending(LongSupplier saved) {
            this.saved = saved;
        }

        long value() {
            return set ? local : saved.getAsLong();
        }

        void put(long v) {
            local = v;
            set = true;
            until = ScreenClock.millis() + 3000;
        }

        void settle() {
            if (set && (saved.getAsLong() == local || ScreenClock.millis() > until)) set = false;
        }
    }

    /**
     * The shared number input (#88) on this painted screen: "-" [value] "+". Click / Shift / Ctrl / Ctrl+Shift step
     * 1 / 10 / 100 / 1000 (times the setting's unit); click the value to type one ("2.5M", "max", "Unlimited").
     * {@code w} is the whole row's width. {@code set} sends the new value (read back through the returned
     * {@link Pending}).
     */
    Pending stepper(int x, int y, int w, int onTab, NumberInput spec, LongSupplier saved, LongFunction<String> shownText, LongConsumer set,
                            Component name, Component... info) {
        Pending p = new Pending(saved);
        pendings.add(p);
        LongConsumer apply = v -> {
            p.put(v); // first, so set (sendLook / sendLimits) reads the new value
            set.accept(v);
        };
        for (int dir : new int[]{-1, 1}) {
            int bx = dir < 0 ? x : x + w - 12;
            click(bx, y, 12, 12, onTab, (r, xx, yy, ww, hh, hov) -> button(r, xx, yy, ww, hh, dir < 0 ? "-" : "+", false, hov, false), () -> {
                long now = p.value(), next = spec.next(now, dir, NumberBox.shift(), NumberBox.ctrl());
                if (next == now) {
                    amber("msg.at_limit", shownText.apply(now));
                    return;
                }
                apply.accept(next);
                good("msg.set_to", name.getString(), shownText.apply(next));
            }).setTooltip(() -> {
                List<Component> t = tip(name, info);
                t.addAll(ScreenKit.hints(spec.hints(dir)));
                return t;
            });
        }
        var f = FlatButton.flatField(root); // #212: the flat field; #283: no unused colours
        f.container().setEnabled(visible(onTab));
        f.container().setTooltip(() -> {
            List<Component> t = tip(name, info);
            t.add(Component.literal(NumberFormat.full(p.value())).withStyle(ChatFormatting.GOLD));
            t.addAll(ScreenKit.hints(NumberInput.typeHints()));
            return t;
        });
        GuiTextField field = f.field();
        String[] typing = {""};
        boolean[] was = {false};
        field.setMaxLength(16);
        field.setTextState(TextState.create(() -> {
            boolean focus = field.isFocused();
            if (focus && !was[0]) typing[0] = shownText.apply(p.value()); // start from the value
            was[0] = focus;
            return focus ? typing[0] : shownText.apply(p.value());
        }, v -> typing[0] = v));
        field.setOnEditComplete(() -> {
            String typed = typing[0];
            was[0] = false;
            if (typed.isBlank() || typed.equals(shownText.apply(p.value()))) return;
            NumberInput.Typed t = spec.typed(typed);
            Component msg = NumberBox.message(t, shownText);
            if (t.ok()) apply.accept(t.value());
            if (msg != null) say(t.ok() ? AMBER : BAD, msg);
            else good("msg.set_to", name.getString(), shownText.apply(t.value()));
        });
        field.setEnterPressed(() -> field.setFocus(false));
        Constraints.size(f.container(), w - 28, 12);
        Constraints.placeInside(f.container(), root, Constraints.LayoutPos.TOP_LEFT, x + 14, y);
        fields.add(field);
        return p;
    }

    // ### Drawing helpers (#212: the shared flat parts, both themes)

    /** Text on the flat window and its cards. */
    static int text() { return FlatButton.text(true); }
    /** Headings (the same colour as text; the card's own heading row sets it apart). */
    static int head() { return FlatButton.text(true); }
    static int muted() { return ListColours.dim(); }

    static Font font() {
        return UiFont.current();
    }

    static void str(GuiRender r, String s, double x, double y, int colour) {
        r.drawString(s, x, y, colour, false);
    }

    /** Last-resort trim; the layout is sized so normal values never need it. */
    static String fit(String s, double w) {
        return Texts.trim(font(), s, w);
    }

    static int clamp(int v, int max) {
        return Math.max(0, Math.min(max, v));
    }

    String signed(long op) {
        return (op > 0 ? "+" : "") + NumberFormat.shortNum(tile.toUnit(op));
    }

    /** A group of controls: a flat card with its heading on its top row (was a bevelled "fieldset" box). */
    static void fieldset(GuiRender r, double x, double y, double w, double h, String legend) {
        FlatButton.card(r, x, y, w, h, legend);
    }

    /** A flat button ({@code on}: the picked blue); a one-character label (- + < >) stays in the pixel font (#79). */
    static void button(GuiRender r, double x, double y, double w, double h, String label, boolean on, boolean hover, boolean disabled) {
        int c = FlatButton.face(r, x, y, w, h, hover, on, !disabled);
        if (label.isEmpty()) return;
        if (label.length() == 1) {
            var icon = UiFont.pixel(label);
            r.drawString(icon, x + (w - font().width(icon)) / 2, y + (h - 8) / 2, c, false);
            return;
        }
        String l = fit(label, w - 6);
        str(r, l, x + (w - font().width(l)) / 2, y + (h - 8) / 2, c);
    }

    /**
     * #212: an on / off row is a switch ({@code FlatButton.switchBox}) and its name; a pick-one row in a list ({@code radio})
     * is a flat button, the picked one filled blue (were square boxes and radio dots).
     */
    static void check(GuiRender r, double x, double y, double w, double h, String label, boolean on, boolean hover, boolean radio) {
        if (radio) {
            int c = FlatButton.face(r, x, y, w, h, hover, on, true);
            str(r, fit(label, w - 10), x + 5, y + (h - 8) / 2, c);
            return;
        }
        FlatButton.switchBox(r, x, y + (h - FlatButton.SWITCH_H) / 2, on, hover);
        str(r, fit(label, w - FlatButton.SWITCH_W - 4), x + FlatButton.SWITCH_W + 4, y + (h - 8) / 2, text());
    }
}
