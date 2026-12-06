package dev.restjack.draconicascension.sensor;

import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.IRedstoneEmitter;
import com.brandon3055.brandonscore.lib.ITilePlaceListener;
import com.brandon3055.draconicevolution.api.ICoreBinderTarget;
import com.brandon3055.draconicevolution.blocks.reactor.tileentity.TileReactorComponent;
import com.brandon3055.draconicevolution.blocks.reactor.tileentity.TileReactorCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.lib.LoadedLookup;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.gadget.GadgetNet;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.rift.RiftChannel;
import dev.restjack.draconicascension.rift.RiftEngine;
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.rift.RiftMembers;
import dev.restjack.draconicascension.rift.RiftSignalSender;
import dev.restjack.draconicascension.rift.RiftTeams;
import dev.restjack.draconicascension.rift.api.RiftApi;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardIndex;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Draconic Sensor (job 09). Watches one thing (rain, thunder, a time window, entities in a box or a ward, an energy
 * level) and turns it into redstone on every side; the Chaotic tier also sends that strength over a Rift channel (a
 * wireless sender, like a Rift Crystal in Send mode). No power. Settings travel with the item and the fusion upgrade.
 */
public class SensorTile extends TileBCore implements IInteractTile, ITilePlaceListener, IRedstoneEmitter, GadgetNet.Screen,
        RiftSignalSender, ICoreBinderTarget, dev.restjack.draconicascension.team.Owned {
    private final int tier;

    // settings
    private int watch = SensorLogic.W_RAIN;
    private boolean invert;
    private int from = 6, to = 18;
    private int range;
    private int interval = SensorLogic.DEFAULT_INTERVAL;
    private int countOn = 1, countFull = 15, pctOn = 1, pctFull = 100;
    private int cats = SensorLogic.DEFAULT_CATS;
    private final List<String> filter = new ArrayList<>();
    private int source = SensorLogic.SRC_CORE;
    private GlobalPos core;
    private UUID channel, owner;
    private String ownerName = "";

    // runtime
    private long value;
    private int out, lastComparator = -1, timer, riftTimer;
    private String status = "starting";
    private int wardScanned, wardTotal;
    private boolean online;
    private List<SensorLogic.Seen> seen = new ArrayList<>();

    public SensorTile(BlockPos pos, BlockState state) {
        super(Sensors.TILE.get(), pos, state);
        tier = state.getBlock() instanceof SensorBlock b ? b.tier : 0;
        range = SensorLogic.defaultRange(SensorConfig.tuning(), tier);
        timer = Math.floorMod(pos.hashCode(), 20);
    }

    public int tier() {
        return tier;
    }

    private SensorLogic.Tuning tuning() {
        return SensorConfig.tuning();
    }

    public int watch() {
        return SensorLogic.validWatch(tier, watch);
    }

    private int interval() {
        return SensorLogic.interval(tuning(), tier, watch(), range(), interval);
    }

    private int range() {
        return SensorLogic.range(tuning(), tier, range);
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel)) return;
        if (++riftTimer >= 20) {
            riftTimer = 0;
            riftSecond();
        }
        if (++timer >= interval()) {
            timer = 0;
            scan();
        }
    }

    /** One reading: the value, the strength, then redstone, block state and comparator when something changed. */
    private void scan() {
        int w = watch();
        String st = "running";
        long v = 0;
        List<SensorLogic.Seen> found = new ArrayList<>();
        switch (w) {
            case SensorLogic.W_RAIN -> v = level.isRaining() ? 1 : 0;
            case SensorLogic.W_THUNDER -> v = level.isThundering() ? 1 : 0;
            case SensorLogic.W_TIME -> v = SensorLogic.inWindow(SensorLogic.hour(level.getOverworldClockTime()), from, to) ? 1 : 0;
            case SensorLogic.W_BOX -> v = count(List.of(new AABB(worldPosition).inflate(range())), found);
            case SensorLogic.W_WARD -> {
                List<AABB> boxes = wardBoxes();
                if (boxes == null) st = "no_ward";
                else v = count(boxes, found);
            }
            case SensorLogic.W_ENERGY -> {
                long pct = energyPercent();
                if (pct < 0) st = energyStatus;
                else v = pct;
            }
            default -> {}
        }
        value = v;
        status = st;
        int strength;
        if (!st.equals("running")) strength = -1;
        else if (SensorLogic.isOnOff(w)) strength = v > 0 ? 15 : 0;
        else if (w == SensorLogic.W_ENERGY) strength = SensorLogic.strength(v, pctOn, pctFull);
        else strength = SensorLogic.strength(v, countOn, countFull);
        int o = strength < 0 ? 0 : SensorLogic.output(strength, invert);
        if (SensorLogic.hasFilters(tier) && strength > 0 && !found.isEmpty()) seen = SensorLogic.seen(seen, found);
        setOutput(o);
        int c = comparator();
        if (c != lastComparator) {
            lastComparator = c;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    private void setOutput(int o) {
        if (o == out) return;
        out = o;
        BlockState state = getBlockState();
        boolean lit = o > 0;
        if (state.hasProperty(SensorBlock.ACTIVE) && state.getValue(SensorBlock.ACTIVE) != lit)
            level.setBlock(worldPosition, state.setValue(SensorBlock.ACTIVE, lit), 3);
        var block = getBlockState().getBlock();
        level.updateNeighborsAt(worldPosition, block);
        for (Direction d : Direction.values()) level.updateNeighborsAt(worldPosition.relative(d), block); // strong power reaches one block further
    }

    /** Entities that pass the categories and (Draconic+) the filter list; up to 5 names for the "Seen" list. */
    private long count(List<AABB> boxes, List<SensorLogic.Seen> found) {
        int allowed = cats & SensorLogic.catMask(tier);
        boolean filters = SensorLogic.hasFilters(tier) && !filter.isEmpty();
        long total = 0;
        for (AABB box : boxes) {
            for (Entity e : level.getEntitiesOfClass(Entity.class, box, Entity::isAlive)) {
                int cat;
                char kind;
                String key;
                long n = 1;
                SensorLogic.Seen name;
                if (e instanceof Player p) {
                    if (p.isSpectator()) continue;
                    cat = SensorLogic.CAT_PLAYERS;
                    kind = 'p';
                    key = p.getGameProfile().name();
                    name = new SensorLogic.Seen(key, true, level.getGameTime());
                } else if (e instanceof ItemEntity ie) {
                    ItemStack s = ie.getItem();
                    cat = SensorLogic.CAT_ITEMS;
                    kind = 'i';
                    key = BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
                    n = s.getCount();
                    name = new SensorLogic.Seen(s.getItem().getDescriptionId(), false, level.getGameTime());
                } else if (e instanceof LivingEntity && !(e instanceof ArmorStand)) {
                    cat = e instanceof Enemy || e.getType().getCategory() == MobCategory.MONSTER ? SensorLogic.CAT_HOSTILE : SensorLogic.CAT_PASSIVE;
                    kind = 'e';
                    key = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
                    name = e.hasCustomName() ? new SensorLogic.Seen(e.getCustomName().getString(), true, level.getGameTime())
                            : new SensorLogic.Seen(e.getType().getDescriptionId(), false, level.getGameTime());
                } else continue;
                if ((allowed & cat) == 0) continue;
                if (filters && !SensorLogic.passes(filter, kind, key)) continue;
                total += n;
                if (found.size() < SensorLogic.SEEN_MAX) found.add(name);
                if (total >= SensorLogic.COUNT_CAP) return SensorLogic.COUNT_CAP;
            }
        }
        return total;
    }

    @Nullable
    private WardCrystalTile ward() {
        WardCrystalTile[] at = WardIndex.at(level, worldPosition.getX() >> 4, worldPosition.getZ() >> 4);
        return at.length == 0 ? null : at[0];
    }

    /** One full-height box per loaded chunk of the ward this sensor stands in; null when it stands in none. */
    @Nullable
    private List<AABB> wardBoxes() {
        WardCrystalTile w = ward();
        if (w == null) {
            wardScanned = wardTotal = 0;
            return null;
        }
        long[] chunks = WardIndex.chunks(w);
        int max = tuning().wardMaxChunks();
        List<AABB> boxes = new ArrayList<>();
        for (long c : chunks) {
            if (boxes.size() >= max) break;
            int x = ChunkPos.getX(c), z = ChunkPos.getZ(c);
            if (!level.hasChunk(x, z)) continue;
            boxes.add(new AABB(x * 16, level.getMinY(), z * 16, x * 16 + 16, level.getMaxY() + 1, z * 16 + 16));
        }
        wardScanned = boxes.size();
        wardTotal = chunks.length;
        return boxes;
    }

    private String energyStatus = "no_core";

    /** 0..100, or -1 with {@link #energyStatus} saying why there is no reading. */
    private long energyPercent() {
        switch (source) {
            case SensorLogic.SRC_CORE -> {
                if (core == null) return fail("no_core");
                ServerLevel target = level.getServer() == null ? null : level.getServer().getLevel(core.dimension());
                if (target == null || !LoadedLookup.isLoaded(target, core.pos())) return fail("core_unloaded");
                if (!(LoadedLookup.blockEntity(target, core.pos()) instanceof TileEnergyCore c)) return fail("core_gone");
                return SensorLogic.percent(c.energy.getOPStored(), c.energy.getMaxOPStored());
            }
            case SensorLogic.SRC_REACTOR -> {
                TileReactorCore r = reactor();
                if (r == null) return fail("no_reactor");
                return SensorLogic.percent(r.saturation.get(), r.maxSaturation.get());
            }
            default -> {
                RiftChannel ch = RiftEngine.INSTANCE.channel(channel);
                if (channel == null) return fail("no_channel");
                if (ch == null) return fail("channel_gone");
                if (!RiftEngine.INSTANCE.role(ch, owner).view) return fail("no_access");
                long[] s = RiftEngine.INSTANCE.store(ch.id);
                if (s[1] <= 0) return fail("no_store");
                return SensorLogic.percent(s[0], s[1]);
            }
        }
    }

    private long fail(String why) {
        energyStatus = why;
        return -1;
    }

    /** A reactor core touching the sensor, or the core of a stabilizer / injector touching it. */
    @Nullable
    private TileReactorCore reactor() {
        for (Direction d : Direction.values()) {
            BlockEntity be = level.getBlockEntity(worldPosition.relative(d));
            if (be instanceof TileReactorCore r) return r;
            if (be instanceof TileReactorComponent c) {
                TileReactorCore r = c.tryGetCore();
                if (r != null) return r;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ outputs

    public int output() {
        return out;
    }

    public long value() {
        return value;
    }

    public String status() {
        return status;
    }

    public List<SensorLogic.Seen> seen() {
        return seen;
    }

    public int comparator() {
        if (!SensorLogic.hasComparator(tier) || !status.equals("running")) return 0;
        return SensorLogic.comparator(watch(), value);
    }

    @Override
    public int getWeakPower(BlockState blockState, Direction side) {
        return out;
    }

    @Override
    public int getStrongPower(BlockState blockState, Direction side) {
        return out;
    }

    // ------------------------------------------------------------------ Rift (Chaotic): wireless sender

    @Override public UUID riftChannel() { return SensorLogic.hasRift(tier) ? channel : null; }
    @Override public UUID riftOwner() { return owner; }
    @Override public int riftKind() { return RiftLogic.KIND_SENSOR; }
    @Override public int riftTier() { return tier; }
    @Override public int riftMode() { return RiftLogic.MODE_IN; }
    @Override public boolean riftOnline() { return online; }
    @Override public int riftSignal() { return out; }

    /** Once a second: on the channel while the owner may send on it and the member is switched on. */
    private void riftSecond() {
        if (!(level instanceof ServerLevel sl)) return;
        RiftEngine eng = RiftEngine.INSTANCE;
        RiftChannel ch = eng.channel(riftChannel());
        boolean was = online;
        online = ch != null && eng.role(ch, owner).send;
        if (ch != null) {
            RiftChannel.Member m = ch.members.get(RiftChannel.key(sl.dimension().identifier().toString(), worldPosition.asLong()));
            if (m == null && online) RiftMembers.join(this, sl, null);
            else if (m != null) {
                m.lastSeen = sl.getGameTime();
                if (!m.enabled) online = false;
            }
            if (was != online) {
                if (online) eng.cameOnline(ch, sl, worldPosition);
                else eng.wentOffline(ch, sl, worldPosition);
            }
        }
    }

    private void setChannel(UUID id, ServerPlayer actor) {
        if (!(level instanceof ServerLevel sl)) return;
        UUID before = riftChannel();
        if (before != null && !before.equals(id)) RiftMembers.leave(this, sl, actor); // reads riftChannel() == before
        channel = id;
        if (id != null && !id.equals(before)) RiftMembers.join(this, sl, actor);
        else if (id == null) RiftEngine.INSTANCE.unindex(this);
        online = false;
        riftTimer = 19;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel && riftChannel() != null) RiftEngine.INSTANCE.index(this, riftChannel());
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level instanceof ServerLevel) RiftEngine.INSTANCE.unindex(this); // server only: the client copy must not touch it (singleplayer)
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel) RiftEngine.INSTANCE.unindex(this);
    }

    /** Broken or replaced: off the channel's member list (the item keeps the setting; placing it joins again). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel sl && riftChannel() != null) RiftMembers.leave(this, sl, null);
        super.preRemoveSideEffects(pos, state);
    }

    // ------------------------------------------------------------------ Crystal Binder: link an energy core

    @Override
    public boolean onCoreBinderUse(Player player, InteractionHand hand, @Nullable GlobalPos target) {
        if (level == null || level.isClientSide()) {
            player.swing(hand);
            return true;
        }
        if (!(player instanceof ServerPlayer sp)) return true;
        String k = "msg.draconicascension.sensor.";
        if (!SensorLogic.hasRift(tier)) sp.sendOverlayMessage(Component.translatable(k + "binder_tier").withStyle(ChatFormatting.RED));
        else if (!dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, sp)) sp.sendOverlayMessage(dev.restjack.draconicascension.team.TeamAccess.blocked(ownerName)); // issue #14
        else if (target == null) sp.sendOverlayMessage(Component.translatable(k + "binder_empty").withStyle(ChatFormatting.RED));
        else {
            core = target;
            source = SensorLogic.SRC_CORE;
            watch = SensorLogic.W_ENERGY;
            timer = Integer.MAX_VALUE - 1;
            setChanged();
            sp.sendOverlayMessage(Component.translatable(k + "binder_linked", target.pos().toShortString()).withStyle(ChatFormatting.GREEN));
        }
        return true;
    }

    // ------------------------------------------------------------------ screen

    // issue #14: the shared owner model (dev.restjack.draconicascension.team)
    @Override public java.util.UUID accessOwner() { return owner; }
    @Override public String accessOwnerName() { return ownerName; }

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
        if (level.isClientSide()) Gadgets.openScreen.accept(worldPosition);
        return InteractionResult.SUCCESS;
    }

    @Override
    public JsonObject screenState(ServerPlayer viewer) {
        SensorLogic.Tuning u = tuning();
        JsonObject o = new JsonObject();
        o.addProperty("x", worldPosition.getX());
        o.addProperty("y", worldPosition.getY());
        o.addProperty("z", worldPosition.getZ());
        o.addProperty("t", tier);
        int w = watch();
        o.addProperty("w", w);
        o.addProperty("inv", invert);
        o.addProperty("from", from);
        o.addProperty("to", to);
        o.addProperty("r", range());
        o.addProperty("rmax", SensorLogic.maxRange(u, tier));
        o.addProperty("iv", interval());
        o.addProperty("ivmin", SensorLogic.minInterval(u, tier, w, range()));
        o.addProperty("next", Math.max(0, interval() - timer));
        o.addProperty("con", countOn);
        o.addProperty("cfull", countFull);
        o.addProperty("pon", pctOn);
        o.addProperty("pfull", pctFull);
        o.addProperty("cats", cats & SensorLogic.catMask(tier));
        JsonArray f = new JsonArray();
        filter.forEach(f::add);
        o.add("filter", f);
        JsonArray sn = new JsonArray();
        long now = level.getGameTime();
        for (SensorLogic.Seen s : seen) {
            JsonObject e = new JsonObject();
            e.addProperty("n", s.text());
            e.addProperty("lit", s.literal());
            e.addProperty("ago", Math.max(0, (now - s.time()) / 20));
            sn.add(e);
        }
        o.add("seen", sn);
        o.addProperty("v", value);
        o.addProperty("out", out);
        o.addProperty("cmp", comparator());
        o.addProperty("st", status);
        o.addProperty("wards", wardScanned);
        o.addProperty("wardt", wardTotal);
        o.addProperty("src", source);
        o.addProperty("core", core == null ? "" : core.pos().toShortString());
        o.addProperty("cdim", core == null ? "" : "(" + core.dimension().identifier().getPath() + ")");
        o.addProperty("edit", RiftTeams.mayEdit(owner, viewer));
        o.addProperty("owner", ownerName);
        ItemStack hand = viewer.getMainHandItem();
        o.addProperty("hand", hand.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(hand.getItem()).toString());
        o.addProperty("chan", channel == null ? "" : channel.toString());
        o.addProperty("son", online);
        RiftApi.channels().view(channel == null ? new UUID(0, 0) : channel).ifPresent(v -> {
            o.addProperty("chn", v.name());
            o.addProperty("chc", v.color());
            o.addProperty("chsig", RiftApi.channels().signal(v.id()));
        });
        JsonArray list = new JsonArray();
        if (SensorLogic.hasRift(tier)) for (RiftApi.ChannelView v : RiftApi.channels().visibleTo(viewer)) {
            if (!RiftApi.channels().canFeed(v.id(), viewer.getUUID())) continue;
            JsonObject c = new JsonObject();
            c.addProperty("id", v.id().toString());
            c.addProperty("n", v.name());
            c.addProperty("c", v.color());
            list.add(c);
        }
        o.add("chans", list);
        return o;
    }

    private static final Set<String> ACTIONS = Set.of("watch", "inv", "from", "to", "range", "iv", "on", "full", "cat",
            "fadd", "fhand", "fdel", "fclear", "src", "chan", "unlink");

    @Override
    public void action(ServerPlayer player, JsonObject msg) {
        String a = msg.get("a").getAsString();
        if (!ACTIONS.contains(a)) return; // "get" and unknown: state only
        if (!dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, player)) return; // owner, owner's team or an op; the screen says so
        if (owner == null) { // placed by a machine or a command: the first editor claims it
            owner = player.getUUID();
            ownerName = player.getGameProfile().name();
        }
        int d = msg.has("d") && msg.get("d").getAsInt() < 0 ? -1 : 1;
        boolean big = msg.has("big") && msg.get("big").getAsBoolean();
        int w = watch();
        switch (a) {
            case "watch" -> watch = SensorLogic.nextWatch(tier, w, d);
            case "inv" -> invert = !invert;
            case "from" -> from = Math.floorMod(from + d * SensorLogic.step("hour", big), 24);
            case "to" -> to = Math.floorMod(to + d * SensorLogic.step("hour", big), 24);
            case "range" -> {
                if (!SensorLogic.isCount(w)) return;
                range = SensorLogic.range(tuning(), tier, range() + d * SensorLogic.step("range", big));
            }
            case "iv" -> interval = SensorLogic.interval(tuning(), tier, w, range(), interval() + d * SensorLogic.step("interval", big));
            case "on", "full" -> {
                int step = d * SensorLogic.step(w == SensorLogic.W_ENERGY ? "pct" : "count", big);
                if (w == SensorLogic.W_ENERGY) {
                    if (a.equals("on")) pctOn = SensorLogic.clampOn(w, pctOn + step);
                    else pctFull = SensorLogic.clampFull(w, pctOn, pctFull + step);
                    pctFull = SensorLogic.clampFull(w, pctOn, pctFull);
                } else if (SensorLogic.isCount(w)) {
                    if (a.equals("on")) countOn = SensorLogic.clampOn(w, countOn + step);
                    else countFull = SensorLogic.clampFull(w, countOn, countFull + step);
                    countFull = SensorLogic.clampFull(w, countOn, countFull);
                } else return;
            }
            case "cat" -> {
                int bit = 1 << SensorLogic.clamp(msg.get("i").getAsInt(), 0, 3);
                if ((SensorLogic.catMask(tier) & bit) == 0) return;
                cats ^= bit;
            }
            case "fadd", "fhand" -> {
                if (!SensorLogic.hasFilters(tier) || filter.size() >= SensorLogic.FILTER_MAX) return;
                String raw = a.equals("fhand") ? handEntry(player) : msg.get("v").getAsString();
                String e = SensorLogic.normalize(raw, SensorTile::isEntity, SensorTile::isItem);
                if (e == null || filter.contains(e)) return;
                filter.add(e);
            }
            case "fdel" -> {
                int i = msg.get("i").getAsInt();
                if (i < 0 || i >= filter.size()) return;
                filter.remove(i);
            }
            case "fclear" -> filter.clear();
            case "src" -> {
                if (!SensorLogic.hasRift(tier)) return;
                source = Math.floorMod(source + d, SensorLogic.SRC_KEYS.length);
            }
            case "chan" -> {
                if (!SensorLogic.hasRift(tier)) return;
                UUID id = RiftChannel.uuid(msg.get("v").getAsString());
                if (id != null && !RiftApi.channels().canFeed(id, player.getUUID())) return;
                setChannel(id, player);
            }
            case "unlink" -> core = null;
            default -> {
                return;
            }
        }
        timer = Integer.MAX_VALUE - 1; // read again on the next tick
        setChanged();
    }

    private static String handEntry(ServerPlayer p) {
        ItemStack s = p.getMainHandItem();
        return s.isEmpty() ? "" : "i:" + BuiltInRegistries.ITEM.getKey(s.getItem());
    }

    static boolean isEntity(String id) {
        Identifier i = Identifier.tryParse(id);
        return i != null && BuiltInRegistries.ENTITY_TYPE.containsKey(i);
    }

    static boolean isItem(String id) {
        Identifier i = Identifier.tryParse(id);
        return i != null && BuiltInRegistries.ITEM.containsKey(i) && BuiltInRegistries.ITEM.getValue(i) != Items.AIR;
    }

    // ------------------------------------------------------------------ save + item

    private CompoundTag settings() {
        CompoundTag t = new CompoundTag();
        t.putInt("watch", watch);
        t.putBoolean("inv", invert);
        t.putInt("from", from);
        t.putInt("to", to);
        t.putInt("range", range);
        t.putInt("iv", interval);
        t.putInt("con", countOn);
        t.putInt("cfull", countFull);
        t.putInt("pon", pctOn);
        t.putInt("pfull", pctFull);
        t.putInt("cats", cats);
        ListTag l = new ListTag();
        for (String e : filter) l.add(StringTag.valueOf(e));
        t.put("filter", l);
        t.putInt("src", source);
        if (core != null) {
            t.putString("cdim", core.dimension().identifier().toString());
            t.putLong("cpos", core.pos().asLong());
        }
        if (channel != null) t.putString("chan", channel.toString());
        return t;
    }

    private void readSettings(CompoundTag t) {
        watch = SensorLogic.clamp(t.getIntOr("watch", watch), 0, SensorLogic.WATCH_KEYS.length - 1);
        invert = t.getBooleanOr("inv", invert);
        from = Math.floorMod(t.getIntOr("from", from), 24);
        to = Math.floorMod(t.getIntOr("to", to), 24);
        range = Math.max(1, t.getIntOr("range", range));
        interval = SensorLogic.clamp(t.getIntOr("iv", interval), 1, SensorLogic.MAX_INTERVAL);
        countOn = SensorLogic.clampOn(SensorLogic.W_BOX, t.getIntOr("con", countOn));
        countFull = SensorLogic.clampFull(SensorLogic.W_BOX, countOn, t.getIntOr("cfull", countFull));
        pctOn = SensorLogic.clampOn(SensorLogic.W_ENERGY, t.getIntOr("pon", pctOn));
        pctFull = SensorLogic.clampFull(SensorLogic.W_ENERGY, pctOn, t.getIntOr("pfull", pctFull));
        cats = t.getIntOr("cats", cats) & 15;
        t.getList("filter").ifPresent(l -> {
            filter.clear();
            for (int i = 0; i < l.size() && filter.size() < SensorLogic.FILTER_MAX; i++) {
                String e = l.getStringOr(i, "");
                if (SensorLogic.kind(e) != '?') filter.add(e);
            }
        });
        source = Math.floorMod(t.getIntOr("src", source), SensorLogic.SRC_KEYS.length);
        String dim = t.getStringOr("cdim", "");
        Identifier di = dim.isEmpty() ? null : Identifier.tryParse(dim);
        core = di == null ? null : GlobalPos.of(ResourceKey.create(Registries.DIMENSION, di), BlockPos.of(t.getLongOr("cpos", 0L)));
        UUID old = riftChannel();
        channel = RiftChannel.uuid(t.getStringOr("chan", ""));
        if (level instanceof ServerLevel && !isRemoved() && riftChannel() != null && !riftChannel().equals(old)) RiftEngine.INSTANCE.index(this, riftChannel());
    }

    private boolean isDefault() {
        return settings().equals(new SensorTile(worldPosition, getBlockState()).settings());
    }

    @Override
    public boolean saveToItem() {
        return false; // the loot table copies our own component instead (see collectImplicitComponents)
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!isDefault()) components.set(Sensors.SENSOR_DATA.get(), CustomData.of(settings()));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(Sensors.SENSOR_DATA.get());
        if (d != null) readSettings(d.copyTag());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        CompoundTag t = settings();
        if (owner != null) t.putString("own", owner.toString());
        t.putString("ownn", ownerName);
        t.putInt("out", out);
        tag.put("sensor", t);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("sensor").ifPresent(t -> {
            readSettings(t);
            UUID o = RiftChannel.uuid(t.getStringOr("own", ""));
            if (o != null) owner = o;
            ownerName = t.getStringOr("ownn", ownerName);
            out = SensorLogic.clamp(t.getIntOr("out", 0), 0, 15); // keeps the redstone steady across a reload
        });
    }

    /** For Jade and computers: the name to show for a "Seen" row. */
    public static Component seenName(String text, boolean literal) {
        return literal ? Component.literal(text) : Component.translatable(text);
    }

    public UUID channel() {
        return channel;
    }

    public String ownerName() {
        return ownerName;
    }
}
