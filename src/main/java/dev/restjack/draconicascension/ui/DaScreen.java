package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.ModularGuiScreen;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;

/**
 * Base class of every DA screen made with Brandon's Core that has no item slots (#79). It lays the screen out and
 * draws it with {@link UiFont#current()}: the smooth font when the client option "Smooth screen text" is on, else the
 * game's pixel font. A screen only changes what it extends; its views keep measuring with {@code font()}. Item screens
 * use {@link DaContainerScreen}.
 */
public class DaScreen extends ModularGuiScreen {
    /** The font this screen was laid out with (picked when it opens). */
    private Font uiFont;

    public DaScreen(GuiProvider provider) {
        super(provider);
        this.uiFont = UiFont.current();
        UiFont.install(modularGui, this::fontOverride);
    }

    public DaScreen(GuiProvider provider, Screen parentScreen) {
        super(provider, parentScreen);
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
    }

    @Override
    public void resize(int width, int height) {
        super.resize(width, height);
        modularGui.onScreenInit(minecraft, uiFont, width, height);
    }
}
