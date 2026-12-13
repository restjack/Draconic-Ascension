package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.spawner.SoulSpawnerBlock;
import dev.restjack.draconicascension.spawner.SoulSpawnerTile;
import dev.restjack.draconicascension.spawner.SpawnerLogic;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.StatusBox;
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
 * Jade lines for the Soul Spawner tiers (#16): state, stored OP, soul mob, its mob near against the cap, next spawn,
 * mobs made, Mob Grinders in reach, redstone. Called from DAJade. #314: the state and cap lines are the screen's own
 * ({@link dev.restjack.draconicascension.spawner.SpawnerStatus} words and colours, {@link SoulSpawnerTile#capLine});
 * the server data is {@link SoulSpawnerTile#jadeData}.
 */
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
            if (!(accessor.getBlockEntity() instanceof SoulSpawnerTile s) || !(accessor.getLevel() instanceof ServerLevel sl)) return;
            data.put("da_soul_spawner", s.jadeData(sl));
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
            int rsCode = t.getIntOr("rs", 0); // #494: a Control stop in the Control panel's words
            tooltip.add(StatusBox.paint(Component.translatable(SpawnerLogic.lineKey(st, rsCode)), SpawnerLogic.lineState(st, rsCode)));
            tooltip.add(JadeLines.stored(t.getLongOr("e", 0), t.getLongOr("m", 0)));
            String mob = t.getStringOr("mob", "");
            if (!mob.isEmpty()) tooltip.add(Component.translatable("jade.draconicascension.soul_spawner.soul", SoulSpawnerTile.mobName(mob)).withStyle(ChatFormatting.GRAY));
            // #314: the screen's cap row, "Its mob near: 12 / 36"
            if (t.contains("cap") && !mob.isEmpty())
                tooltip.add(Component.translatable("screen.draconicascension.soul_spawner.row.cap").append(": ")
                        .append(SoulSpawnerTile.capLine(t.getIntOr("near", -1), t.getIntOr("cap", 0))).withStyle(ChatFormatting.GRAY));
            // #313: the cards that work, "Upgrades: Speed, Count"
            java.util.List<dev.restjack.draconicascension.spawner.SpawnerUpgrades.Kind> up = new java.util.ArrayList<>();
            for (var e : t.getListOrEmpty("up")) e.asString().map(dev.restjack.draconicascension.spawner.SpawnerUpgrades.Kind::of).ifPresent(up::add);
            if (!up.isEmpty()) tooltip.add(Component.translatable("screen.draconicascension.soul_spawner.upgrades").append(": ")
                    .append(SoulSpawnerTile.cardList(up)).withStyle(ChatFormatting.GRAY));
            int wait = t.getIntOr("wait", -1);
            if (st == SpawnerLogic.ST_RUNNING && wait >= 0)
                tooltip.add(Component.translatable("jade.draconicascension.soul_spawner.next", NumberFormat.seconds(wait)).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("jade.draconicascension.soul_spawner.spawned", NumberFormat.shortNum(t.getLongOr("n", 0))).withStyle(ChatFormatting.DARK_GRAY));
            int grinders = t.getIntOr("grinders", 0); // #314: a Mob Grinder's zone reaches its spawn area
            if (grinders > 0) tooltip.add(Component.translatable("jade.draconicascension.soul_spawner.grinders", NumberFormat.shortNum(grinders)).withStyle(ChatFormatting.DARK_GRAY));
            Component rs = RedstoneButton.jadeLine(SpawnerLogic.REDSTONE, t.getIntOr("rs", 0));
            if (rs != null) tooltip.add(rs);
        }

        @Override
        public Identifier getUid() { return UID; }
    }
}
