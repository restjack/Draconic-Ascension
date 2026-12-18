package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** #132: the command table, its help texts, the doc table and the usage-line rules. */
class CommandHelpTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path DOC = Path.of("docs/ui/COMMANDS.md");

    @Test
    void expandsOptionalPartsAndChoices() {
        assertEquals(List.of("/rift list"), CommandHelp.expand("/rift list"));
        assertEquals(List.of("/rift vault list", "/rift vault list <filter>"), CommandHelp.expand("/rift vault list [<filter>]"));
        assertEquals(List.of("/rift alerts", "/rift alerts on", "/rift alerts off"), CommandHelp.expand("/rift alerts [on|off]"));
        assertEquals(List.of("/da feature <key> on", "/da feature <key> off"), CommandHelp.expand("/da feature <key> on|off"));
    }

    @Test
    void helpShowsOnlyWhatTheSourceMayUse() {
        List<CommandHelp.Entry> player = CommandHelp.under("/rift", false);
        assertFalse(player.isEmpty());
        assertTrue(player.stream().noneMatch(CommandHelp.Entry::op), "a player sees no op commands");
        assertTrue(player.stream().anyMatch(e -> e.syntax().startsWith("/rift party ")), "a player sees the party commands");
        assertTrue(CommandHelp.under("/rift", true).size() > player.size(), "an op sees more");
        // #550: a player may use /da help and /da report (the short version); the rest of /da is for ops
        assertEquals(List.of("/da help", "/da report"), CommandHelp.under("/da", false).stream().map(CommandHelp.Entry::syntax).toList());
        assertTrue(CommandHelp.under("/rift", true).stream().noneMatch(CommandHelp.Entry::hidden), "removed commands stay out of help");
    }

    @Test
    void usageMatchesWholeWordsOnly() {
        assertEquals(List.of("/rift set <channel> owner <player>", "/rift set <channel> visibility <visibility>", "/rift set <channel> name <name>"),
                CommandHelp.under("/rift set <channel>", true).stream().map(CommandHelp.Entry::syntax).toList());
        assertEquals(List.of("/rift vault show <channel>"), CommandHelp.under("/rift vault show", true).stream().map(CommandHelp.Entry::syntax).toList());
        assertTrue(CommandHelp.under("/rift sh", true).isEmpty(), "a part of a word is no match");
    }

    @Test
    void everyFormIsUniqueAndEveryRootIsDa() {
        Set<String> seen = new HashSet<>();
        for (CommandHelp.Entry e : CommandHelp.ALL) {
            assertTrue(e.root().equals("rift") || e.root().equals("da"), e.syntax());
            for (String f : CommandHelp.allForms(e)) assertTrue(seen.add(f), "two rows run " + f);
        }
    }

    @Test
    void everyHelpTextIsInTheLangFile() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        List<String> missing = new ArrayList<>();
        for (CommandHelp.Entry e : CommandHelp.ALL) if (!lang.has(e.key())) missing.add(e.key());
        assertEquals(List.of(), missing);
    }

    @Test
    void theDocListsEveryRowAndOldForm() throws IOException {
        String doc = Files.readString(DOC);
        List<String> missing = new ArrayList<>();
        for (CommandHelp.Entry e : CommandHelp.ALL) {
            if (!doc.contains("`" + e.syntax().replace("|", "\\|") + "`")) missing.add(e.syntax());
            for (String o : e.old()) if (!doc.contains("`" + o.replace("|", "\\|") + "`")) missing.add(o);
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void errorsSayWhatToDoNext() throws IOException {
        // every red line ends with a next step: a command to type, a word to use, or "first" / "again"
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        List<String> keys = List.of("command.draconicascension.rift.unknown", "command.draconicascension.rift.visibility",
                "command.draconicascension.rift.party_in", "command.draconicascension.rift.party_none", "command.draconicascension.rift.party_other",
                "command.draconicascension.rift.party_no_invite", "command.draconicascension.rift.party_not_leader",
                "command.draconicascension.rift_vault.unknown", "command.draconicascension.rift_vault.bad_scope",
                "command.draconicascension.rift_vault.bad_owner", "command.draconicascension.rift_vault.no_team",
                "command.draconicascension.rift_vault.bad_colour", "command.draconicascension.rift_vault.key_used",
                "command.draconicascension.rift_vault.bad_tier", "command.draconicascension.rift_vault.cards",
                "command.draconicascension.rift_vault.tablet.unknown", "command.draconicascension.rift_vault.tablet.not_unique",
                "command.draconicascension.rift_vault.tablet.hold", "command.draconicascension.feature.unknown",
                "command.draconicascension.config.unknown_file", "command.draconicascension.config.not_loaded",
                "command.draconicascension.config.unknown_path", "command.draconicascension.config.section",
                "command.draconicascension.config.list_option", "command.draconicascension.config.bad_value");
        List<String> bad = new ArrayList<>();
        for (String k : keys) {
            String v = lang.get(k).getAsString().toLowerCase(java.util.Locale.ROOT);
            if (!(v.contains("/") || v.contains("use ") || v.contains("first") || v.contains("again") || v.contains("give ") || v.contains("pick ")))
                bad.add(k);
        }
        assertEquals(List.of(), bad);
    }
}
