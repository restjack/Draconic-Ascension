package dev.restjack.draconicascension;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Issue #445: the "Draconic Ascension Path" quest chapter for any pack with FTB Quests. It follows the advancement
 * tree (#444) and ships in this jar as plain data (draconicascension/quests/, the same JSON5 format as the pack's own
 * chapters). No FTB Quests class is used: the files are only copied into {@code config/ftbquests/quests/}, where FTB
 * Quests reads them at the next world start.
 * <p>
 * Copied once, and only when FTB Quests is installed, its quest folder already exists, {@code questChapter = true}
 * in {@code config/draconicascension-startup.toml} (off by default: a pack turns it on) and the pack installer is off (our pack has its own,
 * fuller chapter). A pack maker may edit the files (never overwritten) or delete them (a marker file stops them coming
 * back). No Minecraft or NeoForge types, so the unit test can run it.
 */
public final class QuestChapter {
    private QuestChapter() {}

    /** The files, relative to the quest folder and to {@code draconicascension/quests/} in this jar. */
    public static final List<String> FILES = List.of(
            "chapters/draconic_ascension_path.json5",
            "lang/en_us/chapters/draconic_ascension_path.json5");
    public static final String QUEST_DIR = "config/ftbquests/quests";
    /** Written after the first copy: a deleted chapter stays deleted. */
    public static final String MARKER = "config/draconicascension/quest_chapter_installed.txt";

    /**
     * Copies the chapter once if every condition holds; returns the files written (empty when nothing was done).
     * Never overwrites a file that is already there.
     */
    public static List<String> install(Path gameDir, boolean ftbQuests, boolean packInstaller, boolean enabled) throws IOException {
        List<String> written = new ArrayList<>();
        Path quests = gameDir.resolve(QUEST_DIR), marker = gameDir.resolve(MARKER);
        if (!ftbQuests || packInstaller || !enabled || !Files.isDirectory(quests) || Files.exists(marker)) return written;
        for (String rel : FILES) {
            Path target = quests.resolve(rel);
            if (Files.exists(target)) continue;
            Files.createDirectories(target.getParent());
            Files.write(target, resource(rel));
            written.add(rel);
        }
        Files.createDirectories(marker.getParent());
        Files.writeString(marker, "Draconic Ascension copied its quest chapter here once (#445). Delete this file to get it again.\n",
                StandardCharsets.UTF_8);
        return written;
    }

    static byte[] resource(String rel) throws IOException {
        try (InputStream in = QuestChapter.class.getClassLoader().getResourceAsStream("draconicascension/quests/" + rel)) {
            if (in == null) throw new IOException("missing in jar: draconicascension/quests/" + rel);
            return in.readAllBytes();
        }
    }
}
