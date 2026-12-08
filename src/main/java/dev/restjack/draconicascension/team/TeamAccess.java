package dev.restjack.draconicascension.team;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.rift.RiftTeams;
import dev.restjack.draconicascension.ward.WardFtb;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import dev.restjack.draconicascension.team.TeamRules.Scope;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Issue #14: one access model for every owned DA block. The Rift Vault set the pattern (Public / Team / Personal).
 * <ul>
 *   <li><b>Who is on a team</b> comes from {@link RiftTeams}: FTB Teams when installed, else the vanilla scoreboard
 *   team, else the built-in {@code /rift party} list.</li>
 *   <li><b>Settings</b> ({@link #mayEdit}): the owner, the owner's team, or an operator. A block nobody owns yet (placed
 *   by a machine, a command or an old save) is open, and the first editor claims it.</li>
 *   <li><b>Use</b> ({@link #allows}): a {@link Scope} the owner picks, where the block has one. Ops pass only where the
 *   caller says so (opening a vault or a Celestial Manipulator; not who a charger charges).</li>
 *   <li><b>Looking</b> ({@link #seesAll}): the same people as settings see names and positions; others get counts.</li>
 *   <li><b>One check</b> (issue #135): {@link #who} works out once whether a player is the owner, on the owner's team,
 *   an FTB ally of that team, or an op, as a {@link TeamRules.Who}; every rule above is asked of it. The full list of
 *   blocks and their rules is {@code docs/ui/TEAMS.md}.</li>
 *   <li><b>Messages</b>: one set of lang keys for "you can't", {@code msg.draconicascension.access.*}
 *   ({@link #blocked}).</li>
 * </ul>
 * The pure rules live in {@link TeamRules} (no Minecraft classes), so unit tests need no server. This class names no client code: screens call
 * {@link #blocked} for their own refusal line.
 */
public final class TeamAccess {
    private TeamAccess() {}

    /** The shared scopes; see {@link TeamRules.Scope}. */
    public static Component label(Scope scope) {
        return Component.translatable(scope.key());
    }

    /** Settings rule; see {@link TeamRules#mayEdit}. */
    public static boolean mayEdit(boolean op, @Nullable UUID owner, UUID player, boolean sameTeam) {
        return TeamRules.mayEdit(op, owner, player, sameTeam);
    }

    /** Use rule; see {@link TeamRules#allows}. */
    public static boolean allows(Scope scope, boolean op, boolean isOwner, boolean sameTeam) {
        return TeamRules.allows(scope, op, isOwner, sameTeam);
    }

    // ------------------------------------------------------------------ server side

    /** An operator (permission level 2, the same check as the Rift admin commands). */
    public static boolean isOp(ServerPlayer p) {
        return p.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
    }

    /** The same player, or the same team in {@link RiftTeams}' order (FTB Teams, scoreboard team, /rift party). */
    public static boolean sameTeam(@Nullable MinecraftServer server, @Nullable UUID a, @Nullable UUID b) {
        if (a == null || b == null) return false;
        if (a.equals(b)) return true;
        return server != null && RiftTeams.same(server, a, b);
    }

    public static boolean sameTeam(ServerPlayer p, @Nullable UUID owner) {
        return sameTeam(p.level().getServer(), owner, p.getUUID());
    }

    /**
     * Issue #135: is {@code player} an FTB Teams ally of {@code owner}'s team? Only with FTB Teams installed; a member
     * of the team counts too (FTB ranks members above allies). False without FTB Teams.
     */
    public static boolean ally(@Nullable UUID owner, @Nullable UUID player) {
        if (owner == null || player == null) return false;
        return WardFtb.allied(WardFtb.teamOf(owner), player);
    }

    /** Issue #135: who {@code p} is to {@code owner}, with the op check (the one shared check; see {@link TeamRules.Who}). */
    public static TeamRules.Who who(@Nullable UUID owner, ServerPlayer p) {
        return who(p.level().getServer(), owner, p.getUUID()).withOp(isOp(p));
    }

    /** Issue #135: who {@code player} (who may be offline) is to {@code owner}. Never an op. A null player is a stranger. */
    public static TeamRules.Who who(@Nullable MinecraftServer server, @Nullable UUID owner, @Nullable UUID player) {
        if (owner == null) return TeamRules.Who.nobody(false);
        if (player == null) return new TeamRules.Who(false, false, false, false, false);
        boolean own = owner.equals(player);
        boolean team = own || sameTeam(server, owner, player);
        return new TeamRules.Who(false, own, team, !team && ally(owner, player), false);
    }

    /** May {@code p} change a block owned by {@code owner}? */
    public static boolean mayEdit(@Nullable UUID owner, ServerPlayer p) {
        return who(owner, p).mayEdit();
    }

    /** May {@code p} see a block's names, positions and lists? The same people as {@link #mayEdit}. */
    public static boolean seesAll(@Nullable UUID owner, ServerPlayer p) {
        return mayEdit(owner, p);
    }

    /** Use under {@code scope}. A block with no owner is open to all. */
    public static boolean allows(Scope scope, @Nullable UUID owner, ServerPlayer p, boolean opsPass) {
        return who(owner, p).allows(scope, opsPass);
    }

    /** Use under {@code scope} for a player who may be offline (no op check). A block with no owner is open to all. */
    public static boolean allows(Scope scope, @Nullable MinecraftServer server, @Nullable UUID owner, @Nullable UUID player) {
        if (owner != null && player == null) return false; // nobody to charge: not even a Public block (as before #135)
        return who(server, owner, player).allows(scope, false);
    }

    // ------------------------------------------------------------------ messages (shared, also used by screens)

    public static final String MSG = "msg.draconicascension.access.";

    /** "This belongs to Alex's team." The refusal line for settings (and Team use), in red. */
    public static MutableComponent blocked(@Nullable String ownerName) {
        return Component.translatable(MSG + "team", name(ownerName)).withStyle(ChatFormatting.RED);
    }

    /** "This belongs to Alex." For a Personal block (or an owner-only setting), in red. */
    public static MutableComponent blockedPersonal(@Nullable String ownerName) {
        return Component.translatable(MSG + "personal", name(ownerName)).withStyle(ChatFormatting.RED);
    }

    /** The refusal for a scope: Personal names the owner, anything else names the owner's team. */
    public static MutableComponent blocked(Scope scope, @Nullable String ownerName) {
        return scope == Scope.PERSONAL ? blockedPersonal(ownerName) : blocked(ownerName);
    }

    /** "Only operators can use this." */
    public static MutableComponent opsOnly() {
        return Component.translatable(MSG + "ops").withStyle(ChatFormatting.RED);
    }

    /** Sends {@link #blocked} on the action bar. */
    public static void tellBlocked(ServerPlayer p, @Nullable String ownerName) {
        Feedback.bar(p, blocked(ownerName));
    }

    private static Object name(@Nullable String ownerName) {
        return ownerName == null || ownerName.isBlank() ? Component.translatable(MSG + "someone") : ownerName;
    }
}
