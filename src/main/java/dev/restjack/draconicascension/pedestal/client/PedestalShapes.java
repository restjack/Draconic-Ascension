package dev.restjack.draconicascension.pedestal.client;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.rift.client.ShapeExport;
import net.minecraft.client.renderer.MultiBufferSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Shape export source (see {@link ShapeExport}): the Dislocator Pedestal's spires and shard (all DA, may go on the
 * public site). Every tier powered and idle, plus the Draconic one with a portal open. The pedestal's clock is the frame.
 */
public final class PedestalShapes {
    private PedestalShapes() {}

    private static final String[] TIERS = PedestalLogic.TIER_NAMES;

    public static List<ShapeExport.Source> sources() {
        List<ShapeExport.Source> list = new ArrayList<>();
        for (int t = 0; t < TIERS.length; t++) list.add(new Pedestal("dislocator_pedestal_" + TIERS[t], t, false));
        list.add(new Pedestal("dislocator_pedestal_draconic_active", 2, true));
        return list;
    }

    private record Pedestal(String name, int tier, boolean active) implements ShapeExport.Source {
        @Override
        public void head(JsonObject meta) {
            meta.addProperty("block", TIERS[tier] + "_dislocator_pedestal");
            meta.addProperty("tier", tier);
            meta.addProperty("powered", true);
            meta.addProperty("active", active);
        }

        @Override
        public void emit(MultiBufferSource buffers, int frame) {
            PedestalRenderer.State s = new PedestalRenderer.State();
            s.tier = tier;
            s.powered = true;
            s.active = active;
            s.time = frame;
            PedestalRenderer.parts(s, new PoseStack(), (pose, type, geometry) -> geometry.render(pose.last(), buffers.getBuffer(type)));
        }
    }
}
