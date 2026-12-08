package dev.restjack.draconicascension;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /da feature [key] [on|off] (ops): shows or sets a feature switch in the running server and saves it to
 * draconicascension-common.toml. Packs that turn off NeoForge's config watcher (FTB Evolution 2) only read that file at
 * startup, so editing it needs a restart; this sets the live value instead. Recipes change after /reload.
 */
public final class FeatureCommand {
    private FeatureCommand() {}

    private static final String L = "command.draconicascension.feature.";

    static void register() {
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> register(e.getDispatcher()));
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("da").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("feature").executes(FeatureCommand::list)
                        .then(Commands.argument("key", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Features.ALL.stream().map(Features.Feature::key), b))
                                .executes(c -> show(c))
                                .then(Commands.literal("on").executes(c -> set(c, true)))
                                .then(Commands.literal("off").executes(c -> set(c, false))))));
    }

    private static Component state(boolean on) {
        return Component.translatable(L + (on ? "on" : "off")).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        c.getSource().sendSuccess(() -> Component.translatable(L + "list").withStyle(ChatFormatting.LIGHT_PURPLE), false);
        for (Features.Feature f : Features.ALL) {
            boolean on = Config.featureValue(f.key()).getAsBoolean();
            c.getSource().sendSuccess(() -> Component.literal("  " + f.key() + ": ").withStyle(ChatFormatting.GRAY).append(state(on)), false);
        }
        return Features.ALL.size();
    }

    private static int show(CommandContext<CommandSourceStack> c) {
        String key = StringArgumentType.getString(c, "key");
        ModConfigSpec.BooleanValue v = Config.featureValue(key);
        if (v == null) return unknown(c, key);
        c.getSource().sendSuccess(() -> Component.literal(key + ": ").append(state(v.getAsBoolean())), false);
        return 1;
    }

    private static int set(CommandContext<CommandSourceStack> c, boolean on) {
        String key = StringArgumentType.getString(c, "key");
        ModConfigSpec.BooleanValue v = Config.featureValue(key);
        if (v == null) return unknown(c, key);
        v.set(on);
        v.save();
        DraconicAscension.LOG.info("Feature {} set {} by {}", key, on ? "on" : "off", c.getSource().getTextName());
        c.getSource().sendSuccess(() -> Component.translatable(L + "set", key, state(on)).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return 1;
    }

    private static int unknown(CommandContext<CommandSourceStack> c, String key) {
        c.getSource().sendFailure(Component.translatable(L + "unknown", key));
        return 0;
    }
}
