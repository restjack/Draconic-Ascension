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
        long gap = Alerts.COOLDOWN_TICKS;
        Alerts.Edge e = new Alerts.Edge();
        assertFalse(e.check(true, 0), "first check after a load only learns the state");
        assertFalse(e.check(true, 20), "still bad: no second alert");
        assertFalse(e.check(false, 40));
        assertTrue(e.check(true, 60), "turned bad again");
        assertFalse(e.check(true, 80));
        Alerts.Edge fresh = new Alerts.Edge();
        assertFalse(fresh.check(false, 0));
        assertTrue(fresh.check(true, 20));
        assertFalse(fresh.check(false, 40));
        assertFalse(fresh.check(true, 60), "#650: within 30 s of the last alert");
        assertTrue(fresh.check(true, 20 + gap), "still bad once the cool-down is over: it goes out then");
    }

    @Test
    void hoveringAtTheLevelAlertsOnce() {
        // #650: an alarm at 10%, a fill moving between 9.9% and 10.2% for minutes: one alert
        Alerts.Edge e = new Alerts.Edge();
        double[] fill = {9.9, 10.2, 9.9, 10.1, 9.8, 10.2, 9.9, 11.5};
        assertFalse(e.check(false, true, 0), "loaded at 12%");
        int alerts = 0;
        long t = 20;
        for (int round = 0; round < 20; round++)
            for (double f : fill) {
                if (e.check(f < 10, Alerts.clearAbove(f, 10, Alerts.MARGIN_PCT), t)) alerts++;
                t += 20 * 60; // a minute apart: the cool-down alone would not stop it
            }
        assertEquals(1, alerts);
        // back above 12% (the level and the margin) re-arms it
        assertFalse(e.check(false, Alerts.clearAbove(12, 10, Alerts.MARGIN_PCT), t += 20));
        assertTrue(e.check(true, false, t += Alerts.COOLDOWN_TICKS));
        assertTrue(Alerts.clearBelow(78, 80, 2));
        assertFalse(Alerts.clearBelow(79, 80, 2));
    }

    @Test
    void reactorEdgeHasMarginButNoCoolDown() {
        // #650: a reactor field alarm at 20%; it recovers to 23% (past the 2 point margin) and drops again 5 s later
        Alerts.Edge r = Alerts.Edge.reactor();
        assertEquals(0, r.cooldown());
        assertFalse(r.check(false, true, 0), "loaded at 30%");
        assertTrue(r.check(true, false, 20), "dropped to 19%");
        assertFalse(r.check(false, false, 40), "back at 21%: inside the margin, not re-armed");
        assertFalse(r.check(true, false, 60), "19% again: still one alert");
        assertFalse(r.check(false, Alerts.clearAbove(23, 20, Alerts.MARGIN_PCT), 80), "23%: past the margin");
        assertTrue(r.check(true, false, 180), "bad again 5 s later: alerts at once, no 30 s wait");
        // the same story on a plain edge (core, tank, Ward, Rift) waits out the 30 s
        Alerts.Edge c = new Alerts.Edge();
        assertEquals(Alerts.COOLDOWN_TICKS, c.cooldown());
        assertFalse(c.check(false, true, 0));
        assertTrue(c.check(true, false, 20));
        assertFalse(c.check(false, true, 80));
        assertFalse(c.check(true, false, 180), "within 30 s of the last alert");
        assertTrue(c.check(true, false, 20 + Alerts.COOLDOWN_TICKS), "goes out once the 30 s are over");
        assertEquals(0, new Alerts.Edge(-5).cooldown(), "a negative cool-down counts as none");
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
