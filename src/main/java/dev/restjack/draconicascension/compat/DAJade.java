package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.fusion.FusionConductor;
import dev.restjack.draconicascension.fusion.TileFusionConductor;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** Jade lines for the Fusion Conductor (moved from the fork's DEJadePlugin). Jade loads this only when installed. */
@WailaPlugin(DraconicAscension.MODID)
public class DAJade implements IWailaPlugin {
    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "fusion_conductor");
    static final String KEY = "da_conductor";

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Data.INSTANCE, TileFusionConductor.class);
        DAJadeGadgets.register(registration); // Compact Energy Core + Rift Magnet (1.4.0)
        DAJadeGenerator.register(registration); // Compact Generator
        DAJadeCrop.register(registration); // Chaos Crux, Chaos Feeder, planters growing Chaos Seeds
        DAJadeCelestial.register(registration); // Celestial Manipulator tiers
        DAJadeGrinder.register(registration); // Mob Grinder tiers (job 12)
        DAJadePedestal.register(registration); // Advanced Dislocator Pedestal
        DAJadeSummoning.register(registration); // Chaos Summoning Crystal (job 16)
        DAJadeVault.register(registration); // Rift Vault (job 19)
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Tip.INSTANCE, FusionConductor.class);
        DAJadeGadgets.registerClient(registration);
        DAJadeGenerator.registerClient(registration);
        DAJadeCrop.registerClient(registration);
        DAJadeCelestial.registerClient(registration);
        DAJadeGrinder.registerClient(registration);
        DAJadePedestal.registerClient(registration);
        DAJadeSummoning.registerClient(registration);
        DAJadeVault.registerClient(registration);
        DAJadeLight.registerClient(registration); // crystal light shape (issue #67)
        DAJadeTrophy.registerClient(registration); // Trophy Pedestal item and owner (#127)
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof TileFusionConductor c)) return;
            CompoundTag tag = new CompoundTag();
            // Sent as a Component, not text, so the player's own language is used, also on a dedicated server (DA 1.1.1).
            var ops = c.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
            if (c.status.get() != null) ComponentSerialization.CODEC.encodeStart(ops, c.status.get()).result().ifPresent(t -> tag.put("status", t));
            tag.putLong("stored", c.opStorage.getOPStored());
            tag.putLong("max", c.opStorage.getMaxOPStored());
            tag.putInt("tier", c.tier());
            tag.putBoolean("power", c.powerInjectors.get());
            tag.putString("owner", c.ownerName.get());
            tag.putLong("crafts", c.crafts.get());
            tag.putInt("rs", c.redstoneMode.get());
            var lock = c.lockedRecipe();
            if (lock != null) tag.putString("lock", BuiltInRegistries.ITEM.getKey(lock.value().getResultItem(c.getLevel().registryAccess()).getItem()).toString());
            data.put(KEY, tag);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag f = accessor.getServerData().getCompoundOrEmpty(KEY);
            if (f.isEmpty()) return;
            var ops = accessor.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
            Component status = f.get("status") == null ? Component.empty()
                    : ComponentSerialization.CODEC.parse(ops, f.get("status")).result().orElse(Component.empty());
            for (String line : status.getString().split("\n")) if (!line.isBlank()) tooltip.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.literal(NumberFormat.shortNum(f.getLongOr("stored", 0)) + " / " + NumberFormat.shortNum(f.getLongOr("max", 0)) + " " + NumberFormat.OP).withStyle(ChatFormatting.GOLD));
            int tier = f.getIntOr("tier", 0);
            tooltip.add(Component.literal("Speed " + TileFusionConductor.speed(tier) + "x, energy " + TileFusionConductor.trim(TileFusionConductor.energyFactor(tier)) + "x"
                    + (f.getBooleanOr("power", true) ? "" : " (power injectors off)")).withStyle(ChatFormatting.DARK_PURPLE));
            Component rs = RedstoneButton.jadeLine(RedstoneControl.CONDUCTOR.mode(f.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
            if (f.contains("lock")) tooltip.add(Component.literal("Locked: ").append(BuiltInRegistries.ITEM.getValue(
                    Identifier.parse(f.getStringOr("lock", "minecraft:air"))).getDefaultInstance().getHoverName()).withStyle(ChatFormatting.LIGHT_PURPLE));
            if (accessor.showDetails()) {
                tooltip.add(Component.literal("Crafts: " + f.getLongOr("crafts", 0)).withStyle(ChatFormatting.DARK_GRAY));
                if (!f.getStringOr("owner", "").isEmpty()) tooltip.add(Component.literal("Owner: " + f.getStringOr("owner", "")).withStyle(ChatFormatting.DARK_GRAY));
            }
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
