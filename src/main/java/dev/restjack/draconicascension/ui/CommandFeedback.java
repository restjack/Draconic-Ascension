package dev.restjack.draconicascension.ui;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Chat feedback for every DA command (#132), one look everywhere (style guide, "Commands"). The colours are
 * {@link Feedback.Kind}'s, the same set as every other chat and action-bar line (#133):
 * <ul>
 *   <li>{@link #title}: the first line of a list or a show, light purple;</li>
 *   <li>{@link #row}: the lines under it, grey;</li>
 *   <li>{@link #done}: something changed, green (admin changes also go to other ops, like vanilla commands);</li>
 *   <li>{@link #notice}: nothing changed, or news for another player, gold;</li>
 *   <li>{@link #fail}: red, and the text says what to do next.</li>
 * </ul>
 * Help and usage come from {@link CommandHelp}: {@link #help} lists the rows under a typed start, and {@link Usage} is
 * the command run when a command is typed with parts missing. Each line can be clicked to put it in the chat box.
 * Suggestions (tab-complete): {@link #suggest} quotes names that need it for a {@code string()} argument.
 */
public final class CommandFeedback {
    private CommandFeedback() {}

    private static final String K = "command.draconicascension.";

    public static void title(CommandSourceStack src, String key, Object... args) {
        src.sendSuccess(() -> Component.translatable(key, args).withStyle(Feedback.Kind.INFO.colour), false);
    }

    public static void title(CommandSourceStack src, Component line) {
        src.sendSuccess(() -> line.copy().withStyle(Feedback.Kind.INFO.colour), false);
    }

    public static void row(CommandSourceStack src, String key, Object... args) {
        row(src, Component.translatable(key, args));
    }

    public static void row(CommandSourceStack src, Component line) {
        src.sendSuccess(() -> line.copy().withStyle(Feedback.Kind.ROW.colour), false);
    }

    /** A change was made. {@code toOps}: also tell the other operators (admin changes). */
    public static int done(CommandSourceStack src, boolean toOps, String key, Object... args) {
        src.sendSuccess(() -> Component.translatable(key, args).withStyle(Feedback.Kind.DONE.colour), toOps);
        return 1;
    }

    public static void notice(CommandSourceStack src, String key, Object... args) {
        src.sendSuccess(() -> Component.translatable(key, args).withStyle(Feedback.Kind.NOTICE.colour), false);
    }

    /** The same gold line for a message sent to another player (an invite, a join). */
    public static MutableComponent noticeLine(String key, Object... args) {
        return Component.translatable(key, args).withStyle(Feedback.Kind.NOTICE.colour);
    }

    /** Sends a {@link #noticeLine} to another player (an invite, a join). */
    public static void tell(net.minecraft.server.level.ServerPlayer to, String key, Object... args) {
        to.sendSystemMessage(noticeLine(key, args));
    }

    /** An error (red). The text must say what to do next. Returns 0, the command's result. */
    public static int fail(CommandSourceStack src, String key, Object... args) {
        src.sendFailure(Component.translatable(key, args));
        return 0;
    }

    /** "on" in green or "off" in red. */
    public static MutableComponent onOff(boolean on) {
        return Component.translatable(K + (on ? "on" : "off")).withStyle(on ? Feedback.Kind.DONE.colour : Feedback.Kind.FAIL.colour);
    }

    public static boolean isOp(CommandSourceStack src) {
        return Commands.LEVEL_GAMEMASTERS.check(src.permissions());
    }

    /** One help line: the syntax in aqua (click: put it in the chat box), then its help text in grey. */
    public static MutableComponent line(CommandHelp.Entry e) {
        String fill = e.syntax().contains("<") || e.syntax().contains("[") ? e.syntax().substring(0, firstPart(e.syntax())) : e.syntax();
        return Component.literal(e.syntax()).withStyle(s -> s.withColor(ChatFormatting.AQUA)
                        .withClickEvent(new ClickEvent.SuggestCommand(fill))
                        .withHoverEvent(new HoverEvent.ShowText(Component.translatable(K + "help.click"))))
                .append(Component.literal(": ").withStyle(Feedback.Kind.ROW.colour))
                .append(Component.translatable(e.key()).withStyle(Feedback.Kind.ROW.colour));
    }

    /** Where the first argument or optional part starts, keeping the space before it. */
    private static int firstPart(String s) {
        int a = s.indexOf('<'), b = s.indexOf('[');
        int i = a < 0 ? b : b < 0 ? a : Math.min(a, b);
        return i < 0 ? s.length() : i;
    }

    /** Lists the commands under a typed start ("/rift", "/rift party") that this source may use. */
    public static int help(CommandSourceStack src, String prefix) {
        List<CommandHelp.Entry> rows = CommandHelp.under(prefix, isOp(src));
        if (rows.isEmpty()) return fail(src, K + "help.none", prefix);
        title(src, K + "help.title", prefix);
        for (CommandHelp.Entry e : rows) src.sendSuccess(() -> line(e), false);
        return rows.size();
    }

    /**
     * Run when a command is typed with parts missing ("/rift show"): a red "not complete" line, then the usage of
     * every command that starts the same way. Its own class so the command-tree test can tell it from a real command.
     */
    public record Usage(String prefix) implements Command<CommandSourceStack> {
        @Override
        public int run(CommandContext<CommandSourceStack> c) {
            CommandSourceStack src = c.getSource();
            List<CommandHelp.Entry> rows = CommandHelp.under(prefix, isOp(src));
            src.sendFailure(Component.translatable(K + "usage", prefix));
            for (CommandHelp.Entry e : rows) src.sendSuccess(() -> line(e), false);
            return 0;
        }
    }

    /** Lists the help under a typed start: for a bare root or {@code help}. Its own class, like {@link Usage}. */
    public record Help(String prefix) implements Command<CommandSourceStack> {
        @Override
        public int run(CommandContext<CommandSourceStack> c) {
            return help(c.getSource(), prefix);
        }
    }

    /**
     * Suggests the names that match what is typed. {@code quote}: for a {@code string()} argument, a name with spaces
     * or other marks is offered in quotes, so it parses.
     */
    public static CompletableFuture<Suggestions> suggest(Stream<String> names, SuggestionsBuilder b, boolean quote) {
        return SharedSuggestionProvider.suggest(names.filter(n -> n != null && !n.isBlank()).map(n -> quote ? quoted(n) : n).distinct(), b);
    }

    /** The name as a {@code string()} argument takes it: as is when it is one plain word, else in quotes. */
    public static String quoted(String name) {
        for (int i = 0; i < name.length(); i++)
            if (!StringReader.isAllowedInUnquotedString(name.charAt(i))) return '"' + name.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
        return name;
    }
}
