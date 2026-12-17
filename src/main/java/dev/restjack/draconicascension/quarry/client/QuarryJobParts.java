package dev.restjack.draconicascension.quarry.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** #534: small parts of the Quarry screen's Jobs tab: the card's background, its progress bar, and the map's legend. Client only. */
final class QuarryJobParts {
    private QuarryJobParts() {}

    /** The card behind the Jobs tab's top lines. */
    static final class Card extends GuiElement<Card> implements BackgroundRender {
        Card(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            FlatButton.card(r, xMin(), yMin(), xSize(), ySize());
        }
    }

    /** A thin progress bar: {@code done} (0 to 1) filled in {@code colour}. */
    static final class Bar extends GuiElement<Bar> implements BackgroundRender {
        private final DoubleSupplier done;
        private final IntSupplier colour;

        Bar(@NotNull GuiParent<?> parent, DoubleSupplier done, IntSupplier colour) {
            super(parent);
            this.done = done;
            this.colour = colour;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            r.rect(xMin(), yMin(), xSize(), ySize(), QuarryJobMap.WAITING);
            double d = Math.max(0, Math.min(1, done.getAsDouble()));
            if (d > 0) r.rect(xMin(), yMin(), Math.max(1, Math.round(xSize() * d)), ySize(), colour.getAsInt());
        }
    }

    /** One legend entry: its colour and its word. */
    record Key(int colour, Supplier<Component> word, Supplier<Boolean> shown) {}

    /** The legend's step: the square, the space after it, and the space after an entry's word. */
    static final int SQUARE = 5, AFTER_SQUARE = 3, AFTER_WORD = 8;

    /** The map's legend in one row: a coloured square and a word per entry. */
    static final class Legend extends GuiElement<Legend> implements BackgroundRender {
        private final List<Key> keys;

        Legend(@NotNull GuiParent<?> parent, List<Key> keys) {
            super(parent);
            this.keys = keys;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin();
            int text = ListColours.text();
            for (Key k : keys) {
                if (!k.shown().get()) continue;
                r.rect(x, yMin() + 1, SQUARE, SQUARE, k.colour());
                x += SQUARE + AFTER_SQUARE;
                String w = k.word().get().getString();
                r.drawString(w, x, yMin(), text, false);
                x += r.font().width(w) + AFTER_WORD;
            }
        }
    }
}
