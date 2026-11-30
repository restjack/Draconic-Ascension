package dev.restjack.draconicascension.export;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.WritableByteChannel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The shape export's file format, with no Minecraft classes so it is unit tested (it must give the Rift Crystal's
 * files byte for byte as before). One model, frame after frame:
 * <ul>
 * <li>{@code <name>.bin}: float32 little-endian x, y, z per vertex, every batch in order, frame after frame.</li>
 * <li>{@code <name>.json}, compact, fields in this order: the source's head fields, {@code frames},
 * {@code ticksPerFrame}, {@code batches} (render type, vertex count, uv and colour per vertex, from the first frame),
 * one array per per-frame field (one entry per frame), then the source's tail fields.</li>
 * </ul>
 * Every frame must have the first frame's batches and vertex counts (only positions move).
 */
public final class ShapeWriter {
    /** One batch of one frame: render type name, xyz (3 per vertex), uv (2 per vertex), ARGB colour (1 per vertex). */
    public record Batch(String type, float[] xyz, float[] uv, int[] colour) {
        public int vertices() {
            return xyz.length / 3;
        }
    }

    private final WritableByteChannel bin;
    private final int frames;
    private final JsonObject meta = new JsonObject();
    private final Map<String, JsonArray> perFrame = new LinkedHashMap<>();
    private int[] counts;
    private int written;

    public ShapeWriter(WritableByteChannel bin, JsonObject head, int frames, int ticksPerFrame) {
        this.bin = bin;
        this.frames = frames;
        for (Map.Entry<String, JsonElement> e : head.entrySet()) meta.add(e.getKey(), e.getValue());
        meta.addProperty("frames", frames);
        meta.addProperty("ticksPerFrame", ticksPerFrame);
    }

    /** Writes one frame's positions; the first frame also sets the batches. {@code extra}: per-frame fields, or null. */
    public void frame(List<Batch> batches, JsonObject extra) throws IOException {
        if (counts == null) {
            counts = new int[batches.size()];
            JsonArray list = new JsonArray();
            for (int b = 0; b < counts.length; b++) {
                Batch batch = batches.get(b);
                counts[b] = batch.vertices();
                JsonObject o = new JsonObject();
                o.addProperty("type", batch.type());
                o.addProperty("vertices", counts[b]);
                JsonArray uv = new JsonArray(), col = new JsonArray();
                for (int v = 0; v < counts[b]; v++) {
                    uv.add(batch.uv()[v * 2]);
                    uv.add(batch.uv()[v * 2 + 1]);
                    col.add(batch.colour()[v]);
                }
                o.add("uv", uv);
                o.add("colour", col);
                list.add(o);
            }
            meta.add("batches", list);
        }
        if (batches.size() != counts.length) throw new IllegalStateException("batch count changed at frame " + written);
        int total = 0;
        for (Batch b : batches) total += b.vertices();
        ByteBuffer buf = ByteBuffer.allocate(total * 12).order(ByteOrder.LITTLE_ENDIAN);
        for (int b = 0; b < batches.size(); b++) {
            Batch batch = batches.get(b);
            if (batch.vertices() != counts[b]) throw new IllegalStateException("vertex count changed at frame " + written);
            for (float f : batch.xyz()) buf.putFloat(f);
        }
        buf.flip();
        while (buf.hasRemaining()) bin.write(buf);
        if (extra != null) for (Map.Entry<String, JsonElement> e : extra.entrySet()) perFrame.computeIfAbsent(e.getKey(), k -> new JsonArray()).add(e.getValue());
        written++;
    }

    /** The JSON text, once every frame is written. {@code tail}: fields after the per-frame arrays, or null. */
    public String finish(JsonObject tail) {
        if (written != frames) throw new IllegalStateException(written + " frames written, " + frames + " expected");
        perFrame.forEach(meta::add);
        if (tail != null) for (Map.Entry<String, JsonElement> e : tail.entrySet()) meta.add(e.getKey(), e.getValue());
        return new Gson().toJson(meta);
    }

    /** A texture coordinate inside a sprite (lo..hi on an atlas) as 0..1 on the sprite's own texture. */
    public static float unit(float v, float lo, float hi) {
        return hi == lo ? 0F : (v - lo) / (hi - lo);
    }

    /**
     * Grinder swords in the export: a throw every {@code interval} ticks from tick 0, swords taking turns (A = 0 on even
     * throws, B = 1 on odd ones), each animation running {@code speed} a tick up to 1. The sword's animation at
     * {@code tick}, or 1 (resting, no target) before its first throw.
     */
    public static float strikeAnim(int tick, int interval, int sword, float speed) {
        int step = Math.max(1, interval);
        int k = tick / step;
        if (Math.floorMod(k, 2) != sword) k--;
        if (k < 0) return 1F;
        return Math.min(1F, (tick - k * step) * speed);
    }
}
