package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static dev.restjack.draconicascension.ui.Alerts.Channel.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * #123: the shared alert model. The saved bits are the Core Monitor's (chat 1, toast 2, sound 4, team 8), so old saves
 * keep their switches; an alert fires once when its condition turns bad and never on the first check after a load;
 * every word is in the lang file.
 */
class AlertsTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");

    @Test
    void savedBitsAreTheCoreMonitors() {
        assertEquals(1, CHAT.bit);
        assertEquals(2, TOAST.bit);
        assertEquals(4, SOUND.bit);
        assertEquals(8, TEAM.bit);
        assertEquals(CHAT.bit | TOAST.bit, Alerts.DEFAULT);
        assertEquals(0, Alerts.NEW_BLOCK, "a new block sends nothing until the owner turns a way on (#111)");
        assertEquals(15, Alerts.load(15 | 64));
    }

    @Test
    void toggleAndAny() {
        int bits = Alerts.toggle(0, SOUND);
        assertTrue(Alerts.on(bits, SOUND));
        assertTrue(Alerts.any(bits));
        assertFalse(Alerts.on(Alerts.toggle(bits, SOUND), SOUND));
        assertFalse(Alerts.any(TEAM.bit), "Team alone shows nothing");
        assertTrue(Alerts.toTeam(TEAM.bit | CHAT.bit));
        assertEquals(List.of(CHAT, SOUND), Alerts.ways(CHAT.bit | SOUND.bit | TEAM.bit));
    }

    @Test
    void edgeFiresOnceWhenItTurnsBad() {
        Alerts.Edge e = new Alerts.Edge();
        assertFalse(e.check(true), "first check after a load only learns the state");
        assertFalse(e.check(true), "still bad: no second alert");
        assertFalse(e.check(false));
        assertTrue(e.check(true), "turned bad again");
        assertFalse(e.check(true));
        Alerts.Edge fresh = new Alerts.Edge();
        assertFalse(fresh.check(false));
        assertTrue(fresh.check(true));
    }

    @Test
    void wordsAreInTheLangFile() throws IOException, IllegalAccessException {
        String lang = Files.readString(LANG);
        for (Alerts.Channel c : Alerts.Channel.values()) {
            assertTrue(lang.contains("\"" + c.key() + "\""), c.key());
            assertTrue(lang.contains("\"" + c.info() + "\""), c.info());
        }
        for (Field f : Alerts.class.getFields()) {
            if (f.getType() == String.class && Modifier.isStatic(f.getModifiers())) {
                String k = (String) f.get(null);
                assertTrue(lang.contains("\"" + k + "\""), f.getName() + " = " + k);
            }
        }
    }
}
