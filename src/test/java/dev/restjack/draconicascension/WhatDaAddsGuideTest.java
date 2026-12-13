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
            if (!f.key().equals(Features.CRUSHER_ORE_RECIPES)) assertTrue(seen.contains(f.key()), "no category page lists " + f.key());
        assertTrue(md("index").contains("`" + Features.CRUSHER_ORE_RECIPES + "`"));
    }

    /**
     * #446: the Getting Started page sits in the section, is linked from its start page, names the Control tab's four
     * modes as the screens say them, and points on to What to Build Next. Its links are checked by guideMeLinksResolve.
     */
    @Test
    void gettingStartedPage() throws IOException {
        String md = md("getting_started");
        assertTrue(md.contains("parent: draconic_ascension/index.md") && md.contains("title: \"Getting Started\"") && md.contains("# Getting Started"));
        assertTrue(md("index").contains("](getting_started.md)"), "the section's start page links Getting Started");
        for (String part : List.of("## What to build first", "## Powering a machine", "## The Rift network", "## The Control tab",
                "## The advancement tab", "## Where to read more"))
            assertTrue(md.contains(part), "getting_started.md " + part);
        var lang = com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json")))
                .getAsJsonObject();
        for (String mode : List.of("always_on", "with_signal", "without_signal", "always_off")) {
            String shown = lang.get("ui.draconicascension.redstone." + mode).getAsString();
            assertTrue(md.contains("**" + shown + "**"), "getting_started.md names the Control mode " + shown);
        }
        for (String link : List.of("](next_steps/index.md)", "](../energy_network/rift_crystal.md)", "](../fusion_crafting/tier_ladder.md)"))
            assertTrue(md.contains(link), "getting_started.md links " + link);
    }
}
