package dev.restjack.draconicascension.riftcharge;

import dev.restjack.draconicascension.ui.NumberFormat;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.compat.JadeLines;
import dev.restjack.draconicascension.compat.JadeText;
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
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Rift Charger (rule 5): paired cards, channel, last second, upkeep; owner and name with details.
 * #487: "Off" / "Waiting for redstone" first while the Control stops it, and the Control's mode (not for Always on).
 */
@WailaPlugin(DraconicAscension.MODID)
public class ChargeJade implements IWailaPlugin {
    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "rift_charger");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Data.INSTANCE, ChargerTile.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Tip.INSTANCE, ChargerBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof ChargerTile t) data.putString("da_rift_charger", t.jade().toString());
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            String raw = accessor.getServerData().getStringOr("da_rift_charger", "");
            if (raw.isEmpty()) return;
            JsonObject o = JsonParser.parseString(raw).getAsJsonObject();
            String k = "jade.draconicascension.rift_charger.";
            // #487: stopped by the Control first, in the Control panel's words
            int rsCode = o.has("rs") ? o.get("rs").getAsInt() : 0;
            if (o.has("run") && !o.get("run").getAsBoolean())
                tooltip.add(dev.restjack.draconicascension.ui.StatusBox.text(dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.stopLine(rsCode)));
            if (o.get("t").getAsInt() >= ChargeLogic.DRACONIC)
                tooltip.add(Component.translatable(k + "cards", o.get("cards").getAsInt(), o.get("ccap").getAsInt()).withStyle(ChatFormatting.LIGHT_PURPLE));
            String ch = o.get("ch").getAsString();
            tooltip.add(ch.isEmpty() ? JadeLines.noChannel(k + "no_channel")
                    : JadeLines.channel(Component.translatable(k + "channel", JadeText.fit(ch, JadeText.NAME_CHARS)), o.has("col") ? o.get("col").getAsInt() : -1));
            tooltip.add(Component.translatable(k + "rate", NumberFormat.shortNum(o.get("sec").getAsLong() / 20)).withStyle(ChatFormatting.GOLD));
            if (!o.get("paid").getAsBoolean()) tooltip.add(Component.translatable(k + "no_upkeep", NumberFormat.shortNum(o.get("upk").getAsLong())).withStyle(ChatFormatting.RED));
            // #487: the Control's mode after the key values (docs/ui/JADE.md, #162); nothing for Always on
            Component rs = dev.restjack.draconicascension.ui.RedstoneButton.jadeLine(dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.mode(rsCode));
            if (rs != null) tooltip.add(rs);
            if (accessor.showDetails()) {
                tooltip.add(Component.translatable(k + "upkeep", NumberFormat.shortNum(o.get("upk").getAsLong())).withStyle(ChatFormatting.DARK_GRAY));
                Component owner = JadeLines.ownerDetail(true, o.get("owner").getAsString());
                if (owner != null) tooltip.add(owner);
            }
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
