package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.NumberFormat;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * {@code /rift vault ...} (job 19), game masters only: list channels, show one, list orphans (items but no vault), move
 * a channel to another key, recover one (gives a Drake vault keyed to it). Registered as a second {@code rift} root,
 * which Brigadier merges with the Rift commands.
 */
final class VaultCommands {
    private VaultCommands() {}

    private static final String K = "command.draconicascension.rift_vault.";

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("rift").then(Commands.literal("vault").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("list").executes(c -> list(c, ""))
                        .then(Commands.argument("filter", StringArgumentType.word()).executes(c -> list(c, StringArgumentType.getString(c, "filter")))))
                .then(Commands.literal("info").then(Commands.argument("channel", StringArgumentType.string()).executes(VaultCommands::info)))
                .then(Commands.literal("orphans").executes(VaultCommands::orphans))
                .then(Commands.literal("move").then(Commands.argument("channel", StringArgumentType.string())
                        .then(Commands.argument("scope", StringArgumentType.word()).then(Commands.argument("owner", StringArgumentType.string())
                                .then(Commands.argument("c1", StringArgumentType.word()).then(Commands.argument("c2", StringArgumentType.word())
                                        .then(Commands.argument("c3", StringArgumentType.word()).executes(c -> move(c, null))
                                                .then(Commands.argument("tier", StringArgumentType.word()).executes(c -> move(c, StringArgumentType.getString(c, "tier")))))))))))
                .then(Commands.literal("recover").then(Commands.argument("channel", StringArgumentType.string()).executes(c -> recover(c, null))
                        .then(Commands.argument("player", EntityArgument.player()).executes(c -> recover(c, EntityArgument.getPlayer(c, "player"))))))
                // part 2: a lost Vault Tablet's pairs onto a new one
                .then(Commands.literal("tablets").then(Commands.argument("player", EntityArgument.player()).executes(VaultCommands::tablets)))
                .then(Commands.literal("tablet").then(Commands.literal("restore").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("tablet", StringArgumentType.word()).executes(VaultCommands::restoreTablet)))))));
    }

    /** A player's Vault Tablets (their ids and pairs), held or lost. */
    private static int tablets(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        var mine = RiftTabletData.get(c.getSource().getServer()).of(p.getUUID());
        ok(c, Component.translatable(K + "tablets", p.getGameProfile().name(), mine.size()));
        VaultData d = data(c);
        mine.forEach((id, tb) -> {
            StringBuilder names = new StringBuilder();
            for (RiftTabletData.Pair pr : tb.pairs) {
                VaultData.Channel ch = d.channel(pr.channel);
                if (names.length() > 0) names.append(", ");
                names.append(ch == null ? pr.channel.toString().substring(0, 8) : VaultNetwork.channelName(ch).getString());
            }
            ok(c, Component.literal("  [" + id.toString().substring(0, 8) + "] ").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal(RiftVaults.tierName(tb.tier).getString() + ", " + tb.pairs.size() + ": " + names).withStyle(ChatFormatting.GRAY)));
        });
        return mine.size();
    }

    /** Moves a lost tablet's pairs (by id start) onto the Vault Tablet in the player's main hand. */
    private static int restoreTablet(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        String start = StringArgumentType.getString(c, "tablet").toLowerCase(Locale.ROOT);
        RiftTabletData data = RiftTabletData.get(c.getSource().getServer());
        UUID from = null;
        for (UUID id : data.of(p.getUUID()).keySet())
            if (id.toString().startsWith(start)) {
                if (from != null) return fail(c, "tablet.not_unique", start);
                from = id;
            }
        if (from == null || start.length() < 4) return fail(c, "tablet.unknown", start);
        var stack = p.getMainHandItem();
        if (!(stack.getItem() instanceof RiftTabletItem t)) return fail(c, "tablet.hold");
        UUID to = RiftTabletItem.ensureId(stack);
        if (to.equals(from)) return fail(c, "tablet.same");
        data.move(from, to);
        RiftTabletData.Tablet tb = data.tablet(to);
        tb.owner = p.getUUID();
        tb.ownerName = p.getGameProfile().name();
        tb.tier = t.tier;
        // pairs over the new tablet's limit stay listed; it pairs no more until some are unpaired
        ok(c, Component.translatable(K + "tablet.restored", tb.pairs.size(), p.getGameProfile().name()));
        return 1;
    }

    private static void ok(CommandContext<CommandSourceStack> c, Component m) {
        c.getSource().sendSuccess(() -> m, false);
    }

    private static int fail(CommandContext<CommandSourceStack> c, String key, Object... args) {
        c.getSource().sendFailure(Component.translatable(K + key, args));
        return 0;
    }

    private static VaultData data(CommandContext<CommandSourceStack> c) {
        return VaultNetwork.index(c.getSource().getServer());
    }

    /** A channel by id, id start (8+ characters) or exact name. */
    static VaultData.Channel find(VaultData d, String s) {
        if (s == null || s.isEmpty()) return null;
        String low = s.toLowerCase(Locale.ROOT);
        try {
            VaultData.Channel ch = d.channel(UUID.fromString(s));
            if (ch != null) return ch;
        } catch (IllegalArgumentException ignored) {}
        VaultData.Channel found = null;
        for (VaultData.Channel ch : d.all()) {
            if (ch.name.equalsIgnoreCase(s)) return ch;
            if (low.length() >= 4 && ch.id.toString().startsWith(low)) {
                if (found != null) return null; // not unique
                found = ch;
            }
        }
        return found;
    }

    private static Component line(MinecraftServer s, VaultData.Channel ch) {
        String owner = ch.key.scope() == VaultKey.Scope.PUBLIC ? "-" : ch.ownerName.isEmpty() ? String.valueOf(ch.key.owner()).substring(0, 8) : ch.ownerName;
        return Component.literal("  [" + ch.shortId() + "] ").withStyle(ChatFormatting.DARK_GRAY)
                .append(VaultNetwork.channelName(ch).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" ").append(VaultNetwork.scopeName(ch.key.scope())).append(" " + owner + " ").withStyle(ChatFormatting.GRAY))
                .append(VaultNetwork.tierColours(ch.key).withStyle(ChatFormatting.AQUA))
                .append(Component.literal((ch.doubled ? " (double)" : "") + ", " + NumberFormat.full(items(s, ch)) + " items, "
                        + ch.members.size() + " vaults" + (VaultNetwork.broken(ch.id) ? ", LOCKED (file unreadable)" : "")).withStyle(ChatFormatting.GRAY));
    }

    private static long items(MinecraftServer s, VaultData.Channel ch) {
        VaultStorage st = VaultNetwork.storage(s, ch.id);
        return st != null ? st.totalItems() : ch.items;
    }

    private static int list(CommandContext<CommandSourceStack> c, String filter) {
        MinecraftServer s = c.getSource().getServer();
        VaultData d = data(c);
        VaultKey.Scope scope = VaultKey.Scope.parse(filter);
        String f = filter.toLowerCase(Locale.ROOT);
        List<VaultData.Channel> rows = new ArrayList<>();
        for (VaultData.Channel ch : d.all()) {
            if (f.isEmpty() || scope != null && ch.key.scope() == scope || scope == null && ch.ownerName.toLowerCase(Locale.ROOT).equals(f)) rows.add(ch);
        }
        ok(c, Component.translatable(K + "list", rows.size(), d.all().size()).withStyle(ChatFormatting.LIGHT_PURPLE));
        for (VaultData.Channel ch : rows.subList(0, Math.min(50, rows.size()))) ok(c, line(s, ch));
        if (rows.size() > 50) ok(c, Component.translatable(K + "more", rows.size() - 50).withStyle(ChatFormatting.GRAY));
        return rows.size();
    }

    private static int info(CommandContext<CommandSourceStack> c) {
        MinecraftServer s = c.getSource().getServer();
        VaultData.Channel ch = find(data(c), StringArgumentType.getString(c, "channel"));
        if (ch == null) return fail(c, "unknown");
        ok(c, line(s, ch));
        ok(c, Component.literal("  id " + ch.id + ", key " + ch.key.asString()).withStyle(ChatFormatting.GRAY));
        VaultStorage st = VaultNetwork.storage(s, ch.id);
        if (st != null) ok(c, Component.translatable(K + "slots", st.usedSlots(), st.size(), VaultLogic.fillText(st.usedSlots(), st.size()), st.multiplier(),
                VaultLogic.bytes(st.model().bytesUsed()), VaultLogic.bytes(st.model().channelLimit())).withStyle(ChatFormatting.GRAY));
        if (st != null) {
            List<String> cards = new ArrayList<>();
            for (int i = 0; i < VaultLogic.MAX_CARDS; i++)
                if (st.cardLocked(i)) cards.add("(unreadable)");
                else if (!st.card(i).isEmpty()) cards.add(st.card(i).getHoverName().getString());
            ok(c, Component.translatable(K + "cards_line", VaultNetwork.sockets(ch), cards.isEmpty() ? "-" : String.join(", ", cards)).withStyle(ChatFormatting.GRAY));
        }
        for (String m : ch.members) ok(c, Component.literal("  vault at " + m).withStyle(ChatFormatting.DARK_GRAY));
        return 1;
    }

    private static int orphans(CommandContext<CommandSourceStack> c) {
        MinecraftServer s = c.getSource().getServer();
        List<VaultData.Channel> rows = new ArrayList<>();
        for (VaultData.Channel ch : data(c).all()) if (ch.members.isEmpty()) rows.add(ch);
        ok(c, Component.translatable(K + "orphans", rows.size()).withStyle(ChatFormatting.LIGHT_PURPLE));
        for (VaultData.Channel ch : rows) ok(c, line(s, ch));
        return rows.size();
    }

    /** Run 2g: the key carries the tier; without one the channel keeps its own. */
    private static int move(CommandContext<CommandSourceStack> c, String tierArg) {
        MinecraftServer s = c.getSource().getServer();
        VaultData.Channel ch = find(data(c), StringArgumentType.getString(c, "channel"));
        if (ch == null) return fail(c, "unknown");
        VaultKey.Scope scope = VaultKey.Scope.parse(StringArgumentType.getString(c, "scope"));
        if (scope == null) return fail(c, "bad_scope");
        String o = StringArgumentType.getString(c, "owner");
        UUID owner = null;
        if (scope != VaultKey.Scope.PUBLIC) {
            ServerPlayer p = s.getPlayerList().getPlayerByName(o);
            if (p != null) {
                owner = p.getUUID();
                if (scope == VaultKey.Scope.TEAM) {
                    var team = dev.restjack.draconicascension.rift.RiftTeams.of(s, owner);
                    if (team == null) return fail(c, "no_team", o);
                    owner = team.id();
                    VaultNetwork.teamName(team.id(), team.name());
                }
            } else {
                owner = VaultTile.uuid(o);
                if (owner == null) return fail(c, "bad_owner", o);
            }
        }
        int[] col = new int[3];
        for (int i = 0; i < 3; i++) {
            col[i] = VaultLogic.colourId(StringArgumentType.getString(c, "c" + (i + 1)));
            if (col[i] < 0) return fail(c, "bad_colour", StringArgumentType.getString(c, "c" + (i + 1)));
        }
        int tier = ch.key.tier();
        if (tierArg != null) {
            tier = VaultKey.tierId(tierArg);
            if (tier < 0) return fail(c, "bad_tier", tierArg);
        }
        VaultKey to = new VaultKey(scope, owner, col[0], col[1], col[2], tier);
        String why = VaultNetwork.moveRefusal(s, ch, to);
        if (why != null) return fail(c, why, to.asString());
        if (!VaultNetwork.move(s, ch, to)) return fail(c, "key_used", to.asString());
        ok(c, Component.translatable(K + "moved", VaultNetwork.channelName(ch), to.asString()).withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int recover(CommandContext<CommandSourceStack> c, ServerPlayer target) throws CommandSyntaxException {
        VaultData.Channel ch = find(data(c), StringArgumentType.getString(c, "channel"));
        if (ch == null) return fail(c, "unknown");
        ServerPlayer p = target != null ? target : c.getSource().getPlayerOrException();
        ItemStack stack = new ItemStack(RiftVaults.ITEMS.get(ch.key.tier()).get()); // run 2g: a vault of the channel's own tier
        CompoundTag t = new CompoundTag();
        t.putString("key", ch.key.asString());
        t.putString("channel", ch.id.toString());
        if (!ch.name.isEmpty()) t.putString("name", ch.name);
        stack.set(RiftVaults.VAULT_DATA.get(), CustomData.of(t));
        if (!p.getInventory().add(stack)) p.drop(stack, false);
        ok(c, Component.translatable(K + "recovered", VaultNetwork.channelName(ch), p.getGameProfile().name()).withStyle(ChatFormatting.GREEN));
        return 1;
    }
}
