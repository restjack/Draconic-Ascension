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
 * The client's copy of the link channels near the player (#188), from {@link WeaveStrands}, and (#189) the threads of
 * the crystals near them. Filled while the player holds a Crystal Binder; empty otherwise, and on leaving a world.
 * #189: while it is filled, the mouse wheel on a threaded face changes that thread (sneak: its colour) instead of the
 * hotbar slot. #191: on a crystal with threads, sneak-scroll picks one of its threads (kept here, per crystal, never
 * saved) and plain scroll steps the picked thread's mode; its line is highlighted while the player looks at the crystal.
 */
public final class WeaveStrandsClient {
    private WeaveStrandsClient() {}

    private static volatile Map<WeaveStrands.Key, int[]> links = Map.of();
    /** #189: crystal position -> its threads {x, y, z, face, broken, type, colour, flags, ...}. */
    private static volatile Map<Long, java.util.List<int[]>> threads = Map.of();
    /** #191: crystal position -> the thread picked on it (client only, never saved). */
    private static final Map<Long, Integer> PICKS = new HashMap<>();

    static void register(IEventBus modBus) {
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(WeaveStrands.Down.TYPE, (payload, context) -> receive(payload.json())));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            links = Map.of();
            threads = Map.of();
            PICKS.clear();
        });
        NeoForge.EVENT_BUS.addListener(WeaveStrandsClient::scroll);
    }

    private static void receive(String json) {
        Map<WeaveStrands.Key, int[]> m = new HashMap<>();
        Map<Long, java.util.List<int[]>> t = new HashMap<>();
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
            JsonArray th = o.has("t") ? o.getAsJsonArray("t") : new JsonArray();
            for (JsonElement el : th) {
                JsonArray r = el.getAsJsonArray();
                if (r.size() < 8) continue;
                long io = BlockPos.asLong(r.get(0).getAsInt(), r.get(1).getAsInt(), r.get(2).getAsInt());
                int[] row = new int[r.size() - 3];
                for (int i = 0; i < row.length; i++) row[i] = r.get(3 + i).getAsInt();
                t.computeIfAbsent(io, k -> new java.util.ArrayList<>()).add(row);
            }
        } catch (RuntimeException ignored) {
            // a broken packet: no strands this time
        }
        links = m;
        threads = t;
    }

    /** #189: the threads of the crystal at {@code io} while the player holds the Binder, else an empty list. */
    static java.util.List<int[]> threads(BlockPos io) {
        var p = Minecraft.getInstance().player;
        if (p == null || !WeaveStrands.holdsBinder(p)) return java.util.List.of();
        return threads.getOrDefault(io.asLong(), java.util.List.of());
    }

    /** #189: is face {@code face} of {@code pos} threaded (in what the server sent)? */
    private static boolean threaded(BlockPos pos, int face) {
        for (var l : threads.values())
            for (int[] r : l) if (r[0] == pos.getX() && r[1] == pos.getY() && r[2] == pos.getZ() && r[3] == face) return true;
        return false;
    }

    /**
     * #189: the wheel on a threaded face while holding the Binder: change the thread (sneak: its colour), not the hotbar
     * slot. #191: on a crystal with threads: sneak picks the next or last thread, plain scroll steps the picked one.
     */
    private static void scroll(net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent e) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null || mc.screen != null || e.getScrollDeltaY() == 0 || !WeaveStrands.holdsBinder(p)) return;
        if (!(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit) || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        int d = e.getScrollDeltaY() > 0 ? 1 : -1;
        BlockPos at = hit.getBlockPos();
        int n = threads.getOrDefault(at.asLong(), java.util.List.of()).size();
        if (n > 0) { // #191: the crystal itself
            e.setCanceled(true);
            int k = Math.floorMod(PICKS.getOrDefault(at.asLong(), 0), n);
            if (p.isShiftKeyDown()) {
                k = Math.floorMod(k + d, n);
                PICKS.put(at.asLong(), k);
            }
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                    new WeaveStrands.Scroll(at, WeaveStrands.PICKED + k, p.isShiftKeyDown() ? 0 : d, false));
            return;
        }
        if (!threaded(at, hit.getDirection().ordinal())) return;
        e.setCanceled(true);
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new WeaveStrands.Scroll(at, hit.getDirection().ordinal(), d,
                p.isShiftKeyDown()));
    }

    /** #191: the thread picked on the crystal at {@code io} while the player looks at it holding the Binder, else -1. */
    static int picked(BlockPos io) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit) || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK
                || !hit.getBlockPos().equals(io)) return -1;
        int n = threads(io).size();
        return n == 0 ? -1 : Math.floorMod(PICKS.getOrDefault(io.asLong(), 0), n);
    }

    /** The strands on the link {@code a}-{@code b} as type, colour, flags triples ("ab" from the lower block), or null when not shown. */
    static int[] on(BlockPos a, BlockPos b) {
        var p = Minecraft.getInstance().player;
        if (p == null || !WeaveStrands.holdsBinder(p)) return null;
        return links.get(WeaveStrands.Key.of(a, b));
    }
}
