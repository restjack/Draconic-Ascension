package dev.restjack.draconicascension.deco.client;

import dev.restjack.draconicascension.deco.LightShapeNet;
import dev.restjack.draconicascension.deco.LightShapes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The crystal light shape picker: all 36 shapes as 3D item icons in the light's tier (A-H, then forms 1-28), the
 * current one outlined. A click sends {@link LightShapeNet.Pick} and closes; the server checks it.
 */
public class LightShapeScreen extends Screen {
    private static final int COLS = 9, CELL = 36, ICON = 2;

    private final ItemStack[] icons = new ItemStack[LightShapes.COUNT];
    private final @Nullable InteractionHand hand;
    private final @Nullable BlockPos pos;
    private final int current;

    public LightShapeScreen(ItemStack light, @Nullable InteractionHand hand, @Nullable BlockPos pos, int current) {
        super(Component.translatable("screen.draconicascension.light_shape"));
        this.hand = hand;
        this.pos = pos;
        this.current = current;
        for (int i = 0; i < icons.length; i++) {
            icons[i] = light.copyWithCount(1);
            LightShapeNet.setShape(icons[i], i);
        }
    }

    private int left() {
        return (width - COLS * CELL) / 2;
    }

    private int top() {
        return (height - rows() * CELL) / 2 + 6;
    }

    private static int rows() {
        return (LightShapes.COUNT + COLS - 1) / COLS;
    }

    private int at(double mx, double my) {
        int c = (int) Math.floor((mx - left()) / CELL), r = (int) Math.floor((my - top()) / CELL);
        if (mx < left() || my < top() || c >= COLS || r >= rows()) return -1;
        int i = r * COLS + c;
        return i < LightShapes.COUNT ? i : -1;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int x0 = left(), y0 = top(), hover = at(mouseX, mouseY);
        g.centeredText(font, title, width / 2, y0 - 24, 0xFFFFFFFF);
        for (int i = 0; i < LightShapes.COUNT; i++) {
            int x = x0 + (i % COLS) * CELL, y = y0 + (i / COLS) * CELL;
            g.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, i == hover ? 0x60FFFFFF : 0x40000000);
            if (i == current) g.outline(x + 1, y + 1, CELL - 2, CELL - 2, 0xFFFFC040);
            g.pose().pushMatrix();
            g.pose().translate(x + (CELL - 16 * ICON) / 2f, y + (CELL - 16 * ICON) / 2f);
            g.pose().scale(ICON, ICON);
            g.item(icons[i], 0, 0);
            g.pose().popMatrix();
            g.text(font, LightShapes.label(i), x + 3, y + 3, 0xFFC8C8D8);
        }
        g.centeredText(font, Component.translatable("screen.draconicascension.light_shape.hint"), width / 2, y0 + rows() * CELL + 8, 0xFFA0A0B0);
        if (hover >= 0)
            g.setTooltipForNextFrame(font, Component.literal(LightShapes.label(hover) + ": ").append(Component.translatable(LightShapes.nameKey(hover))), mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int i = at(event.x(), event.y());
        if (i < 0 || event.button() != 0) return super.mouseClicked(event, doubleClick);
        int h = hand == null ? -1 : hand == InteractionHand.MAIN_HAND ? 0 : 1;
        ClientPacketDistributor.sendToServer(new LightShapeNet.Pick(i, h, pos == null ? BlockPos.ZERO : pos));
        onClose();
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
