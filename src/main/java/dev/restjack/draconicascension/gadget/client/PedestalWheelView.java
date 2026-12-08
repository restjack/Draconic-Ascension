package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.client.RadialWheel;
import dev.restjack.draconicascension.pedestal.PedestalTile;
import dev.restjack.draconicascension.pedestal.WheelGeo;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * The pedestal's radial wheel (right-click the pedestal): no window, the world darkened behind. Outer ring: the tier's
 * spots with their points (click opens, or closes an open one; right-click = Locate). Inner ring: Back, Manage (the
 * full screen), Close all. The centre shows the hovered point's icon and cost, or when it can open; a click there
 * cancels. Keys 1-0 open spots 1-10, Tab opens the full screen. In One portal mode a pick opens through the single
 * portal. After an opening the server accepted, the wheel closes so you can walk through. With no point at all (#84) the
 * middle shows an Advanced Dislocator and the status box says "Right-click me with a Dislocator to add its points".
 */
public final class PedestalWheelView extends PedestalBase {
    private static final int W = 300, H = 236, CX = W / 2, CY = 104; // wide enough for the status lines
    /** Job 08: the picture in the centre disc (radius 26), with the cost line under it. */
    static final int PIC_W = 40, PIC_H = 26;
    private RadialWheel wheel;

    PedestalWheelView(BlockPos pos) {
        super(pos);
    }

    /** Opens the wheel (client). */
    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new GadgetScreen(new PedestalWheelView(pos)));
    }

    @Override int viewTab() { return PedestalTile.TAB_WHEEL; }
    @Override int width() { return W; }
    @Override int height() { return H; }
    @Override boolean frameless() { return true; }

    @Override
    void build(GuiElement<?> root) {
        wheel = new RadialWheel(root, new SlotWheel(true, this::segment, this::manage, this::cancel) {
            @Override
            public void centre(GuiRender r, double cx, double cy, double radius, WheelGeo.Hit hover) {
                drawCentre(r, cx, cy, hover);
            }
        });
        place(wheel, root, CX - WheelGeo.OUTER, CY - WheelGeo.OUTER, 2 * WheelGeo.OUTER, 2 * WheelGeo.OUTER);
        statusBox(root, 10, 208, W - 20, this::summary, this::secondLine);
    }

    private void segment(int i, int button) {
        if (button == 1) locate(slotPoint(i));
        else toggleSlot(i);
    }

    private void manage() {
        PedestalView.open(pos);
    }

    private void cancel() {
        Minecraft.getInstance().setScreen(null);
    }

    @Override
    void openAccepted() {
        cancel(); // the portal is rising: get out of the way
    }

    @Override
    boolean keyPressed(int key) {
        if (key == GLFW.GLFW_KEY_TAB) {
            manage();
            return true;
        }
        return numberKey(key);
    }

    private Component secondLine() {
        String name = str("name");
        Component who = name.isEmpty() ? title() : Component.literal(name);
        return Component.empty().append(who).append(" · ").append(powerLine());
    }

    /** Centre disc: the hovered point's picture (or icon) and its cost or wait; else the pedestal's tier icon and a hint. */
    private void drawCentre(GuiRender r, double cx, double cy, WheelGeo.Hit hover) {
        ItemStack icon = ItemStack.EMPTY;
        PointPicture.Pic pic = null;
        String line = "";
        int colour = 0xFFFFFFFF;
        if (hover.ring() == WheelGeo.OUTER_RING) {
            JsonObject p = slotPoint(hover.index());
            if (p != null) {
                icon = icon(p);
                pic = PointPicture.get(str("pid"), js(p, "id"));
                int st = slotState(hover.index());
                long eta = jl(p, "eta");
                if (st >= 0) line = slotStateText(hover.index()).getString();
                else if (js(p, "why").equals("no_cross_dim")) {
                    line = tr("wheel.cross").getString();
                    colour = 0xFFFF6060;
                } else if (eta == 0) line = NumberFormat.shortNum(jl(p, "c")) + " OP";
                else {
                    line = eta < 0 ? tr("state.no_power").getString() : tr("wheel.ready_in", NumberFormat.durationShort(eta)).getString();
                    colour = 0xFFFFD040;
                }
            }
        } else if (hover.ring() == WheelGeo.INNER_RING && hover.index() == SlotWheel.BACK && back() != null) {
            JsonObject b = back();
            icon = new ItemStack(net.minecraft.world.item.Items.RECOVERY_COMPASS);
            long eta = jl(b, "eta");
            line = eta == 0 ? NumberFormat.shortNum(jl(b, "c")) + " OP" : eta < 0 ? tr("state.no_power").getString() : tr("wheel.ready_in", NumberFormat.durationShort(eta)).getString();
        } else if (hover.ring() == WheelGeo.CENTRE) {
            line = tr("wheel.cancel").getString();
        }
        if (icon.isEmpty() && line.isEmpty() && noPoints()) {
            // #84: an empty pedestal shows the Advanced Dislocator in the middle; the status box says "Right-click me with a Dislocator ..."
            icon = new ItemStack(com.brandon3055.draconicevolution.init.DEContent.DISLOCATOR_ADVANCED.get());
            line = tr("wheel.add").getString();
            colour = 0xFFFFD040;
        }
        if (pic != null) {
            PointPicture.draw(r, pic, cx - PIC_W / 2.0, cy - 17, PIC_W, PIC_H); // job 08: the far side in the middle
            if (!line.isEmpty()) r.drawCenteredString(trim(r.font(), line, PIC_W - 4), cx, cy + 10, colour, true);
            return;
        }
        if (!icon.isEmpty()) r.renderItem(icon, cx - 8, cy - 13);
        if (!line.isEmpty()) {
            String t = trim(r.font(), line, 2 * WheelGeo.HUB - 4);
            r.drawCenteredString(t, cx, icon.isEmpty() ? cy - 4 : cy + 5, colour, true);
        }
    }

    @Override
    List<Component> infoTip() {
        return List.of(title(), tr("wheel.info").withStyle(ChatFormatting.GRAY));
    }
}
