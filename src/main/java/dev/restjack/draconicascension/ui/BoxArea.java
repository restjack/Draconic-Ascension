package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import dev.restjack.draconicascension.ScreenKit;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;

/**
 * Box-area rows (#109), the screen side of {@link BoxPicker} for Brandon's Core screens. The same on every box-area
 * block: an axis header ("X  17", blocks across), a Rad row and an Off row, each "-" [value] "+" per axis with the
 * number steps and the type box from #88 ({@link NumberInput}, {@link NumberBox}), the same tooltips with the tier's
 * limits, and the same status messages. Also Copy / Paste / Reset area (one clipboard for every box-area block; a
 * paste is cut down to fit), for screens that place those buttons.
 * <p>
 * Layout: 198 x 35 from (x, y): header at y, Rad at y + 9, Off at y + 23; labels 20 px, then three 56 px axis columns.
 * The screen keeps its data and its network: it gives a {@link Host}. Client only.
 */
public final class BoxArea {
    private static final String P = "ui.draconicascension.box.";
    public static final int AREA_W = 198, AREA_H = 35;

    /** What a screen gives the box rows. Values are copies; the box rows never keep them. */
    public interface Host {
        /** Loaded and this player may change it; when not, say why (loading, not yours) and return false. */
        boolean editable();

        /** Loaded (copy only reads); when not, say so and return false. */
        boolean ready();

        int[] radius();

        int[] offset();

        BoxPicker.Limits limits();

        /** Keep the new box locally until the server's next reply. */
        void store(int[] radius, int[] offset);

        void say(Component message);

        /** One axis changed: {@code which} is "rad" or "off", {@code delta} the change (the servers' existing message). */
        void sendAxis(String which, int axis, int delta);

        /** A whole box (paste). Only for screens with the Paste button. */
        default void sendBox(int[] radius, int[] offset) {
            throw new UnsupportedOperationException();
        }

        /** Reset to the start box. Only for screens with the Reset button. */
        default void sendReset() {
            throw new UnsupportedOperationException();
        }

        /** The radius Reset goes back to on every axis (offset 0). */
        default int resetRadius() {
            return limits().radiusMax();
        }

        default BoxPicker.Anchor anchor() {
            return BoxPicker.Anchor.CENTRE;
        }

        /** The face for {@link BoxPicker.Anchor#FRONT}. */
        default BoxPicker.Face face() {
            return null;
        }
    }

    private final GuiToolkit tk;
    private final Host host;
    private final Supplier<Component> note;
    /** #210: flat -/+ buttons and number boxes (style guide 1b). */
    private boolean flat;

    private BoxArea(GuiToolkit tk, Host host, Supplier<Component> note) {
        this.tk = tk;
        this.host = host;
        this.note = note;
    }

    /**
     * Builds the header and both rows at (x, y) inside {@code root}. {@code note} is the block's own grey line in the
     * row tooltips (e.g. "A smaller box costs less upkeep."), or null.
     */
    public static BoxArea build(GuiToolkit tk, GuiElement<?> root, int x, int y, Host host, Supplier<Component> note) {
        return build(tk, root, x, y, host, note, false);
    }

    /** As {@link #build(GuiToolkit, GuiElement, int, int, Host, Supplier)}; {@code flat}: the flat look (#210, #196). */
    public static BoxArea build(GuiToolkit tk, GuiElement<?> root, int x, int y, Host host, Supplier<Component> note, boolean flat) {
        BoxArea area = new BoxArea(tk, host, note);
        area.flat = flat;
        for (int a = 0; a < 3; a++) {
            int axis = a;
            place(new GuiText(root, () -> Component.literal(BoxPicker.AXES[axis] + "  " + BoxPicker.width(host.radius()[axis])))
                    .setTextColour(Palette.BG::text).setShadow(false).setTooltip(() -> area.headerTip(axis)), root, x + 22 + a * 56, y, 52, 8);
        }
        area.row(root, true, x, y + 9);
        area.row(root, false, x, y + 23);
        return area;
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(P + key, args);
    }

    private static String which(boolean radius) {
        return radius ? "rad" : "off";
    }

    private void row(GuiElement<?> root, boolean radius, int x, int y) {
        String w = which(radius);
        place(new GuiText(root, tr(w + ".short")).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .setTooltip(() -> rowTip(radius, false)), root, x, y + 2, 20, 9);
        for (int a = 0; a < 3; a++) {
            int axis = a, ax = x + 22 + a * 56;
            place(stepButton(root, "-").setTooltip(() -> rowTip(radius, false))
                    .onPress(() -> step(radius, axis, -1)), root, ax, y, 12, 12);
            var box = NumberBox.create(tk, root, () -> spec(radius), () -> (radius ? host.radius() : host.offset())[axis], Long::toString,
                    t -> typed(radius, axis, t));
            if (flat) FlatButton.flatten(box);
            place(box.container(), root, ax + 13, y, 26, 12);
            box.container().setTooltip(() -> rowTip(radius, true));
            place(stepButton(root, "+").setTooltip(() -> rowTip(radius, false))
                    .onPress(() -> step(radius, axis, 1)), root, ax + 40, y, 12, 12);
        }
    }

    /** A 12 px "-" or "+" step button: flat (#210) or Brandon's Core's; the sign in the pixel font (#230). */
    private com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton stepButton(GuiElement<?> root, String sign) {
        return flat ? FlatButton.create(root, () -> UiFont.pixel(sign)) : tk.createFlat3DButton(root, () -> UiFont.pixel(sign));
    }

    // ------------------------------------------------------------------ words

    /** "Reach for this tier: 16 blocks..." or "This tier: radius up to 8 (17 across), offset up to ±16". */
    public MutableComponent limitLine() {
        BoxPicker.Limits l = host.limits();
        return l.byReach() ? tr("limit.reach", l.radiusMax())
                : tr("limit.axis", l.radiusMax(), BoxPicker.width(l.radiusMax()), l.offsetMax());
    }

    private List<Component> headerTip(int axis) {
        int r = host.radius()[axis];
        return List.of(tr("across", BoxPicker.AXES[axis], BoxPicker.width(r)), limitLine().withStyle(ChatFormatting.GRAY));
    }

    private List<Component> rowTip(boolean radius, boolean typeBox) {
        String w = which(radius);
        List<Component> tip = new ArrayList<>();
        tip.add(tr(w));
        tip.add(tr(w + ".info").withStyle(ChatFormatting.GRAY));
        tip.add(limitLine().withStyle(ChatFormatting.GRAY));
        Component n = note == null ? null : note.get();
        if (n != null) tip.add(n.copy().withStyle(ChatFormatting.GRAY));
        tip.addAll(ScreenKit.hints(typeBox ? NumberInput.typeHints() : spec(radius).hints(0)));
        return tip;
    }

    // ------------------------------------------------------------------ changes

    private NumberInput spec(boolean radius) {
        return host.limits().spec(radius);
    }

    private void step(boolean radius, int axis, int sign) {
        if (!host.editable()) return;
        int before = (radius ? host.radius() : host.offset())[axis];
        set(radius, axis, sign, (int) spec(radius).next(before, sign, NumberBox.shift(), NumberBox.ctrl()), null);
    }

    private void typed(boolean radius, int axis, NumberInput.Typed t) {
        if (!host.editable()) return;
        if (!t.ok()) {
            host.say(NumberBox.message(t, Long::toString));
            return;
        }
        int before = (radius ? host.radius() : host.offset())[axis];
        set(radius, axis, Long.compare(t.value(), before), (int) t.value(), t);
    }

    /** Moves one axis to {@code target}, keeps the box in its limits, says what happened and sends the change. */
    private void set(boolean radius, int axis, int sign, int target, NumberInput.Typed typed) {
        BoxPicker.Limits lim = host.limits();
        int[] r = host.radius().clone(), o = host.offset().clone();
        BoxPicker.Change c = BoxPicker.set(r, o, lim, host.anchor(), host.face(), radius, axis, target);
        String ax = BoxPicker.AXES[axis];
        boolean snapped = typed != null && c.after() != typed.asked();
        Component snapMsg = snapped ? NumberBox.message(new NumberInput.Typed(NumberInput.Result.SNAPPED, c.after(), typed.asked(), typed.text()), Long::toString) : null;
        if (!c.changed()) {
            if (snapMsg != null) host.say(snapMsg);
            else if (radius) host.say(sign > 0 ? tr("msg.radius_max", ax, lim.radiusMax()) : tr("msg.radius_min", ax));
            else host.say(lim.byReach() ? tr("msg.offset_reach", ax, lim.radiusMax()) : tr("msg.offset_max", ax, lim.offsetMax()));
            return;
        }
        host.store(r, o);
        if (snapMsg != null) host.say(snapMsg);
        else if (!radius) host.say(tr("msg.offset_set", ax, c.after()));
        else if (c.shifted()) host.say(tr("msg.radius_shifted", ax, c.after(), BoxPicker.width(c.after()), c.offsetAfter()));
        else host.say(tr("msg.radius_set", ax, c.after(), BoxPicker.width(c.after())));
        host.sendAxis(which(radius), axis, c.after() - c.before());
    }

    // ------------------------------------------------------------------ copy / paste / reset

    /** One copied box for every box-area screen, until the game closes. */
    private static int[] clipRad, clipOff;

    public void copy() {
        if (!host.ready()) return;
        clipRad = host.radius().clone();
        clipOff = host.offset().clone();
        host.say(tr("msg.copied", BoxPicker.size(clipRad)));
    }

    public void paste() {
        if (!host.editable()) return;
        if (clipRad == null) {
            host.say(tr("msg.paste_none"));
            return;
        }
        int[] r = clipRad.clone(), o = clipOff.clone();
        BoxPicker.clamp(r, o, host.limits(), host.anchor(), host.face());
        host.store(r, o);
        boolean same = Arrays.equals(r, clipRad) && Arrays.equals(o, clipOff);
        host.say(tr(same ? "msg.pasted" : "msg.pasted_cut", BoxPicker.size(r)));
        host.sendBox(r, o);
    }

    public void reset() {
        if (!host.editable()) return;
        int m = host.resetRadius();
        int[] r = {m, m, m}, o = new int[3];
        host.store(r, o);
        host.say(tr("msg.reset", BoxPicker.size(r)));
        host.sendReset();
    }

    public List<Component> copyTip() {
        return List.of(tr("copy"), tr("copy.info").withStyle(ChatFormatting.GRAY));
    }

    public List<Component> pasteTip() {
        return List.of(tr("paste"), clipRad == null ? tr("paste.none").withStyle(ChatFormatting.RED)
                        : tr("paste.has", BoxPicker.size(clipRad), clipOff[0], clipOff[1], clipOff[2]).withStyle(ChatFormatting.AQUA),
                tr("paste.info").withStyle(ChatFormatting.GRAY));
    }

    public List<Component> resetTip() {
        int m = host.resetRadius();
        return List.of(tr("reset"), tr("reset.info", m, BoxPicker.width(m)).withStyle(ChatFormatting.GRAY));
    }
}
