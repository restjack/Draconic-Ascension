package dev.restjack.draconicascension.companion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * One Crystal Companion's data, kept on its item while it is picked up (#613): its id, tier, health, name and owner.
 * The id is made once and never changes; it is what the no-duplicate rule (part 3) checks. Part 2 adds the role (a
 * guard point is not kept: a guard placed again guards where it is placed). Part 4 adds the linked chest of a Farmer or
 * Collector. Part 5 adds the last stand's time and the carry pouch (the tier was there from part 1).
 *
 * @param id        the creature's own id
 * @param tier      0 Draconium, 1 Wyvern, 2 Draconic, 3 Chaos ({@link CompanionRules#TIERS})
 * @param health    health when picked up; 0 or less means full
 * @param name      the name from a name tag, "" for none
 * @param owner     the owner's player id; empty for a new, never placed item
 * @param ownerName the owner's name when last seen, for the tooltip
 * @param role      what it does (part 2); Follow when missing, as on a part 1 item
 * @param gen       the holder's generation for the no-duplicate list (part 3, {@link CompanionIdRules}); 0 on an
 *                  item from before the list
 * @param chest     the linked chest of a Farmer or Collector (part 4), with its dimension; empty when none was linked
 * @param lastStand the game time of its last stand (part 5), {@link CompanionRules#NEVER} when never used
 * @param pouch     a worker's carry pouch (part 5); kept through pick-up and the charger, dropped when it dies
 * @param dye       the dye colour of its crystals (part 6, a {@code DyeColor} id), {@link #NO_DYE} for the tier's own
 */
public record CompanionData(UUID id, int tier, float health, String name, Optional<UUID> owner, String ownerName,
                            CompanionRules.Role role, long gen, Optional<GlobalPos> chest, long lastStand,
                            ItemContainerContents pouch, int dye) {
    /** No dye: the crystals have the tier's own colour. */
    public static final int NO_DYE = CompanionRules.NO_DYE;

    private static final Codec<CompanionRules.Role> ROLE_CODEC = Codec.STRING.xmap(CompanionRules.Role::fromId, r -> r.id);

    public static final Codec<CompanionData> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(CompanionData::id),
            Codec.INT.optionalFieldOf("tier", 0).forGetter(CompanionData::tier),
            Codec.FLOAT.optionalFieldOf("health", 0F).forGetter(CompanionData::health),
            Codec.STRING.optionalFieldOf("name", "").forGetter(CompanionData::name),
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(CompanionData::owner),
            Codec.STRING.optionalFieldOf("owner_name", "").forGetter(CompanionData::ownerName),
            ROLE_CODEC.optionalFieldOf("role", CompanionRules.Role.FOLLOW).forGetter(CompanionData::role),
            Codec.LONG.optionalFieldOf("gen", 0L).forGetter(CompanionData::gen),
            GlobalPos.CODEC.optionalFieldOf("chest").forGetter(CompanionData::chest),
            Codec.LONG.optionalFieldOf("last_stand", CompanionRules.NEVER).forGetter(CompanionData::lastStand),
            ItemContainerContents.CODEC.optionalFieldOf("pouch", ItemContainerContents.EMPTY).forGetter(CompanionData::pouch),
            Codec.INT.optionalFieldOf("dye", NO_DYE).forGetter(CompanionData::dye)
    ).apply(i, CompanionData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CompanionData> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, CompanionData::id,
            ByteBufCodecs.VAR_INT, CompanionData::tier,
            ByteBufCodecs.FLOAT, CompanionData::health,
            ByteBufCodecs.STRING_UTF8, CompanionData::name,
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), CompanionData::owner,
            ByteBufCodecs.STRING_UTF8, CompanionData::ownerName,
            ByteBufCodecs.STRING_UTF8.map(CompanionRules.Role::fromId, r -> r.id), CompanionData::role,
            ByteBufCodecs.VAR_LONG, CompanionData::gen,
            ByteBufCodecs.optional(GlobalPos.STREAM_CODEC), CompanionData::chest,
            ByteBufCodecs.VAR_LONG, CompanionData::lastStand,
            ItemContainerContents.STREAM_CODEC, CompanionData::pouch,
            ByteBufCodecs.VAR_INT, CompanionData::dye,
            CompanionData::new);

    public CompanionData {
        name = name == null ? "" : name;
        ownerName = ownerName == null ? "" : ownerName;
        owner = owner == null ? Optional.empty() : owner;
        role = role == null ? CompanionRules.Role.FOLLOW : role;
        chest = chest == null ? Optional.empty() : chest;
        pouch = pouch == null ? ItemContainerContents.EMPTY : pouch;
        dye = CompanionRules.clampDye(dye);
    }

    /** Data with no last stand used and an empty pouch (parts 1 to 4). */
    public CompanionData(UUID id, int tier, float health, String name, Optional<UUID> owner, String ownerName, CompanionRules.Role role, long gen, Optional<GlobalPos> chest) {
        this(id, tier, health, name, owner, ownerName, role, gen, chest, CompanionRules.NEVER, ItemContainerContents.EMPTY, NO_DYE);
    }

    /** Data with no linked chest (parts 1 to 3). */
    public CompanionData(UUID id, int tier, float health, String name, Optional<UUID> owner, String ownerName, CompanionRules.Role role, long gen) {
        this(id, tier, health, name, owner, ownerName, role, gen, Optional.empty());
    }

    /** Data from before the no-duplicate list (generation 0). */
    public CompanionData(UUID id, int tier, float health, String name, Optional<UUID> owner, String ownerName, CompanionRules.Role role) {
        this(id, tier, health, name, owner, ownerName, role, 0L);
    }

    /** The same companion held by a holder of generation {@code newGen}, at full health (0) or {@code newHealth}. */
    public CompanionData withGen(long newGen, float newHealth) {
        return new CompanionData(id, tier, newHealth, name, owner, ownerName, role, newGen, chest, lastStand, pouch, dye);
    }

    /** The same companion one or more tiers up (part 5): everything else kept. */
    public CompanionData withTier(int newTier) {
        return new CompanionData(id, CompanionRules.clampTier(newTier), health, name, owner, ownerName, role, gen, chest, lastStand, pouch, dye);
    }

    /** The same companion with an empty pouch (its items dropped where it died). */
    public CompanionData withoutPouch() {
        return new CompanionData(id, tier, health, name, owner, ownerName, role, gen, chest, lastStand, ItemContainerContents.EMPTY, dye);
    }

    /** The same companion with its crystals dyed {@code newDye} (a dye colour id, or {@link #NO_DYE}). */
    public CompanionData withDye(int newDye) {
        return new CompanionData(id, tier, health, name, owner, ownerName, role, gen, chest, lastStand, pouch, newDye);
    }

    /** The items in the pouch, copies, without the empty slots. */
    public List<ItemStack> pouchItems() {
        return pouch.nonEmptyItemCopyStream().toList();
    }

    /** A new creature's data: a fresh id, first tier, full health, no name, no owner yet, Follow. */
    public static CompanionData fresh() {
        return new CompanionData(UUID.randomUUID(), 0, 0F, "", Optional.empty(), "", CompanionRules.Role.FOLLOW);
    }

    /** True when {@code player} may place or command a creature with this data: no owner yet, or the same owner. */
    public boolean ownedByOrFree(UUID player) {
        return CompanionRules.mayCommand(owner.orElse(null), player);
    }
}
