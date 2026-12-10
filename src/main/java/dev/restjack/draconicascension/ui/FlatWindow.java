package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import org.jetbrains.annotations.NotNull;

/**
 * The root window of a flat screen (#241, style guide 1b): a movable window drawn with {@link FlatButton#panel} (soft
 * shadow, rounded panel, 1 px edge) in place of Brandon's Core's bevelled {@code background_dynamic}. Every flat screen
 * returns {@link #root} from {@code createRootElement}, so no flat screen sits in a bevelled frame. The side column's
 * tab follows with {@link SideButtons#flat}. Client only.
 */
public final class FlatWindow extends GuiElement<FlatWindow> implements BackgroundRender {
    private FlatWindow(@NotNull GuiParent<?> parent) {
        super(parent);
    }

    /** A movable root (drag handle 3 px, cursors on) with the flat window behind its content. */
    public static GuiManipulable root(ModularGui gui) {
        GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
        Constraints.bind(new FlatWindow(root.getContentElement()), root.getContentElement());
        return root;
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        FlatButton.panel(r, xMin(), yMin(), xSize(), ySize());
    }
}
