package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.ui.NumberFormat;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.restjack.draconicascension.ui.CommandFeedback;
import dev.restjack.draconicascension.ui.CommandHelp;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.UUID;

/**
 * /rift: stats (#25, server load per channel), list / show / set / delete / prune (#27, admins), party (rule 3: the
 * built-in team list, used only without FTB Teams or a scoreboard team). Every form is in {@link CommandHelp} (#132).
 */
public final class RiftCommands {
    private RiftCommands() {}

    private static final String K = "command.draconicascension.rift.";

    private static RequiredArgumentBuilder<CommandSourceStack, String> channel(boolean greedy) {
        return Commands.argument("channel", greedy ? StringArgumentType.greedyString() : StringArgumentType.string())
                .suggests((c, b) -> CommandFeedback.suggest(channelNames(), b, !greedy));
    }

    private static java.util.stream.Stream<String> channelNames() {
        RiftData d = RiftEngine.INSTANCE.data();
        return d == null ? java.util.stream.Stream.empty() : d.channels.values().stream().map(ch -> ch.name.isBlank() ? ch.id.toString().substring(0, 8) : ch.name);
    }

    /**
     * #132: the same tree as before plus help, usage for missing parts and suggestions. Canonical forms follow the
     * command naming rule ({@link CommandHelp}); the old forms ({@code inspect}, {@code set <channel> delete},
     * {@code party add}, {@code party list}) still run the same code, for admins' habits and command blocks.
     */
    static void register(CommandDispatcher<CommandSourceStack> d) {
        var op = Commands.<CommandSourceStack>hasPermission(Commands.LEVEL_GAMEMASTERS);
        d.register(Commands.literal("rift").executes(new CommandFeedback.Help("/rift"))
                .then(Commands.literal("help").executes(new CommandFeedback.Help("/rift")))
                .then(Commands.literal("stats").requires(op).executes(RiftCommands::stats))
                .then(Commands.literal("list").requires(op).executes(RiftCommands::list))
                .then(Commands.literal("show").requires(op).executes(new CommandFeedback.Usage("/rift show")).then(channel(true).executes(RiftCommands::show)))
                .then(Commands.literal("inspect").requires(op).executes(new CommandFeedback.Usage("/rift show")).then(channel(true).executes(RiftCommands::show)))
                .then(Commands.literal("set").requires(op).executes(new CommandFeedback.Usage("/rift set")).then(channel(false).executes(new CommandFeedback.Usage("/rift set <channel>"))
                        .then(Commands.literal("owner").executes(new CommandFeedback.Usage("/rift set <channel> owner"))
                                .then(Commands.argument("player", EntityArgument.player()).executes(RiftCommands::setOwner)))
                        .then(Commands.literal("visibility").executes(new CommandFeedback.Usage("/rift set <channel> visibility"))
                                .then(Commands.argument("visibility", StringArgumentType.word())
                                        .suggests((c, b) -> CommandFeedback.suggest(java.util.stream.Stream.of("personal", "team", "public"), b, false))
                                        .executes(RiftCommands::setVis)))
                        .then(Commands.literal("name").executes(new CommandFeedback.Usage("/rift set <channel> name"))
                                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(RiftCommands::setName)))
                        .then(Commands.literal("delete").executes(RiftCommands::delete))))
                .then(Commands.literal("delete").requires(op).executes(new CommandFeedback.Usage("/rift delete")).then(channel(true).executes(RiftCommands::delete)))
                .then(Commands.literal("prune").requires(op).executes(new CommandFeedback.Usage("/rift prune")).then(channel(true).executes(RiftCommands::prune)))
                .then(Commands.literal("alerts").executes(RiftCommands::alerts)
                        .then(Commands.literal("on").executes(RiftCommands::alerts))
                        .then(Commands.literal("off").executes(RiftCommands::alerts)))
                .then(Commands.literal("party").executes(new CommandFeedback.Help("/rift party"))
                        .then(Commands.literal("create").executes(new CommandFeedback.Usage("/rift party create"))
                                .then(Commands.argument("name", StringArgumentType.greedyString()).executes(RiftCommands::partyCreate)))
                        .then(Commands.literal("invite").executes(new CommandFeedback.Usage("/rift party invite"))
                                .then(Commands.argument("player", EntityArgument.player()).executes(RiftCommands::partyInvite)))
                        .then(Commands.literal("add").executes(new CommandFeedback.Usage("/rift party invite"))
                                .then(Commands.argument("player", EntityArgument.player()).executes(RiftCommands::partyInvite)))
                        .then(Commands.literal("accept").executes(new CommandFeedback.Usage("/rift party accept"))
                                .then(Commands.argument("leader", StringArgumentType.word()).suggests(RiftCommands::inviteNames).executes(RiftCommands::partyAccept)))
                        .then(Commands.literal("leave").executes(RiftCommands::partyLeave))
                        .then(Commands.literal("show").executes(RiftCommands::partyShow))
                        .then(Commands.literal("list").executes(RiftCommands::partyShow))));
    }

    private static int fail(CommandContext<CommandSourceStack> c, String key, Object... args) {
        return CommandFeedback.fail(c.getSource(), key, args);
    }

    /** A missing channel: say what was typed and where the names are. */
    private static int unknown(CommandContext<CommandSourceStack> c) {
        return fail(c, "command.draconicascension.rift.unknown", StringArgumentType.getString(c, "channel"));
    }

    /**
     * #95: the Rift Crystal's chat alerts are gone. /rift alerts [on|off] stays so old habits and scripts get one line
     * pointing to the Monitor (#107: the Rift Meter merged in; its alerts came with #96) instead of an unknown command.
     */
    private static int alerts(CommandContext<CommandSourceStack> c) {
        CommandFeedback.notice(c.getSource(), "command.draconicascension.rift.alerts.removed");
        return 1;
    }

    private static RiftChannel find(String s) {
        RiftData d = RiftEngine.INSTANCE.data();
        if (d == null) return null;
        UUID id = RiftChannel.uuid(s);
        if (id != null) return d.channels.get(id);
        for (RiftChannel ch : d.channels.values()) if (ch.name.equalsIgnoreCase(s) || ch.id.toString().startsWith(s.toLowerCase(Locale.ROOT))) return ch;
        return null;
    }

    private static String word(String prefix, String[] names, int i) {
        return prefix + (i >= 0 && i < names.length ? names[i] : names[0]);
    }

    private static int stats(CommandContext<CommandSourceStack> c) {
        var rows = RiftEngine.INSTANCE.stats();
        RiftData d = RiftEngine.INSTANCE.data();
        CommandFeedback.title(c.getSource(), "command.draconicascension.rift.stats", d == null ? 0 : d.channels.size(), rows.size(),
                RiftEngine.INSTANCE.loadedCount());
        for (Object[] r : rows.subList(0, Math.min(20, rows.size())))
            CommandFeedback.row(c.getSource(), (Integer) r[3] >= RiftConfig.get().idleTicks() ? "command.draconicascension.rift.stats_row_sleeping"
                    : "command.draconicascension.rift.stats_row", r[0], r[1], String.format(Locale.ROOT, "%.1f", (Double) r[2]));
        if (rows.size() > 20) CommandFeedback.row(c.getSource(), "command.draconicascension.more", rows.size() - 20);
        return rows.size();
    }

    private static Component who(RiftChannel ch) {
        return ch.team != null ? Component.translatable("command.draconicascension.rift.team", ch.teamName) : Component.literal(ch.ownerName);
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        RiftData d = RiftEngine.INSTANCE.data();
        if (d == null) return fail(c, "command.draconicascension.rift.no_data");
        CommandFeedback.title(c.getSource(), "command.draconicascension.rift.list", d.channels.size());
        for (RiftChannel ch : d.channels.values())
            CommandFeedback.row(c.getSource(), "command.draconicascension.rift.list_row", ch.name, ch.id.toString().substring(0, 8), who(ch),
                    ch.members.size(), NumberFormat.shortNum(ch.flowOut)); // #301: the unit is in the lang line, filled in on the player's game
        return d.channels.size();
    }

    /** One channel: owner, visibility, balancing, flow, store and every member (was /rift inspect, still works). */
    private static int show(CommandContext<CommandSourceStack> c) {
        RiftChannel ch = find(StringArgumentType.getString(c, "channel"));
        if (ch == null) return unknown(c);
        long[] st = RiftEngine.INSTANCE.store(ch.id);
        CommandFeedback.title(c.getSource(), "command.draconicascension.rift.show", ch.name, ch.id.toString());
        Component vis = Component.translatable(word("screen.draconicascension.rift.vis.", new String[]{"0", "1", "2"}, ch.visibility));
        Component bal = Component.translatable(word("screen.draconicascension.rift.bal.", new String[]{"0", "1", "2", "3"}, ch.balance));
        if (ch.team != null) CommandFeedback.row(c.getSource(), "command.draconicascension.rift.show_owner_team", ch.ownerName, ch.teamName, vis, bal);
        else CommandFeedback.row(c.getSource(), "command.draconicascension.rift.show_owner", ch.ownerName, vis, bal);
        CommandFeedback.row(c.getSource(), "command.draconicascension.rift.show_flow", NumberFormat.shortNum(ch.flowIn), NumberFormat.shortNum(ch.flowOut),
                NumberFormat.shortNum(ch.feesPaid), NumberFormat.shortNum(st[0]), NumberFormat.shortNum(st[1])); // #301: units in the lang line
        for (RiftChannel.Member m : ch.members.values()) {
            RiftNode n = RiftEngine.INSTANCE.node(ch.id, m.dim, m.pos);
            String state = n == null ? "unloaded" : n.riftOnline() ? "online" : "offline";
            Component kind = Component.translatable(word("screen.draconicascension.rift.kind.", RiftLogic.KIND_NAMES, m.kind));
            CommandFeedback.row(c.getSource(), m.enabled ? "command.draconicascension.rift.show_member" : "command.draconicascension.rift.show_member_off",
                    kind, m.dim, net.minecraft.core.BlockPos.of(m.pos).toShortString(), m.ownerName,
                    Component.translatable("command.draconicascension.rift.state." + state));
        }
        return 1;
    }

    private static int setOwner(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        RiftChannel ch = find(StringArgumentType.getString(c, "channel"));
        if (ch == null) return unknown(c);
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        ch.owner = p.getUUID();
        ch.ownerName = p.getGameProfile().name();
        RiftEngine.INSTANCE.audit(ch, c.getSource().getTextName(), "handed ownership to " + ch.ownerName + " (command)");
        return CommandFeedback.done(c.getSource(), true, "command.draconicascension.rift.owner_set", ch.name, ch.ownerName);
    }

    /** The visibility a typed word means, or -1. #135: "personal" is the shown word; "private" still works. */
    public static int visibility(String typed) {
        return switch (typed.toLowerCase(Locale.ROOT)) {
            case "personal", "private" -> RiftLogic.VIS_PRIVATE;
            case "team" -> RiftLogic.VIS_TEAM;
            case "public" -> RiftLogic.VIS_PUBLIC;
            default -> -1;
        };
    }

    private static int setVis(CommandContext<CommandSourceStack> c) {
        RiftChannel ch = find(StringArgumentType.getString(c, "channel"));
        if (ch == null) return unknown(c);
        String v = StringArgumentType.getString(c, "visibility");
        int vis = visibility(v);
        if (vis < 0) return fail(c, "command.draconicascension.rift.visibility", v);
        ch.visibility = vis;
        RiftEngine.INSTANCE.audit(ch, c.getSource().getTextName(), "set visibility " + RiftLogic.VIS_NAMES[vis] + " (command)");
        return CommandFeedback.done(c.getSource(), true, "command.draconicascension.rift.visibility_set", ch.name,
                Component.translatable("screen.draconicascension.rift.vis." + vis));
    }

    private static int setName(CommandContext<CommandSourceStack> c) {
        RiftChannel ch = find(StringArgumentType.getString(c, "channel"));
        if (ch == null) return unknown(c);
        String old = ch.name;
        ch.name = RiftLogic.cleanName(StringArgumentType.getString(c, "name"));
        RiftEngine.INSTANCE.audit(ch, c.getSource().getTextName(), "renamed it to " + ch.name + " (command)");
        return CommandFeedback.done(c.getSource(), true, "command.draconicascension.rift.renamed", old, ch.name);
    }

    private static int delete(CommandContext<CommandSourceStack> c) {
        RiftChannel ch = find(StringArgumentType.getString(c, "channel"));
        if (ch == null) return unknown(c);
        RiftEngine.INSTANCE.delete(ch, c.getSource().getTextName());
        return CommandFeedback.done(c.getSource(), true, "command.draconicascension.rift.deleted", ch.name);
    }

    /**
     * Drops every member whose block is not loaded right now (audit #8: ghosts left by blocks removed before the fix,
     * or old Rift Cells). A real block that is only unloaded joins again by itself the next time its chunk loads.
     */
    private static int prune(CommandContext<CommandSourceStack> c) {
        RiftChannel ch = find(StringArgumentType.getString(c, "channel"));
        if (ch == null) return unknown(c);
        int before = ch.members.size();
        ch.members.values().removeIf(m -> RiftEngine.INSTANCE.node(ch.id, m.dim, m.pos) == null);
        int gone = before - ch.members.size();
        if (gone == 0) {
            CommandFeedback.notice(c.getSource(), "command.draconicascension.rift.pruned_none", ch.name);
            return 0;
        }
        RiftEngine.INSTANCE.audit(ch, c.getSource().getTextName(), "removed " + gone + " unloaded members (command)");
        RiftEngine.INSTANCE.data().changed();
        CommandFeedback.done(c.getSource(), true, "command.draconicascension.rift.pruned", gone, ch.name);
        return gone;
    }

    // ------------------------------------------------------------------ party (rule 3)

    /** Invite time-out (audit #2: "invite" only invites; the player joins with /rift party accept). */
    static final long INVITE_MS = 5 * 60_000L;

    /** Pending invites, not saved: invited player -> (leader -> {leader name, expiry ms}). */
    private static final java.util.Map<UUID, java.util.Map<UUID, Object[]>> INVITES = new java.util.HashMap<>();

    /** Parties are only the fallback without FTB Teams (with it, FTB teams decide, rule 3). */
    private static boolean ftb() {
        return net.neoforged.fml.ModList.get() != null && net.neoforged.fml.ModList.get().isLoaded("ftbteams");
    }

    /** Suggests the leaders whose invite to this player is still open. */
    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> inviteNames(CommandContext<CommandSourceStack> c,
                                                                                                                 com.mojang.brigadier.suggestion.SuggestionsBuilder b) {
        ServerPlayer p = c.getSource().getPlayer();
        long now = System.currentTimeMillis();
        var mine = p == null ? java.util.Map.<UUID, Object[]>of() : INVITES.getOrDefault(p.getUUID(), java.util.Map.of());
        return CommandFeedback.suggest(mine.values().stream().filter(v -> (Long) v[1] > now).map(v -> (String) v[0]), b, false);
    }

    private static int partyCreate(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (ftb()) return fail(c, "command.draconicascension.rift.party_ftb");
        RiftData d = RiftEngine.INSTANCE.data();
        if (d.partyOf(p.getUUID()) != null) return fail(c, "command.draconicascension.rift.party_in");
        var s = new LinkedHashSet<UUID>();
        s.add(p.getUUID());
        d.parties.put(p.getUUID(), s);
        d.partyNames.put(p.getUUID(), RiftLogic.cleanName(StringArgumentType.getString(c, "name")));
        d.changed();
        return CommandFeedback.done(c.getSource(), false, "command.draconicascension.rift.party_made", d.partyNames.get(p.getUUID()));
    }

    private static int partyInvite(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerPlayer t = EntityArgument.getPlayer(c, "player");
        RiftData d = RiftEngine.INSTANCE.data();
        var party = d.parties.get(p.getUUID());
        if (party == null) return fail(c, "command.draconicascension.rift.party_not_leader");
        if (d.partyOf(t.getUUID()) != null) return fail(c, "command.draconicascension.rift.party_other", t.getGameProfile().name());
        String leader = p.getGameProfile().name();
        INVITES.computeIfAbsent(t.getUUID(), k -> new java.util.HashMap<>()).put(p.getUUID(), new Object[]{leader, System.currentTimeMillis() + INVITE_MS});
        CommandFeedback.tell(t, "command.draconicascension.rift.party_invite", leader, d.partyNames.get(p.getUUID()), leader);
        return CommandFeedback.done(c.getSource(), false, "command.draconicascension.rift.party_invited", t.getGameProfile().name());
    }

    private static int partyAccept(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String name = StringArgumentType.getString(c, "leader");
        RiftData d = RiftEngine.INSTANCE.data();
        var mine = INVITES.getOrDefault(p.getUUID(), java.util.Map.of());
        long now = System.currentTimeMillis();
        UUID leader = null;
        for (var e : mine.entrySet())
            if (((String) e.getValue()[0]).equalsIgnoreCase(name) && (Long) e.getValue()[1] > now) leader = e.getKey();
        if (leader == null || !d.parties.containsKey(leader)) return fail(c, "command.draconicascension.rift.party_no_invite", name);
        if (d.partyOf(p.getUUID()) != null) return fail(c, "command.draconicascension.rift.party_in");
        INVITES.remove(p.getUUID());
        d.parties.get(leader).add(p.getUUID());
        d.changed();
        var l = c.getSource().getServer().getPlayerList().getPlayer(leader);
        if (l != null) CommandFeedback.tell(l, "command.draconicascension.rift.party_added", p.getGameProfile().name());
        return CommandFeedback.done(c.getSource(), false, "command.draconicascension.rift.party_joined", d.partyNames.get(leader), name);
    }

    private static int partyLeave(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        RiftData d = RiftEngine.INSTANCE.data();
        UUID leader = d.partyOf(p.getUUID());
        if (leader == null) return fail(c, "command.draconicascension.rift.party_none");
        boolean ended = leader.equals(p.getUUID());
        if (ended) {
            d.parties.remove(leader);
            d.partyNames.remove(leader);
        } else d.parties.get(leader).remove(p.getUUID());
        d.changed();
        return CommandFeedback.done(c.getSource(), false, ended ? "command.draconicascension.rift.party_ended" : "command.draconicascension.rift.party_left");
    }

    /** Your party's name and members (was /rift party list, still works). */
    private static int partyShow(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        RiftData d = RiftEngine.INSTANCE.data();
        UUID leader = d.partyOf(p.getUUID());
        if (leader == null) return fail(c, "command.draconicascension.rift.party_none");
        StringBuilder b = new StringBuilder();
        for (UUID u : d.parties.get(leader)) {
            var sp = c.getSource().getServer().getPlayerList().getPlayer(u);
            if (b.length() > 0) b.append(", ");
            b.append(sp != null ? sp.getGameProfile().name() : u.toString().substring(0, 8));
        }
        CommandFeedback.title(c.getSource(), "command.draconicascension.rift.party", d.partyNames.getOrDefault(leader, "Party"));
        CommandFeedback.row(c.getSource(), Component.literal("  " + b));
        return 1;
    }
}
