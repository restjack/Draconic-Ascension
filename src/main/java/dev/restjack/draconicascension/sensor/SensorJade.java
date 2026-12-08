package dev.restjack.draconicascension.sensor;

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
 * Jade lines for the Draconic Sensor (job 09), Draconic and Chaotic tiers only (the spec): what it watches and the value,
 * the redstone out, the last name it saw; with details the Rift channel and the owner. The last name and the channel go
 * only to the owner, their team or an op (issue #9).
 */
@WailaPlugin(DraconicAscension.MODID)
public class SensorJade implements IWailaPlugin {
    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "draconic_sensor");
    private static final String KEY = "da_sensor";

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Data.INSTANCE, SensorTile.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Tip.INSTANCE, SensorBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof SensorTile t) || !SensorLogic.hasComparator(t.tier())) return;
            CompoundTag tag = new CompoundTag();
            tag.putInt("w", t.watch());
            tag.putLong("v", t.value());
            tag.putInt("out", t.output());
            tag.putString("st", t.status());
            // names and the channel only for the owner, their team or an op (run 4a's rule, issue #9)
            boolean all = accessor.getPlayer() instanceof net.minecraft.server.level.ServerPlayer sp && t.seesAll(sp);
            if (all && !t.seen().isEmpty()) {
                tag.putString("seen", t.seen().get(0).text());
                tag.putBoolean("lit", t.seen().get(0).literal());
            }
            if (all && t.channel() != null) dev.restjack.draconicascension.rift.api.RiftApi.channels().view(t.channel())
                    .ifPresent(v -> tag.putString("ch", v.name()));
            tag.putString("owner", t.ownerName());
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
            String k = "jade.draconicascension.sensor.";
            int w = SensorLogic.clamp(f.getIntOr("w", 0), 0, SensorLogic.WATCH_KEYS.length - 1);
            Component watch = Component.translatable("screen.draconicascension.sensor.watch." + SensorLogic.WATCH_KEYS[w]);
            String st = f.getStringOr("st", "running");
            if (!st.equals("running")) tooltip.add(Component.translatable(k + "watch_problem", watch,
                    Component.translatable("screen.draconicascension.sensor.st." + st)).withStyle(ChatFormatting.RED));
            else tooltip.add(Component.translatable(k + "watch." + (SensorLogic.isOnOff(w) ? "onoff" : w == SensorLogic.W_ENERGY ? "pct" : "count"),
                    watch, f.getLongOr("v", 0), Component.translatable(k + (f.getLongOr("v", 0) > 0 ? "yes" : "no"))).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable(k + "signal", f.getIntOr("out", 0)).withStyle(f.getIntOr("out", 0) > 0 ? ChatFormatting.RED : ChatFormatting.GRAY));
            if (f.contains("seen")) tooltip.add(Component.translatable(k + "seen",
                    Component.literal(JadeText.fit(SensorTile.seenName(f.getStringOr("seen", ""), f.getBooleanOr("lit", false)).getString(), JadeText.NAME_CHARS))).withStyle(ChatFormatting.LIGHT_PURPLE));
            if (accessor.showDetails()) {
                if (f.contains("ch")) tooltip.add(Component.translatable(k + "channel", JadeText.fit(f.getStringOr("ch", ""), JadeText.NAME_CHARS)).withStyle(ChatFormatting.DARK_AQUA));
                if (!f.getStringOr("owner", "").isEmpty()) tooltip.add(JadeLines.owner(f.getStringOr("owner", "")).withStyle(ChatFormatting.DARK_GRAY));
            }
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
