package dev.restjack.draconicascension;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.pedestal.PedestalTickets;
import dev.restjack.draconicascension.quarry.QuarryTickets;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.rift.RiftTickets;
import dev.restjack.draconicascension.team.Owned;
import dev.restjack.draconicascension.ui.CommandFeedback;
import dev.restjack.draconicascension.ward.WardTickets;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /da chunks} (#544, ops like the rest of {@code /da}): every DA block that holds chunk tickets, so a forgotten
 * one can be found: Crystal Quarries ({@link QuarryTickets}), Rift Crystals ({@link RiftTickets}), Ward Crystals
 * ({@link WardTickets}) and Pedestal portals ({@link PedestalTickets}). A portal's tickets load the far side of the
 * portal, not the pedestal, so its row shows the middle of the chunk loaded there. {@code release} drops one block's
 * tickets now; the block takes them again itself the next time it runs.
 */
public final class ChunksCommand {
    private ChunksCommand() {}

    static final String K = "command.draconicascension.chunks.";
    /** The kinds, as typed after {@code /da chunks}. */
    public static final List<String> KINDS = List.of("quarry", "rift", "ward", "pedestal");

    /** One block holding chunks: its kind, where, its owner (null: nobody) and the chunks it holds. */
    public record Loader(String kind, ServerLevel level, BlockPos pos, @Nullable UUID owner, String ownerName, int chunks) {}

    /** The {@code chunks} branch under {@code /da}. */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("chunks").executes(c -> list(c.getSource(), null))
                .then(Commands.literal("release").executes(new CommandFeedback.Usage("/da chunks release"))
                        .then(Commands.argument("dimension", DimensionArgument.dimension())
                                .executes(new CommandFeedback.Usage("/da chunks release <dimension>"))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos()).suggests(ChunksCommand::suggestPos)
                                        .executes(c -> release(c.getSource(), DimensionArgument.getDimension(c, "dimension"),
                                                BlockPosArgument.getBlockPos(c, "pos"))))))
                .then(Commands.argument("kind", StringArgumentType.word())
                        .suggests((c, b) -> CommandFeedback.suggest(KINDS.stream(), b, false))
                        .executes(c -> list(c.getSource(), StringArgumentType.getString(c, "kind"))));
    }

    /** Every DA block holding chunks now, sorted by kind, dimension and position. */
    public static List<Loader> all(MinecraftServer s) {
        List<Loader> out = new ArrayList<>();
        for (ServerLevel l : s.getAllLevels()) {
            QuarryTickets.holders(l).forEach((p, n) -> out.add(block("quarry", l, p, n)));
            WardTickets.holders(l).forEach((p, n) -> out.add(block("ward", l, p, n)));
        }
        for (RiftTickets.Holder h : RiftTickets.holders()) {
            ServerLevel l = level(s, h.dim());
            if (l == null) continue;
            Loader b = block("rift", l, h.pos(), 1);
            out.add(b.owner() != null || h.owner() == null ? b : new Loader("rift", l, h.pos(), h.owner(), name(s, h.owner(), ""), 1));
        }
        for (PedestalTickets.Open o : PedestalTickets.open()) {
            PedestalTickets.Hold h = o.hold();
            if (h.level() == null) continue;
            int x = (h.chunkX() << 4) + 8, z = (h.chunkZ() << 4) + 8;
            int y = h.level().hasChunk(h.chunkX(), h.chunkZ()) ? h.level().getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) : h.level().getSeaLevel();
            out.add(new Loader("pedestal", h.level(), new BlockPos(x, y, z), o.owner(), name(s, o.owner(), ""), PedestalLogic.chunksFor(h.radius())));
        }
        out.sort(Comparator.comparingInt((Loader a) -> KINDS.indexOf(a.kind()))
                .thenComparing(a -> a.level().dimension().identifier().toString())
                .thenComparing(Loader::pos));
        return out;
    }

    /** A block's row; its owner read from the block (its chunk is loaded: it holds it). */
    private static Loader block(String kind, ServerLevel l, BlockPos p, int chunks) {
        UUID owner = null;
        String saved = "";
        if (l.isLoaded(p) && l.getBlockEntity(p) instanceof Owned o) {
            owner = o.accessOwner();
            saved = o.accessOwnerName();
        } else if (kind.equals("quarry")) {
            QuarryTile.Seen seen = QuarryTile.seen(l.dimension().identifier().toString(), p);
            if (seen != null) owner = seen.owner();
        }
        return new Loader(kind, l, p.immutable(), owner, name(l.getServer(), owner, saved), chunks);
    }

    static @Nullable ServerLevel level(MinecraftServer s, String dim) {
        Identifier id = Identifier.tryParse(dim);
        return id == null ? null : s.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    /** A player's name: the one saved with the block, else the server's name cache; "" for nobody or unknown. */
    public static String name(MinecraftServer s, @Nullable UUID id, String saved) {
        if (saved != null && !saved.isEmpty()) return saved;
        if (id == null) return "";
        return s.services().nameToIdCache().get(id).map(net.minecraft.server.players.NameAndId::name).orElse(id.toString().substring(0, 8));
    }

    /** The owner for a row: the name, or "no owner" in dark grey. */
    public static Component owner(String name) {
        return name.isEmpty() ? Component.translatable(K + "no_owner").withStyle(ChatFormatting.DARK_GRAY) : Component.literal(name);
    }

    static Component kindName(String kind) {
        return Component.translatable(switch (kind) {
            case "quarry" -> "command.draconicascension.chunks.kind.quarry";
            case "rift" -> "command.draconicascension.chunks.kind.rift";
            case "ward" -> "command.draconicascension.chunks.kind.ward";
            default -> "command.draconicascension.chunks.kind.pedestal";
        });
    }

    /** "x y z" as typed in a command. */
    public static String xyz(BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }

    /** A row's position: click to put a teleport command (to just above it) in the chat box. */
    public static MutableComponent teleport(ServerLevel l, BlockPos p) {
        String dim = l.dimension().identifier().toString();
        String tp = "/execute in " + dim + " run tp @s " + p.getX() + " " + (p.getY() + 1) + " " + p.getZ();
        return Component.literal(dim + " " + xyz(p)).withStyle(st -> st.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent.SuggestCommand(tp))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable(K + "click"))));
    }

    static int list(CommandSourceStack src, @Nullable String kind) {
        String k = kind == null ? null : kind.toLowerCase(Locale.ROOT);
        if (k != null && !KINDS.contains(k)) return CommandFeedback.fail(src, K + "unknown_kind", kind);
        List<Loader> rows = all(src.getServer()).stream().filter(l -> k == null || l.kind().equals(k)).toList();
        if (rows.isEmpty()) {
            CommandFeedback.notice(src, K + "none");
            return 0;
        }
        int chunks = rows.stream().mapToInt(Loader::chunks).sum();
        CommandFeedback.title(src, K + "title", rows.size(), chunks);
        for (Loader l : rows)
            CommandFeedback.row(src, Component.translatable(K + "row", kindName(l.kind()), owner(l.ownerName()), teleport(l.level(), l.pos()), l.chunks()));
        return rows.size();
    }

    /** Drops the tickets of every DA block at {@code pos}: a quarry, a ward, a rift crystal, or a portal's far side. */
    static int release(CommandSourceStack src, ServerLevel level, BlockPos pos) {
        List<String> kinds = new ArrayList<>();
        if (QuarryTickets.heldBy(level, pos) > 0) {
            QuarryTickets.releaseAll(level, pos);
            kinds.add("quarry");
        }
        if (WardTickets.heldBy(level, pos) > 0) {
            WardTickets.releaseAll(level, pos);
            kinds.add("ward");
        }
        String dim = level.dimension().identifier().toString();
        if (RiftTickets.holders().stream().anyMatch(h -> h.dim().equals(dim) && h.pos().equals(pos))) {
            RiftTickets.set(level, pos, false);
            kinds.add("rift");
        }
        // a portal's row is the middle of the chunk it loads: any height there
        if ((pos.getX() & 15) == 8 && (pos.getZ() & 15) == 8 && PedestalTickets.releaseAt(level, pos.getX() >> 4, pos.getZ() >> 4) > 0)
            kinds.add("pedestal");
        if (kinds.isEmpty()) return CommandFeedback.fail(src, K + "none_at", xyz(pos), dim);
        MutableComponent what = Component.empty();
        for (int i = 0; i < kinds.size(); i++) {
            if (i > 0) what.append(", ");
            what.append(kindName(kinds.get(i)));
        }
        DraconicAscension.LOG.info("/da chunks release: {} at {} in {} let go of its chunks, by {}", kinds, pos.toShortString(), dim, src.getTextName());
        CommandFeedback.done(src, true, K + "released", what, xyz(pos), dim);
        CommandFeedback.notice(src, K + "released_note");
        return kinds.size();
    }

    /** The positions of the blocks holding chunks in the dimension typed before. */
    private static CompletableFuture<Suggestions> suggestPos(CommandContext<CommandSourceStack> c, SuggestionsBuilder b) {
        String dim;
        try {
            dim = c.getArgument("dimension", Identifier.class).toString();
        } catch (IllegalArgumentException e) {
            return Suggestions.empty();
        }
        return SharedSuggestionProvider.suggest(all(c.getSource().getServer()).stream()
                .filter(l -> l.level().dimension().identifier().toString().equals(dim)).map(l -> xyz(l.pos())).distinct(), b);
    }
}
