package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Issue #17: the "Draconic Ascension" guide section (one page per Draconic guide category) exists, its links point at
 * pages that exist, and its switch lists agree with {@link Features}. GuideME only since #82.
 */
class WhatDaAddsGuideTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/draconicevolution");
    private static final Path GUIDE = ASSETS.resolve("guides/draconicevolution/guide");
    private static final Path MD = GUIDE.resolve("draconic_ascension");
    private static final List<String> PAGES = List.of("fusion_crafting", "energy_core", "energy_network", "equipment", "machines", "endgame");

    private static String md(String page) throws IOException {
        return Files.readString(MD.resolve(page + ".md"));
    }

    private static Set<String> offKeys() {
        Set<String> off = new TreeSet<>();
        for (Features.Feature f : Features.ALL) if (!f.defaultOn()) off.add(f.key());
        off.removeAll(FeatureSwitchesTest.PENDING);
        return off;
    }

    @Test
    void everyCategoryHasItsPage() throws IOException {
        assertTrue(Files.exists(MD.resolve("index.md")), "GuideME start page");
        for (String p : PAGES) {
            String md = md(p);
            assertTrue(md.contains("parent: draconic_ascension/index.md"), p + ".md parent");
            for (String part : List.of("## Added", "## Changes to Draconic", "## Off by default")) assertTrue(md.contains(part), p + ".md " + part);
        }
    }

    @Test
    void guideMeLinksResolve() throws IOException {
        Pattern link = Pattern.compile("\\]\\(([^)]+\\.md)\\)");
        try (var files = Files.list(MD)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".md")).toList()) { // next_steps/ (#10) has its own test
                Matcher m = link.matcher(Files.readString(f));
                while (m.find()) assertTrue(Files.exists(f.getParent().resolve(m.group(1)).normalize()), f.getFileName() + ": no page " + m.group(1));
            }
        }
    }

    @Test
    void startPageListsExactlyTheOffFeatures() throws IOException {
        String index = md("index");
        String section = index.substring(index.indexOf("## Off by default"), index.indexOf("## Everywhere"));
        Set<String> listed = new TreeSet<>();
        Matcher m = Pattern.compile("(?m)^- `([A-Za-z]+)`:").matcher(section);
        while (m.find()) listed.add(m.group(1));
        assertEquals(offKeys(), listed, "index.md off list doesn't match Features.java");
    }

    @Test
    void tableSwitchesMatchFeatures() throws IOException {
        Pattern mdRow = Pattern.compile("`([A-Za-z]+)` \\((on|\\*\\*off\\*\\*)\\) \\|");
        Set<String> seen = new HashSet<>();
        for (String p : PAGES) {
            Matcher m = mdRow.matcher(md(p));
            while (m.find()) {
                assertTrue(Features.isKnown(m.group(1)), p + ".md: unknown switch " + m.group(1));
                assertEquals(Features.get(m.group(1)).defaultOn(), m.group(2).equals("on"), p + ".md: default of " + m.group(1));
                seen.add(m.group(1));
            }
        }
        // every feature shows up on some category page, except the crusher recipes (on the start page)
        for (Features.Feature f : Features.ALL)
            if (!f.key().equals(Features.CRUSHER_ORE_RECIPES) && !FeatureSwitchesTest.PENDING.contains(f.key())) assertTrue(seen.contains(f.key()), "no category page lists " + f.key());
        assertTrue(md("index").contains("`" + Features.CRUSHER_ORE_RECIPES + "`"));
    }
}
