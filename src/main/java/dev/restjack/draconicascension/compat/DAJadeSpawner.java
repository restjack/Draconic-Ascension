package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.spawner.SoulSpawnerBlock;
import dev.restjack.draconicascension.spawner.SoulSpawnerTile;
import dev.restjack.draconicascension.spawner.SpawnerLogic;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.RedstoneControl;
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

/** Jade lines for the Soul Spawner tiers (#16): state, stored OP, soul mob, next spawn, mobs made, redstone. Called from DAJade. */
final class DAJadeSpawner {
    private DAJadeSpawner() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "soul_spawner");

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, SoulSpawnerTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, SoulSpawnerBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof SoulSpawnerTile s)) return;
            CompoundTag t = new CompoundTag();
            t.putLong("e", s.opStorage.getOPStored());
            t.putLong("m", s.opStorage.getMaxOPStored());
            t.putInt("st", s.status.get());
            t.putInt("rs", s.getRSMode().index);
            Identifier mob = s.mobId();
            if (mob != null) t.putString("mob", mob.toString());
            t.putInt("wait", s.waitTicks());
            t.putLong("n", s.spawned.get());
            data.put("da_soul_spawner", t);
        }

        @Override
        public Identifier getUid() { return UID; }
    }

    enum Tip implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag t = accessor.getServerData().getCompoundOrEmpty("da_soul_spawner");
            if (t.isEmpty()) return;
            // #138: the state first, in its colour and icon, then stored, key values, redstone
            int st = t.getIntOr("st", SpawnerLogic.ST_NO_SOUL);
            tooltip.add(StatusBox.paint(Component.translatable("screen.draconicascension.soul_spawner.state." + SpawnerLogic.stateKey(st)),
                    SpawnerLogic.statusState(st)));
            tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
            String mob = t.getStringOr("mob", "");
            if (!mob.isEmpty()) tooltip.add(Component.translatable("jade.draconicascension.soul_spawner.soul", SoulSpawnerTile.mobName(mob)).withStyle(ChatFormatting.GRAY));
            int wait = t.getIntOr("wait", -1);
            if (st == SpawnerLogic.ST_RUNNING && wait >= 0)
                tooltip.add(Component.translatable("jade.draconicascension.soul_spawner.next", NumberFormat.seconds(wait)).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("jade.draconicascension.soul_spawner.spawned", NumberFormat.shortNum(t.getLongOr("n", 0))).withStyle(ChatFormatting.DARK_GRAY));
            Component rs = RedstoneButton.jadeLine(RedstoneControl.STANDARD.mode(t.getIntOr("rs", 0)));
            if (rs != null) tooltip.add(rs);
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
