package dev.restjack.draconicascension.spawner;

import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #227: the Soul Spawner's states and waiting reasons, the redstone table, and the light hold. */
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

    /** Every state has its words in the lang file. */
    @Test
    void everyStateHasWords() throws Exception {
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        for (SpawnerStatus s : SpawnerStatus.values()) assertTrue(lang.contains("\"" + s.key() + "\""), s.key());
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
}
