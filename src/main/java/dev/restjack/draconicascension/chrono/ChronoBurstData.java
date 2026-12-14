package dev.restjack.draconicascension.chrono;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * #513: the {@code chrono_burst} component of a Shield Gauntlet with the Chrono Burst Module in it. Having it means the
 * module is in; its two times (game ticks, 0: never) say when the last burst ends and when the next one may start, so
 * the wait follows the gauntlet and the client can show it with no packet of its own.
 *
 * @param end   the game time the running (or last) burst ends
 * @param ready the game time the next burst may start
 */
public record ChronoBurstData(long end, long ready) {
    public static final ChronoBurstData INSTALLED = new ChronoBurstData(0, 0);

    public static final Codec<ChronoBurstData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.optionalFieldOf("end", 0L).forGetter(ChronoBurstData::end),
            Codec.LONG.optionalFieldOf("ready", 0L).forGetter(ChronoBurstData::ready)
    ).apply(i, ChronoBurstData::new));

    public static final StreamCodec<ByteBuf, ChronoBurstData> STREAM = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, ChronoBurstData::end,
            ByteBufCodecs.VAR_LONG, ChronoBurstData::ready,
            ChronoBurstData::new);

    /** Ticks of burst left at {@code now} (0: none running). */
    public long burstLeft(long now) {
        return Math.max(0, end - now);
    }

    /** Ticks until the next burst may start at {@code now} (0: ready). */
    public long waitLeft(long now) {
        return ChronoLogic.burstWait(now, ready);
    }
}
