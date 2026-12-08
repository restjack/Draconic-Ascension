package dev.restjack.draconicascension.riftcharge.client;

import dev.restjack.draconicascension.ui.Texts;
import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Shared pieces of the two Rift charging screens, in the Fusion Conductor / Field Crystal style: 16 px icon toggles
 * (green when on; dimmed with a red corner when off), cycle buttons (click next, right-click back), a 2 s status flash,
 * and our own icons from textures/gui/rift_charge/ (tools/make_rift_charge_icons.py) through DA's BC GUI atlas.
 */
final class RiftUi {
    private RiftUi() {}

    static final int LIST_BG = 0xFF1A1A1A, LIST_EDGE = 0xFF555555, LIST_TEXT = 0xFFD0D0D0, DIM = 0xFF8A8A8A, MARK = 0xFFFFD77A,
            VALUE = 0xFF7FE8DE, GOOD = 0xFF55E055, BAD = 0xFFE05555, WARN = 0xFFFFB040, LOCATE_ON = 0xFF6A2FA8;

    static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    static Supplier<Material> icon(Supplier<String> name) {
        return () -> icon(name.get());
    }

    /** "rift_charge/x" by default, or a full path under textures/gui/ ("gadget/area"). */
    static Material icon(String name) {
        return FieldCrystalClient.TEX.get(name.contains("/") ? name : "rift_charge/" + name);
    }

    /** 16 px toggle: green with the icon when on; dimmed icon plus a red corner when off. */
    static GuiButton toggle(GuiToolkit kit, GuiElement<?> parent, Supplier<String> icon, Runnable press, Supplier<Boolean> state,
                            Supplier<List<Component>> tip) {
        GuiButton button = kit.createFlat3DButton(parent, null).onPress(press).setToggleMode(state).setTooltip(tip);
        inset(new GuiRectangle(button).fill(0xB040C040).setEnabled(state), button);
        Constraints.bind(new GuiTexture(button, icon(icon)), button);
        inset(new GuiRectangle(button).fill(0x90202020).setEnabled(() -> !state.get()), button);
        new GuiRectangle(button).fill(0xFFD03030).setEnabled(() -> !state.get())
                .constrain(RIGHT, relative(button.get(RIGHT), -1)).constrain(BOTTOM, relative(button.get(BOTTOM), -1))
                .constrain(WIDTH, literal(4)).constrain(HEIGHT, literal(4));
        return button;
    }

    private static void inset(GuiRectangle r, GuiButton b) {
        r.constrain(LEFT, relative(b.get(LEFT), 1)).constrain(TOP, relative(b.get(TOP), 1))
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1));
    }

    /** Plain icon button: click = {@code next}, right-click = {@code back}. */
    static GuiButton button(GuiToolkit kit, GuiElement<?> parent, Supplier<String> icon, Runnable next, Runnable back, Supplier<List<Component>> tip) {
        GuiButton b = kit.createFlat3DButton(parent, null).setTooltip(tip)
                .onPress(next, GuiButton.LEFT_CLICK)
                .onPress(back, GuiButton.RIGHT_CLICK);
        Constraints.bind(new GuiTexture(b, icon(icon)), b);
        return b;
    }

    /** Green / red that stays readable on both themes' status box. */
    static ChatFormatting good(boolean on) {
        return on ? (BCConfig.darkMode ? ChatFormatting.GREEN : ChatFormatting.DARK_GREEN)
                : (BCConfig.darkMode ? ChatFormatting.RED : ChatFormatting.DARK_RED);
    }

    static ChatFormatting value() {
        return BCConfig.darkMode ? ChatFormatting.AQUA : ChatFormatting.DARK_BLUE;
    }

    static MutableComponent onOff(GuiToolkit kit, boolean on) {
        return Component.translatable("screen.draconicascension.rift." + (on ? "on" : "off")).withStyle(good(on));
    }

    static String fit(Font font, String text, int width) {
        return Texts.trim(font, text, width);
    }

    /**
     * "name  owner" in {@code width} pixels (#153): each part is trimmed on its own with {@link Texts#splitRight}, so a
     * long name no longer hides the owner. The name keeps at least 40 px, the owner at least 30 px.
     */
    static String nameAndOwner(Font font, String name, String owner, int width) {
        String gap = "  ";
        int room = width - font.width(gap);
        int ownerW = Texts.splitRight(font, room, List.of(name), List.of(owner), 40, 30);
        return fit(font, name, room - ownerW) + gap + fit(font, owner, ownerW);
    }

    /** "Status box" message: shown 2 s after a click, then the screen's own summary comes back. */
    static final class Flash {
        private Component text;
        private long until, at;

        void show(Component c) {
            text = c;
            at = System.currentTimeMillis();
            until = at + 2000;
        }

        Component get() {
            return System.currentTimeMillis() < until ? text : null;
        }

        long age() {
            return System.currentTimeMillis() - at;
        }
    }
}
