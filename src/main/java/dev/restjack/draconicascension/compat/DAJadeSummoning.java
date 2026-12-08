package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.respawn.GuardianRespawn;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.respawn.SummoningCrystalBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Chaos Summoning Crystal: the ritual's state (with the island's cooldown left, #119) and how many
 * compass points have a crystal.
 * The crystal has no block entity, so the data provider is registered on the block class. Called from DAJade.
 */
final class DAJadeSummoning {
    private DAJadeSummoning() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "chaos_summoning_crystal");
    static final String KEY = "da_summon";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, SummoningCrystalBlock.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, SummoningCrystalBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getLevel() instanceof ServerLevel level)) return;
            GuardianRespawn.Status st = GuardianRespawn.cachedStatus(level, accessor.getPosition());
            CompoundTag t = new CompoundTag();
            t.putInt("s", st.state().ordinal());
            t.putLong("t", st.left());
            t.putInt("n", st.crystals());
            data.put(KEY, t);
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
            GuardianRespawn.State[] states = GuardianRespawn.State.values();
            int s = t.getIntOr("s", 0);
            GuardianRespawn.State state = s >= 0 && s < states.length ? states[s] : GuardianRespawn.State.DISABLED;
            long left = t.getLongOr("t", 0);
            String base = "jade.draconicascension.summoning.";
            Component line = switch (state) {
                case DISABLED -> Component.translatable(base + "disabled").withStyle(ChatFormatting.RED);
                case OFF_CENTRE -> Component.translatable(base + "off_centre").withStyle(ChatFormatting.GRAY);
                case HAS_GUARDIAN -> Component.translatable(base + "has_guardian").withStyle(ChatFormatting.RED);
                case CHARGING -> Component.translatable(base + "charging", NumberFormat.duration((left + 19) / 20)).withStyle(ChatFormatting.LIGHT_PURPLE);
                case COOLDOWN -> Component.translatable(base + "cooldown", NumberFormat.duration((left + 999) / 1000)).withStyle(ChatFormatting.GOLD); // rounds up, like the chat hint
                case READY -> Component.translatable(base + "ready").withStyle(ChatFormatting.GREEN);
            };
            tooltip.add(line);
            if (state != GuardianRespawn.State.DISABLED && state != GuardianRespawn.State.OFF_CENTRE)
                tooltip.add(Component.translatable(base + "crystals", t.getIntOr("n", 0)).withStyle(ChatFormatting.GRAY));
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
