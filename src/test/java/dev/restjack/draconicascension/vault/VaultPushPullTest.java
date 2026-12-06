package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Run 2g: the Push / Pull card's setup and power numbers (the Rift Magnet's, from the config). */
class VaultPushPullTest {
    @Test
    void hereOnlyOrEveryVault() {
        VaultPushPull.Setup s = VaultPushPull.Setup.DEFAULT;
        assertFalse(s.everyVault(), "Here only by default");
        assertFalse(VaultPushPull.works(s, "a"), "not set up at a vault yet");
        s = s.withHere("a");
        assertTrue(VaultPushPull.works(s, "a"));
        assertFalse(VaultPushPull.works(s, "b"));
        VaultPushPull.Setup every = s.withEveryVault(true, "b");
        assertTrue(VaultPushPull.works(every, "b"));
        assertEquals("b", every.withEveryVault(false, "b").here(), "back to Here only: the vault it was set at");
        assertEquals(VaultPushPull.CABLE, s.withPower(VaultPushPull.CABLE).power());
        assertEquals(VaultPushPull.RIFT, s.withPower(7).power(), "a bad value reads as Rift");
        UUID c = UUID.randomUUID();
        assertEquals(c, s.withChannel(c).channel());
    }

    @Test
    void powerNumbers() {
        VaultConfig.PushPull d = VaultConfig.PushPull.DEFAULT;
        assertEquals(256, d.upkeep());
        assertEquals(200, d.perItem());
        assertEquals(64, d.perSide());
        assertEquals(10, d.interval());
        assertEquals(1_000_000, d.store());
        long up = VaultPushPull.roundUpkeep(d.upkeep(), d.interval());
        assertEquals(2560, up, "256 OP/t for a 10 tick round");
        assertEquals(0, VaultPushPull.affordable(2559, up, 200, 64), "no power: stops and waits");
        assertEquals(64, VaultPushPull.affordable(1_000_000, up, 200, 64));
        assertEquals(5, VaultPushPull.affordable(up + 1000, up, 200, 64));
        assertEquals(0, VaultPushPull.cost(up, 200, 0), "upkeep only while it moves items");
        assertEquals(up + 64 * 200, VaultPushPull.cost(up, 200, 64));
    }
}
