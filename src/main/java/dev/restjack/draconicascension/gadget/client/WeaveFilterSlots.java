package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.ui.FilterEditor;
import dev.restjack.draconicascension.ui.FilterList;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.weave.WeaveLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** The Filter window's nine sunken slots: an item's icon, or "@" / "#" for a mod or tag; right-click one to remove it. */
final class WeaveFilterSlots extends GuiElement<WeaveFilterSlots> implements BackgroundRender {
    private final WeaveView view;
    static final int SLOT = 14;
    private double mx = -1, my = -1;

    WeaveFilterSlots(WeaveView view, @NotNull GuiParent<?> parent) {
        super(parent);
        this.view = view;
        setTooltip(() -> {
            int k = slotAt(mx, my);
            List<String> f = WeaveView.filterOf(view.data(view.popTgt));
            if (k < 0) return List.of();
            if (k >= f.size()) return List.of(view.tk.translate("fslot.empty"), view.tk.translate("fslot.empty.info2").withStyle(ChatFormatting.GRAY));
            return view.withHints(List.of(FilterEditor.describe(f.get(k), FilterList.ITEMS)), KeyHints.of().rightClick(WeaveView.HK + "hint.remove_entry"));
        });
    }

    private int slotAt(double x, double y) {
        if (!isMouseOver()) return -1;
        int k = (int) Math.floor((x - xMin()) / SLOT);
        return k >= 0 && k < WeaveLogic.CARD_FILTER_MAX ? k : -1;
    }

    private ItemStack icon(String entry) {
        Identifier id = Identifier.tryParse(entry);
        if (id == null || entry.startsWith("@") || entry.startsWith("#")) return ItemStack.EMPTY;
        var item = BuiltInRegistries.ITEM.getOptional(id);
        if (item.isPresent() && item.get() != net.minecraft.world.item.Items.AIR) return new ItemStack(item.get());
        var fl = BuiltInRegistries.FLUID.getOptional(id);
        return fl.map(f -> new ItemStack(f.getBucket())).orElse(ItemStack.EMPTY);
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        mx = mouseX;
        my = mouseY;
        List<String> f = WeaveView.filterOf(view.data(view.popTgt));
        int hover = slotAt(mouseX, mouseY);
        for (int k = 0; k < WeaveLogic.CARD_FILTER_MAX; k++) {
            double x = xMin() + k * SLOT;
            // #187: sunken slots in the theme's slot colours (they were white boxes)
            r.shadedRect(x, yMin(), SLOT - 1, SLOT, 1, Palette.Slot.accentDark(), Palette.Slot.accentLight(), Palette.Slot.fill());
            if (k == hover) r.rect(x + 1, yMin() + 1, SLOT - 3, SLOT - 2, 0x40FFFFFF);
            if (k >= f.size()) continue;
            ItemStack st = icon(f.get(k));
            if (!st.isEmpty()) r.renderItem(st, x + 0.5, yMin() + 1, 12);
            else {
                String t = f.get(k).startsWith("#") ? "#" : f.get(k).startsWith("@") ? "@" : "?";
                r.drawString(t, x + (SLOT - 1 - r.font().width(t)) / 2.0, yMin() + 3, Palette.Slot.text(), false);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int k = slotAt(mouseX, mouseY);
        if (k < 0) return false;
        if (button == 1 && k < WeaveView.filterOf(view.data(view.popTgt)).size()) {
            view.sendTo(view.popTgt, "fdel", m -> m.addProperty("k", k));
            UiSounds.Client.click();
        }
        return true;
    }
}
