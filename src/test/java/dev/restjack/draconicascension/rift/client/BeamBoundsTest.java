package dev.restjack.draconicascension.rift.client;

import dev.restjack.draconicascension.quarry.QuarrySwarm;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * #598: a beam batch's view box holds every beam where it is, not the batch's stand-in tile at the world's origin.
 * Draconic 1.47 skips effects whose box is out of view, and the batch's own box sat at the origin, so the Quarry swarm,
 * the Quarry Crystal's edges and the other batched beams only drew while the origin was on screen.
 */
class BeamBoundsTest {
    @Test
    void holdsEveryHeadsBeamsFarFromTheOrigin() {
        BeamBounds box = new BeamBounds();
        box.reset();
        // a quarry far out: the crystal over the controller and three heads' lasers down onto their blocks
        double[][] beams = {
                {5000.5, 80, -3000.5, 5010, 72, -2990},
                {5000.5, 80, -3000.5, 4990, 70, -3012},
                {5000.5, 80, -3000.5, 5015, 65, -3005},
        };
        for (double[] b : beams) {
            box.add(b[0], b[1], b[2]);
            box.add(b[3], b[4], b[5]);
        }
        for (double[] b : beams) {
            assertTrue(box.holds(b[0], b[1], b[2]));
            assertTrue(box.holds(b[3], b[4], b[5]));
        }
        assertFalse(box.holds(0.5, 0.5, 0.5), "the stand-in tile's spot is not what decides whether the batch shows");
    }

    /**
     * The owner's case: the crystal and arcs showed only while the chunk being mined was on screen. With the beams of the
     * crystal's edges, every head's link arc and lasers in one batch, the box holds the crystal over the controller, every
     * arc point and every mined block, so turning away from the chunk while the crystal is on screen keeps it drawn.
     */
    @Test
    void holdsTheCrystalEveryArcAndEveryHeadOfASwarm() {
        BeamBounds box = new BeamBounds();
        double[] home = {-7000.5, 70 + 3.5, 2200.5};
        double[][] heads = {{-6950, 40, 2260}, {-6990, 12, 2180}, {-7040, 60, 2230}};
        // the crystal's edges: a few beams round its middle
        double s = QuarrySwarm.CRYSTAL_SIZE;
        box.add(home[0], home[1] - s, home[2]);
        box.add(home[0], home[1] + s, home[2]);
        for (double[] head : heads) {
            double[] hover = {head[0], head[1] + QuarrySwarm.HOVER, head[2]};
            double[][] arc = QuarrySwarm.arc(home, hover, QuarrySwarm.ARC_FULL);
            for (int i = 0; i + 1 < arc.length; i++) {
                box.add(arc[i][0], arc[i][1], arc[i][2]);
                box.add(arc[i + 1][0], arc[i + 1][1], arc[i + 1][2]);
            }
            box.add(hover[0], hover[1], hover[2]); // the laser down onto the block
            box.add(head[0], head[1], head[2]);
        }
        assertTrue(box.holds(home[0], home[1], home[2]), "the crystal over the controller");
        for (double[] head : heads) {
            assertTrue(box.holds(head[0], head[1], head[2]), "every mined block");
            double[] hover = {head[0], head[1] + QuarrySwarm.HOVER, head[2]};
            for (double[] pt : QuarrySwarm.arc(home, hover, QuarrySwarm.ARC_FULL)) assertTrue(box.holds(pt[0], pt[1], pt[2]), "every arc point");
        }
    }

    @Test
    void endsGivenEitherWayRoundAndGrownByTheMargin() {
        BeamBounds box = new BeamBounds();
        box.add(10, 20, 30);
        box.add(-10, 5, 40);
        assertTrue(box.holds(-10 - BeamBounds.MARGIN, 5 - BeamBounds.MARGIN, 30 - BeamBounds.MARGIN));
        assertTrue(box.holds(10 + BeamBounds.MARGIN, 20 + BeamBounds.MARGIN, 40 + BeamBounds.MARGIN));
        assertFalse(box.holds(12, 20, 35));
    }

    @Test
    void resetForgetsLastFramesBeams() {
        BeamBounds box = new BeamBounds();
        assertTrue(box.empty());
        box.add(100, 64, 100);
        assertFalse(box.empty());
        box.reset();
        assertTrue(box.empty());
        assertFalse(box.holds(100, 64, 100));
        box.add(-50, 10, -50);
        assertTrue(box.holds(-50, 10, -50));
        assertFalse(box.holds(100, 64, 100), "a beam from last frame does not stretch this frame's box");
    }

    /**
     * The batch must answer Draconic's view check itself, with every live beam's ends. Checked in the source: the test
     * run has no Draconic classes, and DA compiles against Draconic 1.45, which has no cullBox (so no @Override).
     */
    @Test
    void batchAnswersDraconicsViewCheckWithItsBeams() throws IOException {
        String src = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/rift/client/RiftBeamBatch.java"));
        int at = src.indexOf("public AABB cullBox()");
        assertTrue(at > 0, "RiftBeamBatch.cullBox() is missing: Draconic 1.47 culls the batch at the world's origin");
        String body = src.substring(at, src.indexOf("\n    }", at));
        assertTrue(body.contains("addEnds(bounds)"), "cullBox must take in every live beam's ends");
        assertFalse(src.contains("@Override\n    public AABB cullBox()"), "no @Override: DA compiles against Draconic 1.45");
    }
}
