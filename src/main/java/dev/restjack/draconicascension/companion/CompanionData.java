package dev.restjack.draconicascension.companion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;
import java.util.UUID;

/**
 * One Crystal Companion's data, kept on its item while it is picked up (#613): its id, tier, health, name and owner.
 * The id is made once and never changes; it is what the no-duplicate rule (part 3) checks. Later parts add the role,
 * upgrades and linked chest here.
 *
 * @param id        the creature's own id
 * @param tier      0 Draconium (the only tier in part 1)
 * @param health    health when picked up; 0 or less means full
 * @param name      the name from a name tag, "" for none
 * @param owner     the owner's player id; empty for a new, never placed item
 * @param ownerName the owner's name when last seen, for the tooltip
 */
public record CompanionData(UUID id, int tier, float health, String name, Optional<UUID> owner, String ownerName) {
    public static final Codec<CompanionData> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(CompanionData::id),
            Codec.INT.optionalFieldOf("tier", 0).forGetter(CompanionData::tier),
            Codec.FLOAT.optionalFieldOf("health", 0F).forGetter(CompanionData::health),
            Codec.STRING.optionalFieldOf("name", "").forGetter(CompanionData::name),
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(CompanionData::owner),
            Codec.STRING.optionalFieldOf("owner_name", "").forGetter(CompanionData::ownerName)
    ).apply(i, CompanionData::new));

    public static final StreamCodec<ByteBuf, CompanionData> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, CompanionData::id,
            ByteBufCodecs.VAR_INT, CompanionData::tier,
            ByteBufCodecs.FLOAT, CompanionData::health,
            ByteBufCodecs.STRING_UTF8, CompanionData::name,
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), CompanionData::owner,
            ByteBufCodecs.STRING_UTF8, CompanionData::ownerName,
            CompanionData::new);

    public CompanionData {
        name = name == null ? "" : name;
        ownerName = ownerName == null ? "" : ownerName;
        owner = owner == null ? Optional.empty() : owner;
    }

    /** A new creature's data: a fresh id, first tier, full health, no name, no owner yet. */
    public static CompanionData fresh() {
        return new CompanionData(UUID.randomUUID(), 0, 0F, "", Optional.empty(), "");
    }

    /** True when {@code player} may place or command a creature with this data: no owner yet, or the same owner. */
    public boolean ownedByOrFree(UUID player) {
        return CompanionRules.mayCommand(owner.orElse(null), player);
    }
}
