package dev.restjack.draconicascension.laserdrill;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

/**
 * #423: which shape the Laser Drill's look stops on ({@link LaserDrillMath#aimShape}). {@code LaserDrillAim} turns it
 * into the game's {@code ClipContext.Block}; the GameTests {@code laser_aim_shears_plants} and
 * {@code laser_aim_stone_unchanged} check that in a world.
 */
class LaserDrillAimTest {
    @Test
    void shearsOnAimsByOutline() {
        assertEquals(LaserDrillMath.AimShape.OUTLINE, LaserDrillMath.aimShape(true), "Shears on: cobwebs, vines and grass stop the beam");
    }

    @Test
    void shearsOffAimsByCollisionBox() {
        assertEquals(LaserDrillMath.AimShape.COLLIDER, LaserDrillMath.aimShape(false), "Shears off: as before, grass in front of stone is passed through");
    }

    @Test
    void fluidsAreNeverHit() {
        assertFalse(LaserDrillMath.AIM_HITS_FLUIDS, "water and lava are passed through, Shears or not");
    }
}
