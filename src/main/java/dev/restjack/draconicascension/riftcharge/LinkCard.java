package dev.restjack.draconicascension.riftcharge;

import dev.restjack.draconicascension.ui.CreativeTier;
import dev.restjack.draconicascension.ui.Feedback;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Link Card: a personal card (Powah style). Right-click the air to bind a blank one to yourself; right-click a Draconic
 * or Chaotic Rift Charger with it to pair it there. While you carry it (any slot, Curios too) that charger charges you:
 * Draconic in its dimension, Chaotic anywhere. Pairing at another charger moves it; "Revoke all my cards" on the
 * charging page turns every card bound before it off. Replaces the old Binding / Dimensional cards (their ids alias here).
 */
public class LinkCard extends Item {
    public LinkCard(Properties properties) {
        super(properties);
    }

    /**
     * What a bound card carries. {@code generation}: the owner's revoke counter when it was bound. {@code at}: the
     * charger it is paired with ("" = none, {@link ChargerRegistry#at} format), {@code tier} that charger's tier.
     * {@code at} / {@code tier} are optional so the old Binding Card data still reads. {@code creative} (#215): that
     * charger is a Creative Rift Charger; cards paired before #215 have no flag and read as not Creative.
     */
    public record Data(UUID owner, String name, long code, int generation, String at, int tier, boolean creative) {
        public static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Data::owner),
                Codec.STRING.fieldOf("name").forGetter(Data::name),
                Codec.LONG.fieldOf("code").forGetter(Data::code),
                Codec.INT.fieldOf("generation").forGetter(Data::generation),
                Codec.STRING.optionalFieldOf("at", "").forGetter(Data::at),
                Codec.INT.optionalFieldOf("tier", -1).forGetter(Data::tier),
                Codec.BOOL.optionalFieldOf("creative", false).forGetter(Data::creative)).apply(i, Data::new));
        public static final StreamCodec<ByteBuf, Data> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Data::owner, ByteBufCodecs.STRING_UTF8, Data::name,
                ByteBufCodecs.VAR_LONG, Data::code, ByteBufCodecs.VAR_INT, Data::generation,
                ByteBufCodecs.STRING_UTF8, Data::at, ByteBufCodecs.VAR_INT, Data::tier, ByteBufCodecs.BOOL, Data::creative, Data::new);

        public Data pairedAt(String chargerAt, int chargerTier, boolean chargerCreative) {
            return new Data(owner, name, code, generation, chargerAt, chargerTier, chargerCreative);
        }
    }

    public static Data data(ItemStack stack) {
        return stack.getItem() instanceof LinkCard ? stack.get(RiftCharge.CARD.get()) : null;
    }

    /** Bound to {@code player} with their current generation and a fresh code, not paired anywhere. */
    static Data fresh(ServerPlayer player) {
        return new Data(player.getUUID(), player.getGameProfile().name(), player.getRandom().nextLong(), ChargeData.get(player).generation(), "", -1, false);
    }

    /** Puts {@code d} on one card of {@code hand}'s stack; the rest of a blank stack stays where it was. */
    static void setOne(ServerPlayer player, InteractionHand hand, Data d) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getCount() == 1) {
            stack.set(RiftCharge.CARD.get(), d);
            return;
        }
        ItemStack one = stack.split(1);
        one.set(RiftCharge.CARD.get(), d); // before add(): the inventory may store a copy
        if (!player.getInventory().add(one)) player.drop(one, false);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return data(stack) != null;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        String k = "msg.draconicascension.rift_card.";
        Data d = data(player.getItemInHand(hand));
        if (d == null) {
            Data b = fresh(sp);
            setOne(sp, hand, b);
            Feedback.chat(sp, Feedback.from("link_card"), Feedback.Kind.DONE, k + "bound_self", ChargeLogic.codeText(b.code()));
        } else if (!d.owner().equals(sp.getUUID())) {
            Feedback.bar(sp, Feedback.Kind.FAIL, k + "not_yours", d.name());
        } else if (!ChargeLogic.cardValid(d.generation(), ChargeData.get(sp).generation())) {
            Data b = fresh(sp); // revoked: give it a new life, unpaired
            setOne(sp, hand, b);
            Feedback.chat(sp, Feedback.from("link_card"), Feedback.Kind.NOTICE, k + "rebound", ChargeLogic.codeText(b.code()));
        } else {
            Feedback.bar(sp, d.at().isEmpty() ? Feedback.line(Feedback.Kind.INFO, k + "info_unpaired", ChargeLogic.codeText(d.code()))
                    : Feedback.line(Feedback.Kind.INFO, k + "info", ChargeLogic.codeText(d.code()), where(d)));
        }
        return InteractionResult.SUCCESS;
    }

    /** "minecraft:overworld 12 64 -3 (Draconic Rift Charger)"; #215: "(Creative Rift Charger)" for a Creative one. */
    static Component where(Data d) {
        String[] parts = d.at().split("\\|");
        if (parts.length != 2) return Component.literal(d.at());
        BlockPos p;
        try {
            p = BlockPos.of(Long.parseLong(parts[1]));
        } catch (NumberFormatException e) {
            return Component.literal(d.at());
        }
        Component tier = d.tier() >= 0 && d.tier() < ChargeLogic.TIER_NAMES.length
                ? Component.translatable(CreativeTier.blockKey(d.creative(), ChargeLogic.TIER_NAMES[d.tier()], RiftCharge.FAMILY)) : Component.literal("?");
        return Component.translatable("tooltip.draconicascension.rift_card.where", parts[0], p.getX(), p.getY(), p.getZ(), tier);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        String k = "tooltip.draconicascension.rift_card.";
        Data d = data(stack);
        if (d == null) {
            tips.add(Component.translatable(k + "blank").withStyle(ChatFormatting.DARK_GRAY));
            tips.into(tooltip);
            return;
        }
        tips.add(Component.translatable(k + "owner", d.name()).withStyle(ChatFormatting.LIGHT_PURPLE));
        tips.add(d.at().isEmpty() ? Component.translatable(k + "unpaired").withStyle(ChatFormatting.GRAY)
                : Component.translatable(k + "paired", where(d)).withStyle(ChatFormatting.AQUA));
        tips.detail(Component.translatable(k + "code", ChargeLogic.codeText(d.code())).withStyle(ChatFormatting.DARK_PURPLE));
        tips.detail(Component.translatable(k + "use").withStyle(ChatFormatting.DARK_GRAY));
        tips.into(tooltip);
    }
}
