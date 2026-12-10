package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #115 (button icons) and #94 (tab icons): one icon per action and per tab type, from the shared sheet in
 * {@link UiIcons}. Fails when a screen names an action or tab icon itself: a {@code ui/} sprite, or one of the old
 * per-block sprites an icon {@link UiIcons#replaces() replaces} (by its full path, or by the short name a screen's own
 * icon helper turns into that path). Also fails when the house on / off colours are drawn outside {@link UiIcons}.
 */
class UiIconsTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path GUI = Path.of("src/main/resources/assets/draconicascension/textures/gui");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final Path SELF = SRC.resolve("ui/UiIcons.java");

    /** The folder a package's own icon helper puts in front of a short name ("copy" -> "ward_crystal/copy"). */
    private static final Map<String, List<String>> SHORT_PREFIX = Map.of(
            "gadget/client", List.of("gadget/"),
            "riftcharge/client", List.of("rift_charge/"),
            "catalyst/client", List.of("catalyst/"),
            "ward/client", List.of("ward_crystal/"),
            "fieldcrystal/client", List.of("field_crystal/"),
            "rift/client", List.of("rift/"),
            "vault/client", List.of("rift_vault/", "rift_vault/icon_"));
    /** Calls that take an icon name (directly or as a supplier). Literals inside other calls (tr, key, send) are words. */
    private static final Set<String> ICON_CALLS = Set.of("toggle", "action", "cycle", "iconButton", "cycleButton", "button",
            "icon", "optToggle", "tex", "texRect", "toggleRow");
    /**
     * A block's own button that keeps old art for a different action (the art is not the shared action's meaning):
     * the Portal Pedestal's "One portal" switch, the Crystal Weave card's "Toggle" option.
     */
    private static final Set<String> OWN_USE = Set.of("gadget/client/PedestalSettingsPage.java \"push\"", "ui/FlatButton.java \"ui/hd/\""); // #195: the HD sprite folder (tools/make_hd_icons.py)
    private static final Pattern LITERAL = Pattern.compile("\"([a-z0-9_/]+)\"");
    private static final Pattern ICON_ARRAY = Pattern.compile("(?i)\\w*icons?\\w*\\s*=\\s*\\{([^}]*)}");
    private static final Pattern HOUSE_COLOURS = Pattern.compile("(?i)0xB040C040|0x90202020|0x7040C040");

    @Test
    void everySpriteIsInTheSheet() {
        Set<String> sprites = new HashSet<>(), old = new HashSet<>();
        for (UiIcons i : UiIcons.values()) {
            assertTrue(sprites.add(i.sprite()), "two icons share " + i.sprite());
            if (i.sprite().startsWith(UiIcons.BC)) continue;
            assertTrue(i.sprite().startsWith("ui/"), i + ": the shared sheet is textures/gui/ui/");
            assertTrue(Files.isRegularFile(GUI.resolve(i.sprite() + ".png")), i + ": no " + i.sprite() + ".png");
            assertEquals(i.name().toLowerCase(), i.sprite().substring(3), i + ": the sprite is named after the icon");
            for (String o : i.replaces()) {
                assertTrue(old.add(o), o + " is replaced by two icons");
                assertTrue(Files.isRegularFile(GUI.resolve(o + ".png")), o + ": keep the old file (owner rule 4)");
            }
        }
        for (UiIcons i : UiIcons.values()) assertFalse(old.contains(i.sprite()), i.sprite() + " is both shared and replaced");
    }

    @Test
    void everyIconHasItsSharedName() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        Set<String> tabNames = new HashSet<>();
        for (UiIcons i : UiIcons.values()) {
            assertTrue(lang.has(i.nameKey()), "missing lang " + i.nameKey());
            if (i.kind() == UiIcons.Kind.TAB) assertTrue(tabNames.add(lang.get(i.nameKey()).getAsString()), "two tab types named alike: " + i);
        }
    }

    /** Each screen's tab of a shared type (#94), by its lang key: the tooltip names it the same on every screen. */
    private static final Map<String, UiIcons> TABS = Map.ofEntries(
            Map.entry("screen.draconicascension.crystal_catalyst.tab.graph", UiIcons.TAB_NETWORK),
            Map.entry("screen.draconicascension.crystal_catalyst.tab.machines", UiIcons.TAB_MACHINES),
            Map.entry("screen.draconicascension.crystal_catalyst.tab.alerts", UiIcons.TAB_ALERTS),
            Map.entry("screen.draconicascension.core_monitor.tab.alerts", UiIcons.TAB_ALERTS),
            Map.entry("screen.draconicascension.core_monitor.tab.stats", UiIcons.TAB_STATS),
            Map.entry("screen.draconicascension.ward_crystal.tab.map", UiIcons.TAB_MAP),
            Map.entry("screen.draconicascension.ward_crystal.tab.rules", UiIcons.TAB_RULES),
            Map.entry("screen.draconicascension.ward_crystal.tab.stats", UiIcons.TAB_STATS),
            Map.entry("screen.draconicascension.ward_crystal.tab.power", UiIcons.TAB_POWER),
            Map.entry("screen.draconicascension.rift.tab.sides", UiIcons.TAB_FLOW),
            Map.entry("screen.draconicascension.rift.tab.network", UiIcons.TAB_NETWORK),
            Map.entry("screen.draconicascension.rift.tab.channel", UiIcons.TAB_CHANNEL),
            Map.entry("screen.draconicascension.dislocator_pedestal.tab.portals", UiIcons.TAB_PORTALS),
            Map.entry("screen.draconicascension.dislocator_pedestal.tab.points", UiIcons.TAB_POINTS),
            Map.entry("screen.draconicascension.dislocator_pedestal.tab.power", UiIcons.TAB_POWER),
            Map.entry("screen.draconicascension.dislocator_pedestal.tab.settings", UiIcons.SETTINGS),
            Map.entry("screen.draconicascension.dislocator_tablet.tab.points", UiIcons.TAB_POINTS),
            Map.entry("screen.draconicascension.dislocator_tablet.tab.portal", UiIcons.TAB_PORTALS),
            Map.entry("screen.draconicascension.dislocator_tablet.tab.settings", UiIcons.SETTINGS),
            Map.entry("screen.draconicascension.solar_crystal.page.power", UiIcons.TAB_POWER),
            Map.entry("screen.draconicascension.rift_vault.tab.settings", UiIcons.SETTINGS));

    @Test
    void tabsUseTheSharedNames() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (Map.Entry<String, UiIcons> e : TABS.entrySet()) {
            assertTrue(lang.has(e.getKey()), e.getKey());
            assertEquals(lang.get(e.getValue().nameKey()).getAsString(), lang.get(e.getKey()).getAsString(), e.getKey());
        }
    }

    @Test
    void scopeFollowsPersonalTeamPublic() {
        assertEquals(UiIcons.SCOPE_PERSONAL, UiIcons.scope(0));
        assertEquals(UiIcons.SCOPE_TEAM, UiIcons.scope(1));
        assertEquals(UiIcons.SCOPE_PUBLIC, UiIcons.scope(2));
        assertEquals(UiIcons.SCOPE_PUBLIC, UiIcons.scope(-1));
    }

    /** #174: one Celestial Manipulator icon per action, in CelestialLogic.KEYS order. */
    @Test
    void celestialIconsFollowTheActions() {
        String[] keys = dev.restjack.draconicascension.celestial.CelestialLogic.KEYS;
        assertEquals(keys.length, UiIcons.celestialCount());
        Set<UiIcons> seen = new HashSet<>();
        for (int a = 0; a < keys.length; a++) {
            UiIcons i = UiIcons.celestial(a);
            assertTrue(seen.add(i), "used twice: " + i);
            String want = keys[a].equals("skip24") ? "ui/skip_days" : keys[a];
            assertTrue(i.sprite().endsWith(want), keys[a] + " -> " + i);
        }
        assertEquals(UiIcons.WEATHER_CLEAR, UiIcons.celestial(0));
        assertEquals(UiIcons.SKIP_DAYS, UiIcons.celestial(keys.length - 1));
    }

    @Test
    void screensUseTheSharedIcons() throws IOException {
        Map<String, UiIcons> old = new HashMap<>();
        for (UiIcons i : UiIcons.values()) for (String o : i.replaces()) old.put(o, i);
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java") && !f.equals(SELF)).toList()) {
                String rel = SRC.relativize(p).toString().replace('\\', '/');
                String text = stripComments(Files.readString(p));
                List<String> prefixes = SHORT_PREFIX.entrySet().stream().filter(e -> rel.startsWith(e.getKey() + "/")).map(Map.Entry::getValue)
                        .findFirst().orElse(List.of());
                Matcher m = LITERAL.matcher(text);
                while (m.find()) {
                    String s = m.group(1);
                    String where = rel + ":" + line(text, m.start()) + " \"" + s + "\"";
                    if (OWN_USE.contains(rel + " \"" + s + "\"")) continue;
                    if (s.startsWith("ui/")) bad.add(where + ": name it through UiIcons");
                    else if (old.containsKey(s)) bad.add(where + ": use UiIcons." + old.get(s));
                    else if (s.endsWith("_") && text.substring(m.end()).stripLeading().startsWith("+") && startsOld(old, s, prefixes, iconPosition(text, m.start())))
                        bad.add(where + " + ...: a built name of a replaced sprite; use UiIcons");
                    else for (String prefix : prefixes)
                        if (old.containsKey(prefix + s) && iconPosition(text, m.start())) bad.add(where + ": use UiIcons." + old.get(prefix + s));
                }
                for (String prefix : prefixes) {
                    Matcher a = ICON_ARRAY.matcher(text);
                    while (a.find()) {
                        Matcher l = LITERAL.matcher(a.group(1));
                        while (l.find()) if (old.containsKey(prefix + l.group(1)))
                            bad.add(rel + ":" + line(text, a.start()) + " \"" + l.group(1) + "\" (icon list): use UiIcons." + old.get(prefix + l.group(1)));
                    }
                }
                Matcher c = HOUSE_COLOURS.matcher(text);
                if (c.find()) bad.add(rel + ":" + line(text, c.start()) + " " + c.group() + ": draw on / off with UiIcons.Client");
            }
        }
        assertEquals(List.of(), bad);
    }

    /** A built name ("share_" + n) that can give a replaced sprite: a full path, or a short one in an icon position. */
    private static boolean startsOld(Map<String, UiIcons> old, String s, List<String> prefixes, boolean iconPosition) {
        for (String o : old.keySet()) {
            if (s.contains("/") && o.startsWith(s)) return true;
            if (iconPosition) for (String prefix : prefixes) if (o.startsWith(prefix + s)) return true;
        }
        return false;
    }

    /** True when the literal at {@code at} is an icon name: returned by a lambda, or an argument of an icon call. */
    private static boolean iconPosition(String text, int at) {
        int i = at - 1;
        while (i >= 0 && Character.isWhitespace(text.charAt(i))) i--;
        if (i >= 1 && text.charAt(i) == '>' && text.charAt(i - 1) == '-') return true;
        int open = innermostCall(text, at);
        if (open < 0) return false;
        int j = open;
        while (j > 0 && Character.isJavaIdentifierPart(text.charAt(j - 1))) j--;
        // an icon call takes more than one argument (a one-argument toggle("area") sends a setting)
        return ICON_CALLS.contains(text.substring(j, open)) && severalArguments(text, open);
    }

    private static boolean severalArguments(String text, int open) {
        int depth = 0;
        boolean str = false;
        for (int i = open + 1; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (str) {
                if (ch == '\\') i++;
                else if (ch == '"') str = false;
            } else if (ch == '"') str = true;
            else if (ch == '(' || ch == '{' || ch == '[') depth++;
            else if (ch == ')' || ch == '}' || ch == ']') {
                if (depth-- == 0) return false;
            } else if (ch == ',' && depth == 0) return true;
        }
        return false;
    }

    /** The position of the "(" of the innermost call whose brackets hold {@code at} (string literals skipped), or -1. */
    private static int innermostCall(String text, int at) {
        Deque<Integer> calls = new ArrayDeque<>();
        boolean str = false;
        int stmt = Math.max(text.lastIndexOf(';', at), text.lastIndexOf('{', at));
        for (int i = Math.max(0, stmt); i < at; i++) {
            char ch = text.charAt(i);
            if (str) {
                if (ch == '\\') i++;
                else if (ch == '"') str = false;
                continue;
            }
            if (ch == '"') str = true;
            else if (ch == '(') calls.push(i);
            else if (ch == ')' && !calls.isEmpty()) calls.pop();
        }
        return calls.isEmpty() ? -1 : calls.peek();
    }

    private static String stripComments(String text) {
        StringBuilder out = new StringBuilder(text.length());
        boolean str = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (str) {
                out.append(ch);
                if (ch == '\\' && i + 1 < text.length()) out.append(text.charAt(++i));
                else if (ch == '"') str = false;
            } else if (ch == '"') {
                str = true;
                out.append(ch);
            } else if (ch == '/' && i + 1 < text.length() && text.charAt(i + 1) == '/') {
                while (i < text.length() && text.charAt(i) != '\n') i++;
                out.append('\n');
            } else if (ch == '/' && i + 1 < text.length() && text.charAt(i + 1) == '*') {
                int end = text.indexOf("*/", i + 2);
                end = end < 0 ? text.length() : end + 2;
                for (int k = i; k < end; k++) if (text.charAt(k) == '\n') out.append('\n');
                i = end - 1;
            } else if (ch == '\'' && i + 2 < text.length()) {
                // a char literal ('"' would start a string)
                int end = text.indexOf('\'', i + (text.charAt(i + 1) == '\\' ? 3 : 2));
                if (end < 0) end = i;
                out.append(text, i, end + 1);
                i = end;
            } else out.append(ch);
        }
        return out.toString();
    }

    private static int line(String text, int at) {
        int n = 1;
        for (int i = 0; i < at; i++) if (text.charAt(i) == '\n') n++;
        return n;
    }
}
