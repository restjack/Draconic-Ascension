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
 * #409: {@code /da devshot <name>} (ops, dev runs only: registered with {@link DevShowcase#enabled()}, as
 * {@link DevLook}). The client that runs the single-player world writes a picture of the screen open now, cropped to
 * its window the way the screen export crops (ScreenExport.cropPixels), to {@code de-screens/<name>.png} in the game
 * folder (run/client in a dev run). The DE block screen capture ({@code tools/capture_de_screens.py}) uses it, so its
 * block shots are cropped like the item shots. Only a Brandon's Core screen is written; with any other screen open
 * nothing is (the capture then keeps its full-window picture).
 */
public final class DevShot {
    private DevShot() {}

    /** The folder under the game folder the pictures go to. */
    public static final String FOLDER = "de-screens";
    /** {@code devshot}, under {@code /da}. */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("devshot").then(Commands.argument("name", StringArgumentType.word()).executes(DevShot::shoot));
    }

    private static int shoot(CommandContext<CommandSourceStack> c) {
        String name = StringArgumentType.getString(c, "name");
        if (!ShotName.valid(name)) {
            c.getSource().sendFailure(Component.literal("Not a picture name: " + name + " (a-z, 0-9, _ and -)"));
            return 0;
        }
        if (FMLEnvironment.getDist() != Dist.CLIENT) {
            c.getSource().sendFailure(Component.literal("devshot needs the game client (single player)"));
            return 0;
        }
        dev.restjack.draconicascension.showcase.client.DevShotClient.request(name);
        c.getSource().sendSuccess(() -> Component.literal("Screen picture: " + FOLDER + "/" + name + ".png"), false);
        return 1;
    }
}
