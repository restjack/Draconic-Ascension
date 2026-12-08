package dev.restjack.draconicascension;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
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
                    "south.short", "up", "up.short", "west", "west.short", "front", "front.short", "back", "back.short", "left",
                    "left.short", "right", "right.short", "top", "top.short", "bottom", "bottom.short"},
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

    // Jade uid constants: static final Identifier NAME = Identifier.fromNamespaceAndPath(<ns>, "<path>")
    private static final Pattern UID_CONST = Pattern.compile(
            "static final Identifier (\\w+) = Identifier\\.fromNamespaceAndPath\\(([\\w.]+|\"[a-z0-9_.-]+\"), \"([a-z0-9_./-]+)\"\\)");
    private static final Pattern GET_UID = Pattern.compile("Identifier getUid\\(\\)\\s*\\{\\s*return ([\\w.]+);");

    /**
     * Jade checks in a dev client that every config key it holds has a name, as config.jade.plugin_<ns>.<path>, and throws
     * an AssertionError at the title screen if one is missing. The uids are read from the code: every getUid() in every
     * Jade plugin file, resolved to its Identifier constant, so a new provider is checked without editing this test.
     */
    @Test
    void everyJadeProviderHasItsConfigName() throws IOException {
        String lang = Files.readString(LANG);
        Map<String, String> constants = new HashMap<>(); // "Class.NAME" -> "ns:path"
        Map<Path, String> jadeFiles = new TreeMap<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String text = Files.readString(p);
                if (!text.contains("getUid()")) continue;
                jadeFiles.put(p, text);
                String cls = p.getFileName().toString().replace(".java", "");
                Matcher m = UID_CONST.matcher(text);
                while (m.find()) {
                    String ns = m.group(2).startsWith("\"") ? m.group(2).replace("\"", "")
                            : m.group(2).endsWith("MODID") ? DraconicAscension.MODID : null;
                    assertNotNull(ns, cls + "." + m.group(1) + ": namespace " + m.group(2) + " not understood");
                    constants.put(cls + "." + m.group(1), ns + ":" + m.group(3));
                }
            }
        }
        Set<String> uids = new TreeSet<>();
        List<String> problems = new ArrayList<>();
        for (var e : jadeFiles.entrySet()) {
            String cls = e.getKey().getFileName().toString().replace(".java", "");
            Matcher m = GET_UID.matcher(e.getValue());
            int found = 0;
            while (m.find()) {
                found++;
                String ref = m.group(1).contains(".") ? m.group(1) : cls + "." + m.group(1);
                String uid = constants.get(ref);
                if (uid == null) problems.add(cls + ": getUid() returns " + m.group(1) + ", not a uid constant this test can read");
                else uids.add(uid);
            }
            int calls = e.getValue().split("getUid\\(\\)", -1).length - 1;
            if (found != calls) problems.add(cls + ": " + calls + " getUid() but only " + found + " in the form 'return CONSTANT;'");
        }
        assertFalse(uids.isEmpty(), "no Jade provider uids found under " + SRC);
        for (String uid : uids) {
            String ns = uid.substring(0, uid.indexOf(':')), path = uid.substring(uid.indexOf(':') + 1);
            // Jade's check uses the raw path; its config screen swaps '/' for '.'. Keep paths free of '/' so both agree.
            if (path.contains("/")) problems.add(uid + ": a '/' in a Jade uid path gives two different lang keys");
            String key = "config.jade.plugin_" + ns + "." + path;
            if (!lang.contains("\"" + key + "\"")) problems.add("missing from en_us.json: " + key);
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    /**
     * #119 / #158 / #113: the Vault Terminal, the Chaos Planter Feeder and the Crystal Network Monitor were the Rift
     * Terminal, the Chaos Feeder and the Crystal Catalyst. No lang line may use the old names (STYLE-GUIDE.md, "Stop
     * using"). Ids keep the old words, so only values are checked. The JEI search aliases (#137, {@code OldNames}) are
     * the old names on purpose.
     */
    @Test
    void noLangLineUsesTheOldSmallBlockNames() throws IOException {
        List<String> bad = new ArrayList<>();
        for (String line : Files.readAllLines(LANG)) {
            int colon = line.indexOf("\": \"");
            if (colon < 0 || line.trim().startsWith("\"" + dev.restjack.draconicascension.compat.OldNames.KEY)) continue;
            String value = line.substring(colon + 4);
            for (String old : new String[]{"Rift Terminal", "Chaos Feeder", "Crystal Catalyst", "Rift Tablet", "Rift Colour Key"})
                if (value.contains(old)) bad.add(line.trim());
        }
        assertTrue(bad.isEmpty(), "lang lines with an old name:\n" + String.join("\n", bad));
    }

    /**
     * #131: the scythe family is "Scythe"; "Draconic Scythe" names only the Draconic tier (as "Draconic Sensor" in #118).
     * The Vault Tablet and Vault Colour Key were the Rift Tablet and Rift Colour Key (checked above).
     */
    @Test
    void draconicScytheIsOnlyTheDraconicTier() throws IOException {
        List<String> bad = new ArrayList<>();
        for (String line : Files.readAllLines(LANG)) {
            int colon = line.indexOf("\": \"");
            if (colon < 0 || !line.substring(colon + 4).contains("Draconic Scythe")) continue;
            if (!line.trim().startsWith("\"item.draconicascension.draconic_scythe\"")) bad.add(line.trim());
        }
        assertTrue(bad.isEmpty(), "\"Draconic Scythe\" as the family name (use \"Scythe\"):\n" + String.join("\n", bad));
    }

    /**
     * #131: item tooltips say what the item does; how to use it is a {@code KeyHints} line at the end ("Right-click:
     * ..."), not a sentence that starts with the key. Covers the items of the item review.
     */
    @Test
    void reviewedItemTooltipsLeaveKeysToKeyHints() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        List<String> bad = new ArrayList<>();
        for (String what : List.of("rift.upgrade", "injector_kit", "rift_vault_kit", "rift_colour_key", "rift_tablet.what",
                "rift_tablet.pair", "looting_module", "soulbound", "drake_gear", "scythe")) {
            String key = "tooltip.draconicascension." + what;
            if (!lang.has(key)) { bad.add("missing " + key); continue; }
            String v = lang.get(key).getAsString().toLowerCase(java.util.Locale.ROOT);
            if (v.startsWith("right-click") || v.startsWith("sneak") || v.contains(". right-click") || v.contains(". sneak"))
                bad.add(key + " = " + lang.get(key).getAsString());
        }
        for (String use : List.of("rift.upgrade.use", "injector_kit.use", "rift_vault_kit.use", "rift_colour_key.use"))
            if (!lang.has("tooltip.draconicascension." + use)) bad.add("missing hint effect tooltip.draconicascension." + use);
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }
}
