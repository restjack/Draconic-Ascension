package dev.restjack.draconicascension.rift.client;

import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.rift.RiftLogic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Dev tool (owner 2026-11-28): records the Rift Crystal's renderer geometry frame by frame for the wiki's 3D viewer, so
 * the viewer plays back exactly what {@link RiftModel} draws instead of a hand-made copy. Does nothing unless the file
 * {@code shape-export.request} sits in the game folder (in dev: {@code run/client}); then on the first title screen it
 * writes {@code shape-export/} next to it, deletes the request and closes the game.
 * <p>
 * Output: {@code rift_crystal.json} (batches with render type, vertex count, uv and colour per vertex, the portal plane
 * matrix per frame, beam ends) and {@code rift_crystal.bin} (float32 little-endian xyz per vertex, frame after frame).
 */
public final class ShapeExport {
    private static final int FRAMES = 200; // 10 s at 20 ticks per second
    private static boolean done;

    private ShapeExport() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(ShapeExport::onScreen);
    }

    private static void onScreen(ScreenEvent.Init.Post event) {
        if (done || !(event.getScreen() instanceof TitleScreen)) return;
        Minecraft mc = Minecraft.getInstance();
        Path dir = mc.gameDirectory.toPath(), request = dir.resolve("shape-export.request");
        if (!Files.exists(request)) return;
        done = true;
        try {
            export(dir.resolve("shape-export"));
            Files.delete(request);
        } catch (Exception e) {
            DraconicAscension.LOG.error("Shape export failed", e);
        }
        mc.stop();
    }

    private static void export(Path out) throws IOException {
        Files.createDirectories(out);
        int tier = RiftLogic.DRACONIC, colour = RiftLogic.COLOURS[0], flow = 5;
        RiftModel model = new RiftModel(false);
        JsonObject meta = new JsonObject();
        meta.addProperty("block", "draconic_rift_crystal");
        meta.addProperty("tier", tier);
        meta.addProperty("colour", colour);
        meta.addProperty("flow", flow);
        meta.addProperty("frames", FRAMES);
        meta.addProperty("ticksPerFrame", 1);
        JsonArray portal = new JsonArray();
        int[] counts = null;
        try (FileChannel ch = FileChannel.open(out.resolve("rift_crystal.bin"), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            for (int f = 0; f < FRAMES; f++) {
                ExtractedModel.Capture capture = new ExtractedModel.Capture();
                model.emit(capture, tier, colour, true, f, 0F, flow);
                ExtractedModel m = capture.finish();
                if (counts == null) {
                    counts = new int[m.batches().size()];
                    JsonArray batches = new JsonArray();
                    for (int b = 0; b < counts.length; b++) {
                        ExtractedModel.Batch batch = m.batches().get(b);
                        counts[b] = batch.vertices().size();
                        JsonObject o = new JsonObject();
                        o.addProperty("type", String.valueOf(batch.type()));
                        o.addProperty("vertices", counts[b]);
                        JsonArray uv = new JsonArray(), col = new JsonArray();
                        for (ExtractedModel.Vertex v : batch.vertices()) {
                            uv.add(v.u());
                            uv.add(v.v());
                            col.add(v.color());
                        }
                        o.add("uv", uv);
                        o.add("colour", col);
                        batches.add(o);
                    }
                    meta.add("batches", batches);
                }
                int total = 0;
                for (ExtractedModel.Batch b : m.batches()) total += b.vertices().size();
                ByteBuffer buf = ByteBuffer.allocate(total * 12).order(ByteOrder.LITTLE_ENDIAN);
                for (int b = 0; b < m.batches().size(); b++) {
                    var verts = m.batches().get(b).vertices();
                    if (b >= counts.length || verts.size() != counts[b]) throw new IllegalStateException("vertex count changed at frame " + f);
                    for (ExtractedModel.Vertex v : verts) buf.putFloat(v.x()).putFloat(v.y()).putFloat(v.z());
                }
                buf.flip();
                ch.write(buf);
                float[] mat = RiftModel.portalMatrix(tier, f).get(new float[16]);
                JsonArray a = new JsonArray();
                for (float x : mat) a.add(x);
                portal.add(a);
            }
        }
        meta.add("portalMatrix", portal);
        meta.addProperty("portalRadius", RiftModel.portalR(tier) * 0.9F);
        // the beam crystal -> portal (RiftBeamFX.update): a Draconic particle, not part of the model capture
        JsonObject beam = new JsonObject();
        beam.addProperty("y0", RiftModel.centre(tier) + 0.2);
        beam.addProperty("y1", RiftModel.portalY(tier));
        beam.addProperty("width", 0.06);
        beam.addProperty("power", 0.35 + flow * 0.08);
        meta.add("beam", beam);
        Files.writeString(out.resolve("rift_crystal.json"), new Gson().toJson(meta));
        DraconicAscension.LOG.info("Shape export: {} frames written to {}", FRAMES, out);
    }
}
