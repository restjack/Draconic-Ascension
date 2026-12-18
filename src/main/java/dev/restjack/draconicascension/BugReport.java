package dev.restjack.draconicascension;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The text of {@code /da report} (#453): versions, feature switches, changed config, other mods and the last DA
 * warnings, as Markdown to paste into a GitHub issue. Plain Java, so unit tests build one; {@link ReportCommand}
 * collects the data. {@link #scrub} takes personal data out of log lines and text values: paths, IPs, UUIDs,
 * coordinates and the names it is given (players, the world).
 */
public final class BugReport {
    private BugReport() {}

    /** Longest log line or config value kept; the rest becomes "...". */
    public static final int MAX_LINE = 200;

    /**
     * What goes in the report. {@code versions}: name to version, in order. {@code changed}: "file: path = value
     * (default x)" lines. {@code warnings}: the last DA WARN/ERROR lines, oldest first, already scrubbed.
     */
    public record Data(Map<String, String> versions, String side, int otherMods, List<String> featuresOn,
                       List<String> featuresOff, List<String> changed, List<String> warnings) {}

    public static String format(Data d) {
        StringBuilder b = new StringBuilder();
        b.append("### Draconic Ascension report\n\n");
        b.append("**Versions**\n");
        for (Map.Entry<String, String> e : d.versions().entrySet()) b.append("- ").append(e.getKey()).append(": ").append(e.getValue()).append('\n');
        b.append("- Side: ").append(d.side()).append('\n');
        b.append("- Other mods: ").append(d.otherMods()).append('\n');
        b.append("\n**Feature switches**\n");
        b.append("- On: ").append(d.featuresOn().isEmpty() ? "none" : String.join(", ", d.featuresOn())).append('\n');
        b.append("- Off: ").append(d.featuresOff().isEmpty() ? "none" : String.join(", ", d.featuresOff())).append('\n');
        b.append("\n**Config changed from the defaults**\n");
        if (d.changed().isEmpty()) b.append("- none\n");
        for (String c : d.changed()) b.append("- `").append(c.replace("`", "'")).append("`\n");
        b.append("\n**Last DA warnings and errors**\n");
        if (d.warnings().isEmpty()) b.append("- none\n");
        else {
            b.append("```\n");
            for (String w : d.warnings()) b.append(w.replace("```", "'''")).append('\n');
            b.append("```\n");
        }
        return b.toString();
    }

    /** The line under a short report's title (#550). */
    public static final String SHORT_NOTE = "_Short version (run by a player). An op's /da report also lists changed config and the last DA warnings._";

    /**
     * #550: the short report any player may make: versions and feature switches only. No config values, log lines,
     * paths, side or server details, since a player may not see those.
     */
    public static String formatShort(Map<String, String> versions, List<String> featuresOn, List<String> featuresOff) {
        StringBuilder b = new StringBuilder();
        b.append("### Draconic Ascension report\n\n");
        b.append(SHORT_NOTE).append("\n\n");
        b.append("**Versions**\n");
        for (Map.Entry<String, String> e : versions.entrySet()) b.append("- ").append(e.getKey()).append(": ").append(e.getValue()).append('\n');
        b.append("\n**Feature switches**\n");
        b.append("- On: ").append(featuresOn.isEmpty() ? "none" : String.join(", ", featuresOn)).append('\n');
        b.append("- Off: ").append(featuresOff.isEmpty() ? "none" : String.join(", ", featuresOff)).append('\n');
        return b.toString();
    }

    private static final List<Map.Entry<Pattern, String>> RULES = List.of(
            // Windows paths (C:\Games\..., D:/games/...) and network shares (\\host\share)
            Map.entry(Pattern.compile("(?i)(?<![\\w])[a-z]:[\\\\/][^\\s'\"\\]\\)]*"), "<path>"),
            Map.entry(Pattern.compile("\\\\\\\\[^\\s'\"\\]\\)]+"), "<path>"),
            // home paths (~/x) and Unix paths with at least two parts (/home/x/..., ./mods/x.jar); not ids like a:b/c
            Map.entry(Pattern.compile("~[\\\\/][^\\s'\"\\]\\)]*"), "<path>"),
            Map.entry(Pattern.compile("(?<![\\w:.\\-/])\\.{0,2}/[^\\s/'\"\\]\\)]+/[^\\s'\"\\]\\)]*"), "<path>"),
            Map.entry(Pattern.compile("(?i)\\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\b"), "<uuid>"),
            Map.entry(Pattern.compile("\\b\\d{1,3}(?:\\.\\d{1,3}){3}(?::\\d+)?\\b"), "<ip>"),
            Map.entry(Pattern.compile("(?i)(?<![\\w:])(?:[0-9a-f]{1,4}:){4,7}[0-9a-f]{1,4}\\b"), "<ip>"),
            // coordinates: "x=1, y=64, z=-3" parts and "1, 64, -3" triples
            Map.entry(Pattern.compile("(?i)\\b([xyz])\\s*[=:]\\s*-?\\d+(?:\\.\\d+)?"), "$1=?"),
            Map.entry(Pattern.compile("-?\\d+(?:\\.\\d+)?\\s*,\\s*-?\\d+(?:\\.\\d+)?\\s*,\\s*-?\\d+(?:\\.\\d+)?"), "<pos>"));

    /**
     * One line with personal data taken out. {@code names}: words to hide as {@code <name>} (online players, the
     * world, the server's text name); names shorter than 3 letters are left, so short words aren't eaten. Kept to
     * {@link #MAX_LINE} characters, on one line.
     */
    public static String scrub(String line, Collection<String> names) {
        if (line == null) return "";
        String s = line.replace('\r', ' ').replace('\n', ' ').replace('\t', ' ');
        List<String> sorted = new ArrayList<>();
        for (String n : names) if (n != null && n.strip().length() >= 3) sorted.add(n.strip());
        sorted.sort((a, b) -> b.length() - a.length()); // longest first, so "Steve2" goes before "Steve"
        for (String n : sorted) s = Pattern.compile("(?i)(?<![\\w])" + Pattern.quote(n) + "(?![\\w])").matcher(s).replaceAll("<name>");
        for (Map.Entry<Pattern, String> r : RULES) s = r.getKey().matcher(s).replaceAll(r.getValue());
        s = s.strip();
        return s.length() > MAX_LINE ? s.substring(0, MAX_LINE - 3) + "..." : s;
    }
}
