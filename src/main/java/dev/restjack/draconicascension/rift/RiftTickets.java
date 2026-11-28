package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.ward.WardTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;

import java.util.ArrayList;

/**
 * Chunk loading for Rift crystals (#56): NeoForge tickets, owner = the crystal's position, its own chunk only, natural
 * spawning not forced. On world load every saved ticket is dropped; each crystal asks again once it pays (so a crystal
 * that was broken or switched off never leaves a chunk loaded). A chunk a Ward Crystal already loads costs nothing.
 */
public final class RiftTickets {
    private RiftTickets() {}

    public static final TicketController CONTROLLER = new TicketController(
            Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "rift_crystal"), RiftTickets::validate);

    static void register(RegisterTicketControllersEvent event) {
        event.register(CONTROLLER);
    }

    private static void validate(ServerLevel level, TicketHelper helper) {
        // keep the crystal's own chunk only while it is still allowed; the crystal re-checks payment within a second
        for (var e : new ArrayList<>(helper.getBlockTickets().entrySet()))
            if (!RiftConfig.get().chunkLoading() || !e.getValue().normal().contains(ChunkPos.pack(e.getKey()))) helper.removeAllTickets(e.getKey());
    }

    public static void set(ServerLevel level, BlockPos owner, boolean on) {
        CONTROLLER.forceChunk(level, owner, owner.getX() >> 4, owner.getZ() >> 4, on, false);
    }

    public static boolean wardHolds(ServerLevel level, BlockPos pos) {
        return WardTickets.holds(level, ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
    }
}
