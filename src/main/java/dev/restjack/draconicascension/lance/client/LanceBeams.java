package dev.restjack.draconicascension.lance.client;

import codechicken.lib.vec.Vector3;
import dev.restjack.draconicascension.lance.LanceMath;
import dev.restjack.draconicascension.lance.LanceNet;
import dev.restjack.draconicascension.rift.client.RiftBeamBatch;
import dev.restjack.draconicascension.rift.client.RiftBeamFX;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Chaos Lance beams on the client (#374): each {@link LanceNet.Shot} becomes one Rift beam ({@link RiftBeamFX#free},
 * the same crossed quads, scrolling texture, glowing ends and additive blend as the Rift Crystal's beams) in the tier
 * colour (#503: the Creative pink for the Creative lance). It flashes at full width and fades out over {@link #LIFE} ticks. A few
 * beams at most at a time (one shot a second per player); all are dropped when the level changes.
 * <p>
 * #427: all the beams of a level are drawn as one DE effect ({@link RiftBeamBatch}), not one effect each: DE's
 * renderer does costly per-effect work every frame, which made the 1% low frames slow with many beams.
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
    private static RiftBeamBatch<BeamAnchor> batch;
    private static ClientLevel anchorLevel;

    static void add(LanceNet.Shot s) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        if (anchor == null || anchorLevel != level) {
            clear();
            anchor = new BeamAnchor();
            anchorLevel = level;
        }
        if (batch == null || !batch.isAlive()) batch = RiftBeamBatch.create(level, anchor);
        Beam b = new Beam(batch.beam(), new Vector3(s.fx(), s.fy(), s.fz()), new Vector3(s.tx(), s.ty(), s.tz()),
                LanceMath.beamRgb(s.tier()), new int[]{LIFE}); // the tier colour; the Creative pink for the Creative lance (#503)
        b.fx().aim(b.from(), b.to(), b.rgb(), WIDTH, 1F);
        BEAMS.add(b);
    }

    static void tick() {
        if (BEAMS.isEmpty()) return;
        if (Minecraft.getInstance().level != anchorLevel || batch == null || !batch.isAlive()) {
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
        if (BEAMS.isEmpty()) endBatch(); // #427: no empty effect left for DE to walk every frame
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
        endBatch();
        anchor = null;
        anchorLevel = null;
    }

    private static void endBatch() {
        if (batch != null) batch.remove();
        batch = null;
    }
}
