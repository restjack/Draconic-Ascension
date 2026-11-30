package dev.restjack.draconicascension.rift.client;

import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.export.ExportFilter;
import dev.restjack.draconicascension.export.ShapeWriter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Dev tool (owner 2026-11-28, generic since job 13): records block renderers' geometry frame by frame for the wiki's
 * 3D viewer, so the viewer plays back exactly what the game draws instead of a hand-made copy. Does nothing unless the
 * file {@code shape-export.request} sits in the game folder (in dev: {@code run/client}); then on the first title
 * screen it writes {@code shape-export/} next to it and deletes the request. An empty request exports every model; a
 * non-empty one lists name prefixes, one per line ({@link ExportFilter}). It then closes the game, unless
 * {@code screen-export.request} is there too: then the screen export runs next and closes it.
 * <p>
 * Models come from {@link #SOURCES}: classes with {@code public static List<ShapeExport.Source> sources()}, looked up by
 * name so a missing one is skipped. Per model: {@code <name>.json} (batches with render type, vertex count, uv and
 * colour per vertex, plus the source's own fields) and {@code <name>.bin} (float32 little-endian xyz per vertex, frame
 * after frame); see {@link ShapeWriter}.
 */
public final class ShapeExport {
    /** One exported model. */
    public interface Source {
        /** File name, no extension. */
        String name();

        default int frames() {
            return 200; // 10 s at 20 ticks per second
        }

        default int ticksPerFrame() {
            return 1;
        }

        /** Fields written first (block, tier, ...). */
        void head(JsonObject meta);

        /** Draws one frame into the capture. */
        void emit(MultiBufferSource buffers, int frame);

        /** Fields recorded once per frame (each becomes an array, one entry per frame); null for none. */
        default JsonObject perFrame(int frame) {
            return null;
        }

        /** Fields written last. */
        default void tail(JsonObject meta) {}
    }

    private static final String[] SOURCES = {
            "dev.restjack.draconicascension.rift.client.RiftShapes",
            "dev.restjack.draconicascension.generator.client.GeneratorShapes",
            "dev.restjack.draconicascension.grinder.client.GrinderShapes",
            "dev.restjack.draconicascension.pedestal.client.PedestalShapes",
    };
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
            List<String> only = ExportFilter.prefixes(Files.readAllLines(request));
            export(dir.resolve("shape-export"), only);
            Files.delete(request);
        } catch (Exception e) {
            DraconicAscension.LOG.error("Shape export failed", e);
        }
        // both requests: the screen export runs next and quits when it is done
        if (!Files.exists(dir.resolve("screen-export.request"))) mc.stop();
    }

    private static List<Source> allSources() {
        List<Source> all = new ArrayList<>();
        for (String name : SOURCES) {
            try {
                @SuppressWarnings("unchecked")
                List<Source> list = (List<Source>) Class.forName(name).getMethod("sources").invoke(null);
                all.addAll(list);
            } catch (ClassNotFoundException e) {
                DraconicAscension.LOG.info("Shape export: no {}", name);
            } catch (Throwable e) {
                DraconicAscension.LOG.error("Shape export: {} failed", name, e);
            }
        }
        return all;
    }

    private static void export(Path out, List<String> only) throws IOException {
        Files.createDirectories(out);
        List<Source> sources = ExportFilter.pick(allSources(), Source::name, only);
        DraconicAscension.LOG.info("Shape export: {} models", sources.size());
        for (Source s : sources) {
            try {
                write(out, s);
                DraconicAscension.LOG.info("Shape export: {} frames of {} written to {}", s.frames(), s.name(), out);
            } catch (Throwable e) {
                DraconicAscension.LOG.error("Shape export: {} failed", s.name(), e);
            }
        }
    }

    private static void write(Path out, Source s) throws IOException {
        JsonObject head = new JsonObject();
        s.head(head);
        ShapeWriter writer;
        try (FileChannel ch = FileChannel.open(out.resolve(s.name() + ".bin"), StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            writer = new ShapeWriter(ch, head, s.frames(), s.ticksPerFrame());
            for (int f = 0; f < s.frames(); f++) {
                ExtractedModel.Capture capture = new ExtractedModel.Capture();
                s.emit(capture, f);
                writer.frame(batches(capture.finish()), s.perFrame(f));
            }
        }
        JsonObject tail = new JsonObject();
        s.tail(tail);
        Files.writeString(out.resolve(s.name() + ".json"), writer.finish(tail));
    }

    /** The capture on plain arrays for the writer. */
    private static List<ShapeWriter.Batch> batches(ExtractedModel m) {
        List<ShapeWriter.Batch> out = new ArrayList<>(m.batches().size());
        for (ExtractedModel.Batch b : m.batches()) {
            int n = b.vertices().size();
            float[] xyz = new float[n * 3], uv = new float[n * 2];
            int[] col = new int[n];
            for (int i = 0; i < n; i++) {
                ExtractedModel.Vertex v = b.vertices().get(i);
                xyz[i * 3] = v.x();
                xyz[i * 3 + 1] = v.y();
                xyz[i * 3 + 2] = v.z();
                uv[i * 2] = v.u();
                uv[i * 2 + 1] = v.v();
                col[i] = v.color();
            }
            out.add(new ShapeWriter.Batch(String.valueOf(b.type()), xyz, uv, col));
        }
        return out;
    }
}
