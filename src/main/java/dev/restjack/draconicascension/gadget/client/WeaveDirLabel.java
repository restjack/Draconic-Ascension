package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.weave.WeaveSides;
import org.jetbrains.annotations.NotNull;

/** #195: the row's direction, an HD arrow and "In" / "Out". */
final class WeaveDirLabel extends GuiElement<WeaveDirLabel> implements BackgroundRender {
    private final WeaveView view;
    private final java.util.function.IntSupplier dir;

    WeaveDirLabel(WeaveView view, @NotNull GuiParent<?> parent, java.util.function.IntSupplier dir) {
        super(parent);
        this.view = view;
        this.dir = dir;
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        boolean in = dir.getAsInt() == WeaveSides.IN;
        int col = Palette.BG.text();
        (in ? FlatButton.ARROW_DOWN : FlatButton.ARROW_UP).draw(r, xMin(), yMin(), col);
        r.drawString(view.dirName(dir.getAsInt()), xMin() + WeaveIoLayout.DIR_TEXT, yMin(), col, false);
    }
}
