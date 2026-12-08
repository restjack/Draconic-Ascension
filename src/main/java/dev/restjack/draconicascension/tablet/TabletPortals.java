package dev.restjack.draconicascension.tablet;

import dev.restjack.draconicascension.pedestal.PedestalConfig;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.pedestal.PedestalPoint;
import dev.restjack.draconicascension.pedestal.PedestalPortalBlock;
import dev.restjack.draconicascension.pedestal.PedestalPortalTile;
import dev.restjack.draconicascension.pedestal.PortalPane;
import dev.restjack.draconicascension.pedestal.PedestalTickets;
import dev.restjack.draconicascension.pedestal.PedestalTravel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Every open tablet portal (job 07), server side. A tablet portal is the pedestal's own portal block
 * ({@code dislocator_pedestal_portal}, cells of kind {@link PedestalPortalTile#TABLET}), standing in front of the
 * player, with the pedestal's life: it rises row by row (never replacing a non-air block), stays a dark "loading" pane
 * until the far side is loaded, allowed and has a safe landing, then opens for a while and sinks back.
 * <p>
 * <b>Payment:</b> the OP is taken from the tablet when the far side is ready (the tablet is looked for on the opener:
 * hands, charm slot, inventory), so a portal that fails costs nothing and needs no refund. The 15 s cooldown starts
 * when you ask and is cleared when the opening fails. Portals are not saved: they close on a restart (their cells
 * remove themselves), when the opener logs out, or when their chunk unloads.
 * <p>
 * Only the opener walks through a normal portal; a party portal also lets their team through. Mobs never go through on
 * their own; pets and leashed mobs go with their player (the tablet's Pets setting, under the server's bringPets).
 */
public final class TabletPortals {
    private TabletPortals() {}

    public static final int LOADING = 0, OPEN = 1, CLOSING = 2;
    private static final int RISE_TICKS = 4, SINK_TICKS = 3;

    /** One open tablet portal. */
    public static final class TPortal {
        public final int id;
        public final UUID opener, tablet;
        public final int kind;
        public final boolean party;
        /** The tablet point it goes to (null for Back and a pedestal home); kept for job 08's pictures. */
        @Nullable public final UUID pointId;
        public final String name;
        final ServerLevel origin;
        final List<BlockPos> cells = new ArrayList<>();
        final Set<BlockPos> placed = new HashSet<>();
        final int width;
        /** Job 14: the pane (world coordinates, facing the opener), the lead cell that draws it, and the tablet's tier colour. */
        final PortalPane pane;
        final BlockPos lead;
        final int tier;
        final ServerLevel dest;
        final double x, y, z;
        final float yaw, pitch;
        final long cost;
        final boolean pets;
        BlockPos landing;
        int state = LOADING, age, left, risen, sinkTimer;
        UUID ticket;
        int chunkX, chunkZ;

        TPortal(int id, UUID opener, UUID tablet, int kind, PedestalPoint p, String name, ServerLevel origin, TabletLogic.Placement at,
                BlockPos feet, Direction facing, int tier, ServerLevel dest, long cost, boolean pets) {
            this.id = id;
            this.opener = opener;
            this.tablet = tablet;
            this.kind = kind;
            this.party = kind == TabletLogic.PARTY;
            this.pointId = kind == TabletLogic.NORMAL || kind == TabletLogic.PARTY || (kind == TabletLogic.RECALL && p.pedestal == null) ? p.id : null;
            this.name = name;
            this.origin = origin;
            for (int[] c : at.cells()) cells.add(feet.offset(c[0], c[1], c[2]));
            this.width = at.width();
            int[][] bottom = new int[width][];
            for (int i = 0; i < width; i++) bottom[i] = new int[]{at.cells()[i][0], at.cells()[i][2]};
            PortalPane local = PortalPane.tablet(facing.getStepX(), facing.getStepZ(), bottom, Math.max(1, at.cells().length / Math.max(1, width)));
            this.pane = new PortalPane(feet.getX() + local.cx(), feet.getZ() + local.cz(), local.yaw(), local.widthPx(), local.rows());
            this.lead = cells.get(PortalPane.leadIndex(width));
            this.tier = Math.clamp(tier, 0, 3);
            this.dest = dest;
            this.x = p.x;
            this.y = p.y;
            this.z = p.z;
            this.yaw = p.yaw;
            this.pitch = p.pitch;
            this.cost = cost;
            this.pets = pets;
        }

        public int left() {
            return Math.max(0, left);
        }
    }

    private static final List<TPortal> OPEN_LIST = new ArrayList<>();
    private static int nextId;
    /** Player -> server tick (overworld game time) when their cooldown ends. In memory: portals close on a restart anyway. */
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();
    private static final Map<UUID, Long> REFUSED = new HashMap<>();
    private static final List<Entity> QUEUE = new ArrayList<>();
    private static final List<Integer> QUEUE_IDS = new ArrayList<>();

    static PedestalLogic.Tuning pedestal() {
        return PedestalConfig.tuning();
    }

    static TabletLogic.Tuning tuning() {
        return PedestalConfig.tablet();
    }

    // ------------------------------------------------------------------ queries

    @Nullable
    static TPortal byId(int id) {
        for (TPortal o : OPEN_LIST) if (o.id == id) return o;
        return null;
    }

    /** A portal cell asks whether it still belongs to an open tablet portal. */
    public static boolean holds(int id, BlockPos pos) {
        TPortal o = byId(id);
        return o != null && o.placed.contains(pos);
    }

    /** This player's portals (not the ones sinking away). */
    public static List<TPortal> of(UUID player) {
        List<TPortal> out = new ArrayList<>();
        for (TPortal o : OPEN_LIST) if (o.opener.equals(player) && o.state != CLOSING) out.add(o);
        return out;
    }

    /** Ticks of cooldown left for this player. */
    public static long cooldownLeft(MinecraftServer server, UUID player) {
        Long until = COOLDOWN.get(player);
        if (until == null) return 0;
        long left = until - server.overworld().getGameTime();
        if (left <= 0) {
            COOLDOWN.remove(player);
            return 0;
        }
        return left;
    }

    // ------------------------------------------------------------------ opening

    /**
     * Opens a portal in front of {@code sp} to {@code target}. {@code active}: the target is a ticked point (only
     * matters for points and party portals). Returns an error key, or null when the portal starts rising.
     */
    public static String open(ServerPlayer sp, TabletInfo tablet, int kind, PedestalPoint target, boolean active, String name) {
        MinecraftServer server = sp.level().getServer();
        TabletLogic.Tuning t = tuning();
        PedestalLogic.Tuning pt = pedestal();
        if (!t.enabled()) return "disabled";
        ServerLevel here = sp.level();
        ServerLevel dest = PedestalTravel.level(server, target.dim);
        if (dest == null) return "no_dim";
        boolean cross = dest != here;
        boolean party = kind == TabletLogic.PARTY;
        long cost = cost(sp, target, party);
        String why = TabletLogic.why(t, tablet.tier(), kind, active, cross, cooldownLeft(server, sp.getUUID()), of(sp.getUUID()).size(),
                tablet.stored(), cost);
        if (why != null) return why;
        BlockPos dst = PedestalTravel.block(target);
        if (dest.isOutsideBuildHeight(dst)) return "no_landing";
        // claims are known while unloaded; wards are checked once the far side is loaded
        if (PedestalTravel.blocked(dest, dst, sp.getUUID(), pt.respectFtbClaims(), false)) return "blocked";
        Direction f = sp.getDirection();
        BlockPos feet = sp.blockPosition();
        TabletLogic.Placement at = null;
        for (TabletLogic.Placement c : TabletLogic.placements(f.getStepX(), f.getStepZ(), t.portalDistance(),
                party ? t.partyWidth() : t.portalWidth(), party ? t.partyHeight() : t.portalHeight())) {
            if (free(here, feet, c)) {
                at = c;
                break;
            }
        }
        if (at == null) return party ? "no_room_party" : "no_room";
        String cap = PedestalTickets.capWhy(sp.getUUID(), pt.ticketRadius()); // audit M7: the same chunk caps as pedestals
        if (cap != null) return cap;
        TPortal o = new TPortal(++nextId == 0 ? ++nextId : nextId, sp.getUUID(), tablet.id(), kind, target, name, here, at, feet, f, tablet.tier(), dest, cost,
                tablet.pets());
        o.ticket = UUID.randomUUID();
        o.chunkX = dst.getX() >> 4;
        o.chunkZ = dst.getZ() >> 4;
        PedestalTickets.hold(dest, o.ticket, sp.getUUID(), o.chunkX, o.chunkZ, pt.ticketRadius());
        OPEN_LIST.add(o);
        COOLDOWN.put(sp.getUUID(), server.overworld().getGameTime() + Math.max(0, t.cooldownTicks()));
        return null;
    }

    /** What {@link #open} needs to know about the tablet: its id, tier, charge and Pets setting. */
    public record TabletInfo(UUID id, int tier, long stored, boolean pets) {}

    /** OP to open a portal from where the player stands to this point. */
    public static long cost(ServerPlayer sp, PedestalPoint p, boolean party) {
        boolean cross = !p.dim.equals(sp.level().dimension().identifier().toString());
        long d = PedestalLogic.distance(sp.getX(), sp.getY(), sp.getZ(), p.x, p.y, p.z);
        return TabletLogic.cost(pedestal(), tuning(), d, cross, party);
    }

    /** Every cell loaded, inside the build height, air, and not taken by another tablet portal that is still rising. */
    private static boolean free(ServerLevel level, BlockPos feet, TabletLogic.Placement c) {
        for (int[] d : c.cells()) {
            BlockPos p = feet.offset(d[0], d[1], d[2]);
            if (level.isOutsideBuildHeight(p) || !level.isLoaded(p) || !level.getBlockState(p).isAir()) return false;
            for (TPortal o : OPEN_LIST) if (o.origin == level && o.cells.contains(p)) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ closing

    public static boolean close(UUID player, int id) {
        TPortal o = byId(id);
        if (o == null || !o.opener.equals(player) || o.state == CLOSING) return false;
        close(o, null);
        return true;
    }

    public static int closeAllOf(UUID player) {
        int n = 0;
        for (TPortal o : new ArrayList<>(OPEN_LIST)) {
            if (o.opener.equals(player) && o.state != CLOSING) {
                close(o, null);
                n++;
            }
        }
        return n;
    }

    private static void close(TPortal o, @Nullable String why) {
        if (o.state == CLOSING) return;
        o.state = CLOSING;
        o.sinkTimer = 0;
        if (o.origin.isLoaded(o.lead) && o.origin.getBlockEntity(o.lead) instanceof PedestalPortalTile lt) lt.closing(o.origin.getGameTime());
        release(o, pedestal().ticketLinger());
        if (why != null) tell(o.dest.getServer(), o.opener, why, true);
    }

    private static void release(TPortal o, int linger) {
        if (o.ticket != null) PedestalTickets.release(o.dest, o.ticket, o.chunkX, o.chunkZ, pedestal().ticketRadius(), linger);
        o.ticket = null;
    }

    /** A failed opening: nothing was paid, so the cooldown is cleared too. */
    private static void fail(TPortal o, String key) {
        COOLDOWN.remove(o.opener);
        close(o, key);
    }

    static void tell(MinecraftServer server, UUID player, String key, boolean bad) {
        ServerPlayer p = server.getPlayerList().getPlayer(player);
        if (p != null) p.sendOverlayMessage(Component.translatable("msg.draconicascension.dislocator_tablet." + key)
                .withStyle(bad ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE));
    }

    // ------------------------------------------------------------------ tick

    /** Server tick: every portal's life, then whoever stepped in. */
    public static void tick(MinecraftServer server) {
        if (OPEN_LIST.isEmpty() && QUEUE.isEmpty()) return;
        PedestalLogic.Tuning pt = pedestal();
        for (Iterator<TPortal> it = OPEN_LIST.iterator(); it.hasNext(); ) {
            TPortal o = it.next();
            if (!o.origin.isLoaded(o.cells.get(0))) {
                release(o, 0); // its chunk went: drop it; the cells remove themselves once loaded again
                if (o.state == LOADING) COOLDOWN.remove(o.opener);
                it.remove();
                continue;
            }
            if (step(server, o, pt)) it.remove();
        }
        travel(pt);
        if (server.overworld().getGameTime() % 20 == 0) {
            long now = server.overworld().getGameTime();
            REFUSED.values().removeIf(v -> now - v > 200);
        }
    }

    /** One tick of a portal. True when it is gone. */
    private static boolean step(MinecraftServer server, TPortal o, PedestalLogic.Tuning pt) {
        o.age++;
        if (o.state == CLOSING) {
            if (++o.sinkTimer < SINK_TICKS && !o.placed.isEmpty()) return false;
            o.sinkTimer = 0;
            return !sinkRow(o);
        }
        rise(o);
        if (o.risen > 0 && o.origin.isLoaded(o.lead) && !(o.origin.getBlockState(o.lead).getBlock() instanceof PedestalPortalBlock)) {
            close(o, null); // job 14: only the lead draws, so a portal whose lead cell went closes
            return false;
        }
        if (o.state == LOADING) {
            if (o.age > pt.loadTimeout()) {
                fail(o, "timeout");
                return false;
            }
            BlockPos target = BlockPos.containing(o.x, o.y + 1e-6, o.z);
            if (!PedestalTravel.loaded(o.dest, target)) return false;
            if (PedestalTravel.blocked(o.dest, target, o.opener, pt.respectFtbClaims(), pt.respectWards())) {
                fail(o, "blocked");
                return false;
            }
            PedestalPoint p = new PedestalPoint(new UUID(0, 0), "", o.x, o.y, o.z, o.dest.dimension().identifier().toString(), o.yaw, o.pitch);
            o.landing = PedestalTravel.landing(o.dest, p, pt);
            if (o.landing == null) {
                fail(o, "no_landing");
                return false;
            }
            // the far side is ready: pay now, from the tablet the opener carries
            ServerPlayer sp = server.getPlayerList().getPlayer(o.opener);
            TabletService.Held h = sp == null ? null : TabletService.findAnywhere(sp, o.tablet);
            if (h == null) {
                fail(o, "tablet_gone");
                return false;
            }
            if (!TabletEnergy.spend(h.stack(), o.cost)) {
                fail(o, "low_charge");
                return false;
            }
            h.save();
            o.left = TabletLogic.openTicks(tuning(), o.party);
            o.state = OPEN;
            for (BlockPos c : o.placed) {
                var s = o.origin.getBlockState(c);
                if (s.getBlock() instanceof PedestalPortalBlock) o.origin.setBlock(c, s.setValue(PedestalPortalBlock.OPEN, true), 3);
            }
            if (o.origin.getBlockEntity(o.lead) instanceof PedestalPortalTile lt) lt.opened(o.origin.getGameTime());
            tell(server, o.opener, o.party ? "opened_party" : "opened", false);
            return false;
        }
        if (--o.left <= 0) close(o, null);
        return false;
    }

    /** Places the next row of cells (bottom first) every few ticks. Never replaces anything that is not air. */
    private static void rise(TPortal o) {
        int rows = o.cells.size() / Math.max(1, o.width);
        if (o.risen >= rows || o.age < o.risen * RISE_TICKS) return;
        int row = o.risen++;
        for (int i = 0; i < o.width; i++) {
            BlockPos p = o.cells.get(row * o.width + i);
            if (!o.origin.isLoaded(p) || !o.origin.getBlockState(p).isAir()) continue;
            o.origin.setBlock(p, PedestalPortalBlock.state(o.state == OPEN), 3);
            if (o.origin.getBlockEntity(p) instanceof PedestalPortalTile pt) {
                pt.linkTablet(o.id);
                if (p.equals(o.lead)) pt.makeLead(o.pane, o.tier, o.tablet, o.pointId, o.origin.getGameTime());
            }
            o.placed.add(p);
        }
    }

    /** Removes the top row still standing. False when nothing is left. */
    private static boolean sinkRow(TPortal o) {
        if (o.placed.isEmpty()) return false;
        int top = Integer.MIN_VALUE;
        for (BlockPos p : o.placed) top = Math.max(top, p.getY());
        for (BlockPos p : new ArrayList<>(o.placed)) {
            if (p.getY() != top) continue;
            if (o.origin.isLoaded(p) && o.origin.getBlockState(p).getBlock() instanceof PedestalPortalBlock) o.origin.removeBlock(p, false);
            o.placed.remove(p);
        }
        return !o.placed.isEmpty();
    }

    // ------------------------------------------------------------------ going through

    /** An entity is inside one of a tablet portal's open cells (server). Queued; sent on the next server tick. */
    public static void entered(Entity entity, int id) {
        TPortal o = byId(id);
        if (o == null || o.state != OPEN || o.landing == null || !entity.isAlive()) return;
        if (!(entity instanceof ServerPlayer p)) return; // mobs never go on their own; pets go with their player
        if (!o.pane.gate(p.getX(), p.getZ(), p.xo, p.zo, p.getBbWidth() / 2)) return; // job 14: the pane itself, not the cell
        if (p.isSpectator() || QUEUE.contains(p)) return;
        var who = dev.restjack.draconicascension.team.TeamAccess.who(p.level().getServer(), o.opener, p.getUUID()); // #135: the shared check
        boolean ok = who.owner() || o.party && who.member();
        if (!ok) {
            long now = p.level().getGameTime();
            if (now - REFUSED.getOrDefault(p.getUUID(), -100L) > 40) {
                REFUSED.put(p.getUUID(), now);
                p.sendOverlayMessage(Component.translatable("msg.draconicascension.dislocator_tablet." + (o.party ? "not_team" : "not_yours"))
                        .withStyle(ChatFormatting.RED));
            }
            return;
        }
        if (PedestalTravel.coolingDown(p) || p.isOnPortalCooldown()) {
            p.setPortalCooldown();
            return;
        }
        QUEUE.add(p);
        QUEUE_IDS.add(id);
    }

    private static void travel(PedestalLogic.Tuning pt) {
        if (QUEUE.isEmpty()) return;
        List<Entity> q = new ArrayList<>(QUEUE);
        List<Integer> ids = new ArrayList<>(QUEUE_IDS);
        QUEUE.clear();
        QUEUE_IDS.clear();
        for (int i = 0; i < q.size(); i++) {
            Entity en = q.get(i);
            TPortal o = byId(ids.get(i));
            if (o == null || o.state != OPEN || !en.isAlive() || en.level() != o.origin || !(en instanceof ServerPlayer sp)) continue;
            if (!PedestalTravel.loaded(o.dest, o.landing)) continue;
            PedestalTravel.saveBack(sp);
            Entity moved = PedestalTravel.send(sp, o.dest, o.landing, o.yaw, o.pitch, pt, o.pets);
            if (o.pointId != null) {
                TabletService.used(sp.level().getServer(), o.tablet, o.pointId);
                if (moved instanceof ServerPlayer arrived)
                    dev.restjack.draconicascension.picture.PictureNet.arrived(arrived, o.tablet, o.pointId, o.dest.dimension().identifier().toString(), o.x, o.y, o.z);
            }
        }
    }

    public static void clear() {
        OPEN_LIST.clear();
        COOLDOWN.clear();
        REFUSED.clear();
        QUEUE.clear();
        QUEUE_IDS.clear();
    }
}
