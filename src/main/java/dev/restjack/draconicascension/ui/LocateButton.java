package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Locate (#91), the same on every screen: the eye icon on every row and block, click the eye (or the row) to show the
 * block in the world for {@value LocateWaypoint#SECONDS} s (a pulsing box through walls, a line from this block), click
 * again to stop. Each Locate also puts the position in chat as a JourneyMap waypoint. Same tooltip, hint and messages
 * everywhere ("Locating Wyvern Ward Crystal for 30 s" / "Locate off"). Words: STYLE-GUIDE section 3, "Locate".
 * <p>
 * A screen calls {@link #click} and shows the message it returns, asks {@link #isOn} for the lit state, and draws the
 * eye with {@link #drawEye} (rows) or {@link #create} (a 16 px button). The world side is {@link LocateMarks}; the time
 * and waypoint text are {@link LocateWaypoint}. Client only.
 */
public final class LocateButton {
    private LocateButton() {}

    /** One colour for every Locate (owner pick, #91): the purple of the lit eye. */
    public static final int RGB = 0xC070FF;
    /** Behind a lit eye (rows) and on a lit button. */
    public static final int LIT_BG = 0xFF6A2FA8;
    /** The shared icons under textures/gui/ (STYLE-GUIDE section 2): 16 px for buttons, 8 px for rows. */
    public static final String ICON = UiIcons.LOCATE.sprite(), ICON_SMALL = UiIcons.LOCATE_SMALL.sprite();

    private static final String K = "ui.draconicascension.locate";
    /** "Click: stop locating" while on; the "off" hint ({@link KeyHints#LOCATE} is the "on" one). */
    public static final String HINT_STOP = "ui.draconicascension.hint.locate_stop";

    /** Is {@code pos} (in the player's dimension) being located now? */
    public static boolean isOn(BlockPos pos) {
        return pos != null && LocateMarks.isOn(pos);
    }

    /** Same, for a block in {@code dim}. */
    public static boolean isOn(String dim, BlockPos pos) {
        return pos != null && LocateMarks.isOn(dim, pos);
    }

    /**
     * Turns Locate for {@code pos} on (30 s, waypoint in chat) or off, and returns the status message to show. {@code from}
     * is the block whose screen asked (the line starts there; the same as {@code pos} for "find this block").
     */
    public static MutableComponent click(BlockPos from, BlockPos pos, Component name) {
        return click(LocateMarks.dim(), from, pos, name);
    }

    /** Same, for a block in {@code dim} (the Core Monitor's core). It shows once the player is in that dimension. */
    public static MutableComponent click(String dim, BlockPos from, BlockPos pos, Component name) {
        boolean on = !LocateMarks.isOn(dim, pos);
        // a block in another dimension gets no line: the asking block is not in that world
        LocateMarks.set(dim, dim.equals(LocateMarks.dim()) ? from : pos, pos, on, LocateWaypoint.TICKS, RGB);
        if (on) waypoint(name, pos, dim);
        return said(on, name);
    }

    /** Shows or hides one more block with the same look, no chat line (the Solar Crystal's linked relays). */
    public static void also(BlockPos from, BlockPos pos, boolean on) {
        LocateMarks.set(LocateMarks.dim(), from, pos, on, LocateWaypoint.TICKS, RGB);
    }

    /** "Locating %s for 30 s" (green) or "Locate off" (grey). */
    public static MutableComponent said(boolean on, Component name) {
        return on ? Component.translatable(K + ".on", name).withStyle(ChatFormatting.GREEN)
                : Component.translatable(K + ".off").withStyle(ChatFormatting.GRAY);
    }

    /** The click hint: "Click: Locate (30 s)", or "Click: stop locating" while on. */
    public static KeyHints hint(boolean on) {
        return KeyHints.of().click(on ? HINT_STOP : KeyHints.LOCATE);
    }

    /** The button tooltip: "Locate", the screen's own {@code lines}, what it does (grey), then the click hint. */
    public static List<Component> tooltip(boolean on, Component... lines) {
        List<Component> t = new ArrayList<>();
        t.add(Component.translatable(K));
        for (Component c : lines) t.add(c);
        t.add(Component.translatable(K + ".info").withStyle(ChatFormatting.GRAY));
        t.addAll(ScreenKit.hints(hint(on)));
        return t;
    }

    /** "Locate <name>: <waypoint>" in chat, through NeoForge's chat event so JourneyMap can make it clickable. */
    static void waypoint(Component name, BlockPos pos, String dim) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Component line = Component.translatable(K + ".chat", name.copy().withStyle(ChatFormatting.LIGHT_PURPLE),
                Component.literal(LocateWaypoint.text(name.getString(), pos.getX(), pos.getY(), pos.getZ(), dim)).withStyle(ChatFormatting.AQUA));
        mc.getChatListener().handleSystemMessage(line, false); // fires the chat event, as a message from the server would
    }

    /**
     * The row eye: a 10x9 purple box while lit (white hover box otherwise), the 8 px eye at ({@code x} + 1, {@code y}).
     * {@code bright} when lit or hovered; {@code enabled} false greys it out (no position to locate).
     */
    public static void drawEye(GuiRender r, double x, double y, boolean lit, boolean hover, boolean enabled) {
        if (lit) r.rect(x, y, 10, 9, LIT_BG);
        else if (hover && enabled) r.rect(x, y, 10, 9, 0x40FFFFFF);
        int tint = !enabled ? 0xFF555555 : lit || hover ? 0xFFFFFFFF : 0xFF8A8A8A;
        r.texRect(FieldCrystalClient.TEX.get(ICON_SMALL), x + 1, y, 8, 8, tint);
    }

    /** A 16 px Locate button for Brandon's Core screens: the eye, a purple fill while lit. Plain button, not a toggle. */
    public static GuiButton create(GuiToolkit toolkit, GuiElement<?> parent, Supplier<Boolean> lit, Runnable press, Supplier<List<Component>> tooltip) {
        GuiButton b = toolkit.createFlat3DButton(parent, null).onPress(press).setTooltip(tooltip);
        GuiRectangle fill = new GuiRectangle(b).fill(LIT_BG).setEnabled(lit);
        Constraints.bind(fill, b, 1);
        Constraints.bind(new GuiTexture(b, () -> FieldCrystalClient.TEX.get(ICON)), b);
        return b;
    }
}
