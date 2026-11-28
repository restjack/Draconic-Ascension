package dev.restjack.draconicascension.rift;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.UUID;

/**
 * /rift: stats (#25, server load per channel), list / inspect / set / delete (#27, admins), party (rule 3: the
 * built-in team list, used only without FTB Teams or a scoreboard team).
 */
public final class RiftCommands {
    private RiftCommands() {}

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("rift")
                .then(Commands.literal("stats").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(RiftCommands::stats))
                .then(Commands.literal("list").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(RiftCommands::list))
                .then(Commands.literal("inspect").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("channel", StringArgumentType.greedyString()).executes(RiftCommands::inspect)))
                .then(Commands.literal("set").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("channel", StringArgumentType.string())
                        .then(Commands.literal("owner").then(Commands.argument("player", EntityArgument.player()).executes(RiftCommands::setOwner)))
                        .then(Commands.literal("visibility").then(Commands.argument("v", StringArgumentType.word()).executes(RiftCommands::setVis)))
                        .then(Commands.literal("name").then(Commands.argument("name", StringArgumentType.greedyString()).executes(RiftCommands::setName)))
                        .then(Commands.literal("delete").executes(RiftCommands::delete))))
                .then(Commands.literal("party")
                        .then(Commands.literal("create").then(Commands.argument("name", StringArgumentType.greedyString()).executes(RiftCommands::partyCreate)))
                        .then(Commands.literal("add").then(Commands.argument("player", EntityArgument.player()).executes(RiftCommands::partyAdd)))
                        .then(Commands.literal("leave").executes(RiftCommands::partyLeave))
                        .then(Commands.literal("list").executes(RiftCommands::partyList))));
    }

    private static void ok(CommandContext<CommandSourceStack> c, Component m) {
        c.getSource().sendSuccess(() -> m, false);
    }

    private static int fail(CommandContext<CommandSourceStack> c, String key, Object... args) {
        c.getSource().sendFailure(Component.translatable("command.draconicascension.rift." + key, args));
        return 0;
    }

    private static RiftChannel find(String s) {
        RiftData d = RiftEngine.INSTANCE.data();
        if (d == null) return null;
        UUID id = RiftChannel.uuid(s);
        if (id != null) return d.channels.get(id);
        for (RiftChannel ch : d.channels.values()) if (ch.name.equalsIgnoreCase(s) || ch.id.toString().startsWith(s.toLowerCase(Locale.ROOT))) return ch;
        return null;
    }

    private static int stats(CommandContext<CommandSourceStack> c) {
        var rows = RiftEngine.INSTANCE.stats();
        ok(c, Component.translatable("command.draconicascension.rift.stats", RiftEngine.INSTANCE.data().channels.size(), rows.size(),
                RiftEngine.INSTANCE.loadedCount()).withStyle(ChatFormatting.LIGHT_PURPLE));
        for (Object[] r : rows.subList(0, Math.min(20, rows.size())))
            ok(c, Component.literal(String.format(Locale.ROOT, "  %s: %d loaded, %.1f µs/t%s", r[0], (Integer) r[1], (Double) r[2],
                    (Integer) r[3] >= RiftConfig.get().idleTicks() ? ", sleeping" : "")).withStyle(ChatFormatting.GRAY));
        return rows.size();
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        RiftData d = RiftEngine.INSTANCE.data();
        ok(c, Component.translatable("command.draconicascension.rift.list", d.channels.size()).withStyle(ChatFormatting.LIGHT_PURPLE));
        for (RiftChannel ch : d.channels.values())
            ok(c, Component.literal("  " + ch.name + " [" + ch.id.toString().substring(0, 8) + "] " + (ch.team != null ? "team " + ch.teamName : ch.ownerName)
                    + ", " + ch.members.size() + " members, " + RiftLogic.shortNumber(ch.flowOut) + " OP/t").withStyle(ChatFormatting.GRAY));
        return d.channels.size();
    }

    private static int inspect(CommandContext<CommandSourceStack> c) {
        RiftChannel ch = find(StringArgumentType.getString(c, "channel"));
        if (ch == null) return fail(c, "unknown");
        long[] st = RiftEngine.INSTANCE.store(ch.id);
        ok(c, Component.literal(ch.name + " (" + ch.id + ")").withStyle(ChatFormatting.LIGHT_PURPLE));
        ok(c, Component.literal("  owner " + ch.ownerName + (ch.team != null ? ", team " + ch.teamName : "") + ", visibility " + ch.visibility
                + ", balance " + RiftLogic.BAL_NAMES[ch.balance]).withStyle(ChatFormatting.GRAY));
        ok(c, Component.literal("  flow in " + RiftLogic.shortNumber(ch.flowIn) + " out " + RiftLogic.shortNumber(ch.flowOut) + " fees "
                + RiftLogic.shortNumber(ch.feesPaid) + " OP/t, store " + RiftLogic.shortNumber(st[0]) + " / " + RiftLogic.shortNumber(st[1])).withStyle(ChatFormatting.GRAY));
        for (RiftChannel.Member m : ch.members.values()) {
            RiftNode n = RiftEngine.INSTANCE.node(ch.id, m.dim, m.pos);
            ok(c, Component.literal("  " + RiftLogic.KIND_NAMES[m.kind] + " " + m.dim + " " + net.minecraft.core.BlockPos.of(m.pos).toShortString() + " by "
                    + m.ownerName + ": " + (n == null ? "unloaded" : n.riftOnline() ? "online" : "offline") + (m.enabled ? "" : " (switched off)")).withStyle(ChatFormatting.DARK_GRAY));
        }
        return 1;
    }

    private static int setOwner(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        RiftChannel ch = find(StringArgumentType.getString(c, "channel"));
        if (ch == null) return fail(c, "unknown");
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        ch.owner = p.getUUID();
        ch.ownerName = p.getGameProfile().name();
        RiftEngine.INSTANCE.log(ch, c.getSource().getTextName(), "owner|" + ch.ownerName);
        ok(c, Component.translatable("command.draconicascension.rift.done", ch.name));
        return 1;
    }

    private static int setVis(CommandContext<CommandSourceStack> c) {
        RiftChannel ch = find(StringArgumentType.getString(c, "channel"));
        if (ch == null) return fail(c, "unknown");
        String v = StringArgumentType.getString(c, "v").toLowerCase(Locale.ROOT);
        int vis = switch (v) {
            case "private" -> RiftLogic.VIS_PRIVATE;
            case "team" -> RiftLogic.VIS_TEAM;
            case "public" -> RiftLogic.VIS_PUBLIC;
            default -> -1;
        };
        if (vis < 0) return fail(c, "visibility");
        ch.visibility = vis;
        RiftEngine.INSTANCE.log(ch, c.getSource().getTextName(), "vis|" + vis);
        ok(c, Component.translatable("command.draconicascension.rift.done", ch.name));
        return 1;
    }

    private static int setName(CommandContext<CommandSourceStack> c) {
        RiftChannel ch = find(StringArgumentType.getString(c, "channel"));
        if (ch == null) return fail(c, "unknown");
        ch.name = RiftLogic.cleanName(StringArgumentType.getString(c, "name"));
        RiftEngine.INSTANCE.log(ch, c.getSource().getTextName(), "renamed|" + ch.name);
        ok(c, Component.translatable("command.draconicascension.rift.done", ch.name));
        return 1;
    }

    private static int delete(CommandContext<CommandSourceStack> c) {
        RiftChannel ch = find(StringArgumentType.getString(c, "channel"));
        if (ch == null) return fail(c, "unknown");
        RiftEngine.INSTANCE.delete(ch, c.getSource().getTextName());
        ok(c, Component.translatable("command.draconicascension.rift.deleted", ch.name));
        return 1;
    }

    // ------------------------------------------------------------------ party (rule 3)

    private static int partyCreate(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        RiftData d = RiftEngine.INSTANCE.data();
        if (d.partyOf(p.getUUID()) != null) return fail(c, "party_in");
        var s = new LinkedHashSet<UUID>();
        s.add(p.getUUID());
        d.parties.put(p.getUUID(), s);
        d.partyNames.put(p.getUUID(), RiftLogic.cleanName(StringArgumentType.getString(c, "name")));
        d.changed();
        ok(c, Component.translatable("command.draconicascension.rift.party_made", d.partyNames.get(p.getUUID())));
        return 1;
    }

    private static int partyAdd(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerPlayer t = EntityArgument.getPlayer(c, "player");
        RiftData d = RiftEngine.INSTANCE.data();
        var party = d.parties.get(p.getUUID());
        if (party == null) return fail(c, "party_not_leader");
        if (d.partyOf(t.getUUID()) != null) return fail(c, "party_other", t.getGameProfile().name());
        party.add(t.getUUID());
        d.changed();
        ok(c, Component.translatable("command.draconicascension.rift.party_added", t.getGameProfile().name()));
        t.sendSystemMessage(Component.translatable("command.draconicascension.rift.party_joined", d.partyNames.get(p.getUUID()), p.getGameProfile().name()));
        return 1;
    }

    private static int partyLeave(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        RiftData d = RiftEngine.INSTANCE.data();
        UUID leader = d.partyOf(p.getUUID());
        if (leader == null) return fail(c, "party_none");
        if (leader.equals(p.getUUID())) {
            d.parties.remove(leader);
            d.partyNames.remove(leader);
        } else d.parties.get(leader).remove(p.getUUID());
        d.changed();
        ok(c, Component.translatable("command.draconicascension.rift.party_left"));
        return 1;
    }

    private static int partyList(CommandContext<CommandSourceStack> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        RiftData d = RiftEngine.INSTANCE.data();
        UUID leader = d.partyOf(p.getUUID());
        if (leader == null) return fail(c, "party_none");
        StringBuilder b = new StringBuilder();
        for (UUID u : d.parties.get(leader)) {
            var sp = c.getSource().getServer().getPlayerList().getPlayer(u);
            if (b.length() > 0) b.append(", ");
            b.append(sp != null ? sp.getGameProfile().name() : u.toString().substring(0, 8));
        }
        ok(c, Component.translatable("command.draconicascension.rift.party", d.partyNames.getOrDefault(leader, "Party"), b.toString()));
        return 1;
    }
}
