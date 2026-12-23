package dev.restjack.draconicascension;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #292: every key in en_us.json is used somewhere, or is on {@link #ALLOWED} with the reason the search can't see the use.
 * A key left behind when its last use goes fails here, so the next lang cleanup is automatic: remove the key (and the same
 * key in any other lang file), or, if the code builds it in a way this test can't follow, add it to {@link #ALLOWED}.
 *
 * <p>A key counts as used when:
 * <ul>
 * <li>the whole key is a string in the code (main or GameTests), or is anywhere in the resources (guide pages, JSON);</li>
 * <li>a package builds it from parts: a prefix string of that package ("screen.draconicascension.weave", also
 *     "screen.draconicascension." + "weave") and a rest string of the same package ("info.owner", or a piece such as
 *     "info.h." or "_on" that the code joins to a name);</li>
 * <li>an end piece joined after a name ({@code key + ".info"}) counts only when the key without that end is used as well
 *     (#309: "core_monitor.done.info" stayed after "done" went);</li>
 * <li>a piece joined to a number ({@code "mode." + i}, key "mode.0") counts only when one file has the piece and the
 *     prefix (or the id that makes it), so another screen's "mode." in the package does not keep it (#326);</li>
 * <li>a prefix string ending in '.' or '_' is joined straight to a value ({@code "jei.draconicascension.info." + id});</li>
 * <li>it ends in {@code _one} ({@code ui.Plural}) and the key without it is used;</li>
 * <li>it is named by the game from a registry or the config ({@link #REGISTRY}; ConfigLangTest checks the config names).</li>
 * </ul>
 * The search is by package, so a rest string such as "info.2" in the Rift screen does not keep the Ward Crystal's
 * info.2. It can still keep a key by chance (a common word in the same package); it never removes anything itself.
 */
class LangUnusedTest {
    private static final Path ROOT = Path.of(".");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Pattern STR = Pattern.compile("\"((?:[^\"\\\\\\n]|\\\\.)*)\"");
    private static final Pattern KEYISH = Pattern.compile("[A-Za-z0-9_.%]+");
    private static final Pattern NS_ONLY = Pattern.compile("[A-Za-z_]+\\.draconicascension\\.?|draconicascension\\.?");
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Pattern DIGITS = Pattern.compile("\\d+");
    /** A key prefix joined straight to a value: {@code "x.draconicascension.y." + name}. */
    private static final Pattern JOINED = Pattern.compile("\"([A-Za-z_]+\\.draconic[a-z]+\\.[A-Za-z0-9_.]*[._])\"\\s*\\+\\s*(?!\")");

    /** Families the game names from a registry id or the config spec; this test does not look for them in the code. */
    private static final List<String> REGISTRY = List.of("block.draconicascension.", "item.draconicascension.",
            "entity.draconicascension.", "effect.draconicascension.", "config.jade.plugin_draconicascension.",
            "draconicascension.configuration.", "key.category.draconicascension.", "itemGroup.draconicascension.",
            "crop.draconicascension.", "module_type.draconicevolution.", "item_prop.draconicevolution.",
            "block.mysticalagriculture."); // the Chaos crop's block is Mystical Agriculture's, named from our lang file

    /**
     * Keys (or key prefixes ending in '.') in use in a way the search can't follow. Each says where it is used. Keep this
     * short: a key that is really unused goes from en_us.json instead.
     */
    private static final Map<String, String> ALLOWED = allowed();

    private static Map<String, String> allowed() {
        Map<String, String> a = new LinkedHashMap<>();
        // keys built from a constant prefix in one class and a name from another
        a.put("ui.draconicascension.icon.", "UiIcons.key(): \"ui.draconicascension.icon.\" + name(); StatusState: WORD_PREFIX + \"icon.\" + id");
        a.put("ui.draconicascension.key.", "KeyHints.TEMPLATE_PREFIX + the key's name");
        a.put("ui.draconicascension.control.", "#482: RedstoneControl.CONTROL + \".state.\" / \".why.\" / \".idle.\" + an id; ControlPanel's P + a name");
        a.put("ui.draconicascension.filter.", "FilterList enums: \"ui.draconicascension.filter.<kind|mode|problem|added>.\" + name()");
        a.put("jei.draconicascension.info.", "JeiInfo.KEY + the item family's name");
        a.put("screen.draconicascension.core_monitor.screen_word.", "CoreMonitorLogic: a \".word.\" key with \"screen_word\" swapped in");
        a.put("command.draconicascension.help.", "CommandFeedback: K + \"help.title\" / \"help.click\" (K = \"command.draconicascension.\")");
        a.put("command.draconicascension.on", "CommandFeedback.onOff: K + (on ? \"on\" : \"off\")");
        a.put("command.draconicascension.off", "CommandFeedback.onOff: K + (on ? \"on\" : \"off\")");
        a.put("screen.draconicascension.crystal_catalyst.sum.", "DAJadeCatalyst / NetworkMapText: S + \"sum.\" + the count's name");
        // #667: a page joined to a number ("group." + order, "state." + st) in its own file; the prefix is WardView.P
        a.put("screen.draconicascension.ward_crystal.group.", "WardSpawnsTab.groupName: str(\"group.\" + groupOrder(id))");
        a.put("screen.draconicascension.ward_crystal.state.", "WardPowerTab: str(\"state.\" + st())");
        a.put("screen.draconicascension.crystal_catalyst.node.", "CatalystTip parts (\"node.cat\" ...) read by the Catalyst screen and Jade");
        // Rift Vault (other jobs work on it): not checked here
        a.put("vault.draconicascension.", "Rift Vault: VaultSides.NAMES and other built keys; LangKeysTest.FAMILIES lists them");
        a.put("config.draconicascension.rift_vault.", "Rift Vault client config screen (built from the config path)");
        a.put("command.draconicascension.rift_vault.", "Rift Vault commands");
        a.put("tooltip.draconicascension.vault_card.", "VaultCardItem: k + the card's name (k = \"tooltip.draconicascension.vault_card.\")");
        a.put("screen.draconicascension.rift_vault.", "Rift Vault screens");
        a.put("screen.draconicascension.rift_list.", "Rift Vault list screen: K + key");
        a.put("death.attack.draconicascension.", "#506: death messages the game builds from a damage type's message_id (data/draconicascension/damage_type)");
        return a;
    }

    /**
     * Older keys this search finds no use for, waiting for a check by hand. #292 left a list here; #307 checked each one and
     * removed them all from en_us.json, so it is empty. Keep it empty: a dead key goes from en_us.json instead.
     */
    private static final Map<String, String> LEFT = Map.of();

    /** One package's strings; {@code files} holds each file's strings on its own (#326). */
    private record Pkg(Set<String> strings, Set<String> prefixes, Set<String> rests, Set<String> joined, List<Set<String>> files) {}

    @Test
    void everyLangKeyIsUsedOrAllowed() throws IOException {
        List<String> keys = new ArrayList<>(JsonParser.parseString(Files.readString(LANG)).getAsJsonObject().keySet());
        Map<Path, Pkg> pkgs = packages();
        String resources = resources();
        Set<String> used = new HashSet<>();
        for (String k : keys) if (used(k, pkgs, resources)) used.add(k);
        List<String> unused = new ArrayList<>();
        for (String k : keys) {
            if (used.contains(k) || allowedKey(k) != null || LEFT.containsKey(k) || REGISTRY.stream().anyMatch(k::startsWith)) continue;
            if (k.endsWith("_one") && (used.contains(k.substring(0, k.length() - 4)) || allowedKey(k.substring(0, k.length() - 4)) != null)) continue;
            unused.add(k);
        }
        assertTrue(unused.isEmpty(), unused.size() + " lang keys with no use found (remove them, or add them to ALLOWED with "
                + "where they are used):\n" + String.join("\n", unused));
    }

    /** Every ALLOWED and LEFT entry still matches a key, so the lists don't keep old entries. */
    @Test
    void everyAllowedEntryStillMatchesAKey() throws IOException {
        Set<String> keys = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject().keySet();
        List<String> stale = new ArrayList<>();
        for (String a : ALLOWED.keySet())
            if (keys.stream().noneMatch(k -> a.endsWith(".") ? k.startsWith(a) : k.equals(a))) stale.add(a);
        for (String k : LEFT.keySet()) if (!keys.contains(k)) stale.add(k + " (LEFT: remove it from the list)");
        assertTrue(stale.isEmpty(), "ALLOWED entries with no key left:\n" + String.join("\n", stale));
    }

    /** The search itself: keys known to be used are found, a made-up key is not (so a broken search can't pass). */
    @Test
    void theSearchFindsKnownUsesOnly() throws IOException {
        Map<Path, Pkg> pkgs = packages();
        String resources = resources();
        assertTrue(used("screen.draconicascension.weave.info.h.threads", pkgs, resources), "\"info.h.\" + head in WeaveView");
        assertTrue(used("screen.draconicascension.rift_charger.info.cards_chaotic.text", pkgs, resources), "\"info.cards_\" + tier + \".text\"");
        assertTrue(used("screen.draconicascension.ward_crystal.info.row.reach", pkgs, resources), "WardScreen tr(\"info.row.reach\")");
        assertTrue(used("msg.draconicascension.dislocator_pedestal.opened", pkgs, resources), "PedestalTile.tell prefix + key");
        assertFalse(used("screen.draconicascension.ward_crystal.info.9", pkgs, resources), "a made-up key");
        assertFalse(used("screen.draconicascension.ward_crystal.info.2", pkgs, resources), "Rift's \"info.2\" must not keep the Ward's");
        assertTrue(used("screen.draconicascension.dislocator_pedestal.rename.info", pkgs, resources), "tr(key + \".info\"), key \"rename\"");
        assertFalse(used("screen.draconicascension.dislocator_pedestal.made_up.info", pkgs, resources),
                "#309: a common \".info\" must not keep an .info key whose base key is unused");
        assertTrue(used("screen.draconicascension.rift.mode.0", pkgs, resources), "RiftScreen \"mode.\" + md, same file as \"screen.draconicascension.rift\"");
        assertFalse(used("screen.draconicascension.rift_magnet.mode.0", pkgs, resources),
                "#326: WeaveView's \"mode.\" must not keep the magnet's mode.0");
    }

    private static String allowedKey(String k) {
        for (String a : ALLOWED.keySet()) if (a.endsWith(".") ? k.startsWith(a) : k.equals(a)) return a;
        return null;
    }

    private static boolean used(String k, Map<Path, Pkg> pkgs, String resources) {
        if (resources.contains(k)) return true;
        for (Pkg p : pkgs.values()) {
            if (p.strings.contains(k)) return true;
            for (int j = 0; j < k.length(); j++)
                if ((k.charAt(j) == '.' || k.charAt(j) == '_') && p.joined.contains(k.substring(0, j + 1))) return true;
            for (int i = k.indexOf('.'); i > 0; i = k.indexOf('.', i + 1)) {
                if (!p.prefixes.contains(k.substring(0, i))) continue;
                String rest = k.substring(i + 1);
                if (p.rests.contains(rest)) return true;
                for (int j = 0; j < rest.length(); j++) {
                    char c = rest.charAt(j);
                    // "info.h." + head. A piece joined to a number ("mode." + 0) counts only when one file has both the
                    // piece and the prefix (#326: WeaveView's "mode." + name kept the magnet's dead "mode.0")
                    if ((c == '.' || c == '_') && p.rests.contains(rest.substring(0, j + 1))
                            && (!DIGITS.matcher(rest.substring(j + 1)).matches() || sameFile(p, k.substring(0, i), rest.substring(0, j + 1))))
                        return true;
                    // name + ".info": only when the key without that end is used too (#309), so a common ".info" in the
                    // package does not keep a dead "done.info" whose "done" is gone
                    if ((c == '.' || c == '_') && j > 0 && p.rests.contains(rest.substring(j))
                            && used(k.substring(0, i + 1 + j), pkgs, resources)) return true;
                }
            }
        }
        return false;
    }

    /**
     * True when one file of the package has the piece and the prefix: the whole prefix, or its last part (an id). Used only
     * for a piece joined to a number; for names the same rule flags too many keys in use (#309: shared base classes).
     */
    private static boolean sameFile(Pkg p, String prefix, String piece) {
        String last = prefix.substring(prefix.lastIndexOf('.') + 1);
        for (Set<String> f : p.files)
            if (f.contains(piece) && (f.contains(prefix) || f.contains(prefix + ".") || f.contains(last))) return true;
        return false;
    }

    /** The strings of every Java package under src/main/java and src/gametest. */
    private static Map<Path, Pkg> packages() throws IOException {
        Map<Path, List<String>> texts = new TreeMap<>();
        for (String dir : new String[]{"src/main/java", "src/gametest"}) {
            Path d = ROOT.resolve(dir);
            if (!Files.isDirectory(d)) continue;
            try (Stream<Path> files = Files.walk(d)) {
                for (Path f : files.filter(x -> x.toString().endsWith(".java")).sorted().toList())
                    texts.computeIfAbsent(f.getParent(), x -> new ArrayList<>()).add(Files.readString(f));
            }
        }
        Map<Path, Pkg> out = new HashMap<>();
        texts.forEach((dir, list) -> {
            Set<String> strings = new HashSet<>(), joined = new HashSet<>();
            List<Set<String>> files = new ArrayList<>();
            for (String t : list) {
                Set<String> own = new HashSet<>();
                Matcher m = STR.matcher(t);
                while (m.find()) if (!m.group(1).isEmpty() && KEYISH.matcher(m.group(1)).matches()) own.add(m.group(1));
                strings.addAll(own);
                files.add(own);
                Matcher j = JOINED.matcher(t);
                while (j.find()) joined.add(j.group(1));
            }
            Set<String> prefixes = new HashSet<>(), rests = new HashSet<>();
            for (String s : strings) {
                if (s.contains("%")) continue;
                if (s.contains("draconicascension")) {
                    if (!NS_ONLY.matcher(s).matches()) prefixes.add(s.endsWith(".") ? s.substring(0, s.length() - 1) : s);
                } else if (!s.replace(".", "").replace("_", "").isEmpty()) rests.add(s);
            }
            for (String ns : strings)
                if (NS_ONLY.matcher(ns).matches() && ns.endsWith("."))
                    for (String id : strings) if (ID.matcher(id).matches()) prefixes.add(ns + id);
            out.put(dir, new Pkg(strings, prefixes, rests, joined, files));
        });
        return out;
    }

    /** Every resource text file but the lang files (guide pages, advancements, Jade, sounds, models). */
    private static String resources() throws IOException {
        StringBuilder b = new StringBuilder();
        Path d = ROOT.resolve("src/main/resources");
        try (Stream<Path> files = Files.walk(d)) {
            for (Path f : files.filter(Files::isRegularFile).sorted().toList()) {
                String n = f.toString();
                if (n.contains("/lang/") || n.contains("\\lang\\")) continue;
                if (n.endsWith(".json") || n.endsWith(".md") || n.endsWith(".snbt") || n.endsWith(".mcmeta") || n.endsWith(".toml"))
                    b.append(Files.readString(f)).append('\n');
            }
        }
        return b.toString();
    }
}
