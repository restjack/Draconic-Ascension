package dev.restjack.draconicascension.compat;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #138: every DA block has a Jade provider, or a reason it has none, and both lists are in {@code docs/ui/JADE.md}.
 * A new block class fails here until it gets one or the other.
 */
class JadeCoverageTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path DOC = Path.of("docs/ui/JADE.md");

    /** Blocks with no DA provider, and why (the same reasons as the doc's second table). */
    static final Map<String, String> NONE = Map.ofEntries(
            Map.entry("PedestalPortalBlock", "lives a few seconds"),
            Map.entry("EnergyTrimBlock", "decoration"),
            Map.entry("JoiningBlock", "decoration (#71): the joined sides only change the look"),
            Map.entry("CrystalGateBlock", "decoration (#311): up / down only join stacked gates into one look"),
            Map.entry("CrystalDoorBlock", "decoration (#298): a door; open / closed shows in the look"),
            Map.entry("CrystalTrapdoorBlock", "decoration (#349): a trapdoor; open / closed shows in the look"),
            Map.entry("DecoWallBlock", "decoration (#354): a wall; which sides join shows in the look"),
            Map.entry("CrystalFenceBlock", "decoration (#354): a fence; which sides join shows in the look"),
            Map.entry("StonePillarBlock", "decoration (#355): axis and caps show in the look"),
            Map.entry("StoneCapitalBlock", "decoration (#355): the sides only change the look"),
            Map.entry("StoneBaseBlock", "decoration (#364): the sides only change the look"),
            Map.entry("CrystalGlassBlock", "decoration (#371): the joined sides only change the look"),
            Map.entry("DragonStatueBlock", "decoration (#372): only a facing, shown in the look"),
            Map.entry("DecoPipeBlock", "decoration (#373): carries nothing; the joined sides only change the look"),
            Map.entry("GlyphTileBlock", "decoration (#356): rune, glow and pressed show in the look"),
            Map.entry("DecoCrystalBlock", "decoration (#224): style, tier and options show in the look; the picker names them"),
            Map.entry("ChaosCropBlock", "Mystical Agriculture's crop; the Crux and planter lines give its progress"));

    private static final Pattern BLOCK_CLASS = Pattern.compile("\\bclass (\\w+) extends (\\w+)");
    private static final Pattern PROVIDER = Pattern.compile("registerBlockComponent\\([^;]*?,\\s*(\\w+)\\.class\\)");

    /** DA's own block classes: anything that extends a block type. */
    private static Set<String> blockClasses() throws IOException {
        return parents().keySet();
    }

    /** Each DA block class and the class it extends. */
    private static Map<String, String> parents() throws IOException {
        Map<String, String> out = new TreeMap<>();
        for (String text : sources()) {
            Matcher m = BLOCK_CLASS.matcher(text);
            while (m.find())
                if (m.group(2).endsWith("Block") || m.group(2).equals("EntityBlockBCore")) out.put(m.group(1), m.group(2));
        }
        return out;
    }

    /** Every DA class that extends another class, and that class (#514: the Quarry Crystal extends QuarryPartBlock, a BlockBCore). */
    private static Map<String, String> everyParent() throws IOException {
        Map<String, String> out = new TreeMap<>();
        for (String text : sources()) {
            Matcher m = BLOCK_CLASS.matcher(text);
            while (m.find()) out.put(m.group(1), m.group(2));
        }
        return out;
    }

    /**
     * Block classes some Jade provider draws lines for. Jade also uses a provider for every subclass of its class, so a
     * DA block that extends a covered DA block is covered too (#185: the Weave Tap extends WeaveBlock).
     */
    private static Set<String> covered() throws IOException {
        Set<String> out = new TreeSet<>();
        for (String text : sources()) {
            if (!text.contains("snownee.jade.api")) continue;
            Matcher m = PROVIDER.matcher(text);
            while (m.find()) out.add(m.group(1));
        }
        Map<String, String> parents = parents(), every = everyParent();
        for (String b : parents.keySet())
            for (String p = parents.get(b); p != null && every.containsKey(p); p = every.get(p)) // #514: also via a DA class that extends a BC block
                if (out.contains(p)) {
                    out.add(b);
                    break;
                }
        return out;
    }

    private static List<String> sources() throws IOException {
        List<String> out = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) out.add(Files.readString(p));
        }
        return out;
    }

    @Test
    void everyBlockHasAProviderOrAReason() throws IOException {
        Set<String> blocks = blockClasses(), covered = covered();
        assertTrue(blocks.size() >= 25, "found only " + blocks.size() + " block classes: " + blocks);
        List<String> bad = new ArrayList<>();
        for (String b : blocks) {
            if (covered.contains(b) && NONE.containsKey(b)) bad.add(b + " has a provider now: take it off NONE and the doc's second table");
            if (!covered.contains(b) && !NONE.containsKey(b)) bad.add(b + " has no Jade provider (add one, or a reason in NONE and docs/ui/JADE.md)");
        }
        for (String b : NONE.keySet()) if (!blocks.contains(b)) bad.add(b + " is in NONE but is no longer a block class");
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void theDocListsEveryBlock() throws IOException {
        String doc = Files.readString(DOC);
        List<String> missing = new ArrayList<>();
        for (String b : blockClasses()) if (!doc.contains("`" + b + "`")) missing.add(b);
        assertTrue(missing.isEmpty(), "docs/ui/JADE.md does not list: " + missing);
    }
}
