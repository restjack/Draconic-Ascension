package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.vault.client.VaultJeiBridge;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Run 2f: the client-side rules with no Minecraft types (message switches, search history, JEI sync) and the screen's lang keys. */
class VaultClientBitsTest {
    @Test
    void statusLineOrPopupsAlwaysShow() {
        assertArrayEquals(new boolean[]{false, true}, VaultLogic.messageSwitches(false, false), "both off: the pop-ups come back");
        assertArrayEquals(new boolean[]{true, false}, VaultLogic.messageSwitches(true, false));
        assertArrayEquals(new boolean[]{false, true}, VaultLogic.messageSwitches(false, true));
        assertArrayEquals(new boolean[]{true, true}, VaultLogic.messageSwitches(true, true));
    }

    @Test
    void recentSearchesKeepTheLastFive() {
        List<String> l = List.of();
        for (String q : new String[]{"a", "b", "c", "d", "e", "f"}) l = VaultLogic.withRecent(l, q, 5);
        assertEquals(List.of("f", "e", "d", "c", "b"), l);
        assertEquals(List.of("c", "f", "e", "d", "b"), VaultLogic.withRecent(l, " c ", 5), "a repeat moves to the front");
        assertEquals(l, VaultLogic.withRecent(l, "  ", 5), "blank is not saved");
    }

    @Test
    void jeiSyncBothWays() {
        assertNull(VaultJeiBridge.sync("dirt", "dirt", "dirt"), "nothing changed");
        assertEquals("stone", VaultJeiBridge.sync("stone", "dirt", "dirt"), "typed in the vault");
        assertEquals("@mekanism", VaultJeiBridge.sync("dirt", "@mekanism", "dirt"), "typed in JEI");
        assertEquals("vault", VaultJeiBridge.sync("vault", "jei", "old"), "both changed: the vault wins");
        assertEquals("", VaultJeiBridge.sync(null, "x", "x"));
    }

    private static final Path CLIENT = Path.of("src/main/java/dev/restjack/draconicascension/vault/client");
    private static final Pattern TR = Pattern.compile("tr\\(\"([a-z_.]+)\"|tr\\([a-zA-Z]+ \\? \"([a-z_.]+)\" : \"([a-z_.]+)\"|card\\([^\"]*\"([a-z_.]+)\"\\)|label\\(\"([a-z_.]+)\"");

    /** Every key the vault screen names through its toolkit is in en_us.json. */
    @Test
    void screenKeysAreInTheLangFile() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"),
                StandardCharsets.UTF_8)).getAsJsonObject();
        String pre = "screen.draconicascension.rift_vault.";
        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.list(CLIENT)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                Matcher m = TR.matcher(Files.readString(p));
                // part 2: the Vault Tablet / Terminal list has its own prefix
                String filePre = p.getFileName().toString().startsWith("RiftList") ? "screen.draconicascension.rift_list." : pre;
                while (m.find())
                    for (int g = 1; g <= m.groupCount(); g++) {
                        String k = m.group(g);
                        if (k != null && !k.endsWith(".") && !lang.has(filePre + k) && !lang.has(k)) missing.add(p.getFileName() + ": " + k);
                    }
            }
        }
        for (VaultSort.Order o : VaultSort.Order.values()) if (!lang.has(pre + "sort." + o.id)) missing.add("sort." + o.id);
        for (String k : new String[]{"craft", "memory", "name_in_title", "status_line", "popups"})
            for (String suffix : new String[]{"", ".info"}) if (!lang.has(pre + k + suffix)) missing.add(k + suffix);
        for (String k : new String[]{"name.hint", "chip.hint"})
            for (String suffix : new String[]{"", ".tip", ".info"}) if (!lang.has(pre + k + suffix)) missing.add(k + suffix);
        for (VaultKey.Scope s : VaultKey.Scope.values()) if (!lang.has(pre + "scope." + s.id() + ".info")) missing.add("scope." + s.id() + ".info");
        assertTrue(missing.isEmpty(), "missing from en_us.json:\n" + String.join("\n", missing));
    }
}
