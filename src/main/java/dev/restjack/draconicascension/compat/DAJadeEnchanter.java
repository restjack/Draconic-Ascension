package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.enchanter.EnchanterBlock;
import dev.restjack.draconicascension.enchanter.EnchanterTile;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.RedstoneControl;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Draconic Enchanter (#422): stored OP and the tier's cap (the item tooltip's words); #492 (from #435):
 * "Auto: On" with the job list's length while Auto is on, and the redstone line when the Control is not Always on;
 * details: owner.
 */
final class DAJadeEnchanter {
    private DAJadeEnchanter() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "enchanter");

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, EnchanterTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, EnchanterBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof EnchanterTile t)) return;
            CompoundTag d = new CompoundTag();
            d.putLong("e", t.opStorage.getOPStored());
            d.putLong("m", t.opStorage.getMaxOPStored());
            d.putInt("bonus", t.tuning().bonus()[t.tier()]);
            d.putInt("max", dev.restjack.draconicascension.enchanter.EnchanterLogic.maxEnchantments(t.tuning(), t.tier())); // #602
            d.putBoolean("auto", t.auto.get());
            d.putInt("jobs", t.queue().size());
            d.putInt("rs", t.getRSMode().index);
            d.putString("owner", t.accessOwnerName());
            data.put("da_enchanter", d);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty("da_enchanter");
            if (t.isEmpty()) return;
            tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
            int bonus = t.getIntOr("bonus", 0);
            tooltip.add((bonus > 0 ? Component.translatable("tooltip.draconicascension.enchanter.cap", bonus)
                    : Component.translatable("tooltip.draconicascension.enchanter.cap_vanilla")).withStyle(ChatFormatting.GRAY));
            int max = t.getIntOr("max", 0); // #602: the Drake tier's limit
            if (max > 0) tooltip.add(Component.translatable("tooltip.draconicascension.enchanter.most", max).withStyle(ChatFormatting.GRAY));
            if (t.getBooleanOr("auto", false))
                tooltip.add(Component.translatable("jade.draconicascension.enchanter.auto", t.getIntOr("jobs", 0)).withStyle(ChatFormatting.GRAY));
            Component rs = RedstoneButton.jadeLine(RedstoneControl.STANDARD.mode(t.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
            Component owner = JadeLines.ownerDetail(accessor.showDetails(), t.getStringOr("owner", ""));
            if (owner != null) tooltip.add(owner);
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
