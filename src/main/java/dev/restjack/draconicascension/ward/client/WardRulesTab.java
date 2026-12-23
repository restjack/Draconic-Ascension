package dev.restjack.draconicascension.ward.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ward.WardLogic;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/**
 * The Ward Crystal screen's Rules page (#667: moved out of {@link WardView}).
 */
final class WardRulesTab {
    private final WardView view;

    WardRulesTab(WardView view) {
        this.view = view;
    }

    void buildRules(GuiElement<?> root) {
        GuiElement<?> page = view.page(root, () -> WardView.tab == 2);
        int[] y = {36};
        Runnable gap = () -> y[0] += 2;
        java.util.function.Consumer<String> head = k -> {
            view.label(page, 24, y[0] + 1, 200, () -> WardView.tr(k).withStyle(ChatFormatting.BOLD), () -> WardView.th("amber"), 0);
            y[0] += 10;
        };
        // #211: each rule has an on / off switch (the icon toggles did not read as switches)
        RuleLine line = (icon, flag, key, sur) -> {
            view.switchRow(page, 24, y[0], 226, () -> view.has(flag), () -> view.toggleOpt(flag, key, sur.get()), () -> WardView.tr("opt." + key), () -> view.optTip(flag, key, sur.get()));
            view.label(page, 252, y[0] + 4, 41, () -> sur.get().isEmpty() ? Component.empty() : Component.literal(sur.get().startsWith("+") ? sur.get() : WardView.str(sur.get())), () -> WardView.th("dim"), 2);
            y[0] += 17;
        };
        head.accept("h.teleport");
        line.add("tp_leave", WardLogic.TP_LEAVE, "tp_leave", () -> "+" + view.tu.tpLeavePct() + "%");
        line.add("tp_enter", WardLogic.TP_ENTER, "tp_enter", () -> "+" + view.tu.tpEnterPct() + "%");
        line.add("tp_player", WardLogic.TP_PLAYER, "tp_player", () -> "+" + view.tu.tpPlayerPct() + "%");
        gap.run();
        head.accept("h.grief");
        line.add("g_pick", WardLogic.GRIEF_PICK, "grief_pick", () -> "+" + view.tu.griefPickPct() + "%");
        line.add("g_blast", WardLogic.GRIEF_BLAST, "grief_blast", () -> "+" + view.tu.griefBlastPct() + "%");
        gap.run();
        head.accept("h.extras");
        line.add("jm", WardLogic.JOURNEYMAP, "journeymap", () -> "free");
        line.add("sword", WardLogic.CLEAR, "clear", () -> "one_off");
        // #133: the warning goes to the owner; the small team switch on the same row also sends it to the team
        view.optToggle(page, 276, y[0], UiIcons.SCOPE_TEAM.sprite(), WardLogic.WARN_TEAM, "warn_team", "free");
        line.add("warn", WardLogic.WARN, "warn", () -> "");
    }

    @FunctionalInterface
    private interface RuleLine {
        void add(String icon, int flag, String key, Supplier<String> surcharge);
    }
}
