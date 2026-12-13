package dev.restjack.draconicascension.riftmagnet;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import dan200.computercraft.api.peripheral.PeripheralType;
import dev.restjack.draconicascension.compat.ComputerAccess;
import dev.restjack.draconicascension.rift.api.RiftApi;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * CC: Tweaked peripheral "rift_magnet" (#59). Reads and sets the magnet like its screen does, and reads Rift channels
 * through {@link RiftApi} only, as the magnet's owner: a computer sees exactly the channels the owner may draw from.
 * Energy is in OP. Since #463 a generic source, so CC's own inventory, fluid_storage and energy_storage methods stay on
 * the block. Registered by DAComputers.registerSources only when computercraft is installed. #494: every setter is
 * refused on a magnet no player owns ({@link ComputerAccess}).
 */
public class PeripheralMagnet implements GenericPeripheral {
    private static final String[] MODES = {"off", "allow", "deny"};

    /** The source id CC keys this on. */
    @Override
    public String id() {
        return "draconicascension:rift_magnet";
    }

    /** The peripheral type scripts see ("rift_magnet"), next to CC's own types such as "inventory". */
    @Override
    public PeripheralType getType() {
        return PeripheralType.ofType("rift_magnet");
    }

    /** "running", "off", "redstone", "no_power", "no_channel_power" or "full". */
    @LuaFunction(mainThread = true)
    public static String getState(MagnetTile tile) { return tile.state(); }

    @LuaFunction(mainThread = true)
    public static boolean isEnabled(MagnetTile tile) { return tile.enabled(); }

    @LuaFunction(mainThread = true)
    public static void setEnabled(MagnetTile tile, boolean on) throws LuaException { owned(tile); tile.setEnabled(on); }

    @LuaFunction(mainThread = true)
    public static int getRange(MagnetTile tile) { return tile.range(); }

    @LuaFunction(mainThread = true)
    public static int getMaxRange(MagnetTile tile) { return MagnetTile.maxRange(tile.tier()); }

    @LuaFunction(mainThread = true)
    public static int setRange(MagnetTile tile, int range) throws LuaException {
        owned(tile);
        if (range < 1) throw new LuaException("Range must be at least 1");
        tile.setRange(range);
        return tile.range();
    }

    /** The pull box: radius and offset per axis, plus its corners relative to the magnet and its size. */
    @LuaFunction(mainThread = true)
    public static Map<String, Object> getBox(MagnetTile tile) {
        int[] r = tile.radius(), o = tile.offset(), b = tile.box();
        return Map.of("radius", xyz(r[0], r[1], r[2]), "offset", xyz(o[0], o[1], o[2]),
                "min", xyz(b[0], b[1], b[2]), "max", xyz(b[3], b[4], b[5]), "size", MagnetLogic.size(r), "volume", tile.volume(),
                "upkeep", tile.upkeep());
    }

    /** Set the box (radius and offset per axis); clamped to the tier's reach. Returns the box it ended up with. */
    @LuaFunction(mainThread = true)
    public static Map<String, Object> setBox(MagnetTile tile, int rx, int ry, int rz, Optional<Integer> ox, Optional<Integer> oy, Optional<Integer> oz) throws LuaException {
        owned(tile);
        tile.setBox(new int[]{rx, ry, rz}, new int[]{ox.orElse(0), oy.orElse(0), oz.orElse(0)});
        return getBox(tile);
    }

    private static Map<String, Integer> xyz(int x, int y, int z) {
        return Map.of("x", x, "y", y, "z", z);
    }

    @LuaFunction(mainThread = true)
    public static long getEnergy(MagnetTile tile) { return tile.energy.getOPStored(); }

    @LuaFunction(mainThread = true)
    public static long getEnergyCapacity(MagnetTile tile) { return tile.energy.getMaxOPStored(); }

    @LuaFunction(mainThread = true)
    public static int getXp(MagnetTile tile) { return tile.xp(); }

    @LuaFunction(mainThread = true)
    public static int getXpCapacity(MagnetTile tile) { return MagnetTile.tankSize(tile.tier()); }

    /** Every buffer slot that holds something: {name = "minecraft:cobblestone", count = 64, slot = 1}. */
    @LuaFunction(mainThread = true)
    public static List<Map<String, Object>> getBuffer(MagnetTile tile) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i < MagnetTile.SLOTS; i++) {
            ItemStack s = tile.buffer.getStackInSlot(i);
            if (s.isEmpty()) continue;
            Map<String, Object> m = new HashMap<>();
            m.put("slot", i + 1);
            m.put("name", BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
            m.put("count", s.getCount());
            out.add(m);
        }
        return out;
    }

    @LuaFunction(mainThread = true)
    public static Map<String, Object> getStats(MagnetTile tile) {
        Map<String, Object> m = new HashMap<>();
        m.put("itemsPulled", tile.pulledItems());
        m.put("xpPulled", tile.pulledXp());
        m.put("slotsUsed", tile.usedSlots());
        m.put("slots", MagnetTile.SLOTS);
        return m;
    }

    @LuaFunction(mainThread = true)
    public static String getFilterMode(MagnetTile tile) { return MODES[tile.filterMode()]; }

    @LuaFunction(mainThread = true)
    public static void setFilterMode(MagnetTile tile, String mode) throws LuaException {
        owned(tile);
        for (int i = 0; i < MODES.length; i++) if (MODES[i].equalsIgnoreCase(mode)) {
            tile.setFilterMode(i);
            return;
        }
        throw new LuaException("Filter mode must be off, allow or deny");
    }

    @LuaFunction(mainThread = true)
    public static List<String> getFilter(MagnetTile tile) { return tile.filter(); }

    /** "minecraft:cobblestone", "@create" (a mod) or "#c:ores" (a tag). Returns the stored entry. */
    @LuaFunction(mainThread = true)
    public static String addFilter(MagnetTile tile, String entry) throws LuaException {
        owned(tile);
        String e = tile.addFilter(entry);
        if (e == null) throw new LuaException("Not added: invalid entry, already listed, or the filter is full (" + MagnetLogic.FILTER_MAX + ")");
        return e;
    }

    @LuaFunction(mainThread = true)
    public static boolean removeFilter(MagnetTile tile, String entry) throws LuaException {
        owned(tile);
        return tile.removeFilter(entry);
    }

    // ------------------------------------------------------------------ Rift channels (through RiftApi only)

    /** The channel the magnet draws from, or nil for cable only. */
    @LuaFunction(mainThread = true)
    public static Map<String, Object> getChannel(MagnetTile tile) {
        UUID c = tile.channel();
        return c == null ? null : RiftApi.channels().view(c).map(PeripheralMagnet::channel).orElseGet(() -> missing(c));
    }

    /** Channels the magnet's owner may draw from. */
    @LuaFunction(mainThread = true)
    public static List<Map<String, Object>> listChannels(MagnetTile tile) {
        if (tile.owner() == null) return List.of();
        return RiftApi.channels().drawableBy(tile.owner()).stream().map(PeripheralMagnet::channel).toList();
    }

    /** One channel by id, if the owner may draw from it (privacy: other channels read as nil). */
    @LuaFunction(mainThread = true)
    public static Map<String, Object> getChannelInfo(MagnetTile tile, String id) throws LuaException {
        UUID c = uuid(id);
        if (tile.owner() == null || !RiftApi.channels().canDraw(c, tile.owner())) return null;
        Optional<RiftApi.ChannelView> v = RiftApi.channels().view(c);
        return v.map(PeripheralMagnet::channel).orElse(null);
    }

    /** Draw from this channel (id), or nil / "" for cable only. False if the owner may not draw from it. */
    @LuaFunction(mainThread = true)
    public static boolean setChannel(MagnetTile tile, Optional<String> id) throws LuaException {
        owned(tile);
        return tile.setChannel(id.isEmpty() || id.get().isEmpty() ? null : uuid(id.get()));
    }

    /** #494: a computer only changes a magnet a player owns (the rule the #460 peripherals follow). */
    private static void owned(MagnetTile tile) throws LuaException {
        String error = ComputerAccess.ownerError(tile.owner());
        if (error != null) throw new LuaException(error);
    }

    private static UUID uuid(String id) throws LuaException {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw new LuaException("Not a channel id: " + id);
        }
    }

    static Map<String, Object> channel(RiftApi.ChannelView v) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", v.id().toString());
        m.put("name", v.name());
        m.put("color", v.color());
        m.put("owner", v.owner() == null ? null : v.owner().toString());
        m.put("visibility", v.visibility().name().toLowerCase(java.util.Locale.ROOT));
        m.put("stored", v.stored());
        m.put("capacity", v.capacity());
        m.put("flowIn", v.flowIn());
        m.put("flowOut", v.flowOut());
        m.put("crystals", v.crystals());
        m.put("online", v.online());
        return m;
    }

    private static Map<String, Object> missing(UUID c) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", c.toString());
        m.put("missing", true);
        return m;
    }
}
