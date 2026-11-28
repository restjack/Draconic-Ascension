package dev.restjack.draconicascension.riftmagnet;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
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
 * Energy is in OP. Only loaded when computercraft is installed (DAComputers).
 */
public class PeripheralMagnet implements IPeripheral {
    private static final String[] MODES = {"off", "allow", "deny"};
    private final MagnetTile tile;

    public PeripheralMagnet(MagnetTile tile) {
        this.tile = tile;
    }

    @Override
    public String getType() {
        return "rift_magnet";
    }

    @Override
    public boolean equals(IPeripheral other) {
        return other instanceof PeripheralMagnet o && o.tile == tile;
    }

    /** "running", "off", "redstone", "no_power", "no_channel_power" or "full". */
    @LuaFunction(mainThread = true)
    public final String getState() { return tile.state(); }

    @LuaFunction(mainThread = true)
    public final boolean isEnabled() { return tile.enabled(); }

    @LuaFunction(mainThread = true)
    public final void setEnabled(boolean on) { tile.setEnabled(on); }

    @LuaFunction(mainThread = true)
    public final int getRange() { return tile.range(); }

    @LuaFunction(mainThread = true)
    public final int getMaxRange() { return MagnetTile.maxRange(tile.tier()); }

    @LuaFunction(mainThread = true)
    public final int setRange(int range) throws LuaException {
        if (range < 1) throw new LuaException("Range must be at least 1");
        tile.setRange(range);
        return tile.range();
    }

    /** The pull box: radius and offset per axis, plus its corners relative to the magnet and its size. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getBox() {
        int[] r = tile.radius(), o = tile.offset(), b = tile.box();
        return Map.of("radius", xyz(r[0], r[1], r[2]), "offset", xyz(o[0], o[1], o[2]),
                "min", xyz(b[0], b[1], b[2]), "max", xyz(b[3], b[4], b[5]), "size", MagnetLogic.size(r), "volume", tile.volume(),
                "upkeep", tile.upkeep());
    }

    /** Set the box (radius and offset per axis); clamped to the tier's reach. Returns the box it ended up with. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> setBox(int rx, int ry, int rz, Optional<Integer> ox, Optional<Integer> oy, Optional<Integer> oz) {
        tile.setBox(new int[]{rx, ry, rz}, new int[]{ox.orElse(0), oy.orElse(0), oz.orElse(0)});
        return getBox();
    }

    private static Map<String, Integer> xyz(int x, int y, int z) {
        return Map.of("x", x, "y", y, "z", z);
    }

    @LuaFunction(mainThread = true)
    public final long getEnergy() { return tile.energy.getOPStored(); }

    @LuaFunction(mainThread = true)
    public final long getEnergyCapacity() { return tile.energy.getMaxOPStored(); }

    @LuaFunction(mainThread = true)
    public final int getXp() { return tile.xp(); }

    @LuaFunction(mainThread = true)
    public final int getXpCapacity() { return MagnetTile.tankSize(tile.tier()); }

    /** Every buffer slot that holds something: {name = "minecraft:cobblestone", count = 64, slot = 1}. */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getBuffer() {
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
    public final Map<String, Object> getStats() {
        Map<String, Object> m = new HashMap<>();
        m.put("itemsPulled", tile.pulledItems());
        m.put("xpPulled", tile.pulledXp());
        m.put("slotsUsed", tile.usedSlots());
        m.put("slots", MagnetTile.SLOTS);
        return m;
    }

    @LuaFunction(mainThread = true)
    public final String getFilterMode() { return MODES[tile.filterMode()]; }

    @LuaFunction(mainThread = true)
    public final void setFilterMode(String mode) throws LuaException {
        for (int i = 0; i < MODES.length; i++) if (MODES[i].equalsIgnoreCase(mode)) {
            tile.setFilterMode(i);
            return;
        }
        throw new LuaException("Filter mode must be off, allow or deny");
    }

    @LuaFunction(mainThread = true)
    public final List<String> getFilter() { return tile.filter(); }

    /** "minecraft:cobblestone", "@create" (a mod) or "#c:ores" (a tag). Returns the stored entry. */
    @LuaFunction(mainThread = true)
    public final String addFilter(String entry) throws LuaException {
        String e = tile.addFilter(entry);
        if (e == null) throw new LuaException("Not added: invalid entry, already listed, or the filter is full (" + MagnetLogic.FILTER_MAX + ")");
        return e;
    }

    @LuaFunction(mainThread = true)
    public final boolean removeFilter(String entry) { return tile.removeFilter(entry); }

    // ------------------------------------------------------------------ Rift channels (through RiftApi only)

    /** The channel the magnet draws from, or nil for cable only. */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getChannel() {
        UUID c = tile.channel();
        return c == null ? null : RiftApi.channels().view(c).map(PeripheralMagnet::channel).orElseGet(() -> missing(c));
    }

    /** Channels the magnet's owner may draw from. */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> listChannels() {
        if (tile.owner() == null) return List.of();
        return RiftApi.channels().drawableBy(tile.owner()).stream().map(PeripheralMagnet::channel).toList();
    }

    /** One channel by id, if the owner may draw from it (privacy: other channels read as nil). */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getChannelInfo(String id) throws LuaException {
        UUID c = uuid(id);
        if (tile.owner() == null || !RiftApi.channels().canDraw(c, tile.owner())) return null;
        Optional<RiftApi.ChannelView> v = RiftApi.channels().view(c);
        return v.map(PeripheralMagnet::channel).orElse(null);
    }

    /** Draw from this channel (id), or nil / "" for cable only. False if the owner may not draw from it. */
    @LuaFunction(mainThread = true)
    public final boolean setChannel(Optional<String> id) throws LuaException {
        return tile.setChannel(id.isEmpty() || id.get().isEmpty() ? null : uuid(id.get()));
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
