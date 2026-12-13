package dev.restjack.draconicascension.vault.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.deco.DecoStaticGeo;
import dev.restjack.draconicascension.vault.RiftVaults;
import dev.restjack.draconicascension.vault.VaultBlock;
import dev.restjack.draconicascension.vault.VaultTile;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * #480: a placed Rift Vault's body in the chunk mesh, so the vault shows at any distance (it used to be drawn only by the
 * block renderer, which the game stops past 64 blocks: the whole vault vanished). The blockstate's model (particle only)
 * plus the base, and the lid and latch while the lid is shut and still ({@link VaultTile#LID_IN_CHUNK}); the block
 * renderer draws the lid while it moves or stands open, and the inlays, gem and swirl up close.
 * <p>
 * The quads are the renderer's own parts ({@link VaultLook#staticParts}) on the same texture, which is under
 * {@code textures/block} and so on the block atlas. They keep the entity look: the level light's shading by face is in
 * the vertex colour ({@link DecoStaticGeo#diffuse}, as #365's crystals), no ambient occlusion, so the lid looks the same
 * whether the chunk or the renderer draws it. Made when models are baked, once per tier, half and facing.
 */
final class VaultStaticModel extends DelegateBlockStateModel {
    /** The base's quads, and the base's with the lid's, as parts: [0] culled by the block below (the base's bottom), [1] never. */
    private final Body base, shut;

    private VaultStaticModel(BlockStateModel delegate, Body base, Body shut) {
        super(delegate);
        this.base = base;
        this.shut = shut;
    }

    /** Model baking: wraps every Rift Vault state's model (the four tiers and the Creative Vault). */
    static void wrapModels(ModelEvent.ModifyBakingResult e) {
        var models = e.getBakingResult().blockStateModels();
        Function<Identifier, TextureAtlasSprite> sprites = e.getTextureGetter();
        Map<String, Body[]> made = new HashMap<>();
        List<VaultBlock> blocks = new ArrayList<>();
        for (var b : RiftVaults.BLOCKS) blocks.add(b.get());
        blocks.add(RiftVaults.CREATIVE.get());
        for (VaultBlock block : blocks)
            for (BlockState s : block.getStateDefinition().getPossibleStates()) {
                Direction facing = s.getValue(VaultBlock.FACING);
                int half = halfOf(s.getValue(VaultBlock.TYPE));
                Body[] bodies = made.computeIfAbsent(block.tier + "/" + half + "/" + facing, k -> bodies(block.tier, half, facing, sprites));
                models.computeIfPresent(s, (k, m) -> new VaultStaticModel(m, bodies[0], bodies[1]));
            }
    }

    /** The renderer's half: 0 single, 1 a RIGHT half (partner at +x in model space), 2 a LEFT half. */
    static int halfOf(ChestType type) {
        return switch (type) {
            case SINGLE -> 0;
            case RIGHT -> 1;
            case LEFT -> 2;
        };
    }

    private static Body[] bodies(int tier, int half, Direction facing, Function<Identifier, TextureAtlasSprite> sprites) {
        TextureAtlasSprite sprite = sprites.apply(spriteId(VaultLook.bodyTexture(tier, half)));
        ModelPart[] parts = VaultLook.staticParts(half);
        List<BakedQuad> base = quads(parts[0], facing, sprite), lid = quads(parts[1], facing, sprite);
        List<BakedQuad> all = new ArrayList<>(base);
        all.addAll(lid);
        return new Body[]{Body.of(base, sprite), Body.of(all, sprite)};
    }

    /** The atlas sprite id of a {@code textures/block/x.png} texture: {@code block/x}. */
    static Identifier spriteId(Identifier texture) {
        String p = texture.getPath();
        return Identifier.fromNamespaceAndPath(texture.getNamespace(), p.substring("textures/".length(), p.length() - ".png".length()));
    }

    /** One part's cubes, turned to the facing as the renderer turns them, as chunk quads on the atlas. */
    private static List<BakedQuad> quads(ModelPart part, Direction facing, TextureAtlasSprite sprite) {
        PoseStack pose = new PoseStack();
        VaultLook.turn(pose, facing);
        Recorder r = new Recorder();
        part.render(pose, r, 0, OverlayTexture.NO_OVERLAY);
        List<BakedQuad> out = new ArrayList<>();
        float[] v = r.v.toFloatArray();
        for (int q = 0; q + 4 * Recorder.STRIDE <= v.length; q += 4 * Recorder.STRIDE) out.add(quad(v, q, sprite));
        return out;
    }

    /** One quad from 4 recorded corners (x y z u v nx ny nz each). */
    private static BakedQuad quad(float[] v, int o, TextureAtlasSprite sprite) {
        Vector3f[] p = new Vector3f[4];
        long[] uv = new long[4];
        float nx = v[o + 5], ny = v[o + 6], nz = v[o + 7];
        int colour = DecoStaticGeo.shade(0xFFFFFFFF, DecoStaticGeo.diffuse(nx, ny, nz));
        for (int k = 0; k < 4; k++) {
            int i = o + k * Recorder.STRIDE;
            p[k] = new Vector3f(v[i], v[i + 1], v[i + 2]);
            uv[k] = UVPair.pack(sprite.getU(v[i + 3]), sprite.getV(v[i + 4]));
        }
        Direction d = Direction.from3DDataValue(DecoStaticGeo.face(nx, ny, nz));
        BakedQuad.MaterialInfo info = new BakedQuad.MaterialInfo(sprite, ChunkSectionLayer.CUTOUT, Sheets.cutoutBlockItemSheet(), -1, false, 0, false);
        return new BakedQuad(p[0], p[1], p[2], p[3], uv[0], uv[1], uv[2], uv[3], d, info,
                BakedNormals.of(BakedNormals.pack(d.getUnitVec3f())), BakedColors.of(colour, colour, colour, colour));
    }

    /** True for a quad on the block's floor facing down: the block below hides it. */
    static boolean onFloor(BakedQuad q) {
        return q.direction() == Direction.DOWN && q.position0().y() < 1e-4F && q.position1().y() < 1e-4F && q.position2().y() < 1e-4F
                && q.position3().y() < 1e-4F;
    }

    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
        delegate.collectParts(random, parts);
        parts.add(shut);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        delegate.collectParts(level, pos, state, random, parts);
        Boolean lidIn = level.getModelData(pos).get(VaultTile.LID_IN_CHUNK);
        parts.add(Boolean.FALSE.equals(lidIn) ? base : shut);
    }

    /** One body: the floor quads (culled by the block below) and the rest; flat lit, its shading in the quads. */
    private record Body(List<BakedQuad> floor, List<BakedQuad> rest, Material.Baked particle) implements BlockStateModelPart {
        static Body of(List<BakedQuad> quads, TextureAtlasSprite sprite) {
            List<BakedQuad> floor = new ArrayList<>(), rest = new ArrayList<>();
            for (BakedQuad q : quads) (onFloor(q) ? floor : rest).add(q);
            return new Body(List.copyOf(floor), List.copyOf(rest), new Material.Baked(sprite, false));
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            if (direction == null) return rest;
            return direction == Direction.DOWN ? floor : List.of();
        }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() {
            return false;
        }

        @Override
        public TriState ambientOcclusion() {
            return TriState.FALSE;
        }

        @Override
        public Material.Baked particleMaterial() {
            return particle;
        }

        @Override
        public int materialFlags() {
            return 0;
        }
    }

    /** Records what a model part writes: per corner x y z (blocks), u v (0-1 of the texture), normal. */
    private static final class Recorder implements VertexConsumer {
        static final int STRIDE = 8;
        final it.unimi.dsi.fastutil.floats.FloatArrayList v = new it.unimi.dsi.fastutil.floats.FloatArrayList();

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float vv, int overlayCoords, int lightCoords, float nx, float ny, float nz) {
            v.add(x);
            v.add(y);
            v.add(z);
            v.add(u);
            v.add(vv);
            v.add(nx);
            v.add(ny);
            v.add(nz);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            throw new UnsupportedOperationException("#480: model parts write whole corners");
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int color) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }
}
