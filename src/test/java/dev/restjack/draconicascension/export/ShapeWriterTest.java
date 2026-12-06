package dev.restjack.draconicascension.export;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.Channels;
import java.nio.channels.WritableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The shape export's writer must give the Rift Crystal's files byte for byte as the old hard-wired tool did. {@link #old}
 * is a verbatim copy of that tool's write loop (ShapeExport.java lines 56-121 on release/1.7.0, 5e2df74), rewritten on
 * plain arrays: ExtractedModel batches become {@link ShapeWriter.Batch}, RiftModel's numbers come in as arguments.
 */
class ShapeWriterTest {
    private static final int FRAMES = 200;
    private static final String[] TYPES = {"RenderType[crystal]", "RenderType[entity_solid:iron_block]", "RenderType[a=b<c>&'d']"};

    /** Fake frames like the Rift Crystal's: three batches, fixed counts, positions that move frame by frame. */
    private static List<List<ShapeWriter.Batch>> frames(int frames) {
        int[] counts = {96, 1024, 128};
        List<List<ShapeWriter.Batch>> out = new ArrayList<>();
        for (int f = 0; f < frames; f++) {
            List<ShapeWriter.Batch> batches = new ArrayList<>();
            for (int b = 0; b < counts.length; b++) {
                int n = counts[b];
                float[] xyz = new float[n * 3], uv = new float[n * 2];
                int[] col = new int[n];
                for (int i = 0; i < n; i++) {
                    double a = i * 0.37 + f * 0.05 + b;
                    xyz[i * 3] = (float) (0.5 + Math.cos(a) * 0.3);
                    xyz[i * 3 + 1] = (float) (0.62 + Math.sin(f * 0.05) * 0.02 + i * 1e-4);
                    xyz[i * 3 + 2] = (float) (0.5 + Math.sin(a) * 0.3);
                    uv[i * 2] = (i % 4) / 3F + f * 1e-3F; // uv after frame 0 must be ignored
                    uv[i * 2 + 1] = (i % 7) / 6F;
                    col[i] = i % 2 == 0 ? -1 : 0x88A850FF + i;
                }
                batches.add(new ShapeWriter.Batch(TYPES[b], xyz, uv, col));
            }
            out.add(batches);
        }
        return out;
    }

    // ------------------------------------------------------------------ the old loop, verbatim on plain arrays

    private record Old(byte[] bin, String json) {}

    /** RiftModel.portalMatrix stand-in: any 16 floats per frame. */
    private static float[] portalMatrix(int tier, float f) {
        float[] m = new float[16];
        for (int i = 0; i < 16; i++) m[i] = (float) Math.sin(f * 0.0105 + i + tier);
        return m;
    }

    private static Old old(List<List<ShapeWriter.Batch>> frames) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        WritableByteChannel ch0 = Channels.newChannel(bytes);
        int tier = 2, colour = 0xA850FF, flow = 5;
        JsonObject meta = new JsonObject();
        meta.addProperty("block", "draconic_rift_crystal");
        meta.addProperty("tier", tier);
        meta.addProperty("colour", colour);
        meta.addProperty("flow", flow);
        meta.addProperty("frames", FRAMES);
        meta.addProperty("ticksPerFrame", 1);
        JsonArray portal = new JsonArray();
        int[] counts = null;
        try (WritableByteChannel ch = ch0) {
            for (int f = 0; f < FRAMES; f++) {
                List<ShapeWriter.Batch> m = frames.get(f);
                if (counts == null) {
                    counts = new int[m.size()];
                    JsonArray batches = new JsonArray();
                    for (int b = 0; b < counts.length; b++) {
                        ShapeWriter.Batch batch = m.get(b);
                        counts[b] = batch.vertices();
                        JsonObject o = new JsonObject();
                        o.addProperty("type", String.valueOf(batch.type()));
                        o.addProperty("vertices", counts[b]);
                        JsonArray uv = new JsonArray(), col = new JsonArray();
                        for (int v = 0; v < batch.vertices(); v++) {
                            uv.add(batch.uv()[v * 2]);
                            uv.add(batch.uv()[v * 2 + 1]);
                            col.add(batch.colour()[v]);
                        }
                        o.add("uv", uv);
                        o.add("colour", col);
                        batches.add(o);
                    }
                    meta.add("batches", batches);
                }
                int total = 0;
                for (ShapeWriter.Batch b : m) total += b.vertices();
                ByteBuffer buf = ByteBuffer.allocate(total * 12).order(ByteOrder.LITTLE_ENDIAN);
                for (int b = 0; b < m.size(); b++) {
                    ShapeWriter.Batch verts = m.get(b);
                    if (b >= counts.length || verts.vertices() != counts[b]) throw new IllegalStateException("vertex count changed at frame " + f);
                    for (int v = 0; v < verts.vertices(); v++) buf.putFloat(verts.xyz()[v * 3]).putFloat(verts.xyz()[v * 3 + 1]).putFloat(verts.xyz()[v * 3 + 2]);
                }
                buf.flip();
                ch.write(buf);
                float[] mat = portalMatrix(tier, f);
                JsonArray a = new JsonArray();
                for (float x : mat) a.add(x);
                portal.add(a);
            }
        }
        meta.add("portalMatrix", portal);
        meta.addProperty("portalRadius", 0.375F * 0.9F);
        JsonObject beam = new JsonObject();
        beam.addProperty("y0", 0.62 + 0.2);
        beam.addProperty("y1", 1.07F);
        beam.addProperty("width", 0.06);
        beam.addProperty("power", 0.35 + flow * 0.08);
        meta.add("beam", beam);
        return new Old(bytes.toByteArray(), new Gson().toJson(meta));
    }

    // ------------------------------------------------------------------ the new writer, as RiftShapes drives it

    private static Old now(List<List<ShapeWriter.Batch>> frames) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int tier = 2, colour = 0xA850FF, flow = 5;
        JsonObject head = new JsonObject();
        head.addProperty("block", "draconic_rift_crystal");
        head.addProperty("tier", tier);
        head.addProperty("colour", colour);
        head.addProperty("flow", flow);
        ShapeWriter w;
        try (WritableByteChannel ch = Channels.newChannel(bytes)) {
            w = new ShapeWriter(ch, head, FRAMES, 1);
            for (int f = 0; f < FRAMES; f++) {
                JsonArray a = new JsonArray();
                for (float x : portalMatrix(tier, f)) a.add(x);
                JsonObject extra = new JsonObject();
                extra.add("portalMatrix", a);
                w.frame(frames.get(f), extra);
            }
        }
        JsonObject tail = new JsonObject();
        tail.addProperty("portalRadius", 0.375F * 0.9F);
        JsonObject beam = new JsonObject();
        beam.addProperty("y0", 0.62 + 0.2);
        beam.addProperty("y1", 1.07F);
        beam.addProperty("width", 0.06);
        beam.addProperty("power", 0.35 + flow * 0.08);
        tail.add("beam", beam);
        return new Old(bytes.toByteArray(), w.finish(tail));
    }

    @Test
    void sameBytesAndJsonAsTheOldTool() throws IOException {
        List<List<ShapeWriter.Batch>> frames = frames(FRAMES);
        Old before = old(frames), after = now(frames);
        assertEquals((96 + 1024 + 128) * 12 * FRAMES, before.bin().length);
        assertArrayEquals(before.bin(), after.bin(), ".bin bytes");
        assertEquals(before.json(), after.json(), "JSON text");
        assertTrue(after.json().startsWith("{\"block\":\"draconic_rift_crystal\",\"tier\":2,\"colour\":11030783,\"flow\":5,\"frames\":200,\"ticksPerFrame\":1,\"batches\":[{"));
        int pm = after.json().indexOf("\"portalMatrix\""), pr = after.json().indexOf("\"portalRadius\""), bm = after.json().indexOf("\"beam\"");
        assertTrue(pm > 0 && pm < pr && pr < bm, "field order: batches, portalMatrix, portalRadius, beam");
    }

    @Test
    void binIsLittleEndianXyz() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ShapeWriter w = new ShapeWriter(Channels.newChannel(bytes), new JsonObject(), 2, 1);
        for (int f = 0; f < 2; f++)
            w.frame(List.of(new ShapeWriter.Batch("t", new float[]{1F + f, 2F, 3F}, new float[]{0.25F, 0.75F}, new int[]{-1})), null);
        String json = w.finish(null);
        ByteBuffer b = ByteBuffer.wrap(bytes.toByteArray()).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(24, b.remaining());
        assertEquals(1F, b.getFloat());
        assertEquals(2F, b.getFloat());
        assertEquals(3F, b.getFloat());
        assertEquals(2F, b.getFloat());
        assertEquals("{\"frames\":2,\"ticksPerFrame\":1,\"batches\":[{\"type\":\"t\",\"vertices\":1,\"uv\":[0.25,0.75],\"colour\":[-1]}]}", json);
    }

    @Test
    void perFrameFieldsBecomeArraysInFirstSeenOrder() throws IOException {
        ShapeWriter w = new ShapeWriter(Channels.newChannel(new ByteArrayOutputStream()), new JsonObject(), 3, 2);
        for (int f = 0; f < 3; f++) {
            JsonObject e = new JsonObject();
            e.addProperty("time", f * 2);
            e.addProperty("bob", f);
            w.frame(List.of(), e);
        }
        JsonObject tail = new JsonObject();
        tail.addProperty("end", true);
        assertEquals("{\"frames\":3,\"ticksPerFrame\":2,\"batches\":[],\"time\":[0,2,4],\"bob\":[0,1,2],\"end\":true}", w.finish(tail));
    }

    @Test
    void geometryMustNotChangeShape() throws IOException {
        ShapeWriter w = new ShapeWriter(Channels.newChannel(new ByteArrayOutputStream()), new JsonObject(), 3, 1);
        w.frame(List.of(new ShapeWriter.Batch("t", new float[3], new float[2], new int[1])), null);
        assertThrows(IllegalStateException.class, () -> w.frame(List.of(new ShapeWriter.Batch("t", new float[6], new float[4], new int[2])), null));
        assertThrows(IllegalStateException.class, () -> w.frame(List.of(), null));
    }

    @Test
    void batchOrderMustNotChange() throws IOException {
        ShapeWriter w = new ShapeWriter(Channels.newChannel(new ByteArrayOutputStream()), new JsonObject(), 2, 1);
        ShapeWriter.Batch a = new ShapeWriter.Batch("a", new float[3], new float[2], new int[1]), b = new ShapeWriter.Batch("b", new float[3], new float[2], new int[1]);
        w.frame(List.of(a, b), null);
        assertThrows(IllegalStateException.class, () -> w.frame(List.of(b, a), null), "same counts, swapped batches");
    }

    /** A loading band like the portal pane's in the export: two quads every frame, one of them zero high at the ends. */
    private static List<ShapeWriter.Batch> band(int f) {
        float mid = f / 4F, lo = Math.max(0, mid - 0.25F), hi = Math.min(1, mid + 0.25F);
        float[] ys = {lo, lo, mid, mid, mid, mid, hi, hi};
        float[] xyz = new float[24], uv = new float[16];
        int[] col = new int[8];
        for (int i = 0; i < 8; i++) {
            xyz[i * 3] = i % 4 == 1 || i % 4 == 2 ? 1 : 0;
            xyz[i * 3 + 1] = ys[i];
            col[i] = i % 4 < 2 == i < 4 ? 0x00FFFFFF : 0x73FFFFFF;
        }
        return List.of(new ShapeWriter.Batch("band", xyz, uv, col));
    }

    @Test
    void zeroAreaQuadsKeepTheCountSteady() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ShapeWriter w = new ShapeWriter(Channels.newChannel(bytes), new JsonObject(), 5, 1);
        for (int f = 0; f < 5; f++) w.frame(band(f), null); // frame 0: lower half zero high; frame 4: upper half
        w.finish(null);
        ByteBuffer b = ByteBuffer.wrap(bytes.toByteArray()).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(5 * 8 * 12, b.remaining());
        assertEquals(b.getFloat(4), b.getFloat(4 + 3 * 12), "frame 0's lower half has no height");
    }

    @Test
    void writeFilesGivesTheWritersBytes(@TempDir Path dir) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        JsonObject head = new JsonObject();
        head.addProperty("block", "x");
        ShapeWriter w = new ShapeWriter(Channels.newChannel(bytes), head, 5, 2);
        for (int f = 0; f < 5; f++) w.frame(band(f), null);
        JsonObject tail = new JsonObject();
        tail.addProperty("end", 1);
        String json = w.finish(tail);
        ShapeWriter.writeFiles(dir, "m", head.deepCopy(), 5, 2, ShapeWriterTest::band, f -> null, () -> tail);
        assertArrayEquals(bytes.toByteArray(), Files.readAllBytes(dir.resolve("m.bin")));
        assertEquals(json, Files.readString(dir.resolve("m.json")));
    }

    @Test
    void aFailedModelLeavesNoFiles(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("m.json"), "{}"); // from an earlier run
        Files.writeString(dir.resolve("other.bin"), "keep");
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> ShapeWriter.writeFiles(dir, "m", new JsonObject(), 3, 1,
                f -> List.of(new ShapeWriter.Batch("t", new float[3 * (f + 1)], new float[2 * (f + 1)], new int[f + 1])), f -> null, JsonObject::new));
        assertTrue(e.getMessage().startsWith("vertex count changed at frame 1"), e.getMessage());
        assertFalse(Files.exists(dir.resolve("m.bin")), "half-written .bin");
        assertFalse(Files.exists(dir.resolve("m.json")), "stale .json");
        assertTrue(Files.exists(dir.resolve("other.bin")), "other models stay");
        // a failure after the last frame too
        assertThrows(IllegalStateException.class, () -> ShapeWriter.writeFiles(dir, "m", new JsonObject(), 2, 1, ShapeWriterTest::band, f -> null,
                () -> { throw new IllegalStateException("tail"); }));
        assertFalse(Files.exists(dir.resolve("m.bin")));
        assertFalse(Files.exists(dir.resolve("m.json")));
    }

    @Test
    void finishWantsEveryFrame() throws IOException {
        ShapeWriter w = new ShapeWriter(Channels.newChannel(new ByteArrayOutputStream()), new JsonObject(), 2, 1);
        w.frame(List.of(), null);
        assertThrows(IllegalStateException.class, () -> w.finish(null));
    }

    @Test
    void atlasUvToUnit() {
        assertEquals(0F, ShapeWriter.unit(0.25F, 0.25F, 0.5F));
        assertEquals(1F, ShapeWriter.unit(0.5F, 0.25F, 0.5F));
        assertEquals(0.5F, ShapeWriter.unit(0.375F, 0.25F, 0.5F));
        assertEquals(0F, ShapeWriter.unit(0.3F, 0.3F, 0.3F), "empty sprite");
    }

    @Test
    void grinderSwordsTakeTurns() {
        float speed = 0.425F / 3;
        // before its first throw a sword rests
        assertEquals(1F, ShapeWriter.strikeAnim(0, 3, 1, speed));
        assertEquals(1F, ShapeWriter.strikeAnim(2, 3, 1, speed));
        // A thrown at 0, 6, 12...; B at 3, 9, 15...
        assertEquals(0F, ShapeWriter.strikeAnim(0, 3, 0, speed));
        assertEquals(2 * speed, ShapeWriter.strikeAnim(2, 3, 0, speed), 1e-6);
        assertEquals(5 * speed, ShapeWriter.strikeAnim(5, 3, 0, speed), 1e-6);
        assertEquals(0F, ShapeWriter.strikeAnim(6, 3, 0, speed));
        assertEquals(0F, ShapeWriter.strikeAnim(3, 3, 1, speed));
        assertEquals(4 * speed, ShapeWriter.strikeAnim(7, 3, 1, speed), 1e-6);
        assertEquals(0F, ShapeWriter.strikeAnim(9, 3, 1, speed));
        // a slow interval lets the animation finish
        assertEquals(1F, ShapeWriter.strikeAnim(30, 20, 0, 0.1F));
    }
}
