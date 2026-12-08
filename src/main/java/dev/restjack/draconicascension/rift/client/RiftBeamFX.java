package dev.restjack.draconicascension.rift.client;

import codechicken.lib.math.MathHelper;
import codechicken.lib.vec.Vector3;
import com.brandon3055.draconicevolution.client.render.effect.CrystalFXBase;
import com.brandon3055.draconicevolution.client.render.effect.CrystalFXRenderer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.client.RenderLod;
import dev.restjack.draconicascension.rift.RiftCrystalTile;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Rift beams drawn exactly like Draconic's crystal-to-crystal energy beam: the same four crossed quads with the scrolling
 * beam texture and the glowing end cap, handed to DE's own {@link CrystalFXRenderer} (its effect shader and additive blend, which
 * Iris / Sodium / Embeddium already handle). The texture is DA's own white beam ({@code rift_beam.png}, #70, drawn by
 * tools/make_de_leftover_art.py; it used to be DE's "highlight" beam), tinted with the channel colour.
 * Width and brightness ease towards the flow level like DE's; a beam that stops being fed fades out within 4 ticks.
 */
public final class RiftBeamFX extends CrystalFXBase<RiftCrystalTile> {
    private Vector3 from, to;
    private float r, g, b, width, powerLevel;
    private boolean capFrom, capTo;

    private RiftBeamFX(ClientLevel level, RiftCrystalTile tile) {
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
        setPos(from.x, from.y, from.z);
        setBoundingBox(new AABB(from.x, from.y, from.z, to.x, to.y, to.z));
        updateFX(power);
    }

    @Override
    public void tick() {
        super.tick();
        if (ticksTillDeath-- <= 0) remove();
        powerLevel = (float) MathHelper.approachExp(powerLevel, fxState, 0.1);
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        if (from == null || powerLevel <= 0.01F) return;
        float scale = width * powerLevel;
        Vec3 view = camera.position();
        Vector3 source = from.copy().subtract(view.x, view.y, view.z);
        Vector3 target = to.copy().subtract(view.x, view.y, view.z);
        Vector3 dir = source.copy().subtract(target).normalize();
        Vector3 a = dir.copy().perpendicular().normalize();
        Vector3 bb = dir.copy().crossProduct(a);
        Vector3 c = bb.copy().rotate(45 * MathHelper.torad, dir).normalize();
        Vector3 d = bb.copy().rotate(-45 * MathHelper.torad, dir).normalize();
        float dist = 0.2F * (float) source.copy().subtract(target).mag();
        float anim = (Minecraft.getInstance().level == null ? 0 : (Minecraft.getInstance().level.getGameTime() % 100_000) + partialTicks) / -15F;
        float br = Math.min(1F, 0.35F + 0.65F * powerLevel);
        float cr = r * br, cg = g * br, cb = b * br;
        for (Vector3 p : new Vector3[]{a, bb, c, d}) {
            Vector3 o = p.copy().multiply(scale);
            quad(buffer, source.copy().add(o), target.copy().add(o), source.copy().subtract(o), target.copy().subtract(o), anim, dist, cr, cg, cb);
        }
        if (capFrom) cap(buffer, camera, source, scale * 2, cr, cg, cb);
        if (capTo) cap(buffer, camera, target, scale * 2, cr, cg, cb);
    }

    private static void quad(VertexConsumer buf, Vector3 p1, Vector3 p2, Vector3 p3, Vector3 p4, float anim, float dist, float r, float g, float b) {
        buf.addVertex((float) p1.x, (float) p1.y, (float) p1.z).setColor(r, g, b, 1F).setUv(0.5F, anim).setUv2(240, 240);
        buf.addVertex((float) p2.x, (float) p2.y, (float) p2.z).setColor(r, g, b, 1F).setUv(0.5F, dist + anim).setUv2(240, 240);
        buf.addVertex((float) p4.x, (float) p4.y, (float) p4.z).setColor(r, g, b, 1F).setUv(1.0F, dist + anim).setUv2(240, 240);
        buf.addVertex((float) p3.x, (float) p3.y, (float) p3.z).setColor(r, g, b, 1F).setUv(1.0F, anim).setUv2(240, 240);
    }

    /** The glowing end of a beam: a camera-facing quad of the texture's corner. */
    private void cap(VertexConsumer buf, Camera camera, Vector3 at, float scale, float r, float g, float b) {
        Vector3f[] v = getRenderVectors(camera, (float) at.x, (float) at.y, (float) at.z, scale);
        float max = 0.53F;
        buf.addVertex(v[0].x(), v[0].y(), v[0].z()).setColor(r, g, b, 1F).setUv(max, max).setUv2(240, 240);
        buf.addVertex(v[1].x(), v[1].y(), v[1].z()).setColor(r, g, b, 1F).setUv(max, 0).setUv2(240, 240);
        buf.addVertex(v[2].x(), v[2].y(), v[2].z()).setColor(r, g, b, 1F).setUv(0, 0).setUv2(240, 240);
        buf.addVertex(v[3].x(), v[3].y(), v[3].z()).setColor(r, g, b, 1F).setUv(0, max).setUv2(240, 240);
    }

    // ------------------------------------------------------------------ which beams a crystal shows (client tick)

    private static final Map<RiftCrystalTile, Map<String, RiftBeamFX>> BEAMS = new IdentityHashMap<>();

    /**
     * Once a client tick per Rift crystal: the beam up into the centre of the portal ring (while it moves power and its
     * Sky beam is on; it ends at the ring), and thinner links to same-channel crystals nearby. Beams it no longer wants are simply not
     * fed and fade out. Job 21 (R1): a beam whose nearest point is more than {@link RenderLod#ANIMATED} blocks from the
     * player is not fed either, so far crystals stop drawing them.
     */
    public static void update(RiftCrystalTile tile) {
        if (!(tile.getLevel() instanceof ClientLevel level)) return;
        Map<String, RiftBeamFX> mine = BEAMS.computeIfAbsent(tile, k -> new HashMap<>());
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
                beam(level, tile, mine, "up").set(new Vector3(cx, y0, cz), new Vector3(cx, ry, cz), rgb, 0.06F, power, true, true);
            }
            for (BlockPos o : tile.peers()) {
                double py = RiftModel.centre(tile.tier());
                if (!near(ex, ey, ez, cx, p.getY() + py, cz, cx + o.getX(), p.getY() + o.getY() + py, cz + o.getZ())) continue;
                beam(level, tile, mine, "peer" + o.asLong()).set(new Vector3(cx, p.getY() + py, cz),
                        new Vector3(cx + o.getX(), p.getY() + o.getY() + py, cz + o.getZ()), rgb, 0.03F, power, true, true);
            }
        }
        if (mine.isEmpty()) BEAMS.remove(tile);
    }

    /** Within the LOD distance of the beam a-b (its nearest point), seen from e. */
    private static boolean near(double ex, double ey, double ez, double ax, double ay, double az, double bx, double by, double bz) {
        return RenderLod.within(RenderLod.segmentDistSq(ex, ey, ez, ax, ay, az, bx, by, bz), RenderLod.ANIMATED);
    }

    private static RiftBeamFX beam(ClientLevel level, RiftCrystalTile tile, Map<String, RiftBeamFX> mine, String key) {
        RiftBeamFX fx = mine.get(key);
        if (fx == null || !fx.isAlive()) {
            fx = new RiftBeamFX(level, tile);
            mine.put(key, fx);
            CrystalFXRenderer.add(fx);
        }
        return fx;
    }

    /** Audit L29: forgotten on logout (the particles die with the level; this drops the tiles they point at). */
    public static void clear() {
        BEAMS.clear();
    }

    /** Forget crystals that are gone (their beams die on their own). */
    public static void forget(RiftCrystalTile tile) {
        Map<String, RiftBeamFX> mine = BEAMS.remove(tile);
        if (mine != null) new ArrayList<>(mine.values()).forEach(RiftBeamFX::remove);
    }
}
