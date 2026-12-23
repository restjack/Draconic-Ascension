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

/**
 * Jade lines for the Fusion Conductor (moved from the fork's DEJadePlugin), and the list of DA's other providers. Jade loads
 * this only when installed. Which provider covers which block: {@code docs/ui/JADE.md} (#138).
 */
@WailaPlugin(DraconicAscension.MODID)
public class DAJade implements IWailaPlugin {
    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "fusion_conductor");
    static final String KEY = "da_conductor";

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Data.INSTANCE, TileFusionConductor.class);
        DAJadeGadgets.register(registration); // Compact Energy Core + Rift Magnet (1.4.0)
        DAJadeGenerator.register(registration); // Compact Generator
        DAJadeCrop.register(registration); // Chaos Crux, Chaos Planter Feeder, planters growing Chaos Seeds
        DAJadeCelestial.register(registration); // Celestial Manipulator tiers
        DAJadeNexus.register(registration); // Chaotic Rift Nexus (#12)
        DAJadeEnchanter.register(registration); // Draconic Enchanter (#422)
        DAJadeGrinder.register(registration); // Mob Grinder tiers (job 12)
        DAJadePedestal.register(registration); // Portal Pedestal
        DAJadeSummoning.register(registration); // Chaos Summoning Crystal (job 16)
        DAJadeVault.register(registration); // Rift Vault (job 19)
        DAJadeSolar.register(registration); // Solar Crystal (#112)
        DAJadeCatalyst.register(registration); // Crystal Network Monitor (#113)
        DAJadeCrystals.register(registration); // Field Crystal, Ward Crystal (#138)
        DAJadeMonitor.register(registration); // Core Monitor (#138)
        DAJadeTerminal.register(registration); // Vault Terminal (#138)
        DAJadeTank.register(registration); // Rift Tank (#11)
        DAJadeSpawner.register(registration); // Soul Spawner tiers (#16)
        DAJadeLaunchPad.register(registration); // Launch Pads (#357)
        DAJadeElevator.register(registration); // Elevator Crystals (#358)
        DAJadeRepair.register(registration); // Repair Stations (#421)
        DAJadeDisenchanter.register(registration); // Disenchanters (#499)
        DAJadeQuarry.register(registration); // Crystal Quarry (#511)
        DAJadeChrono.register(registration); // Chrono Crystal (#512)
        DAJadeCompanion.register(registration); // Crystal Companion (#613)
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Tip.INSTANCE, FusionConductor.class);
        DAJadeGadgets.registerClient(registration);
        DAJadeGenerator.registerClient(registration);
        DAJadeCrop.registerClient(registration);
        DAJadeCelestial.registerClient(registration);
        DAJadeNexus.registerClient(registration);
        DAJadeEnchanter.registerClient(registration); // #422
        DAJadeGrinder.registerClient(registration);
        DAJadePedestal.registerClient(registration);
        DAJadeSummoning.registerClient(registration);
        DAJadeVault.registerClient(registration);
        DAJadeSolar.registerClient(registration); // Solar Crystal (#112)
        DAJadeCatalyst.registerClient(registration); // Crystal Network Monitor (#113)
        DAJadeCrystals.registerClient(registration); // Field Crystal, Ward Crystal (#138)
        DAJadeMonitor.registerClient(registration); // Core Monitor (#138)
        DAJadeTerminal.registerClient(registration); // Vault Terminal (#138)
        DAJadeTank.registerClient(registration); // Rift Tank (#11)
        DAJadeSpawner.registerClient(registration); // Soul Spawner tiers (#16)
        DAJadeLaunchPad.registerClient(registration); // Launch Pads (#357)
        DAJadeElevator.registerClient(registration); // Elevator Crystals (#358)
        DAJadeRepair.registerClient(registration); // Repair Stations (#421)
        DAJadeDisenchanter.registerClient(registration); // Disenchanters (#499)
        DAJadeQuarry.registerClient(registration); // Crystal Quarry (#511)
        DAJadeChrono.registerClient(registration); // Chrono Crystal (#512)
        DAJadeCompanion.registerClient(registration); // Crystal Companion (#613)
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
            // #654: the craft status without its speed line; the speed line comes once, below
            for (String line : TileFusionConductor.withoutSpeed(status).getString().split("\n"))
                if (!line.isBlank()) tooltip.add(Component.literal(line).withStyle(ChatFormatting.GRAY)); // already translated
            tooltip.add(JadeLines.stored(f.getLongOr("stored", 0), f.getLongOr("max", 0)));
            // the screen's speed line (capacitor tooltip); none with no capacitor
            Component speed = TileFusionConductor.speedLine(f.getIntOr("tier", 0));
            if (speed != null) tooltip.add(speed);
            if (!f.getBooleanOr("power", true))
                tooltip.add(Component.translatable("jade.draconicascension.fusion_conductor.injectors_off").withStyle(ChatFormatting.DARK_PURPLE));
            if (f.contains("lock")) tooltip.add(Component.translatable("jade.draconicascension.fusion_conductor.lock", BuiltInRegistries.ITEM.getValue(
                    Identifier.parse(f.getStringOr("lock", "minecraft:air"))).getDefaultInstance().getHoverName()).withStyle(ChatFormatting.LIGHT_PURPLE));
            // redstone after the key values and modes (docs/ui/JADE.md, #162)
            Component rs = RedstoneButton.jadeLine(RedstoneControl.CONDUCTOR.mode(f.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
            if (accessor.showDetails()) {
                tooltip.add(Component.translatable("jade.draconicascension.fusion_conductor.crafts", NumberFormat.shortNum(f.getLongOr("crafts", 0))).withStyle(ChatFormatting.DARK_GRAY));
                Component owner = JadeLines.ownerDetail(true, f.getStringOr("owner", ""));
                if (owner != null) tooltip.add(owner);
            }
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
