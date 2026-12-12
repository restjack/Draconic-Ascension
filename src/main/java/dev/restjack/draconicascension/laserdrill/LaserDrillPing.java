package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * The Ore Ping module (#375 part 3b): sneak and use the drill while it aims at nothing (no block within its range)
 * and every ore ({@code c:ores}) within the tier's reach (config {@code orePingRange}: 8 / 16 / 24 / 32 blocks) is
 * outlined through the walls for 5 seconds, the nearest {@link LaserDrillMath#PING_MAX} at most. It costs
 * {@code orePingCost} OP (10,000) and can go again after 2 seconds. Only loaded chunks are looked at. The outlines are
 * the client's ({@code OrePingMarks}), sent with {@link LaserDrillNet.Ping}.
 */
public final class LaserDrillPing {
    private LaserDrillPing() {}

    /** What a ping did. */
    public enum Result { DONE, NO_POWER, WAIT }

    /**
     * Would sneak + use ping now: an Ore Ping module, sneaking, and no block within the beam's range (client and
     * server both ask, so the drill doesn't start firing).
     */
    public static boolean wants(Level level, Player p, ItemStack stack) {
        if (!(stack.getItem() instanceof LaserDrillItem drill) || !p.isSecondaryUseActive()) return false;
        LaserModules.Fitted f = LaserModules.active(stack); // #400: a switched-off Ore Locate does nothing
        if (!f.ping()) return false;
        int range = LaserDrillMath.range(LaserDrillConfig.tuning(), drill.tier, LaserDrills.settings(stack).range(), f.rangeBonus());
        Vec3 from = p.getEyePosition();
        Vec3 to = from.add(p.getLookAngle().scale(range));
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }

    /** Pings for {@code p} (server): pays, finds the ores, sends their places and says how many on the action bar. */
    public static Result ping(ServerPlayer p, ItemStack stack) {
        LaserDrillItem drill = (LaserDrillItem) stack.getItem();
        ServerLevel level = p.level();
        LaserDrills.State s = LaserDrills.of(p);
        long now = level.getGameTime();
        if (s.lastPing != Long.MIN_VALUE && now - s.lastPing < LaserDrillMath.PING_COOLDOWN && now >= s.lastPing) return Result.WAIT;
        LaserDrillMath.Extras x = LaserDrillConfig.extras();
        boolean creative = p.getAbilities().instabuild || LaserDrillBuiltIn.is(stack); // #401: the Creative drill pings free
        long cost = creative ? 0 : Math.max(0, x.pingCost());
        if (cost > 0 && drill.getEnergyStored(stack) < cost) {
            Feedback.bar(p, Feedback.Kind.FAIL, "msg.draconicascension.laser_drill.ping.no_power", NumberFormat.full(cost));
            return Result.NO_POWER;
        }
        if (cost > 0) drill.extractEnergy(p, stack, cost);
        s.lastPing = now;
        int radius = LaserDrillMath.pingRange(x, drill.tier);
        List<BlockPos> ores = scan(level, BlockPos.containing(p.getEyePosition()), radius);
        if (ores.isEmpty()) Feedback.bar(p, Feedback.Kind.ROW, "msg.draconicascension.laser_drill.ping.none", radius);
        else Feedback.bar(p, Feedback.Kind.DONE, "msg.draconicascension.laser_drill.ping.found", ores.size(), radius);
        int volume = LaserDrills.settings(stack).humLevel(); // #403: pings follow the hum setting
        if (p.connection != null && !(p instanceof FakePlayer)) {
            if (volume > 0) p.connection.send(new ClientboundSoundPacket(SoundEvents.NOTE_BLOCK_CHIME, SoundSource.PLAYERS, p.getX(), p.getEyeY(), p.getZ(),
                    0.6F * LaserDrillItem.vol(volume), 1.4F, p.getRandom().nextLong()));
            if (p.connection.hasChannel(LaserDrillNet.Ping.TYPE)) {
                List<Long> list = new ArrayList<>(ores.size());
                for (BlockPos q : ores) list.add(q.asLong());
                PacketDistributor.sendToPlayer(p, new LaserDrillNet.Ping(list, LaserDrillMath.PING_TICKS));
            }
        }
        s.lastPingFound = ores.size();
        return Result.DONE;
    }

    /** Every ore within {@code radius} blocks (a ball) of {@code centre} in loaded chunks, the nearest {@link LaserDrillMath#PING_MAX}. */
    public static List<BlockPos> scan(ServerLevel level, BlockPos centre, int radius) {
        List<LaserDrillMath.P> found = new ArrayList<>();
        long r2 = (long) radius * radius;
        int minY = Math.max(level.getMinY(), centre.getY() - radius), maxY = Math.min(level.getMaxY(), centre.getY() + radius);
        for (int cx = (centre.getX() - radius) >> 4; cx <= (centre.getX() + radius) >> 4; cx++) {
            for (int cz = (centre.getZ() - radius) >> 4; cz <= (centre.getZ() + radius) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
                    int index = chunk.getSectionIndexFromSectionY(sy);
                    if (index < 0 || index >= chunk.getSectionsCount()) continue;
                    LevelChunkSection section = chunk.getSection(index);
                    if (section.hasOnlyAir() || !section.maybeHas(st -> st.is(Tags.Blocks.ORES))) continue;
                    for (int ly = 0; ly < 16; ly++) {
                        int y = (sy << 4) + ly;
                        if (y < minY || y > maxY) continue;
                        for (int lx = 0; lx < 16; lx++) {
                            int x = (cx << 4) + lx;
                            for (int lz = 0; lz < 16; lz++) {
                                int z = (cz << 4) + lz;
                                long dx = x - centre.getX(), dy = y - centre.getY(), dz = z - centre.getZ();
                                if (dx * dx + dy * dy + dz * dz > r2) continue;
                                if (section.getBlockState(lx, ly, lz).is(Tags.Blocks.ORES)) found.add(new LaserDrillMath.P(x, y, z));
                            }
                        }
                    }
                }
            }
        }
        List<BlockPos> out = new ArrayList<>();
        for (LaserDrillMath.P q : LaserDrillMath.nearest(found, new LaserDrillMath.P(centre.getX(), centre.getY(), centre.getZ()), LaserDrillMath.PING_MAX))
            out.add(new BlockPos(q.x(), q.y(), q.z()));
        return out;
    }
}
