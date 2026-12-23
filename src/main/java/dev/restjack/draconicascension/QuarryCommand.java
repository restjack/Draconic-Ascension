package dev.restjack.draconicascension;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.restjack.draconicascension.quarry.QuarryInfo;
import dev.restjack.draconicascension.quarry.QuarryInfoText;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryOp;
import dev.restjack.draconicascension.quarry.QuarryTickets;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.ui.CommandFeedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.coordinates.Coordinates;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /da quarry} (#545, ops like the rest of {@code /da}): the Crystal Quarries on the server. {@code list} shows
 * every quarry seen while loaded since the server started (each one notes itself every 10 seconds while it ticks, and
 * when its chunk unloads) and every quarry holding chunks; {@code show} one quarry's job; {@code stop} / {@code start}
 * press its Stop / Start for the owner (the job is kept). A quarry whose chunk is not loaded is read from its last note
 * in the list; {@code show}, {@code stop} and {@code start} load its chunk for the moment they need.
 */
public final class QuarryCommand {
    private QuarryCommand() {}

    static final String K = "command.draconicascension.quarry.";

    /** One known quarry: where, and its owner (null: nobody). */
    public record Known(ServerLevel level, BlockPos pos, @Nullable UUID owner, String ownerName) {}

    /** The {@code quarry} branch under {@code /da}. */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("quarry").executes(new CommandFeedback.Help("/da quarry"))
                .then(Commands.literal("list").executes(c -> list(c.getSource(), null))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests((c, b) -> CommandFeedback.suggest(all(c.getSource().getServer()).stream().map(Known::ownerName), b, false))
                                .executes(c -> list(c.getSource(), StringArgumentType.getString(c, "player")))))
                .then(at("show", QuarryCommand::show))
                .then(at("stop", (c, l, p) -> press(c, l, p, false)))
                .then(at("start", (c, l, p) -> press(c, l, p, true)));
    }

    interface AtQuarry {
        int run(CommandSourceStack src, ServerLevel level, BlockPos pos) throws CommandSyntaxException;
    }

    /** {@code <verb> <dimension> <pos>}, the position suggested from the known quarries in that dimension. */
    private static LiteralArgumentBuilder<CommandSourceStack> at(String verb, AtQuarry run) {
        RequiredArgumentBuilder<CommandSourceStack, Coordinates> pos = Commands.argument("pos", BlockPosArgument.blockPos())
                .suggests(QuarryCommand::suggestPos)
                .executes(c -> run.run(c.getSource(), DimensionArgument.getDimension(c, "dimension"), BlockPosArgument.getBlockPos(c, "pos")));
        return Commands.literal(verb).executes(new CommandFeedback.Usage("/da quarry " + verb))
                .then(Commands.argument("dimension", DimensionArgument.dimension())
                        .executes(new CommandFeedback.Usage("/da quarry " + verb + " <dimension>")).then(pos));
    }

    /** Every quarry on the board (seen while loaded) and every quarry holding chunks, sorted by dimension and position. */
    public static List<Known> all(MinecraftServer s) {
        Map<String, Known> out = new LinkedHashMap<>();
        for (Map.Entry<String, QuarryTile.Seen> e : QuarryTile.board().entrySet()) {
            int bar = e.getKey().lastIndexOf('|');
            ServerLevel l = bar < 0 ? null : ChunksCommand.level(s, e.getKey().substring(0, bar));
            if (l == null) continue;
            BlockPos p;
            try {
                p = BlockPos.of(Long.parseLong(e.getKey().substring(bar + 1)));
            } catch (NumberFormatException ex) {
                continue;
            }
            out.put(e.getKey(), known(l, p, e.getValue().owner()));
        }
        for (ServerLevel l : s.getAllLevels())
            for (BlockPos p : QuarryTickets.holders(l).keySet())
                out.putIfAbsent(QuarryTile.boardKey(l.dimension().identifier().toString(), p), known(l, p, null));
        List<Known> list = new ArrayList<>(out.values());
        list.sort(Comparator.comparing((Known k) -> k.level().dimension().identifier().toString()).thenComparing(Known::pos));
        return list;
    }

    private static Known known(ServerLevel l, BlockPos p, @Nullable UUID seenOwner) {
        QuarryTile t = loaded(l, p);
        UUID owner = t != null ? t.owner.get() : seenOwner;
        return new Known(l, p.immutable(), owner, ChunksCommand.name(l.getServer(), owner, t != null ? t.owner.name() : ""));
    }

    /** The quarry at {@code p} when its chunk is loaded, else null (never loads it). */
    static @Nullable QuarryTile loaded(ServerLevel l, BlockPos p) {
        return l.isLoaded(p) && l.getBlockEntity(p) instanceof QuarryTile t ? t : null;
    }

    static int list(CommandSourceStack src, @Nullable String player) {
        List<Known> rows = all(src.getServer()).stream()
                .filter(k -> player == null || k.ownerName().toLowerCase(Locale.ROOT).equals(player.toLowerCase(Locale.ROOT))).toList();
        if (rows.isEmpty()) {
            if (player == null) CommandFeedback.notice(src, K + "none");
            else CommandFeedback.notice(src, K + "none_of", player);
            return 0;
        }
        CommandFeedback.title(src, K + "title", rows.size());
        for (Known k : rows) CommandFeedback.row(src, row(k));
        return rows.size();
    }

    /** A list row: owner, where (click to teleport), state, progress and power a tick. */
    private static Component row(Known k) {
        QuarryTile t = loaded(k.level(), k.pos());
        QuarryTile.Seen seen = t != null ? null : QuarryTile.seen(k.level().dimension().identifier().toString(), k.pos());
        QuarryInfo.Readout r = t != null ? t.screen.readout(true) : seen != null ? seen.readout() : QuarryInfo.Readout.NONE;
        Component progress = !r.job() ? Component.translatable(K + "no_job")
                : t != null ? Component.translatable(K + "progress", r.percent(), NumberFormat.full(t.mined.get()))
                : Component.translatable(K + "progress_seen", r.percent());
        long opt = t != null ? t.drawNow() : r.opPerTick();
        MutableComponent line = Component.translatable(K + "row", ChunksCommand.owner(k.ownerName()), ChunksCommand.teleport(k.level(), k.pos()),
                QuarryInfoText.stateLine(r), progress, QuarryOp.opt(opt));
        if (t == null) line.append(Component.translatable(K + "not_loaded"));
        return line;
    }

    /** The quarry controller at {@code p}, its chunk loaded for this; null when there is none. */
    static @Nullable QuarryTile load(ServerLevel l, BlockPos p) {
        if (!l.isInWorldBounds(p)) return null;
        l.getChunkAt(p);
        return l.getBlockEntity(p) instanceof QuarryTile t ? t : null;
    }

    static int notQuarry(CommandSourceStack src, ServerLevel l, BlockPos p) {
        return CommandFeedback.fail(src, K + "not_quarry", ChunksCommand.xyz(p), l.dimension().identifier().toString());
    }

    /** One quarry: owner, state, area, heads, modules, the chunk being mined, storage, progress, power, last problem. */
    static int show(CommandSourceStack src, ServerLevel l, BlockPos p) {
        QuarryTile t = load(l, p);
        if (t == null) return notQuarry(src, l, p);
        QuarryInfo.Readout r = t.screen.readout(true);
        CommandFeedback.title(src, Component.translatable(K + "show.title", t.getBlockState().getBlock().getName(), ChunksCommand.teleport(l, p),
                ChunksCommand.owner(ChunksCommand.name(l.getServer(), t.owner.get(), t.owner.name()))));
        CommandFeedback.row(src, K + "show.state", QuarryInfoText.stateLine(r));
        CommandFeedback.row(src, K + "show.area", area(t.job(), t.total.get()));
        CommandFeedback.row(src, K + "show.heads", t.heads());
        MutableComponent mods = Component.empty();
        List<ItemStack> items = t.moduleItems();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) mods.append(", ");
            if (items.get(i).getCount() > 1) mods.append(items.get(i).getCount() + " x ");
            mods.append(items.get(i).getHoverName());
        }
        CommandFeedback.row(src, K + "show.modules", items.isEmpty() ? Component.translatable(K + "show.modules.none") : mods);
        if (t.job() != null) {
            int cx = t.chunkX.get(), cz = t.chunkZ.get();
            CommandFeedback.row(src, K + "show.chunk", cx, cz, cx << 4, cz << 4);
        }
        CommandFeedback.row(src, r.fill() < 0 ? Component.translatable(K + "show.buffer.none", NumberFormat.full(r.held()))
                : Component.translatable(K + "show.buffer", r.fill(), NumberFormat.full(r.held())));
        CommandFeedback.row(src, r.job() ? Component.translatable(K + "show.progress", r.percent(), NumberFormat.full(t.mined.get()))
                : Component.translatable(K + "show.progress.none"));
        CommandFeedback.row(src, K + "show.energy", QuarryOp.opt(t.drawNow()), QuarryOp.op(t.energy.getOPStored()));
        Component status = t.status.get();
        boolean problem = !t.statusOk.get() && status != null && !status.getString().isEmpty();
        CommandFeedback.row(src, problem ? Component.translatable(K + "show.error", status) : Component.translatable(K + "show.error.none"));
        return 1;
    }

    /** The job's area in words; "no job" without one. */
    static Component area(QuarryMath.@Nullable Spec s, int chunks) {
        if (s == null) return Component.translatable(K + "area.none");
        return switch (s.mode()) {
            case QuarryMath.BOX -> Component.translatable(K + "area.box", s.bw(), s.bh(), s.bl(), chunks);
            case QuarryMath.TUNNEL -> Component.translatable(K + "area.tunnel", s.tsize(), s.tlength(), chunks);
            case QuarryMath.FLAT -> Component.translatable(K + "area.flatten", s.bw(), s.bl(), chunks); // #586
            default -> Component.translatable(K + "area.lane", s.length(), chunks);
        };
    }

    /** Stop or Start, as if the owner pressed it on the screen; shown to the other ops and logged. */
    static int press(CommandSourceStack src, ServerLevel l, BlockPos p, boolean start) {
        QuarryTile t = load(l, p);
        if (t == null) return notQuarry(src, l, p);
        String refused = start ? t.start(null) : t.stop(null);
        String dim = l.dimension().identifier().toString();
        if (refused != null) return CommandFeedback.fail(src, K + "refused", t.status.get());
        String owner = ChunksCommand.name(l.getServer(), t.owner.get(), t.owner.name());
        DraconicAscension.LOG.info("/da quarry {}: Crystal Quarry at {} in {} (owner {}) {} by {}", start ? "start" : "stop", p.toShortString(), dim,
                owner.isEmpty() ? "none" : owner, start ? "started" : "stopped", src.getTextName());
        return CommandFeedback.done(src, true, K + (start ? "started" : "stopped"), ChunksCommand.xyz(p), dim, ChunksCommand.owner(owner));
    }

    /** The positions of the known quarries in the dimension typed before. */
    private static CompletableFuture<Suggestions> suggestPos(CommandContext<CommandSourceStack> c, SuggestionsBuilder b) {
        String dim;
        try {
            dim = c.getArgument("dimension", Identifier.class).toString();
        } catch (IllegalArgumentException e) {
            return Suggestions.empty();
        }
        return SharedSuggestionProvider.suggest(all(c.getSource().getServer()).stream()
                .filter(k -> k.level().dimension().identifier().toString().equals(dim)).map(k -> ChunksCommand.xyz(k.pos())), b);
    }
}
