package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * A small window that opens at the control that opened it (a colour chip, a Filter, Speed or More button), with a
 * title and an x (#187, #197). A click outside it closes it and does nothing else; so does its x, and the screen's Esc
 * ({@link #close}). It stays inside the screen. The screen builds the window's content in the box {@link #attach}
 * returns, at positions inside it (y 14 and down, under the title).
 * <p>
 * Call {@link #attach} last in the screen's build, so the window lies over everything. Client only, Brandon's Core.
 */
public final class AnchorPopup {
    private final int w, h;
    private boolean open;
    /** The wanted top left, from the screen's top left. */
    private double ax, ay;

    private AnchorPopup(int w, int h) {
        this.w = w;
        this.h = h;
    }

    /** A window {@code w} x {@code h} (title included). */
    public static AnchorPopup of(int w, int h) {
        return new AnchorPopup(w, h);
    }

    public int width() {
        return w;
    }

    public int height() {
        return h;
    }

    /** Opens it with its top left at (x, y) from the screen's top left (moved in to stay inside the screen). */
    public void openAt(double x, double y) {
        ax = x;
        ay = y;
        open = true;
    }

    public void close() {
        open = false;
    }

    public boolean isOpen() {
        return open;
    }

    /** Adds the cover and the window to {@code root}; returns the window, for its content. Call last. */
    public GuiElement<?> attach(GuiToolkit tk, GuiElement<?> root, Supplier<Component> title) {
        Cover cover = new Cover(root, this::close);
        cover.setOpaque(true).setEnabled(() -> open);
        Constraints.bind(cover, root);
        // #197: own flat frame and a centred close X
        Frame box = new Frame(root);
        box.setOpaque(true);
        box.setEnabled(() -> open);
        box.constrain(LEFT, dynamic(() -> root.xMin() + clamp(ax, root.xSize() - w)))
                .constrain(TOP, dynamic(() -> root.yMin() + clamp(ay, root.ySize() - h)))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        new GuiText(box, title).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                .constrain(LEFT, relative(box.get(LEFT), 5)).constrain(TOP, relative(box.get(TOP), 3))
                .constrain(WIDTH, literal(w - 22)).constrain(HEIGHT, literal(9));
        GuiButton x = FlatButton.close(box)
                .setTooltip(() -> List.of(Component.translatable("ui.draconicascension.popup.close"))).onPress(this::close);
        x.constrain(RIGHT, relative(box.get(RIGHT), -2)).constrain(TOP, relative(box.get(TOP), 2))
                .constrain(WIDTH, literal(10)).constrain(HEIGHT, literal(10));
        return box;
    }

    private static double clamp(double v, double max) {
        return Math.round(Math.max(2, Math.min(v, max - 2)));
    }

    /** The window's flat frame (#197), title band 12 px. */
    private static final class Frame extends GuiElement<Frame> implements BackgroundRender {
        Frame(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            FlatButton.frame(r, xMin(), yMin(), xSize(), ySize(), 12);
        }
    }

    /** A faint cover over the screen: eats clicks and hovers under the window, closes it on a click. */
    private static final class Cover extends GuiElement<Cover> implements BackgroundRender {
        private final Runnable onClick;

        Cover(@NotNull GuiParent<?> parent, Runnable onClick) {
            super(parent);
            this.onClick = onClick;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            r.rect(xMin(), yMin(), xSize(), ySize(), 0x28000000);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!isMouseOver()) return false;
            onClick.run();
            return true;
        }
    }
}
