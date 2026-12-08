package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.weave.WeaveBlock;
import dev.restjack.draconicascension.weave.WeaveCard;
import dev.restjack.draconicascension.weave.WeaveLogic;
import dev.restjack.draconicascension.weave.WeaveTile;
import net.minecraft.ChatFormatting;
import java.util.ArrayList;
import java.util.List;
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
 * Jade lines for the Weave Relay and Weave I/O (#80): the network name, links and crystal count, each side that is In or Out
 * and each wireless card (colour, value, problems) and the colours that are on. Names only for the owner, their team or an op; strangers see
 * counts and values.
 */
@WailaPlugin(DraconicAscension.MODID)
public class DAJadeWeave implements IWailaPlugin {
    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "weave_crystal");
    private static final String KEY = "da_weave";

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Data.INSTANCE, WeaveTile.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Tip.INSTANCE, WeaveBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof WeaveTile t)) return;
            boolean all = accessor.getPlayer() instanceof net.minecraft.server.level.ServerPlayer sp && t.seesAll(sp);
            CompoundTag tag = new CompoundTag();
            if (all) tag.putString("name", t.networkName());
            tag.putInt("links", t.links().size());
            tag.putInt("net", t.netSize());
            tag.putIntArray("ch", t.channels());
            List<Integer> cards = new ArrayList<>();
            for (int i = 0; i < t.rowCount(); i++) {
                if (!t.rowOn(i)) continue; // Off sides say nothing
                WeaveCard.Settings s = t.card(i);
                cards.addAll(List.of(s.out() ? 1 : 0, s.colour(), t.cardValue(i), t.cardBroken(i) ? 1 : t.cardHeld(i) ? 2 : 0, s.target()));
            }
            tag.putIntArray("cards", cards.stream().mapToInt(Integer::intValue).toArray());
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
            String k = "jade.draconicascension.weave.";
            String name = f.getStringOr("name", "");
            if (!name.isEmpty()) tooltip.add(Component.translatable(k + "name", JadeText.fit(name, JadeText.NAME_CHARS)).withStyle(ChatFormatting.LIGHT_PURPLE));
            tooltip.add(Component.translatable(k + "links", f.getIntOr("links", 0), f.getIntOr("net", 1)).withStyle(ChatFormatting.GRAY));
            int[] c = f.getIntArray("cards").orElse(new int[0]);
            for (int i = 0; i + 4 < c.length; i += 5) {
                Component line = Component.translatable(k + "card", Component.translatable("screen.draconicascension.weave." + (c[i] == 1 ? "out" : "in")),
                        WeaveCard.colourName(c[i + 1]), WeaveCard.targetName(Math.max(0, c[i + 4])), c[i + 2]);
                if (c[i + 3] == 1) line = Component.translatable(k + "broken", line);
                else if (c[i + 3] == 2) line = Component.translatable(k + "held", line);
                tooltip.add(line.copy().withStyle(c[i + 3] != 0 ? ChatFormatting.RED : c[i + 2] > 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY));
            }
            int[] ch = f.getIntArray("ch").orElse(new int[0]);
            if (accessor.showDetails() && ch.length == WeaveLogic.COLOURS) {
                for (int dye : WeaveLogic.ORDER)
                    if (ch[dye] > 0) tooltip.add(Component.translatable(k + "channel", WeaveCard.colourName(dye), ch[dye]).withStyle(ChatFormatting.DARK_AQUA));
            }
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
