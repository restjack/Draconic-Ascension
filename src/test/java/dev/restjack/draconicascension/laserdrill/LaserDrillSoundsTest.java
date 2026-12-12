package dev.restjack.draconicascension.laserdrill;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #420: the client option "Laser Drill sounds" (FULL / QUIET / OFF) and the combined volume: the holder's own Volume or
 * hum (#403) times the Muffler (#419) times this computer's percent ({@link LaserDrillMath#heard},
 * {@link LaserDrillMath#heardVolume}). And every drill sound goes through DA's packet, so the option reaches other
 * players' drills too.
 */
class LaserDrillSoundsTest {
    private static final Path PKG = Path.of("src/main/java/dev/restjack/draconicascension/laserdrill");

    @Test
    void theSettingAsAPercent() {
        assertEquals(30, LaserDrillMath.QUIET_PERCENT, "QUIET's default: 30%");
        assertEquals(100, LaserDrillMath.clientPercent(LaserDrillMath.HeardSounds.FULL, 30));
        assertEquals(30, LaserDrillMath.clientPercent(LaserDrillMath.HeardSounds.QUIET, 30));
        assertEquals(55, LaserDrillMath.clientPercent(LaserDrillMath.HeardSounds.QUIET, 55));
        assertEquals(100, LaserDrillMath.clientPercent(LaserDrillMath.HeardSounds.QUIET, 250), "clamped");
        assertEquals(0, LaserDrillMath.clientPercent(LaserDrillMath.HeardSounds.OFF, 30));
        assertEquals(100, LaserDrillMath.clientPercent(null, 30), "no setting: full");
    }

    @Test
    void fullChangesNothing() {
        for (int level = 0; level <= 100; level += 10) {
            assertEquals(level, LaserDrillMath.heard(level, false, 20, 100));
            assertEquals(LaserDrillMath.muffled(level, true, 20), LaserDrillMath.heard(level, true, 20, 100), "FULL: the Muffler alone");
        }
    }

    @Test
    void theThreeMultiply() {
        int quiet = LaserDrillMath.QUIET_PERCENT, muffler = LaserDrillMath.MUFFLER_PERCENT;
        assertEquals(30, LaserDrillMath.heard(100, false, muffler, quiet), "full Volume, QUIET: 30%");
        assertEquals(15, LaserDrillMath.heard(50, false, muffler, quiet), "Volume 50% x QUIET 30% = 15%");
        assertEquals(6, LaserDrillMath.heard(100, true, muffler, quiet), "Muffler 20% x QUIET 30% = 6%");
        assertEquals(4, LaserDrillMath.heard(60, true, muffler, quiet), "Volume 60% x Muffler 20% = 12%, x QUIET 30% = 3.6, rounded 4%");
        assertEquals(1, LaserDrillMath.heard(10, true, muffler, quiet), "the lowest step stays audible: 2% x 30% rounds up to 1%");
    }

    @Test
    void offAndMuteAreSilent() {
        for (int level = 0; level <= 100; level += 10) {
            assertEquals(0, LaserDrillMath.heard(level, false, 20, 0), "OFF: silent");
            assertEquals(0, LaserDrillMath.heard(level, true, 20, 0), "OFF with a Muffler: silent");
        }
        LaserDrillMath.Settings muted = LaserDrillMath.Settings.DEFAULT.with(LaserDrillMath.K_MUTE, 1);
        assertEquals(0, LaserDrillMath.heard(muted.breakLevel(), false, 20, 100), "muted stays silent at FULL");
        assertEquals(0, LaserDrillMath.heard(muted.humLevel(), true, 20, 30));
        assertEquals(0, LaserDrillMath.heard(80, true, 0, 100), "a 0% Muffler stays silent");
    }

    @Test
    void theSentVolumeOnThisComputer() {
        assertEquals(0.8F, LaserDrillMath.heardVolume(0.8F, 100), 1e-6F, "FULL: as sent");
        assertEquals(0.24F, LaserDrillMath.heardVolume(0.8F, 30), 1e-6F, "QUIET: 30% of it");
        assertEquals(0F, LaserDrillMath.heardVolume(0.8F, 0), 1e-6F, "OFF");
        assertEquals(1.4F, LaserDrillMath.heardVolume(1.4F, 120), 1e-6F, "clamped to 100%: never louder than sent");
        assertEquals(0F, LaserDrillMath.heardVolume(-1F, 100), 1e-6F);
    }

    @Test
    void theHumAsHeard() {
        LaserDrillMath.Settings s = LaserDrillMath.Settings.DEFAULT.with(LaserDrillMath.K_HUM, 50);
        float heard = LaserDrillLook.humVolume(LaserDrillMath.heard(s.humLevel(), true, 20, 30));
        assertEquals(0.4F * 0.03F, heard, 1e-6F, "hum 50%, Muffler 20%, QUIET 30%: 3% of the loudest hum");
    }

    /** The server never plays a drill sound itself: each goes through drillSound and DA's packet (other players' too). */
    @Test
    void everyDrillSoundGoesThroughDrillSound() throws IOException {
        for (String f : new String[]{"LaserDrillItem.java", "LaserDrillPing.java"}) {
            String text = Files.readString(PKG.resolve(f));
            assertFalse(text.contains("level.playSound(") || text.contains("levelEvent(null, 2001"), f + ": plays a sound past the client option");
            assertTrue(text.contains("drillSound("), f + ": uses drillSound");
        }
        String item = Files.readString(PKG.resolve("LaserDrillItem.java"));
        assertEquals(1, item.split("new ClientboundSoundPacket\\(", -1).length - 1, "vanilla's packet only as the fallback in drillSound");
        String hum = Files.readString(PKG.resolve("client/DrillHum.java")), beams = Files.readString(PKG.resolve("client/DrillBeams.java"));
        assertTrue(hum.contains("drillSoundPercent()") && beams.contains("drillSoundPercent()"), "the hum follows the client option");
    }
}
