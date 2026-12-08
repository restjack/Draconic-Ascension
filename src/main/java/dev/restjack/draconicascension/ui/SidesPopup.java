package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Sides picker (#87) behind a button, for a screen with no room for the drawing (the Rift Magnet). The button has the
 * Sides icon ({@code ui/sides}); a click opens the full picker in a window over the screen. A click outside it, or its
 * x, closes it. The tooltip of the button lists the sides that are not Off.
 * <p>
 * Call {@link #add} last in the screen's build, so the window lies over everything else. Client only, Brandon's Core
 * screens.
 */
public final class SidesPopup {
    private static final String P = "ui.draconicascension.sides.";
    /** The open-picker icon (STYLE-GUIDE section 2). */
    public static final String ICON = "ui/sides";
    /** The list beside the drawing in the window. */
    private static final int LIST_W = 110;

    private boolean open;

    private SidesPopup() {}

    /**
     * Adds the 16 px button at (x, y) in {@code root} and the window (hidden until the button is clicked).
     * {@code codes}: the saved ints of the six sides, for the button's tooltip; {@code say}: the screen's status message.
     */
    public static GuiButton add(GuiToolkit tk, GuiElement<?> root, double x, double y, SidesPicker picker, Supplier<int[]> codes,
                                Consumer<Component> say) {
        SidesPopup p = new SidesPopup();
        GuiButton b = tk.createFlat3DButton(root, null).setTooltip(() -> p.buttonTip(picker, codes.get())).onPress(() -> {
            p.open = !p.open;
            say.accept(Component.translatable(P + (p.open ? "opened" : "closed")));
        });
        b.constrain(LEFT, relative(root.get(LEFT), x)).constrain(TOP, relative(root.get(TOP), y))
                .constrain(WIDTH, literal(16)).constrain(HEIGHT, literal(16));
        Constraints.bind(new GuiTexture(b, () -> FieldCrystalClient.TEX.get(ICON)), b);

        // a dim cover over the whole screen: a click on it closes the window
        Shade shade = new Shade(root, () -> {
            p.open = false;
            say.accept(Component.translatable(P + "closed"));
        });
        shade.setOpaque(true).setEnabled(() -> p.open);
        Constraints.bind(shade, root);

        int pw = picker.iso().size + 4 + LIST_W + 8, ph = 14 + picker.height(SidesPicker.Layout.FULL) + 4;
        GuiRectangle win = new GuiRectangle(root).setOpaque(true)
                .shadedRect(Palette.BG::accentLight, Palette.BG::accentDark, Palette.BG::fill);
        win.setEnabled(() -> p.open);
        win.constrain(LEFT, dynamic(() -> root.xMin() + Math.round((root.xSize() - pw) / 2)))
                .constrain(TOP, dynamic(() -> root.yMin() + Math.round((root.ySize() - ph) / 2)))
                .constrain(WIDTH, literal(pw)).constrain(HEIGHT, literal(ph));
        new GuiText(win, () -> Component.translatable(SideControl.LABEL)).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .constrain(LEFT, relative(win.get(LEFT), 5)).constrain(TOP, relative(win.get(TOP), 4))
                .constrain(WIDTH, literal(pw - 24)).constrain(HEIGHT, literal(9));
        GuiButton close = tk.createFlat3DButton(win, () -> Component.literal("x")).setTooltip(() -> List.of(Component.translatable(P + "close")))
                .onPress(() -> {
                    p.open = false;
                    say.accept(Component.translatable(P + "closed"));
                });
        close.constrain(RIGHT, relative(win.get(RIGHT), -3)).constrain(TOP, relative(win.get(TOP), 3))
                .constrain(WIDTH, literal(10)).constrain(HEIGHT, literal(10));
        picker.element(win, 4, 14, pw - 8, SidesPicker.Layout.FULL);
        return b;
    }

    /** "Sides", the sides that are not Off ("Out: Up, North"), "Click: open the picker". */
    private List<Component> buttonTip(SidesPicker picker, int[] codes) {
        List<Component> t = new ArrayList<>();
        t.add(Component.translatable(SideControl.LABEL));
        SideControl c = picker.control();
        boolean any = false;
        for (SideControl.Mode m : c.modes()) {
            if (m == SideControl.Mode.OFF) continue;
            List<String> names = new ArrayList<>();
            for (int w : SideFrame.WORLD_LIST) if (codes != null && w < codes.length && c.mode(codes[w]) == m) names.add(SidesPicker.worldName(w).getString());
            if (names.isEmpty()) continue;
            any = true;
            t.add(SidesPicker.word(m).append(": " + String.join(", ", names)).withStyle(ChatFormatting.GOLD));
        }
        if (!any) t.add(Component.translatable(P + "all_off").withStyle(ChatFormatting.GOLD));
        t.add(Component.translatable(P + (open ? "close.info" : "open.info")).withStyle(ChatFormatting.GRAY));
        return t;
    }

    /** The dim cover: eats clicks and hovers under the window, closes it on a click. */
    private static final class Shade extends GuiElement<Shade> implements BackgroundRender {
        private final Runnable onClick;

        Shade(@NotNull GuiParent<?> parent, Runnable onClick) {
            super(parent);
            this.onClick = onClick;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            r.rect(xMin(), yMin(), xSize(), ySize(), 0x90000000);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!isMouseOver()) return false;
            onClick.run();
            return true;
        }
    }
}
