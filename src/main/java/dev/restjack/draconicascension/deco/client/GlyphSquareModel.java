package dev.restjack.draconicascension.deco.client;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

import dev.restjack.draconicascension.deco.Deco;
import dev.restjack.draconicascension.deco.GlyphRules;
import dev.restjack.draconicascension.deco.GlyphTileBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import org.jspecify.annotations.Nullable;

/**
 * #363: a Glyph Tile in a rune square shows its slice of the square's big rune. This model wraps the baked model of
 * every joined state (part above 0): the top face of the carved base and of the glow overlay are pointed at the slice of
 * the big textures ({@code block/deco/glyph_square/<rune>_<tier>_<n>} and {@code glow_<rune>_<tier>_<n>}, from
 * tools/make_deco_glyphs.py) for the tile's place. The sides, the tint (glow level) and the light stay as the #356
 * models have them, so no model file per place is needed. Single tiles are not wrapped.
 */
public final class GlyphSquareModel extends DelegateBlockStateModel {
    private final TextureAtlasSprite top, glow, bigTop, bigGlow;
    private final int n, ox, oz;

    private GlyphSquareModel(BlockStateModel delegate, TextureAtlasSprite top, TextureAtlasSprite glow,
                             TextureAtlasSprite bigTop, TextureAtlasSprite bigGlow, int part) {
        super(delegate);
        this.top = top;
        this.glow = glow;
        this.bigTop = bigTop;
        this.bigGlow = bigGlow;
        this.n = GlyphRules.size(part);
        this.ox = GlyphRules.offX(part);
        this.oz = GlyphRules.offZ(part);
    }

    private static Identifier tex(String path) {
        return Identifier.fromNamespaceAndPath(MODID, "block/deco/" + path);
    }

    /** Wraps the baked model of every joined state of every Glyph Tile. */
    static void wrapModels(ModelEvent.ModifyBakingResult e) {
        var result = e.getBakingResult();
        Function<Identifier, TextureAtlasSprite> sprites = e.getTextureGetter();
        for (int i = 0; i < Deco.TIERS.length; i++) {
            String t = Deco.TIERS[i];
            for (BlockState s : Deco.GLYPHS.get(i).get().getStateDefinition().getPossibleStates()) {
                int part = s.getValue(GlyphTileBlock.PART);
                if (part == 0) continue;
                String r = GlyphRules.RUNE_KEYS[s.getValue(GlyphTileBlock.RUNE)];
                int size = GlyphRules.size(part);
                TextureAtlasSprite top = sprites.apply(tex("glyph_" + r + "_" + t)), glow = sprites.apply(tex("glyph_glow_" + r + "_" + t));
                TextureAtlasSprite bigTop = sprites.apply(tex("glyph_square/" + r + "_" + t + "_" + size));
                TextureAtlasSprite bigGlow = sprites.apply(tex("glyph_square/glow_" + r + "_" + t + "_" + size));
                result.blockStateModels().computeIfPresent(s, (k, m) -> new GlyphSquareModel(m, top, glow, bigTop, bigGlow, part));
            }
        }
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        List<BlockStateModelPart> own = new ArrayList<>();
        delegate.collectParts(level, pos, state, random, own);
        for (BlockStateModelPart p : own) parts.add(new Slice(p, this));
    }

    /** The quad with its texture moved to this tile's slice of the big texture, or the quad itself if it is not a top. */
    BakedQuad slice(BakedQuad q) {
        if (q.direction() != Direction.UP) return q;
        TextureAtlasSprite from = q.materialInfo().sprite(), to;
        if (from == top) to = bigTop;
        else if (from == glow) to = bigGlow;
        else return q;
        long[] uv = new long[4];
        for (int v = 0; v < 4; v++) {
            float u = UVPair.unpackU(q.packedUV(v)), w = UVPair.unpackV(q.packedUV(v));
            float fu = (u - from.getU0()) / (from.getU1() - from.getU0()), fv = (w - from.getV0()) / (from.getV1() - from.getV0());
            uv[v] = UVPair.pack(to.getU((ox + fu) / n), to.getV((oz + fv) / n)); // up face: u runs east (x), v south (z)
        }
        BakedQuad.MaterialInfo m = q.materialInfo();
        return new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(), uv[0], uv[1], uv[2], uv[3], q.direction(),
                new BakedQuad.MaterialInfo(to, m.layer(), m.itemRenderType(), m.tintIndex(), m.shade(), m.lightEmission()));
    }

    /** A part whose top quads show the slice. */
    private record Slice(BlockStateModelPart part, GlyphSquareModel model) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            List<BakedQuad> quads = part.getQuads(direction);
            List<BakedQuad> out = null;
            for (int i = 0; i < quads.size(); i++) {
                BakedQuad q = quads.get(i), s = model.slice(q);
                if (s != q && out == null) out = new ArrayList<>(quads.subList(0, i));
                if (out != null) out.add(s);
            }
            return out == null ? quads : out;
        }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() {
            return part.useAmbientOcclusion();
        }

        @Override
        public TriState ambientOcclusion() {
            return part.ambientOcclusion();
        }

        @Override
        public Material.Baked particleMaterial() {
            return part.particleMaterial();
        }

        @Override
        public int materialFlags() {
            return part.materialFlags();
        }
    }
}
