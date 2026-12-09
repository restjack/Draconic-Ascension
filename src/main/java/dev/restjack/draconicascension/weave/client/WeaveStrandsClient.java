package dev.restjack.draconicascension.weave.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.weave.WeaveStrands;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.HashMap;
import java.util.Map;

/**
 * The client's copy of the link channels near the player (#188), from {@link WeaveStrands}. Filled while the player
 * holds a Crystal Binder; empty otherwise, and on leaving a world.
 */
public final class WeaveStrandsClient {
    private WeaveStrandsClient() {}

    private static volatile Map<WeaveStrands.Key, int[]> links = Map.of();

    static void register(IEventBus modBus) {
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(WeaveStrands.Down.TYPE, (payload, context) -> receive(payload.json())));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> links = Map.of());
    }

    private static void receive(String json) {
        Map<WeaveStrands.Key, int[]> m = new HashMap<>();
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            JsonArray arr = o.has("l") ? o.getAsJsonArray("l") : new JsonArray();
            for (JsonElement el : arr) {
                JsonArray r = el.getAsJsonArray();
                if (r.size() < 6) continue;
                BlockPos a = new BlockPos(r.get(0).getAsInt(), r.get(1).getAsInt(), r.get(2).getAsInt());
                BlockPos b = new BlockPos(r.get(3).getAsInt(), r.get(4).getAsInt(), r.get(5).getAsInt());
                int[] s = new int[r.size() - 6];
                for (int i = 0; i < s.length; i++) s[i] = r.get(6 + i).getAsInt();
                m.put(WeaveStrands.Key.of(a, b), s);
            }
        } catch (RuntimeException ignored) {
            // a broken packet: no strands this time
        }
        links = m;
    }

    /** The strands on the link {@code a}-{@code b} as type, colour, flags triples ("ab" from the lower block), or null when not shown. */
    static int[] on(BlockPos a, BlockPos b) {
        var p = Minecraft.getInstance().player;
        if (p == null || !WeaveStrands.holdsBinder(p)) return null;
        return links.get(WeaveStrands.Key.of(a, b));
    }
}
