package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.catalyst.CatalystLogic;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.rift.RiftLogic;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static dev.restjack.draconicascension.ui.RedstoneOutput.OFF;
import static org.junit.jupiter.api.Assertions.*;

/**
 * #148: the blocks moved onto the shared redstone output keep what their saved numbers mean. Crystal Network Monitor:
 * 0 Off, 1 On below 20% charge, 2 On while there are warnings (as since #113). Rift Meter alarm: the old boolean
 * {@code rso} (true = On while the alarm rings, the default). Portal Pedestal: nothing to set. Words are in the lang file.
 */
class RedstoneOutputBlocksTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");

    @Test
    void catalystKeepsItsSavedInts() {
        RedstoneOutput t = CatalystLogic.OUTPUT;
        assertEquals(List.of(OFF, CatalystLogic.ON_LOW, CatalystLogic.ON_WARNINGS), t.options());
        assertEquals(CatalystLogic.RS_OFF, t.code(OFF));
        assertEquals(CatalystLogic.RS_LOW, t.code(CatalystLogic.ON_LOW));
        assertEquals(CatalystLogic.RS_ALERT, t.code(CatalystLogic.ON_WARNINGS));
        assertEquals(CatalystLogic.RS_MODES, t.size());
        // a broken save loads as Off (it used to wrap around: 3 read as Off, 4 as On below 20%)
        assertEquals(CatalystLogic.RS_OFF, t.load(4));
        assertEquals(CatalystLogic.RS_OFF, t.load(-1));
        assertEquals(CatalystLogic.RS_LOW, t.load(CatalystLogic.RS_LOW));
        assertEquals(CatalystLogic.RS_ALERT, t.step(CatalystLogic.RS_OFF, -1));
    }

    @Test
    void catalystSignalFollowsTheTable() {
        JsonObject low = JsonParser.parseString("""
                {"n":[{"k":"cat","p":[0,0,0],"e":0,"m":1,"links":1},
                      {"k":"relay","p":[1,0,0],"tier":1,"e":100,"m":1000}],
                 "l":[[0,1,0]],"mach":[]}""").getAsJsonObject();
        assertTrue(CatalystLogic.signal(CatalystLogic.RS_LOW, low));
        assertFalse(CatalystLogic.signal(CatalystLogic.RS_OFF, low));
        assertFalse(CatalystLogic.signal(99, low), "a broken value is Off");
    }

    @Test
    void riftAlarmKeepsItsBoolean() {
        assertEquals(List.of(OFF, RiftLogic.ON_WHILE_RINGING), RiftLogic.ALARM_OUTPUT.options());
        assertEquals(1, RiftLogic.alarmOutput(true));
        assertEquals(0, RiftLogic.alarmOutput(false));
        assertTrue(RiftLogic.alarmOutputSaved(1));
        assertFalse(RiftLogic.alarmOutputSaved(0));
        for (boolean b : new boolean[]{true, false}) assertEquals(b, RiftLogic.alarmOutputSaved(RiftLogic.alarmOutput(b)));
        // two options: next and back both flip it, like the old toggle
        assertEquals(0, RiftLogic.ALARM_OUTPUT.step(1, 1));
        assertEquals(0, RiftLogic.ALARM_OUTPUT.step(1, -1));
        assertEquals(15, RiftLogic.alarmSignal(1, true));
        assertEquals(0, RiftLogic.alarmSignal(1, false));
        assertEquals(0, RiftLogic.alarmSignal(0, true));
    }

    @Test
    void pedestalGivesItsOneOutput() {
        assertEquals(1, PedestalLogic.OUTPUT.code(PedestalLogic.OUTPUT_NOW));
        assertEquals(15, PedestalLogic.redstone(true, false));
        assertEquals(15, PedestalLogic.redstone(false, true));
        assertEquals(0, PedestalLogic.redstone(false, false));
    }

    @Test
    void wordsAreInTheLangFile() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (RedstoneOutput t : List.of(CatalystLogic.OUTPUT, RiftLogic.ALARM_OUTPUT, PedestalLogic.OUTPUT))
            for (RedstoneOutput.Option o : t.options()) {
                assertTrue(lang.has(o.key()), o.key());
                assertTrue(lang.has(o.info()), o.info());
                assertTrue(lang.get(o.key()).getAsString().startsWith(o == OFF ? "Off" : "On "), o.key());
            }
        // the Crystal Network Monitor's word names its limit
        assertTrue(lang.get(CatalystLogic.ON_LOW.key()).getAsString().contains(CatalystLogic.LOW_PERCENT + "%%"));
    }
}
