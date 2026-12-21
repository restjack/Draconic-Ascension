package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** #453: the {@code /da report} text has its sections in Markdown, and the scrubber takes personal data out. */
class BugReportTest {
    private static BugReport.Data data(List<String> changed, List<String> warnings) {
        Map<String, String> v = new LinkedHashMap<>();
        v.put("Minecraft", "26.1.2");
        v.put("NeoForge", "26.1.2.126");
        v.put("Draconic Ascension", "1.10.0");
        v.put("Draconic Evolution", "3.1.4-unofficial-1.49");
        v.put("Brandon's Core", "3.2.1+26.1.2-port.7");
        v.put("CodeChicken Lib", "4.7.0+26.1.2-port.3");
        return new BugReport.Data(v, "dedicated server", 42, List.of("riftVault", "sensor"), List.of("wardCrystal"), changed, warnings);
    }

    @Test
    void sectionsAndMarkdownShape() {
        String r = BugReport.format(data(List.of("common: portalPedestal.costs.openingCost = 5 (default 10)"),
                List.of("[WARN] Bad tuning packet")));
        List<String> lines = List.of(r.split("\n"));
        assertEquals("### Draconic Ascension report", lines.get(0));
        for (String s : List.of("**Versions**", "**Feature switches**", "**Config changed from the defaults**", "**Last DA warnings and errors**"))
            assertTrue(lines.contains(s), "section " + s + " in\n" + r);
        for (String s : List.of("- Minecraft: 26.1.2", "- NeoForge: 26.1.2.126", "- Draconic Ascension: 1.10.0",
                "- Draconic Evolution: 3.1.4-unofficial-1.49", "- Brandon's Core: 3.2.1+26.1.2-port.7",
                "- CodeChicken Lib: 4.7.0+26.1.2-port.3", "- Side: dedicated server", "- Other mods: 42",
                "- On: riftVault, sensor", "- Off: wardCrystal",
                "- `common: portalPedestal.costs.openingCost = 5 (default 10)`", "[WARN] Bad tuning packet"))
            assertTrue(lines.contains(s), "line " + s + " in\n" + r);
        assertEquals(2, lines.stream().filter(l -> l.equals("```")).count(), "warnings in one code block");
    }

    @Test
    void emptyPartsSayNone() {
        String r = BugReport.format(new BugReport.Data(new LinkedHashMap<>(), "single player", 0, List.of(), List.of(), List.of(), List.of()));
        assertTrue(r.contains("- On: none\n- Off: none\n"), r);
        assertTrue(r.contains("**Config changed from the defaults**\n- none\n"), r);
        assertTrue(r.contains("**Last DA warnings and errors**\n- none\n"), r);
        assertFalse(r.contains("```"), r);
    }

    @Test
    void codeFencesInLinesCantBreakTheBlock() {
        String r = BugReport.format(data(List.of("server: a = `x` (default y)"), List.of("[ERROR] ``` oops")));
        assertEquals(2, r.lines().filter(l -> l.equals("```")).count(), r);
        assertTrue(r.contains("- `server: a = 'x' (default y)`"), r);
    }

    @Test
    void scrubsPersonalData() {
        List<String> names = List.of("Steve", "My Cool World", "ab");
        String[][] cases = {
                {"Feature riftVault set off by Steve", "Feature riftVault set off by <name>"},
                {"Saving My Cool World now", "Saving <name> now"},
                {"Bad file C:\\Users\\someone\\AppData\\x.json here", "Bad file <path> here"},
                {"Bad file D:/games/mc/config/x.toml", "Bad file <path>"},
                {"Read /home/someone/.minecraft/mods/da.jar failed", "Read <path> failed"},
                {"Read ~/mc/x failed", "Read <path> failed"},
                {"From \\\\nas\\share\\mc", "From <path>"},
                {"Peer 203.0.113.20:25565 dropped", "Peer <ip> dropped"},
                {"Peer fe80:0:0:0:1:2:3:4 dropped", "Peer <ip> dropped"},
                {"Owner 123e4567-e89b-12d3-a456-426614174000 gone", "Owner <uuid> gone"},
                {"Tile at 120, 64, -300 broke", "Tile at <pos> broke"},
                {"Tile at BlockPos{x=120, y=64, z=-300} broke", "Tile at BlockPos{x=?, y=?, z=?} broke"},
        };
        for (String[] c : cases) assertEquals(c[1], BugReport.scrub(c[0], names), c[0]);
    }

    @Test
    void scrubKeepsOrdinaryText() {
        List<String> names = List.of("ab");
        for (String s : List.of("Run /da report then /reload", "Missing draconicascension:block/rift_crystal model",
                "Feature ab is a short name, kept", "max: 5 at 12:30:45", "Version 3.1.4-unofficial-1.49"))
            assertEquals(s, BugReport.scrub(s, names));
    }

    @Test
    void scrubKeepsOneShortLine() {
        String s = BugReport.scrub("a\nb\r\tc " + "x".repeat(500), List.of());
        assertFalse(s.contains("\n"));
        assertEquals(BugReport.MAX_LINE, s.length());
        assertTrue(s.endsWith("..."));
    }

    @Test
    void logTailKeepsTheLastLinesOnly() {
        for (int i = 0; i < LogTail.SIZE + 5; i++) LogTail.add("line " + i);
        List<String> r = LogTail.recent();
        assertEquals(LogTail.SIZE, r.size());
        assertEquals("line " + (LogTail.SIZE + 4), r.get(r.size() - 1));
        assertTrue(LogTail.ours("DraconicAscension"));
        assertTrue(LogTail.ours("dev.restjack.draconicascension.rift.RiftNet"));
        assertFalse(LogTail.ours("net.minecraft.server.MinecraftServer"));
    }

    /** #550: the short version for a player who is not an op holds versions and switches, and nothing about the server. */
    @Test
    void shortVersionHasNoServerDetails() {
        BugReport.Data d = data(List.of("common: x = 5 (default 10)"), List.of("[WARN] Bad tuning packet"));
        String r = BugReport.formatShort(d.versions(), d.featuresOn(), d.featuresOff());
        List<String> lines = List.of(r.split("\n"));
        assertEquals("### Draconic Ascension report", lines.get(0));
        assertTrue(lines.contains(BugReport.SHORT_NOTE));
        for (String s : List.of("- Minecraft: 26.1.2", "- NeoForge: 26.1.2.126", "- Draconic Ascension: 1.10.0",
                "- Draconic Evolution: 3.1.4-unofficial-1.49", "- Brandon's Core: 3.2.1+26.1.2-port.7",
                "- CodeChicken Lib: 4.7.0+26.1.2-port.3", "- On: riftVault, sensor", "- Off: wardCrystal"))
            assertTrue(lines.contains(s), "line " + s + " in\n" + r);
        for (String s : List.of("Config changed", "warnings and errors**", "Side:", "Other mods:", "default 10", "[WARN]", "Bad tuning"))
            assertFalse(r.contains(s), s + " is not in the short version:\n" + r);
    }
}
