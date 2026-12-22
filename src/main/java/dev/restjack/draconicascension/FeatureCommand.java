package dev.restjack.draconicascension;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.CommandNode;
import dev.restjack.draconicascension.ui.CommandFeedback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Set;

/**
 * /da feature [key] [on|off] (ops; #550: /da itself is open, only help and report are for every player): shows or sets a feature switch in the running server and saves it to
 * draconicascension-common.toml. Packs that turn off NeoForge's config watcher (FTB Evolution 2) only read that file at
 * startup, so editing it needs a restart; this sets the live value instead. Recipes change after /reload.
 */
public final class FeatureCommand {
    private FeatureCommand() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> register(e.getDispatcher()));
    }

    /** #132: {@code /da} and {@code /da help} list the commands; the rest is unchanged. #75 adds {@code /da config}. */
    static void register(CommandDispatcher<CommandSourceStack> d) {
        register(d, dev.restjack.draconicascension.showcase.DevShowcase.enabled());
    }

    /** The {@code /da} tree; {@code devRun} adds the dev-only capture commands (a dev run, or the system property). */
    static void register(CommandDispatcher<CommandSourceStack> d, boolean devRun) {
        var root = Commands.literal("da"); // #550: open to all; every branch but help and report is made op-only below
        // #366/#601: /da devshowcase bind in every game (op-only, as every branch below), so da:powered_showcase binds
        // itself; its form subcommand stays dev-only (FML's production flag off, or -Ddraconicascension.devshowcase=true)
        root.then(dev.restjack.draconicascension.showcase.DevShowcase.node(devRun));
        // #409: /da devlook <look>|reset, the screen look for the DE screen capture; dev runs only
        if (devRun) root.then(dev.restjack.draconicascension.showcase.DevLook.node());
        // #409: /da devshot <name>, a cropped picture of the open screen for the DE screen capture; dev runs only
        if (devRun) root.then(dev.restjack.draconicascension.showcase.DevShot.node());
        d.register(opOnlyExcept(root
                .executes(new CommandFeedback.Help("/da"))
                .then(Commands.literal("help").executes(new CommandFeedback.Help("/da")))
                .then(ConfigCommand.node()) // #75: /da config list|get|set
                .then(ReportCommand.node()) // #453: /da report, a bug report to paste into an issue
                .then(ExportCommand.node()) // #451: /da export [all [<pos>]|confirm], Vault items into vanilla containers
                .then(ChunksCommand.node()) // #544: /da chunks [<kind>], /da chunks release <dimension> <pos>
                .then(QuarryCommand.node()) // #545: /da quarry list|show|stop|start
                .then(OwnerCommand.node()) // #546: /da owner <pos> [<player>|clear]
                .then(WardCommand.node()) // #547: /da ward list|show|off|on
                .then(CelestialCommand.node()) // #548: /da celestial [clear [<dimension> <pos>]]
                .then(RetrogenCommand.node()) // #549: /da retrogen [show]
                .then(dev.restjack.draconicascension.companion.CompanionCommand.node()) // #613 part 6: /da companion list|clear|adopt
                .then(Commands.literal("feature").executes(FeatureCommand::list)
                        .then(Commands.argument("key", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Features.ALL.stream().map(Features.Feature::key), b))
                                .executes(c -> show(c))
                                .then(Commands.literal("on").executes(c -> set(c, true)))
                                .then(Commands.literal("off").executes(c -> set(c, false)))))));
    }

    /** #550: the {@code /da} branches any player may use; every other branch is for ops. */
    static final Set<String> OPEN = Set.of("help", "report");

    /**
     * #550: the same {@code /da} tree with every branch except {@link #OPEN} op-only (permission level 2). Done here
     * once, so a new branch is op-only unless it is added to {@link #OPEN}.
     */
    static LiteralArgumentBuilder<CommandSourceStack> opOnlyExcept(LiteralArgumentBuilder<CommandSourceStack> root) {
        LiteralArgumentBuilder<CommandSourceStack> out = Commands.literal(root.getLiteral()).executes(root.getCommand());
        for (CommandNode<CommandSourceStack> child : root.getArguments()) {
            if (OPEN.contains(child.getName())) {
                out.then(child);
                continue;
            }
            ArgumentBuilder<CommandSourceStack, ?> b = child.createBuilder().requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
            for (CommandNode<CommandSourceStack> grandchild : child.getChildren()) b.then(grandchild);
            out.then(b);
        }
        return out;
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        CommandFeedback.title(c.getSource(), "command.draconicascension.feature.list");
        for (Features.Feature f : Features.ALL) {
            boolean on = Config.featureValue(f.key()).getAsBoolean();
            CommandFeedback.row(c.getSource(), Component.literal("  " + f.key() + ": ").append(CommandFeedback.onOff(on)));
        }
        return Features.ALL.size();
    }

    private static int show(CommandContext<CommandSourceStack> c) {
        String key = StringArgumentType.getString(c, "key");
        ModConfigSpec.BooleanValue v = Config.featureValue(key);
        if (v == null) return unknown(c, key);
        CommandFeedback.row(c.getSource(), Component.literal(key + ": ").append(CommandFeedback.onOff(v.getAsBoolean())));
        return 1;
    }

    private static int set(CommandContext<CommandSourceStack> c, boolean on) {
        String key = StringArgumentType.getString(c, "key");
        ModConfigSpec.BooleanValue v = Config.featureValue(key);
        if (v == null) return unknown(c, key);
        v.set(on);
        v.save();
        DraconicAscension.LOG.info("Feature {} set {} by {}", key, on ? "on" : "off", c.getSource().getTextName());
        return CommandFeedback.done(c.getSource(), true, "command.draconicascension.feature.set", key, CommandFeedback.onOff(on));
    }

    private static int unknown(CommandContext<CommandSourceStack> c, String key) {
        return CommandFeedback.fail(c.getSource(), "command.draconicascension.feature.unknown", key);
    }
}
