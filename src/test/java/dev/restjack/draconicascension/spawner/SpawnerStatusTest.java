package dev.restjack.draconicascension.spawner;

import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #227: the Soul Spawner's states and waiting reasons, the redstone table, and the light hold. #314: the player's mob
 * cap (bounds, old saves, what is saved) and the guide's status table (the screen's words and colours).
 */
class SpawnerStatusTest {

    /** Codes are synced (and sent to Jade): they never move. New reasons go at the end. */
    @Test
    void codesStayPut() {
        String[] ids = {"no_soul", "running", "no_power", "off", "disabled", "capped", "blocked", "no_player", "light", "no_room"};
        assertEquals(ids.length, SpawnerStatus.values().length);
        for (int i = 0; i < ids.length; i++) {
            assertEquals(ids[i], SpawnerStatus.of(i).id, "code " + i);
            assertEquals(i, SpawnerStatus.of(i).code);
        }
        assertEquals(SpawnerStatus.NO_SOUL, SpawnerStatus.of(-1));
        assertEquals(SpawnerStatus.NO_SOUL, SpawnerStatus.of(99));
        assertEquals(SpawnerLogic.ST_NO_ROOM, SpawnerStatus.NO_ROOM.code);
        assertEquals("light", SpawnerLogic.stateKey(SpawnerLogic.ST_LIGHT));
    }

    @Test
    void statesAndRetries() {
        assertEquals(StatusState.WORKING, SpawnerLogic.statusState(SpawnerLogic.ST_RUNNING));
        for (SpawnerStatus s : new SpawnerStatus[]{SpawnerStatus.NO_SOUL, SpawnerStatus.CAPPED, SpawnerStatus.NO_PLAYER, SpawnerStatus.LIGHT, SpawnerStatus.NO_ROOM})
            assertEquals(StatusState.WAITING, s.state, s.id);
        for (SpawnerStatus s : new SpawnerStatus[]{SpawnerStatus.NO_POWER, SpawnerStatus.OFF, SpawnerStatus.DISABLED, SpawnerStatus.BLOCKED})
            assertEquals(StatusState.STOPPED, s.state, s.id);
        // the reasons found while spawning stay on show during the retry wait; gate reasons and running do not
        assertTrue(SpawnerStatus.CAPPED.retry && SpawnerStatus.NO_POWER.retry && SpawnerStatus.LIGHT.retry && SpawnerStatus.NO_ROOM.retry);
        assertFalse(SpawnerStatus.RUNNING.retry || SpawnerStatus.OFF.retry || SpawnerStatus.BLOCKED.retry || SpawnerStatus.NO_SOUL.retry);
    }

    /** Every state has its words in the lang file; #498: OFF has none, its line is the Control panel's words. */
    @Test
    void everyStateHasWords() throws Exception {
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        for (SpawnerStatus s : SpawnerStatus.values()) {
            if (s == SpawnerStatus.OFF) continue;
            assertTrue(lang.contains("\"" + s.key() + "\""), s.key());
        }
        assertFalse(lang.contains("\"" + SpawnerStatus.OFF.key() + "\""), "#498: the old Control stop words are gone");
    }

    /** Three modes on the shared codes; a saved Always off (3) or a broken value loads as Always on. */
    @Test
    void redstoneTable() {
        RedstoneControl c = SpawnerLogic.REDSTONE;
        assertEquals(3, c.size());
        assertEquals(RedstoneControl.Mode.ALWAYS_ON, c.mode(0));
        assertEquals(RedstoneControl.Mode.WITH_SIGNAL, c.mode(1));
        assertEquals(RedstoneControl.Mode.WITHOUT_SIGNAL, c.mode(2));
        assertEquals(0, c.load(3));
        assertEquals(0, c.load(-5));
        assertEquals(1, c.step(0, 1));
        assertEquals(2, c.step(0, -1));
        assertTrue(c.runs(0, true) && c.runs(0, false));
        assertTrue(c.runs(1, true) && !c.runs(1, false));
        assertTrue(!c.runs(2, true) && c.runs(2, false));
    }

    /** The light stays on ACTIVE_HOLD ticks after the last running tick, then goes out. */
    @Test
    void lightHold() {
        long never = Long.MIN_VALUE;
        assertTrue(SpawnerLogic.lit(true, never, 100));
        assertFalse(SpawnerLogic.lit(false, never, 100));
        assertTrue(SpawnerLogic.lit(false, 100, 100 + SpawnerLogic.ACTIVE_HOLD - 1));
        assertFalse(SpawnerLogic.lit(false, 100, 100 + SpawnerLogic.ACTIVE_HOLD));
        assertEquals(40, SpawnerLogic.ACTIVE_HOLD);
    }

    /** #314: no setting (an old save) is the config's cap; a setting is 1 .. the config's cap; a lower config wins. */
    @Test
    void capBounds() {
        assertEquals(36, SpawnerLogic.capFor(0, 36), "old save: the config's cap");
        assertEquals(36, SpawnerLogic.capFor(-3, 36));
        assertEquals(10, SpawnerLogic.capFor(10, 36));
        assertEquals(36, SpawnerLogic.capFor(50, 36), "the config lowered below the setting");
        assertEquals(1, SpawnerLogic.capFor(0, 0), "a broken config still caps at 1");
        // saved: clamped; the top saves as 0 ("follow the config")
        assertEquals(10, SpawnerLogic.storeCap(10, 36));
        assertEquals(1, SpawnerLogic.storeCap(-4, 36));
        assertEquals(0, SpawnerLogic.storeCap(36, 36));
        assertEquals(0, SpawnerLogic.storeCap(999, 36));
        assertEquals(1, SpawnerLogic.storeCap(1, 36));
    }

    /**
     * #314: the guide's status table says every status line the screen and Jade show, in the lang's own words, with
     * its colour (green working, amber waiting, red stopped). #313: "No player in range" is set now, so listed too.
     */
    @Test
    void guideListsTheScreensStatusLines() throws Exception {
        var lang = com.google.gson.JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json")))
                .getAsJsonObject();
        String guide = Files.readString(Path.of("src/main/resources/assets/draconicevolution/guides/draconicevolution/guide/machines/soul_spawner_tiers.md"));
        for (SpawnerStatus s : SpawnerStatus.values()) {
            if (s == SpawnerStatus.OFF) { // #494: a Control stop shows the Control panel's words (SpawnerLogic.lineKey), amber
                assertTrue(guide.contains("| " + lang.get("ui.draconicascension.control.idle.needs_signal").getAsString() + " or (needs no signal) | amber |"),
                        "guide row for a Control stop");
                continue;
            }
            String words = lang.get(s.key()).getAsString();
            String colour = switch (s.state) {
                case WORKING -> "green";
                case WAITING -> "amber";
                case STOPPED -> "red";
            };
            assertTrue(guide.contains("| " + words + " | " + colour + " |"), "guide row for " + s.id + ": " + words + " / " + colour);
        }
    }
}
