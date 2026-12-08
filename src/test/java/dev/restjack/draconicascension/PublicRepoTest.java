package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * The repo is public: no tracked text file may name people, servers or machines, or hold private addresses or local
 * paths. The list is {@code .public-guard}; private notes live in the private notes repo.
 */
class PublicRepoTest {
    @Test
    void noPrivateWordsInTrackedFiles() throws Exception {
        List<Pattern> patterns = Files.readAllLines(Path.of(".public-guard")).stream()
                .filter(l -> !l.isBlank() && !l.startsWith("#")).map(Pattern::compile).toList();
        Process git = new ProcessBuilder("git", "ls-files", "-z").redirectErrorStream(true).start();
        String out = new String(git.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        Assumptions.assumeTrue(git.waitFor() == 0, "not a git checkout");

        List<String> hits = new ArrayList<>();
        for (String file : out.split("\0")) {
            if (file.isEmpty() || file.equals(".public-guard") || file.startsWith("libs/")) continue;
            Path p = Path.of(file);
            if (!Files.isRegularFile(p)) continue;
            List<String> lines;
            try {
                lines = Files.readAllLines(p, StandardCharsets.UTF_8);
            } catch (IOException binary) {
                continue;
            }
            for (int i = 0; i < lines.size(); i++)
                for (Pattern pat : patterns)
                    if (pat.matcher(lines.get(i)).find()) hits.add(file + ":" + (i + 1) + " matches " + pat);
        }
        assertTrue(hits.isEmpty(), "private words in the public repo (see .public-guard):\n" + String.join("\n", hits));
    }
}
