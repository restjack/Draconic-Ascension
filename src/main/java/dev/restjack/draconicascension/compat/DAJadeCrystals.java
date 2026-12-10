package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.fieldcrystal.FieldCrystalBlock;
import dev.restjack.draconicascension.fieldcrystal.FieldCrystalTile;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ward.WardCrystalBlock;
import dev.restjack.draconicascension.ward.WardCrystalTile;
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
 * Jade lines for the Field Crystal and the Ward Crystal (#138): the screen's status line, stored, redstone, and the
 * owner with details. Both are Draconic network crystals with the same lines in the same order. Called from DAJade.
 * <p>
 * #299: both tips run after Jade's own energy line (as the Rift Tank's, #284), so they can take that FE bar out; they
 * ran first before, and the energy likely showed twice.
 */
final class DAJadeCrystals {
    private DAJadeCrystals() {}

    static final Identifier FIELD = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "field_crystal");
    static final Identifier WARD = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "ward_crystal");
    static final String FIELD_KEY = "da_field", WARD_KEY = "da_ward";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(FieldData.INSTANCE, FieldCrystalTile.class);
        r.registerBlockDataProvider(WardData.INSTANCE, WardCrystalTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(FieldTip.INSTANCE, FieldCrystalBlock.class);
        r.registerBlockComponent(WardTip.INSTANCE, WardCrystalBlock.class);
    }

    enum FieldData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof FieldCrystalTile t)) return;
            data.put(FIELD_KEY, tag(JadeLines.pack(t.statusLine()), t.getEnergyStored(), t.getMaxEnergyStored(), t.redstoneMode(), t.accessOwnerName()));
        }

        @Override
        public Identifier getUid() { return FIELD; }
    }

    enum WardData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof WardCrystalTile t)) return;
            data.put(WARD_KEY, tag(JadeLines.pack(t.statusLine()), t.getEnergyStored(), t.getMaxEnergyStored(), t.redstoneMode(), t.accessOwnerName()));
        }

        @Override
        public Identifier getUid() { return WARD; }
    }

    private static CompoundTag tag(String state, long stored, long max, int rs, String owner) {
        CompoundTag t = new CompoundTag();
        t.putString("st", state);
        t.putLong("e", stored);
        t.putLong("m", max);
        t.putInt("rs", rs);
        t.putString("owner", owner == null ? "" : owner);
        return t;
    }

    enum FieldTip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            lines(tooltip, accessor, FIELD_KEY);
        }

        @Override
        public Identifier getUid() { return FIELD; }

        /** #299: after Jade's own energy line (priority 1000), so it can be taken out (as #284). */
        @Override
        public int getDefaultPriority() {
            return 10_000;
        }
    }

    enum WardTip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            lines(tooltip, accessor, WARD_KEY);
        }

        @Override
        public Identifier getUid() { return WARD; }

        /** #299: after Jade's own energy line (priority 1000), so it can be taken out (as #284). */
        @Override
        public int getDefaultPriority() {
            return 10_000;
        }
    }

    /** State, stored, redstone, owner (details): the same for both crystals. */
    private static void lines(ITooltip tooltip, BlockAccessor accessor, String key) {
        CompoundTag t = accessor.getServerData().getCompoundOrEmpty(key);
        if (t.isEmpty()) return;
        // Jade's generic energy bar reads the FE capability; the crystal shows its own OP line instead (as Rift does)
        tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE);
        Component state = JadeLines.state(t.getStringOr("st", ""));
        if (state != null) tooltip.add(state);
        tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
        Component rs = RedstoneButton.jadeLine(RedstoneControl.STANDARD.mode(t.getIntOr("rs", 0)));
        if (rs != null) tooltip.add(rs);
        Component owner = JadeLines.ownerDetail(accessor.showDetails(), t.getStringOr("owner", ""));
        if (owner != null) tooltip.add(owner);
    }
}
