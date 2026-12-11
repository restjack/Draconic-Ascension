package dev.restjack.draconicascension.deco.client;

import dev.restjack.draconicascension.deco.Deco;
import dev.restjack.draconicascension.deco.DecoCrystalBlock;
import dev.restjack.draconicascension.deco.DecoStaticGeo;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * #365: a Still Decorative Crystal's block model: its base (the blockstate's model, unchanged) plus its crystal's static
 * mesh ({@link DecoStaticMeshes}) in the chunk mesh, so a Still crystal has no block entity and costs nothing a frame.
 * Every Still state (motion {@code still}) is wrapped when models are baked; Animated states keep the base only (their
 * look is the block renderer's, and past "Animated range" {@link DecoFarDraw}'s).
 */
final class DecoStaticModel extends DelegateBlockStateModel {
    private final int key;

    private DecoStaticModel(BlockStateModel delegate, int key) {
        super(delegate);
        this.key = key;
    }

    static void wrapModels(ModelEvent.ModifyBakingResult e) {
        var models = e.getBakingResult().blockStateModels();
        for (BlockState s : Deco.CRYSTAL.get().getStateDefinition().getPossibleStates()) {
            if (s.getValue(DecoCrystalBlock.MOTION).animated()) continue;
            int key = keyOf(s);
            models.computeIfPresent(s, (k, m) -> new DecoStaticModel(m, key));
        }
    }

    /** The static mesh key of a crystal's state. */
    static int keyOf(BlockState s) {
        return DecoStaticGeo.key(s.getValue(DecoCrystalBlock.STYLE).ordinal(), s.getValue(DecoCrystalBlock.TIER).ordinal(),
                s.getValue(DecoCrystalBlock.FACING).get3DDataValue(), s.getValue(DecoCrystalBlock.TILTED));
    }

    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
        delegate.collectParts(random, parts);
        addCrystal(parts);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        delegate.collectParts(level, pos, state, random, parts);
        addCrystal(parts);
    }

    private void addCrystal(List<BlockStateModelPart> parts) {
        List<BakedQuad> quads = DecoStaticMeshes.quads(key);
        if (!quads.isEmpty()) parts.add(new Crystal(quads, particleMaterial()));
    }

    @Override
    @SuppressWarnings("deprecation")
    public int materialFlags() {
        return delegate.materialFlags() | BakedQuad.FLAG_TRANSLUCENT;
    }

    @Override
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return delegate.materialFlags(level, pos, state) | BakedQuad.FLAG_TRANSLUCENT;
    }

    /** The crystal: every quad unculled (it is no cube), flat lit (no ambient occlusion), its light in the quads. */
    private record Crystal(List<BakedQuad> quads, Material.Baked particle) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            return direction == null ? quads : List.of();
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
            return BakedQuad.FLAG_TRANSLUCENT;
        }
    }
}
