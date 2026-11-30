package dev.restjack.draconicascension.export;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * The request-file rule shared by the dev exports ({@code shape-export.request}, {@code screen-export.request}): an
 * empty file exports everything; otherwise each non-blank line is a name prefix, and only names starting with one of
 * them are exported. No Minecraft classes, so it is unit tested.
 */
public final class ExportFilter {
    private ExportFilter() {}

    /** The prefixes in a request file's lines: trimmed, blank lines dropped. Empty = everything. */
    public static List<String> prefixes(List<String> lines) {
        List<String> out = new ArrayList<>();
        for (String line : lines) {
            String s = line.trim();
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    /** True when the name is wanted: no prefixes, or it starts with one of them. */
    public static boolean wanted(List<String> prefixes, String name) {
        if (prefixes.isEmpty()) return true;
        for (String p : prefixes) if (name.startsWith(p)) return true;
        return false;
    }

    /** The wanted items, in their order. */
    public static <T> List<T> pick(List<T> all, Function<T, String> name, List<String> prefixes) {
        List<T> out = new ArrayList<>();
        for (T t : all) if (wanted(prefixes, name.apply(t))) out.add(t);
        return out;
    }
}
