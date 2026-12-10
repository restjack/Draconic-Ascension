package dev.restjack.draconicascension.export;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #282: {@link ExportPin} holds a setting for one frame and always puts the live value back; export frames only. */
class ExportPinTest {
    private String value = "live";

    private ExportPin<String> pin() {
        return new ExportPin<>(() -> value, v -> value = v);
    }

    @Test
    void holdThenReleasePutsTheLiveValueBack() {
        ExportPin<String> p = pin();
        assertFalse(p.held());
        p.hold("fixed");
        assertTrue(p.held());
        assertEquals("fixed", value);
        p.release();
        assertFalse(p.held());
        assertEquals("live", value);
    }

    @Test
    void aMissedReleaseNeverSavesTheFixedValueAsLive() {
        ExportPin<String> p = pin();
        p.hold("fixed");
        p.hold("fixed"); // the frame failed before its release
        p.release();
        assertEquals("live", value);
    }

    @Test
    void releaseWithoutHoldChangesNothing() {
        ExportPin<String> p = pin();
        value = "changed in play";
        p.release();
        assertEquals("changed in play", value);
    }

    @Test
    void onlyShotFramesOfARunningExportPin() {
        assertTrue(ExportPin.shotFrame(true, true, false));
        assertFalse(ExportPin.shotFrame(false, true, false)); // normal play
        assertFalse(ExportPin.shotFrame(true, false, false)); // warm-up, before the first shot
        assertFalse(ExportPin.shotFrame(true, true, true)); // loading overlay: its fade needs the live clock
    }

    /** The screen export's frame hooks are gated on {@link ExportPin#shotFrame}, so normal play is never touched. */
    @Test
    void screenExportGatesItsFrameHooks() throws IOException {
        String src = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/monitor/client/ScreenExport.java"));
        assertTrue(src.contains("ExportPin.shotFrame(active, screen != null,"), "frame pin must be gated on export mode");
        assertTrue(src.contains("FRAME_TIME.release()"), "the frame pin must be released");
    }
}
