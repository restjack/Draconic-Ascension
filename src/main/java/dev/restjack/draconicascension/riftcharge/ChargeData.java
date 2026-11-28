package dev.restjack.draconicascension.riftcharge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A player's charging page (#46) plus their card revoke counter (#43) and Rift Link channel (#52), stored on the player
 * (NeoForge attachment, kept through death). Server side is the truth; the page gets a JSON copy.
 */
public record ChargeData(ChargeLogic.Settings settings, Optional<UUID> link) {
    public static final ChargeData DEFAULT = new ChargeData(ChargeLogic.Settings.DEFAULT, Optional.empty());

    private static final MapCodec<ChargeLogic.Settings> SETTINGS = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.optionalFieldOf("groups", ChargeLogic.ALL_GROUPS).forGetter(ChargeLogic.Settings::groups),
            Codec.INT.optionalFieldOf("order", 0).forGetter(ChargeLogic.Settings::order),
            Codec.INT.optionalFieldOf("below", 100).forGetter(ChargeLogic.Settings::below),
            Codec.BOOL.optionalFieldOf("skip_batteries", true).forGetter(ChargeLogic.Settings::skipBatteries),
            Codec.BOOL.optionalFieldOf("paused", false).forGetter(ChargeLogic.Settings::paused),
            Codec.INT.listOf().optionalFieldOf("pins", List.of()).forGetter(ChargeLogic.Settings::pins),
            Codec.INT.optionalFieldOf("generation", 0).forGetter(ChargeLogic.Settings::generation)).apply(i, ChargeLogic.Settings::new));

    public static final MapCodec<ChargeData> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            SETTINGS.forGetter(ChargeData::settings),
            UUIDUtil.CODEC.optionalFieldOf("link").forGetter(ChargeData::link)).apply(i, ChargeData::new));

    public static ChargeLogic.Settings get(Player player) {
        return data(player).settings();
    }

    public static ChargeData data(Player player) {
        return player.getData(RiftCharge.PLAYER_DATA.get());
    }

    public static void set(Player player, ChargeLogic.Settings s) {
        player.setData(RiftCharge.PLAYER_DATA.get(), new ChargeData(s, data(player).link()));
    }

    public static void setLink(Player player, UUID channel) {
        player.setData(RiftCharge.PLAYER_DATA.get(), new ChargeData(get(player), Optional.ofNullable(channel)));
    }
}
