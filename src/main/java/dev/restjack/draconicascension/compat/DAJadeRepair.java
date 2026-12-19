package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.repair.RepairConfig;
import dev.restjack.draconicascension.repair.RepairLogic;
import dev.restjack.draconicascension.repair.RepairStationBlock;
import dev.restjack.draconicascension.repair.RepairStationTile;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusBox;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.JadeIds;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Repair Station (#421): its state (the screen's words; #497: a Control stop in the Control panel's), the item's durability while one is in, and
 * the stored energy. Runs after Jade's own energy line (as the Launch Pad's, #357), so it can take that FE bar out.
 */
final class DAJadeRepair {
    private DAJadeRepair() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "repair_station");
    static final String KEY = "da_repair";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, RepairStationTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, RepairStationBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof RepairStationTile t)) return;
            CompoundTag c = new CompoundTag();
            c.putInt("st", t.state.get());
            c.putInt("rate", (int) Math.round(RepairLogic.perSecond(t.tuning(), t.tier(), t.rate.get()))); // #602: points a second
            c.putInt("rs", t.getRSMode().index); // #497: a Control stop in the Control panel's words
            c.putBoolean("on", RepairConfig.enabled());
            c.putLong("e", t.energy.getOPStored());
            c.putLong("m", t.energy.getMaxOPStored());
            ItemStack s = t.items.getStackInSlot(0);
            if (!s.isEmpty() && s.isDamageableItem()) {
                c.putInt("dmg", s.getDamageValue());
                c.putInt("max", s.getMaxDamage());
            }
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
            tooltip.remove(JadeIds.UNIVERSAL_ENERGY_STORAGE); // the stored line below says it
            RepairLogic.State st = RepairLogic.State.of(t.getIntOr("st", 0));
            if (st == RepairLogic.State.OFF) { // #497: the Control panel's words for a Control stop
                tooltip.add(StatusBox.text(RepairLogic.offLine(t.getBooleanOr("on", true), t.getIntOr("rs", 0))));
            } else {
                Component words = st == RepairLogic.State.REPAIRING
                        ? Component.translatable("screen.draconicascension.repair_station.state.repairing.rate", NumberFormat.shortNum(t.getIntOr("rate", 0)))
                        : Component.translatable("screen.draconicascension.repair_station.state." + st.key());
                ChatFormatting colour = st == RepairLogic.State.REPAIRING || st == RepairLogic.State.DONE ? ChatFormatting.GREEN
                        : st == RepairLogic.State.EMPTY || st == RepairLogic.State.NO_POWER ? ChatFormatting.GOLD : ChatFormatting.RED;
                tooltip.add(words.copy().withStyle(colour));
            }
            if (t.contains("max")) {
                int max = t.getIntOr("max", 0);
                tooltip.add(Component.translatable("jade.draconicascension.repair_station.durability",
                        NumberFormat.shortNum(max - t.getIntOr("dmg", 0)), NumberFormat.shortNum(max)).withStyle(ChatFormatting.AQUA));
            }
            tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
        }

        @Override
        public Identifier getUid() { return UID; }

        /** After Jade's own energy line (priority 1000), so it can be taken out (as #299). */
        @Override
        public int getDefaultPriority() {
            return 10_000;
        }
    }
}
