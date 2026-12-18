package dev.restjack.draconicascension;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.restjack.draconicascension.ui.CommandFeedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardIndex;
import dev.restjack.draconicascension.ward.WardLogic;
import dev.restjack.draconicascension.ward.WardRegistry;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * {@code /da ward} (#547, ops): every Ward Crystal the server knows, one Ward's details, and switching one off or on
 * (it stays placed). Loaded crystals come from {@link WardIndex}; crystals whose chunk is not loaded from
 * {@link WardRegistry}. {@code show}, {@code off} and {@code on} load the crystal's chunk for a moment if needed.
 * Off and on set the crystal's redstone control to Always off / Always on, so the owner sees why on the screen.
 */
public final class WardCommand {
    private WardCommand() {}

    private static final String K = "command.draconicascension.ward.";

    /** Option flags with their words, in the order {@code show} lists them. */
    private static final int[] OPTS = {WardLogic.HOSTILE, WardLogic.PASSIVE, WardLogic.SPAWNERS, WardLogic.TP_LEAVE, WardLogic.TP_ENTER,
            WardLogic.TP_PLAYER, WardLogic.GRIEF_PICK, WardLogic.GRIEF_BLAST, WardLogic.CLEAR, WardLogic.LOADING, WardLogic.OXYGEN,
            WardLogic.FOOD, WardLogic.WARN, WardLogic.WARN_TEAM, WardLogic.JOURNEYMAP};
    private static final String[] OPT_WORDS = {"hostile mobs", "passive mobs", "spawners", "teleport out", "teleport in",
            "player teleports", "griefing", "explosions", "clear hostiles", "chunk loading", "oxygen", "food", "low-power warning",
            "warning to team", "JourneyMap"};

    /** The {@code ward} branch under {@code /da}. */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("ward").executes(new CommandFeedback.Help("/da ward"))
                .then(Commands.literal("list").executes(c -> list(c.getSource(), null))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests((c, b) -> CommandFeedback.suggest(owners(c.getSource().getServer()).stream(), b, false))
                                .executes(c -> list(c.getSource(), StringArgumentType.getString(c, "player")))))
                .then(at("show", WardCommand::show))
                .then(at("off", c -> switchTo(c, false)))
                .then(at("on", c -> switchTo(c, true)));
    }

    private interface At {
        int run(CommandContext<CommandSourceStack> c) throws CommandSyntaxException;
    }

    /** {@code <word> <dimension> <pos>}; parts missing show the usage. */
    private static LiteralArgumentBuilder<CommandSourceStack> at(String word, At run) {
        return Commands.literal(word).executes(new CommandFeedback.Usage("/da ward " + word))
                .then(Commands.argument("dimension", DimensionArgument.dimension()).executes(new CommandFeedback.Usage("/da ward " + word))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(run::run)));
    }

    /** One row of the list: a loaded crystal, or only its saved entry. */
    private record Row(String dim, BlockPos pos, String owner, WardCrystalTile tile) {}

    static List<Row> rows(MinecraftServer server) {
        WardRegistry reg = WardRegistry.get(server);
        Map<String, Row> out = new HashMap<>();
        for (ServerLevel level : server.getAllLevels()) {
            String dim = level.dimension().identifier().toString();
            for (WardCrystalTile t : WardIndex.all(level)) {
                if (t.isRemoved()) continue;
                reg.put(dim, t.getBlockPos(), t.accessOwnerName(), t.getTier()); // keeps the saved owner name fresh
                out.put(dim + "|" + t.getBlockPos().asLong(), new Row(dim, t.getBlockPos(), t.accessOwnerName(), t));
            }
        }
        for (WardRegistry.Known k : reg.all())
            out.putIfAbsent(k.dim() + "|" + k.pos().asLong(), new Row(k.dim(), k.pos(), k.owner(), null));
        List<Row> rows = new ArrayList<>(out.values());
        rows.sort(Comparator.comparing((Row r) -> r.owner().toLowerCase(Locale.ROOT)).thenComparing(Row::dim)
                .thenComparingLong(r -> r.pos().asLong()));
        return rows;
    }

    private static TreeSet<String> owners(MinecraftServer server) {
        TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (WardRegistry.Known k : WardRegistry.get(server).all()) if (!k.owner().isBlank()) names.add(k.owner());
        for (ServerLevel level : server.getAllLevels())
            for (WardCrystalTile t : WardIndex.all(level)) if (!t.accessOwnerName().isBlank()) names.add(t.accessOwnerName());
        return names;
    }

    static int list(CommandSourceStack src, String player) {
        List<Row> rows = new ArrayList<>(rows(src.getServer()));
        if (player != null) rows.removeIf(r -> !r.owner().equalsIgnoreCase(player));
        if (rows.isEmpty()) {
            if (player == null) CommandFeedback.notice(src, K + "none");
            else CommandFeedback.notice(src, K + "none_for", player);
            return 0;
        }
        CommandFeedback.title(src, K + "list", rows.size());
        for (Row r : rows) {
            String where = r.dim() + " " + r.pos().toShortString();
            MutableComponent line;
            WardCrystalTile t = r.tile();
            if (t == null) line = Component.translatable(K + "row_unloaded", owner(r.owner()), where);
            else line = Component.translatable(K + "row", owner(r.owner()), where, NumberFormat.full(t.warded().size()), state(t),
                    NumberFormat.shortNum(t.stored()), NumberFormat.shortNum(t.capacity()));
            String show = "/da ward show " + r.dim() + " " + r.pos().getX() + " " + r.pos().getY() + " " + r.pos().getZ();
            CommandFeedback.row(src, line.withStyle(s -> s.withClickEvent(new ClickEvent.SuggestCommand(show))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal(show)))));
        }
        return rows.size();
    }

    private static Component owner(String name) {
        return name == null || name.isBlank() ? Component.translatable(K + "no_owner") : Component.literal(name);
    }

    static Component state(WardCrystalTile t) {
        String k = switch (t.state()) {
            case WardLogic.LOW -> "low";
            case WardLogic.DOWN -> "down";
            case WardLogic.OFF -> "off";
            default -> "run";
        };
        return CommandFeedback.onOff(t.active()).copy().append(Component.literal(" (")).append(Component.translatable(K + "state." + k)).append(")");
    }

    /** The crystal at the typed place, its chunk loaded if needed; null (and a red line) when there is none. */
    static WardCrystalTile find(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerLevel level = DimensionArgument.getDimension(c, "dimension");
        BlockPos pos = BlockPosArgument.getBlockPos(c, "pos");
        return find(c.getSource(), level, pos);
    }

    static WardCrystalTile find(CommandSourceStack src, ServerLevel level, BlockPos pos) {
        String dim = level.dimension().identifier().toString();
        if (level.isInWorldBounds(pos)) {
            level.getChunk(pos.getX() >> 4, pos.getZ() >> 4); // an admin command: loads the chunk for a moment if it is not loaded
            if (level.getBlockEntity(pos) instanceof WardCrystalTile t) return t;
        }
        WardRegistry.get(src.getServer()).remove(dim, pos); // a stale entry (the block went another way): drop it
        CommandFeedback.fail(src, K + "unknown", pos.toShortString(), dim);
        return null;
    }

    static int show(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        WardCrystalTile t = find(c);
        if (t == null) return 0;
        CommandSourceStack src = c.getSource();
        String dim = t.getLevel().dimension().identifier().toString();
        CommandFeedback.title(src, K + "show.title", t.getBlockPos().toShortString(), dim);
        String tier = t.creative() ? "creative" : WardLogic.TIER_NAMES[Math.max(0, Math.min(3, t.getTier()))];
        CommandFeedback.row(src, K + "show.owner", owner(t.accessOwnerName()), tier);
        int cx = t.getBlockPos().getX() >> 4, cz = t.getBlockPos().getZ() >> 4;
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (long k : t.warded()) {
            int x = cx + WardLogic.dx(k), z = cz + WardLogic.dz(k);
            minX = Math.min(minX, x);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxZ = Math.max(maxZ, z);
        }
        if (t.warded().isEmpty()) {
            minX = maxX = cx;
            minZ = maxZ = cz;
        }
        CommandFeedback.row(src, K + "show.area", NumberFormat.full(t.warded().size()), (minX * 16) + " " + (minZ * 16),
                (maxX * 16 + 15) + " " + (maxZ * 16 + 15), NumberFormat.full(t.loadedCount()));
        CommandFeedback.row(src, K + "show.state", state(t), Component.translatable(RedstoneControl.STANDARD.mode(t.redstoneMode()).key()),
                NumberFormat.shortNum(t.stored()), NumberFormat.shortNum(t.capacity()), NumberFormat.shortNum(t.draw()));
        // Wards have no list of trusted players: the owner, and the owner's team when the scope is Team, may change it
        CommandFeedback.row(src, K + "show.access", Component.translatable(K + "access." + (t.share() == WardLogic.SHARE_TEAM_EDIT ? "team" : "personal")),
                CommandFeedback.onOff(t.ownerLocked()));
        List<String> on = new ArrayList<>();
        for (int i = 0; i < OPTS.length; i++) if (WardLogic.has(t.opts(), OPTS[i])) on.add(OPT_WORDS[i]);
        CommandFeedback.row(src, K + "show.options", on.isEmpty() ? "none" : String.join(", ", on));
        String list = t.listMode() == WardLogic.LIST_DENY ? "deny" : t.listMode() == WardLogic.LIST_ALLOW ? "allow" : "off";
        CommandFeedback.row(src, K + "show.mobs", Component.translatable(K + "mobs." + list));
        return 1;
    }

    static int switchTo(CommandContext<CommandSourceStack> c, boolean on) throws CommandSyntaxException {
        WardCrystalTile t = find(c);
        if (t == null) return 0;
        CommandSourceStack src = c.getSource();
        String where = t.getBlockPos().toShortString(), dim = t.getLevel().dimension().identifier().toString();
        if (!t.adminSwitch(on)) {
            CommandFeedback.notice(src, K + (on ? "already_on" : "already_off"), where, dim);
            return 0;
        }
        DraconicAscension.LOG.info("Ward Crystal at {} in {} switched {} by {}", where, dim, on ? "on" : "off", src.getTextName());
        return CommandFeedback.done(src, true, K + (on ? "on" : "off"), where, dim, owner(t.accessOwnerName()));
    }
}
