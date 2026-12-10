package dev.restjack.draconicascension.drakegear.client;

import com.mojang.serialization.MapCodec;
import dev.restjack.draconicascension.LookConfig;
import dev.restjack.draconicascension.drakegear.DrakeLook;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Item model condition {@code draconicascension:drake_own_look} (#180): true while the client option "Drake gear look"
 * is {@link DrakeLook#OWN}. The Drake items' {@code items/*.json} use it to pick DA's own meshes
 * ({@code models/item/drake_mesh/}) or Draconic Evolution's model ({@code draconicascension:drake_tool}). Read on every
 * frame, so a change in the config file shows at once.
 */
public record DrakeOwnLook() implements ConditionalItemModelProperty {
    public static final MapCodec<DrakeOwnLook> MAP_CODEC = MapCodec.unit(new DrakeOwnLook());

    @Override
    public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed, ItemDisplayContext context) {
        return LookConfig.drakeLook() == DrakeLook.OWN;
    }

    @Override
    public MapCodec<DrakeOwnLook> type() {
        return MAP_CODEC;
    }
}
