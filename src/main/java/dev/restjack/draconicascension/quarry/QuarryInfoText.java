package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.EnergyUnit;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** #511 part 5: the words of the info features (the overlay, the Quarry Remote and Jade) for a {@link QuarryInfo.Readout}. */
public final class QuarryInfoText {
    private QuarryInfoText() {}

    static final String L = "info.draconicascension.quarry.";

    /**
     * #519: the quarry's energy is always written in OP, like its OP bar, Draconic Evolution and the owner's word for it,
     * whatever the client's RF / OP choice ({@link EnergyUnit}) says. Short amount: "1.2M OP".
     */
    public static String op(long v) {
        return NumberFormat.shortNum(v) + " " + EnergyUnit.OP.amount();
    }

    /** #519: a short rate in OP: "4.1k OP/t". */
    public static String opt(long v) {
        return NumberFormat.shortNum(v) + " " + EnergyUnit.OP.rate();
    }

    /** #519: a full amount in OP for tooltips and the status line: "4,100 OP". */
    public static String fullOp(long v) {
        return NumberFormat.full(v) + " " + EnergyUnit.OP.amount();
    }

    /** #519: a full rate in OP: "4,100 OP/t". */
    public static String fullOpt(long v) {
        return NumberFormat.full(v) + " " + EnergyUnit.OP.rate();
    }

    /** The state line in the screen's words and colour. */
    public static Component stateLine(QuarryInfo.Readout r) {
        QuarryMath.State st = r.stateEnum();
        ChatFormatting c = switch (QuarryMath.colour(st)) {
            case 0 -> ChatFormatting.GREEN;
            case 1 -> ChatFormatting.GOLD;
            default -> ChatFormatting.RED;
        };
        return Component.translatable("screen.draconicascension.quarry.state." + st.key()).withStyle(c);
    }

    /**
     * The detail lines: job %, time left, power a tick, storage fill (and items held), what it stopped at. Without the
     * details (a stranger): none. {@code free}: Creative, no power line.
     */
    public static List<Component> lines(QuarryInfo.Readout r, boolean free) {
        List<Component> out = new ArrayList<>();
        if (!r.full()) return out;
        if (!r.found().isEmpty()) out.add(Component.translatable(L + "stopped", Component.translatable(L + "kind." + r.found()),
                r.foundName().startsWith("#") ? Component.literal(r.foundName().substring(1).replace('_', ' ')) : Component.translatable(r.foundName()))
                .withStyle(ChatFormatting.GOLD));
        if (r.job()) {
            out.add(Component.translatable(L + "job", r.percent()).withStyle(ChatFormatting.AQUA));
            out.add((r.secondsLeft() < 0 ? Component.translatable(L + "left.unknown")
                    : Component.translatable(L + "left", NumberFormat.duration(r.secondsLeft()))).withStyle(ChatFormatting.GRAY));
            if (!free) out.add(Component.translatable(L + "power", opt(r.opPerTick())).withStyle(ChatFormatting.GRAY));
        }
        out.add((r.fill() < 0 ? Component.translatable(L + "storage.none")
                : r.held() > 0 ? Component.translatable(L + "storage.held", r.fill(), NumberFormat.full(r.held()))
                : Component.translatable(L + "storage", r.fill())).withStyle(r.held() > 0 || r.fill() >= 90 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        if (r.age() > 0) out.add(Component.translatable(L + "age", NumberFormat.duration(r.age())).withStyle(ChatFormatting.DARK_GRAY));
        return out;
    }
}
