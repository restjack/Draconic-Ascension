package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.gadget.client.WeaveView.Tgt;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.weave.WeaveSides;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/** The Speed window's four rows: the speed and "64 items / 10 ticks · 128 items/s"; one click picks and closes. */
final class WeaveSpeedList extends GuiElement<WeaveSpeedList> implements BackgroundRender {
    private final WeaveView view;
    static final int ROW_S = 12;
    private double mx = -1, my = -1;

    WeaveSpeedList(WeaveView view, @NotNull GuiParent<?> parent) {
        super(parent);
        this.view = view;
        setTooltip(() -> {
            int k = at(mx, my);
            if (k < 0) return List.of();
            List<Component> t = new ArrayList<>(List.of(view.speedName(k), view.tk.translate("speed." + WeaveSides.SPEED_KEYS[k] + ".info").withStyle(ChatFormatting.GRAY)));
            if (capped(k)) t.add(view.tk.translate("thread.speed_cap").withStyle(ChatFormatting.GOLD));
            return t;
        });
    }

    /** #189: a thread moves at most at the server's thread speed (Half by default): the faster rows are greyed. */
    private boolean capped(int k) {
        return view.popTgt != null && view.popTgt.thread() && k < view.i("tspeed");
    }

    private int at(double x, double y) {
        int k = (int) Math.floor((y - yMin()) / ROW_S);
        return isMouseOver() && k >= 0 && k < WeaveSides.SPEEDS ? k : -1;
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        mx = mouseX;
        my = mouseY;
        int hover = at(mouseX, mouseY), cur = WeaveSides.speed(WeaveView.gi(view.data(view.popTgt), "sp"));
        r.borderRect(xMin(), yMin(), xSize(), ySize(), 1, ListColours.bg(), ListColours.edge());
        for (int k = 0; k < WeaveSides.SPEEDS; k++) {
            double y = yMin() + k * ROW_S;
            boolean picked = k == cur;
            if (picked) {
                r.rect(xMin() + 1, y + 1, xSize() - 2, ROW_S - 1, ListColours.picked());
                r.rect(xMin() + 1, y + 1, 2, ROW_S - 1, ListColours.pickedBar());
            } else if (k == hover) r.rect(xMin() + 1, y + 1, xSize() - 2, ROW_S - 1, ListColours.hover());
            r.drawString(view.speedName(k).getString(), xMin() + 5, y + 2, picked ? ListColours.pickedText() : capped(k) ? ListColours.dim() : ListColours.text(), false);
            String rate = view.rateFull(view.popTgt == null ? WeaveView.ITEMS : view.popTgt.type(), k).getString();
            int w = r.font().width(rate);
            r.drawString(rate, xMax() - 4 - w, y + 2, picked ? ListColours.pickedDim() : ListColours.dim(), false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int k = at(mouseX, mouseY);
        if (k < 0) return false;
        if (capped(k)) return true;
        Tgt t = view.popTgt;
        view.popups.speedPop.close();
        view.sendTo(t, "sp", m -> m.addProperty("v", k));
        UiSounds.Client.click();
        return true;
    }
}
