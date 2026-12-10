package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.nexus.NexusBlock;
import dev.restjack.draconicascension.nexus.NexusLogic;
import dev.restjack.draconicascension.nexus.NexusTile;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusBox;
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

/** Jade lines for the Chaotic Rift Nexus (#12): the state (as the screen says it), OP, upkeep while linked; details: owner. */
final class DAJadeNexus {
    private DAJadeNexus() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "rift_nexus");

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, NexusTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, NexusBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof NexusTile n)) return;
            CompoundTag t = new CompoundTag();
            t.putLong("e", n.opStorage.getOPStored());
            t.putLong("m", n.opStorage.getMaxOPStored());
            t.putInt("st", n.state());
            t.putLong("up", n.tuning().upkeep());
            t.putLong("need", NexusLogic.needed(n.tuning(), false));
            t.putString("owner", n.ownerName.get());
            data.put("da_rift_nexus", t);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty("da_rift_nexus");
            if (t.isEmpty()) return;
            int st = t.getIntOr("st", NexusLogic.OFF);
            tooltip.add(StatusBox.paint(Component.translatable("screen.draconicascension.rift_nexus.state." + NexusLogic.stateKey(st),
                    NumberFormat.shortNum(t.getLongOr("need", 0))), NexusLogic.statusState(st)));
            tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
            if (st == NexusLogic.LINKED)
                tooltip.add(Component.translatable("jade.draconicascension.rift_nexus.upkeep", NumberFormat.shortNum(t.getLongOr("up", 0))).withStyle(ChatFormatting.GRAY));
            Component owner = JadeLines.ownerDetail(accessor.showDetails(), t.getStringOr("owner", ""));
            if (owner != null) tooltip.add(owner);
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
