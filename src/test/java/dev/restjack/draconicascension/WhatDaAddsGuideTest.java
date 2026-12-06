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
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/**
 * Issue #17: the "Draconic Ascension" guide section (one page per Draconic guide category) exists in both formats, its
 * links point at pages that exist, and its switch lists agree with {@link Features}.
 */
class WhatDaAddsGuideTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/draconicevolution");
    private static final Path GUIDE = ASSETS.resolve("guides/draconicevolution/guide");
    private static final Path BOOK = ASSETS.resolve("patchouli_books/guide/en_us");
    private static final Path MD = GUIDE.resolve("draconic_ascension");
    private static final Path JSON = BOOK.resolve("entries/draconic_ascension");
    private static final List<String> PAGES = List.of("fusion_crafting", "energy_core", "energy_network", "equipment", "machines", "endgame");

    private static String md(String page) throws IOException {
        return Files.readString(MD.resolve(page + ".md"));
    }

    private static String json(String entry) throws IOException {
        return Files.readString(JSON.resolve(entry + ".json"));
    }

    private static Set<String> offKeys() {
        Set<String> off = new TreeSet<>();
        for (Features.Feature f : Features.ALL) if (!f.defaultOn()) off.add(f.key());
        return off;
    }

    @Test
    void everyCategoryHasBothFormats() throws IOException {
        assertTrue(Files.exists(MD.resolve("index.md")), "GuideME start page");
        assertTrue(Files.exists(JSON.resolve("overview.json")), "Patchouli first entry");
        JsonObject cat = JsonParser.parseString(Files.readString(BOOK.resolve("categories/draconic_ascension.json"))).getAsJsonObject();
        assertEquals("Draconic Ascension", cat.get("name").getAsString());
        for (String p : PAGES) {
            String md = md(p);
            assertTrue(md.contains("parent: draconic_ascension/index.md"), p + ".md parent");
            for (String part : List.of("## Added", "## Changes to Draconic", "## Off by default")) assertTrue(md.contains(part), p + ".md " + part);
            JsonObject e = JsonParser.parseString(json(p)).getAsJsonObject();
            assertEquals("draconicevolution:draconic_ascension", e.get("category").getAsString(), p + ".json category");
            String titles = e.getAsJsonArray("pages").toString();
            for (String part : List.of("Added", "Changes to Draconic", "Off by default")) assertTrue(titles.contains("\"title\":\"" + part + "\""), p + ".json " + part);
            assertTrue(json("overview").contains("$(l:draconic_ascension/" + p + ")"), "overview links " + p);
        }
    }

    @Test
    void guideMeLinksResolve() throws IOException {
        Pattern link = Pattern.compile("\\]\\(([^)]+\\.md)\\)");
        try (var files = Files.list(MD)) {
            for (Path f : files.toList()) {
                Matcher m = link.matcher(Files.readString(f));
                while (m.find()) assertTrue(Files.exists(f.getParent().resolve(m.group(1)).normalize()), f.getFileName() + ": no page " + m.group(1));
            }
        }
    }

    @Test
    void patchouliLinksResolve() throws IOException {
        Pattern link = Pattern.compile("\\$\\(l:([a-z_/]+)\\)");
        try (var files = Files.list(JSON)) {
            for (Path f : files.toList()) {
                Matcher m = link.matcher(Files.readString(f));
                while (m.find()) assertTrue(Files.exists(BOOK.resolve("entries/" + m.group(1) + ".json")), f.getFileName() + ": no entry " + m.group(1));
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

        JsonArray pages = JsonParser.parseString(json("overview")).getAsJsonObject().getAsJsonArray("pages");
        Set<String> book = new TreeSet<>();
        for (var page : pages) {
            Matcher b = Pattern.compile("\\$\\(li\\)\\$\\(l\\)([A-Za-z]+)\\$\\(\\): ").matcher(page.getAsJsonObject().get("text").getAsString());
            while (b.find()) book.add(b.group(1));
        }
        assertEquals(offKeys(), book, "overview.json off list doesn't match Features.java");
    }

    @Test
    void tableSwitchesMatchFeatures() throws IOException {
        Pattern mdRow = Pattern.compile("`([A-Za-z]+)` \\((on|\\*\\*off\\*\\*)\\) \\|");
        Pattern bookRow = Pattern.compile("\\(\\$\\(l\\)([A-Za-z]+)\\$\\(\\), (on|off)\\)");
        Set<String> seen = new HashSet<>();
        for (String p : PAGES) {
            Set<String> mdKeys = new TreeSet<>(), bookKeys = new TreeSet<>();
            Matcher m = mdRow.matcher(md(p));
            while (m.find()) {
                assertTrue(Features.isKnown(m.group(1)), p + ".md: unknown switch " + m.group(1));
                assertEquals(Features.get(m.group(1)).defaultOn(), m.group(2).equals("on"), p + ".md: default of " + m.group(1));
                mdKeys.add(m.group(1));
            }
            Matcher b = bookRow.matcher(json(p));
            while (b.find()) {
                assertEquals(Features.get(b.group(1)).defaultOn(), b.group(2).equals("on"), p + ".json: default of " + b.group(1));
                bookKeys.add(b.group(1));
            }
            assertEquals(mdKeys, bookKeys, p + ": both formats list the same switches");
            seen.addAll(mdKeys);
        }
        // every feature shows up on some category page, except the crusher recipes (on the start page)
        for (Features.Feature f : Features.ALL)
            if (!f.key().equals(Features.CRUSHER_ORE_RECIPES)) assertTrue(seen.contains(f.key()), "no category page lists " + f.key());
        assertTrue(md("index").contains("`" + Features.CRUSHER_ORE_RECIPES + "`"));
    }
}
