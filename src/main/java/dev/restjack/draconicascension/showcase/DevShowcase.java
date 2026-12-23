package dev.restjack.draconicascension.showcase;

import com.brandon3055.draconicevolution.api.energy.ICrystalLink;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingCore;
import com.brandon3055.draconicevolution.init.DEContent;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.restjack.draconicascension.nexus.NexusTile;
import dev.restjack.draconicascension.rift.RiftChannel;
import dev.restjack.draconicascension.rift.RiftCrystalTile;
import dev.restjack.draconicascension.rift.RiftData;
import dev.restjack.draconicascension.rift.RiftDeviceTile;
import dev.restjack.draconicascension.rift.RiftEngine;
import dev.restjack.draconicascension.spawner.SoulSpawnerTile;
import dev.restjack.draconicascension.weave.WeaveTile;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.loading.FMLEnvironment;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * #366: the binder for the powered showcase ({@code /function da:powered_showcase}, tools/capture/da_showcase).
 * The datapack places every machine and writes what block data can hold: Draconic crystal links (saved as offsets),
 * Rift Crystal modes, Field Crystal boxes, Rift Tank colours and public Vault keys. What it can't hold (world positions,
 * server-side channels, items) {@code /da devshowcase bind} does, for every marker the function left within 256 blocks:
 * <ul>
 * <li>the machine's side of a crystal link for blocks that keep links as world positions (Charger, Magnet, Portal
 * Pedestal, Mob Grinder), where a Draconic crystal in the area already lists them;</li>
 * <li>one Rift channel, "DA Showcase", owned by the player running it, for every Rift Crystal and Rift Meter;</li>
 * <li>Weave links (each tier's I/O, Relay and Tap in a chain, west to east) and the red redstone sides by a lever (In)
 * or a lamp (Out);</li>
 * <li>a cow soul in every empty Soul Spawner, and the player as owner of the Nexus and the Weave blocks.</li>
 * </ul>
 * #601: {@code bind} is registered in every game, op-only (permission level 2, as every {@code /da} branch but help and
 * report), so the function runs it itself a second after it built (da:powered_bind, as the player who ran it). It only
 * touches block entities inside each marker's box ({@link #MIN_X}..{@link #MAX_Z}), never takes over a Rift or Weave
 * block another player owns, and running it again changes nothing that is already bound. {@code form} stays dev-only
 * (a dev run: runClient, runServer, the GameTest server, where FML's production flag is off; or
 * {@code -Ddraconicascension.devshowcase=true}).
 * <p>
 * #409: {@code /da devshowcase form} forms every Draconic Energy Core near the command (DE's own Activate), so the DE
 * screen capture ({@code da:de_screens}, tools/capture_de_screens.py) shoots a working core's screen. It also has every
 * idle Fusion Crafting Core near it look at its injectors and their items again (DE's own check when an item goes in by
 * hand; items placed with the block's data don't trigger it), so the core's screen shows its recipe, ready. It never
 * starts a craft.
 */
public final class DevShowcase {
    private DevShowcase() {}

    public static final String PROPERTY = "draconicascension.devshowcase";
    public static final String MARKER_TAG = "da_powered_showcase";
    public static final String CHANNEL = "DA Showcase";
    /** The box round the marker (the origin of da:powered_area) that bind works in, inclusive. */
    public static final int MIN_X = -8, MIN_Y = -2, MIN_Z = -4, MAX_X = 56, MAX_Y = 12, MAX_Z = 114;
    private static final int SEARCH = 256;
    private static final int RED = DyeColor.RED.getId();

    /** True in a dev run, or with the system property: only then are the dev-only capture commands registered. */
    public static boolean enabled() {
        return Boolean.getBoolean(PROPERTY) || !FMLEnvironment.isProduction();
    }

    /** {@code devshowcase bind} (every game, #601), and {@code form} in a dev run, under {@code /da} (ops). */
    public static LiteralArgumentBuilder<CommandSourceStack> node(boolean devRun) {
        var node = Commands.literal("devshowcase").then(Commands.literal("bind").executes(DevShowcase::bindCommand));
        if (devRun) node.then(Commands.literal("form").executes(DevShowcase::formCommand));
        return node;
    }

    /** #409: how far round the command {@code form} looks for Energy Cores (blocks, each way; up and down half that). */
    public static final int FORM_REACH = 48;

    private static int formCommand(CommandContext<CommandSourceStack> c) {
        BlockPos at = BlockPos.containing(c.getSource().getPosition());
        List<BlockEntity> tiles = tiles(c.getSource().getLevel(), at.offset(-FORM_REACH, -FORM_REACH / 2, -FORM_REACH), at.offset(FORM_REACH, FORM_REACH / 2, FORM_REACH));
        int[] r = form(tiles);
        int[] f = readyFusion(tiles);
        String fusion = " Fusion cores with a recipe ready: " + f[0] + " of " + f[1] + ".";
        if (r[0] == 0 && f[0] == 0) {
            c.getSource().sendFailure(Component.literal("No Energy Core formed (" + r[1] + " found, " + r[2] + " already formed)." + fusion));
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.literal("Energy Cores formed: " + r[0] + "." + fusion).withStyle(ChatFormatting.AQUA), true);
        return r[0] + f[0];
    }

    /**
     * #409: each Fusion Crafting Core in {@code tiles} that is not crafting finds its injectors and its recipe again
     * (DE's own inventoryChanged, as when an item is put in by hand). Never starts a craft. Returns {cores whose recipe
     * can start now, cores found}.
     */
    public static int[] readyFusion(List<BlockEntity> tiles) {
        int ready = 0, found = 0;
        for (BlockEntity be : tiles) {
            if (!(be instanceof TileFusionCraftingCore core)) continue;
            found++;
            if (core.isCrafting()) continue;
            core.inventoryChanged();
            var recipe = core.getActiveRecipe();
            if (recipe != null && recipe.value().canStartCraft(core, core.getLevel(), null)) ready++;
        }
        return new int[]{ready, found};
    }

    /**
     * #409: forms each Energy Core in {@code tiles} whose structure is valid, as its Activate button does. Returns
     * {formed now, cores found, already formed}.
     */
    public static int[] form(List<BlockEntity> tiles) {
        int formed = 0, found = 0, already = 0;
        for (BlockEntity be : tiles) {
            if (!(be instanceof TileEnergyCore core)) continue;
            found++;
            if (core.active.get()) {
                already++;
                continue;
            }
            if (!core.validateStructure()) continue;
            core.toggleActivation();
            if (core.active.get()) formed++;
        }
        return new int[]{formed, found, already};
    }

    /** What one bind did. */
    public record Result(int areas, int ports, int riftMembers, int weaveLinks, int weaveSides, int souls, int owners) {
        Result plus(Result o) {
            return new Result(areas + o.areas, ports + o.ports, riftMembers + o.riftMembers, weaveLinks + o.weaveLinks,
                    weaveSides + o.weaveSides, souls + o.souls, owners + o.owners);
        }

        @Override
        public String toString() {
            return areas + " area(s): " + ports + " crystal port link(s), " + riftMembers + " Rift member(s) on \"" + CHANNEL + "\", "
                    + weaveLinks + " Weave link(s), " + weaveSides + " Weave side(s), " + souls + " soul(s), " + owners + " owner(s) set";
        }
    }

    private static int bindCommand(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerLevel level = c.getSource().getLevel();
        List<Marker> markers = level.getEntitiesOfClass(Marker.class, new AABB(BlockPos.containing(c.getSource().getPosition())).inflate(SEARCH),
                e -> e.getType() == EntityType.MARKER && e.entityTags().contains(MARKER_TAG));
        // #601: da:powered_bind runs this from a scheduled function, whose output is silent: tell the player directly
        boolean silent = c.getSource().isSilent();
        if (markers.isEmpty()) {
            Component msg = Component.literal("No powered showcase within " + SEARCH + " blocks: run /function da:powered_showcase first.");
            if (silent) dev.restjack.draconicascension.ui.Feedback.chat(p, Component.literal("Showcase"), msg.copy().withStyle(ChatFormatting.RED));
            else c.getSource().sendFailure(msg);
            return 0;
        }
        Result total = new Result(0, 0, 0, 0, 0, 0, 0);
        for (Marker m : markers) total = total.plus(bind(level, m.blockPosition(), p));
        Component msg = Component.literal("Powered showcase bound: " + total).withStyle(ChatFormatting.AQUA);
        if (silent) dev.restjack.draconicascension.ui.Feedback.chat(p, Component.literal("Showcase"), msg);
        else c.getSource().sendSuccess(() -> msg, true);
        return markers.size();
    }

    /** Binds the showcase whose da:powered_area origin is {@code origin}. */
    public static Result bind(ServerLevel level, BlockPos origin, ServerPlayer p) {
        return bind(level, origin.offset(MIN_X, MIN_Y, MIN_Z), origin.offset(MAX_X, MAX_Y, MAX_Z), p);
    }

    /** Binds everything in the box {@code min}..{@code max} (inclusive, loaded chunks only). */
    public static Result bind(ServerLevel level, BlockPos min, BlockPos max, ServerPlayer p) {
        List<BlockEntity> tiles = tiles(level, min, max);
        int ports = ports(tiles);
        int rift = rift(level, tiles, p);
        int[] weave = weave(level, tiles, p);
        int souls = 0, owners = weave[2];
        for (BlockEntity be : tiles) {
            if (be instanceof SoulSpawnerTile s && s.soul.get().isEmpty()) {
                ItemStack soul = new ItemStack(DEContent.MOB_SOUL.get());
                DEContent.MOB_SOUL.get().setEntity(BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.COW), soul);
                s.setSoul(soul);
                souls++;
            } else if (be instanceof NexusTile n && n.accessOwner() == null) {
                n.ownerForTest(p.getUUID(), p.getGameProfile().name());
                n.setChanged();
                owners++;
            }
        }
        return new Result(1, ports, rift, weave[0], weave[1], souls, owners);
    }

    /** Block entities in the box, from the loaded chunks it touches (no chunk is loaded for this). */
    public static List<BlockEntity> tiles(ServerLevel level, BlockPos min, BlockPos max) {
        List<BlockEntity> out = new ArrayList<>();
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++)
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos q = be.getBlockPos();
                    if (!be.isRemoved() && q.getX() >= min.getX() && q.getX() <= max.getX() && q.getY() >= min.getY() && q.getY() <= max.getY()
                            && q.getZ() >= min.getZ() && q.getZ() <= max.getZ()) out.add(be);
                }
            }
        out.sort(Comparator.comparingLong(be -> be.getBlockPos().asLong()));
        return out;
    }

    /** A Draconic crystal lists a machine that keeps its links as world positions: give the machine its side. */
    static int ports(List<BlockEntity> tiles) {
        int n = 0;
        for (BlockEntity be : tiles) {
            if (!(be instanceof ICrystalLink machine) || be instanceof TileCrystalBase) continue;
            for (BlockEntity other : tiles) {
                if (!(other instanceof TileCrystalBase crystal)) continue;
                if (crystal.getLinks().contains(be.getBlockPos()) && !machine.getLinks().contains(other.getBlockPos()) && machine.createLink(crystal)) n++;
            }
        }
        return n;
    }

    /** #601: true when the block has an owner who is not {@code p} (bind leaves such blocks alone). */
    static boolean foreign(java.util.UUID owner, ServerPlayer p) {
        return owner != null && !owner.equals(p.getUUID());
    }

    /** The player's "DA Showcase" channel (made the first time) for every Rift Crystal and Meter nobody else owns. */
    static int rift(ServerLevel level, List<BlockEntity> tiles, ServerPlayer p) {
        if (tiles.stream().noneMatch(be -> be instanceof RiftCrystalTile || be instanceof RiftDeviceTile)) return 0;
        RiftChannel ch = null;
        for (RiftChannel c : RiftData.get(level.getServer()).channels.values())
            if (CHANNEL.equals(c.name) && p.getUUID().equals(c.owner)) ch = c;
        if (ch == null) {
            String[] why = new String[1];
            ch = RiftEngine.INSTANCE.create(p, CHANNEL, false, why);
            if (ch == null) return 0;
        }
        int n = 0;
        for (BlockEntity be : tiles) {
            if (be instanceof RiftCrystalTile r) {
                if (foreign(r.owner(), p)) continue;
                r.riftClaim(p);
                if (!ch.id.equals(r.channel())) r.setChannel(ch.id, p);
                n++;
            } else if (be instanceof RiftDeviceTile d) {
                if (foreign(d.owner(), p)) continue;
                d.riftClaim(p);
                if (!ch.id.equals(d.channel())) d.setChannel(ch.id, p);
                n++;
            }
        }
        return n;
    }

    /**
     * Weave: each tier's blocks (I/O, Relay, Tap; Creative on its own) linked in a chain from west to east, and on an
     * I/O or Tap the side by a lever set to red In and the side by a lamp to red Out. Weave blocks another player owns
     * are left out (#601). Returns {links, sides, owners}.
     */
    static int[] weave(ServerLevel level, List<BlockEntity> tiles, ServerPlayer p) {
        Map<Integer, List<WeaveTile>> byTier = new TreeMap<>();
        for (BlockEntity be : tiles)
            if (be instanceof WeaveTile w && !foreign(w.accessOwner(), p)) byTier.computeIfAbsent(w.creative() ? -1 : w.tier(), k -> new ArrayList<>()).add(w);
        int links = 0, sides = 0, owners = 0;
        for (List<WeaveTile> chain : byTier.values()) {
            chain.sort(Comparator.<WeaveTile>comparingInt(w -> w.getBlockPos().getX()).thenComparingInt(w -> w.getBlockPos().getZ())
                    .thenComparingInt(w -> w.getBlockPos().getY()));
            for (int i = 0; i + 1 < chain.size(); i++) {
                WeaveTile a = chain.get(i), b = chain.get(i + 1);
                if (a.links().contains(b.getBlockPos())) continue;
                a.test().linkForTest(b);
                links++;
            }
        }
        for (BlockEntity be : tiles) {
            if (!(be instanceof WeaveTile w) || foreign(w.accessOwner(), p)) continue;
            if (w.accessOwner() == null) {
                w.test().ownerForTest(p.getUUID());
                owners++;
            }
            if (!w.io() && !w.tap()) continue;
            for (Direction d : Direction.values()) {
                if (w.tap() && d.ordinal() != w.tapSide()) continue;
                var there = level.getBlockState(w.getBlockPos().relative(d)).getBlock();
                if (there instanceof LeverBlock) w.test().sideForTest(d, false, RED);
                else if (there instanceof RedstoneLampBlock) w.test().sideForTest(d, true, RED);
                else continue;
                sides++;
            }
        }
        return new int[]{links, sides, owners};
    }
}
