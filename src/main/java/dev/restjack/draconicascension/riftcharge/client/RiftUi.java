package dev.restjack.draconicascension.riftcharge.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.gadget.client.GadgetView;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiIcons;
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
 * Shared pieces of the two Rift charging screens, in the flat look (#210, style guide 1b): 16 px flat icon toggles
 * (the picked blue when on), cycle buttons (click next, right-click back), a 2 s status flash,
 * and our own icons from textures/gui/rift_charge/ (tools/make_rift_charge_icons.py) through DA's BC GUI atlas.
 */
final class RiftUi {
    private RiftUi() {}

    /** Row accents (dark-theme values; text on the list goes through {@code ListColours.on}, #177). */
    static final int MARK = 0xFFFFD77A,
            VALUE = 0xFF7FE8DE, GOOD = 0xFF55E055, BAD = 0xFFE05555, WARN = 0xFFFFB040;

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

    /** 16 px flat toggle (#210): the picked blue with the icon when on, the plain flat button when off. */
    static GuiButton toggle(GuiToolkit kit, GuiElement<?> parent, Supplier<String> icon, Runnable press, Supplier<Boolean> state,
                            Supplier<List<Component>> tip) {
        return FlatButton.icon(parent, icon(icon)).onPress(press).setToggleMode(state).setTooltip(tip);
    }

    private static void inset(GuiRectangle r, GuiButton b) {
        r.constrain(LEFT, relative(b.get(LEFT), 1)).constrain(TOP, relative(b.get(TOP), 1))
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1));
    }

    /** Plain icon button: click = {@code next}, right-click = {@code back}. */
    static GuiButton button(GuiToolkit kit, GuiElement<?> parent, Supplier<String> icon, Runnable next, Runnable back, Supplier<List<Component>> tip) {
        return FlatButton.icon(parent, icon(icon)).setTooltip(tip) // #210: flat
                .onPress(next, GuiButton.LEFT_CLICK)
                .onPress(back, GuiButton.RIGHT_CLICK);
    }

    /** Green / red for both themes: the shared {@link GadgetView#good} (#176). */
    static ChatFormatting good(boolean on) {
        return GadgetView.good(on);
    }

    /**
     * #242: pinned slots, both themes: the summary's "2 pinned" and the slot frame. Dark theme gold (text) and pale gold
     * (frame); light theme the darker amber of the style guide (gold and pale gold near vanish on the light status box
     * and slots).
     */
    static final int PIN_TEXT_DARK = 0xFFFFAA00, PIN_FRAME_DARK = 0xFFFFD77A, PIN_LIGHT = 0xFFB06000;

    /** #242: the "N pinned" text colour (0xAARRGGBB) for the theme. */
    static int pinText(boolean dark) {
        return dark ? PIN_TEXT_DARK : PIN_LIGHT;
    }

    /** #242: the pinned slot's frame colour for the theme. */
    static int pinFrame(boolean dark) {
        return dark ? PIN_FRAME_DARK : PIN_LIGHT;
    }

    /** The shared {@link GadgetView#value} (#176). */
    static ChatFormatting value() {
        return GadgetView.value();
    }

    static MutableComponent onOff(GuiToolkit kit, boolean on) {
        return Component.translatable("screen.draconicascension.rift." + (on ? "on" : "off")).withStyle(good(on));
    }

    static String fit(Font font, String text, int width) {
        return Texts.trim(font, text, width);
    }

    /** #207: a two-line list row's lines, 1 px from the top and the bottom of the 18 px row. */
    static final int LINE1 = 1, LINE2 = 10;

    /**
     * #207: true when {@code head} (the names) and {@code tail} (a code, a rate, a place) fit on one line of {@code width}
     * pixels whole; else the row puts them on two lines, so the names are not cut while the row has room.
     */
    static boolean oneLine(Font font, String head, String tail, int width) {
        return !Texts.trimmed(font, head + tail, width);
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
            at = ScreenClock.millis();
            until = at + 2000;
        }

        Component get() {
            return ScreenClock.millis() < until ? text : null;
        }

        long age() {
            return ScreenClock.millis() - at;
        }
    }
}
