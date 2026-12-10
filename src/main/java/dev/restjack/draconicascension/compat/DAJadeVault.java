package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.vault.RiftVaults;
import dev.restjack.draconicascension.vault.VaultBlock;
import dev.restjack.draconicascension.vault.VaultData;
import dev.restjack.draconicascension.vault.VaultKey;
import dev.restjack.draconicascension.vault.VaultLogic;
import dev.restjack.draconicascension.vault.VaultMenu;
import dev.restjack.draconicascension.vault.VaultNetwork;
import dev.restjack.draconicascension.vault.VaultSides;
import dev.restjack.draconicascension.vault.VaultStorage;
import dev.restjack.draconicascension.vault.VaultTile;
import dev.restjack.draconicascension.ui.CreativeTier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
 * Jade lines for the Rift Vault (job 19): channel name, colours and scope, owner or team, tier, fill, the Push / Pull
 * store while its power port is open (#178), sides. Called from DAJade.
 */
final class DAJadeVault {
    private DAJadeVault() {}

    static final Identifier UID = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "rift_vault");
    private static final String KEY = "da_vault";

    static void register(IWailaCommonRegistration r) {
        r.registerBlockDataProvider(Data.INSTANCE, VaultTile.class);
    }

    static void registerClient(IWailaClientRegistration r) {
        r.registerBlockComponent(Tip.INSTANCE, VaultBlock.class);
    }

    enum Data implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof VaultTile v) || v.key() == null || !(v.getLevel() instanceof ServerLevel sl)) return;
            var server = sl.getServer();
            CompoundTag t = new CompoundTag();
            VaultKey key = v.key();
            t.putString("key", key.asString());
            VaultData index = VaultNetwork.index();
            VaultData.Channel ch = index == null ? null : index.channel(v.channelId());
            if (ch != null) {
                t.putString("name", ch.name);
                t.putString("key_owner", ch.ownerName);
                t.putInt("tier", ch.tier);
            }
            VaultStorage st = VaultNetwork.storage(server, v.channelId());
            if (st != null) {
                t.putInt("used", st.usedSlots());
                t.putInt("slots", st.size());
                t.putLong("items", st.totalItems());
                t.putInt("mult", st.multiplier());
            } else t.putBoolean("broken", true);
            if (v.creative()) t.putBoolean("creative", true); // #215: Jade names the tier Creative
            t.putString("owner", v.ownerName());
            t.put("sides", new IntArrayTag(v.sides())); // run 2f: relative (Front, Back, Left, Right, Top, Bottom)
            if (!v.filter().isEmpty())
                t.putIntArray("filter", new int[]{v.filter().block ? 1 : 0, v.filter().items.size(), v.filter().chips.size()});
            t.putBoolean("left", key.scope() == VaultKey.Scope.TEAM && !VaultNetwork.ownerMayUse(server, v.owner(), key));
            // #178: the Push / Pull store while the vault takes power from its port (a cable or a crystal fills it)
            var port = v.energyPort();
            if (port != null) {
                t.putLong("pp_op", port.getOPStored());
                t.putLong("pp_max", port.getMaxOPStored());
            }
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
            VaultKey key = VaultKey.parse(t.getStringOr("key", ""));
            if (key == null) return;
            String name = t.getStringOr("name", "");
            boolean creative = t.getBooleanOr("creative", false); // #215: a Creative Vault says Creative, not Chaotic
            // every line stays within JadeText.MAX_CHARS: Jade draws one row per line, and a wide one spills across the HUD
            tooltip.add(Component.translatable("jade.draconicascension.rift_vault.channel",
                    name.isEmpty() ? VaultNetwork.tierColours(key, creative) : Component.literal(JadeText.fit(name, VaultMenu.NAME_MAX))).withStyle(ChatFormatting.AQUA));
            String keyOwner = JadeText.fit(t.getStringOr("key_owner", ""), JadeText.NAME_CHARS);
            boolean showKeyOwner = key.scope() != VaultKey.Scope.PUBLIC && !keyOwner.isEmpty();
            MutableComponent keyLine = Component.translatable("jade.draconicascension.rift_vault.key", VaultNetwork.colours(key),
                    VaultNetwork.scopeName(key.scope()).append(showKeyOwner ? " (" + keyOwner + ")" : ""));
            if (showKeyOwner && keyLine.getString().length() > JadeText.MAX_CHARS) {
                // long colour names plus a long owner name: the owner gets a line of its own
                tooltip.add(Component.translatable("jade.draconicascension.rift_vault.key", VaultNetwork.colours(key), VaultNetwork.scopeName(key.scope()))
                        .withStyle(ChatFormatting.DARK_AQUA));
                tooltip.add(Component.translatable("jade.draconicascension.rift_vault.key_owner", keyOwner).withStyle(ChatFormatting.DARK_AQUA));
            } else tooltip.add(keyLine.withStyle(ChatFormatting.DARK_AQUA));
            if (t.getBooleanOr("broken", false)) {
                tooltip.add(Component.translatable("jade.draconicascension.rift_vault.broken").withStyle(ChatFormatting.RED));
                return;
            }
            // run 2g: the channel is this vault's own tier; the line gives its slots (doubled for a double) and stack card
            int used = t.getIntOr("used", 0), slots = t.getIntOr("slots", 0);
            tooltip.add(Component.translatable("jade.draconicascension.rift_vault.size", CreativeTier.tierName(creative, RiftVaults.tierName(t.getIntOr("tier", 0))), slots,
                    t.getIntOr("mult", 1)).withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.translatable("jade.draconicascension.rift_vault.fill", used, slots, VaultLogic.fillText(used, slots),
                    NumberFormat.shortNum(t.getLongOr("items", 0))).withStyle(ChatFormatting.GOLD));
            boolean port = t.contains("pp_op");
            if (port) tooltip.add(Component.translatable("jade.draconicascension.rift_vault.push_power", NumberFormat.shortNum(t.getLongOr("pp_op", 0)),
                    NumberFormat.shortNum(t.getLongOr("pp_max", 0))).withStyle(ChatFormatting.GOLD));
            if (t.getBooleanOr("left", false))
                tooltip.add(Component.translatable("jade.draconicascension.rift_vault.owner_left").withStyle(ChatFormatting.RED));
            if (accessor.showDetails()) {
                tooltip.add(Component.literal(sidesLine(t.getIntArray("sides").orElse(new int[0]))).withStyle(ChatFormatting.DARK_GRAY));
                int[] f = t.getIntArray("filter").orElse(new int[0]);
                if (f.length == 3) tooltip.add(Component.translatable(f[0] != 0 ? "jade.draconicascension.rift_vault.filter.block"
                        : "jade.draconicascension.rift_vault.filter.allow", f[1], f[2]).withStyle(ChatFormatting.DARK_GRAY));
                if (port) tooltip.add(Component.translatable("jade.draconicascension.rift_vault.push_power.in").withStyle(ChatFormatting.DARK_GRAY));
                Component owner = JadeLines.ownerDetail(true, t.getStringOr("owner", ""));
                if (owner != null) tooltip.add(owner);
            }
        }

        /** "Sides: Both U D · In N · Out S W · Off E" with the short words; the long ones stay in the vault screen's tooltips. */
        private static String sidesLine(int[] raw) {
            int n = Math.min(6, raw.length);
            int[] modes = new int[n];
            for (int i = 0; i < n; i++) modes[i] = VaultLogic.mode(raw[i]);
            String[] letters = new String[6];
            for (int i = 0; i < 6; i++)
                letters[i] = Component.translatable("vault.draconicascension.side." + VaultSides.NAMES[i] + ".short").getString();
            String[] words = new String[VaultLogic.MODES];
            for (int m = 0; m < VaultLogic.MODES; m++)
                words[m] = Component.translatable("vault.draconicascension.mode." + VaultLogic.MODE_NAMES[m] + ".short").getString();
            return JadeText.compactSides(Component.translatable("jade.draconicascension.rift_vault.sides").getString(), modes, letters, words,
                    SIDE_GROUPS, Component.translatable("jade.draconicascension.rift_vault.sides.all").getString());
        }

        /** Groups in this order: both ways first, then in, out, off. */
        private static final int[] SIDE_GROUPS = {VaultLogic.BOTH, VaultLogic.INSERT, VaultLogic.EXTRACT, VaultLogic.OFF};

        @Override
        public Identifier getUid() { return UID; }
    }
}
