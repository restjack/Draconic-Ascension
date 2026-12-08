package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongFunction;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * The typed-value box of the number input (#88) for Brandon's Core screens: a text field that shows the setting's
 * value; click it to type an exact value ("2.5M", "64", "1,000", "max"), Enter or clicking away sets it. The value
 * is read and clamped by {@link NumberInput#typed}; an unchanged text does nothing. Client only.
 * <p>
 * Also the held keys for minus / plus ({@link #shift()}, {@link #ctrl()}) and the shared status messages
 * ({@link #message}).
 */
public final class NumberBox {
    private NumberBox() {}

    /** Characters a typed value may hold (digits, sign, point, commas, spaces, suffixes, words like "max"). */
    private static final String ALLOWED = "[0-9A-Za-z.,_ +:\\-∞]*";

    private static final class State {
        String text = "";
        boolean wasFocused;
    }

    /**
     * A text field for the setting {@code spec} gives (asked for each typed value, so tier limits stay current).
     * {@code current} is the setting now, {@code shown} how the box writes it when not typing (e.g.
     * {@code Long::toString}); {@code apply} gets each typed value that changed the text (BAD included, so the screen
     * can say so). The caller places {@code container()} and sets its tooltip.
     */
    public static GuiTextField.TextField create(GuiToolkit toolkit, GuiElement<?> parent, Supplier<NumberInput> spec, LongSupplier current,
                                                LongFunction<String> shown, Consumer<NumberInput.Typed> apply) {
        return create(toolkit, parent, (Function<String, NumberInput.Typed>) text -> spec.get().typed(text), current, shown, apply);
    }

    /**
     * The same box with the setting's own reader, for a value shown in another unit than it is saved in (the Sensor's
     * hours "06:00" and scan time "0.25 s", #118). {@code read} turns the typed text into a value, clamped.
     */
    public static GuiTextField.TextField create(GuiToolkit toolkit, GuiElement<?> parent, Function<String, NumberInput.Typed> read,
                                                LongSupplier current, LongFunction<String> shown, Consumer<NumberInput.Typed> apply) {
        GuiTextField.TextField tf = toolkit.createTextField(parent);
        GuiTextField field = tf.field();
        State st = new State();
        field.setMaxLength(16).setFilter(v -> v.matches(ALLOWED));
        field.setTextState(TextState.create(() -> {
            boolean focused = field.isFocused();
            if (focused && !st.wasFocused) st.text = shown.apply(current.getAsLong()); // start from the value
            st.wasFocused = focused;
            return focused ? st.text : shown.apply(current.getAsLong());
        }, v -> st.text = v));
        field.setOnEditComplete(() -> {
            String typed = st.text;
            st.wasFocused = false;
            if (typed.isBlank() || typed.equals(shown.apply(current.getAsLong()))) return;
            apply.accept(read.apply(typed));
        });
        field.setEnterPressed(() -> field.setFocus(false));
        // #150: Esc while typing drops the typed text and keeps the screen open (the field itself lets Esc through)
        Constraints.bind(new EscKey(tf.container(), field, () -> st.text = shown.apply(current.getAsLong())), tf.container());
        return tf;
    }

    /**
     * #150: Esc while typing drops the typed text and keeps the screen open (the field itself lets Esc through, and
     * the screen would close). Invisible, sized like the box; {@code reset} puts the value back so the edit-complete
     * hook sees no change.
     */
    private static final class EscKey extends GuiElement<EscKey> {
        private final GuiTextField field;
        private final Runnable reset;

        EscKey(GuiElement<?> parent, GuiTextField field, Runnable reset) {
            super(parent);
            this.field = field;
            this.reset = reset;
        }

        @Override
        public boolean keyPressed(int key, int scancode, int modifiers) {
            if (key != GLFW.GLFW_KEY_ESCAPE || !field.isFocused()) return false;
            reset.run();
            field.setFocus(false);
            return true;
        }
    }

    /** Shift held (steps of 10, or 16 for item counts). */
    public static boolean shift() {
        return Minecraft.getInstance().hasShiftDown();
    }

    /** Ctrl held (steps of 100, or 64 for item counts). */
    public static boolean ctrl() {
        return Minecraft.getInstance().hasControlDown();
    }

    /**
     * The shared status line for a typed value that was not set as typed: "Can't read ..." (BAD) or "... is out of
     * range: set to ..." (SNAPPED); null for SET (the screen says its own "set to" line). {@code shown} writes a
     * value.
     */
    public static Component message(NumberInput.Typed t, LongFunction<String> shown) {
        return switch (t.result()) {
            case BAD -> Component.translatable(NumberInput.MSG_BAD, t.text().trim());
            case SNAPPED -> Component.translatable(NumberInput.MSG_SNAPPED, t.text().trim(), shown.apply(t.value()));
            case SET -> null;
        };
    }
}
