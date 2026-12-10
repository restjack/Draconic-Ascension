package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * #210 (#196): flat item slots under Brandon's Core's {@link GuiSlots} (container screens: Rift Charger, Rift Tank). Make it
 * with {@link #under} before the slots, so it draws first; then {@link #add} each {@code GuiSlots}: the slots lose their
 * bevelled texture and this draws a {@link FlatButton#slot} under every slot (18 px steps, no spacing). Client only.
 */
public final class FlatSlots extends GuiElement<FlatSlots> implements BackgroundRender {
    private final List<GuiSlots> slots = new ArrayList<>();

    private FlatSlots(@NotNull GuiParent<?> parent) {
        super(parent);
    }

    /** The backing for {@code parent}'s slots; call before the slots are made. */
    public static FlatSlots under(GuiElement<?> parent) {
        FlatSlots b = new FlatSlots(parent);
        Constraints.bind(b, parent);
        return b;
    }

    /** Draws {@code s}'s slots flat; returns it. */
    public GuiSlots add(GuiSlots s) {
        s.setSlotTexture((Function<Slot, Material>) slot -> null);
        slots.add(s);
        return s;
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        for (GuiSlots s : slots) {
            if (!s.isEnabled()) continue;
            int cols = (int) Math.round(s.xSize() / 18), rows = (int) Math.round(s.ySize() / 18);
            for (int y = 0; y < rows; y++)
                for (int x = 0; x < cols; x++) FlatButton.slot(r, s.xMin() + x * 18, s.yMin() + y * 18);
        }
    }
}
