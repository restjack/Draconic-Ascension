package dev.restjack.draconicascension.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Every DA command in one table (#132): the usage line, its help text (a lang key), who may use it, and the old forms
 * that still work. Help ({@code /rift help}, {@code /da help}, a bare {@code /rift}) and the usage line of a command
 * typed with parts missing both read it, and {@code docs/ui/COMMANDS.md} lists the same rows (checked by a test). A
 * GameTest walks the real command tree and fails on a command missing here, or a row with no command behind it.
 * Plain Java: the chat side is {@link CommandFeedback}.
 *
 * <p>Usage syntax: {@code word} is typed as is, {@code <name>} is an argument (the Brigadier argument's name),
 * {@code [x]} may be left out (an argument inside: {@code [<tier>]}), {@code a|b} is one of the words.
 *
 * <p>Naming (style guide, "Commands"): {@code list} lists all of a kind, {@code show} shows one thing, {@code on} /
 * {@code off} switch, and other verbs say what they do ({@code delete}, {@code move}, {@code invite}).
 */
public final class CommandHelp {
    private CommandHelp() {}

    /**
     * One command. {@code key} is the help text's lang key; {@code op} = game masters only (permission level 2);
     * {@code old} = earlier forms that still run the same thing (kept for admins and command blocks, not shown in help);
     * {@code hidden} = runs, but is left out of help (a removed feature that only says where it went).
     */
    public record Entry(String syntax, String key, boolean op, List<String> old, boolean hidden) {
        /** The root word: "rift" or "da". */
        public String root() {
            return syntax.substring(1, syntax.indexOf(' ') < 0 ? syntax.length() : syntax.indexOf(' '));
        }
    }

    private static final String K = "command.draconicascension.help.";

    private static Entry op(String syntax, String key, String... old) {
        return new Entry(syntax, K + key, true, List.of(old), false);
    }

    private static Entry anyone(String syntax, String key, String... old) {
        return new Entry(syntax, K + key, false, List.of(old), false);
    }

    /** Every command, in help order. */
    public static final List<Entry> ALL = List.of(
            anyone("/rift help", "rift.help"),
            // Rift channels (admins)
            op("/rift list", "rift.list"),
            op("/rift show <channel>", "rift.show", "/rift inspect <channel>"),
            op("/rift stats", "rift.stats"),
            op("/rift set <channel> owner <player>", "rift.set.owner"),
            op("/rift set <channel> visibility <visibility>", "rift.set.visibility"),
            op("/rift set <channel> name <name>", "rift.set.name"),
            op("/rift delete <channel>", "rift.delete", "/rift set <channel> delete"),
            op("/rift prune <channel>", "rift.prune"),
            // Rift parties (every player; only without FTB Teams)
            anyone("/rift party create <name>", "rift.party.create"),
            anyone("/rift party invite <player>", "rift.party.invite", "/rift party add <player>"),
            anyone("/rift party accept <leader>", "rift.party.accept"),
            anyone("/rift party leave", "rift.party.leave"),
            anyone("/rift party show", "rift.party.show", "/rift party list"),
            // Rift Vault channels (admins)
            op("/rift vault list [<filter>]", "rift.vault.list"),
            op("/rift vault show <channel>", "rift.vault.show", "/rift vault info <channel>"),
            op("/rift vault orphans", "rift.vault.orphans"),
            op("/rift vault move <channel> <scope> <owner> <colour1> <colour2> <colour3> [<tier>]", "rift.vault.move"),
            op("/rift vault recover <channel> [<player>]", "rift.vault.recover"),
            op("/rift vault tablet list <player>", "rift.vault.tablet.list", "/rift vault tablets <player>"),
            op("/rift vault tablet restore <player> <tablet>", "rift.vault.tablet.restore"),
            // removed with the Rift Crystal's alerts (#95): says where they went
            new Entry("/rift alerts [on|off]", K + "rift.alerts", false, List.of(), true),
            // feature switches (admins); /da help for everyone since #550 (players see only /da report)
            anyone("/da help", "da.help"),
            op("/da feature", "da.feature.list"),
            op("/da feature <key>", "da.feature.show"),
            op("/da feature <key> on|off", "da.feature.set"),
            // config files (admins, #75)
            op("/da config list <file> [<path>]", "da.config.list"),
            op("/da config get <file> <path>", "da.config.get"),
            op("/da config set <file> <path> <value>", "da.config.set"),
            // bug report for an issue (#453); #550: every player, the short version for non-ops
            anyone("/da report", "da.report"),
            // before removing DA: Vault items into vanilla containers (admins, #451)
            op("/da export", "da.export"),
            op("/da export all [<pos>]", "da.export.all"),
            op("/da export confirm", "da.export.confirm"),
            // chunk loaders: list and release (admins, #544)
            op("/da chunks [<kind>]", "da.chunks.list"),
            op("/da chunks release <dimension> <pos>", "da.chunks.release"),
            // Crystal Quarries: list, show, stop and start (admins, #545)
            op("/da quarry list [<player>]", "da.quarry.list"),
            op("/da quarry show <dimension> <pos>", "da.quarry.show"),
            op("/da quarry stop <dimension> <pos>", "da.quarry.stop"),
            op("/da quarry start <dimension> <pos>", "da.quarry.start"),
            // machine owners (admins, #546)
            op("/da owner <pos>", "da.owner.show"),
            op("/da owner <pos> <player>", "da.owner.set"),
            op("/da owner <pos> clear", "da.owner.clear"),
            // Ward Crystals (admins, #547)
            op("/da ward list [<player>]", "da.ward.list"),
            op("/da ward show <dimension> <pos>", "da.ward.show"),
            op("/da ward off <dimension> <pos>", "da.ward.off"),
            op("/da ward on <dimension> <pos>", "da.ward.on"),
            // Celestial Manipulators (admins, #548)
            op("/da celestial", "da.celestial"),
            op("/da celestial clear", "da.celestial.clear.all"),
            op("/da celestial clear <dimension> <pos>", "da.celestial.clear"),
            // retrogen status (admins, #549)
            op("/da retrogen", "da.retrogen"),
            op("/da retrogen show", "da.retrogen.show"),
            // Crystal Companion ids (admins, #613 part 6)
            op("/da companion list [<player>]", "da.companion.list"),
            op("/da companion clear <id>", "da.companion.clear"),
            op("/da companion adopt [<id>]", "da.companion.adopt"));

    /** The rows help shows for a typed start ("/rift", "/rift party", "/rift set <channel>"), in table order. */
    public static List<Entry> under(String prefix, boolean isOp) {
        String p = prefix.trim().toLowerCase(Locale.ROOT);
        List<Entry> out = new ArrayList<>();
        for (Entry e : ALL) {
            if (e.hidden() || e.op() && !isOp) continue;
            String s = e.syntax().toLowerCase(Locale.ROOT);
            if (s.equals(p) || s.startsWith(p + " ")) out.add(e);
        }
        return out;
    }

    /** Every form one syntax stands for: optional parts left in or out, each word of an a|b. */
    public static List<String> expand(String syntax) {
        List<String> out = new ArrayList<>();
        expand(syntax.trim().split(" "), 0, "", out);
        return out;
    }

    private static void expand(String[] parts, int i, String sofar, List<String> out) {
        if (i == parts.length) {
            out.add(sofar);
            return;
        }
        String t = parts[i];
        boolean optional = t.startsWith("[") && t.endsWith("]");
        if (optional) {
            // an optional part ends the line: everything after it is optional too, as in Brigadier
            out.add(sofar);
            t = t.substring(1, t.length() - 1);
        }
        for (String word : t.split("\\|")) expand(parts, i + 1, sofar.isEmpty() ? word : sofar + " " + word, out);
    }

    /** Every form a row and its old forms stand for. */
    public static List<String> allForms(Entry e) {
        List<String> out = new ArrayList<>(expand(e.syntax()));
        for (String o : e.old()) out.addAll(expand(o));
        return out;
    }
}
