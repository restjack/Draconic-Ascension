package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.ModularGuiContainer;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import net.minecraft.client.gui.Font;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/**
 * Base class of every DA screen made with Brandon's Core that has item slots (#79): as {@link DaScreen}, the screen is
 * laid out and drawn with {@link UiFont#current()} (smooth or pixel, the client option "Smooth screen text"). Item
 * counts on the slots stay Minecraft's.
 */
public class DaContainerScreen<T extends AbstractContainerMenu> extends ModularGuiContainer<T> {
    /** The font this screen was laid out with (picked when it opens). */
    private Font uiFont;

    public DaContainerScreen(T menu, Inventory inventory, ContainerGuiProvider<T> provider) {
        super(menu, inventory, provider);
        this.uiFont = UiFont.current();
        UiFont.install(modularGui, this::fontOverride);
    }

    /** The font every text on this screen is measured and drawn with. */
    public Font uiFont() {
        return uiFont;
    }

    private Font fontOverride() {
        return uiFont == minecraft.font ? null : uiFont;
    }

    @Override
    protected void init() {
        uiFont = UiFont.current();
        modularGui.onScreenInit(minecraft, uiFont, width, height);
        syncBounds();
    }

    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        modularGui.onScreenInit(minecraft, uiFont, width, height);
        syncBounds();
    }

    /** As Brandon's Core's own (private) one: the slots' origin follows the GUI's real box from the first frame. */
    private void syncBounds() {
        leftPos = (int) modularGui.getRoot().xMin();
        topPos = (int) modularGui.getRoot().yMin();
    }
}
