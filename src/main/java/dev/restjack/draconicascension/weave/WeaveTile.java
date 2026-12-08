package dev.restjack.draconicascension.weave;

import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IChangeListener;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.IRedstoneEmitter;
import com.brandon3055.brandonscore.lib.ITilePlaceListener;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.gadget.GadgetNet;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.team.TeamAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Weave Relay / Weave I/O block entity (#80). Both keep Weave links (both ends list each other); the I/O also holds
 * cards (items, settings on the item) and remote targets. Redstone: In cards put their target's power on a colour,
 * {@link WeaveNet#recompute} takes the strongest per colour across the network, Out cards give it to their side.
 * Remote targets are In only in part 1 (powering a block the crystal doesn't touch needs a decision, see the job plan).
 */
public class WeaveTile extends TileBCore implements IInteractTile, ITilePlaceListener, IRedstoneEmitter, IChangeListener,
        GadgetNet.Screen, dev.restjack.draconicascension.team.Owned {
    private static final int NAME_MAX = 32;
    private final int tier;
    private final boolean io;

    // saved
    private final List<BlockPos> links = new ArrayList<>();
    private final List<BlockPos> remotes = new ArrayList<>();
    private final List<Slot> slots = new ArrayList<>();
    private String name = "";
    private final String[] chanNames = new String[WeaveLogic.COLOURS];
    private UUID owner;
    private String ownerName = "";
    private boolean locked;
    private int cmpColour = DyeColor.RED.getId();

    // runtime (channels and lit also go to the client for the renderer)
    private int[] channels = new int[WeaveLogic.COLOURS];
    private final int[] sideOut = new int[6];
    private boolean dirty = true;
    private long nextWake = -1;
    private int lastCmp = -1, netSize = 1;

    /** One card in an I/O slot. */
    static final class Slot {
        ItemStack stack;
        WeaveCard.Settings s;
        final RedstoneChannels.State st = new RedstoneChannels.State();
        int reading;
        boolean broken;

        Slot(ItemStack stack) {
            this.stack = stack;
            this.s = WeaveCard.settings(stack);
        }
    }

    public WeaveTile(BlockPos pos, BlockState state) {
        super(Weave.TILE.get(), pos, state);
        tier = state.getBlock() instanceof WeaveBlock b ? b.tier : 0;
        io = state.getBlock() instanceof WeaveBlock b && b.io;
        Arrays.fill(chanNames, "");
    }

    public int tier() { return tier; }
    public boolean io() { return io; }
    public List<BlockPos> links() { return links; }
    public List<BlockPos> remotes() { return remotes; }
    public int[] channels() { return channels; }
    public String networkName() { return name; }
    public String channelName(int dye) { return chanNames[dye]; }
    public int cardCount() { return slots.size(); }
    public int netSize() { return netSize; }

    private WeaveLogic.Tuning tuning() {
        return WeaveConfig.tuning();
    }

    /** Recompute the network on this crystal's next tick (neighbour, remote target, card or link change). */
    public void markDirty() {
        dirty = true;
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel)) return;
        if (dirty) {
            dirty = false;
            WeaveNet.recompute(this);
        } else if (nextWake >= 0 && level.getGameTime() >= nextWake) {
            runTimers(level.getGameTime());
        }
    }

    @Override
    public void onNeighborChange(BlockPos neighbor) {
        if (io) dirty = true;
    }

    /** Puts this I/O's In card readings on their colours (strongest wins). */
    void offerIns(int[] ch) {
        for (Slot sl : slots) {
            if (sl.s.out()) continue;
            sl.reading = readIn(sl);
            RedstoneChannels.offer(ch, sl.s.colour(), RedstoneChannels.in(sl.reading, sl.s.invert()));
        }
    }

    /** The network's colours, worked out by {@link WeaveNet#recompute}. */
    void apply(int[] ch, long now, int size) {
        boolean visual = lit(channels) != lit(ch);
        channels = ch.clone();
        netSize = size;
        int limit = tuning().clockLimit();
        for (Slot sl : slots) {
            if (!sl.s.out()) continue;
            RedstoneChannels.feed(sl.s.outSettings(), sl.st, ch[sl.s.colour()], now, limit);
        }
        refresh(now);
        if (visual) updateBlock();
    }

    private void runTimers(long now) {
        int limit = tuning().clockLimit();
        for (Slot sl : slots) {
            if (!sl.s.out()) continue;
            RedstoneChannels.tick(sl.s.outSettings(), sl.st, now);
            RedstoneChannels.feed(sl.s.outSettings(), sl.st, channels[sl.s.colour()], now, limit); // a held card catches up
        }
        refresh(now);
    }

    /** New side outputs, the comparator, and the next timer wake-up. */
    private void refresh(long now) {
        int[] side = new int[6];
        long wake = -1;
        for (Slot sl : slots) {
            if (!sl.s.out()) continue;
            // Remote targets are In only (#80 part 1). A later Weave Pin at the target would take remote Out here.
            if (!sl.s.remote() && sl.s.target() < 6) side[sl.s.target()] = Math.max(side[sl.s.target()], sl.st.output);
            long w = sl.st.nextWake();
            if (w >= 0 && (wake < 0 || w < wake)) wake = w;
        }
        nextWake = wake;
        if (!Arrays.equals(side, sideOut)) {
            System.arraycopy(side, 0, sideOut, 0, 6);
            Block block = getBlockState().getBlock();
            level.updateNeighborsAt(worldPosition, block);
            for (Direction d : Direction.values()) level.updateNeighborsAt(worldPosition.relative(d), block); // strong power reaches one block further
            setChanged();
        }
        int c = comparator();
        if (c != lastCmp) {
            lastCmp = c;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    /** Colours that are on (strength above 0), as a bit mask; what the jewels and the gem show. */
    private static int lit(int[] ch) {
        int m = 0;
        for (int i = 0; i < ch.length; i++) if (ch[i] > 0) m |= 1 << i;
        return m;
    }

    public int litMask() {
        return lit(channels);
    }

    /** Colours this I/O has a card on, as a bit mask (its jewels light only for these). */
    public int cardMask() {
        int m = 0;
        for (Slot sl : slots) m |= 1 << sl.s.colour();
        return m;
    }

    // ------------------------------------------------------------------ reading targets

    private int readIn(Slot sl) {
        sl.broken = false;
        int tg = sl.s.target();
        if (tg < 6) return readSide(Direction.values()[tg]);
        int i = tg - 6;
        if (i >= remotes.size()) {
            sl.broken = true;
            return 0;
        }
        BlockPos p = remotes.get(i);
        if (!level.isLoaded(p)) return 0;
        BlockState s = level.getBlockState(p);
        if (s.isAir()) {
            sl.broken = true;
            return 0;
        }
        int best = level.getBestNeighborSignal(p);
        for (Direction d : Direction.values()) best = Math.max(best, s.getSignal(level, p, d));
        return Math.min(15, best);
    }

    /** The power coming into this I/O from side {@code d}, leaving out its own output (no latch through a block). */
    private int readSide(Direction d) {
        BlockPos np = worldPosition.relative(d);
        if (!level.isLoaded(np)) return 0;
        BlockState ns = level.getBlockState(np);
        if (ns.isRedstoneConductor(level, np)) {
            int best = 0;
            for (Direction e : Direction.values())
                if (e != d.getOpposite()) best = Math.max(best, level.getDirectSignal(np.relative(e), e));
            return best;
        }
        return ns.getSignal(level, np, d);
    }

    @Override
    public int getWeakPower(BlockState state, Direction side) {
        return sideOut[side.getOpposite().ordinal()];
    }

    @Override
    public int getStrongPower(BlockState state, Direction side) {
        return sideOut[side.getOpposite().ordinal()];
    }

    public int sideOutput(Direction d) {
        return sideOut[d.ordinal()];
    }

    /** Comparator (#7): the picked colour's strength on the network. */
    public int comparator() {
        return io ? channels[cmpColour] : 0;
    }

    // ------------------------------------------------------------------ links and remote targets (Crystal Binder)

    boolean mayEdit(ServerPlayer p) {
        if (locked && !p.getUUID().equals(owner) && !TeamAccess.isOp(p)) return false;
        return TeamAccess.mayEdit(owner, p);
    }

    private void tell(ServerPlayer p, String key, ChatFormatting colour, Object... args) {
        p.sendOverlayMessage(Component.translatable("msg.draconicascension.weave." + key, args).withStyle(colour));
    }

    /** Binder: link this crystal to {@code other}, or unlink them if linked. */
    void toggleLink(WeaveTile other, ServerPlayer p) {
        if (!mayEdit(p) || !other.mayEdit(p)) {
            TeamAccess.tellBlocked(p, mayEdit(p) ? other.ownerName : ownerName);
            return;
        }
        if (other == this) {
            tell(p, "self", ChatFormatting.RED);
            return;
        }
        if (links.contains(other.worldPosition)) {
            unlink(other.worldPosition);
            other.unlink(worldPosition);
            tell(p, "unlinked", ChatFormatting.YELLOW);
            sound(SoundEvents.AMETHYST_BLOCK_HIT);
            return;
        }
        WeaveLogic.Tuning u = tuning();
        if (links.size() >= u.links()[tier] || other.links.size() >= u.links()[other.tier]) {
            tell(p, "links_full", ChatFormatting.RED);
            return;
        }
        if (!WeaveLogic.linkInRange(u, tier, other.tier, worldPosition.distSqr(other.worldPosition))) {
            tell(p, "too_far", ChatFormatting.RED, Math.min(u.range()[tier], u.range()[other.tier]));
            return;
        }
        // one name for the whole Weave: a network without a name takes the other one's
        if (other.name.isEmpty() && !name.isEmpty()) for (WeaveTile t : WeaveNet.collect(other)) t.copyNames(this);
        else if (name.isEmpty() && !other.name.isEmpty()) for (WeaveTile t : WeaveNet.collect(this)) t.copyNames(other);
        links.add(other.worldPosition.immutable());
        other.links.add(worldPosition.immutable());
        changed();
        other.changed();
        tell(p, "linked", ChatFormatting.GREEN, other.worldPosition.toShortString());
        sound(SoundEvents.AMETHYST_BLOCK_CHIME);
    }

    private void unlink(BlockPos p) {
        if (links.remove(p)) changed();
    }

    /** Binder on any other block: add it as a remote target of this I/O, or remove it. */
    void toggleRemote(BlockPos target, ServerPlayer p) {
        if (!io) {
            tell(p, "relay_no_targets", ChatFormatting.RED);
            return;
        }
        if (!mayEdit(p)) {
            TeamAccess.tellBlocked(p, ownerName);
            return;
        }
        int i = remotes.indexOf(target);
        if (i >= 0) {
            removeRemote(i);
            tell(p, "remote_removed", ChatFormatting.YELLOW, target.toShortString());
            sound(SoundEvents.AMETHYST_BLOCK_HIT);
            return;
        }
        WeaveLogic.Tuning u = tuning();
        if (remotes.size() >= u.remotes()[tier]) {
            tell(p, "remotes_full", ChatFormatting.RED, u.remotes()[tier]);
            return;
        }
        if (!WeaveLogic.remoteInRange(u, tier, worldPosition.distSqr(target))) {
            tell(p, "too_far", ChatFormatting.RED, u.remoteRange()[tier]);
            return;
        }
        remotes.add(target.immutable());
        WeaveNet.watch(level, target, worldPosition);
        changed();
        tell(p, "remote_added", ChatFormatting.GREEN, remotes.size(), target.toShortString());
        sound(SoundEvents.AMETHYST_BLOCK_CHIME);
    }

    /** Removes remote target i; cards on it lose their target (marked broken), cards on later ones move down. */
    private void removeRemote(int i) {
        BlockPos gone = remotes.remove(i);
        WeaveNet.unwatch(level, gone, worldPosition);
        for (Slot sl : slots) {
            int r = sl.s.target() - 6;
            if (r == i) setCard(sl, sl.s.with(Direction.DOWN.ordinal(), sl.s.out(), sl.s.colour()));
            else if (r > i) setCard(sl, sl.s.with(sl.s.target() - 1, sl.s.out(), sl.s.colour()));
        }
        changed();
    }

    private void sound(net.minecraft.sounds.SoundEvent e) {
        level.playSound(null, worldPosition, e, SoundSource.BLOCKS, 0.5F, 1.4F);
    }

    private void copyNames(WeaveTile from) {
        name = from.name;
        System.arraycopy(from.chanNames, 0, chanNames, 0, chanNames.length);
        setChanged();
    }

    private void changed() {
        dirty = true;
        setChanged();
        updateBlock();
    }

    // ------------------------------------------------------------------ cards

    /** Right-click with a card: into the first free slot, aimed at the clicked side. */
    boolean insert(ItemStack held, Direction face, ServerPlayer p) {
        if (!io || !(held.getItem() instanceof WeaveCard)) return false;
        if (!mayEdit(p)) {
            TeamAccess.tellBlocked(p, ownerName);
            return true;
        }
        if (slots.size() >= tuning().slots()[tier]) {
            tell(p, "slots_full", ChatFormatting.RED, tuning().slots()[tier]);
            return true;
        }
        ItemStack one = held.split(1);
        Slot sl = new Slot(one);
        if (!WeaveLogic.colourAllowed(tuning(), tier, sl.s.colour())) sl.s = sl.s.with(sl.s.target(), sl.s.out(), WeaveLogic.ORDER[0]);
        if (WeaveCard.settings(one).equals(WeaveCard.Settings.DEFAULT)) sl.s = sl.s.with(face.ordinal(), false, sl.s.colour());
        WeaveCard.set(one, sl.s);
        slots.add(sl);
        changed();
        tell(p, "card_in", ChatFormatting.GREEN, slots.size(), WeaveCard.targetName(sl.s.target()));
        sound(SoundEvents.AMETHYST_BLOCK_CHIME);
        return true;
    }

    private void setCard(Slot sl, WeaveCard.Settings s) {
        boolean modeChange = s.out() != sl.s.out() || !s.outSettings().equals(sl.s.outSettings());
        sl.s = s;
        WeaveCard.set(sl.stack, s);
        if (modeChange) {
            int out = sl.st.output;
            sl.st.target = -1; // re-read from the channel with the new rules
            sl.st.pendingAt = sl.st.pulseEnd = -1;
            sl.st.output = s.out() ? out : 0;
        }
        changed();
    }

    // ------------------------------------------------------------------ owner, use, removal

    @Override public UUID accessOwner() { return owner; }
    @Override public String accessOwnerName() { return ownerName; }
    @Override public boolean allowsEdit(ServerPlayer p) { return mayEdit(p); }

    @Override
    public void onTilePlaced(BlockPlaceContext context, BlockState state) {
        if (context.getPlayer() != null) {
            owner = context.getPlayer().getUUID();
            ownerName = context.getPlayer().getGameProfile().name();
        }
    }

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack held = player.getMainHandItem();
        if (held.getItem() instanceof WeaveCard) {
            if (!io) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp) insert(held, hit.getDirection(), sp);
            return InteractionResult.SUCCESS;
        }
        if (level.isClientSide()) Gadgets.openScreen.accept(worldPosition);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) for (BlockPos r : remotes) WeaveNet.watch(level, r, worldPosition);
        dirty = true;
    }

    /** Chunk unload: off the watch list; the linked crystals still loaded recompute without this one (it reads 0). */
    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (!(level instanceof ServerLevel)) return;
        for (BlockPos r : remotes) WeaveNet.unwatch(level, r, worldPosition);
        for (BlockPos p : links)
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof WeaveTile t) t.markDirty();
    }

    /** Broken: links on the other ends go, the cards drop. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel) {
            for (BlockPos r : remotes) WeaveNet.unwatch(level, r, worldPosition);
            for (BlockPos p : links)
                if (level.isLoaded(p) && level.getBlockEntity(p) instanceof WeaveTile t) t.unlink(worldPosition);
            for (Slot sl : slots) Block.popResource(level, worldPosition, sl.stack.copy());
            slots.clear();
        }
        super.preRemoveSideEffects(pos, state);
    }

    // ------------------------------------------------------------------ screen

    @Override
    public JsonObject screenState(ServerPlayer viewer) {
        WeaveLogic.Tuning u = tuning();
        boolean all = TeamAccess.seesAll(owner, viewer);
        JsonObject o = new JsonObject();
        o.addProperty("x", worldPosition.getX());
        o.addProperty("y", worldPosition.getY());
        o.addProperty("z", worldPosition.getZ());
        o.addProperty("t", tier);
        o.addProperty("io", io);
        o.addProperty("edit", mayEdit(viewer));
        o.addProperty("lock", locked);
        o.addProperty("own", viewer.getUUID().equals(owner) || TeamAccess.isOp(viewer));
        o.addProperty("owner", ownerName);
        o.addProperty("all", all);
        o.addProperty("name", all ? name : "");
        o.addProperty("links", links.size());
        o.addProperty("lmax", u.links()[tier]);
        o.addProperty("range", u.range()[tier]);
        o.addProperty("net", netSize);
        o.addProperty("smax", u.slots()[tier]);
        o.addProperty("cols", u.colours()[tier]);
        o.addProperty("rmax", u.remotes()[tier]);
        o.addProperty("rrange", u.remoteRange()[tier]);
        o.addProperty("cmp", cmpColour);
        int brokenLinks = 0;
        for (BlockPos p : links)
            if (level.isLoaded(p) && !(level.getBlockEntity(p) instanceof WeaveTile)) brokenLinks++;
        o.addProperty("blinks", brokenLinks);
        JsonArray rem = new JsonArray();
        for (BlockPos p : remotes) {
            JsonObject r = new JsonObject();
            r.addProperty("p", all ? p.toShortString() : "");
            boolean loaded = level.isLoaded(p);
            r.addProperty("ok", loaded && !level.getBlockState(p).isAir());
            r.addProperty("b", loaded ? level.getBlockState(p).getBlock().getDescriptionId() : "");
            rem.add(r);
        }
        o.add("rem", rem);
        JsonArray cards = new JsonArray();
        for (Slot sl : slots) {
            JsonObject c = new JsonObject();
            WeaveCard.Settings s = sl.s;
            c.addProperty("tg", s.target());
            c.addProperty("out", s.out());
            c.addProperty("c", s.colour());
            c.addProperty("inv", s.invert());
            c.addProperty("th", s.threshold());
            c.addProperty("tog", s.toggle());
            c.addProperty("pu", s.pulse());
            c.addProperty("de", s.delay());
            c.addProperty("v", s.out() ? sl.st.output : sl.reading);
            c.addProperty("held", sl.st.held);
            c.addProperty("broken", sl.broken);
            c.addProperty("rout", s.out() && s.remote());
            cards.add(c);
        }
        o.add("cards", cards);
        JsonArray ch = new JsonArray(), cn = new JsonArray();
        for (int i = 0; i < WeaveLogic.COLOURS; i++) {
            ch.add(channels[i]);
            cn.add(all ? chanNames[i] : "");
        }
        o.add("ch", ch);
        o.add("cn", cn);
        return o;
    }

    private static final Set<String> ACTIONS = Set.of("tg", "mode", "col", "inv", "th", "tog", "pu", "de", "take", "name", "cname", "cmp", "lock", "unlink", "rmrem");

    @Override
    public void action(ServerPlayer player, JsonObject msg) {
        String a = msg.get("a").getAsString();
        if (!ACTIONS.contains(a)) return;
        if (a.equals("lock")) {
            if (player.getUUID().equals(owner) || TeamAccess.isOp(player)) {
                locked = !locked;
                setChanged();
            }
            return;
        }
        if (!mayEdit(player)) return;
        if (owner == null) {
            owner = player.getUUID();
            ownerName = player.getGameProfile().name();
        }
        int d = msg.has("d") && msg.get("d").getAsInt() < 0 ? -1 : 1;
        int i = msg.has("i") ? msg.get("i").getAsInt() : -1;
        boolean big = msg.has("big") && msg.get("big").getAsBoolean();
        WeaveLogic.Tuning u = tuning();
        switch (a) {
            case "name" -> {
                String v = clean(msg);
                for (WeaveTile t : WeaveNet.collect(this)) {
                    t.name = v;
                    t.setChanged();
                }
                return;
            }
            case "cname" -> {
                if (i < 0 || i >= WeaveLogic.COLOURS) return;
                String v = clean(msg);
                for (WeaveTile t : WeaveNet.collect(this)) {
                    t.chanNames[i] = v;
                    t.setChanged();
                }
                return;
            }
            case "cmp" -> {
                cmpColour = WeaveLogic.nextColour(u, tier, cmpColour, d);
                setChanged();
                lastCmp = -1;
                refresh(level.getGameTime());
                return;
            }
            case "unlink" -> {
                if (i < 0 || i >= links.size()) return;
                BlockPos p = links.get(i);
                unlink(p);
                if (level.isLoaded(p) && level.getBlockEntity(p) instanceof WeaveTile t) t.unlink(worldPosition);
                return;
            }
            case "rmrem" -> {
                if (i >= 0 && i < remotes.size()) removeRemote(i);
                return;
            }
            default -> {}
        }
        if (i < 0 || i >= slots.size()) return;
        Slot sl = slots.get(i);
        WeaveCard.Settings s = sl.s;
        int targets = 6 + remotes.size();
        switch (a) {
            case "take" -> {
                slots.remove(i);
                if (!player.getInventory().add(sl.stack)) player.drop(sl.stack, false);
                changed();
                return;
            }
            case "tg" -> s = s.with(Math.floorMod(s.target() + d, targets), s.out(), s.colour());
            case "mode" -> s = s.with(s.target(), !s.out(), s.colour());
            case "col" -> s = s.with(s.target(), s.out(), WeaveLogic.nextColour(u, tier, s.colour(), d));
            case "inv" -> s = new WeaveCard.Settings(s.target(), s.out(), s.colour(), !s.invert(), s.threshold(), s.toggle(), s.pulse(), s.delay());
            case "th" -> s = new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), Math.floorMod(s.threshold() + d, 16), s.toggle(), s.pulse(), s.delay());
            case "tog" -> s = new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), s.threshold(), !s.toggle(), s.pulse(), s.delay());
            case "pu" -> s = new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), s.threshold(), s.toggle(),
                    Math.clamp(s.pulse() + d * (big ? 10 : 1), 0, RedstoneChannels.MAX_PULSE), s.delay());
            case "de" -> s = new WeaveCard.Settings(s.target(), s.out(), s.colour(), s.invert(), s.threshold(), s.toggle(), s.pulse(),
                    Math.clamp(s.delay() + d * (big ? 10 : 1), 0, RedstoneChannels.MAX_DELAY));
            default -> {
                return;
            }
        }
        setCard(sl, s);
    }

    private static String clean(JsonObject msg) {
        String v = msg.has("v") ? msg.get("v").getAsString() : "";
        v = v.replaceAll("\\p{Cntrl}", "").strip();
        return v.length() > NAME_MAX ? v.substring(0, NAME_MAX) : v;
    }

    // ------------------------------------------------------------------ save and sync

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        CompoundTag t = new CompoundTag();
        t.putLongArray("links", links.stream().mapToLong(BlockPos::asLong).toArray());
        t.putLongArray("rem", remotes.stream().mapToLong(BlockPos::asLong).toArray());
        t.putIntArray("ch", channels);
        t.putIntArray("side", sideOut);
        t.putString("name", name);
        ListTag names = new ListTag();
        for (String n : chanNames) names.add(StringTag.valueOf(n));
        t.put("cn", names);
        if (owner != null) t.putString("own", owner.toString());
        t.putString("ownn", ownerName);
        t.putBoolean("lock", locked);
        t.putInt("cmp", cmpColour);
        ListTag cards = new ListTag();
        for (Slot sl : slots) {
            CompoundTag c = new CompoundTag();
            c.put("s", sl.s.save());
            c.putString("item", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(sl.stack.getItem()).toString());
            RedstoneChannels.State st = sl.st;
            c.putIntArray("st", new int[]{st.output, st.target, st.lastLevel, st.toggled ? 1 : 0, st.pendingValue});
            c.putLongArray("tm", new long[]{st.pendingAt, st.pulseEnd});
            cards.add(c);
        }
        t.put("cards", cards);
        tag.put("weave", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("weave").ifPresent(t -> {
            links.clear();
            t.getLongArray("links").ifPresent(a -> { for (long l : a) links.add(BlockPos.of(l)); });
            remotes.clear();
            t.getLongArray("rem").ifPresent(a -> { for (long l : a) remotes.add(BlockPos.of(l)); });
            t.getIntArray("ch").filter(a -> a.length == WeaveLogic.COLOURS).ifPresent(a -> channels = a.clone());
            t.getIntArray("side").filter(a -> a.length == 6).ifPresent(a -> System.arraycopy(a, 0, sideOut, 0, 6));
            name = t.getStringOr("name", "");
            t.getList("cn").ifPresent(l -> { for (int i = 0; i < Math.min(l.size(), chanNames.length); i++) chanNames[i] = l.getStringOr(i, ""); });
            UUID o = parse(t.getStringOr("own", ""));
            if (o != null) owner = o;
            ownerName = t.getStringOr("ownn", ownerName);
            locked = t.getBooleanOr("lock", false);
            cmpColour = Math.clamp(t.getIntOr("cmp", cmpColour), 0, 15);
            slots.clear();
            t.getList("cards").ifPresent(l -> {
                for (int i = 0; i < l.size(); i++) {
                    CompoundTag c = l.getCompoundOrEmpty(i);
                    var id = net.minecraft.resources.Identifier.tryParse(c.getStringOr("item", ""));
                    var item = id == null ? null : net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id);
                    ItemStack stack = item instanceof WeaveCard ? new ItemStack(item) : new ItemStack(Weave.REDSTONE_CARD.get());
                    WeaveCard.set(stack, WeaveCard.Settings.load(c.getCompoundOrEmpty("s")));
                    Slot sl = new Slot(stack);
                    int[] st = c.getIntArray("st").orElse(new int[0]);
                    if (st.length == 5) {
                        sl.st.output = Math.clamp(st[0], 0, 15);
                        sl.st.target = st[1];
                        sl.st.lastLevel = st[2];
                        sl.st.toggled = st[3] != 0;
                        sl.st.pendingValue = st[4];
                    }
                    long[] tm = c.getLongArray("tm").orElse(new long[0]);
                    if (tm.length == 2) {
                        sl.st.pendingAt = tm[0];
                        sl.st.pulseEnd = tm[1];
                    }
                    slots.add(sl);
                }
            });
        });
        long wake = -1;
        for (Slot sl : slots) {
            long w = sl.st.nextWake();
            if (w >= 0 && (wake < 0 || w < wake)) wake = w;
        }
        nextWake = wake;
    }

    @Nullable
    private static UUID parse(String s) {
        try {
            return s.isEmpty() ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ for GameTests, Jade and computers

    /** The card in slot i's settings and its current value (In: the reading, Out: the output). */
    public WeaveCard.Settings card(int i) {
        return slots.get(i).s;
    }

    public int cardValue(int i) {
        Slot sl = slots.get(i);
        return sl.s.out() ? sl.st.output : sl.reading;
    }

    public boolean cardHeld(int i) {
        return slots.get(i).st.held;
    }

    public boolean cardBroken(int i) {
        return slots.get(i).broken;
    }

    public boolean seesAll(ServerPlayer p) {
        return TeamAccess.seesAll(owner, p);
    }

    public String ownerName() {
        return ownerName;
    }

    /** Test hook: put a card in without a player (as the right-click does). */
    public void insertForTest(WeaveCard.Settings s) {
        ItemStack stack = new ItemStack(Weave.REDSTONE_CARD.get());
        WeaveCard.set(stack, s);
        slots.add(new Slot(stack));
        changed();
    }

    /** Test hook: link two crystals without a binder (no range check). */
    public void linkForTest(WeaveTile other) {
        links.add(other.worldPosition.immutable());
        other.links.add(worldPosition.immutable());
        changed();
        other.changed();
    }

    /** Test hook: add a remote target without a binder. */
    public void remoteForTest(BlockPos target) {
        remotes.add(target.immutable());
        WeaveNet.watch(level, target, worldPosition);
        changed();
    }
}
