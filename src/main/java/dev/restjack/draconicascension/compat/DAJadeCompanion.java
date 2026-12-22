package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.companion.CompanionRules;
import dev.restjack.draconicascension.companion.CrystalCompanion;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade lines for the Crystal Companion (#613): its tier and owner. Jade's own health line stays. The server sends the
 * owner's name, since a client only knows the owner's id.
 */
final class DAJadeCompanion {
    private DAJadeCompanion() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "crystal_companion");
    static final String KEY = "da_companion";

    static void register(IWailaCommonRegistration r) {
        r.registerEntityDataProvider(Data.INSTANCE, CrystalCompanion.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerEntityComponent(Tip.INSTANCE, CrystalCompanion.class);
    }

    enum Data implements IServerDataProvider<EntityAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, EntityAccessor accessor) {
            if (!(accessor.getEntity() instanceof CrystalCompanion c)) return;
            CompoundTag t = new CompoundTag();
            t.putInt("tier", c.tier());
            t.putString("owner", c.ownerName());
            data.put(KEY, t);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty(KEY);
            if (t.isEmpty()) return;
            int tier = Math.max(0, Math.min(t.getIntOr("tier", 0), CompanionRules.TIER_NAMES.length - 1));
            tooltip.add(Component.translatable("jade.draconicascension.crystal_companion.tier",
                    Component.translatable("tooltip.draconicascension.crystal_companion.tier." + CompanionRules.TIER_NAMES[tier])).withStyle(ChatFormatting.DARK_PURPLE));
            Component owner = JadeLines.ownerDetail(true, t.getStringOr("owner", ""));
            if (owner != null) tooltip.add(owner);
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
