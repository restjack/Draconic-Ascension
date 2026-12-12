package dev.restjack.draconicascension.lance.client;

import codechicken.lib.vec.Vector3;
import dev.restjack.draconicascension.lance.LanceNet;
import dev.restjack.draconicascension.rift.client.RiftBeamFX;
import dev.restjack.draconicascension.ui.TierColours;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Chaos Lance beams on the client (#374): each {@link LanceNet.Shot} becomes one Rift beam ({@link RiftBeamFX#free},
 * the same crossed quads, scrolling texture, glowing ends and additive blend as the Rift Crystal's beams) in the tier
 * colour. It flashes at full width and fades out over {@link #LIFE} ticks. A few beams at most at a time (one shot a
 * second per player); all are dropped when the level changes.
 */
public final class LanceBeams {
    private LanceBeams() {}

    /** Ticks a beam shows, fading from full to nothing. */
    static final int LIFE = 8;
    /** Beam half-width at full power (a crystal's link beam is 0.03, its sky beam 0.06). */
    static final float WIDTH = 0.08F;

    private record Beam(RiftBeamFX<BeamAnchor> fx, Vector3 from, Vector3 to, int rgb, int[] left) {}

    private static final List<Beam> BEAMS = new ArrayList<>();
    private static BeamAnchor anchor;
    private static ClientLevel anchorLevel;

    static void add(LanceNet.Shot s) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        if (anchor == null || anchorLevel != level) {
            clear();
            anchor = new BeamAnchor();
            anchorLevel = level;
        }
        Beam b = new Beam(RiftBeamFX.free(level, anchor), new Vector3(s.fx(), s.fy(), s.fz()), new Vector3(s.tx(), s.ty(), s.tz()),
                TierColours.rgb(s.tier()), new int[]{LIFE});
        b.fx().aim(b.from(), b.to(), b.rgb(), WIDTH, 1F);
        BEAMS.add(b);
    }

    static void tick() {
        if (BEAMS.isEmpty()) return;
        if (Minecraft.getInstance().level != anchorLevel) {
            clear();
            return;
        }
        for (Iterator<Beam> it = BEAMS.iterator(); it.hasNext(); ) {
            Beam b = it.next();
            if (--b.left()[0] <= 0 || !b.fx().isAlive()) {
                b.fx().remove();
                it.remove();
                continue;
            }
            b.fx().aim(b.from(), b.to(), b.rgb(), WIDTH, (float) b.left()[0] / LIFE);
        }
    }

    /**
     * Dev tool (#382, the per-kind FPS bench): fires one beam per entry {from x, y, z, to x, y, z, tier} whenever the
     * last ones have faded, so the bench holds that many beams on screen. Normal play never calls it.
     */
    public static void benchHold(List<double[]> beams) {
        if (!BEAMS.isEmpty()) return;
        for (double[] b : beams) add(new LanceNet.Shot(b[0], b[1], b[2], b[3], b[4], b[5], (int) b[6]));
    }

    /** Drops every beam (level change, logout). */
    public static void clear() {
        BEAMS.forEach(b -> b.fx().remove());
        BEAMS.clear();
        anchor = null;
        anchorLevel = null;
    }
}
