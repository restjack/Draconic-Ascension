package dev.restjack.draconicascension.quarry.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryReport;
import dev.restjack.draconicascension.quarry.QuarrySpecs;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.UiFont;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.HEIGHT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.LEFT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.TOP;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.WIDTH;

/**
 * #582: the ore report on the screen: its lines (the Jobs card's tooltip for the job now, {@link #lines}) and the Job
 * reports side window, the last finished jobs one at a time with Newer / Older ({@link #build}).
 */
final class QuarryReportView {
    private QuarryReportView() {}

    private static final String P = "screen.draconicascension.quarry.";
    /** The window's size (title band and margins in); ore rows it names before "N more". */
    static final int W = 220, H = 180, ROWS = 11;

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(P + key, args);
    }

    /** The report's lines: the ores (at most {@code oreRows}, most first), then the totals. Empty for an empty report. */
    static List<Component> lines(CompoundTag r, int oreRows) {
        List<Component> l = new ArrayList<>();
        if (r.isEmpty()) return l;
        List<QuarryReport.Line> ores = QuarryReport.ores(r);
        if (ores.isEmpty()) l.add(tr("report.no_ores").withStyle(ChatFormatting.GRAY));
        else l.add(tr("report.ores").withStyle(ChatFormatting.AQUA));
        long rest = QuarryReport.more(r);
        for (int i = 0; i < ores.size(); i++) {
            QuarryReport.Line o = ores.get(i);
            if (i < oreRows) l.add(tr("report.ore", QuarryTile.oreName(o.id()), NumberFormat.full(o.count())).withStyle(ChatFormatting.WHITE));
            else rest += o.count();
        }
        if (rest > 0) l.add(tr("report.more", NumberFormat.full(rest)).withStyle(ChatFormatting.GRAY));
        if (QuarryReport.mined(r) > 0) l.add(tr("report.mined", NumberFormat.full(QuarryReport.mined(r))).withStyle(ChatFormatting.GOLD));
        if (QuarryReport.voided(r) > 0) l.add(tr("report.voided", NumberFormat.full(QuarryReport.voided(r))).withStyle(ChatFormatting.GOLD));
        if (QuarryReport.liquids(r) > 0) l.add(tr("report.liquids", NumberFormat.full(QuarryReport.liquids(r))).withStyle(ChatFormatting.GOLD));
        long t = r.getLongOr("t", 0L);
        if (t > 0) l.add(tr("report.time", NumberFormat.durationTicks(t)).withStyle(ChatFormatting.GRAY));
        return l;
    }

    /** The Jobs card's tooltip: "Mined so far" and the job's report lines (the ones just done after it ends). */
    static void cardTip(List<Component> tip, QuarryTile tile) {
        List<Component> l = lines(tile.report.get(), 8);
        if (l.isEmpty()) return;
        tip.add(tr("report.head").withStyle(ChatFormatting.DARK_AQUA));
        tip.addAll(l);
    }

    /** Fills the window's body ({@code w} wide): Newer / Older and "Job 1 of 3", the job's name, its report. */
    static void build(GuiElement<?> body, QuarryTile tile, Function<QuarryMath.Spec, Component> describe, int w) {
        int[] at = {0};
        java.util.function.IntSupplier n = () -> QuarryReport.list(tile.reports.get()).size();
        java.util.function.Supplier<CompoundTag> now = () -> {
            List<CompoundTag> all = QuarryReport.list(tile.reports.get());
            if (all.isEmpty()) return new CompoundTag();
            at[0] = Math.max(0, Math.min(all.size() - 1, at[0]));
            return all.get(at[0]);
        };
        GuiElement<?> some = new GuiRectangle(body).setEnabled(() -> n.getAsInt() > 0);
        place(some, body, 0, 0, w, H);
        place(FlatButton.create(some, () -> UiFont.pixel("<")).setTooltip(() -> List.of(tr("reports.newer"))).setDisabled(() -> at[0] <= 0)
                .onPress(() -> at[0]--), some, 0, 0, 12, 12);
        place(FlatButton.create(some, () -> UiFont.pixel(">")).setTooltip(() -> List.of(tr("reports.older")))
                .setDisabled(() -> at[0] >= n.getAsInt() - 1).onPress(() -> at[0]++), some, w - 12, 0, 12, 12);
        place(text(some, () -> tr("reports.of", at[0] + 1, n.getAsInt())).setAlignment(Align.CENTER), some, 14, 2, w - 28, 9);
        place(text(some, () -> {
            CompoundTag s = now.get().getCompoundOrEmpty("spec");
            return s.isEmpty() ? Component.empty() : describe.apply(QuarrySpecs.load(s)).copy().withStyle(ChatFormatting.AQUA);
        }), some, 0, 15, w, 9);
        SidePanel.text(some, 0, 27, w, H - 27, () -> lines(now.get(), ROWS), Palette.BG::text);
        GuiElement<?> none = new GuiRectangle(body).setEnabled(() -> n.getAsInt() == 0);
        place(none, body, 0, 0, w, H);
        SidePanel.text(none, 0, 0, w, 60, () -> List.of(tr("reports.none").withStyle(ChatFormatting.GRAY)), Palette.BG::text);
    }

    private static GuiText text(GuiElement<?> g, java.util.function.Supplier<Component> t) {
        return new GuiText(g, t).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true);
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }
}
