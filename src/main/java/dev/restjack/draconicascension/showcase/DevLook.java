package dev.restjack.draconicascension.showcase;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * #409: {@code /da devlook <look>} and {@code /da devlook reset} (ops, dev runs only: registered with
 * {@link DevShowcase#enabled()}, so players never see it). Sets the screen look of the client that runs the
 * single-player world, for the DE block screen capture ({@code tools/capture_de_screens.py}), which opens each block
 * like a player in every look without restarting the game. {@code <look>} is a {@link LookSpec} word such as
 * {@code light-smooth-gui3}: Brandon's Core's theme, DA's smooth text and the GUI scale, for this run only (nothing is
 * saved); {@code reset} puts back what the run had before the first {@code devlook}. A dedicated server has no screens:
 * there the command only says so.
 */
public final class DevLook {
    private DevLook() {}

    /** {@code devlook}, under {@code /da}. */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("devlook")
                .then(Commands.literal("reset").executes(c -> apply(c, null)))
                .then(Commands.argument("look", StringArgumentType.word()).executes(DevLook::set));
    }

    private static int set(CommandContext<CommandSourceStack> c) {
        String word = StringArgumentType.getString(c, "look");
        LookSpec look = LookSpec.parse(word);
        if (look == null) {
            c.getSource().sendFailure(Component.literal("Not a look: " + word + " (use e.g. dark-pixel-gui2 or light-smooth-gui3)"));
            return 0;
        }
        return apply(c, look);
    }

    private static int apply(CommandContext<CommandSourceStack> c, LookSpec look) {
        if (FMLEnvironment.getDist() != Dist.CLIENT) {
            c.getSource().sendFailure(Component.literal("devlook needs the game client (single player)"));
            return 0;
        }
        dev.restjack.draconicascension.showcase.client.DevLookClient.apply(look);
        String what = look == null ? "reset" : look.token();
        c.getSource().sendSuccess(() -> Component.literal("Screen look: " + what), false);
        return 1;
    }
}
