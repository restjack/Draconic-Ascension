package dev.restjack.draconicascension.vault.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.restjack.draconicascension.vault.RiftVaults;
import dev.restjack.draconicascension.vault.VaultKey;
import dev.restjack.draconicascension.vault.VaultLogic;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * The Rift Vault item (job 19, run 2b): the vault closed, with the colour code of the key it carries on its three
 * inlays and its scope gem; a fresh vault shows three white inlays and no gem. Same pattern as RiftItemRenderer.
 */
public record VaultItemRenderer(int tier) implements SpecialModelRenderer<VaultKey> {
    /** Stands for "no key yet" (a fresh vault), as extractArgument may not return null for a real stack. */
    private static final VaultKey FRESH = VaultKey.ofPublic(0, 0, 0);

    public record Unbaked(int tier) implements SpecialModelRenderer.Unbaked<VaultKey> {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(b -> b.group(
                Codec.INT.optionalFieldOf("tier", VaultLogic.DRAKE).forGetter(Unbaked::tier)).apply(b, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<VaultKey> bake(SpecialModelRenderer.BakingContext context) {
            return new VaultItemRenderer(VaultLogic.tier(tier));
        }
    }

    @Override
    public @Nullable VaultKey extractArgument(ItemStack stack) {
        var saved = stack.get(RiftVaults.VAULT_DATA.get());
        VaultKey key = saved == null ? null : VaultKey.parse(saved.copyTag().getStringOr("key", ""));
        return key == null ? FRESH : key;
    }

    @Override
    public void submit(@Nullable VaultKey key, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean hasFoil, int outlineColor) {
        VaultLook.Look l = new VaultLook.Look();
        l.tier = tier;
        l.key(key == FRESH ? null : key);
        VaultLook.draw(l, pose, collector, light, null);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        VaultLook.extents(output);
    }
}
