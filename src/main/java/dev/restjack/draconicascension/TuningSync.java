package dev.restjack.draconicascension;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.chaoscrop.CropConfig;
import dev.restjack.draconicascension.chaoscrop.CropLogic;
import dev.restjack.draconicascension.gadget.GadgetConfig;
import dev.restjack.draconicascension.pedestal.PedestalConfig;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.rift.RiftConfig;
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.tablet.TabletLogic;
import dev.restjack.draconicascension.ward.WardLogic;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Sends the server's pedestal, tablet, chaos crop, Rift, Ward Crystal and gadget (GadgetConfig) numbers to each player
 * (job 17; Rift, ward and gadgets since #165). Those configs are COMMON, which
 * NeoForge doesn't sync, so without this a client on a dedicated server would show its own file's numbers in tooltips
 * and Jade. The game itself always runs on the server's numbers; this is display only.
 * <p>
 * Sent at login and after the server's config file is saved. The client keeps the copy only while it plays on another
 * server (in its own world the config already is the server's) and drops it on disconnect. The client handler is
 * registered in {@link DAClient}.
 */
public final class TuningSync {
    private TuningSync() {}

    public record Payload(String json) implements CustomPacketPayload {
        public static final Type<Payload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "tuning"));
        static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = ByteBufCodecs.stringUtf8(32_000).map(Payload::new, Payload::json).cast();
        @Override public Type<Payload> type() { return TYPE; }
    }

    static void register(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").optional().playToClient(Payload.TYPE, Payload.CODEC));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) send(p, build());
        });
    }

    private static boolean crop() {
        return ModList.get() != null && ModList.get().isLoaded("mysticalagriculture");
    }

    /** The server's own numbers. */
    public static JsonObject build() {
        JsonObject o = new JsonObject();
        o.add("pedestal", PedestalLogic.tuningToJson(PedestalConfig.ownTuning()));
        o.add("tablet", PedestalLogic.tuningToJson(PedestalConfig.ownTablet()));
        if (crop()) o.add("crop", PedestalLogic.tuningToJson(CropConfig.ownTuning()));
        o.add("rift", PedestalLogic.tuningToJson(RiftConfig.own()));
        o.add("ward", PedestalLogic.tuningToJson(Config.ownWard()));
        o.add("gadget", GadgetConfig.ownToJson());
        return o;
    }

    private static void send(ServerPlayer p, JsonObject o) {
        if (p.connection.hasChannel(Payload.TYPE)) PacketDistributor.sendToPlayer(p, new Payload(o.toString()));
    }

    /** A config file was saved: resend to everyone online. Any thread (the config watcher calls it). */
    public static void configChanged() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        server.execute(() -> {
            JsonObject o = build();
            for (ServerPlayer p : server.getPlayerList().getPlayers()) send(p, o);
        });
    }

    /** Client: the server's numbers arrived. Ignored in our own world (singleplayer or LAN host). */
    public static void receive(String json) {
        if (ServerLifecycleHooks.getCurrentServer() != null) return;
        try {
            use(JsonParser.parseString(json).getAsJsonObject());
        } catch (RuntimeException e) {
            DraconicAscension.LOG.warn("Bad tuning packet from the server, using this game's own config: {}", e.toString());
        }
    }

    /** Takes the server's numbers from {@link #build}'s JSON. A part the JSON lacks keeps this game's own numbers. */
    public static void use(JsonObject o) {
        PedestalConfig.useServer(
                PedestalLogic.tuningFromJson(o.getAsJsonObject("pedestal"), PedestalLogic.Tuning.class, PedestalConfig.ownTuning()),
                PedestalLogic.tuningFromJson(o.getAsJsonObject("tablet"), TabletLogic.Tuning.class, PedestalConfig.ownTablet()));
        if (crop() && o.has("crop"))
            CropConfig.useServer(PedestalLogic.tuningFromJson(o.getAsJsonObject("crop"), CropLogic.Tuning.class, CropConfig.ownTuning()));
        if (o.has("rift")) RiftConfig.useServer(PedestalLogic.tuningFromJson(o.getAsJsonObject("rift"), RiftLogic.Tuning.class, RiftConfig.own()));
        if (o.has("ward")) Config.useServerWard(PedestalLogic.tuningFromJson(o.getAsJsonObject("ward"), WardLogic.Tuning.class, Config.ownWard()));
        if (o.has("gadget")) GadgetConfig.useServer(o.getAsJsonObject("gadget"));
    }

    /** Client: left the server, back to this game's own numbers. */
    public static void clear() {
        PedestalConfig.useServer(null, null);
        if (crop()) CropConfig.useServer(null);
        RiftConfig.useServer(null);
        Config.useServerWard(null);
        GadgetConfig.useServer(null);
    }
}
