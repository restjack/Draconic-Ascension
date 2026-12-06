package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The wiki source in {@code site/} (copied to gh-pages to publish): links between its pages must resolve, the
 * {@code block.html#slug} pages must exist in BLOCKPAGES, and no page may send server owners to
 * {@code serverconfig/} for a file that lives in {@code config/} (NeoForge 26.1 keeps every config type there; a copy
 * in {@code <world>/serverconfig/} only overrides one, issue #5).
 */
class SiteLinksTest {
    private static final Path SITE = Path.of("site");
    private static final Pattern HREF = Pattern.compile("href=\"([^\"#:?]*\\.html)(?:#([^\"]*))?\"");
    private static final Pattern ID = Pattern.compile("\\bid=\"([^\"]+)\"");
    private static final Pattern SLUG = Pattern.compile("\\{ slug: \"([a-z0-9-]+)\"");
    private static final Pattern SERVERCONFIG_FILE = Pattern.compile("serverconfig/draconicascension-[a-z-]+\\.toml");

    private static List<Path> pages() throws Exception {
        try (Stream<Path> s = Files.list(SITE)) {
            return s.filter(p -> p.toString().endsWith(".html")).sorted().toList();
        }
    }

    private static String read(Path p) throws Exception {
        return Files.readString(p, StandardCharsets.UTF_8);
    }

    @Test
    void sitePagesExist() throws Exception {
        for (String p : List.of("index.html", "block.html", "install.html", "changelog.html", "screens.html", "viewer.html", "gallery.html"))
            assertTrue(Files.isRegularFile(SITE.resolve(p)), "site/" + p);
    }

    @Test
    void linksBetweenPagesResolve() throws Exception {
        Set<String> slugs = new HashSet<>();
        Matcher sm = SLUG.matcher(read(SITE.resolve("block.html")));
        while (sm.find()) slugs.add(sm.group(1));
        assertFalse(slugs.isEmpty(), "BLOCKPAGES slugs in block.html");
        List<String> bad = new ArrayList<>();
        for (Path page : pages()) {
            String html = read(page);
            Matcher m = HREF.matcher(html);
            while (m.find()) {
                String target = m.group(1), anchor = m.group(2);
                Path t = SITE.resolve(target);
                if (!Files.isRegularFile(t)) {
                    bad.add(page.getFileName() + " -> " + target);
                    continue;
                }
                if (anchor == null || anchor.isEmpty()) continue;
                // block.html#slug: a BLOCKPAGES entry; install.html#id and the like: an element id on that page
                if (target.equals("block.html")) {
                    if (!slugs.contains(anchor)) bad.add(page.getFileName() + " -> block.html#" + anchor);
                } else if (target.equals("install.html") || target.equals("changelog.html")) {
                    Set<String> ids = new HashSet<>();
                    Matcher im = ID.matcher(read(t));
                    while (im.find()) ids.add(im.group(1));
                    if (!ids.contains(anchor)) bad.add(page.getFileName() + " -> " + target + "#" + anchor);
                }
            }
        }
        assertEquals(List.of(), bad, "broken links in site/");
    }

    @Test
    void sameLocalAnchorsResolve() throws Exception {
        for (String name : List.of("install.html", "changelog.html")) {
            String html = read(SITE.resolve(name));
            Set<String> ids = new HashSet<>();
            Matcher im = ID.matcher(html);
            while (im.find()) ids.add(im.group(1));
            Matcher m = Pattern.compile("href=\"#([^\"]+)\"").matcher(html);
            while (m.find()) assertTrue(ids.contains(m.group(1)), name + " #" + m.group(1));
        }
    }

    @Test
    void noConfigFileIsPlacedInServerconfig() throws Exception {
        List<String> bad = new ArrayList<>();
        for (Path page : pages()) {
            Matcher m = SERVERCONFIG_FILE.matcher(read(page));
            while (m.find()) bad.add(page.getFileName() + ": " + m.group());
        }
        assertEquals(List.of(), bad, "DA config files are in config/ (serverconfig/ only overrides)");
    }

    @Test
    void indexAndBlockPagesMatch() throws Exception {
        // block.html is index.html with its own nav highlight; the cards must not drift apart
        String nav = "<a href=\"index.html\" aria-current=\"page\">Home</a>";
        String index = read(SITE.resolve("index.html")).replace(nav, "<a href=\"index.html\">Home</a>");
        assertEquals(index, read(SITE.resolve("block.html")));
    }
}
