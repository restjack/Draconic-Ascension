package dev.restjack.draconicascension.deco.client;

import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import dev.restjack.draconicascension.deco.DecoCrystal;
import dev.restjack.draconicascension.deco.DecoCrystalBlock;
import dev.restjack.draconicascension.deco.DecoCrystalLook;
import dev.restjack.draconicascension.deco.DecoCrystalNet;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.Header;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.Panel;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.TextInk;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ui.WrappedTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * #224: the Decorative Crystal picker, on the Crystal Light's shape screen (#144, #231 flat look): a row of the nine
 * styles (#361 added Ward, Solar and Catalyst) and a row of the four tiers as 3D item icons (the picked one in the picked
 * blue), then four cycle buttons for Base, Tilt, Light and Look (Still / Animated, #361; click = next, right-click =
 * back), then the status box. Every click sends {@link DecoCrystalNet.Set} and stays open; the server checks it. Every
 * click gets a status message. #370: tooltips wrap ({@link WrappedTooltip}) so a long style line stays on screen.
 */
public class DecoCrystalScreen extends Screen {
    static final int STYLES = 9, TIERS = 4, CELL = 34, ICON = 2;
    static final int WIDTH = STYLES * CELL + 2 * Panel.MARGIN;
    static final int STYLE_TOP = Panel.MARGIN + Header.HEIGHT;
    static final int TITLE_BAND = STYLE_TOP - 2;
    static final int TIER_TOP = STYLE_TOP + CELL + 2;
    /** The tier row is centred under the style row. */
    static final int TIER_LEFT = Panel.MARGIN + (STYLES - TIERS) * CELL / 2;
    static final int BUTTONS_TOP = TIER_TOP + CELL + Panel.MARGIN, BUTTON_H = 18, BUTTON_GAP = 2;
    static final int BUTTON_W = (WIDTH - 2 * Panel.MARGIN - BUTTON_GAP) / 2;
    static final int STATUS_TOP = BUTTONS_TOP + 2 * BUTTON_H + BUTTON_GAP + Panel.MARGIN;
    static final int HEIGHT = STATUS_TOP + StatusBox.ONE_LINE + Panel.MARGIN;
    /** The cycle buttons, in their order (2 by 2): {@link DecoCrystalNet} choice indexes. */
    static final int[] BUTTONS = {DecoCrystalNet.BASE, DecoCrystalNet.TILTED, DecoCrystalNet.LIGHT, DecoCrystalNet.MOTION};

    private final ItemStack item;
    private final @Nullable InteractionHand hand;
    private final @Nullable BlockPos pos;
    private BlockState state;
    private final ItemStack[] styleIcons = new ItemStack[STYLES], tierIcons = new ItemStack[TIERS];
    private final StatusBox status = new StatusBox();

    public DecoCrystalScreen(ItemStack item, @Nullable InteractionHand hand, @Nullable BlockPos pos, BlockState current) {
        super(net.minecraft.client.Minecraft.getInstance(), dev.restjack.draconicascension.ui.UiFont.current(),
                Component.translatable("screen.draconicascension.deco_crystal"));
        this.item = item.copyWithCount(1);
        this.hand = hand;
        this.pos = pos;
        this.state = current;
        icons();
    }

    /** Item icons: each style in the picked tier, each tier in the picked style (rebuilt after a pick). */
    private void icons() {
        for (int i = 0; i < STYLES; i++) {
            styleIcons[i] = item.copy();
            DecoCrystalNet.set(styleIcons[i], DecoCrystalNet.TIER, DecoCrystalNet.index(state, DecoCrystalNet.TIER));
            DecoCrystalNet.set(styleIcons[i], DecoCrystalNet.STYLE, i);
        }
        for (int i = 0; i < TIERS; i++) {
            tierIcons[i] = item.copy();
            DecoCrystalNet.set(tierIcons[i], DecoCrystalNet.STYLE, DecoCrystalNet.index(state, DecoCrystalNet.STYLE));
            DecoCrystalNet.set(tierIcons[i], DecoCrystalNet.TIER, i);
        }
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int top() {
        return (height - HEIGHT) / 2;
    }

    private int styleAt(double mx, double my) {
        int x0 = left() + Panel.MARGIN, y0 = top() + STYLE_TOP;
        if (mx < x0 || my < y0 || my >= y0 + CELL) return -1;
        int c = (int) Math.floor((mx - x0) / CELL);
        return c < STYLES ? c : -1;
    }

    private int tierAt(double mx, double my) {
        int x0 = left() + TIER_LEFT, y0 = top() + TIER_TOP;
        if (mx < x0 || my < y0 || my >= y0 + CELL) return -1;
        int c = (int) Math.floor((mx - x0) / CELL);
        return c < TIERS ? c : -1;
    }

    /** The cycle button under the mouse (an index into {@link #BUTTONS}), or -1. */
    private int buttonAt(double mx, double my) {
        for (int b = 0; b < BUTTONS.length; b++) {
            int x = left() + Panel.MARGIN + (b % 2) * (BUTTON_W + BUTTON_GAP), y = top() + BUTTONS_TOP + (b / 2) * (BUTTON_H + BUTTON_GAP);
            if (mx >= x && mx < x + BUTTON_W && my >= y && my < y + BUTTON_H) return b;
        }
        return -1;
    }

    static Component styleName(DecoCrystal.Style s) {
        return Component.translatable(s.nameKey());
    }

    /** "Base: On", "Tilt: Leaning", "Light: 10", "Look: Animated". */
    static Component buttonLine(BlockState s, int what) {
        Component value = switch (what) {
            case DecoCrystalNet.BASE -> Component.translatable("screen.draconicascension.deco_crystal.base." + s.getValue(DecoCrystalBlock.BASE));
            case DecoCrystalNet.TILTED -> Component.translatable("screen.draconicascension.deco_crystal.tilt." + s.getValue(DecoCrystalBlock.TILTED));
            case DecoCrystalNet.LIGHT -> Component.literal(String.valueOf(DecoCrystalBlock.lightOf(s)));
            default -> Component.translatable(s.getValue(DecoCrystalBlock.MOTION).nameKey());
        };
        return Component.translatable("screen.draconicascension.deco_crystal.button." + what, value);
    }

    private Component current() {
        return Component.translatable("screen.draconicascension.deco_crystal.current", styleName(state.getValue(DecoCrystalBlock.STYLE)),
                Component.translatable(state.getValue(DecoCrystalBlock.TIER).nameKey()));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int left = left(), top = top();
        int hoverStyle = styleAt(mouseX, mouseY), hoverTier = tierAt(mouseX, mouseY), hoverButton = buttonAt(mouseX, mouseY);
        GuiRender r = GuiRender.convert(g);
        FlatButton.frame(r, left, top, WIDTH, HEIGHT, TITLE_BAND);
        Header.draw(g, font, title, left + Panel.MARGIN, top + 1, WIDTH - 2 * Panel.MARGIN, FlatButton.text(true));
        int pickedStyle = DecoCrystalNet.index(state, DecoCrystalNet.STYLE), pickedTier = DecoCrystalNet.index(state, DecoCrystalNet.TIER);
        int sx = left + Panel.MARGIN, sy = top + STYLE_TOP, tx = left + TIER_LEFT, ty = top + TIER_TOP;
        for (int i = 0; i < STYLES; i++)
            FlatButton.face(r, sx + i * CELL + 1, sy + 1, CELL - 2, CELL - 2, i == hoverStyle, i == pickedStyle, true);
        for (int i = 0; i < TIERS; i++)
            FlatButton.face(r, tx + i * CELL + 1, ty + 1, CELL - 2, CELL - 2, i == hoverTier, i == pickedTier, true);
        int[] ink = new int[BUTTONS.length];
        for (int b = 0; b < BUTTONS.length; b++) {
            int x = left + Panel.MARGIN + (b % 2) * (BUTTON_W + BUTTON_GAP), y = top + BUTTONS_TOP + (b / 2) * (BUTTON_H + BUTTON_GAP);
            ink[b] = FlatButton.face(r, x, y, BUTTON_W, BUTTON_H, b == hoverButton, false, true);
        }
        Component now = current();
        status.drawFlat(g, font, sx, top + STATUS_TOP, WIDTH - 2 * Panel.MARGIN, now, null);
        for (int i = 0; i < STYLES; i++) icon(g, styleIcons[i], sx + i * CELL, sy);
        for (int i = 0; i < TIERS; i++) icon(g, tierIcons[i], tx + i * CELL, ty);
        for (int b = 0; b < BUTTONS.length; b++) {
            int x = left + Panel.MARGIN + (b % 2) * (BUTTON_W + BUTTON_GAP), y = top + BUTTONS_TOP + (b / 2) * (BUTTON_H + BUTTON_GAP);
            g.text(font, Texts.trim(font, buttonLine(state, BUTTONS[b]), BUTTON_W - 8), x + 4, y + (BUTTON_H - 8) / 2, TextInk.opaque(ink[b]), false);
        }
        if (hoverStyle >= 0)
            WrappedTooltip.set(g, font, List.of(styleName(DecoCrystal.Style.values()[hoverStyle]),
                    Component.translatable("screen.draconicascension.deco_crystal.style.info." + DecoCrystal.Style.values()[hoverStyle].getSerializedName())
                            .withStyle(ChatFormatting.GRAY)), width, mouseX, mouseY);
        else if (hoverTier >= 0)
            WrappedTooltip.set(g, font, List.of(Component.translatable(DecoCrystal.Tier.values()[hoverTier].nameKey()),
                    Component.translatable(tierInfo(pickedStyle)).withStyle(ChatFormatting.GRAY)), width, mouseX, mouseY);
        else if (hoverButton >= 0) {
            List<Component> lines = new java.util.ArrayList<>(List.of(buttonLine(state, BUTTONS[hoverButton]),
                    Component.translatable("screen.draconicascension.deco_crystal.button." + BUTTONS[hoverButton] + ".info").withStyle(ChatFormatting.GRAY)));
            lines.addAll(KeyHints.cycle().lines((k, args) -> Component.translatable(k, args).withStyle(ChatFormatting.GRAY)));
            WrappedTooltip.set(g, font, lines, width, mouseX, mouseY);
        }
        else if (status.hovered(mouseX, mouseY))
            WrappedTooltip.set(g, font, List.of(Component.translatable("screen.draconicascension.gadget.status"), status.top(now),
                    Component.translatable("screen.draconicascension.deco_crystal.hint").withStyle(ChatFormatting.GRAY)), width, mouseX, mouseY);
    }

    /** #370: the tier button's info line: the crystal's colour, or for the Chaos crystal (one look) the base's colour. */
    static String tierInfo(int style) {
        return DecoCrystalLook.COLOUR[style] == DecoCrystalLook.OWN_TEXTURE ? "screen.draconicascension.deco_crystal.tier.info.chaos"
                : "screen.draconicascension.deco_crystal.tier.info";
    }

    private void icon(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        g.pose().pushMatrix();
        g.pose().translate(x + (CELL - 16 * ICON) / 2f, y + (CELL - 16 * ICON) / 2f);
        g.pose().scale(ICON, ICON);
        g.item(stack, 0, 0);
        g.pose().popMatrix();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int b = event.button();
        if (b != 0 && b != 1) return super.mouseClicked(event, doubleClick);
        int style = styleAt(event.x(), event.y()), tier = tierAt(event.x(), event.y()), button = buttonAt(event.x(), event.y());
        if (style >= 0 && b == 0) {
            pick(DecoCrystalNet.STYLE, style);
            status.say(Component.translatable("screen.draconicascension.deco_crystal.picked.style", styleName(DecoCrystal.Style.values()[style])));
        } else if (tier >= 0 && b == 0) {
            pick(DecoCrystalNet.TIER, tier);
            status.say(Component.translatable("screen.draconicascension.deco_crystal.picked.tier", Component.translatable(DecoCrystal.Tier.values()[tier].nameKey())));
        } else if (button >= 0) {
            int what = BUTTONS[button];
            pick(what, DecoCrystalNet.next(state, what, b == 0 ? 1 : -1));
            status.say(buttonLine(state, what));
        } else {
            // every click gets a message (style rule)
            status.say(Component.translatable("screen.draconicascension.deco_crystal.click_cell"));
        }
        return true;
    }

    /** Sets a choice here at once (the server confirms through the block or item) and sends it. */
    private void pick(int what, int value) {
        UiSounds.Client.click();
        state = DecoCrystalNet.with(state, what, value);
        int h = hand == null ? -1 : hand == InteractionHand.MAIN_HAND ? 0 : 1;
        ClientPacketDistributor.sendToServer(new DecoCrystalNet.Set(what, value, h, pos == null ? BlockPos.ZERO : pos));
        icons();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
