package dev.restjack.draconicascension.compat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.catalyst.CatalystBlock;
import dev.restjack.draconicascension.catalyst.CatalystLogic;
import dev.restjack.draconicascension.catalyst.CatalystTile;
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

/**
 * Jade lines for the Crystal Network Monitor (#113), the same as its screen's status box and totals: the state line
 * ("3 crystals · 2 machines · 1 warning" in the state's colour, or "Not linked (...)"), stored, In / Out, and the
 * redstone output with the comparator level. Same lang keys and status rule ({@link CatalystLogic#statusState}) as the
 * screen. Shows the totals and counts anyone may see (the limited view, audit L6) from the block's last walk; Jade never
 * starts one. Called from DAJade.
 */
final class DAJadeCatalyst {
    private DAJadeCatalyst() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "crystal_catalyst");
    private static final String S = "screen.draconicascension.crystal_catalyst.";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, CatalystTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, CatalystBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof CatalystTile t)) return;
            JsonObject j = t.jadeState();
            if (j != null) data.putString("da_network", j.toString());
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            String raw = accessor.getServerData().getStringOr("da_network", "");
            if (raw.isEmpty()) return;
            JsonObject s;
            try {
                s = JsonParser.parseString(raw).getAsJsonObject();
            } catch (RuntimeException e) {
                return; // bad data from the server: show nothing rather than throw
            }
            var state = CatalystLogic.statusState(s);
            if (CatalystLogic.ownLinks(s) == 0) {
                tooltip.add(StatusBox.paint(Component.translatable(S + "sum.no_link"), state));
                return;
            }
            long warns = CatalystLogic.warnings(s);
            tooltip.add(StatusBox.paint(Component.translatable(S + "sum.head", count("crystals", num(s, "nn")),
                    count("machines", num(s, "nm")), count("warnings", warns)), state));
            CatalystLogic.Totals t = CatalystLogic.totals(s);
            tooltip.add(JadeLines.stored(t.stored(), t.capacity()).withStyle(ChatFormatting.GOLD));
            tooltip.add(JadeLines.flow(t.in(), t.out()).withStyle(ChatFormatting.AQUA));
            int rs = CatalystLogic.OUTPUT.load((int) num(s, "rs"));
            tooltip.add(Component.translatable(S + "sum.red", Component.translatable(CatalystLogic.OUTPUT.option(rs).key()),
                    num(s, "cmp")).withStyle(ChatFormatting.GRAY));
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    /** "1 crystal" / "3 crystals", the same keys as the screen (#160). */
    private static Component count(String noun, long n) {
        return Component.translatable(S + CatalystLogic.countKey(noun, n), n);
    }

    private static long num(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsLong() : 0;
    }
}
