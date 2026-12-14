package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** #508: the shared hand rule: only a slot change or a different item plays the re-equip animation. */
class SteadyHandRuleTest {
    private final Object gauntlet = new Object();
    private final Object lance = new Object();

    @Test
    void dataOnlyChangeKeepsStill() {
        assertFalse(SteadyHandRule.reequip(gauntlet, gauntlet, false));
    }

    @Test
    void differentItemReequips() {
        assertTrue(SteadyHandRule.reequip(gauntlet, lance, false));
    }

    @Test
    void slotChangeReequips() {
        assertTrue(SteadyHandRule.reequip(gauntlet, gauntlet, true));
        assertTrue(SteadyHandRule.reequip(gauntlet, lance, true));
    }
}
