package dev.restjack.draconicascension;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The plain logic of {@code /da config} (#75): find an option or section by its dotted path, read a typed value into the
 * option's type, say what the option allows, and the path suggestions for tab-complete. The command itself is
 * {@link ConfigCommand}. No game classes here, so unit tests can use it on a spec they build.
 */
public final class ConfigEdit {
    private ConfigEdit() {}

    /** "portalPedestal.costs.openingCost" to its parts. Empty for "". */
    public static List<String> split(String path) {
        if (path == null || path.isBlank()) return List.of();
        return Arrays.asList(path.split("\\.", -1));
    }

    /**
     * What a path names in a spec ({@code ModConfigSpec.getSpec()}): a {@link ModConfigSpec.ValueSpec} (an option), an
     * {@link UnmodifiableConfig} (a section; the whole file for ""), or null (nothing).
     */
    public static Object find(UnmodifiableConfig spec, String path) {
        List<String> parts = split(path);
        if (parts.isEmpty()) return spec;
        for (String p : parts) if (p.isEmpty()) return null;
        Object o = spec.get(parts);
        return o instanceof ModConfigSpec.ValueSpec || o instanceof UnmodifiableConfig ? o : null;
    }

    /** How many options a section holds, sections inside it counted too. */
    public static int count(UnmodifiableConfig section) {
        int n = 0;
        for (Object o : section.valueMap().values()) {
            if (o instanceof UnmodifiableConfig sub) n += count(sub);
            else if (o instanceof ModConfigSpec.ValueSpec) n++;
        }
        return n;
    }

    /** The {@code /da config list} row for a section of {@code n} options: "1 option", else "n options" (#176). */
    public static String sectionRowKey(int n) {
        return "command.draconicascension.config.list.sub" + (n == 1 ? ".one" : "");
    }

    /** The kinds of option {@code /da config set} can change. A list is edited in the file. */
    public enum Kind { BOOLEAN, INT, LONG, DOUBLE, ENUM, TEXT, LIST }

    public static Kind kind(ModConfigSpec.ValueSpec vs) {
        Object def = vs.getDefault();
        if (vs instanceof ModConfigSpec.ListValueSpec || def instanceof List<?>) return Kind.LIST;
        if (def instanceof Boolean) return Kind.BOOLEAN;
        if (def instanceof Integer) return Kind.INT;
        if (def instanceof Long) return Kind.LONG;
        if (def instanceof Double || def instanceof Float) return Kind.DOUBLE;
        if (def instanceof Enum<?>) return Kind.ENUM;
        if (def instanceof String) return Kind.TEXT;
        return Kind.LIST; // anything else is not typed in chat either
    }

    /**
     * The typed text as a value of the option's type, or null when it is not one (or is outside the option's range or
     * list of choices). Numbers may use _ or , between digits ("1_000_000"); true / false also take on / off.
     */
    public static Object parse(ModConfigSpec.ValueSpec vs, String text) {
        if (text == null) return null;
        String t = text.trim();
        Object v;
        try {
            v = switch (kind(vs)) {
                case BOOLEAN -> switch (t.toLowerCase(Locale.ROOT)) {
                    case "true", "on" -> Boolean.TRUE;
                    case "false", "off" -> Boolean.FALSE;
                    default -> null;
                };
                case INT -> Integer.parseInt(number(t));
                case LONG -> Long.parseLong(number(t));
                case DOUBLE -> {
                    double d = Double.parseDouble(number(t));
                    yield Double.isFinite(d) ? d : null;
                }
                case ENUM -> choice(vs, t);
                case TEXT -> text;
                case LIST -> null;
            };
        } catch (NumberFormatException e) {
            return null;
        }
        return v != null && vs.test(v) ? v : null;
    }

    private static String number(String t) {
        return t.replace("_", "").replace(",", "");
    }

    private static Object choice(ModConfigSpec.ValueSpec vs, String t) {
        for (Enum<?> e : choices(vs)) if (e.name().equalsIgnoreCase(t)) return e;
        return null;
    }

    /** An enum option's choices the option accepts, in order. Empty for other options. */
    public static List<Enum<?>> choices(ModConfigSpec.ValueSpec vs) {
        if (!(vs.getDefault() instanceof Enum<?> def)) return List.of();
        List<Enum<?>> out = new ArrayList<>();
        for (Enum<?> e : def.getDeclaringClass().getEnumConstants()) if (vs.test(e)) out.add(e);
        return out;
    }

    /**
     * What the option allows, as a lang key under {@code command.draconicascension.config.allowed.} and its arguments:
     * "bool"; "int" / "number" with the lowest and highest value; "choice" with the choices; "text"; "list".
     */
    public record Allowed(String key, List<String> args) {}

    public static Allowed allowed(ModConfigSpec.ValueSpec vs) {
        return switch (kind(vs)) {
            case BOOLEAN -> new Allowed("bool", List.of());
            case INT, LONG, DOUBLE -> {
                @SuppressWarnings("rawtypes") ModConfigSpec.Range r = vs.getRange();
                String type = kind(vs) == Kind.DOUBLE ? "number" : "int";
                if (r == null) yield new Allowed(type + "_any", List.of());
                yield new Allowed(type, List.of(show(r.getMin()), show(r.getMax())));
            }
            case ENUM -> new Allowed("choice", List.of(String.join(", ", choices(vs).stream().map(e -> e.name().toLowerCase(Locale.ROOT)).toList())));
            case TEXT -> new Allowed("text", List.of());
            case LIST -> new Allowed("list", List.of());
        };
    }

    /** A value as chat shows it: an enum's name in lower case, other values as they are. */
    public static String show(Object v) {
        if (v instanceof Enum<?> e) return e.name().toLowerCase(Locale.ROOT);
        if (v instanceof List<?> l) return l.toString();
        return String.valueOf(v);
    }

    /**
     * Tab-complete for a path: the sections and options one level below what is typed (a section ends with a dot, so
     * the next tab shows what is in it). {@code sectionsOnly}: leave the options out ({@code list} takes sections).
     */
    public static List<String> suggest(UnmodifiableConfig spec, String typed, boolean sectionsOnly) {
        String t = typed == null ? "" : typed;
        int dot = t.lastIndexOf('.');
        String parent = dot < 0 ? "" : t.substring(0, dot);
        String start = dot < 0 ? "" : parent + ".";
        Object node = find(spec, parent);
        if (!(node instanceof UnmodifiableConfig section)) return List.of();
        List<String> out = new ArrayList<>();
        for (var e : section.valueMap().entrySet()) {
            String full = start + e.getKey();
            if (e.getValue() instanceof UnmodifiableConfig) full += ".";
            else if (sectionsOnly || !(e.getValue() instanceof ModConfigSpec.ValueSpec)) continue;
            if (full.toLowerCase(Locale.ROOT).startsWith(t.toLowerCase(Locale.ROOT))) out.add(full);
        }
        out.sort(null);
        return out;
    }

    /** Tab-complete for a value: true / false, the choices, or the default (numbers and text). */
    public static List<String> suggestValues(ModConfigSpec.ValueSpec vs) {
        return switch (kind(vs)) {
            case BOOLEAN -> List.of("true", "false");
            case ENUM -> choices(vs).stream().map(e -> e.name().toLowerCase(Locale.ROOT)).toList();
            case LIST -> List.of();
            default -> List.of(show(vs.getDefault()));
        };
    }
}
