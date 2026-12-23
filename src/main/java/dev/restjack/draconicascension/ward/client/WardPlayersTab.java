package dev.restjack.draconicascension.ward.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ward.WardLogic;
import dev.restjack.draconicascension.ward.client.WardView.Wrap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The Ward Crystal screen's Players page (#110; #667: moved out of {@link WardView}): what the ward lets players do, and
 * the food bar.
 */
final class WardPlayersTab {
    private final WardView view;

    WardPlayersTab(WardView view) {
        this.view = view;
    }

    /** Oxygen and Food numbers from the server ("life"). */
    JsonObject life() {
        return view.s.getAsJsonObject("life");
    }

    boolean lifeAllowed(int flag) {
        return life().get(flag == WardLogic.OXYGEN ? "oxyok" : "foodok").getAsBoolean();
    }

    void buildPlayers(GuiElement<?> root) {
        GuiElement<?> page = view.page(root, () -> WardView.tab == 6);
        view.label(page, 24, 36, 269, () -> WardView.tr("h.players"), () -> WardView.th("amber"), 0); // #111 / #211: no bold (smears in the smooth font)
        // #206 item 3 / #211: a switch and its name, the cost on its own dim line under it (it was trimmed beside the name)
        int[] ys = {47, 69};
        int[] flags = {WardLogic.OXYGEN, WardLogic.FOOD};
        String[] keys = {"oxygen", "food"};
        for (int i = 0; i < 2; i++) {
            int f = flags[i];
            String k = keys[i];
            view.switchRow(page, 24, ys[i], 269, () -> view.has(f), () -> view.toggleOpt(f, k, null), () -> WardView.tr("opt." + k), () -> view.optTip(f, k, null));
            view.label(page, 48, ys[i] + 13, 245, () -> WardView.tr("opt." + k + ".cost", NumberFormat.shortNum(life().get(f == WardLogic.OXYGEN ? "oxyop" : "foodop").getAsLong())),
                    () -> lifeAllowed(f) ? WardView.th("dim") : WardView.th("bad"), 0);
        }

        // food store
        GuiElement<?> b = FlatButton.box(page);
        WardView.place(b, page, 24, 92, 269, 43);
        b.setTooltip(() -> List.of(WardView.tr("food.store"), WardView.tr(ChatFormatting.GRAY, "food.fill"), WardView.tr(ChatFormatting.GRAY, "food.refused"),
                WardView.tr(ChatFormatting.GRAY, "food.broken")));
        view.label(b, 3, 3, 263, () -> WardView.tr("food.stored", NumberFormat.full(life().get("foodp").getAsLong()), NumberFormat.full(life().get("foodmax").getAsLong())),
                ListColours::text, 0);
        WardView.place(new FoodBar(b), b, 3, 13, 263, 7);
        WardView.place(new Wrap(b, () -> List.of(WardView.tr("food.fill")), ListColours::dim, 10), b, 3, 23, 263, 19);

        // last second + how it is paid (#206 item 3: room for both paid lines in the pixel font, four lines)
        GuiElement<?> n = FlatButton.box(page);
        WardView.place(n, page, 24, 139, 269, 65);
        n.setTooltip(() -> List.of(WardView.tr("life.paid"), WardView.tr(ChatFormatting.GRAY, "life.paid.info1"), WardView.tr(ChatFormatting.GRAY, "life.paid.info2")));
        view.label(n, 3, 3, 263, () -> WardView.tr("life.last", life().get("aired").getAsInt(), life().get("fed").getAsInt()), ListColours::text, 0);
        // #243: the state's icon in front (never colour alone, #102)
        view.label(n, 3, 13, 263, () -> Component.literal(StatusBox.prefixed(WardView.str(view.running() ? "life.running" : "life.stopped"), StatusState.on(view.running()))),
                () -> StatusBox.onList(StatusState.on(view.running())), 0);
        WardView.place(new Wrap(n, () -> List.of(WardView.tr("life.paid.info1"), WardView.tr("life.paid.info2")), ListColours::dim, 10), n, 3, 24, 263, 39);
    }

    private final class FoodBar extends GuiElement<FoodBar> implements BackgroundRender {
        FoodBar(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            long p = life().get("foodp").getAsLong(), m = life().get("foodmax").getAsLong();
            double fill = m <= 0 ? 0 : Math.min(1, p / (double) m);
            FlatButton.track(r, xMin(), yMin(), xSize(), ySize()); // #211: the flat level bar
            if (fill > 0) r.rect(xMin() + 1, yMin() + 1, Math.max(1, Math.round((xSize() - 2) * fill)), ySize() - 2, 0xFFE0A040);
        }
    }
}
