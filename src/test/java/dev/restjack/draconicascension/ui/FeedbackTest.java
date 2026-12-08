package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #133: every chat and action-bar line goes through the shared parts ({@link Feedback}, {@link CommandFeedback},
 * {@link AlertSender}), so they share one colour set and the chat prefix, and every file that sends one is listed in
 * {@code docs/ui/MESSAGES.md}.
 */
class FeedbackTest {
    private static final Path SRC = Path.of("src/main/java");
    private static final Path DOC = Path.of("docs/ui/MESSAGES.md");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");

    /** A line sent by hand. */
    private static final Pattern RAW = Pattern.compile("\\.(sendOverlayMessage|sendSystemMessage|broadcastSystemMessage|displayClientMessage)\\(");
    /** A line sent through the shared parts. */
    private static final Pattern SENDS = Pattern.compile("Feedback\\.(bar|chat|everyone)\\(|CommandFeedback\\.tell\\(|AlertSender\\.(send|test)\\(");
    private static final Pattern FROM = Pattern.compile("Feedback\\.from\\(\"([a-z_]+)\"\\)");

    /** Files not moved yet, with the reason (each is still listed in MESSAGES.md). */
    private static final Map<String, String> LATER = Map.of(
            "Weave.java", "Crystal Weave rework",
            "WeaveTile.java", "Crystal Weave rework");

    private static List<Path> sources() throws IOException {
        try (Stream<Path> files = Files.walk(SRC)) {
            return files.filter(f -> f.toString().endsWith(".java")).toList();
        }
    }

    private static boolean inUi(Path p) {
        return p.getParent().endsWith(Path.of("draconicascension", "ui"));
    }

    @Test
    void noLineIsSentByHand() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path p : sources()) {
            if (inUi(p) || LATER.containsKey(p.getFileName().toString())) continue;
            Matcher m = RAW.matcher(Files.readString(p));
            if (m.find()) bad.add(p.getFileName() + ": " + m.group(1) + " (use Feedback.bar / chat)");
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void laterListStillNeeded() throws IOException {
        for (Path p : sources())
            if (LATER.containsKey(p.getFileName().toString()))
                assertTrue(RAW.matcher(Files.readString(p)).find(), p.getFileName() + " no longer needs its LATER entry");
    }

    @Test
    void everyFileThatSendsIsInTheList() throws IOException {
        String doc = Files.readString(DOC);
        List<String> missing = new ArrayList<>();
        for (Path p : sources()) {
            String name = p.getFileName().toString();
            if (inUi(p) && !name.equals("AlertSender.java")) continue;
            String text = Files.readString(p);
            boolean sends = SENDS.matcher(text).find() || LATER.containsKey(name) || name.equals("AlertSender.java");
            if (sends && !doc.contains("`" + name.replace(".java", "") + "`")) missing.add(name);
        }
        assertEquals(List.of(), missing, "add these to docs/ui/MESSAGES.md");
    }

    @Test
    void chatNamesHaveWords() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertEquals("[%s] %s", lang.get(Feedback.CHAT_LINE).getAsString());
        List<String> missing = new ArrayList<>();
        for (Path p : sources()) {
            Matcher m = FROM.matcher(Files.readString(p));
            while (m.find()) if (!lang.has("msg.draconicascension.from." + m.group(1))) missing.add(m.group(1));
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void commandRepliesUseTheSameColours() throws IOException {
        String text = Files.readString(SRC.resolve("dev/restjack/draconicascension/ui/CommandFeedback.java"));
        Matcher m = Pattern.compile("ChatFormatting\\.(LIGHT_PURPLE|GRAY|GREEN|GOLD|RED|YELLOW)").matcher(text);
        assertFalse(m.find(), "CommandFeedback takes its colours from Feedback.Kind");
        String fb = Files.readString(SRC.resolve("dev/restjack/draconicascension/ui/Feedback.java"));
        for (String k : List.of("INFO(ChatFormatting.LIGHT_PURPLE)", "ROW(ChatFormatting.GRAY)", "DONE(ChatFormatting.GREEN)",
                "NOTICE(ChatFormatting.GOLD)", "FAIL(ChatFormatting.RED)"))
            assertTrue(fb.contains(k), "style guide colour: " + k);
    }
}
