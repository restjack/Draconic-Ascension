package dev.restjack.draconicascension;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.restjack.draconicascension.rift.RiftCrystalTile;
import dev.restjack.draconicascension.team.Owned;
import dev.restjack.draconicascension.ui.CommandFeedback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collection;

/**
 * {@code /da owner} (#546, ops like the rest of {@code /da}): who owns the DA block at a position (in the command's own
 * dimension), and for a machine that keeps its owner in a {@link MachineOwner} (Crystal Quarry, Compact Generator, Mob
 * Grinder, Soul Spawner, Rift Tank, Enchanter, Disenchanter, Repair Station, Trophy Pedestal), hand it to another
 * player or clear it, for when a player has left the server. A Rift Crystal belongs to its channel's owner: the command
 * points to {@code /rift set <channel> owner}. Other owned DA blocks keep the owner who placed them.
 */
public final class OwnerCommand {
    private OwnerCommand() {}

    static final String K = "command.draconicascension.owner.";

    /** The {@code owner} branch under {@code /da}. */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("owner").executes(new CommandFeedback.Usage("/da owner"))
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(c -> show(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos")))
                        .then(Commands.literal("clear").executes(c -> change(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos"), null)))
                        .then(Commands.argument("player", GameProfileArgument.gameProfile())
                                .executes(c -> change(c.getSource(), BlockPosArgument.getLoadedBlockPos(c, "pos"), one(GameProfileArgument.getGameProfiles(c, "player"))))));
    }

    private static NameAndId one(Collection<NameAndId> players) throws CommandSyntaxException {
        if (players.size() != 1) throw net.minecraft.commands.arguments.EntityArgument.ERROR_NOT_SINGLE_PLAYER.create();
        return players.iterator().next();
    }

    /**
     * The machine's {@link MachineOwner}: its public field of that type (every machine that uses it keeps it in a public
     * {@code owner} field, so a new one works here without a change), or null.
     */
    public static @Nullable MachineOwner machineOwner(@Nullable BlockEntity be) {
        if (be == null) return null;
        for (Field f : be.getClass().getFields()) {
            if (f.getType() != MachineOwner.class || Modifier.isStatic(f.getModifiers())) continue;
            try {
                return (MachineOwner) f.get(be);
            } catch (IllegalAccessException e) {
                return null;
            }
        }
        return null;
    }

    private static boolean isDa(BlockState state) {
        return DraconicAscension.MODID.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace());
    }

    private static String xyz(BlockPos p) {
        return ChunksCommand.xyz(p);
    }

    static int show(CommandSourceStack src, BlockPos pos) {
        ServerLevel l = src.getLevel();
        BlockState state = l.getBlockState(pos);
        BlockEntity be = l.getBlockEntity(pos);
        if (!isDa(state) || !(be instanceof Owned o)) return CommandFeedback.fail(src, K + "none", state.getBlock().getName(), xyz(pos));
        if (o.accessOwner() == null) {
            CommandFeedback.notice(src, K + "nobody", state.getBlock().getName(), xyz(pos));
            return 0;
        }
        CommandFeedback.title(src, K + "show", state.getBlock().getName(), xyz(pos),
                ChunksCommand.name(src.getServer(), o.accessOwner(), o.accessOwnerName()), o.accessOwner().toString());
        return 1;
    }

    /** Hands the block to {@code to}, or clears its owner ({@code to} null). Shown to the other ops and logged. */
    static int change(CommandSourceStack src, BlockPos pos, @Nullable NameAndId to) {
        ServerLevel l = src.getLevel();
        BlockState state = l.getBlockState(pos);
        BlockEntity be = l.getBlockEntity(pos);
        Component block = state.getBlock().getName();
        if (be instanceof RiftCrystalTile) return CommandFeedback.fail(src, K + "rift");
        MachineOwner m = isDa(state) ? machineOwner(be) : null;
        if (m == null) {
            if (isDa(state) && be instanceof Owned) return CommandFeedback.fail(src, K + "fixed", block);
            return CommandFeedback.fail(src, K + "none", block, xyz(pos));
        }
        String was = ChunksCommand.name(src.getServer(), m.get(), m.name());
        if (to == null) m.clear();
        else m.set(to.id(), to.name());
        be.setChanged();
        l.sendBlockUpdated(pos, state, state, 3);
        String dim = l.dimension().identifier().toString();
        DraconicAscension.LOG.info("/da owner: {} at {} in {} owner {} -> {}, by {}", BuiltInRegistries.BLOCK.getKey(state.getBlock()), pos.toShortString(), dim,
                was.isEmpty() ? "none" : was, to == null ? "none" : to.name(), src.getTextName());
        if (to == null) return CommandFeedback.done(src, true, K + "cleared", block, xyz(pos), ChunksCommand.owner(was));
        return CommandFeedback.done(src, true, K + "set", block, xyz(pos), to.name(), ChunksCommand.owner(was));
    }
}
