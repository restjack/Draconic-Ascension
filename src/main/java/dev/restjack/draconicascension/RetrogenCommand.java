package dev.restjack.draconicascension;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.restjack.draconicascension.ui.CommandFeedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/**
 * {@code /da retrogen} (#549, ops): is retrogen working, how many chunks are done, how many wait, and the dimension
 * of the last chunk it worked on. {@code show} adds that chunk's place; the plain form gives no coordinates, so its
 * reply can be pasted anywhere.
 */
public final class RetrogenCommand {
    private RetrogenCommand() {}

    private static final String K = "command.draconicascension.retrogen.";

    /** The {@code retrogen} branch under {@code /da}. */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("retrogen").executes(c -> status(c.getSource(), false))
                .then(Commands.literal("show").executes(c -> status(c.getSource(), true)));
    }

    static int status(CommandSourceStack src, boolean show) {
        Retrogen.Status s = Retrogen.status(src.getServer());
        CommandFeedback.title(src, K + "title");
        CommandFeedback.row(src, K + (s.on() ? "on" : "off"), CommandFeedback.onOff(s.on()));
        CommandFeedback.row(src, K + "done", NumberFormat.full(s.done()));
        CommandFeedback.row(src, K + "waiting", NumberFormat.full(s.waiting()));
        CommandFeedback.row(src, K + "run", NumberFormat.full(s.retro()), NumberFormat.full(s.fresh()), NumberFormat.full(s.veins()));
        if (s.lastDim() == null) CommandFeedback.row(src, K + "last_none");
        else if (show) CommandFeedback.row(src, K + "last_at", s.lastDim(), s.lastCx() + ", " + s.lastCz(), (s.lastCx() * 16) + " " + (s.lastCz() * 16));
        else CommandFeedback.row(src, K + "last", s.lastDim());
        return 1;
    }
}
