package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Issue #10: the progression guide ("What to Build Next", Drake to Chaotic) in the Draconic Ascension section. The
 * pages exist, sit under the section, link into each tier page and The Tier Ladder, and every link resolves: DA pages
 * on disk, Draconic's own pages against the list below (they live in Draconic's jar, not here). GuideME only (#82).
 */
class ProgressionGuideTest {
    private static final Path GUIDE = Path.of("src/main/resources/assets/draconicevolution/guides/draconicevolution/guide");
    private static final Path DIR = GUIDE.resolve("draconic_ascension/next_steps");
    private static final Path WIKI = Path.of("docs/wiki/progression.md");
    private static final List<String> TIERS = List.of("drake", "wyvern", "draconic", "chaotic");

    /** Draconic Evolution's own guide pages this guide may link to (in Draconic's jar, 1.43). */
    private static final Set<String> DE_PAGES = Set.of(
            "getting_started/draconium.md", "getting_started/cores.md", "getting_started/awakened_draconium.md",
            "fusion_crafting/setup.md", "fusion_crafting/injectors.md",
            "energy_network/crystals.md", "energy_network/generator.md",
            "energy_core/building.md", "energy_core/overview.md",
            "equipment/modules.md", "equipment/modular_armour.md", "equipment/modular_tools.md",
            "endgame/chaos_guardian.md", "endgame/reactor.md");

    private static final Pattern LINK = Pattern.compile("\\]\\(([^)]+\\.md)\\)");

    private static String page(String name) throws IOException {
        return Files.readString(DIR.resolve(name + ".md"));
    }

    private static List<String> links(String text) {
        List<String> out = new ArrayList<>();
        Matcher m = LINK.matcher(text);
        while (m.find()) out.add(m.group(1));
        return out;
    }

    @Test
    void pagesSitInTheSection() throws IOException {
        String index = page("index");
        assertTrue(index.contains("parent: draconic_ascension/index.md"), "start page is under the Draconic Ascension section");
        assertTrue(index.contains("title: \"What to Build Next\"") && index.contains("# What to Build Next"));
        for (String t : TIERS) {
            String md = page(t);
            assertTrue(md.contains("parent: draconic_ascension/next_steps/index.md"), t + ".md parent");
            assertTrue(md.contains("## Step up"), t + ".md has a step-up part");
            assertTrue(md.contains("## What to build next"), t + ".md has a build list");
            assertTrue(links(md).contains("../../fusion_crafting/tier_ladder.md") || t.equals("drake"), t + ".md links The Tier Ladder");
            assertTrue(links(index).contains(t + ".md"), "start page links " + t);
        }
        // each tier page points at the next one
        for (int i = 0; i + 1 < TIERS.size(); i++)
            assertTrue(links(page(TIERS.get(i))).contains(TIERS.get(i + 1) + ".md"), TIERS.get(i) + " links on to " + TIERS.get(i + 1));
    }

    @Test
    void everyLinkResolves() throws IOException {
        List<String> bad = new ArrayList<>();
        int de = 0, da = 0;
        try (var files = Files.list(DIR)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".md")).toList())
                for (String link : links(Files.readString(f))) {
                    Path target = f.getParent().resolve(link).normalize();
                    if (Files.exists(target)) {
                        da++;
                        continue;
                    }
                    String rel = GUIDE.relativize(target).toString().replace('\\', '/');
                    if (DE_PAGES.contains(rel)) de++;
                    else bad.add(f.getFileName() + " -> " + link);
                }
        }
        assertTrue(bad.isEmpty(), "links to no page: " + bad);
        assertTrue(da >= 20 && de >= 8, "the guide links into DA and Draconic pages (" + da + " DA, " + de + " Draconic)");
    }

    /** The guide is reachable: the section's start page and The Tier Ladder link to it. */
    @Test
    void linkedFromTheSectionAndTheLadder() throws IOException {
        assertTrue(Files.readString(GUIDE.resolve("draconic_ascension/index.md")).contains("](next_steps/index.md)"));
        assertTrue(Files.readString(GUIDE.resolve("fusion_crafting/tier_ladder.md")).contains("](../draconic_ascension/next_steps/index.md)"));
    }

    @Test
    void wikiPageMatches() throws IOException {
        String wiki = Files.readString(WIKI);
        assertTrue(wiki.contains("draconic_ascension/next_steps/"), "the wiki page names the in-game pages");
        for (String h : List.of("## Drake", "## Wyvern", "## Draconic", "## Chaotic")) assertTrue(wiki.contains(h), "wiki " + h);
    }
}
