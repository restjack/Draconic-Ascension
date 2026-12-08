package dev.restjack.draconicascension.client;

import dev.restjack.draconicascension.client.StatusGlow.Glow;
import dev.restjack.draconicascension.solar.SolarLogic;
import dev.restjack.draconicascension.ward.WardLogic;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #97: each crystal's state to its core glow (steady running, amber pulse on low power, none when off), and the glow's look. */
class StatusGlowTest {
    @Test
    void wardRunsSteadyPulsesWhenLowAndIsDarkWhenDownOrOff() {
        assertEquals(Glow.STEADY, StatusGlow.ward(WardLogic.RUN));
        assertEquals(Glow.LOW, StatusGlow.ward(WardLogic.LOW));
        assertEquals(Glow.NONE, StatusGlow.ward(WardLogic.DOWN));
        assertEquals(Glow.NONE, StatusGlow.ward(WardLogic.OFF));
    }

    @Test
    void fieldFollowsItsStatusLine() {
        assertEquals(Glow.STEADY, StatusGlow.field(false, false, true));
        assertEquals(Glow.STEADY, StatusGlow.field(false, false, false), "power left in the buffer: still running");
        assertEquals(Glow.LOW, StatusGlow.field(false, true, true), "buffer empty with a link: waits for power");
        assertEquals(Glow.NONE, StatusGlow.field(false, true, false), "buffer empty, no link: stopped");
        assertEquals(Glow.NONE, StatusGlow.field(true, false, true), "redstone stop wins");
        assertEquals(Glow.NONE, StatusGlow.field(true, true, true));
    }

    @Test
    void solarGlowsWhileItMakesPowerAndNeverWarns() {
        for (int st : new int[]{SolarLogic.RUN, SolarLogic.NIGHT, SolarLogic.DARK}) assertEquals(Glow.STEADY, StatusGlow.solar(st), "status " + st);
        for (int st : new int[]{SolarLogic.IDLE, SolarLogic.NO_SKY, SolarLogic.WRONG_DIM, SolarLogic.REDSTONE})
            assertEquals(Glow.NONE, StatusGlow.solar(st), "status " + st);
        for (int st = 0; st < SolarLogic.STATUS_KEYS.length; st++) assertNotEquals(Glow.LOW, StatusGlow.solar(st));
    }

    @Test
    void riftShowsOnlineStarvedAndOffline() {
        assertEquals(Glow.STEADY, StatusGlow.rift(true, "running"));
        assertEquals(Glow.STEADY, StatusGlow.rift(true, "rate_limit"));
        assertEquals(Glow.STEADY, StatusGlow.rift(true, "outputs_full"));
        assertEquals(Glow.LOW, StatusGlow.rift(true, "no_power"));
        assertEquals(Glow.LOW, StatusGlow.rift(true, "empty"));
        assertEquals(Glow.LOW, StatusGlow.rift(true, "no_input"));
        assertEquals(Glow.NONE, StatusGlow.rift(true, "forbidden"));
        for (String st : new String[]{"no_channel", "channel_gone", "no_access", "disabled", "redstone"})
            assertEquals(Glow.NONE, StatusGlow.rift(false, st), st);
        assertEquals(Glow.STEADY, StatusGlow.rift(false, "void"), "the Void always runs");
        assertEquals(Glow.STEADY, StatusGlow.rift(true, null));
    }

    @Test
    void monitorAndWeaveGlowWhenInUse() {
        assertEquals(Glow.STEADY, StatusGlow.monitor(true));
        assertEquals(Glow.NONE, StatusGlow.monitor(false));
        assertEquals(Glow.STEADY, StatusGlow.weave(true));
        assertEquals(Glow.NONE, StatusGlow.weave(false));
    }

    @Test
    void pedestalFillingSteadyLowAmberNotLinkedDark() { // #167
        assertEquals(Glow.STEADY, StatusGlow.pedestal(dev.restjack.draconicascension.pedestal.PedestalLogic.FILLING));
        assertEquals(Glow.LOW, StatusGlow.pedestal(dev.restjack.draconicascension.pedestal.PedestalLogic.LOW));
        assertEquals(Glow.NONE, StatusGlow.pedestal(dev.restjack.draconicascension.pedestal.PedestalLogic.NOT_LINKED));
    }

    @Test
    void noneDrawsNothingSteadyHoldsLowPulses() {
        for (float t = 0; t < 5; t += 0.05F) {
            assertEquals(0, StatusGlow.argb(Glow.NONE, 0xFF0000, t));
            assertEquals(StatusGlow.STEADY_ALPHA, StatusGlow.alpha(Glow.STEADY, t));
            float a = StatusGlow.alpha(Glow.LOW, t);
            assertTrue(a >= StatusGlow.LOW_MIN - 1e-4F && a <= StatusGlow.LOW_MAX + 1e-4F, "t " + t);
            assertNotEquals(0, StatusGlow.argb(Glow.LOW, 0xFF0000, t), "low never fades out completely");
        }
        float quarter = StatusGlow.PULSE_SECONDS / 4;
        assertEquals(StatusGlow.LOW_MAX, StatusGlow.alpha(Glow.LOW, quarter), 1e-4F);
        assertEquals(StatusGlow.LOW_MIN, StatusGlow.alpha(Glow.LOW, 3 * quarter), 1e-4F);
    }

    @Test
    void lowIsAmberWhateverTheTierAndSteadyIsALightTintOfIt() {
        assertEquals(StatusGlow.AMBER, StatusGlow.rgb(Glow.LOW, 0x00CCFF));
        assertEquals(StatusGlow.AMBER, StatusGlow.rgb(Glow.LOW, 0xFF1F1F));
        assertEquals(0x80E6FF, StatusGlow.rgb(Glow.STEADY, 0x00CCFF));
        assertEquals(0, StatusGlow.rgb(Glow.NONE, 0x00CCFF));
        int argb = StatusGlow.argb(Glow.STEADY, 0x00CCFF, 0);
        assertEquals(0x80E6FF, argb & 0xFFFFFF);
        assertEquals(Math.round(StatusGlow.STEADY_ALPHA * 255), argb >>> 24);
    }

    @Test
    void packClampsShaderColours() {
        assertEquals(0xFF0000, StatusGlow.pack(1.4F, -0.2F, 0F));
        assertEquals(0x808080, StatusGlow.pack(0.5F, 0.5F, 0.5F));
    }
}
