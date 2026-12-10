package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.vault.RiftTabletLogic;
import dev.restjack.draconicascension.vault.RiftTerminalBlock;
import dev.restjack.draconicascension.vault.RiftTerminalTile;
import dev.restjack.draconicascension.vault.TerminalStatus;
import dev.restjack.draconicascension.vault.VaultConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.JadeIds;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Vault Terminal (#138): its list screen's status line ("Ready (5 OP/t for each open screen)" or
 * "No power") and its stored power. No owner: it lists each user's own channels. Called from DAJade.
 * <p>
 * #299: the tip runs after Jade's own energy line (as the Rift Tank's, #284), so it can take that FE bar out; it ran
 * first before, and the energy likely showed twice.
 */
final class DAJadeTerminal {
    private DAJadeTerminal() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "rift_terminal");
    static final String KEY = "da_terminal";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, RiftTerminalTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, RiftTerminalBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof RiftTerminalTile t)) return;
            long stored = t.energy.getOPStored();
            CompoundTag c = new CompoundTag();
            // the screen's line with the player standing at the terminal: power is the only thing Jade can tell
            c.putString("st", JadeLines.pack(TerminalStatus.of(stored, RiftTabletLogic.terminalUse(VaultConfig.remote(), 1), 0)));
            c.putLong("e", stored);
            c.putLong("m", t.energy.getMaxOPStored());
            data.put(KEY, c);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty(KEY);
            if (t.isEmpty()) return;
            tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE); // the OP line below says it
            Component state = JadeLines.state(t.getStringOr("st", ""));
            if (state != null) tooltip.add(state);
            tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
        }

        @Override
        public Identifier getUid() { return UID; }

        /** #299: after Jade's own energy line (priority 1000), so it can be taken out (as #284). */
        @Override
        public int getDefaultPriority() {
            return 10_000;
        }
    }
}
