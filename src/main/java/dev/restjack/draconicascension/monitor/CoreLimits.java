package dev.restjack.draconicascension.monitor;

import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.lib.LoadedLookup;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #649: an Energy Core's rate limits (input, output, reserve) are set from a Monitor and saved on the core. They go
 * when the Monitor screen that set them goes (its last panel linked to that core broken) or is linked to something
 * else. A core whose chunk is not loaded then is cleared the next time it is: the spot waits in the overworld's saved
 * data, checked every 5 seconds.
 */
public final class CoreLimits extends SavedData {
    private static final Codec<CoreLimits> CODEC = RecordCodecBuilder.create(i -> i.group(
            GlobalPos.CODEC.listOf().optionalFieldOf("pending", List.of()).forGetter(r -> List.copyOf(r.pending)))
            .apply(i, CoreLimits::new));
    static final SavedDataType<CoreLimits> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "core_limit_clears"),
            () -> new CoreLimits(List.of()), CODEC);
    /** Ticks between looks at the waiting cores. */
    static final int EVERY = 100;

    private final Set<GlobalPos> pending = new LinkedHashSet<>();

    private CoreLimits(List<GlobalPos> pending) {
        this.pending.addAll(pending);
    }

    static CoreLimits get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(CoreLimits::onTick);
    }

    /** Does the core at {@code at} have any limit set? */
    public static boolean any(TileEnergyCore core) {
        return core.limitIn.get() > 0 || core.limitOut.get() > 0 || core.reserve.get() > 0;
    }

    /** Clears the limits of the core at {@code at}: now when loaded, else the next time its chunk is loaded. */
    public static void clear(MinecraftServer server, GlobalPos at) {
        if (!clearNow(server, at)) {
            CoreLimits d = get(server);
            if (d.pending.add(at)) d.setDirty();
        }
    }

    /** True when the spot's chunk is loaded (and a core there, if any, has no limits now). */
    private static boolean clearNow(MinecraftServer server, GlobalPos at) {
        ServerLevel level = server.getLevel(at.dimension());
        if (level == null) return true; // the dimension is gone: nothing to clear
        if (!LoadedLookup.isLoaded(level, at.pos())) return false;
        if (LoadedLookup.blockEntity(level, at.pos()) instanceof TileEnergyCore core) {
            core.limitIn.set(0L);
            core.limitOut.set(0L);
            core.reserve.set((byte) 0);
            core.setChanged();
        }
        return true;
    }

    /** Is a clear still waiting for {@code at} (tests)? */
    public static boolean waiting(MinecraftServer server, GlobalPos at) {
        return get(server).pending.contains(at);
    }

    /** Drops a waiting clear (tests clean up their own far spot with it). */
    public static void forget(MinecraftServer server, GlobalPos at) {
        CoreLimits d = get(server);
        if (d.pending.remove(at)) d.setDirty();
    }

    private static void onTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (server.getTickCount() % EVERY != 0) return;
        CoreLimits d = get(server);
        if (d.pending.isEmpty()) return;
        if (d.pending.removeIf(at -> clearNow(server, at))) d.setDirty();
    }
}
