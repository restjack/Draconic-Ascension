package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * #360: the showcase datapack ({@code tools/capture/da_showcase}) places every DA block. {@code /function
 * da:all_showcase}, with the functions it runs, must name each DA block in a {@code setblock} or {@code fill}, so the
 * showcase can't fall behind when a block is added. The block list is the blockstate files, one per registered block
 * (tools/capture_wiki.py uses the same list); ShowcaseGameTests checks on the GameTest server that the two match.
 */
class ShowcaseCoverageTest {
    static final Path FUNCTIONS = Path.of("tools/capture/da_showcase/data/da/function");
    static final Path BLOCKSTATES = Path.of("src/main/resources/assets/draconicascension/blockstates");
    static final String START = "all_showcase";

    /** Blocks the showcase leaves out on purpose, and why. Each must still be a block and still be left out. */
    static final Map<String, String> NOT_SHOWN = Map.of(
            "dislocator_pedestal_portal",
            "the portal a Dislocator Pedestal opens between two linked pedestals; a technical block with no item and no "
                    + "look of its own outside a working pair (capture_wiki.py skips it too)");

    private static final Pattern PLACE = Pattern.compile("\\b(setblock|fill)\\b");
    private static final Pattern DA_ID = Pattern.compile("\\bdraconicascension:([a-z0-9_]+)");
    private static final Pattern CALL = Pattern.compile("\\bfunction\\s+da:([a-z0-9_/]+)");

    /** Every DA block id, from the blockstate file names. */
    static Set<String> blockIds() throws IOException {
        try (Stream<Path> files = Files.list(BLOCKSTATES)) {
            Set<String> ids = new TreeSet<>();
            files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .forEach(n -> ids.add(n.substring(0, n.length() - ".json".length())));
            return ids;
        }
    }

    /** The functions all_showcase runs, itself first, following every {@code function da:...}. */
    static List<String> reachedFunctions() throws IOException {
        Set<String> seen = new LinkedHashSet<>();
        Deque<String> todo = new ArrayDeque<>(List.of(START));
        while (!todo.isEmpty()) {
            String f = todo.poll();
            if (!seen.add(f)) continue;
            Path p = FUNCTIONS.resolve(f + ".mcfunction");
            assertTrue(Files.isRegularFile(p), "showcase calls da:" + f + " but " + p + " is missing");
            for (String line : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
                Matcher m = CALL.matcher(line);
                while (m.find()) todo.add(m.group(1));
            }
        }
        return List.copyOf(seen);
    }

    /** DA ids named on setblock / fill lines of the given functions. */
    static Set<String> placedIds(List<String> functions) throws IOException {
        Set<String> placed = new TreeSet<>();
        for (String f : functions) {
            for (String line : Files.readAllLines(FUNCTIONS.resolve(f + ".mcfunction"), StandardCharsets.UTF_8)) {
                if (line.isBlank() || line.stripLeading().startsWith("#") || !PLACE.matcher(line).find()) continue;
                Matcher m = DA_ID.matcher(line);
                while (m.find()) placed.add(m.group(1));
            }
        }
        return placed;
    }

    @Test
    void allShowcasePlacesEveryBlock() throws IOException {
        Set<String> ids = blockIds();
        assertTrue(ids.size() > 100, "found only " + ids.size() + " blockstate files in " + BLOCKSTATES);
        List<String> reached = reachedFunctions();
        Set<String> placed = placedIds(reached);
        Set<String> missing = new TreeSet<>(ids);
        missing.removeAll(placed);
        missing.removeAll(NOT_SHOWN.keySet());
        assertTrue(missing.isEmpty(), missing.size() + " DA block(s) not placed by da:" + START + " (or " + reached
                + "): add a setblock to the showcase, or a reason to NOT_SHOWN:\n  " + String.join("\n  ", missing));
    }

    @Test
    void showcaseNamesOnlyRealBlocks() throws IOException {
        Set<String> unknown = new TreeSet<>(placedIds(reachedFunctions()));
        unknown.removeAll(blockIds());
        assertTrue(unknown.isEmpty(), "the showcase places DA ids that are no block (typo or removed block):\n  "
                + String.join("\n  ", unknown));
    }

    @Test
    void notShownListIsCurrent() throws IOException {
        Set<String> ids = blockIds();
        Set<String> placed = placedIds(reachedFunctions());
        List<String> stale = new ArrayList<>();
        NOT_SHOWN.forEach((id, why) -> {
            assertFalse(why.isBlank(), "NOT_SHOWN " + id + " needs a reason");
            if (!ids.contains(id)) stale.add(id + " (no longer a block)");
            else if (placed.contains(id)) stale.add(id + " (the showcase places it now)");
        });
        assertTrue(stale.isEmpty(), "stale NOT_SHOWN entries:\n  " + String.join("\n  ", stale));
    }
}
