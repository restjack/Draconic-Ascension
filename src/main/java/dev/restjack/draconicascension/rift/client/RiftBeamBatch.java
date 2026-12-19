package dev.restjack.draconicascension.rift.client;

import com.brandon3055.draconicevolution.api.energy.IENetEffectTile;
import com.brandon3055.draconicevolution.client.render.effect.CrystalFXBase;
import com.brandon3055.draconicevolution.client.render.effect.CrystalFXRenderer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/**
 * #427: many free Rift beams drawn as one DE effect. DE's {@link CrystalFXRenderer} makes, for every effect every
 * frame, a new render type with a copy of the shader settings (two weak-map entries) and later its own uniform buffer
 * and draw call. 200 Chaos Lance beams as 200 effects did that 200 times a frame, which piled up short-lived objects
 * and weak references for the garbage collector (the 1% low frames). In one batch it happens once a frame. Each beam
 * is still a {@link RiftBeamFX} that writes the same vertices with the same texture and shader, so it looks the same.
 * <p>
 * #426: the Rift Crystals' sky and link beams join one batch too ({@link #adopt}): each keeps its own crystal tile, and
 * goes when that crystal is gone, as DE's renderer dropped it before. DE drew its effects in the order of an identity
 * set (no set order), and the beams add their light (additive blend), so the batch's order changes nothing either.
 */
public final class RiftBeamBatch<A extends BlockEntity & IENetEffectTile> extends CrystalFXBase<A> {
    private final FxBatch<RiftBeamFX<?>> beams = new FxBatch<>(RiftBeamFX::isAlive);

    private RiftBeamBatch(ClientLevel level, A anchor) {
        super(level, anchor);
    }

    /** A new, empty batch on {@code anchor} (a stand-in tile, as for {@link RiftBeamFX#free}), handed to DE's renderer. */
    public static <A extends BlockEntity & IENetEffectTile> RiftBeamBatch<A> create(ClientLevel level, A anchor) {
        RiftBeamBatch<A> batch = new RiftBeamBatch<>(level, anchor);
        CrystalFXRenderer.add(batch);
        return batch;
    }

    /** A new free beam in this batch; aim it with {@link RiftBeamFX#aim} each client tick as for {@link RiftBeamFX#free}. */
    public RiftBeamFX<A> beam() {
        RiftBeamFX<A> fx = RiftBeamFX.detached(level, tile);
        beams.add(fx);
        return fx;
    }

    @Override
    public Identifier texture() {
        return RiftBeamFX.TEXTURE;
    }

    /**
     * #426: a beam made on its own tile (a Rift Crystal's) and drawn in this batch instead of as its own DE effect. Feed
     * it as before ({@code set} each client tick); it goes when not fed, or when its tile is removed.
     */
    public void adopt(RiftBeamFX<?> fx) {
        beams.add(fx);
    }

    /** DE ticks the batch; the batch ticks its beams as DE ticked each one before. */
    @Override
    public void tick() {
        super.tick();
        for (int i = 0; i < beams.size(); i++) {
            RiftBeamFX<?> fx = beams.live(i);
            if (fx == null) continue;
            if (!fx.belongsTo(level)) fx.remove(); // what DE's renderer did for an effect whose tile is gone
            else fx.tick();
        }
        beams.prune();
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        for (int i = 0; i < beams.size(); i++) {
            RiftBeamFX<?> fx = beams.live(i);
            if (fx != null) fx.render(buffer, camera, partialTicks);
        }
    }

    /** #598: scratch for {@link #cullBox}, reused every frame. */
    private final BeamBounds bounds = new BeamBounds();

    /**
     * #598: the box round all of this batch's beams, for Draconic's view check. Draconic 1.47 skips an effect whose
     * {@code cullBox} is out of view; the batch's own box is a small one at its stand-in tile, at the world's origin, so
     * without this the whole batch (Quarry swarm and crystal edges, Rift Crystal and Chaos Lance beams) vanished unless
     * the origin was on screen. Worked out when Draconic asks, each frame, from where the beams are now. No
     * {@code @Override}: Draconic 1.45, which DA compiles against, has no such method (it then goes unused).
     */
    public AABB cullBox() {
        bounds.reset();
        for (int i = 0; i < beams.size(); i++) {
            RiftBeamFX<?> fx = beams.live(i);
            if (fx != null) fx.addEnds(bounds);
        }
        if (bounds.empty()) return getBoundingBox();
        return new AABB(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ());
    }

    /** Ends the batch and every beam in it. */
    @Override
    public void remove() {
        for (int i = 0; i < beams.size(); i++) {
            RiftBeamFX<?> fx = beams.live(i);
            if (fx != null) fx.remove();
        }
        beams.clear();
        super.remove();
    }
}
