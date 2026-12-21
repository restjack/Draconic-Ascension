package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

/** #511 part 5: the words of the info features (the overlay, the Quarry Remote and Jade) for a {@link QuarryInfo.Readout}. */
public final class QuarryInfoText {
    private QuarryInfoText() {}

    static final String L = "info.draconicascension.quarry.";

    /** #581: "XP: 1,234 points (level 25)", or null with an empty tank. */
    public static @org.jetbrains.annotations.Nullable Component xpLine(int xp) {
        if (xp <= 0) return null;
        return Component.translatable(L + "xp", NumberFormat.full(xp), NumberFormat.full(dev.restjack.draconicascension.ui.XpMath.wholeLevels(xp)))
                .withStyle(ChatFormatting.GREEN);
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

    /** #520 option 4: "OK", "Low" or "None" in green, amber or red. */
    public static MutableComponent powerWord(QuarryPower.Level level) {
        return Component.translatable(L + "power.level." + level.key).withStyle(switch (level.colour) {
            case 0 -> ChatFormatting.GREEN;
            case 1 -> ChatFormatting.GOLD;
            default -> ChatFormatting.RED;
        });
    }

    /** #520 option 4: "Power Low: 3.1k OP/t, 2k in" (the level in its colour, the rest grey). */
    public static MutableComponent powerLine(QuarryPower.Level level, QuarryPower.Status s) {
        return Component.translatable(L + "power.line", powerWord(level), QuarryOp.opt(s.use()), NumberFormat.shortNum(s.in()))
                .withStyle(ChatFormatting.GRAY);
    }

    /** #520 option 4: "Store: 1.2M of 2M OP · lasts 2 min 10 s" (or "· steady" when it does not drain). */
    public static MutableComponent storeLine(QuarryPower.Status s) {
        return Component.translatable(L + "power.store", NumberFormat.shortNum(s.stored()), QuarryOp.op(s.cap()), lasts(s));
    }

    /** #520 option 4: "lasts 2 min 10 s" or "steady". */
    public static MutableComponent lasts(QuarryPower.Status s) {
        long sec = s.lasts();
        return sec < 0 ? Component.translatable(L + "power.steady") : Component.translatable(L + "power.lasts", NumberFormat.duration(sec));
    }

    /**
     * #520 options 5 and 6: "Slowed to match power: 40% speed" (amber) or "Capped at 2k OP/t: 40% speed" (aqua); null at
     * full speed.
     */
    public static @org.jetbrains.annotations.Nullable MutableComponent slowLine(QuarryPower.Status s) {
        if (s.capped()) return Component.translatable(L + "power.capped", QuarryOp.opt(s.capOpt()), s.speed()).withStyle(ChatFormatting.AQUA);
        if (s.slowed()) return Component.translatable(L + "power.slowed", s.speed()).withStyle(ChatFormatting.GOLD);
        return null;
    }

    /**
     * The detail lines: job %, time left, power a tick, storage fill (and items held), what it stopped at. Without the
     * details (a stranger): none. {@code free}: Creative, no power line.
     */
    public static List<Component> lines(QuarryInfo.Readout r, boolean free) {
        List<Component> out = new ArrayList<>();
        if (!r.full()) return out;
        if (r.job()) {
            out.add(Component.translatable(L + "job", r.percent()).withStyle(ChatFormatting.AQUA));
            out.add((r.secondsLeft() < 0 ? Component.translatable(L + "left.unknown")
                    : Component.translatable(L + "left", NumberFormat.duration(r.secondsLeft()))).withStyle(ChatFormatting.GRAY));
            if (!free && !r.power().known()) out.add(Component.translatable(L + "power", QuarryOp.opt(r.opPerTick())).withStyle(ChatFormatting.GRAY));
        }
        if (r.power().known()) { // #520 option 4: OK / Low / None, the draw and input, the store and how long it lasts
            out.add(powerLine(r.powerLevel(), r.power()));
            Component slow = slowLine(r.power()); // #520 options 5 and 6
            if (slow != null) out.add(slow);
            out.add(storeLine(r.power()).withStyle(ChatFormatting.GRAY));
        }
        out.add((r.fill() < 0 ? Component.translatable(L + "storage.none")
                : r.held() > 0 ? Component.translatable(L + "storage.held", r.fill(), NumberFormat.full(r.held()))
                : Component.translatable(L + "storage", r.fill())).withStyle(r.held() > 0 || r.fill() >= 90 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        if (r.age() > 0) out.add(Component.translatable(L + "age", NumberFormat.duration(r.age())).withStyle(ChatFormatting.DARK_GRAY));
        return out;
    }
}
