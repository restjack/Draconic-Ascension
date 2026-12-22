package dev.restjack.draconicascension.companion;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.ui.CommandFeedback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * {@code /da companion} (#613 part 6, ops like the rest of {@code /da}): the world's list of Crystal Companion ids.
 * <ul>
 * <li>{@code list [<player>]}: a player's companions on the list (by name or id; every one with none), with where each
 * is, its number and where it was last seen. Click a row to put its clear command in the chat box.</li>
 * <li>{@code clear <id>}: clears a lost companion's id, so an older item, core or seed of it (from a backup) works
 * again. Refused while its newest holder is still found: out in a loaded chunk, on the ground there, or in an online
 * player's inventory or ender chest, or kept for an offline owner from the void. The first holder to move after a
 * clear takes over, and the lost one is an old copy if it ever turns up, so a clear never makes two
 * ({@link CompanionIdRules#mayClear}).</li>
 * <li>{@code adopt [<id>]}: a creature that the list counts as an old copy (restored from an old backup: it can't be
 * picked up and leaves no core) becomes the companion again: the list moves on to it. The one you look at within 8
 * blocks (or the nearest), or the loaded one with that id. Refused while another creature with that id is out, or its
 * newer holder is found ({@link CompanionIdRules#mayAdopt}).</li>
 * </ul>
 * Not looked in: chests and machines (also a seed in a Companion Charger), offline players' inventories and unloaded
 * chunks. A holder there that the command did not see becomes an old copy after a clear or an adopt: never a second
 * companion. Clear and adopt are shown to the other ops and written to the server log.
 */
public final class CompanionCommand {
    private CompanionCommand() {}

    static final String K = "command.draconicascension.companion.";
    /** How far a player's adopt looks for a companion. */
    static final double ADOPT_REACH = 8.0;

    /** The {@code companion} branch under {@code /da}. */
    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("companion").executes(new CommandFeedback.Help("/da companion"))
                .then(Commands.literal("list").executes(c -> list(c.getSource(), null))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .executes(c -> list(c.getSource(), StringArgumentType.getString(c, "player")))))
                .then(Commands.literal("clear").executes(new CommandFeedback.Usage("/da companion clear"))
                        .then(Commands.argument("id", UuidArgument.uuid()).executes(c -> clear(c.getSource(), UuidArgument.getUuid(c, "id")))))
                .then(Commands.literal("adopt").executes(c -> adoptNear(c.getSource()))
                        .then(Commands.argument("id", UuidArgument.uuid()).executes(c -> adoptId(c.getSource(), UuidArgument.getUuid(c, "id")))));
    }

    // ---- list ----

    /** The player's id: a UUID typed out, an online player's, or one the server has seen; null when unknown. */
    static @Nullable UUID playerId(MinecraftServer server, String name) {
        try {
            return UUID.fromString(name);
        } catch (IllegalArgumentException notAnId) {
            ServerPlayer p = server.getPlayerList().getPlayerByName(name);
            if (p != null) return p.getUUID();
            return server.services().nameToIdCache().get(name).map(net.minecraft.server.players.NameAndId::id).orElse(null);
        }
    }

    static String playerName(MinecraftServer server, @Nullable UUID id) {
        if (id == null) return "-";
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        if (p != null) return p.getName().getString();
        return server.services().nameToIdCache().get(id).map(net.minecraft.server.players.NameAndId::name).orElse(id.toString().substring(0, 8));
    }

    static int list(CommandSourceStack src, @Nullable String player) {
        MinecraftServer server = src.getServer();
        UUID owner = null;
        if (player != null) {
            owner = playerId(server, player);
            if (owner == null) return CommandFeedback.fail(src, K + "unknown_player", player);
        }
        CompanionIds ids = CompanionIds.get(server);
        List<Map.Entry<UUID, CompanionIdRules.Entry>> rows = new ArrayList<>();
        for (var e : ids.entries().entrySet())
            if (owner == null || owner.equals(e.getValue().owner())) rows.add(e);
        if (rows.isEmpty()) {
            if (player == null) CommandFeedback.notice(src, K + "none");
            else CommandFeedback.notice(src, K + "none_of", player);
            return 0;
        }
        rows.sort(Comparator.comparing((Map.Entry<UUID, CompanionIdRules.Entry> e) -> String.valueOf(e.getValue().owner())).thenComparing(e -> e.getKey().toString()));
        CommandFeedback.title(src, K + "title", rows.size());
        for (var e : rows) {
            UUID id = e.getKey();
            CompanionIdRules.Entry en = e.getValue();
            CrystalCompanion loaded = loaded(server, id, null);
            Component state = Component.translatable(K + "state." + en.state().id);
            Component name = loaded != null ? loaded.getDisplayName() : Component.translatable(K + "unnamed");
            Component seen = seen(ids.seenAt(id), en.state());
            String clear = "/da companion clear " + id;
            Component row = Component.translatable(K + "row", name, playerName(server, en.owner()), state, en.gen(), seen, id.toString());
            CommandFeedback.row(src, row.copy().withStyle(s -> s.withClickEvent(new ClickEvent.SuggestCommand(clear))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal(clear)))));
        }
        return rows.size();
    }

    /** "last seen at ..." for a companion out, from the list's "dimension|packed pos"; empty otherwise. */
    private static Component seen(@Nullable String at, CompanionIdRules.State state) {
        if (state != CompanionIdRules.State.ALIVE || at == null || at.indexOf('|') < 0) return Component.empty();
        try {
            BlockPos p = BlockPos.of(Long.parseLong(at.substring(at.indexOf('|') + 1)));
            return Component.translatable(K + "seen", p.getX() + " " + p.getY() + " " + p.getZ(), at.substring(0, at.indexOf('|')));
        } catch (NumberFormatException e) {
            return Component.empty();
        }
    }

    // ---- finding the holders ----

    /**
     * The holders of {@code id} the server can see: creatures out in loaded chunks (not {@code except}), dropped items
     * in loaded chunks, online players' inventories and ender chests, and the holders kept for offline owners.
     *
     * @param newest   the highest generation found, -1 for none
     * @param otherOut a creature with this id (not {@code except} and not an old copy) is out in a loaded chunk
     * @param where    where the newest one is, for the refusal line; null when none was found
     */
    record Found(long newest, boolean otherOut, @Nullable Component where) {}

    static Found find(MinecraftServer server, UUID id, @Nullable CrystalCompanion except) {
        long newest = -1;
        boolean out = false;
        Component where = null;
        for (ServerLevel level : server.getAllLevels()) {
            String dim = level.dimension().identifier().toString();
            for (CrystalCompanion c : level.getEntities(Companions.TYPE.get(), c -> c.isAlive() && c != except && id.equals(c.companionId()))) {
                if (!c.stale()) out = true;
                if (c.gen() > newest) {
                    newest = c.gen();
                    where = Component.translatable(K + "where.out", at(c), dim);
                }
            }
            for (ItemEntity e : level.getEntities(EntityType.ITEM, e -> e.isAlive() && holds(e.getItem(), id))) {
                long g = e.getItem().get(Companions.DATA.get()).gen();
                if (g > newest) {
                    newest = g;
                    where = Component.translatable(K + "where.ground", at(e), dim);
                }
            }
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            long g = Math.max(inContainer(p.getInventory(), id), inContainer(p.getEnderChestInventory(), id));
            if (holds(p.containerMenu.getCarried(), id)) g = Math.max(g, p.containerMenu.getCarried().get(Companions.DATA.get()).gen());
            if (g > newest) {
                newest = g;
                where = Component.translatable(K + "where.player", p.getName().getString());
            }
        }
        for (var e : CompanionIds.get(server).pending().entrySet())
            for (CompanionIds.Pending h : e.getValue())
                if (id.equals(h.data().id()) && h.data().gen() > newest) {
                    newest = h.data().gen();
                    where = Component.translatable(K + "where.void", playerName(server, e.getKey()));
                }
        return new Found(newest, out, where);
    }

    private static boolean holds(ItemStack s, UUID id) {
        CompanionData d = s.isEmpty() ? null : s.get(Companions.DATA.get());
        return d != null && id.equals(d.id());
    }

    private static long inContainer(Container c, UUID id) {
        long g = -1;
        for (int i = 0; i < c.getContainerSize(); i++)
            if (holds(c.getItem(i), id)) g = Math.max(g, c.getItem(i).get(Companions.DATA.get()).gen());
        return g;
    }

    private static String at(Entity e) {
        BlockPos p = e.blockPosition();
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }

    /** The creature with {@code id} out in a loaded chunk (an old copy first when {@code staleFirst}), or null. */
    static @Nullable CrystalCompanion loaded(MinecraftServer server, UUID id, @Nullable Boolean staleFirst) {
        CrystalCompanion any = null;
        for (ServerLevel level : server.getAllLevels())
            for (CrystalCompanion c : level.getEntities(Companions.TYPE.get(), c -> c.isAlive() && id.equals(c.companionId()))) {
                if (staleFirst == null || c.stale() == staleFirst) return c;
                any = c;
            }
        return any;
    }

    // ---- clear ----

    static int clear(CommandSourceStack src, UUID id) {
        MinecraftServer server = src.getServer();
        CompanionIds ids = CompanionIds.get(server);
        CompanionIdRules.Entry e = ids.entry(id);
        Found f = find(server, id, null);
        return switch (CompanionIdRules.mayClear(e, f.newest())) {
            case NOT_LISTED -> CommandFeedback.fail(src, K + "not_listed", id.toString());
            case ALREADY_CLEARED -> {
                CommandFeedback.notice(src, K + "already_cleared", id.toString());
                yield 0;
            }
            case HOLDER_EXISTS -> CommandFeedback.fail(src, K + "holder_exists", id.toString(), f.where() == null ? Component.empty() : f.where());
            default -> {
                ids.clear(id);
                DraconicAscension.LOG.info("Crystal Companion {} (owner {}): id cleared by {} (/da companion clear)", id, playerName(server, e.owner()), src.getTextName());
                yield CommandFeedback.done(src, true, K + "cleared", id.toString());
            }
        };
    }

    // ---- adopt ----

    static int adoptNear(CommandSourceStack src) {
        Entity who = src.getEntity();
        if (!(who instanceof ServerPlayer p)) return CommandFeedback.fail(src, K + "adopt_needs_player");
        CrystalCompanion c = lookedAt(p);
        if (c == null) return CommandFeedback.fail(src, K + "adopt_none_near", (int) ADOPT_REACH);
        return adopt(src, c);
    }

    static int adoptId(CommandSourceStack src, UUID id) {
        CrystalCompanion c = loaded(src.getServer(), id, true);
        if (c == null) return CommandFeedback.fail(src, K + "adopt_not_loaded", id.toString());
        return adopt(src, c);
    }

    /** The companion {@code p} looks at within {@link #ADOPT_REACH} blocks, else the nearest one, else null. */
    static @Nullable CrystalCompanion lookedAt(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getViewVector(1F);
        List<CrystalCompanion> near = p.level().getEntities(Companions.TYPE.get(), new AABB(p.blockPosition()).inflate(ADOPT_REACH),
                c -> c.isAlive() && c.distanceTo(p) <= ADOPT_REACH);
        CrystalCompanion best = null;
        double bestScore = Double.MAX_VALUE;
        for (CrystalCompanion c : near) {
            boolean hit = c.getBoundingBox().inflate(0.3).clip(eye, eye.add(look.scale(ADOPT_REACH))).isPresent();
            double score = (hit ? 0 : 1000) + c.distanceToSqr(p);
            if (score < bestScore) {
                best = c;
                bestScore = score;
            }
        }
        return best;
    }

    static int adopt(CommandSourceStack src, CrystalCompanion c) {
        MinecraftServer server = src.getServer();
        CompanionIds ids = CompanionIds.get(server);
        UUID id = c.companionId();
        Found f = find(server, id, c);
        return switch (CompanionIdRules.mayAdopt(ids.entry(id), c.stale(), f.otherOut(), f.newest())) {
            case OTHER_OUT -> CommandFeedback.fail(src, K + "adopt_other_out", c.getDisplayName(), f.where() == null ? Component.empty() : f.where());
            case ALREADY_CURRENT -> {
                CommandFeedback.notice(src, K + "adopt_not_needed", c.getDisplayName());
                yield 0;
            }
            case HOLDER_EXISTS -> CommandFeedback.fail(src, K + "adopt_holder_exists", c.getDisplayName(), f.where() == null ? Component.empty() : f.where());
            default -> {
                UUID owner = c.getOwnerReference() == null ? null : c.getOwnerReference().getUUID();
                long gen = ids.move(c.toData(0F), CompanionIdRules.State.ALIVE, owner);
                c.adopted(gen);
                if (c.level() instanceof ServerLevel sl) ids.seen(id, sl, c.blockPosition());
                DraconicAscension.LOG.info("Crystal Companion {} (owner {}): old copy adopted by {} (/da companion adopt)", id, playerName(server, owner), src.getTextName());
                yield CommandFeedback.done(src, true, K + "adopted", c.getDisplayName(), at(c));
            }
        };
    }
}
