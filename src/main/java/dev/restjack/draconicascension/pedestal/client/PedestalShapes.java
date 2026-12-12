package dev.restjack.draconicascension.pedestal.client;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.rift.client.ShapeExport;
import net.minecraft.client.renderer.MultiBufferSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Shape export source (see {@link ShapeExport}): the Portal Pedestal's moving parts (job 14: orb, claw tips and
 * beams, gauge bar, floor ring and spot markers; all DA, may go on the public site; the decorative Dislocator item and
 * the halo use Draconic's art and are left out). Every tier filling and idle with its default circle, plus the Draconic
 * one with a portal open. #429: the idle ones show the simpler idle look ({@code PedestalLook}: the floor ring's thin
 * line only), the open one the full look. Then one Riftglass portal pane per tier, loading (the swirl, no picture). The clock is the frame.
 */
public final class PedestalShapes {
    private PedestalShapes() {}

    private static final String[] TIERS = PedestalLogic.TIER_NAMES;

    public static List<ShapeExport.Source> sources() {
        List<ShapeExport.Source> list = new ArrayList<>();
        for (int t = 0; t < TIERS.length; t++) list.add(new Pedestal("dislocator_pedestal_" + TIERS[t], t, false));
        list.add(new Pedestal("dislocator_pedestal_draconic_active", 2, true));
        for (int t = 0; t < TIERS.length; t++) list.add(new Pane("dislocator_pedestal_portal_" + TIERS[t], t));
        return list;
    }

    private record Pedestal(String name, int tier, boolean active) implements ShapeExport.Source {
        @Override
        public void head(JsonObject meta) {
            meta.addProperty("block", TIERS[tier] + "_dislocator_pedestal");
            meta.addProperty("tier", tier);
            meta.addProperty("powered", true);
            meta.addProperty("power", "filling");
            meta.addProperty("active", active);
        }

        @Override
        public void emit(MultiBufferSource buffers, int frame) {
            PedestalLogic.Tuning t = PedestalLogic.Tuning.DEFAULT;
            PedestalRenderer.State s = new PedestalRenderer.State();
            s.tier = tier;
            s.power = PedestalLogic.FILLING;
            s.stored = 0.6F;
            s.active = active;
            s.look = active ? 1 : 0; // #429: idle look while no portal is open
            s.far = false; // the export always draws every piece
            s.time = frame;
            s.radius = t.ringRadius();
            s.spots = PedestalLogic.spots(t, tier, false);
            PedestalRenderer.parts(s, new PoseStack(), (pose, type, geometry) -> geometry.render(pose.last(), buffers.getBuffer(type)));
        }
    }

    /**
     * A tier's default pane, standing at the origin and facing +z, loading (swirl, band, edges). Drawn with
     * {@code fixed}: one vertex layout for all 48 frames, so the swirl is still (B doesn't scroll, uv and colour are
     * the first frame's) and the loading band and nothing else moves.
     */
    private record Pane(String name, int tier) implements ShapeExport.Source {
        @Override
        public int frames() {
            return 48; // the swirl's whole cycle: 16 frames x 3 ticks
        }

        @Override
        public void head(JsonObject meta) {
            meta.addProperty("block", "dislocator_pedestal_portal");
            meta.addProperty("tier", tier);
            meta.addProperty("widthPx", widthPx());
            meta.addProperty("rows", PedestalLogic.Tuning.DEFAULT.height());
            meta.addProperty("open", false);
        }

        private int widthPx() {
            return PedestalLogic.spots(PedestalLogic.Tuning.DEFAULT, tier, false).getFirst().paneWidthPx();
        }

        @Override
        public void emit(MultiBufferSource buffers, int frame) {
            PortalPaneRenderer.State s = new PortalPaneRenderer.State();
            s.draw = true;
            s.tier = tier;
            s.widthPx = widthPx();
            s.rows = PedestalLogic.Tuning.DEFAULT.height();
            s.height = s.rows;
            s.yaw = 180; // local +z (the front) stays +z
            s.time = frame;
            s.fixed = true; // the same vertex count every frame (the file stores uv and colour once)
            PortalPaneRenderer.parts(s, new PoseStack(), (pose, type, geometry) -> geometry.render(pose.last(), buffers.getBuffer(type)));
        }
    }
}
