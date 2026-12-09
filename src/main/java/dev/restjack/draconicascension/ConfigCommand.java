package dev.restjack.draconicascension;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import dev.restjack.draconicascension.ui.CommandFeedback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Locale;
import java.util.Map;

/**
 * {@code /da config list|get|set} (#75, ops): read and change DA's config files in game, also on a dedicated server
 * where the Mods list's Config screen can't reach the server's files. A value is checked against the option's type and
 * range, put in the file and saved; saving fires NeoForge's {@code ModConfigEvent.Reloading}, the same path as an edited
 * file, so every feature reads the new value, NeoForge sends the server file to players and {@link TuningSync} sends
 * the common file's numbers. An option marked for a restart is saved too, and the reply says it waits for the restart.
 * <p>
 * Files: {@code common}, {@code server} (the world's own copy in {@code serverconfig/} when it has one) and
 * {@code startup}. The client file is each computer's own: the Config screen edits it. The plain logic is
 * {@link ConfigEdit}.
 */
public final class ConfigCommand {
    private ConfigCommand() {}

    private static final String K = "command.draconicascension.config.";

    /** The files the command edits, by the word typed. */
    public enum File {
        COMMON, SERVER, STARTUP;

        public String word() {
            return name().toLowerCase(Locale.ROOT);
        }

        public ModConfigSpec spec() {
            return switch (this) {
                case COMMON -> ConfigFiles.COMMON;
                case SERVER -> ConfigFiles.SERVER;
                case STARTUP -> Installer.spec();
            };
        }

        public static File of(String word) {
            for (File f : values()) if (f.word().equalsIgnoreCase(word)) return f;
            return null;
        }
    }

    /** The {@code config} branch under {@code /da}. */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("config").executes(new CommandFeedback.Help("/da config"))
                .then(Commands.literal("list").executes(new CommandFeedback.Usage("/da config list"))
                        .then(file().executes(c -> list(c.getSource(), word(c, "file"), ""))
                                .then(path(true).executes(c -> list(c.getSource(), word(c, "file"), word(c, "path"))))))
                .then(Commands.literal("get").executes(new CommandFeedback.Usage("/da config get"))
                        .then(file().executes(new CommandFeedback.Usage("/da config get <file>"))
                                .then(path(false).executes(c -> get(c.getSource(), word(c, "file"), word(c, "path"))))))
                .then(Commands.literal("set").executes(new CommandFeedback.Usage("/da config set"))
                        .then(file().executes(new CommandFeedback.Usage("/da config set <file>"))
                                .then(path(false).executes(new CommandFeedback.Usage("/da config set <file> <path>"))
                                        .then(Commands.argument("value", StringArgumentType.greedyString()).suggests(VALUES)
                                                .executes(c -> set(c.getSource(), word(c, "file"), word(c, "path"), word(c, "value")))))));
    }

    private static String word(CommandContext<CommandSourceStack> c, String name) {
        return StringArgumentType.getString(c, name);
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> file() {
        return Commands.argument("file", StringArgumentType.word())
                .suggests((c, b) -> CommandFeedback.suggest(java.util.Arrays.stream(File.values()).map(File::word), b, false));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> path(boolean sectionsOnly) {
        return Commands.argument("path", StringArgumentType.word()).suggests((c, b) -> {
            File f = File.of(word(c, "file"));
            if (f == null) return b.buildFuture();
            for (String s : ConfigEdit.suggest(f.spec().getSpec(), b.getRemaining(), sectionsOnly)) b.suggest(s);
            return b.buildFuture();
        });
    }

    private static final SuggestionProvider<CommandSourceStack> VALUES = (c, b) -> {
        File f = File.of(word(c, "file"));
        if (f != null && ConfigEdit.find(f.spec().getSpec(), word(c, "path")) instanceof ModConfigSpec.ValueSpec vs)
            return CommandFeedback.suggest(ConfigEdit.suggestValues(vs).stream(), b, false);
        return b.buildFuture();
    };

    /** The file for a typed word, or null after a red line saying what went wrong. */
    private static File file(CommandSourceStack src, String word) {
        File f = File.of(word);
        if (f == null) {
            CommandFeedback.fail(src, K + "unknown_file", word);
            return null;
        }
        if (!f.spec().isLoaded()) {
            CommandFeedback.fail(src, K + "not_loaded", f.word());
            return null;
        }
        return f;
    }

    private static String trim(String path) {
        String p = path.trim();
        while (p.endsWith(".")) p = p.substring(0, p.length() - 1);
        return p;
    }

    /** Lists a file's top sections, or what is in one section (its sections, then its options with their values). */
    static int list(CommandSourceStack src, String fileWord, String rawPath) {
        File f = file(src, fileWord);
        if (f == null) return 0;
        String path = trim(rawPath);
        Object node = ConfigEdit.find(f.spec().getSpec(), path);
        if (node == null) return CommandFeedback.fail(src, K + "unknown_path", path, f.word());
        if (node instanceof ModConfigSpec.ValueSpec) return get(src, fileWord, path);
        UnmodifiableConfig section = (UnmodifiableConfig) node;
        if (path.isEmpty()) CommandFeedback.title(src, K + "list.file", f.word());
        else CommandFeedback.title(src, K + "list.section", path, f.word());
        int n = 0;
        String start = path.isEmpty() ? "" : path + ".";
        for (Map.Entry<String, Object> e : section.valueMap().entrySet()) {
            if (!(e.getValue() instanceof UnmodifiableConfig sub)) continue;
            int count = ConfigEdit.count(sub);
            CommandFeedback.row(src, ConfigEdit.sectionRowKey(count), start + e.getKey(), count);
            n++;
        }
        for (Map.Entry<String, Object> e : section.valueMap().entrySet()) {
            if (!(e.getValue() instanceof ModConfigSpec.ValueSpec vs)) continue;
            String full = start + e.getKey();
            String key = vs.restartType() == ModConfigSpec.RestartType.NONE ? "list.value" : "list.value_restart";
            CommandFeedback.row(src, K + key, full, ConfigEdit.show(saved(f, full)));
            n++;
        }
        return n;
    }

    /** The value in the file (what a restart will use). */
    private static Object saved(File f, String path) {
        Object cv = f.spec().getValues().get(ConfigEdit.split(path));
        return cv instanceof ModConfigSpec.ConfigValue<?> v ? v.getRaw() : null;
    }

    /** One option: its value, default, what it allows, a restart note, and its comment. */
    static int get(CommandSourceStack src, String fileWord, String rawPath) {
        File f = file(src, fileWord);
        if (f == null) return 0;
        String path = trim(rawPath);
        Object node = ConfigEdit.find(f.spec().getSpec(), path);
        if (node == null) return CommandFeedback.fail(src, K + "unknown_path", path, f.word());
        if (!(node instanceof ModConfigSpec.ValueSpec vs)) return CommandFeedback.fail(src, K + "section", path, f.word());
        CommandFeedback.title(src, K + "get.title", path, f.word());
        CommandFeedback.row(src, K + "get.value", ConfigEdit.show(saved(f, path)));
        CommandFeedback.row(src, K + "get.default", ConfigEdit.show(vs.getDefault()));
        CommandFeedback.row(src, K + "get.allowed", allowed(vs));
        if (vs.restartType() != ModConfigSpec.RestartType.NONE)
            CommandFeedback.row(src, K + "get.restart_" + vs.restartType().name().toLowerCase(Locale.ROOT));
        if (vs.getComment() != null)
            for (String line : vs.getComment().split("\n")) {
                if (line.isBlank() || line.equals(ConfigFiles.WORLD_RESTART)) continue;
                CommandFeedback.row(src, Component.literal(line.trim()));
            }
        return 1;
    }

    private static Component allowed(ModConfigSpec.ValueSpec vs) {
        ConfigEdit.Allowed a = ConfigEdit.allowed(vs);
        return Component.translatable(K + "allowed." + a.key(), a.args().toArray());
    }

    /** Checks the value, saves it to the file and fires the reload; the reply names the old and new value. */
    @SuppressWarnings("unchecked")
    static int set(CommandSourceStack src, String fileWord, String rawPath, String text) {
        File f = file(src, fileWord);
        if (f == null) return 0;
        String path = trim(rawPath);
        Object node = ConfigEdit.find(f.spec().getSpec(), path);
        if (node == null) return CommandFeedback.fail(src, K + "unknown_path", path, f.word());
        if (!(node instanceof ModConfigSpec.ValueSpec vs)) return CommandFeedback.fail(src, K + "section", path, f.word());
        if (ConfigEdit.kind(vs) == ConfigEdit.Kind.LIST) return CommandFeedback.fail(src, K + "list_option", path);
        Object value = ConfigEdit.parse(vs, text);
        if (value == null) return CommandFeedback.fail(src, K + "bad_value", text.trim(), path, allowed(vs));
        ModConfigSpec.ConfigValue<Object> cv = (ModConfigSpec.ConfigValue<Object>) f.spec().getValues().get(ConfigEdit.split(path));
        Object old = cv.getRaw();
        String oldText = ConfigEdit.show(old), newText = ConfigEdit.show(value);
        if (oldText.equals(newText)) {
            CommandFeedback.notice(src, K + "same", path, newText);
            return 0;
        }
        cv.set(value);
        f.spec().save(); // writes the file and fires ModConfigEvent.Reloading: the normal reload path
        DraconicAscension.LOG.info("Config {} {} set from {} to {} by {}", f.word(), path, oldText, newText, src.getTextName());
        String key = switch (vs.restartType()) {
            case NONE -> "set";
            case WORLD -> "set_world";
            case GAME -> "set_game";
        };
        return CommandFeedback.done(src, true, K + key, path, f.word(), oldText, newText);
    }
}
