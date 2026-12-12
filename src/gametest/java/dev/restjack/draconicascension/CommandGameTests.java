package dev.restjack.draconicascension;

import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.restjack.draconicascension.rift.RiftCommands;
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.ui.CommandFeedback;
import dev.restjack.draconicascension.ui.CommandHelp;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.permissions.PermissionSet;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * #132: the real command tree matches {@code ui.CommandHelp} (every command has a row, every row and old form has a
 * command), help shows only what the source may use, a command with parts missing shows its usage, and the old forms
 * still run.
 */
public final class CommandGameTests {
    private CommandGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("commands_tree_matches_table", DAGameTests.AIR_5x4x5, 20, CommandGameTests::treeMatchesTable),
                new DAGameTests.Test("commands_help_and_usage", DAGameTests.AIR_5x4x5, 20, CommandGameTests::helpAndUsage),
                new DAGameTests.Test("commands_old_forms_run", DAGameTests.AIR_5x4x5, 20, CommandGameTests::oldFormsRun));
    }

    /** Every runnable path under a node, as usage text ("/rift show <channel>"), leaving out help and usage nodes. */
    private static void walk(CommandNode<CommandSourceStack> node, String path, TreeSet<String> out) {
        for (CommandNode<CommandSourceStack> child : node.getChildren()) {
            String word = child instanceof LiteralCommandNode<?> l ? l.getLiteral()
                    : child instanceof ArgumentCommandNode<?, ?> a ? "<" + a.getName() + ">" : child.getName();
            String p = path.isEmpty() ? "/" + word : path + " " + word;
            var cmd = child.getCommand();
            boolean helpNode = cmd instanceof CommandFeedback.Help;
            if (cmd != null && !(cmd instanceof CommandFeedback.Usage) && (!helpNode || p.endsWith(" help"))) out.add(p);
            walk(child, p, out);
        }
    }

    static void treeMatchesTable(GameTestHelper helper) {
        var root = helper.getLevel().getServer().getCommands().getDispatcher().getRoot();
        TreeSet<String> tree = new TreeSet<>();
        for (String r : List.of("rift", "da")) {
            CommandNode<CommandSourceStack> n = root.getChild(r);
            helper.assertTrue(n != null, "/" + r + " is registered");
            // the bare root runs help, so it is left out like the other help nodes
            walk(n, "/" + r, tree);
        }
        // #366: the showcase binder is a dev-only command (registered here because the GameTest server is a dev run),
        // so it is not in the players' help table
        tree.removeIf(p -> p.startsWith("/da devshowcase"));
        tree.removeIf(p -> p.startsWith("/da devlook")); // #409: the DE screen capture's look switch, dev only as well
        tree.removeIf(p -> p.startsWith("/da devshot")); // #409: the DE screen capture's cropped picture, dev only as well
        TreeSet<String> table = new TreeSet<>();
        for (CommandHelp.Entry e : CommandHelp.ALL) table.addAll(CommandHelp.allForms(e));
        TreeSet<String> notInTable = new TreeSet<>(tree);
        notInTable.removeAll(table);
        TreeSet<String> noCommand = new TreeSet<>(table);
        noCommand.removeAll(tree);
        helper.assertTrue(notInTable.isEmpty(), "commands missing from ui.CommandHelp: " + notInTable);
        helper.assertTrue(noCommand.isEmpty(), "ui.CommandHelp rows with no command: " + noCommand);
        helper.succeed();
    }

    /** Records what a command says: every line, and the lang key of each. */
    static final class Recorder implements CommandSource {
        final List<Component> lines = new ArrayList<>();

        @Override
        public void sendSystemMessage(Component message) {
            lines.add(message);
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }

        /** The first translatable key in a line (a failure line wraps the message in an empty parent). */
        static String key(Component c) {
            if (c.getContents() instanceof TranslatableContents t) return t.getKey();
            for (Component s : c.getSiblings()) {
                String k = key(s);
                if (k != null) return k;
            }
            return null;
        }

        List<String> keys() {
            List<String> out = new ArrayList<>();
            for (Component c : lines) out.add(key(c));
            return out;
        }
    }

    static Recorder run(GameTestHelper helper, boolean op, String command) {
        var server = helper.getLevel().getServer();
        Recorder r = new Recorder();
        CommandSourceStack src = server.createCommandSourceStack().withSource(r);
        if (!op) src = src.withPermission(PermissionSet.NO_PERMISSIONS);
        server.getCommands().performPrefixedCommand(src, command);
        return r;
    }

    static void helpAndUsage(GameTestHelper helper) {
        Recorder player = run(helper, false, "rift help");
        helper.assertValueEqual(player.lines.size(), CommandHelp.under("/rift", false).size() + 1, "a player's /rift help: title + rows");
        Recorder op = run(helper, true, "rift");
        helper.assertValueEqual(op.lines.size(), CommandHelp.under("/rift", true).size() + 1, "an op's bare /rift: title + rows");
        helper.assertTrue(op.lines.size() > player.lines.size(), "an op sees more commands");

        Recorder usage = run(helper, true, "rift show");
        helper.assertValueEqual(usage.keys().get(0), "command.draconicascension.usage", "/rift show alone: not complete");
        helper.assertValueEqual(usage.lines.size(), 2, "/rift show alone: one usage line");
        Recorder set = run(helper, true, "rift set somechannel");
        helper.assertValueEqual(set.lines.size(), 4, "/rift set <channel> alone: owner, visibility and name");

        Recorder da = run(helper, true, "da help");
        helper.assertValueEqual(da.lines.size(), CommandHelp.under("/da", true).size() + 1, "/da help");
        helper.succeed();
    }

    static void oldFormsRun(GameTestHelper helper) {
        String missing = "no_such_channel_132";
        for (String cmd : List.of("rift show ", "rift inspect ", "rift delete ", "rift prune ")) {
            Recorder r = run(helper, true, cmd + missing);
            helper.assertValueEqual(r.keys(), List.of("command.draconicascension.rift.unknown"), "/" + cmd + "<unknown channel>");
        }
        for (String cmd : List.of("rift set " + missing + " delete", "rift set " + missing + " visibility private")) {
            Recorder r = run(helper, true, cmd);
            helper.assertValueEqual(r.keys(), List.of("command.draconicascension.rift.unknown"), "/" + cmd);
        }
        for (String cmd : List.of("rift vault show ", "rift vault info ")) {
            Recorder r = run(helper, true, cmd + missing);
            helper.assertValueEqual(r.keys(), List.of("command.draconicascension.rift_vault.unknown"), "/" + cmd + "<unknown channel>");
        }
        helper.assertValueEqual(RiftCommands.visibility("personal"), RiftLogic.VIS_PRIVATE, "personal");
        helper.assertValueEqual(RiftCommands.visibility("Private"), RiftLogic.VIS_PRIVATE, "private still works (#135)");
        helper.assertValueEqual(RiftCommands.visibility("team"), RiftLogic.VIS_TEAM, "team");
        helper.assertValueEqual(RiftCommands.visibility("public"), RiftLogic.VIS_PUBLIC, "public");
        helper.assertValueEqual(RiftCommands.visibility("everyone"), -1, "an unknown word");
        Recorder alerts = run(helper, false, "rift alerts off");
        helper.assertValueEqual(alerts.keys(), List.of("command.draconicascension.rift.alerts.removed"), "/rift alerts off: says where alerts went");
        helper.succeed();
    }
}
