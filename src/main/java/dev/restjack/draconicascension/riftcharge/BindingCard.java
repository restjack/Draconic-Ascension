package dev.restjack.draconicascension.riftcharge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * Binding Card (#42): blank until bound. Right-click to bind it to yourself; right-click another player to ask them
 * ("accept?" in their chat). Put it in a Rift Charger and that charger charges its owner. Local cards work in the
 * charger's range; Dimensional ones also from other dimensions (Chaotic chargers), for a higher fee. Copies (#43) share
 * the hidden code; "Revoke all my cards" on the charging page turns every card bound before it off.
 */
public class BindingCard extends Item {
    public final ChargeLogic.Kind kind;

    public BindingCard(Properties properties, ChargeLogic.Kind kind) {
        super(properties);
        this.kind = kind;
    }

    /** What a bound card carries. {@code generation}: the owner's revoke counter when it was bound. */
    public record Data(UUID owner, String name, long code, int generation) {
        public static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Data::owner),
                Codec.STRING.fieldOf("name").forGetter(Data::name),
                Codec.LONG.fieldOf("code").forGetter(Data::code),
                Codec.INT.fieldOf("generation").forGetter(Data::generation)).apply(i, Data::new));
        public static final StreamCodec<ByteBuf, Data> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Data::owner, ByteBufCodecs.STRING_UTF8, Data::name,
                ByteBufCodecs.VAR_LONG, Data::code, ByteBufCodecs.VAR_INT, Data::generation, Data::new);
    }

    public static Data data(ItemStack stack) {
        return stack.get(RiftCharge.CARD.get());
    }

    public static boolean dimensional(ItemStack stack) {
        return stack.getItem() instanceof BindingCard c && c.kind == ChargeLogic.Kind.DIMENSIONAL;
    }

    /** Bound to {@code player} with their current generation; copies made later keep this code. */
    public static void bind(ItemStack stack, ServerPlayer player) {
        long code = player.getRandom().nextLong();
        stack.set(RiftCharge.CARD.get(), new Data(player.getUUID(), player.getGameProfile().name(), code, ChargeData.get(player).generation()));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return data(stack) != null;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        Data d = data(stack);
        if (d == null) {
            ItemStack one = stack.split(1);
            bind(one, sp);
            if (stack.isEmpty()) player.setItemInHand(hand, one);
            else if (!player.getInventory().add(one)) player.drop(one, false);
            sp.sendSystemMessage(Component.translatable("msg.draconicascension.rift_card.bound_self", ChargeLogic.codeText(data(one).code())).withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            boolean valid = d.owner().equals(sp.getUUID()) ? ChargeLogic.cardValid(d.generation(), ChargeData.get(sp).generation()) : true;
            sp.sendOverlayMessage(Component.translatable(valid ? "msg.draconicascension.rift_card.info" : "msg.draconicascension.rift_card.revoked",
                    d.name(), ChargeLogic.codeText(d.code())).withStyle(valid ? ChatFormatting.AQUA : ChatFormatting.RED));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof ServerPlayer other) || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        if (data(stack) != null) {
            sp.sendOverlayMessage(Component.translatable("msg.draconicascension.rift_card.already").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
        }
        BindRequests.ask(sp, other, hand);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        String k = "tooltip.draconicascension.rift_card.";
        tooltip.accept(Component.translatable(k + kind.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.GRAY));
        Data d = data(stack);
        if (d == null) {
            tooltip.accept(Component.translatable(k + "blank").withStyle(ChatFormatting.DARK_GRAY));
            tooltip.accept(Component.translatable(k + "blank.copy").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.accept(Component.translatable(k + "owner", d.name()).withStyle(ChatFormatting.LIGHT_PURPLE));
            tooltip.accept(Component.translatable(k + "code", ChargeLogic.codeText(d.code())).withStyle(ChatFormatting.DARK_PURPLE));
            tooltip.accept(Component.translatable(k + "use").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
