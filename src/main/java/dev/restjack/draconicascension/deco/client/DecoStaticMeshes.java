package dev.restjack.draconicascension.deco.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.deco.DecoCrystalLook;
import dev.restjack.draconicascension.deco.DecoStaticGeo;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #365: the Decorative Crystal's static mesh: the Still look's frozen frame of each style and tier, captured once with
 * the very look code the block renderer runs ({@link DecoLooks}: the real models, their placements, the far look, the
 * tier colour) through {@link DecoCapture}, then placed on each face and lean ({@link DecoLooks#place}) as chunk-mesh
 * quads on the block atlas. Every texture the looks use is under {@code textures/block}, so every one is on the atlas.
 * <ul>
 *   <li>Still crystals: in the chunk mesh, through {@link DecoStaticModel} (no block entity, nothing a frame).</li>
 *   <li>Animated crystals past "Animated range": the same quads, drawn from GPU buffers by {@link DecoFarDraw}.</li>
 * </ul>
 * What the entity shader did a frame is kept in the quads: the level lighting in the vertex colour
 * ({@link DecoStaticGeo#diffuse}), full bright as the quad's light emission, a translucent face's back side as a second,
 * reversed quad (the entity pipelines draw both sides of translucent faces, the chunk mesh culls). Lines (the Weave gem's
 * edges) become thin tubes.
 * <p>
 * Made on the render thread when models are baked (the look code's scratch is render-thread only), from the atlas
 * sprites the baking had; a placed mesh is worked out the first time a chunk (or the far draw) asks for it, on any
 * thread (plain maths on the kept captures), and kept for the last {@link #CACHE} states.
 */
public final class DecoStaticMeshes {
    private DecoStaticMeshes() {}

    /** How the captured geometry is drawn by the entity pipelines, and so how it is baked. */
    private enum Kind { SOLID_LIT, TWO_SIDED_LIT, LINES, BLOCK }

    /** One captured quad in the real look's space (before the deco placement), on the atlas. */
    private record Raw(Kind kind, float[] xyz, float[] uv, int[] argb, float[] normal, TextureAtlasSprite sprite, ChunkSectionLayer layer,
                       int emission, boolean shade, Direction face) {}

    /** The textures (under {@code textures/block}) the looks draw with, by the render types they are used in. */
    private static final List<Identifier> TEXTURES = List.of(
            Identifier.fromNamespaceAndPath(MODID, "textures/block/crystal_far.png"),
            Identifier.withDefaultNamespace("textures/block/iron_block.png"),
            Identifier.withDefaultNamespace("textures/block/white_concrete.png"),
            Identifier.fromNamespaceAndPath(MODID, "textures/block/rift_rim.png"),
            Identifier.fromNamespaceAndPath(MODID, "textures/block/fusion_conductor_crystal.png"),
            Identifier.fromNamespaceAndPath(MODID, "textures/block/fusion_conductor_ring.png"),
            Identifier.fromNamespaceAndPath(MODID, "textures/block/fusion_conductor_beam.png"),
            Identifier.fromNamespaceAndPath(MODID, "textures/block/field_crystal_white.png"));
    private static final Identifier LINE_TEXTURE = Identifier.withDefaultNamespace("textures/block/white_concrete.png");

    /** The atlas sprite id of a {@code textures/block/x.png} texture: {@code block/x}. */
    static Identifier spriteId(Identifier texture) {
        String p = texture.getPath();
        return Identifier.fromNamespaceAndPath(texture.getNamespace(), p.substring("textures/".length(), p.length() - ".png".length()));
    }

    /** The sprites of {@link #TEXTURES}, from the last model baking (set on the baking thread). */
    private static volatile Map<Identifier, TextureAtlasSprite> sprites = Map.of();
    /** Per style and tier ({@code style * 4 + tier}): the captured quads; null before the first baking. */
    private static volatile Raw[][] looks;
    /**
     * Per style and tier: the GUI icon's box in the look's own space (min x y z, max x y z); null before the first baking
     * (#367). The whole look's box, except where the icon draws less of the look (#368: the Monitor's crystal alone).
     */
    private static volatile float[][] boxes;
    /** Kept placed meshes by key; read and written by chunk build threads. */
    static final int CACHE = 64;
    private static final Map<Integer, List<BakedQuad>> PLACED = new LinkedHashMap<>(CACHE, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, List<BakedQuad>> eldest) {
            return size() > CACHE;
        }
    };
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    /** Model baking (any thread): keeps the sprites the static mesh needs, and wraps the Still states' models. */
    static void onModifyBakingResult(ModelEvent.ModifyBakingResult e) {
        Map<Identifier, TextureAtlasSprite> s = new HashMap<>();
        for (Identifier t : TEXTURES) s.put(t, e.getTextureGetter().apply(spriteId(t)));
        sprites = Map.copyOf(s);
        DecoStaticModel.wrapModels(e);
    }

    /** Models are baked (render thread): captures every style and tier again, and forgets the placed and GPU meshes. */
    static void onBakingCompleted(ModelEvent.BakingCompleted e) {
        float[][] b = new float[DecoCrystalLook.STYLES.size() * 4][];
        Raw[][] l = capture(b);
        boxes = b;
        looks = l;
        synchronized (PLACED) {
            PLACED.clear();
        }
        DecoFarDraw.clear();
    }

    /**
     * The placed mesh of key {@link DecoStaticGeo#key} (style, tier, facing, tilt), or an empty list before the first
     * capture. The same list each time while it is kept.
     */
    public static List<BakedQuad> quads(int key) {
        Raw[][] l = looks;
        if (l == null) return List.of();
        synchronized (PLACED) {
            List<BakedQuad> q = PLACED.get(key);
            if (q != null) return q;
        }
        List<BakedQuad> q = place(l[DecoStaticGeo.keyStyle(key) * 4 + DecoStaticGeo.keyTier(key)], key);
        synchronized (PLACED) {
            PLACED.put(key, q);
        }
        return q;
    }

    /**
     * #367: the box around a style's GUI icon (its Still look in a tier, #368: the crystal alone where
     * {@link DecoStaticGeo#iconCrystalOnly}) in the look's own space (min x, y, z, max x, y, z), so the icon can fit the
     * crystal to its square; null before the first capture or for a look with no quads.
     */
    public static float[] box(int style, int tier) {
        float[][] b = boxes;
        int i = style * 4 + tier;
        return b == null || i < 0 || i >= b.length ? null : b[i];
    }

    private static float[] box(Raw[] raws) {
        if (raws.length == 0) return null;
        float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (Raw r : raws)
            for (int k = 0; k < r.xyz().length; k++) {
                b[k % 3] = Math.min(b[k % 3], r.xyz()[k]);
                b[3 + k % 3] = Math.max(b[3 + k % 3], r.xyz()[k]);
            }
        return b;
    }

    // ---------------------------------------------------------------- capture (render thread)

    private record TypeInfo(Kind kind, TextureAtlasSprite sprite, ChunkSectionLayer layer) {}

    private static Raw[][] capture(float[][] iconBoxes) {
        Map<RenderType, TypeInfo> types = new IdentityHashMap<>();
        for (Identifier t : TEXTURES) {
            TextureAtlasSprite s = sprites.get(t);
            if (s == null) continue;
            types.put(RenderTypes.entitySolid(t), new TypeInfo(Kind.SOLID_LIT, s, ChunkSectionLayer.SOLID));
            types.put(RenderTypes.entityTranslucent(t), new TypeInfo(Kind.TWO_SIDED_LIT, s, ChunkSectionLayer.TRANSLUCENT));
            types.put(RenderTypes.entityTranslucentEmissive(t), new TypeInfo(Kind.TWO_SIDED_LIT, s, ChunkSectionLayer.TRANSLUCENT));
        }
        TextureAtlasSprite white = sprites.get(LINE_TEXTURE);
        if (white != null) types.put(RenderTypes.linesTranslucent(), new TypeInfo(Kind.LINES, white, ChunkSectionLayer.TRANSLUCENT));

        DecoLooks looks = new DecoLooks(false);
        DecoLooks.Frame frame = new DecoLooks.Frame();
        Raw[][] out = new Raw[DecoCrystalLook.STYLES.size() * 4][];
        int quads = 0;
        for (int style = 0; style < DecoCrystalLook.STYLES.size(); style++)
            for (int tier = 0; tier < 4; tier++) {
                List<Raw> raws = new ArrayList<>();
                try {
                    DecoCapture cap = new DecoCapture();
                    looks.extract(frame, style, tier, DecoStaticGeo.stillTime(), 1F, false, DecoStaticGeo.WORLD_LIGHT);
                    looks.submit(frame, new PoseStack(), cap);
                    for (DecoCapture.Batch b : cap.batches) convert(b, types.get(b.type()), raws);
                    for (DecoCapture.BlockQuad bq : cap.blockQuads) raws.add(block(bq));
                    iconBoxes[style * 4 + tier] = box(raws.toArray(new Raw[0]));
                    if (DecoStaticGeo.iconCrystalOnly(style)) { // #368: the icon draws less than the look: its own box
                        DecoCapture icon = new DecoCapture();
                        looks.submitIcon(frame, new PoseStack(), icon);
                        List<Raw> iconRaws = new ArrayList<>();
                        for (DecoCapture.Batch b : icon.batches) convert(b, types.get(b.type()), iconRaws);
                        for (DecoCapture.BlockQuad bq : icon.blockQuads) iconRaws.add(block(bq));
                        iconBoxes[style * 4 + tier] = box(iconRaws.toArray(new Raw[0]));
                    }
                } catch (RuntimeException ex) {
                    DraconicAscension.LOG.error("Decorative Crystal (#365): the {} style's static mesh could not be made", DecoCrystalLook.STYLES.get(style), ex);
                    raws.clear();
                }
                frame.clear();
                out[style * 4 + tier] = raws.toArray(new Raw[0]);
                quads += raws.size();
            }
        DraconicAscension.LOG.debug("Decorative Crystal (#365): static meshes captured, {} quads in all", quads);
        return out;
    }

    private static void convert(DecoCapture.Batch b, TypeInfo t, List<Raw> out) {
        if (t == null) {
            if (b.count() > 0 && WARNED.add(String.valueOf(b.type())))
                DraconicAscension.LOG.warn("Decorative Crystal (#365): {} is not baked into the static mesh", b.type());
            return;
        }
        if (t.kind() == Kind.LINES) {
            for (int i = 0; i + 1 < b.count(); i += 2) {
                float[][] tube = DecoStaticGeo.tube(b.xyz()[i * 3], b.xyz()[i * 3 + 1], b.xyz()[i * 3 + 2],
                        b.xyz()[i * 3 + 3], b.xyz()[i * 3 + 4], b.xyz()[i * 3 + 5], DecoStaticGeo.LINE_HALF);
                if (tube == null) continue;
                int argb = b.argb()[i]; // lines are drawn unlit and with no light map: full bright
                for (int k = 0; k < 4; k++) {
                    float[] xyz = new float[12], n = new float[12];
                    System.arraycopy(tube[0], k * 12, xyz, 0, 12);
                    for (int c = 0; c < 4; c++) System.arraycopy(tube[1], k * 3, n, c * 3, 3);
                    out.add(new Raw(Kind.LINES, xyz, atlasUv(new float[]{0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F}, t.sprite()),
                            new int[]{argb, argb, argb, argb}, n, t.sprite(), t.layer(), 15, false, null));
                }
            }
            return;
        }
        for (int i = 0; i + 3 < b.count(); i += 4) {
            float[] xyz = new float[12], uv = new float[8], n = new float[12];
            int[] argb = new int[4];
            System.arraycopy(b.xyz(), i * 3, xyz, 0, 12);
            System.arraycopy(b.uv(), i * 2, uv, 0, 8);
            System.arraycopy(b.normal(), i * 3, n, 0, 12);
            System.arraycopy(b.argb(), i, argb, 0, 4);
            DecoStaticGeo.wrapUv(uv, 0);
            out.add(new Raw(t.kind(), xyz, atlasUv(uv, t.sprite()), argb, n, t.sprite(), t.layer(), DecoStaticGeo.emission(b.light()[i]), false, null));
        }
    }

    private static float[] atlasUv(float[] uv, TextureAtlasSprite s) {
        for (int k = 0; k < 4; k++) {
            uv[k * 2] = s.getU(uv[k * 2]);
            uv[k * 2 + 1] = s.getV(uv[k * 2 + 1]);
        }
        return uv;
    }

    private static Raw block(DecoCapture.BlockQuad bq) {
        BakedQuad q = bq.quad();
        float[] uv = new float[8];
        int[] argb = new int[4];
        for (int k = 0; k < 4; k++) {
            uv[k * 2] = UVPair.unpackU(q.packedUV(k));
            uv[k * 2 + 1] = UVPair.unpackV(q.packedUV(k));
            argb[k] = q.bakedColors().color(k);
        }
        Vector3f d = new Vector3f(bq.face().getUnitVec3f());
        float[] n = {d.x, d.y, d.z, d.x, d.y, d.z, d.x, d.y, d.z, d.x, d.y, d.z};
        BakedQuad.MaterialInfo m = q.materialInfo();
        int emission = Math.max(m.lightEmission(), DecoStaticGeo.emission(bq.light()));
        return new Raw(Kind.BLOCK, bq.xyz(), uv, argb, n, m.sprite(), m.layer(), emission, m.shade(), bq.face());
    }

    // ---------------------------------------------------------------- placement (any thread)

    /** The captured quads placed for {@code key}: on the face, leaned, moved by the style's shift, as the renderer placed them. */
    private static List<BakedQuad> place(Raw[] raws, int key) {
        PoseStack pose = new PoseStack();
        DecoLooks.place(pose, Direction.values()[DecoStaticGeo.keyFacing(key)], DecoStaticGeo.keyTilted(key), DecoStaticGeo.keyStyle(key));
        float[] m = pose.last().pose().get(new float[16]), nm = pose.last().normal().get(new float[9]);
        List<BakedQuad> out = new ArrayList<>(raws.length * 2);
        float[] xyz = new float[12], n = new float[12];
        int[] lit = new int[4], back = new int[4];
        for (Raw r : raws) {
            for (int k = 0; k < 4; k++) {
                DecoStaticGeo.placePoint(m, r.xyz(), k * 3, xyz, k * 3);
                DecoStaticGeo.placeNormal(nm, r.normal(), k * 3, n, k * 3);
            }
            switch (r.kind()) {
                case SOLID_LIT -> {
                    for (int k = 0; k < 4; k++) lit[k] = DecoStaticGeo.shade(r.argb()[k], DecoStaticGeo.diffuse(n[k * 3], n[k * 3 + 1], n[k * 3 + 2]));
                    out.add(quad(xyz, r.uv(), lit, r, false, faceOf(xyz, n)));
                }
                case TWO_SIDED_LIT -> {
                    for (int k = 0; k < 4; k++) {
                        lit[k] = DecoStaticGeo.shade(r.argb()[k], DecoStaticGeo.diffuse(n[k * 3], n[k * 3 + 1], n[k * 3 + 2]));
                        back[k] = DecoStaticGeo.shade(r.argb()[k], DecoStaticGeo.diffuse(-n[k * 3], -n[k * 3 + 1], -n[k * 3 + 2]));
                    }
                    int face = faceOf(xyz, n);
                    out.add(quad(xyz, r.uv(), lit, r, false, face));
                    out.add(quad(xyz, r.uv(), back, r, true, Direction.from3DDataValue(face).getOpposite().get3DDataValue()));
                }
                case LINES -> out.add(quad(xyz, r.uv(), r.argb(), r, false, faceOf(xyz, n)));
                case BLOCK -> {
                    Vector3f d = new Vector3f();
                    pose.last().transformNormal(r.face().getUnitVec3f(), d);
                    out.add(quad(xyz, r.uv(), r.argb(), r, false, Direction.getApproximateNearest(d.x, d.y, d.z).get3DDataValue()));
                }
            }
        }
        return List.copyOf(out);
    }

    /** The face of a placed quad, from its winding (or its first normal for a quad with no area). */
    private static int faceOf(float[] xyz, float[] n) {
        float[] w = DecoStaticGeo.windingNormal(xyz, 0);
        if (w[0] == 0 && w[1] == 0 && w[2] == 0) w = new float[]{n[0], n[1], n[2]};
        return DecoStaticGeo.face(w[0], w[1], w[2]);
    }

    /**
     * One chunk quad (Direction's 3D data values are the ordinals: down, up, north, south, west, east). {@code reversed}:
     * the corners in the other order, the back side of a translucent face.
     */
    private static BakedQuad quad(float[] xyz, float[] uv, int[] argb, Raw r, boolean reversed, int face) {
        Vector3f[] p = new Vector3f[4];
        long[] puv = new long[4];
        int[] c = new int[4];
        for (int k = 0; k < 4; k++) {
            int s = reversed ? 3 - k : k;
            p[k] = new Vector3f(xyz[s * 3], xyz[s * 3 + 1], xyz[s * 3 + 2]);
            puv[k] = UVPair.pack(uv[s * 2], uv[s * 2 + 1]);
            c[k] = argb[s];
        }
        boolean translucent = r.layer() == ChunkSectionLayer.TRANSLUCENT;
        RenderType item = translucent ? Sheets.translucentBlockItemSheet() : Sheets.cutoutBlockItemSheet();
        BakedQuad.MaterialInfo info = new BakedQuad.MaterialInfo(r.sprite(), r.layer(), item, -1, r.shade(), r.emission(), false);
        Direction d = Direction.from3DDataValue(face);
        return new BakedQuad(p[0], p[1], p[2], p[3], puv[0], puv[1], puv[2], puv[3], d, info,
                BakedNormals.of(BakedNormals.pack(d.getUnitVec3f())), BakedColors.of(c[0], c[1], c[2], c[3]));
    }
}
