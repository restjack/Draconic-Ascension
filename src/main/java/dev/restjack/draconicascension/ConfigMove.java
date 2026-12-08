package dev.restjack.draconicascension;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.toml.TomlFormat;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Moves the old per-feature config files into the three files of #134 (common, server, client), once.
 * <p>
 * Each old file's values keep their path, under the section in {@link #OLD_FILES} when the old file had loose keys
 * (Soulbound, Guardian respawn) or generic section names (Drake gear, Scythe). A moved file is renamed to
 * {@code <name>.moved}, so it is read only once and the admin can still look at it. A value already in the new file is
 * overwritten by the old file's value: an old file that is still there has not been moved yet.
 * <p>
 * Old files in {@code defaultconfigs/} (a pack's defaults) are merged into a new default file there, and left alone.
 * Old files in a world's {@code serverconfig/} folder (per-world overrides) move at server start ({@link ConfigFiles}).
 * <p>
 * Keys renamed inside the new files since ({@link #RENAMES}, #165) are moved the same way, before NeoForge reads them.
 * <p>
 * Plain Java apart from Night Config's TOML reader and writer, so tests can run it on a temp folder.
 */
public final class ConfigMove {
    private ConfigMove() {}

    /** Which new file a value goes to. */
    public enum Target {
        COMMON("draconicascension-common.toml"), SERVER("draconicascension-server.toml"), CLIENT("draconicascension-client.toml");

        public final String file;

        Target(String file) {
            this.file = file;
        }
    }

    /** One old file: its name, the new file, and the section its values go under ("" = same path). */
    public record OldFile(String name, Target target, String under) {
        /** The new path of a value at {@code oldPath} in this file. */
        public List<String> newPath(List<String> oldPath) {
            if (under.isEmpty()) return List.copyOf(oldPath);
            List<String> p = new ArrayList<>(oldPath.size() + 1);
            p.add(under);
            p.addAll(oldPath);
            return List.copyOf(p);
        }
    }

    /** Ending added to a moved old file. */
    public static final String MOVED = ".moved";

    /**
     * Every config file DA had before #134. Lines stay forever: a server that skips versions still has these files.
     * The start-up file stays as it is. The Crystal Weave file joined the server file later (#80): its {@code [weave]}
     * section keeps its path.
     */
    public static final List<OldFile> OLD_FILES = List.of(
            new OldFile("draconicascension-gadgets.toml", Target.COMMON, ""),
            new OldFile("draconicascension-pedestal.toml", Target.COMMON, ""),
            new OldFile("draconicascension-rift.toml", Target.COMMON, ""),
            new OldFile("draconicascension-solar.toml", Target.COMMON, ""),
            new OldFile("draconicascension-chaoscrop.toml", Target.COMMON, ""),
            new OldFile("draconicascension-drake-gear.toml", Target.SERVER, "drakeGear"),
            new OldFile("draconicascension-scythe.toml", Target.SERVER, "scythe"),
            new OldFile("draconicascension-soulbound.toml", Target.SERVER, "soulbound"),
            new OldFile("draconicascension-guardian.toml", Target.SERVER, "guardianRespawn"),
            new OldFile("draconicascension-teams.toml", Target.SERVER, ""),
            new OldFile("draconicascension-rift-charging.toml", Target.SERVER, ""),
            new OldFile("draconicascension-generator.toml", Target.SERVER, ""),
            new OldFile("draconicascension-sensor.toml", Target.SERVER, ""),
            new OldFile("draconicascension-celestial.toml", Target.SERVER, ""),
            new OldFile("draconicascension-grinder.toml", Target.SERVER, ""),
            new OldFile("draconicascension-vault.toml", Target.SERVER, ""),
            new OldFile("draconicascension-vault-client.toml", Target.CLIENT, ""),
            new OldFile("draconicascension-pictures-client.toml", Target.CLIENT, ""),
            new OldFile("draconicascension-weave.toml", Target.SERVER, ""));

    /**
     * A key or section renamed inside a new file (#165): {@code from} (a path prefix) is now {@code to}. Applied to the
     * new files in config/ and defaultconfigs/ before NeoForge reads them (NeoForge would drop an unknown key), and to
     * values read from old files. Lines stay forever, like {@link #OLD_FILES}.
     */
    public record Rename(Target target, List<String> from, List<String> to) {}

    public static final List<Rename> RENAMES = List.of(
            new Rename(Target.COMMON, List.of("pedestal"), List.of("portalPedestal")),
            new Rename(Target.COMMON, List.of("tablet"), List.of("portalTablet")),
            new Rename(Target.COMMON, List.of("crusherOreRecipes"), List.of("features", "crusherOreRecipes")));

    /** A value's path after {@link #RENAMES} (the same list when nothing renames it). */
    public static List<String> renamed(Target target, List<String> path) {
        for (Rename r : RENAMES) {
            if (r.target() != target || path.size() < r.from().size() || !path.subList(0, r.from().size()).equals(r.from())) continue;
            List<String> p = new ArrayList<>(r.to());
            p.addAll(path.subList(r.from().size(), path.size()));
            return List.copyOf(p);
        }
        return path;
    }

    /**
     * Applies {@link #RENAMES} to a config in place: each value under an old path moves to its new path (a value
     * already at the new path wins) and the old key goes. Returns how many values were moved or dropped.
     */
    public static int rename(CommentedConfig config, Target target) {
        int n = 0;
        for (var e : leaves(config).entrySet()) {
            List<String> to = renamed(target, e.getKey());
            if (to.equals(e.getKey())) continue;
            if (!config.contains(to)) config.set(to, e.getValue());
            n++;
        }
        if (n > 0)
            for (Rename r : RENAMES) if (r.target() == target && config.contains(r.from())) config.remove(r.from());
        return n;
    }

    /** {@link #rename} on a file, written back only when something changed. Returns how many values moved. */
    public static int renameFile(Path file, Target target) throws IOException {
        if (!Files.isRegularFile(file)) return 0;
        CommentedConfig c = readToml(file);
        int n = rename(c, target);
        if (n > 0) writeToml(file, c);
        return n;
    }

    /** The old files of one target. */
    public static List<OldFile> oldFiles(Target target) {
        return OLD_FILES.stream().filter(f -> f.target() == target).toList();
    }

    /** What one move did: the old files read, and every value moved by its new path. */
    public record Result(Target target, Path file, List<String> files, Map<List<String>, Object> values) {
        public boolean moved() {
            return !files.isEmpty();
        }
    }

    /** Every value of a config, by path (sections walked into, comments left out). */
    public static Map<List<String>, Object> leaves(UnmodifiableConfig config) {
        Map<List<String>, Object> out = new LinkedHashMap<>();
        walk(config, new ArrayList<>(), out);
        return out;
    }

    private static void walk(UnmodifiableConfig config, List<String> path, Map<List<String>, Object> out) {
        for (UnmodifiableConfig.Entry e : config.entrySet()) {
            path.add(e.getKey());
            Object v = e.getRawValue();
            if (v instanceof UnmodifiableConfig sub) walk(sub, path, out);
            else out.put(List.copyOf(path), v);
            path.removeLast();
        }
    }

    /** The values of the old files found in {@code dir}, by their new path (later files win on a clash). */
    public static Map<List<String>, Object> read(Path dir, List<OldFile> files, List<String> found) throws IOException {
        Map<List<String>, Object> out = new LinkedHashMap<>();
        for (OldFile f : files) {
            Path p = dir.resolve(f.name());
            if (!Files.isRegularFile(p)) continue;
            found.add(f.name());
            for (var e : leaves(readToml(p)).entrySet()) out.put(renamed(f.target(), f.newPath(e.getKey())), e.getValue());
        }
        return out;
    }

    /**
     * Moves the old files of {@code target} found in {@code dir} into {@code dir/<new file>}, then renames them to
     * {@code .moved}. With nothing to move, writes nothing. When the new file is not there yet, it starts from
     * {@code base} (the pack's default new file, or null for none).
     */
    public static Result move(Path dir, Target target, CommentedConfig base) throws IOException {
        List<String> found = new ArrayList<>();
        Map<List<String>, Object> values = read(dir, oldFiles(target), found);
        Path file = dir.resolve(target.file);
        if (found.isEmpty()) return new Result(target, file, List.of(), Map.of());
        CommentedConfig out = Files.isRegularFile(file) ? readToml(file) : base != null ? CommentedConfig.copy(base) : newConfig();
        for (var e : values.entrySet()) out.set(e.getKey(), e.getValue());
        writeToml(file, out);
        for (String name : found) Files.move(dir.resolve(name), dir.resolve(name + MOVED), StandardCopyOption.REPLACE_EXISTING);
        return new Result(target, file, List.copyOf(found), values);
    }

    /**
     * A pack's {@code defaultconfigs/}: when it has old files but no new file, writes the new file from them so new
     * installs and new worlds still start from the pack's numbers. The old files stay (they belong to the pack).
     * Returns the new default file's content, or null when there is none.
     */
    public static CommentedConfig defaults(Path defaultsDir, Target target) throws IOException {
        if (defaultsDir == null || !Files.isDirectory(defaultsDir)) return null;
        Path file = defaultsDir.resolve(target.file);
        renameFile(file, target); // a default file written before #165
        if (Files.isRegularFile(file)) return readToml(file);
        List<String> found = new ArrayList<>();
        Map<List<String>, Object> values = read(defaultsDir, oldFiles(target), found);
        if (found.isEmpty()) return null;
        CommentedConfig out = newConfig();
        for (var e : values.entrySet()) out.set(e.getKey(), e.getValue());
        writeToml(file, out);
        return out;
    }

    /** The pack's defaults, then this folder's old files, for every target. Never throws: a failure is in the list. */
    public static List<Result> moveAll(Path configDir, Path defaultsDir, List<String> errors) {
        List<Result> out = new ArrayList<>();
        for (Target t : Target.values()) {
            try {
                renameFile(configDir.resolve(t.file), t); // a new file written before #165
                out.add(move(configDir, t, defaults(defaultsDir, t)));
            } catch (IOException | RuntimeException ex) {
                errors.add(t.file + ": " + ex);
            }
        }
        return out;
    }

    public static CommentedConfig newConfig() {
        return TomlFormat.newConfig();
    }

    public static CommentedConfig readToml(Path p) throws IOException {
        try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
            return TomlFormat.instance().createParser().parse(r);
        }
    }

    public static void writeToml(Path p, UnmodifiableConfig c) throws IOException {
        Path tmp = p.resolveSibling(p.getFileName() + ".tmp");
        try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            TomlFormat.instance().createWriter().write(c, w);
        }
        Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
    }
}
