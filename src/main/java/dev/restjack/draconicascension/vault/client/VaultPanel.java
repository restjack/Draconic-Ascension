package dev.restjack.draconicascension.vault.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * A drawn part of the vault screen (run 2f) that lays out its own clickable spots while it draws ("hits"): each hit has
 * a rectangle, a tooltip and a click handler (given the mouse button). The last frame's hits answer clicks and
 * tooltips, so the controls and their pictures can't drift apart. Style rule: every hit has a tooltip, and every
 * click handler shows a message (the handlers call the screen's {@code show}).
 */
abstract class VaultPanel extends GuiElement<VaultPanel> implements BackgroundRender {
    record Hit(double x, double y, double w, double h, Supplier<List<Component>> tip, IntConsumer click) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private List<Hit> hits = new ArrayList<>(), building = new ArrayList<>();
    protected double mx, my;

    VaultPanel(@NotNull GuiParent<?> parent) {
        super(parent);
        // never null: Brandon's tooltip handler reads the list (an empty one lets the slots' item tooltips show)
        setTooltip(() -> {
            Hit h = hovered();
            List<Component> l = h == null ? defaultTip() : h.tip() == null ? null : h.tip().get();
            return l == null ? List.of() : l;
        });
    }

    /** Tooltip away from every hit (null or empty: none). */
    protected List<Component> defaultTip() {
        return null;
    }

    /** Draws the panel and adds its hits with {@link #hit}. */
    protected abstract void draw(GuiRender r, double x, double y, double w, double h);

    protected void hit(double x, double y, double w, double h, Supplier<List<Component>> tip, IntConsumer click) {
        building.add(new Hit(x, y, w, h, tip, click));
    }

    protected boolean hover(double x, double y, double w, double h) {
        return isMouseOver() && mx >= x && mx < x + w && my >= y && my < y + h;
    }

    Hit hovered() {
        if (!isMouseOver()) return null;
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).contains(mx, my)) return hits.get(i);
        return null;
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        mx = mouseX;
        my = mouseY;
        building = new ArrayList<>();
        draw(r, xMin(), yMin(), xSize(), ySize());
        hits = building;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isMouseOver()) return false;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (h.contains(mouseX, mouseY)) {
                if (h.click() != null) {
                    click();
                    h.click().accept(button);
                }
                return true;
            }
        }
        return consumesClicks();
    }

    /** Whether a click on the panel away from every hit is eaten (a solid panel) or passes through. */
    protected boolean consumesClicks() {
        return false;
    }

    static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
    }

    // ------------------------------------------------------------------ text helpers

    static String fit(Font font, String s, int w) {
        if (font.width(s) <= w) return s;
        while (s.length() > 1 && font.width(s + "...") > w) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    /** Wrapped text; returns the height used. Lines past {@code maxLines} are left out (tooltips carry the whole text). */
    static int wrap(GuiRender r, Component text, double x, double y, int w, int colour, int maxLines) {
        int n = 0;
        for (var line : r.font().split(text, Math.max(10, w))) {
            if (n >= maxLines) break;
            r.drawString(line, x, y + n * 10, colour, false);
            n++;
        }
        return n * 10;
    }

    static int lines(Font font, Component text, int w) {
        return font.split(text, Math.max(10, w)).size();
    }
}
