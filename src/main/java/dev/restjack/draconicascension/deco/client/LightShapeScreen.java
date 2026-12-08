package dev.restjack.draconicascension.deco.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import dev.restjack.draconicascension.deco.LightMode;
import dev.restjack.draconicascension.deco.LightShapeNet;
import dev.restjack.draconicascension.deco.LightShapes;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ui.Header;
import dev.restjack.draconicascension.ui.Panel;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.StatusBox;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The crystal light shape picker: all 36 shapes as 3D item icons in the light's tier (A-H, then forms 1-28), the
 * current one outlined. A click sends {@link LightShapeNet.Pick} and closes; the server checks it. Under the grid, the
 * redstone mode row (#129): a cycle button (click = next, right-click = back) that sends {@link LightShapeNet.SetMode}
 * and stays open.
 * <p>
 * The example screen for the shared parts package (#144): themed window ({@link Panel}), title-only header
 * ({@link Header}) and a status box ({@link StatusBox}) with a message for every click that does not pick a shape.
 */
public class LightShapeScreen extends Screen {
    static final int COLS = 9, ROWS = 4, CELL = 34, ICON = 2;
    /** Window size; {@code LightShapeLayoutTest} checks it fits the 320x240 rule. */
    static final int WIDTH = COLS * CELL + 2 * Panel.MARGIN;
    static final int GRID_TOP = Panel.MARGIN + Header.HEIGHT;
    /** #129: the redstone mode row (a 16 px cycle button with its word). */
    static final int MODE_TOP = GRID_TOP + ROWS * CELL + Panel.MARGIN, MODE_H = 18, MODE_W = 150;
    static final int STATUS_TOP = MODE_TOP + MODE_H + Panel.MARGIN;
    static final int HEIGHT = STATUS_TOP + StatusBox.ONE_LINE + Panel.MARGIN;

    private final ItemStack[] icons = new ItemStack[LightShapes.COUNT];
    private final @Nullable InteractionHand hand;
    private final @Nullable BlockPos pos;
    private final int current;
    private LightMode mode;
    private final StatusBox status = new StatusBox();

    public LightShapeScreen(ItemStack light, @Nullable InteractionHand hand, @Nullable BlockPos pos, int current, LightMode mode) {
        // #79: the vanilla screen takes DA's screen font (smooth or pixel) through its constructor.
        super(net.minecraft.client.Minecraft.getInstance(), dev.restjack.draconicascension.ui.UiFont.current(), Component.translatable("screen.draconicascension.light_shape"));
        this.hand = hand;
        this.pos = pos;
        this.current = current;
        this.mode = mode;
        for (int i = 0; i < icons.length; i++) {
            icons[i] = light.copyWithCount(1);
            LightShapeNet.setShape(icons[i], i);
        }
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    private int at(double mx, double my) {
        int x0 = left() + Panel.MARGIN, y0 = top() + GRID_TOP;
        int c = (int) Math.floor((mx - x0) / CELL), r = (int) Math.floor((my - y0) / CELL);
        if (mx < x0 || my < y0 || c >= COLS || r >= ROWS) return -1;
        int i = r * COLS + c;
        return i < LightShapes.COUNT ? i : -1;
    }

    private boolean onMode(double mx, double my) {
        int x = left() + Panel.MARGIN, y = top() + MODE_TOP;
        return mx >= x && mx < x + MODE_W && my >= y && my < y + MODE_H;
    }

    private static Component shapeName(int shape) {
        return Component.literal(LightShapes.label(shape) + " ").append(Component.translatable(LightShapes.nameKey(shape)));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int left = left(), top = top(), hover = at(mouseX, mouseY);
        Panel.draw(g, left, top, WIDTH, HEIGHT);
        Header.draw(g, font, title, left + Panel.MARGIN, top + Panel.MARGIN, WIDTH - 2 * Panel.MARGIN);
        int x0 = left + Panel.MARGIN, y0 = top + GRID_TOP;
        for (int i = 0; i < LightShapes.COUNT; i++) {
            int x = x0 + (i % COLS) * CELL, y = y0 + (i / COLS) * CELL;
            g.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, Palette.SubItem.fill());
            if (i == hover) g.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 0x40FFFFFF);
            if (i == current) g.outline(x + 1, y + 1, CELL - 2, CELL - 2, 0xFFFFC040);
            g.pose().pushMatrix();
            g.pose().translate(x + (CELL - 16 * ICON) / 2f, y + (CELL - 16 * ICON) / 2f);
            g.pose().scale(ICON, ICON);
            g.item(icons[i], 0, 0);
            g.pose().popMatrix();
            g.text(font, LightShapes.label(i), x + 3, y + 3, Palette.SubItem.text(), false);
        }
        int mx0 = x0, my0 = top + MODE_TOP;
        boolean modeHover = onMode(mouseX, mouseY);
        g.fill(mx0, my0, mx0 + MODE_W, my0 + MODE_H, Palette.SubItem.fill());
        if (modeHover) g.fill(mx0, my0, mx0 + MODE_W, my0 + MODE_H, 0x40FFFFFF);
        g.blit(Identifier.fromNamespaceAndPath(dev.restjack.draconicascension.DraconicAscension.MODID, "textures/gui/" + mode.control.sprite() + ".png"),
                mx0 + 1, my0 + 1, mx0 + 17, my0 + 17, 0F, 1F, 0F, 1F);
        g.text(font, dev.restjack.draconicascension.ui.Texts.trim(font, mode.said(), MODE_W - 23), mx0 + 21, my0 + (MODE_H - 8) / 2, Palette.SubItem.text(), false);
        Component state = Component.translatable("screen.draconicascension.light_shape.current", shapeName(current));
        status.draw(g, font, x0, top + STATUS_TOP, WIDTH - 2 * Panel.MARGIN, state, null);
        if (modeHover)
            g.setComponentTooltipForNextFrame(font, RedstoneButton.tooltip(mode.control,
                    Component.translatable("screen.draconicascension.light_shape.mode.info")), mouseX, mouseY);
        else if (hover >= 0)
            g.setTooltipForNextFrame(font, Component.literal(LightShapes.label(hover) + ": ").append(Component.translatable(LightShapes.nameKey(hover))), mouseX, mouseY);
        else if (status.hovered(mouseX, mouseY))
            g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("screen.draconicascension.gadget.status"), status.top(state),
                    Component.translatable("screen.draconicascension.light_shape.hint").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int h = hand == null ? -1 : hand == InteractionHand.MAIN_HAND ? 0 : 1;
        if (onMode(event.x(), event.y()) && (event.button() == 0 || event.button() == 1)) { // #129: cycle, stays open
            UiSounds.Client.click();
            mode = mode.step(event.button() == 0 ? 1 : -1);
            ClientPacketDistributor.sendToServer(new LightShapeNet.SetMode(mode.ordinal(), h, pos == null ? BlockPos.ZERO : pos));
            status.say(mode.said());
            return true;
        }
        int i = at(event.x(), event.y());
        if (i < 0 || event.button() != 0) {
            // every click gets a message (style rule); a shape click closes the screen, so it needs none
            status.say(Component.translatable("screen.draconicascension.light_shape.click_shape"));
            return true;
        }
        UiSounds.Client.click();
        ClientPacketDistributor.sendToServer(new LightShapeNet.Pick(i, h, pos == null ? BlockPos.ZERO : pos));
        onClose();
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
