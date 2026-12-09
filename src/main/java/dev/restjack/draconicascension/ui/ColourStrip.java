package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.IntSupplier;
import java.util.function.IntUnaryOperator;

/**
 * The 16 colour swatches in two rows of eight, for picking a channel colour (#187). The current colour has a white
 * frame; a white dot marks a colour already used (on the network); a locked colour (above the tier's count) is
 * greyed out and its tooltip says why. One click picks a colour. Client only, Brandon's Core.
 */
public final class ColourStrip extends GuiElement<ColourStrip> implements BackgroundRender {
    /** A swatch and the gap after it. */
    public static final int SW = 12, GAP = 1, PER_ROW = 8;
    /** The strip's size. */
    public static final int WIDTH = PER_ROW * (SW + GAP) - GAP, HEIGHT = 2 * (SW + GAP) - GAP;

    private final int[] order;
    private final IntUnaryOperator rgb;
    private final IntSupplier current;
    private final IntPredicate used, locked;
    private final IntConsumer pick;
    private double mx = -1, my = -1;

    /**
     * {@code order}: the colours (ids) in swatch order; {@code rgb}: an id's colour; {@code current}: the picked id;
     * {@code used} / {@code locked}: marks; {@code pick}: a click on a free colour; {@code tip}: an id's tooltip.
     */
    public ColourStrip(@NotNull GuiParent<?> parent, int[] order, IntUnaryOperator rgb, IntSupplier current, IntPredicate used,
                       IntPredicate locked, IntConsumer pick, IntFunction<List<Component>> tip) {
        super(parent);
        this.order = order;
        this.rgb = rgb;
        this.current = current;
        this.used = used;
        this.locked = locked;
        this.pick = pick;
        setTooltip(() -> {
            int k = at(mx, my);
            return k < 0 ? List.of() : tip.apply(order[k]);
        });
    }

    private int at(double x, double y) {
        if (!isMouseOver()) return -1;
        int c = (int) Math.floor((x - xMin()) / (SW + GAP)), r = (int) Math.floor((y - yMin()) / (SW + GAP));
        int k = r * PER_ROW + c;
        return c >= 0 && c < PER_ROW && r >= 0 && r < 2 && k < order.length ? k : -1;
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        mx = mouseX;
        my = mouseY;
        int hover = at(mouseX, mouseY);
        for (int k = 0; k < order.length && k < 2 * PER_ROW; k++) {
            int id = order[k];
            double x = xMin() + (k % PER_ROW) * (SW + GAP), y = yMin() + (k / PER_ROW) * (SW + GAP);
            boolean lock = locked.test(id);
            r.borderRect(x, y, SW, SW, 1, 0xFF000000 | rgb.applyAsInt(id), 0xFF000000);
            if (lock) {
                r.rect(x + 1, y + 1, SW - 2, SW - 2, 0xB0909090);
                continue;
            }
            if (id == current.getAsInt()) {
                r.borderRect(x + 1, y + 1, SW - 2, SW - 2, 1, 0, 0xFFFFFFFF);
            }
            if (used.test(id)) {
                r.rect(x + SW - 5, y + SW - 5, 4, 4, 0xFF000000);
                r.rect(x + SW - 4, y + SW - 4, 2, 2, 0xFFFFFFFF);
            }
            if (k == hover) r.borderRect(x - 1, y - 1, SW + 2, SW + 2, 1, 0, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int k = at(mouseX, mouseY);
        if (k < 0 || button != 0) return false;
        if (locked.test(order[k])) return true; // its tooltip says why
        pick.accept(order[k]);
        UiSounds.Client.click();
        return true;
    }
}
