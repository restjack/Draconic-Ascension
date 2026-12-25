package dev.restjack.draconicascension.sensor;

import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.IRedstoneEmitter;
import com.brandon3055.brandonscore.lib.ITilePlaceListener;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.gadget.GadgetNet;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.rift.RiftChannel;
import dev.restjack.draconicascension.rift.RiftEngine;
import dev.restjack.draconicascension.rift.RiftTeams;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Sensor (job 09, #118). Watches one thing in the world (rain, thunder, a time window, entities in a box or a ward) and
 * turns it into redstone on every side. No power. Settings travel with the item and the fusion upgrade.
 * <p>
 * #118 removed the Chaotic tier's Rift channel send and the Energy level watch (energy to redstone is the Monitor
 * family's). Old saves: a sensor set to Energy level loads on {@link SensorLogic#W_DEFAULT} with its other settings
 * kept ({@link SensorLogic#loadWatch}); one set to send loads as not sending and leaves its old channel's member list
 * ({@link #leaveOldChannel}).
 */
public class SensorTile extends TileBCore implements IInteractTile, ITilePlaceListener, IRedstoneEmitter, GadgetNet.Screen,
        dev.restjack.draconicascension.team.Owned {
    private final int tier;

    // settings
    private int watch = SensorLogic.W_RAIN;
    private boolean invert;
    private int from = 6, to = 18;
    private int range;
    private int interval = SensorLogic.DEFAULT_INTERVAL;
    private int countOn = 1, countFull = 15;
    private int cats = SensorLogic.DEFAULT_CATS;
    private final List<String> filter = new ArrayList<>();
    private UUID owner;
    private String ownerName = "";
    /** An old save's Rift channel (the removed send, #118): left once, on the first server tick, then forgotten. */
    private UUID oldChannel;

    // runtime
    private long value;
    private int out, lastComparator = -1, timer;
    private String status = "starting";
    private int wardScanned, wardTotal;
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
        if (!(level instanceof ServerLevel sl)) return;
        if (oldChannel != null) leaveOldChannel(sl);
        if (++timer >= interval()) {
            timer = 0;
            scan();
        }
    }

    /** One reading: the value, the strength, then redstone, block state and comparator when something changed. */
    void scan() {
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
            default -> {}
        }
        value = v;
        status = st;
        int strength;
        if (!st.equals("running")) strength = -1;
        else if (SensorLogic.isOnOff(w)) strength = v > 0 ? 15 : 0;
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

    // ------------------------------------------------------------------ old saves (#118)

    /**
     * A Chaotic sensor saved while it sent on a Rift channel: take it off that channel's member list, so the channel's
     * network page no longer lists it. It never sends again (the send is gone).
     */
    void leaveOldChannel(ServerLevel sl) {
        UUID id = oldChannel;
        oldChannel = null;
        RiftChannel ch = RiftEngine.INSTANCE.channel(id);
        if (ch != null && ch.members.remove(RiftChannel.key(sl.dimension().identifier().toString(), worldPosition.asLong())) != null)
            RiftEngine.INSTANCE.data().changed();
        setChanged();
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
        o.addProperty("cats", cats & SensorLogic.catMask(tier));
        // run 4a's rule (issue #9): only the owner, their team or an op see player names and positions; others get counts
        boolean all = seesAll(viewer);
        o.addProperty("all", all);
        JsonArray f = new JsonArray();
        if (all) filter.forEach(f::add);
        o.add("filter", f);
        o.addProperty("fn", filter.size());
        o.addProperty("sn", seen.size());
        JsonArray sn = new JsonArray();
        long now = level.getGameTime();
        if (all) for (SensorLogic.Seen s : seen) {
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
        o.addProperty("edit", RiftTeams.mayEdit(owner, viewer));
        o.addProperty("owner", ownerName);
        return o;
    }

    private static final Set<String> ACTIONS = Set.of("watch", "inv", "from", "to", "range", "iv", "on", "full", "cat",
            "fadd", "fdel", "fclear");

    @Override
    public boolean knows(String a) {
        return ACTIONS.contains(a);
    }

    @Override
    public boolean mayChangeScreen(ServerPlayer p) {
        return dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, p);
    }

    @Override
    public void action(ServerPlayer player, JsonObject msg) {
        String a = msg.get("a").getAsString();
        if (!ACTIONS.contains(a)) return; // "get" and unknown: state only
        if (!dev.restjack.draconicascension.team.TeamAccess.mayEdit(owner, player)) return; // owner, owner's team or an op; the screen says so
        if (owner == null) { // placed by a machine or a command: the first editor claims it
            owner = player.getUUID();
            ownerName = player.getGameProfile().name();
        }
        int w = watch();
        // #88: the screen sends the new value of a watch or number ("v"); the server checks it
        long v;
        if (a.equals("watch") || SensorLogic.NUMBERS.contains(a)) {
            if (!msg.has("v") || !msg.get("v").isJsonPrimitive() || !msg.get("v").getAsJsonPrimitive().isNumber()) return;
            v = msg.get("v").getAsLong();
        } else v = 0;
        switch (a) {
            case "watch" -> {
                if (v < 0 || v >= SensorLogic.WATCH_KEYS.length || !SensorLogic.allowed(tier, (int) v)) return; // locked: opens at a higher tier
                watch = (int) v;
            }
            case "inv" -> invert = !invert;
            case "from" -> from = (int) SensorLogic.hours().clamp(v);
            case "to" -> to = (int) SensorLogic.hours().clamp(v);
            case "range" -> {
                if (!SensorLogic.isCount(w)) return;
                range = (int) SensorLogic.rangeInput(tuning(), tier).clamp(v);
            }
            case "iv" -> {
                if (SensorLogic.isOnOff(w)) return;
                interval = (int) SensorLogic.intervalInput(tuning(), tier, w, range()).clamp(v);
            }
            case "on", "full" -> {
                if (!SensorLogic.isCount(w)) return;
                int n = (int) Math.max(0, Math.min(SensorLogic.COUNT_LIMIT, v));
                if (a.equals("on")) countOn = SensorLogic.clampOn(n);
                else countFull = SensorLogic.clampFull(countOn, n);
                countFull = SensorLogic.clampFull(countOn, countFull);
            }
            case "cat" -> {
                int bit = 1 << SensorLogic.clamp(msg.get("i").getAsInt(), 0, 3);
                if ((SensorLogic.catMask(tier) & bit) == 0) return;
                cats ^= bit;
            }
            case "fadd" -> {
                if (!SensorLogic.hasFilters(tier) || filter.size() >= SensorLogic.FILTER_MAX || !msg.has("v")) return;
                String raw = msg.get("v").getAsString();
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
            default -> {
                return;
            }
        }
        timer = Integer.MAX_VALUE - 1; // read again on the next tick
        setChanged();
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

    /** Everything the item and the fusion upgrade carry (not the owner, not the runtime values). */
    CompoundTag settings() {
        CompoundTag t = new CompoundTag();
        t.putInt("watch", watch);
        t.putBoolean("inv", invert);
        t.putInt("from", from);
        t.putInt("to", to);
        t.putInt("range", range);
        t.putInt("iv", interval);
        t.putInt("con", countOn);
        t.putInt("cfull", countFull);
        t.putInt("cats", cats);
        ListTag l = new ListTag();
        for (String e : filter) l.add(StringTag.valueOf(e));
        t.put("filter", l);
        return t;
    }

    void readSettings(CompoundTag t) {
        watch = SensorLogic.loadWatch(t.getIntOr("watch", watch)); // #118: Energy level (5) loads as the default watch
        invert = t.getBooleanOr("inv", invert);
        from = Math.floorMod(t.getIntOr("from", from), 24);
        to = Math.floorMod(t.getIntOr("to", to), 24);
        range = Math.max(1, t.getIntOr("range", range));
        interval = SensorLogic.clamp(t.getIntOr("iv", interval), 1, SensorLogic.MAX_INTERVAL);
        countOn = SensorLogic.clampOn(t.getIntOr("con", countOn));
        countFull = SensorLogic.clampFull(countOn, t.getIntOr("cfull", countFull));
        // "pon", "pfull", "src", "cdim", "cpos" were the removed Energy level watch's (#118): not read
        cats = t.getIntOr("cats", cats) & 15;
        t.getList("filter").ifPresent(l -> {
            filter.clear();
            for (int i = 0; i < l.size() && filter.size() < SensorLogic.FILTER_MAX; i++) {
                String e = l.getStringOr(i, "");
                if (SensorLogic.kind(e) != '?') filter.add(e);
            }
        });
        // "chan": the removed Rift channel send (#118). Loads as not sending; a placed sensor leaves the channel once.
        UUID chan = RiftChannel.uuid(t.getStringOr("chan", ""));
        if (chan != null) oldChannel = chan;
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

    @Nullable
    UUID owner() {
        return owner;
    }

    /** The owner, the owner's team or an op: the full data (filter, Seen names). Others see counts only. */
    public boolean seesAll(ServerPlayer viewer) {
        return dev.restjack.draconicascension.rift.RiftTeams.seesAll(owner, viewer);
    }

    public String ownerName() {
        return ownerName;
    }
}
