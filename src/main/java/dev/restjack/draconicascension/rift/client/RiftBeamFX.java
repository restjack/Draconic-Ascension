package dev.restjack.draconicascension.rift.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import codechicken.lib.math.MathHelper;
import codechicken.lib.vec.Quat;
import codechicken.lib.vec.Vector3;
import com.brandon3055.draconicevolution.client.render.effect.CrystalFXBase;
import com.brandon3055.draconicevolution.client.render.effect.CrystalFXRenderer;
import com.brandon3055.draconicevolution.api.energy.IENetEffectTile;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.client.RenderLod;
import dev.restjack.draconicascension.rift.RiftCrystalTile;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rift beams drawn exactly like Draconic's crystal-to-crystal energy beam: the same four crossed quads with the scrolling
 * beam texture and the glowing end cap, handed to DE's own {@link CrystalFXRenderer} (its effect shader and additive blend, which
 * Iris / Sodium / Embeddium already handle). The texture is DA's own white beam ({@code rift_beam.png}, #70, drawn by
 * tools/make_de_leftover_art.py; it used to be DE's "highlight" beam), tinted with the channel colour.
 * Width and brightness ease towards the flow level like DE's; a beam that stops being fed fades out within 4 ticks.
 * <p>
 * #374: generic over the tile it hangs on, so a beam with no Rift crystal behind it (the Chaos Lance's shot,
 * {@link #free}) is drawn by this same code. #427: many free beams can share one draw through {@link RiftBeamBatch}.
 */
public final class RiftBeamFX<T extends BlockEntity & IENetEffectTile> extends CrystalFXBase<T> {
    private Vector3 from, to;
    private float r, g, b, width, powerLevel;
    private boolean capFrom, capTo;

    private RiftBeamFX(ClientLevel level, T tile) {
        super(level, tile);
    }

    /** DA's beam: the beam across u 0.5..1 scrolling along v, the end glow in the corner u, v 0..0.53 (see the tool). */
    static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "textures/block/rift_beam.png");

    @Override
    public Identifier texture() {
        return TEXTURE;
    }

    /** Set where it runs and how it looks; {@code power} 0..1 (the beam eases towards it). */
    void set(Vector3 from, Vector3 to, int rgb, float width, float power, boolean capFrom, boolean capTo) {
        this.from = from;
        this.to = to;
        r = (rgb >> 16 & 255) / 255F;
        g = (rgb >> 8 & 255) / 255F;
        b = (rgb & 255) / 255F;
        this.width = width;
        this.capFrom = capFrom;
        this.capTo = capTo;
        if (!batched) { // #592: a batch's beams are drawn by the batch, never placed or culled on their own: no new boxes a tick
            setPos(from.x, from.y, from.z);
            setBoundingBox(new AABB(from.x, from.y, from.z, to.x, to.y, to.z));
        }
        updateFX(power);
    }

    /**
     * #374: a beam with no Rift crystal behind it (the Chaos Lance's shot). {@code anchor} is a stand-in tile that is
     * never placed. The caller aims it with {@link #aim} every client tick while it should show and stops to let it go
     * (gone within 4 ticks).
     */
    public static <A extends BlockEntity & IENetEffectTile> RiftBeamFX<A> free(ClientLevel level, A anchor) {
        RiftBeamFX<A> fx = new RiftBeamFX<>(level, anchor);
        CrystalFXRenderer.add(fx);
        return fx;
    }

    /**
     * #427: a free beam that is not handed to DE's renderer on its own: {@link RiftBeamBatch} ticks and draws it with
     * the rest of its batch, so many beams cost DE one draw a frame instead of one each.
     */
    static <A extends BlockEntity & IENetEffectTile> RiftBeamFX<A> detached(ClientLevel level, A anchor) {
        RiftBeamFX<A> fx = new RiftBeamFX<>(level, anchor);
        fx.batched = true;
        return fx;
    }

    /** #592: made by {@link RiftBeamBatch#beam}: only the batch ticks and draws it, so its position and box go unused. */
    private boolean batched;

    /** #598: this beam's two ends as last aimed, into its batch's view box ({@link RiftBeamBatch#cullBox}); none before the first aim. */
    void addEnds(BeamBounds box) {
        if (from == null || to == null) return;
        box.add(from.x, from.y, from.z);
        box.add(to.x, to.y, to.z);
    }

    /**
     * #374: where a {@link #free} beam runs and how it looks this tick, both ends capped. Unlike a crystal's beam its
     * brightness and width follow {@code power} at once (a shot is a flash, not a flow that eases in).
     */
    public void aim(Vector3 from, Vector3 to, int rgb, float width, float power) {
        aim(from, to, rgb, width, power, true, true);
    }

    /** #592: {@link #aim} with a glowing cap only at the ends asked for (a joint inside a chain of beams needs none). */
    public void aim(Vector3 from, Vector3 to, int rgb, float width, float power, boolean capFrom, boolean capTo) {
        set(from, to, rgb, width, power, capFrom, capTo);
        powerLevel = power;
    }

    /**
     * #375 part 5: re-aims a {@link #free} beam when it is drawn, at the frame's partial tick, so a beam held by a moving
     * player stays on the hand between client ticks (the Laser Drill's player-anchored beam). It may change {@code from}
     * and {@code to} in place (the vectors {@link #aim} last gave).
     */
    @FunctionalInterface
    public interface Follow {
        void at(float partialTicks, Vector3 from, Vector3 to);
    }

    private Follow follow;

    /** #375 part 5: see {@link Follow}; null to stop following. */
    public void follow(Follow f) {
        follow = f;
    }

    @Override
    public void tick() {
        super.tick();
        if (ticksTillDeath-- <= 0) remove();
        powerLevel = (float) MathHelper.approachExp(powerLevel, fxState, 0.1);
    }

    // #262: scratch for render(), reused every frame (it drew with about 25 new vectors a beam). Each is used at once, on
    // the render thread; the maths is the old copy() chain step for step, so the beam is the same.
    private final Vector3 source = new Vector3(), target = new Vector3(), dir = new Vector3(), a = new Vector3(), bb = new Vector3(),
            c = new Vector3(), d = new Vector3(), o = new Vector3(), axis = new Vector3(), p1 = new Vector3(), p2 = new Vector3(),
            p3 = new Vector3(), p4 = new Vector3(), span = new Vector3();
    private final Vector3[] sides = {a, bb, c, d};
    private final Quat turn = new Quat();

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        if (from == null || powerLevel <= 0.01F) return;
        if (follow != null) follow.at(partialTicks, from, to);
        float scale = width * powerLevel;
        Vec3 view = camera.position();
        source.set(from).subtract(view.x, view.y, view.z);
        target.set(to).subtract(view.x, view.y, view.z);
        dir.set(source).subtract(target).normalize();
        a.set(dir).perpendicular().normalize();
        bb.set(dir).crossProduct(a);
        turned(c, 45 * MathHelper.torad);
        turned(d, -45 * MathHelper.torad);
        float dist = 0.2F * (float) span.set(source).subtract(target).mag();
        float anim = (Minecraft.getInstance().level == null ? 0 : (ScreenClock.ticks(Minecraft.getInstance().level.getGameTime()) % 100_000) + ScreenClock.partialTick(partialTicks)) / -15F; // #376: still in shot mode
        float br = Math.min(1F, 0.35F + 0.65F * powerLevel);
        float cr = r * br, cg = g * br, cb = b * br;
        for (Vector3 p : sides) {
            o.set(p).multiply(scale);
            quad(buffer, p1.set(source).add(o), p2.set(target).add(o), p3.set(source).subtract(o), p4.set(target).subtract(o), anim, dist, cr, cg, cb);
        }
        if (capFrom) cap(buffer, camera, source, scale * 2, cr, cg, cb);
        if (capTo) cap(buffer, camera, target, scale * 2, cr, cg, cb);
    }

    /** {@code out} = bb turned by {@code angle} about dir, normalised: Vector3.rotate(angle, dir) without its new Quat and axis copy. */
    private void turned(Vector3 out, double angle) {
        out.set(bb);
        turn.setAroundAxis(axis.set(dir).normalize(), angle).rotate(out);
        out.normalize();
    }

    private static void quad(VertexConsumer buf, Vector3 p1, Vector3 p2, Vector3 p3, Vector3 p4, float anim, float dist, float r, float g, float b) {
        buf.addVertex((float) p1.x, (float) p1.y, (float) p1.z).setColor(r, g, b, 1F).setUv(0.5F, anim).setUv2(240, 240);
        buf.addVertex((float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, 1F).setUv(0.5F, dist + anim).setUv2(240, 240);
        buf.addVertex((float) p4.x, (float) p4.y, (float) p4.z).setColor(r, g, b, 1F).setUv(1.0F, dist + anim).setUv2(240, 240);
        buf.addVertex((float) p3.x, (float) p3.y, (float) p3.z).setColor(r, g, b, 1F).setUv(1.0F, anim).setUv2(240, 240);
    }

    // #427: scratch for cap(), reused every frame (DE's getRenderVectors made five new vectors and an array per cap).
    private final Vector3f[] corners = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
    private static final float[] CORNER_X = {-1F, 1F, 1F, -1F}, CORNER_Y = {-1F, -1F, 1F, 1F};

    /** The glowing end of a beam: a camera-facing quad of the texture's corner. */
    private void cap(VertexConsumer buf, Camera camera, Vector3 at, float scale, float r, float g, float b) {
        // the same steps as DE's getRenderVectors (turn by the camera, scale, move to the end), into the scratch corners
        Quaternionf turnToCamera = camera.rotation();
        Vector3f[] v = corners;
        for (int i = 0; i < 4; i++) v[i].set(CORNER_X[i], CORNER_Y[i], 0F).rotate(turnToCamera).mul(scale).add((float) at.x, (float) at.y, (float) at.z);
        float max = 0.53F;
        buf.addVertex(v[0].x(), v[0].y(), v[0].z()).setColor(r, g, b, 1F).setUv(max, max).setUv2(240, 240);
        buf.addVertex(v[1].x(), v[1].y(), v[1].z()).setColor(r, g, b, 1F).setUv(max, 0).setUv2(240, 240);
        buf.addVertex(v[2].x(), v[2].y(), v[2].z()).setColor(r, g, b, 1F).setUv(0, 0).setUv2(240, 240);
        buf.addVertex(v[3].x(), v[3].y(), v[3].z()).setColor(r, g, b, 1F).setUv(0, max).setUv2(240, 240);
    }

    // ------------------------------------------------------------------ which beams a crystal shows (client tick)

    private static final Map<RiftCrystalTile, Long2ObjectOpenHashMap<RiftBeamFX<RiftCrystalTile>>> BEAMS = new IdentityHashMap<>();

    /**
     * The sky beam's key in a crystal's beam map; a peer's is its offset's {@code asLong()}, never 0 (that offset is the
     * crystal itself). #262: long keys, so no key string is built per peer per tick.
     */
    private static final long UP = 0L;

    /**
     * Once a client tick per Rift crystal: the beam up into the centre of the portal ring (while it moves power and its
     * Sky beam is on; it ends at the ring), and thinner links to same-channel crystals nearby. Beams it no longer wants are simply not
     * fed and fade out. Job 21 (R1): a beam whose nearest point is more than {@link RenderLod#ANIMATED} blocks from the
     * player is not fed either, so far crystals stop drawing them.
     */
    public static void update(RiftCrystalTile tile) {
        if (!(tile.getLevel() instanceof ClientLevel level)) return;
        Long2ObjectOpenHashMap<RiftBeamFX<RiftCrystalTile>> mine = BEAMS.computeIfAbsent(tile, k -> new Long2ObjectOpenHashMap<>());
        mine.values().removeIf(fx -> !fx.isAlive());
        boolean online = tile.online() && tile.channel() != null || tile.isVoid();
        int flow = tile.flowLevel();
        if (online && flow > 0) {
            int rgb = tile.isVoid() && tile.channel() == null ? 0x8A4ADA : tile.colour();
            float power = 0.35F + flow * 0.08F;
            BlockPos p = tile.getBlockPos();
            double cx = p.getX() + 0.5, cz = p.getZ() + 0.5, y0 = p.getY() + RiftModel.centre(tile.tier()) + 0.2, ry = p.getY() + RiftModel.portalY(tile.tier());
            var player = Minecraft.getInstance().player;
            double ex = player == null ? cx : player.getX(), ey = player == null ? y0 : player.getY(), ez = player == null ? cz : player.getZ();
            if (tile.beam() && near(ex, ey, ez, cx, y0, cz, cx, ry, cz)) {
                beam(level, tile, mine, UP).set(new Vector3(cx, y0, cz), new Vector3(cx, ry, cz), rgb, 0.06F, power, true, true);
            }
            for (BlockPos o : tile.peers()) {
                double py = RiftModel.centre(tile.tier());
                if (!near(ex, ey, ez, cx, p.getY() + py, cz, cx + o.getX(), p.getY() + o.getY() + py, cz + o.getZ())) continue;
                beam(level, tile, mine, o.asLong()).set(new Vector3(cx, p.getY() + py, cz),
                        new Vector3(cx + o.getX(), p.getY() + o.getY() + py, cz + o.getZ()), rgb, 0.03F, power, true, true);
            }
        }
        if (mine.isEmpty()) BEAMS.remove(tile);
        if (BEAMS.isEmpty()) endCrystalBatch(); // #426: no empty effect left for DE to walk every frame
    }

    /** Within the LOD distance of the beam a-b (its nearest point), seen from e. */
    private static boolean near(double ex, double ey, double ez, double ax, double ay, double az, double bx, double by, double bz) {
        return RenderLod.within(RenderLod.segmentDistSq(ex, ey, ez, ax, ay, az, bx, by, bz), RenderLod.ANIMATED);
    }

    private static RiftBeamFX<RiftCrystalTile> beam(ClientLevel level, RiftCrystalTile tile, Long2ObjectOpenHashMap<RiftBeamFX<RiftCrystalTile>> mine, long key) {
        RiftBeamFX<RiftCrystalTile> fx = mine.get(key);
        if (fx == null || !fx.isAlive()) {
            fx = new RiftBeamFX<>(level, tile);
            mine.put(key, fx);
            crystalBatch(level).adopt(fx);
        }
        return fx;
    }

    /**
     * #426: every Rift Crystal beam of the level in one DE effect ({@link RiftBeamBatch}), as #427 did for the Chaos
     * Lance: DE's renderer made a new render type, two weak-map entries, a uniform buffer and a draw call for each effect
     * every frame, so a channel of linked crystals paid that once per sky beam and per link.
     */
    private static RiftBeamBatch<dev.restjack.draconicascension.lance.client.BeamAnchor> crystalBatch;
    private static ClientLevel crystalBatchLevel;

    private static RiftBeamBatch<dev.restjack.draconicascension.lance.client.BeamAnchor> crystalBatch(ClientLevel level) {
        if (crystalBatch == null || !crystalBatch.isAlive() || crystalBatchLevel != level) {
            endCrystalBatch();
            crystalBatch = RiftBeamBatch.create(level, new dev.restjack.draconicascension.lance.client.BeamAnchor());
            crystalBatchLevel = level;
        }
        return crystalBatch;
    }

    private static void endCrystalBatch() {
        if (crystalBatch != null) crystalBatch.remove();
        crystalBatch = null;
        crystalBatchLevel = null;
    }

    /** Audit L29: forgotten on logout (the particles die with the level; this drops the tiles they point at). */
    public static void clear() {
        BEAMS.clear();
        endCrystalBatch();
    }

    /** Forget crystals that are gone (their beams die on their own). */
    public static void forget(RiftCrystalTile tile) {
        Long2ObjectOpenHashMap<RiftBeamFX<RiftCrystalTile>> mine = BEAMS.remove(tile);
        if (mine != null) new ArrayList<>(mine.values()).forEach(RiftBeamFX::remove);
        if (BEAMS.isEmpty()) endCrystalBatch();
    }
}
