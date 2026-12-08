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

/** Jade lines for the Rift Charger (rule 5): paired cards, channel, last second, upkeep; owner and name with details. */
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
            if (o.get("t").getAsInt() >= ChargeLogic.DRACONIC)
                tooltip.add(Component.translatable(k + "cards", o.get("cards").getAsInt(), o.get("ccap").getAsInt()).withStyle(ChatFormatting.LIGHT_PURPLE));
            String ch = o.get("ch").getAsString();
            tooltip.add(ch.isEmpty() ? Component.translatable(k + "no_channel").withStyle(ChatFormatting.GRAY)
                    : Component.translatable(k + "channel", JadeText.fit(ch, JadeText.NAME_CHARS)).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable(k + "rate", NumberFormat.shortNum(o.get("sec").getAsLong() / 20)).withStyle(ChatFormatting.GOLD));
            if (!o.get("paid").getAsBoolean()) tooltip.add(Component.translatable(k + "no_upkeep", NumberFormat.shortNum(o.get("upk").getAsLong())).withStyle(ChatFormatting.RED));
            if (accessor.showDetails()) {
                tooltip.add(Component.translatable(k + "upkeep", NumberFormat.shortNum(o.get("upk").getAsLong())).withStyle(ChatFormatting.DARK_GRAY));
                if (!o.get("owner").getAsString().isEmpty()) tooltip.add(JadeLines.owner(o.get("owner").getAsString()).withStyle(ChatFormatting.DARK_GRAY));
            }
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
