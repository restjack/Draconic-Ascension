package dev.restjack.draconicascension.rift.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.rift.RiftLogic;
import net.minecraft.client.renderer.MultiBufferSource;

import java.util.List;

/**
 * Shape export source (see {@link ShapeExport}): the Draconic Rift Crystal, online on the first channel colour at flow 5,
 * with the portal plane matrix per frame and the beam (a Draconic particle, not in the capture). The files must stay
 * byte for byte what the tool wrote before it went generic (the wiki's viewer reads them).
 */
public final class RiftShapes {
    private RiftShapes() {}

    public static List<ShapeExport.Source> sources() {
        return List.of(new Crystal());
    }

    private static final class Crystal implements ShapeExport.Source {
        private final int tier = RiftLogic.DRACONIC, colour = RiftLogic.COLOURS[0], flow = 5;
        private final RiftModel model = new RiftModel(false);

        @Override
        public String name() {
            return "rift_crystal";
        }

        @Override
        public void head(JsonObject meta) {
            meta.addProperty("block", "draconic_rift_crystal");
            meta.addProperty("tier", tier);
            meta.addProperty("colour", colour);
            meta.addProperty("flow", flow);
        }

        @Override
        public void emit(MultiBufferSource buffers, int frame) {
            model.emit(buffers, tier, RiftModel.crystalRgb(tier, false), colour, true, frame, 0F, flow);
        }

        @Override
        public JsonObject perFrame(int frame) {
            float[] mat = RiftModel.portalMatrix(tier, frame).get(new float[16]);
            JsonArray a = new JsonArray();
            for (float x : mat) a.add(x);
            JsonObject o = new JsonObject();
            o.add("portalMatrix", a);
            return o;
        }

        @Override
        public void tail(JsonObject meta) {
            meta.addProperty("portalRadius", RiftModel.portalR(tier) * 0.9F);
            // the beam crystal -> portal (RiftBeamFX.update): a Draconic particle, not part of the model capture
            JsonObject beam = new JsonObject();
            beam.addProperty("y0", RiftModel.centre(tier) + 0.2);
            beam.addProperty("y1", RiftModel.portalY(tier));
            beam.addProperty("width", 0.06);
            beam.addProperty("power", 0.35 + flow * 0.08);
            meta.add("beam", beam);
        }
    }
}
