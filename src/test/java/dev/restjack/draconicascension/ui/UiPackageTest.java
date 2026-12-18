package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #144: the shared screen parts package keeps its rules. One public class per file, named after the file, with a doc
 * comment that names its issue; plain-Java parts stay free of client classes; every part in the hand-off table exists.
 */
class UiPackageTest {
    private static final Path DIR = Path.of("src/main/java/dev/restjack/draconicascension/ui");
    private static final Path HANDOFF = Path.of("docs/ui/UI-REVIEW-2026-12.md");
    private static final Pattern CLASS = Pattern.compile("(?m)^public (?:final |abstract )?(?:class|enum|record|interface) (\\w+)");
    private static final Pattern DOC_ISSUE = Pattern.compile("/\\*\\*(?:(?!\\*/).)*?\\(#\\d+[^)]*\\)", Pattern.DOTALL);
    /** Used by the server or by plain logic: no client (or any Minecraft) classes. */
    private static final List<String> PLAIN = List.of("NumberFormat", "BreakTimes", "KeyHints", "SavedSettings", "RedstoneControl", "NumberInput",
            "TextTrim", "FilterList", "XpMath", "LocateWaypoint", "MessageStyle", "StatusState", "StatusLine", "ChannelRoles", "ChannelRows", "ChannelJoin",
            "SideControl", "SideFrame", "SidesIso", "SlotRole", "RedstoneOutput", "Alerts", "CommandHelp", "SideSelect",
            "InfoHeight", "InfoScroll", "TierColours", "GlyphSprites", "GuidePages", "SoftTint", "ScreenClock", "SideRowFit", "TooltipWidth", "FirstDrawSpot", "PickSearch", "PopupSpot", "ShiftLines", "ValueChip", "SidesLayout");
    /** The starting classes #144 asks for (one per part); later parts add to the package, not to this list. */
    private static final List<String> PARTS = List.of("SideButtons", "Header", "StatusBox", "SidesPicker", "NumberInput",
            "RedstoneControl", "RedstoneOutput", "NumberFormat", "LocateButton", "BoxPicker", "FilterEditor", "XpPanel",
            "UiIcons", "BreakTimes");

    private static List<Path> sources() throws IOException {
        try (Stream<Path> files = Files.list(DIR)) {
            return files.filter(p -> p.toString().endsWith(".java") && !p.endsWith("package-info.java")).sorted().toList();
        }
    }

    @Test
    void everyFileIsOnePublicClassWithItsIssueInTheDocComment() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path p : sources()) {
            String text = Files.readString(p), name = p.getFileName().toString().replace(".java", "");
            Matcher m = CLASS.matcher(text);
            if (!m.find() || !m.group(1).equals(name)) bad.add(name + ": no public class " + name);
            else if (m.find()) bad.add(name + ": more than one top-level public type");
            Matcher doc = DOC_ISSUE.matcher(text);
            if (!doc.find() || doc.start() > text.indexOf("public ")) bad.add(name + ": class doc comment names no issue (#n)");
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void everyPartIsThere() {
        for (String part : PARTS) assertTrue(Files.exists(DIR.resolve(part + ".java")), part);
    }

    @Test
    void plainPartsUseNoMinecraftClasses() throws IOException {
        for (String part : PLAIN) {
            String text = Files.readString(DIR.resolve(part + ".java"));
            assertFalse(text.contains("import net.minecraft") || text.contains("import com.brandon3055"), part);
        }
    }

    @Test
    void theHandOffDocNamesEveryPart() throws IOException {
        String doc = Files.readString(HANDOFF);
        for (String part : PARTS) assertTrue(doc.contains("`" + part + "`"), part + " missing from " + HANDOFF);
    }
}
