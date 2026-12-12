package dev.restjack.draconicascension;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.restjack.draconicascension.tank.TankChannels;
import dev.restjack.draconicascension.tank.TankStore;
import dev.restjack.draconicascension.ui.CommandFeedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.vault.VaultData;
import dev.restjack.draconicascension.vault.VaultExport;
import dev.restjack.draconicascension.vault.VaultKey;
import dev.restjack.draconicascension.vault.VaultNetwork;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * {@code /da export} (#451, ops like the rest of {@code /da}): before DA is removed from a world, moves Rift Vault items
 * into vanilla shulker boxes in barrels ({@link VaultExport}). {@code /da export} takes the running player's own
 * (Personal) channels and places the barrels next to them; Team and Public channels are only listed, since others share
 * them. {@code /da export all [<pos>]} takes every channel, one barrel group per owner, at the position given or the
 * command's own. Both only say what they would do; {@code /da export confirm} within 30 seconds does it. Rift Tank
 * fluids, liquid XP and power can't go into a vanilla container: they are listed, never touched.
 */
public final class ExportCommand {
    private ExportCommand() {}

    static final String K = "command.draconicascension.export.";
    /** How long a {@code /da export confirm} may wait: 30 seconds. */
    public static final int CONFIRM_TICKS = 30 * 20;
    /** The console (no entity) asks under this id. */
    private static final UUID CONSOLE = new UUID(0L, 0L);

    /** An export waiting for its confirm. */
    record Pending(MinecraftServer server, boolean all, ResourceKey<Level> dim, BlockPos centre, int until) {}

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    /** The {@code export} branch under {@code /da}. */
    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("export").executes(c -> ask(c.getSource(), false, null))
                .then(Commands.literal("confirm").executes(c -> confirm(c.getSource())))
                .then(Commands.literal("all").executes(c -> ask(c.getSource(), true, null))
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(c -> ask(c.getSource(), true, BlockPosArgument.getBlockPos(c, "pos")))));
    }

    private static UUID who(CommandSourceStack src) {
        Entity e = src.getEntity();
        return e == null ? CONSOLE : e.getUUID();
    }

    /** Says what the export would move and keeps it for {@link #confirm}. Changes nothing in the world. */
    public static int ask(CommandSourceStack src, boolean all, BlockPos at) {
        MinecraftServer s = src.getServer();
        ServerPlayer p = src.getEntity() instanceof ServerPlayer sp ? sp : null;
        if (!all && p == null) return CommandFeedback.fail(src, K + "not_player");
        PENDING.remove(who(src));
        List<VaultExport.Group> groups = all ? VaultExport.byOwner(s, ch -> true) : VaultExport.ownedBy(s, p.getUUID(), p.getGameProfile().name());
        VaultExport.Result r = VaultExport.preview(s, groups);
        BlockPos centre = at != null ? at : all ? BlockPos.containing(src.getPosition()) : p.blockPosition();
        if (r.moved > 0) {
            if (all) CommandFeedback.title(src, K + "ask_all", NumberFormat.full(r.moved), r.perChannel.size(), groups.size(), r.boxes, r.barrels,
                    centre.toShortString());
            else CommandFeedback.title(src, K + "ask", NumberFormat.full(r.moved), r.perChannel.size(), r.boxes, r.barrels);
            CommandFeedback.notice(src, K + "confirm_hint");
            PENDING.put(who(src), new Pending(s, all, src.getLevel().dimension(), centre, s.getTickCount() + CONFIRM_TICKS));
        } else {
            CommandFeedback.title(src, K + "nothing");
        }
        notMoved(src, r, all ? null : p);
        return r.moved > 0 ? 1 : 0;
    }

    /** Runs the export asked for in the last 30 seconds by this source. */
    public static int confirm(CommandSourceStack src) {
        MinecraftServer s = src.getServer();
        Pending pend = PENDING.remove(who(src));
        if (pend == null || pend.server() != s || s.getTickCount() > pend.until())
            return CommandFeedback.fail(src, K + "no_pending");
        ServerLevel level = s.getLevel(pend.dim());
        if (level == null) return CommandFeedback.fail(src, K + "no_pending");
        ServerPlayer p = src.getEntity() instanceof ServerPlayer sp ? sp : null;
        if (!pend.all() && p == null) return CommandFeedback.fail(src, K + "not_player");
        List<VaultExport.Group> groups = pend.all() ? VaultExport.byOwner(s, ch -> true)
                : VaultExport.ownedBy(s, p.getUUID(), p.getGameProfile().name());
        List<BlockPos> avoid = new ArrayList<>();
        if (src.getEntity() != null) {
            avoid.add(src.getEntity().blockPosition());
            avoid.add(src.getEntity().blockPosition().above());
        }
        return report(src, VaultExport.export(level, groups, VaultExport.spotsAround(pend.centre(), avoid)), pend.all() ? null : p);
    }

    /** The lines after an export: what moved, where, and what was left and why. */
    static int report(CommandSourceStack src, VaultExport.Result r, ServerPlayer p) {
        CommandFeedback.done(src, true, K + "done", NumberFormat.full(r.moved), r.boxes, r.barrels);
        DraconicAscension.LOG.info("/da export: {} items moved into {} shulker boxes in {} barrels, {} left", r.moved, r.boxes, r.barrels, r.left);
        for (Map.Entry<VaultData.Channel, Long> e : r.perChannel.entrySet())
            CommandFeedback.row(src, K + "channel", VaultNetwork.channelName(e.getKey()), NumberFormat.full(e.getValue()));
        for (BlockPos at : r.placed.subList(0, Math.min(10, r.placed.size()))) CommandFeedback.row(src, K + "barrel_at", at.toShortString());
        if (r.placed.size() > 10) CommandFeedback.row(src, "command.draconicascension.more", r.placed.size() - 10);
        if (r.left > 0) CommandFeedback.notice(src, K + "left", NumberFormat.full(r.left));
        notMoved(src, r, p);
        return r.moved > 0 ? 1 : 0;
    }

    /** What stays in DA: locked slots, unreadable or busy channels, cards, shared channels (own export) and tanks. */
    private static void notMoved(CommandSourceStack src, VaultExport.Result r, ServerPlayer p) {
        if (r.lockedSlots > 0) CommandFeedback.row(src, K + "locked", r.lockedSlots);
        if (r.unreadable > 0) CommandFeedback.row(src, K + "unreadable", r.unreadable);
        if (r.busy > 0) CommandFeedback.row(src, K + "busy", r.busy);
        if (r.cards > 0) CommandFeedback.row(src, K + "cards", r.cards);
        MinecraftServer s = src.getServer();
        if (p != null) {
            List<VaultData.Channel> shared = VaultExport.sharedWith(p);
            if (!shared.isEmpty()) {
                long n = 0;
                for (VaultData.Channel ch : shared) n += VaultExport.items(s, ch);
                CommandFeedback.row(src, K + "shared", shared.size(), NumberFormat.full(n));
            }
        }
        List<Component> tanks = tanks(s, p == null ? null : p.getUUID());
        if (!tanks.isEmpty()) {
            CommandFeedback.notice(src, K + "tanks");
            for (Component t : tanks) CommandFeedback.row(src, t);
        }
    }

    /**
     * One line per Rift Tank channel with fluid, liquid XP or power: the player's own (Personal key) channels, or every
     * channel when {@code owner} is null. These stay in the tank; DA has no vanilla container for them.
     */
    public static List<Component> tanks(MinecraftServer s, UUID owner) {
        List<Component> out = new ArrayList<>();
        for (TankChannels.Channel c : TankChannels.get(s).all().values()) {
            VaultKey key = c.vaultKey();
            if (owner != null && (key == null || key.scope() != VaultKey.Scope.PERSONAL || !owner.equals(key.owner()))) continue;
            MutableComponent fluids = Component.empty();
            boolean any = false;
            for (int i = 0; i < c.store.size(); i++) {
                TankStore.Slot<FluidResource> sl = c.store.slot(i);
                Component part;
                if (sl.raw != null) part = Component.translatable(K + "tank_unreadable");
                else if (sl.fluid != null && sl.amount > 0)
                    part = Component.literal(NumberFormat.full(sl.amount) + " mB ").append(sl.fluid.getHoverName());
                else continue;
                if (any) fluids.append(", ");
                fluids.append(part);
                any = true;
            }
            if (!any && c.xp <= 0 && c.op <= 0) continue;
            if (!any) fluids.append(Component.translatable(K + "tank_no_fluid"));
            Component name = key != null ? VaultNetwork.tierColours(key) : Component.literal(c.key);
            out.add(Component.translatable(K + "tank", name, fluids, NumberFormat.full(c.xp), NumberFormat.full(c.op)));
        }
        return out;
    }
}
