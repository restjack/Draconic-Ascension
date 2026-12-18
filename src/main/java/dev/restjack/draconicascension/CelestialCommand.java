package dev.restjack.draconicascension;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.restjack.draconicascension.celestial.CelestialData;
import dev.restjack.draconicascension.celestial.CelestialLogic;
import dev.restjack.draconicascension.celestial.CelestialTile;
import dev.restjack.draconicascension.celestial.Celestials;
import dev.restjack.draconicascension.ui.CommandFeedback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * {@code /da celestial} (#548, ops): the Celestial Manipulators set to lock the weather or change time speed (loaded
 * ones; a block only holds either while it is loaded), and {@code clear} to put one or all of them back to no lock
 * and a normal day. A clear is shown to the other ops and written on the celestial audit line.
 */
public final class CelestialCommand {
    private CelestialCommand() {}

    private static final String K = "command.draconicascension.celestial.";
    private static final String[] STATES = {"off", "on", "no_power", "held", "cycle_off", "disabled"};

    /** The {@code celestial} branch under {@code /da}. */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("celestial").executes(c -> status(c.getSource()))
                .then(Commands.literal("clear").executes(c -> clearAll(c.getSource()))
                        .then(Commands.argument("dimension", DimensionArgument.dimension()).executes(new CommandFeedback.Usage("/da celestial clear"))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(CelestialCommand::clearOne))));
    }

    /** Loaded blocks with a weather lock or a time speed set, by dimension and place. */
    static List<CelestialTile> changing() {
        List<CelestialTile> out = new ArrayList<>();
        for (CelestialTile t : CelestialTile.loaded())
            if (t.lockIndex() != CelestialLogic.LOCK_OFF || t.speedIndex() != CelestialLogic.NORMAL_RATE) out.add(t);
        out.sort(Comparator.comparing((CelestialTile t) -> t.getLevel().dimension().identifier().toString()).thenComparingLong(t -> t.getBlockPos().asLong()));
        return out;
    }

    /** Holder keys in the saved data that no loaded block answers to (left from a crash). */
    static List<String> staleHolders(MinecraftServer server) {
        CelestialData d = CelestialData.get(server);
        Set<String> live = new HashSet<>();
        for (CelestialTile t : CelestialTile.loaded()) live.add(t.holderKey());
        List<String> out = new ArrayList<>();
        for (String h : List.of(d.lockHolder, d.speedHolder)) if (!h.isEmpty() && !live.contains(h) && !out.contains(h)) out.add(h);
        return out;
    }

    static int status(CommandSourceStack src) {
        List<CelestialTile> list = changing();
        List<String> stale = staleHolders(src.getServer());
        if (list.isEmpty() && stale.isEmpty()) {
            CommandFeedback.notice(src, K + "none");
            return 0;
        }
        CommandFeedback.title(src, K + "title", list.size());
        CelestialData d = CelestialData.get(src.getServer());
        for (CelestialTile t : list) {
            String dim = t.getLevel().dimension().identifier().toString();
            BlockPos p = t.getBlockPos();
            String owner = t.ownerName.get().isBlank() ? "-" : t.ownerName.get();
            Component lock = Component.translatable("screen.draconicascension.celestial.lock." + CelestialLogic.LOCK_KEYS[t.lockIndex()]);
            Component speed = Component.literal(CelestialLogic.RATE_LABELS[t.speedIndex()] + "x");
            Component row = Component.translatable(K + "row", owner, dim + " " + p.toShortString(),
                    lock, state(t.lockIndex() != CelestialLogic.LOCK_OFF, t.lockState.get(), t.holderKey().equals(d.lockHolder)),
                    speed, state(t.speedIndex() != CelestialLogic.NORMAL_RATE, t.speedState.get(), t.holderKey().equals(d.speedHolder)));
            String clear = "/da celestial clear " + dim + " " + p.getX() + " " + p.getY() + " " + p.getZ();
            CommandFeedback.row(src, row.copy().withStyle(s -> s.withClickEvent(new ClickEvent.SuggestCommand(clear))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal(clear)))));
        }
        for (String h : stale) CommandFeedback.row(src, K + "stale", h.replace('|', ' '));
        return list.size();
    }

    private static Component state(boolean set, int st, boolean holds) {
        if (!set) return Component.translatable(K + "state.unset");
        String w = holds ? "on" : STATES[Math.max(0, Math.min(STATES.length - 1, st))];
        return Component.translatable(K + "state." + w);
    }

    static int clearOne(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerLevel level = DimensionArgument.getDimension(c, "dimension");
        BlockPos pos = BlockPosArgument.getBlockPos(c, "pos");
        CommandSourceStack src = c.getSource();
        String dim = level.dimension().identifier().toString();
        CelestialTile t = null;
        if (level.isInWorldBounds(pos)) {
            level.getChunk(pos.getX() >> 4, pos.getZ() >> 4); // an admin command: loads the chunk for a moment if needed
            if (level.getBlockEntity(pos) instanceof CelestialTile ct) t = ct;
        }
        if (t == null) return CommandFeedback.fail(src, K + "unknown", pos.toShortString(), dim);
        if (!t.adminClear(src.getTextName())) {
            CommandFeedback.notice(src, K + "nothing_here", pos.toShortString(), dim);
            return 0;
        }
        return CommandFeedback.done(src, true, K + "cleared_block", pos.toShortString(), dim);
    }

    static int clearAll(CommandSourceStack src) {
        int n = 0;
        for (CelestialTile t : changing()) if (t.adminClear(src.getTextName())) n++;
        boolean stale = !staleHolders(src.getServer()).isEmpty();
        if (stale) {
            Celestials.resetLeftoverRate(src.getServer()); // a holder no block answers to: claims dropped, day speed back to 1x if DA set it
            AuditLog.line(AuditLog.Area.CELESTIAL, "Celestial Manipulator: leftover weather lock / time speed claims cleared by {} (/da celestial clear)", src.getTextName());
        }
        if (n == 0 && !stale) {
            CommandFeedback.notice(src, K + "nothing");
            return 0;
        }
        return CommandFeedback.done(src, true, K + "cleared_all", n);
    }
}
