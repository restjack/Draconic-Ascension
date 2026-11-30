package dev.restjack.draconicascension.picture.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.pedestal.Pedestals;
import dev.restjack.draconicascension.picture.PictureIndex;
import dev.restjack.draconicascension.picture.PictureNet;
import dev.restjack.draconicascension.picture.PictureRules;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

/**
 * Client half of point pictures (job 08): the arrival packet, the per-server folder (opened on join, saved on leave),
 * the capture hook right after the level is drawn, the end-of-tick housekeeping and the portal renderer. The screens use
 * {@code PointPicture}, which calls in here.
 */
public final class PictureClient {
    private PictureClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(PictureNet.Arrived.TYPE, (payload, context) -> {
            try {
                JsonObject o = JsonParser.parseString(payload.json()).getAsJsonObject();
                PictureCapture.arrived(new PictureCapture.Job(o.get("o").getAsString(), o.get("p").getAsString(), o.get("d").getAsString(),
                        o.get("px").getAsInt(), o.get("py").getAsInt(), o.get("pz").getAsInt(),
                        o.get("lx").getAsDouble(), o.get("ly").getAsDouble(), o.get("lz").getAsDouble(), PictureRules.ARRIVAL_MIN_TICKS, false));
            } catch (RuntimeException ignored) {
                // a broken packet only means no picture this time
            }
        }));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(Pedestals.PORTAL_TILE.get(), PortalPictureRenderer::new));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> PictureStore.join());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            PictureCapture.reset();
            PictureStore.leave();
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            PictureCapture.tick();
            PictureStore.tick();
        });
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterLevel e) -> PictureCapture.afterLevel());
    }

    // ------------------------------------------------------------------ for PointPicture (render thread)

    public static boolean ready() {
        return PictureStore.ready();
    }

    @Nullable
    public static PictureStore.Loaded texture(String pointId) {
        return PictureStore.get(pointId);
    }

    @Nullable
    public static PictureIndex.Entry entry(String pointId) {
        return PictureStore.entry(pointId);
    }

    public static boolean shown(String ownerId) {
        return PictureStore.shown(ownerId);
    }

    public static void setShown(String ownerId, boolean on) {
        PictureStore.setShown(ownerId, on);
    }

    public static void setRefresh(String pointId, boolean on) {
        PictureStore.setRefresh(pointId, on);
    }

    public static boolean taking(String pointId) {
        return PictureCapture.busy(pointId);
    }

    /**
     * Take a picture of {@code pointId} where the player stands now (tablet Capture or Retake). {@code at}: the point's
     * block when it isn't exactly where the player stands (Retake), else null.
     */
    public static void takeHere(String ownerId, String pointId, boolean tell, @Nullable int[] at) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null || mc.level == null || pointId == null || pointId.isEmpty()) return;
        PictureCapture.now(new PictureCapture.Job(ownerId, pointId, mc.level.dimension().identifier().toString(),
                at == null ? p.getBlockX() : at[0], at == null ? p.getBlockY() : at[1], at == null ? p.getBlockZ() : at[2], p.getX(), p.getY(), p.getZ(), PictureRules.NOW_MIN_TICKS, tell));
    }
}
