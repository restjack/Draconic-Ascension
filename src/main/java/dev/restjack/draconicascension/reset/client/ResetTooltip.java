package dev.restjack.draconicascension.reset.client;

import dev.restjack.draconicascension.reset.ModularReset;
import dev.restjack.draconicascension.reset.Resets;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * #612: the crafting result of a reset (a modular item alone in the grid, the same item in the result) says what the
 * reset does: energy, settings and identity are lost, modules come back to the inventory.
 */
public final class ResetTooltip {
    private ResetTooltip() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ResetTooltip::onTooltip);
    }

    private static void onTooltip(ItemTooltipEvent e) {
        if (!(Minecraft.getInstance().screen instanceof AbstractContainerScreen<?> screen)) return;
        if (!(screen.getMenu() instanceof AbstractCraftingMenu menu)) return;
        Slot hovered = screen.getSlotUnderMouse();
        if (hovered == null || hovered != menu.getResultSlot() || hovered.getItem() != e.getItemStack()) return;
        ItemStack in = ItemStack.EMPTY;
        for (Slot s : menu.getInputGridSlots()) {
            if (!s.hasItem()) continue;
            if (!in.isEmpty()) return;
            in = s.getItem();
        }
        ItemStack out = e.getItemStack();
        if (in.isEmpty() || !in.is(out.getItem()) || !ModularReset.resettable(in) || in.getComponentsPatch().equals(out.getComponentsPatch())) return;
        e.getToolTip().add(Component.translatable(Resets.KEY_LOST).withStyle(ChatFormatting.GOLD));
        e.getToolTip().add(Component.translatable(Resets.KEY_BACK).withStyle(ChatFormatting.GRAY));
    }
}
