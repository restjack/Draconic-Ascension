package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.CommandFeedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * {@code /rift vault ...} (job 19), game masters only: list channels, show one, list orphans (items but no vault), move
 * a channel to another key, recover one (gives a vault of the channel's tier keyed to it), a player's Vault Tablets.
 * Every form is in {@code ui.CommandHelp} (#132). Registered as a second {@code rift} root,
 * which Brigadier merges with the Rift commands.
 */
final class VaultCommands {
    private VaultCommands() {}

    private static final String K = "command.draconicascension.rift_vault.";

    private static RequiredArgumentBuilder<CommandSourceStack, String> channel() {
        return Commands.argument("channel", StringArgumentType.string()).suggests((c, b) -> {
            VaultData d = VaultNetwork.index(c.getSource().getServer());
            return CommandFeedback.suggest(d.all().stream().map(ch -> ch.name.isBlank() ? ch.shortId() : ch.name), b, true);
        });
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> colour(String name) {
        return Commands.argument(name, StringArgumentType.word()).suggests((c, b) -> CommandFeedback.suggest(Stream.of(VaultLogic.COLOUR_NAMES), b, false));
    }

    private static Stream<String> scopes() {
        return Stream.of(VaultKey.Scope.values()).map(VaultKey.Scope::id);
    }

    /**
     * #132: help, usage for missing parts and suggestions. {@code show} is the canonical word for one channel
     * ({@code info} still works) and {@code tablet list} for a player's tablets ({@code tablets} still works).
     */
    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("rift").then(Commands.literal("vault").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(new CommandFeedback.Help("/rift vault"))
                .then(Commands.literal("list").executes(c -> list(c, ""))
                        .then(Commands.argument("filter", StringArgumentType.word())
                                .suggests((c, b) -> CommandFeedback.suggest(Stream.concat(scopes(), c.getSource().getOnlinePlayerNames().stream()), b, false))
                                .executes(c -> list(c, StringArgumentType.getString(c, "filter")))))
                .then(Commands.literal("show").executes(new CommandFeedback.Usage("/rift vault show")).then(channel().executes(VaultCommands::info)))
                .then(Commands.literal("info").executes(new CommandFeedback.Usage("/rift vault show")).then(channel().executes(VaultCommands::info)))
                .then(Commands.literal("orphans").executes(VaultCommands::orphans))
                .then(Commands.literal("move").executes(new CommandFeedback.Usage("/rift vault move")).then(channel()
                        .then(Commands.argument("scope", StringArgumentType.word()).suggests((c, b) -> CommandFeedback.suggest(scopes(), b, false))
                                .then(Commands.argument("owner", StringArgumentType.string())
                                        .suggests((c, b) -> CommandFeedback.suggest(c.getSource().getOnlinePlayerNames().stream(), b, true))
                                        .then(colour("colour1").then(colour("colour2")
                                                .then(colour("colour3").executes(c -> move(c, null))
                                                        .then(Commands.argument("tier", StringArgumentType.word())
                                                                .suggests((c, b) -> CommandFeedback.suggest(Stream.of(VaultLogic.TIER_NAMES), b, false))
                                                                .executes(c -> move(c, StringArgumentType.getString(c, "tier")))))))))))
                .then(Commands.literal("recover").executes(new CommandFeedback.Usage("/rift vault recover")).then(channel().executes(c -> recover(c, null))
                        .then(Commands.argument("player", EntityArgument.player()).executes(c -> recover(c, EntityArgument.getPlayer(c, "player"))))))
                // part 2: a lost Vault Tablet's pairs onto a new one
                .then(Commands.literal("tablets").executes(new CommandFeedback.Usage("/rift vault tablet list"))
                        .then(Commands.argument("player", EntityArgument.player()).executes(VaultCommands::tablets)))
                .then(Commands.literal("tablet").executes(new CommandFeedback.Usage("/rift vault tablet"))
                        .then(Commands.literal("list").executes(new CommandFeedback.Usage("/rift vault tablet list"))
                                .then(Commands.argument("player", EntityArgument.player()).executes(VaultCommands::tablets)))
                        .then(Commands.literal("restore").executes(new CommandFeedback.Usage("/rift vault tablet restore"))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("tablet", StringArgumentType.word()).suggests(VaultCommands::tabletIds).executes(VaultCommands::restoreTablet)))))));
    }

    /** Suggests the id starts (8 characters) of the named player's tablets. */
    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> tabletIds(CommandContext<CommandSourceStack> c,
                                                                                                               com.mojang.brigadier.suggestion.SuggestionsBuilder b) {
        try {
            ServerPlayer p = EntityArgument.getPlayer(c, "player");
            return CommandFeedback.suggest(RiftTabletData.get(c.getSource().getServer()).of(p.getUUID()).keySet().stream()
                    .map(id -> id.toString().substring(0, 8)), b, false);
        } catch (CommandSyntaxException | RuntimeException e) {
            return b.buildFuture();
        }
    }

    /** A player's Vault Tablets (their ids and pairs), held or lost. */
    private static int tablets(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        var mine = RiftTabletData.get(c.getSource().getServer()).of(p.getUUID());
        CommandFeedback.title(c.getSource(), "command.draconicascension.rift_vault.tablets", p.getGameProfile().name(), mine.size());
        VaultData d = data(c);
        mine.forEach((id, tb) -> {
            StringBuilder names = new StringBuilder();
            for (RiftTabletData.Pair pr : tb.pairs) {
                VaultData.Channel ch = d.channel(pr.channel);
                if (names.length() > 0) names.append(", ");
                names.append(ch == null ? pr.channel.toString().substring(0, 8) : VaultNetwork.channelName(ch).getString());
            }
            CommandFeedback.row(c.getSource(), "command.draconicascension.rift_vault.tablet_row", id.toString().substring(0, 8),
                    RiftVaults.tierName(tb.tier), tb.pairs.size(), names.length() == 0 ? "-" : names.toString());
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
                if (from != null) return fail(c, "command.draconicascension.rift_vault.tablet.not_unique", start);
                from = id;
            }
        if (from == null || start.length() < 4) return fail(c, "command.draconicascension.rift_vault.tablet.unknown", start, p.getGameProfile().name());
        var stack = p.getMainHandItem();
        if (!(stack.getItem() instanceof RiftTabletItem t)) return fail(c, "command.draconicascension.rift_vault.tablet.hold", p.getGameProfile().name());
        UUID to = RiftTabletItem.ensureId(stack);
        if (to.equals(from)) return fail(c, "command.draconicascension.rift_vault.tablet.same");
        data.move(from, to);
        RiftTabletData.Tablet tb = data.tablet(to);
        tb.owner = p.getUUID();
        tb.ownerName = p.getGameProfile().name();
        tb.tier = t.tier;
        // pairs over the new tablet's limit stay listed; it pairs no more until some are unpaired
        return CommandFeedback.done(c.getSource(), true, "command.draconicascension.rift_vault.tablet.restored", tb.pairs.size(), p.getGameProfile().name());
    }

    private static int fail(CommandContext<CommandSourceStack> c, String key, Object... args) {
        return CommandFeedback.fail(c.getSource(), key, args);
    }

    private static int unknown(CommandContext<CommandSourceStack> c) {
        return fail(c, "command.draconicascension.rift_vault.unknown", StringArgumentType.getString(c, "channel"));
    }

    private static void send(CommandContext<CommandSourceStack> c, Component line) {
        c.getSource().sendSuccess(() -> line, false);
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
        MutableComponent row = Component.literal("  [" + ch.shortId() + "] ").withStyle(ChatFormatting.DARK_GRAY)
                .append(VaultNetwork.channelName(ch).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" ").append(VaultNetwork.scopeName(ch.key.scope())).append(" " + owner + " ").withStyle(ChatFormatting.GRAY))
                .append(VaultNetwork.tierColours(ch.key, VaultNetwork.creativeOn(ch.id)).withStyle(ChatFormatting.AQUA)) // #193
                .append(Component.translatable(ch.doubled ? "command.draconicascension.rift_vault.row_double" : "command.draconicascension.rift_vault.row",
                        NumberFormat.full(items(s, ch)), ch.members.size()).withStyle(ChatFormatting.GRAY));
        if (VaultNetwork.broken(ch.id)) row.append(Component.translatable("command.draconicascension.rift_vault.row_locked").withStyle(ChatFormatting.RED));
        return row;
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
        CommandFeedback.title(c.getSource(), "command.draconicascension.rift_vault.list", rows.size(), d.all().size());
        for (VaultData.Channel ch : rows.subList(0, Math.min(50, rows.size()))) send(c, line(s, ch));
        if (rows.size() > 50) CommandFeedback.row(c.getSource(), "command.draconicascension.more", rows.size() - 50);
        return rows.size();
    }

    private static int info(CommandContext<CommandSourceStack> c) {
        MinecraftServer s = c.getSource().getServer();
        VaultData.Channel ch = find(data(c), StringArgumentType.getString(c, "channel"));
        if (ch == null) return unknown(c);
        CommandFeedback.title(c.getSource(), VaultNetwork.channelName(ch));
        send(c, line(s, ch));
        CommandFeedback.row(c.getSource(), "command.draconicascension.rift_vault.id_line", ch.id.toString(), ch.key.asString());
        VaultStorage st = VaultNetwork.storage(s, ch.id);
        if (st != null) CommandFeedback.row(c.getSource(), "command.draconicascension.rift_vault.slots", st.usedSlots(), st.size(),
                VaultLogic.fillText(st.usedSlots(), st.size()), st.multiplier(), VaultLogic.bytes(st.model().bytesUsed()), VaultLogic.bytes(st.model().channelLimit()));
        if (st != null) {
            List<String> cards = new ArrayList<>();
            for (int i = 0; i < VaultLogic.MAX_CARDS; i++)
                if (st.cardLocked(i)) cards.add(Component.translatable("command.draconicascension.rift_vault.card_unreadable").getString());
                else if (!st.card(i).isEmpty()) cards.add(st.card(i).getHoverName().getString());
            CommandFeedback.row(c.getSource(), "command.draconicascension.rift_vault.cards_line", VaultNetwork.sockets(ch), cards.isEmpty() ? "-" : String.join(", ", cards));
        }
        for (String m : ch.members) CommandFeedback.row(c.getSource(), "command.draconicascension.rift_vault.vault_at", m);
        return 1;
    }

    private static int orphans(CommandContext<CommandSourceStack> c) {
        MinecraftServer s = c.getSource().getServer();
        List<VaultData.Channel> rows = new ArrayList<>();
        for (VaultData.Channel ch : data(c).all()) if (ch.members.isEmpty()) rows.add(ch);
        CommandFeedback.title(c.getSource(), "command.draconicascension.rift_vault.orphans", rows.size());
        for (VaultData.Channel ch : rows) send(c, line(s, ch));
        return rows.size();
    }

    /** Run 2g: the key carries the tier; without one the channel keeps its own. */
    private static int move(CommandContext<CommandSourceStack> c, String tierArg) {
        MinecraftServer s = c.getSource().getServer();
        VaultData.Channel ch = find(data(c), StringArgumentType.getString(c, "channel"));
        if (ch == null) return unknown(c);
        VaultKey.Scope scope = VaultKey.Scope.parse(StringArgumentType.getString(c, "scope"));
        if (scope == null) return fail(c, "command.draconicascension.rift_vault.bad_scope", StringArgumentType.getString(c, "scope"));
        String o = StringArgumentType.getString(c, "owner");
        UUID owner = null;
        if (scope != VaultKey.Scope.PUBLIC) {
            ServerPlayer p = s.getPlayerList().getPlayerByName(o);
            if (p != null) {
                owner = p.getUUID();
                if (scope == VaultKey.Scope.TEAM) {
                    var team = dev.restjack.draconicascension.rift.RiftTeams.of(s, owner);
                    if (team == null) return fail(c, "command.draconicascension.rift_vault.no_team", o);
                    owner = team.id();
                    VaultNetwork.teamName(team.id(), team.name());
                }
            } else {
                owner = VaultTile.uuid(o);
                if (owner == null) return fail(c, "command.draconicascension.rift_vault.bad_owner", o);
            }
        }
        int[] col = new int[3];
        for (int i = 0; i < 3; i++) {
            col[i] = VaultLogic.colourId(StringArgumentType.getString(c, "colour" + (i + 1)));
            if (col[i] < 0) return fail(c, "command.draconicascension.rift_vault.bad_colour", StringArgumentType.getString(c, "colour" + (i + 1)));
        }
        int tier = ch.key.tier();
        if (tierArg != null) {
            tier = VaultKey.tierId(tierArg);
            if (tier < 0) return fail(c, "command.draconicascension.rift_vault.bad_tier", tierArg);
        }
        VaultKey to = new VaultKey(scope, owner, col[0], col[1], col[2], tier);
        String why = VaultNetwork.moveRefusal(s, ch, to);
        // moveRefusal names one of the keys below (key_used, cards)
        if (why != null) return fail(c, K + why, to.asString());
        if (!VaultNetwork.move(s, ch, to)) return fail(c, "command.draconicascension.rift_vault.key_used", to.asString());
        return CommandFeedback.done(c.getSource(), true, "command.draconicascension.rift_vault.moved", VaultNetwork.channelName(ch), to.asString());
    }

    private static int recover(CommandContext<CommandSourceStack> c, ServerPlayer target) throws CommandSyntaxException {
        VaultData.Channel ch = find(data(c), StringArgumentType.getString(c, "channel"));
        if (ch == null) return unknown(c);
        ServerPlayer p = target != null ? target : c.getSource().getPlayerOrException();
        ItemStack stack = new ItemStack(RiftVaults.ITEMS.get(ch.key.tier()).get()); // run 2g: a vault of the channel's own tier
        CompoundTag t = new CompoundTag();
        t.putString("key", ch.key.asString());
        t.putString("channel", ch.id.toString());
        if (!ch.name.isEmpty()) t.putString("name", ch.name);
        stack.set(RiftVaults.VAULT_DATA.get(), CustomData.of(t));
        if (!p.getInventory().add(stack)) p.drop(stack, false);
        return CommandFeedback.done(c.getSource(), true, "command.draconicascension.rift_vault.recovered", stack.getHoverName(), VaultNetwork.channelName(ch),
                p.getGameProfile().name());
    }
}
