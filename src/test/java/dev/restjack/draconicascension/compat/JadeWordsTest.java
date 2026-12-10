package dev.restjack.draconicascension.compat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #105: Jade says what the screens say (STYLE-GUIDE.md section 3). Jade lines use the word list, the shared number
 * format and the shared lines (stored, flow, owner, redstone), and reuse a screen's lang key instead of a Jade-only copy.
 */
class JadeWordsTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");

    /** Stop-using words from the word list, with what replaces them. */
    private static final Map<Pattern, String> STOP = new LinkedHashMap<>();

    static {
        STOP.put(Pattern.compile("(?i)\\b(got|recv)\\b"), "Received / In / Out (#92)");
        STOP.put(Pattern.compile("(?i)\\b(ping|pinging|highlight|highlighted)\\b"), "Locate (#91)");
        STOP.put(Pattern.compile("(?i)\\b(ignore|ignored)\\b"), "Always on (#98)");
        STOP.put(Pattern.compile("(?i)\\bno signal\\b|\\bwith a signal\\b|\\bwithout a signal\\b|\\b(when|while) (not )?powered\\b"),
                "With signal / Without signal (#98)");
        STOP.put(Pattern.compile("\\bRS:"), "Redstone: (#98)");
        STOP.put(Pattern.compile("(?i)\\bprivate\\b"), "Personal");
        STOP.put(Pattern.compile("\\bOP/s\\b|\\bRF\\b|\\bFE\\b"), "OP and OP/t (#99)");
        STOP.put(Pattern.compile("(?i)\\bcapacitor\\b"), "Battery / Upgrade");
    }

    /**
     * Old shown names, each with the lang key of the block that still carries it. Jade may say the old name only while
     * that block does (renames land in their own issue: #113, #119, #124); once the block is renamed, so is Jade.
     */
    private static final Map<String, String> OLD_NAMES = Map.of(
            "Crystal Catalyst", "block.draconicascension.crystal_catalyst",
            "Chaos Feeder", "block.draconicascension.chaos_feeder",
            "Rift Terminal", "block.draconicascension.rift_terminal",
            "Rift Tablet", "item.draconicascension.drake_rift_tablet",
            "Advanced Dislocator Pedestal", "block.draconicascension.drake_dislocator_pedestal",
            "Dislocator Tablet", "item.draconicascension.drake_dislocator_tablet",
            "Draconic Tablet", "screen.draconicascension.dislocator_tablet.title");

    private static JsonObject lang;
    /** Every DA source file with Jade lines, by path, comments taken out. */
    private static final Map<Path, String> JADE = new LinkedHashMap<>();

    @BeforeAll
    static void load() throws IOException {
        lang = JsonParser.parseString(Files.readString(LANG, StandardCharsets.UTF_8)).getAsJsonObject();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                String text = Files.readString(p);
                if (text.contains("snownee.jade.api") || p.getFileName().toString().equals("JadeLines.java")) JADE.put(p, code(text));
            }
        }
        assertTrue(JADE.size() >= 14, "found only " + JADE.size() + " Jade files");
    }

    /** {@code text} without comments, so a comment may quote old words. */
    private static String code(String text) {
        return text.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("(?m)//.*$", "");
    }

    /** The lang lines Jade shows: its own keys, its config names and the shared lines it uses. */
    private static boolean jadeKey(String key) {
        return key.startsWith("jade.") || key.startsWith("config.jade.") || key.equals(JadeLines.STORED) || key.equals(JadeLines.FLOW)
                || key.equals(JadeLines.OWNER) || key.equals(JadeLines.XP);
    }

    @Test
    void jadeLinesUseTheWordList() {
        List<String> bad = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : lang.entrySet()) {
            if (!jadeKey(e.getKey())) continue;
            String v = e.getValue().getAsString();
            STOP.forEach((p, use) -> {
                if (p.matcher(v).find()) bad.add(e.getKey() + " = " + v + "  (use " + use + ")");
            });
            OLD_NAMES.forEach((name, blockKey) -> {
                if (v.contains(name) && !lang.get(blockKey).getAsString().contains(name))
                    bad.add(e.getKey() + " = " + v + "  (the block is no longer called " + name + ")");
            });
        }
        assertTrue(bad.isEmpty(), "Jade lines with stop-using words (STYLE-GUIDE.md section 3):\n" + String.join("\n", bad));
    }

    /** A Jade-only copy of a shared line or of the same block's screen line: use that key instead. */
    @Test
    void noJadeCopiesOfScreenOrSharedLines() {
        List<String> bad = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : lang.entrySet()) {
            String k = e.getKey();
            if (!k.startsWith("jade.draconicascension.")) continue;
            String v = e.getValue().getAsString();
            String block = k.split("\\.")[2];
            if (v.startsWith("Redstone:")) bad.add(k + " = " + v + "  (use RedstoneButton.jadeLine or RedstoneControl.LINE)");
            for (Map.Entry<String, JsonElement> o : lang.entrySet()) {
                String ok = o.getKey();
                boolean shared = ok.startsWith("ui.draconicascension.");
                boolean screen = ok.startsWith("screen.draconicascension." + block + ".");
                if ((shared || screen) && o.getValue().getAsString().equals(v)) bad.add(k + " = " + v + "  (same as " + ok + ")");
            }
        }
        assertTrue(bad.isEmpty(), "Jade-only copies; reuse the other key:\n" + String.join("\n", bad));
    }

    /** Numbers through NumberFormat's short form and the shared lines; no hand-written English or units in code. */
    @Test
    void jadeCodeUsesTheSharedFormat() {
        Map<Pattern, String> rules = new LinkedHashMap<>();
        rules.put(Pattern.compile("Component\\.literal\\(\"[^\"]*[A-Za-z]"), "hand-written English: use a lang key");
        rules.put(Pattern.compile("NumberFormat\\.full\\("), "Jade shows short numbers (NumberFormat.shortNum)");
        rules.put(Pattern.compile("String\\.format\\(|Math\\.round\\(100"), "use NumberFormat (percent, shortNum)");
        rules.put(Pattern.compile("(?<!NumberFormat)\\.duration\\(|formatLeft\\("), "use NumberFormat.duration");
        rules.put(Pattern.compile("\"[^\"\\n]*\\b(OP|OP/t)\\b[^\"\\n]*\""), "units come from the lang line or NumberFormat");
        List<String> bad = new ArrayList<>();
        JADE.forEach((p, text) -> rules.forEach((rule, why) -> {
            Matcher m = rule.matcher(text);
            while (m.find()) bad.add(SRC.relativize(p) + ": " + m.group() + "  (" + why + ")");
        }));
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    /** Every block with redstone control shows "Redstone: <mode>" in Jade (#98). */
    @Test
    void redstoneControlShowsInJade() throws IOException {
        Pattern data = Pattern.compile("registerBlockDataProvider\\(\\w+\\.INSTANCE, (\\w+)\\.class\\)");
        List<String> bad = new ArrayList<>();
        for (Map.Entry<Path, String> e : JADE.entrySet()) {
            Matcher m = data.matcher(e.getValue());
            while (m.find()) {
                Optional<Path> tile = find(m.group(1));
                if (tile.isPresent() && Files.readString(tile.get()).contains("RedstoneControl.") && !e.getValue().contains("RedstoneButton.jadeLine("))
                    bad.add(SRC.relativize(e.getKey()) + ": " + m.group(1) + " has redstone control but no Jade line");
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    /** Every Jade lang key is still shown somewhere (the ones replaced by screen keys are gone). */
    @Test
    void noUnusedJadeKeys() {
        Pattern literal = Pattern.compile("\"(jade\\.draconicascension\\.[a-z0-9_.]*)\"( \\+ (\")?)?");
        List<String> unused = new ArrayList<>();
        for (String key : lang.keySet()) {
            if (!key.startsWith("jade.draconicascension.")) continue;
            boolean used = false;
            for (String text : JADE.values()) {
                Matcher m = literal.matcher(text);
                while (m.find() && !used) {
                    String lit = m.group(1);
                    if (lit.equals(key)) used = true;
                    else if (lit.endsWith(".") && key.startsWith(lit)) {
                        // "prefix." + something that is not a string: any suffix may be built
                        if (m.group(2) != null && m.group(3) == null) used = true;
                        else used = suffixInCode(text, key.substring(lit.length()));
                    }
                }
                if (used) break;
            }
            if (!used) unused.add(key);
        }
        assertTrue(unused.isEmpty(), "Jade lang keys no code shows:\n" + String.join("\n", unused));
    }

    /** #154: every XP tank says the same Jade line (JadeLines.xp), not its own copy. */
    @Test
    void xpTanksShareOneJadeLine() {
        assertTrue(lang.has(JadeLines.XP), "missing " + JadeLines.XP);
        String line = lang.get(JadeLines.XP).getAsString();
        assertTrue(line.startsWith("XP: ") && line.split("%s", -1).length == 4, JadeLines.XP + " = " + line);
        List<String> bad = new ArrayList<>();
        for (String file : new String[]{"DAJadeGrinder.java", "DAJadeGadgets.java"}) {
            String text = JADE.entrySet().stream().filter(e -> e.getKey().endsWith(file)).findFirst().orElseThrow().getValue();
            if (!text.contains("JadeLines.xp(")) bad.add(file + " does not use JadeLines.xp");
        }
        Pattern ownXp = Pattern.compile("\\bXP:? %s");
        for (Map.Entry<String, JsonElement> e : lang.entrySet())
            if (e.getKey().startsWith("jade.draconicascension.") && ownXp.matcher(e.getValue().getAsString()).find())
                bad.add(e.getKey() + " = " + e.getValue().getAsString() + "  (use JadeLines.xp)");
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void riftJadeSaysTheScreensFlowLines() {
        String rift = JADE.entrySet().stream().filter(e -> e.getKey().endsWith("RiftJade.java")).findFirst().orElseThrow().getValue();
        assertTrue(rift.contains("\"screen.draconicascension.rift.\""), "RiftJade reads the Rift screen's keys");
        for (String s : new String[]{"\"flow.channel\"", "\"flow.faces\"", "\"mode.\"", "\"surge.on\"", "\"void.total\""})
            assertTrue(rift.contains(s), "RiftJade uses the screen's " + s);
        assertFalse(lang.has("jade.draconicascension.rift.flow"), "the Jade-only flow line came back");
    }

    /** #138: the shared lines carry their own colour, so no block restyles them (the same info looks the same). */
    @Test
    void sharedLinesKeepTheirColour() {
        Pattern call = Pattern.compile("JadeLines\\.(stored|flow|owner|ownerDetail|xp|state|redstoneOutput)\\(");
        List<String> bad = new ArrayList<>();
        JADE.forEach((p, text) -> {
            if (p.getFileName().toString().equals("JadeLines.java")) return;
            Matcher m = call.matcher(text);
            while (m.find()) {
                int end = closing(text, m.end());
                if (text.startsWith(".withStyle(", end) || text.startsWith(".withColor(", end))
                    bad.add(SRC.relativize(p) + ": " + m.group() + "...) restyled");
            }
        });
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    /** #138: the owner shows with Jade's details, last (JadeLines.ownerDetail); only the Trophy Pedestal shows it always. */
    @Test
    void ownerOnlyWithDetails() {
        List<String> bad = new ArrayList<>();
        JADE.forEach((p, text) -> {
            String name = p.getFileName().toString();
            if (!name.equals("JadeLines.java") && !name.equals("DAJadeTrophy.java") && text.contains("JadeLines.owner("))
                bad.add(SRC.relativize(p) + " uses JadeLines.owner: use JadeLines.ownerDetail");
        });
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    /** #138: a block's state line comes before its stored line (docs/ui/JADE.md, "Line order"). */
    @Test
    void stateLineComesFirst() {
        Pattern state = Pattern.compile("StatusBox\\.(paint|text)\\(|JadeLines\\.state\\(");
        List<String> bad = new ArrayList<>();
        JADE.forEach((p, text) -> {
            String[] tips = text.split("appendTooltip\\(");
            for (int i = 1; i < tips.length; i++) {
                Matcher m = state.matcher(tips[i]);
                int stored = tips[i].indexOf("JadeLines.stored(");
                if (stored >= 0 && m.find() && m.start() > stored) bad.add(SRC.relativize(p) + ": stored before the state line");
            }
        });
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    /**
     * #162: the redstone line comes after the key values, modes and channel; only the details (and the owner) follow it
     * (docs/ui/JADE.md, "Line order"). Checks every tooltip that shows a redstone control line.
     */
    @Test
    void redstoneLineAfterKeyValues() {
        List<String> bad = new ArrayList<>();
        JADE.forEach((p, text) -> {
            if (p.getFileName().toString().equals("JadeLines.java")) return;
            String[] tips = text.split("appendTooltip\\(");
            for (int i = 1; i < tips.length; i++) {
                String tip = tips[i];
                int rs = tip.indexOf("RedstoneButton.jadeLine(");
                if (rs < 0) continue;
                String after = tip.substring(rs);
                int details = after.indexOf("showDetails()");
                if (details >= 0) after = after.substring(0, details);
                Matcher m = Pattern.compile("tooltip\\.add\\((\\w*)").matcher(after);
                while (m.find())
                    if (!m.group(1).equals("rs") && !m.group(1).equals("owner"))
                        bad.add(SRC.relativize(p) + ": a line after the redstone line: tooltip.add(" + m.group(1) + "...");
            }
        });
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    /**
     * #162: one channel colour rule. Every block's channel line goes through JadeLines.channel (the channel's own
     * colour) and "No channel" through JadeLines.noChannel, so no block picks its own colour for a channel.
     */
    @Test
    void channelLinesUseTheChannelColour() {
        List<String> bad = new ArrayList<>();
        for (String file : new String[]{"RiftJade.java", "ChargeJade.java", "DAJadeGadgets.java"}) {
            String text = JADE.entrySet().stream().filter(e -> e.getKey().endsWith(file)).findFirst().orElseThrow().getValue();
            if (!text.contains("JadeLines.channel(")) bad.add(file + " does not use JadeLines.channel");
        }
        // a channel or "no channel" line (not a details line, which stays dark grey) with a colour of its own
        Pattern own = Pattern.compile("\"((jade|screen)\\.[\\w.]*\\.)?(no_)?channel\"[^;]*\\.(withColor\\(|withStyle\\((?!ChatFormatting\\.DARK_GRAY))");
        JADE.forEach((p, text) -> {
            String name = p.getFileName().toString();
            if (name.equals("JadeLines.java")) return;
            for (String line : text.split("\n")) {
                if (line.contains("JadeLines.")) continue;
                if (own.matcher(line).find()) bad.add(SRC.relativize(p) + ": " + line.strip());
            }
        });
        assertTrue(bad.isEmpty(), "channel lines with their own colour (use JadeLines.channel / noChannel):\n" + String.join("\n", bad));
    }

    /**
     * #80: the Weave Relay and Weave I/O follow the line order too (docs/ui/JADE.md): the screen's state line first, then
     * links and the sides and threads (#189), then the network name; with details the colour strengths in dark grey and the owner
     * last. Its dye colours are not Rift channels, so its details lines stay dark grey.
     */
    @Test
    void weaveFollowsTheLineOrder() {
        String text = JADE.entrySet().stream().filter(e -> e.getKey().endsWith("DAJadeWeave.java")).findFirst().orElseThrow().getValue();
        String tip = java.util.Arrays.stream(text.split("appendTooltip\\(")).skip(1).filter(s -> s.contains("JadeLines.state(")).findFirst().orElse(""); // #189: the crystal's, not ThreadTip's
        int state = tip.indexOf("JadeLines.state("), links = tip.indexOf("k + \"links\""), card = tip.indexOf("k + \"thread\""),
                name = tip.indexOf("k + \"name\""), details = tip.indexOf("showDetails()"), channel = tip.indexOf("k + \"channel\""),
                owner = tip.indexOf("JadeLines.ownerDetail(");
        assertTrue(state >= 0, "DAJadeWeave: no state line (JadeLines.state)");
        assertTrue(state < links && links < card && card < name, "DAJadeWeave: state, links, sides and threads, then the network name");
        assertTrue(name < details && details < channel && channel < owner, "DAJadeWeave: details (colour strengths) after the network name, owner last");
        assertTrue(tip.indexOf("tooltip.add(", owner) < 0 || tip.indexOf("tooltip.add(", owner) == tip.indexOf("tooltip.add(owner)", owner),
                "DAJadeWeave: nothing after the owner");
        String channelLine = tip.substring(channel, tip.indexOf(';', channel));
        assertTrue(channelLine.contains("JadeLines.DETAIL_COLOUR"), "DAJadeWeave: detail lines in JadeLines.DETAIL_COLOUR: " + channelLine);
        assertTrue(text.contains("JadeLines.pack(t.statusLine())"), "DAJadeWeave: the state line is the screen's (WeaveTile.statusLine)");
        assertFalse(tip.contains("LIGHT_PURPLE") || tip.contains("DARK_AQUA"), "DAJadeWeave: colours outside JadeLines' set");
    }

    /**
     * #284: a tip that takes out Jade's own energy bar ("0 FE / 100k FE") must run after it (Jade adds it at priority
     * 1000; a tip runs at 0 unless it says otherwise), or the remove finds nothing and the energy shows twice.
     */
    @Test
    void energyBarRemovedAfterJadeAddsIt() {
        // #299: the Field / Ward Crystal and Vault Terminal tips are checked too now; a file with two tips (the
        // crystals) needs a late priority on each
        Pattern priority = Pattern.compile("getDefaultPriority\\(\\)\\s*\\{\\s*return\\s*([\\d_]+)\\s*;");
        List<String> bad = new ArrayList<>();
        int checked = 0;
        for (Map.Entry<Path, String> e : JADE.entrySet()) {
            String name = e.getKey().getFileName().toString(), text = e.getValue();
            if (!text.contains("UNIVERSAL_ENERGY_STORAGE")) continue;
            checked++;
            int tips = text.split("implements IBlockComponentProvider", -1).length - 1, late = 0;
            Matcher m = priority.matcher(text);
            while (m.find()) if (Integer.parseInt(m.group(1).replace("_", "")) > 1000) late++;
            if (late < Math.max(1, tips))
                bad.add(name + " removes Jade's energy bar but runs before Jade adds it (give each tip a priority over 1000)");
        }
        assertTrue(checked >= 4, "found only " + checked + " tips that remove the energy bar");
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    /** Index just past the ')' that closes a call whose '(' ends at {@code from}. */
    private static int closing(String text, int from) {
        int depth = 1;
        for (int i = from; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"') {
                for (i++; i < text.length() && text.charAt(i) != '"'; i++) if (text.charAt(i) == '\\') i++;
            } else if (c == '(') depth++;
            else if (c == ')' && --depth == 0) return i + 1;
        }
        return text.length();
    }

    /** The rest of a key after a prefix, as a string in the code: whole ("surge.on") or up to a dot ("access."). */
    private static boolean suffixInCode(String text, String rest) {
        if (text.contains("\"" + rest + "\"")) return true;
        for (int i = rest.indexOf('.'); i >= 0; i = rest.indexOf('.', i + 1))
            if (text.contains("\"" + rest.substring(0, i + 1) + "\"")) return true;
        return false;
    }

    private static Optional<Path> find(String cls) throws IOException {
        try (Stream<Path> files = Files.walk(SRC)) {
            return files.filter(f -> f.getFileName().toString().equals(cls + ".java")).findFirst();
        }
    }
}
