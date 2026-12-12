package dev.restjack.draconicascension.rift.client;

import com.brandon3055.draconicevolution.api.energy.IENetEffectTile;
import com.brandon3055.draconicevolution.client.render.effect.CrystalFXBase;
import com.brandon3055.draconicevolution.client.render.effect.CrystalFXRenderer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;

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
