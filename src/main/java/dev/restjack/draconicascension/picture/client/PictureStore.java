package dev.restjack.draconicascension.picture.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.picture.PictureConfig;
import dev.restjack.draconicascension.picture.PictureFiles;
import dev.restjack.draconicascension.picture.PictureIndex;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Job 08: this player's pictures for the server or world they are on. Files and the index are read and written on the
 * IO pool; textures are made, drawn and released on the render thread only (release happens at the end of a client
 * tick, never in the middle of a frame). At most {@link PictureConfig#maxLoaded()} are in video memory at once.
 */
public final class PictureStore {
    private PictureStore() {}

    /** A loaded picture: its texture and size. */
    public record Loaded(Identifier id, int w, int h) {}

    private static final class Tex extends DynamicTexture {
        Tex(String label, NativeImage image) {
            super(() -> label, image);
            this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }

    @Nullable private static Path dir;
    @Nullable private static PictureIndex index;
    /** Bumped on every join and leave, so a late file read for the old server is dropped. */
    private static int session;
    private static int texN, saveIn = -1;
    private static final Map<String, Loaded> LOADED = new HashMap<>();
    private static final PictureIndex.Lru<String> LRU = new PictureIndex.Lru<>();
    private static final Set<String> LOADING = new HashSet<>(), FAILED = new HashSet<>();
    private static final List<Identifier> RELEASE = new ArrayList<>();

    // ------------------------------------------------------------------ join / leave

    /** Joined a world or server: open its folder and read its index (IO pool). */
    static void join() {
        leave();
        Minecraft mc = Minecraft.getInstance();
        String key;
        var sp = mc.getSingleplayerServer();
        if (sp != null) {
            Path world = sp.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            key = PictureFiles.serverKey(true, world.getFileName() == null ? "world" : world.getFileName().toString());
        } else {
            var server = mc.getCurrentServer();
            key = PictureFiles.serverKey(false, server == null ? "unknown" : server.ip);
        }
        Path root = mc.gameDirectory.toPath().resolve(PictureFiles.ROOT);
        Path folder = root.resolve(key);
        int mine = ++session;
        Util.ioPool().execute(() -> {
            PictureIndex read = readIndex(folder);
            mc.execute(() -> {
                if (mine != session) return;
                dir = folder;
                index = read;
                trim(root);
            });
        });
    }

    /** Left: save the index, release every texture. */
    static void leave() {
        session++;
        if (index != null && dir != null) writeIndex(dir, index.toJson());
        index = null;
        dir = null;
        saveIn = -1;
        Minecraft mc = Minecraft.getInstance();
        for (Loaded l : LOADED.values()) mc.getTextureManager().release(l.id());
        LOADED.clear();
        LRU.clear();
        LOADING.clear();
        FAILED.clear();
        for (Identifier id : RELEASE) mc.getTextureManager().release(id);
        RELEASE.clear();
    }

    private static PictureIndex readIndex(Path folder) {
        Path f = folder.resolve(PictureFiles.INDEX);
        if (!Files.isRegularFile(f)) return new PictureIndex();
        try {
            return PictureIndex.fromJson(JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (IOException | RuntimeException e) {
            DraconicAscension.LOG.warn("Point pictures: couldn't read {}, starting a new index", f, e);
            return new PictureIndex();
        }
    }

    /** Audit L31: index writes share one .tmp file, so two on the IO pool must not overlap. */
    private static final Object INDEX_LOCK = new Object();

    private static void writeIndex(Path folder, JsonObject json) {
        String text = json.toString();
        Util.ioPool().execute(() -> {
            synchronized (INDEX_LOCK) {
                try {
                    Files.createDirectories(folder);
                    Path tmp = folder.resolve(PictureFiles.INDEX + ".tmp");
                    Files.writeString(tmp, text, StandardCharsets.UTF_8);
                    Files.move(tmp, folder.resolve(PictureFiles.INDEX), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException e) {
                    DraconicAscension.LOG.warn("Point pictures: couldn't save the index", e);
                }
            }
        });
    }

    /**
     * The caps: this server's count and size, then the size of every folder together (other servers' oldest files by
     * date first). Runs on the IO pool after joining and after each new picture.
     */
    private static void trim(Path root) {
        if (index == null || dir == null) return;
        Path folder = dir;
        int maxCount = PictureConfig.maxPerServer();
        long maxBytes = PictureConfig.maxDiskBytes();
        List<String> drop = PictureIndex.evict(index.items(), maxCount, maxBytes);
        for (String id : drop) forget(id);
        if (!drop.isEmpty()) dirty();
        List<PictureIndex.Item> mineItems = index.items();
        Util.ioPool().execute(() -> {
            for (String id : drop) delete(folder.resolve(PictureFiles.fileName(id)));
            List<PictureIndex.Item> all = new ArrayList<>();
            long mine = 0;
            for (PictureIndex.Item i : mineItems) mine += i.bytes();
            try (Stream<Path> folders = Files.isDirectory(root) ? Files.list(root) : Stream.empty()) {
                for (Path f : folders.toList()) {
                    if (!Files.isDirectory(f) || f.equals(folder)) continue;
                    try (Stream<Path> files = Files.list(f)) {
                        for (Path p : files.toList()) {
                            if (PictureFiles.fromFileName(p.getFileName().toString()) == null) continue;
                            all.add(new PictureIndex.Item(p.toString(), Files.getLastModifiedTime(p).toMillis(), Files.size(p)));
                        }
                    }
                }
            } catch (IOException e) {
                DraconicAscension.LOG.warn("Point pictures: couldn't list the picture folders", e);
                return;
            }
            // other servers' pictures go first; this server's own cap already ran
            for (String path : PictureIndex.evict(all, Integer.MAX_VALUE, Math.max(0, maxBytes - mine))) delete(Path.of(path));
        });
    }

    private static void delete(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException e) {
            DraconicAscension.LOG.warn("Point pictures: couldn't delete {}", p, e);
        }
    }

    /** Drops a picture from the index and video memory (the file is deleted by the caller). */
    private static void forget(String id) {
        if (index != null) index.remove(id);
        Loaded l = LOADED.remove(id);
        LRU.remove(id);
        if (l != null) RELEASE.add(l.id());
    }

    // ------------------------------------------------------------------ queries (render thread)

    static boolean ready() {
        return index != null;
    }

    @Nullable
    static PictureIndex.Entry entry(String id) {
        return index == null || id == null ? null : index.get(id);
    }

    static boolean shown(String owner) {
        return index == null || index.shown(owner);
    }

    static void setShown(String owner, boolean on) {
        if (index == null) return;
        index.setShown(owner, on);
        dirty();
    }

    static void setRefresh(String id, boolean on) {
        if (index == null || PictureFiles.id(id) == null) return;
        PictureIndex.Entry e = on ? index.make(id) : index.get(id);
        if (e == null) return;
        e.refresh = on;
        if (!on && !e.has) index.remove(id);
        dirty();
    }

    /** The point's texture, loading it (IO pool) the first time; null until it is ready or when there is none. */
    @Nullable
    static Loaded get(String id) {
        if (index == null || id == null) return null;
        Loaded l = LOADED.get(id);
        if (l != null) {
            LRU.touch(id, System.currentTimeMillis());
            return l;
        }
        PictureIndex.Entry e = index.get(id);
        if (e == null || !e.has || LOADING.contains(id) || FAILED.contains(id) || dir == null) return null;
        String file = PictureFiles.fileName(id);
        if (file == null) return null;
        LOADING.add(id);
        Path p = dir.resolve(file);
        int mine = session;
        Minecraft mc = Minecraft.getInstance();
        Util.ioPool().execute(() -> {
            NativeImage img = null;
            try (InputStream in = Files.newInputStream(p)) {
                img = NativeImage.read(in);
            } catch (IOException | RuntimeException ex) {
                DraconicAscension.LOG.debug("Point pictures: no file for {}", id, ex);
            }
            NativeImage got = img;
            mc.execute(() -> {
                if (mine != session) {
                    if (got != null) got.close();
                    return;
                }
                LOADING.remove(id);
                if (got == null) {
                    FAILED.add(id);
                    return;
                }
                install(id, got);
            });
        });
        return null;
    }

    /** Render thread: the image becomes a texture (the old texture for this point is released at the next tick). */
    private static void install(String id, NativeImage img) {
        Minecraft mc = Minecraft.getInstance();
        Identifier tid = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, PictureFiles.texturePath(id, ++texN));
        int w = img.getWidth(), h = img.getHeight();
        mc.getTextureManager().register(tid, new Tex("DA point picture " + id, img));
        Loaded old = LOADED.put(id, new Loaded(tid, w, h));
        if (old != null) RELEASE.add(old.id());
        LRU.touch(id, System.currentTimeMillis());
        FAILED.remove(id);
    }

    /**
     * Render thread: a new picture was written ({@code bytes} on disk). Records it and shows it at once. {@code img}
     * is owned by the texture from here on.
     */
    static void taken(String id, NativeImage img, long bytes, String dim, int x, int y, int z, int dark, boolean sky, int forSession) {
        if (forSession != session || index == null) {
            img.close();
            return;
        }
        PictureIndex.Entry e = index.make(id);
        long now = System.currentTimeMillis();
        e.taken = now;
        e.seen = now;
        e.bytes = bytes;
        e.dim = dim;
        e.x = x;
        e.y = y;
        e.z = z;
        e.dark = dark;
        e.sky = sky;
        e.refresh = false;
        e.has = true;
        install(id, img);
        dirty();
        Path root = dir == null ? null : dir.getParent();
        if (root != null) trim(root);
    }

    /** The folder the next picture is written to (IO pool), or null when not on a server. */
    @Nullable
    static Path folder() {
        return dir;
    }

    static int session() {
        return session;
    }

    static void seen(String id) {
        PictureIndex.Entry e = entry(id);
        if (e == null) return;
        e.seen = System.currentTimeMillis();
        dirty();
    }

    private static void dirty() {
        if (saveIn < 0) saveIn = 40;
    }

    /** End of a client tick: release textures, unload past the cap, save the index a couple of seconds after a change. */
    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        for (String id : LRU.over(PictureConfig.maxLoaded(), System.currentTimeMillis(), 1000)) {
            Loaded l = LOADED.remove(id);
            if (l != null) RELEASE.add(l.id());
        }
        for (Identifier id : RELEASE) mc.getTextureManager().release(id);
        RELEASE.clear();
        if (saveIn >= 0 && --saveIn < 0 && index != null && dir != null) writeIndex(dir, index.toJson());
    }

    /** Writes a picture file (IO pool): temp file, then moved into place. Returns its size. */
    static long write(Path folder, String id, NativeImage img) throws IOException {
        Files.createDirectories(folder);
        Path target = folder.resolve(PictureFiles.fileName(id));
        Path tmp = folder.resolve(PictureFiles.fileName(id) + ".tmp");
        img.writeToFile(tmp);
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        return Files.size(target);
    }
}
