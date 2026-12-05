package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Every lang key the code names is in en_us.json (a missing key only shows in game, as the raw key). */
class LangKeysTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Pattern KEY = Pattern.compile("\"([a-z_]+\\.draconicascension\\.[a-zA-Z0-9_.]*)\"");

    /**
     * Keys built at run time: a prefix in the code plus a short code passed around as a string. Each list is every code
     * the named classes can hand to that prefix (PedestalTile.tell, TabletPortals.tell, TabletService.text).
     */
    private static final Map<String, String[]> FAMILIES = Map.of(
            "msg.draconicascension.dislocator_pedestal.", new String[]{"added", "blocked", "bound", "capacitor_in", "hold_dry",
                    "hold_low", "no_landing", "no_use", "not_owner", "nothing_to_add", "opened", "slot_full", "timeout"},
            "msg.draconicascension.dislocator_tablet.", new String[]{"blocked", "low_charge", "no_landing", "not_team", "not_yours",
                    "opened", "opened_party", "tablet_gone", "timeout"},
            "screen.draconicascension.dislocator_tablet.err.", new String[]{"active_full", "back_here", "blocked", "cooldown",
                    "disabled", "full", "icon_empty", "link_gone", "low_charge", "max_open", "no_back", "no_cross_dim", "no_dim",
                    "no_home", "no_landing", "no_link", "no_party", "no_point", "no_recall", "no_room", "no_room_party", "no_tablet",
                    "none_open", "not_active", "not_open", "retake_none", "sync_no_edit"},
            "msg.draconicascension.dislocator_tablet.info.", new String[]{"captured", "retake", "synced", "unlinked"},
            // Rift Vault (job 19): VaultNetwork.tell codes, VaultLogic.refusal codes, the lock message per scope
            "vault.draconicascension.msg.", new String[]{"broken", "cancelled", "changed_meanwhile", "key_gone", "locked.personal",
                    "locked.public", "locked.team", "moved_away", "no_access", "no_client", "not_at_vault", "not_owner", "same_key",
                    "too_late", "use_lid"},
            "vault.draconicascension.mode.", new String[]{"both", "both.short", "extract", "extract.short", "insert", "insert.short",
                    "off", "off.short"},
            "vault.draconicascension.side.", new String[]{"down", "down.short", "east", "east.short", "north", "north.short", "south",
                    "south.short", "up", "up.short", "west", "west.short"},
            "vault.draconicascension.scope.", new String[]{"personal", "public", "team"},
            "vault.draconicascension.tier.", new String[]{"chaotic", "draconic", "drake", "wyvern"});

    @Test
    void everyLiteralKeyIsInTheLangFile() throws IOException {
        String lang = Files.readString(LANG);
        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                String text = Files.readString(p);
                Matcher m = KEY.matcher(text);
                while (m.find()) {
                    String key = m.group(1);
                    if (key.endsWith(".")) continue; // a prefix, checked through FAMILIES
                    // GuiToolkit takes a prefix without the dot
                    if (text.substring(Math.max(0, m.start() - 15), m.start()).contains("GuiToolkit(")) continue;
                    if (!lang.contains("\"" + key + "\"")) missing.add(SRC.relativize(p) + ": " + key);
                }
            }
        }
        assertTrue(missing.isEmpty(), "missing from en_us.json:\n" + String.join("\n", missing));
    }

    @Test
    void everyBuiltKeyIsInTheLangFile() throws IOException {
        String lang = Files.readString(LANG);
        List<String> missing = new ArrayList<>();
        FAMILIES.forEach((prefix, codes) -> {
            for (String c : codes) if (!lang.contains("\"" + prefix + c + "\"")) missing.add(prefix + c);
        });
        assertTrue(missing.isEmpty(), "missing from en_us.json:\n" + String.join("\n", missing));
    }

    @Test
    void theFamilyPrefixesAreStillUsed() throws IOException {
        String ped = Files.readString(SRC.resolve("pedestal/PedestalTile.java"));
        String portals = Files.readString(SRC.resolve("tablet/TabletPortals.java"));
        String service = Files.readString(SRC.resolve("tablet/TabletService.java"));
        assertTrue(ped.contains("\"msg.draconicascension.dislocator_pedestal.\" + key"), "PedestalTile.tell");
        assertTrue(portals.contains("\"msg.draconicascension.dislocator_tablet.\" + key"), "TabletPortals.tell");
        assertTrue(service.contains("\"screen.draconicascension.dislocator_tablet.err.\" + err"), "TabletService.text");
        String network = Files.readString(SRC.resolve("vault/VaultNetwork.java"));
        assertTrue(network.contains("\"vault.draconicascension.msg.\" + code"), "VaultNetwork.tell");
        assertTrue(network.contains("\"vault.draconicascension.scope.\" + scope.id()"), "VaultNetwork.scopeName");
    }
}
