package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * A row of joined buttons where one is picked (Off / In / Out / Both; Allow / Deny / Off; Nearest / Take
 * turns) (#187). Each part is as wide as its word plus a margin; the picked one is purple, as a pressed button. The same
 * colours in both themes (they are buttons, white text on grey or purple). Client only, Brandon's Core.
 * <p>
 * #189: {@link #usable} greys out parts that can't be picked (a Weave Thread's redstone Out); their tooltip says why.
 */
public final class SegmentStrip extends GuiElement<SegmentStrip> implements BackgroundRender {
    /** The space on each side of a word. */
    public static final int PAD = 3;
    private static final int FILL = 0xFF8B8B8B, LIGHT = 0xFFC8C8C8, DARK = 0xFF555555,
            ON = 0xFF6B6BB0, ON_LIGHT = 0xFFA0A0E0, ON_DARK = 0xFF333366, HOVER = 0xFF9C9CC8;

    private final List<Supplier<Component>> words;
    private final IntSupplier picked;
    private final IntConsumer pick;
    private java.util.function.IntPredicate usable = k -> true;
    private double mx = -1, my = -1;

    /** {@code words}: each part's word; {@code picked}: the picked part's index; {@code pick}: a click on a part; {@code tip}: a part's tooltip. */
    public SegmentStrip(@NotNull GuiParent<?> parent, List<Supplier<Component>> words, IntSupplier picked, IntConsumer pick,
                        IntFunction<List<Component>> tip) {
        super(parent);
        this.words = words;
        this.picked = picked;
        this.pick = pick;
        setTooltip(() -> {
            int k = at(mx);
            return k < 0 || !isMouseOver() ? List.of() : tip.apply(k);
        });
    }

    /** #189: which parts may be picked; the others are greyed and do nothing on a click. */
    public SegmentStrip usable(java.util.function.IntPredicate usable) {
        this.usable = usable;
        return this;
    }

    /** The strip's width for these words. */
    public static int width(Font font, List<Supplier<Component>> words) {
        int w = 0;
        for (Supplier<Component> s : words) w += font.width(s.get()) + 2 * PAD;
        return w;
    }

    private int at(double x) {
        Font f = UiFont.current();
        double px = xMin();
        double total = width(f, words), scale = total > 0 ? xSize() / total : 1;
        for (int k = 0; k < words.size(); k++) {
            double w = (f.width(words.get(k).get()) + 2 * PAD) * scale;
            if (x >= px && x < px + w) return k;
            px += w;
        }
        return -1;
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        mx = mouseX;
        my = mouseY;
        Font f = r.font();
        double total = width(f, words), scale = total > 0 ? xSize() / total : 1;
        int hover = isMouseOver() ? at(mouseX) : -1, sel = picked.getAsInt();
        double x = xMin();
        r.rect(xMin(), yMin(), xSize(), ySize(), 0xFF000000);
        for (int k = 0; k < words.size(); k++) {
            Component word = words.get(k).get();
            double w = (f.width(word) + 2 * PAD) * scale;
            boolean on = k == sel, ok = usable.test(k);
            r.shadedRect(x + (k == 0 ? 1 : 0), yMin() + 1, w - (k == 0 ? 1 : 0) - (k == words.size() - 1 ? 1 : 0), ySize() - 2, 1,
                    on ? ON_LIGHT : LIGHT, on ? ON_DARK : DARK, on ? ON : k == hover && ok ? HOVER : FILL);
            r.drawString(word.getString(), x + (w - f.width(word)) / 2.0, yMin() + (ySize() - 8) / 2.0, ok ? 0xFFFFFFFF : 0xFF5A5A5A, ok);
            x += w;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isMouseOver() || button != 0) return false;
        int k = at(mouseX);
        if (k < 0) return false;
        if (!usable.test(k)) return true;
        pick.accept(k);
        UiSounds.Client.click();
        return true;
    }
}
