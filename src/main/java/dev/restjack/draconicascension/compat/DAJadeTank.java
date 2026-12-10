package dev.restjack.draconicascension.compat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.tank.TankBlock;
import dev.restjack.draconicascension.tank.TankTile;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.JadeIds;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Rift Tank (#11, its pick #9): the channel's colours (or "Not linked") and how full it is (Jade's
 * own bars list the fluids), and the stored energy in OP. Called from DAJade.
 * <p>
 * #284: the tip runs after Jade's own energy line (as the Rift Crystal's, {@code RiftJade}), so it can take that
 * "0 FE / 100k FE" bar out; it ran first before, and the energy showed twice.
 */
final class DAJadeTank {
    private DAJadeTank() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "rift_tank");

    static final String KEY = "da_tank";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, TankTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, TankBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof TankTile t)) return;
            CompoundTag c = new CompoundTag();
            var ch = t.channel();
            c.putLong("e", ch != null ? ch.op : t.opStorage.getOPStored());
            c.putLong("m", ch != null ? t.poolCap() : t.opStorage.getMaxOPStored());
            data.put(KEY, c);
        }

        @Override
        public Identifier getUid() {
            return UID;
        }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!(accessor.getBlockEntity() instanceof TankTile t) || t.look.get().isEmpty()) return;
            // energy in OP like the other DA blocks; Jade's own fluid bars show the fluids
            CompoundTag e = accessor.getServerData().getCompoundOrEmpty(KEY);
            if (!e.isEmpty()) {
                tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE);
                tooltip.add(JadeLines.stored(e.getLongOr("e", 0), e.getLongOr("m", 0)));
            }
            JsonObject o;
            try {
                o = JsonParser.parseString(t.look.get()).getAsJsonObject();
            } catch (RuntimeException ex) {
                return;
            }
            if (!o.has("l") || !o.get("l").getAsBoolean()) {
                tooltip.add(Component.translatable("screen.draconicascension.rift_tank.status.not_linked").withStyle(ChatFormatting.GRAY));
                return;
            }
            tooltip.add(Component.translatable("jade.draconicascension.rift_tank.channel", o.get("n").getAsString(), o.get("pct").getAsInt())
                    .withStyle(ChatFormatting.AQUA));
        }

        @Override
        public Identifier getUid() {
            return UID;
        }

        /** #284: after Jade's own energy line (priority 1000), so it can be taken out. */
        @Override
        public int getDefaultPriority() {
            return 10_000;
        }
    }
}
