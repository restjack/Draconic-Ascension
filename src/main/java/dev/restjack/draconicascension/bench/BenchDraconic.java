package dev.restjack.draconicascension.bench;

import com.brandon3055.brandonscore.multiblock.MultiBlockPart;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalDirectIO;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalWirelessIO;
import com.brandon3055.draconicevolution.blocks.machines.EnergyPylon;
import com.brandon3055.draconicevolution.blocks.reactor.tileentity.TileReactorCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyPylon;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingInjector;
import com.brandon3055.draconicevolution.blocks.tileentity.TileGenerator;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import dev.restjack.draconicascension.rift.RiftCrystalTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Dev tool (#518): what the Draconic Evolution scenes ({@link DePlan}) need after their setblock lines, on the server
 * thread, through Draconic's own public calls (as its binder, screens and buttons would): crystal links, I/O modes and
 * wireless receivers; the Energy Core's tier, shell, pylons' glass and forming; the reactor's forming and start; fusion
 * items and the craft's start; generator fuel. Only the placed tiles are changed, never a config file.
 */
public final class BenchDraconic {
    private BenchDraconic() {}

    /** Sets up the scene at {@code origin}. Returns how many of its units are ready (idle) or at work (working). */
    public static int work(ServerLevel level, DePlan.Scene s, BlockPos origin) {
        List<String> refused = new ArrayList<>();
        int ready = switch (s.type()) {
            case CRYSTALS -> crystals(level, DePlan.network(s.units(), s.working()), origin, refused);
            case CORE -> core(level, origin, s.working(), refused);
            case REACTOR -> reactor(level, origin, s.working(), refused);
            case FUSION -> fusion(level, origin, s.working(), refused);
            case GENERATORS -> generators(level, origin, s.working(), refused);
            case GENERATOR_SINKS -> generatorSinks(level, origin, refused);
            case GENERATORS_PLAIN -> generators(level, origin, true, refused);
            case DE_VS_DA -> crystals(level, DePlan.leftNetwork(), origin, refused) + riftCrystals(level, DePlan.rightSpots(), origin, refused);
            case DE_SIDE -> crystals(level, DePlan.leftNetwork(s.units()), origin, refused);
            case DA_SIDE -> riftCrystals(level, DePlan.rightSpots(s.units()), origin, refused);
        };
        if (ready != s.units() || !refused.isEmpty())
            DraconicAscension.LOG.warn("Perf bench (#518): {}: {} of {} units {}{}", s.name(), ready, s.units(), s.working() ? "at work" : "ready",
                    refused.isEmpty() ? "" : ": " + String.join(", ", refused.subList(0, Math.min(8, refused.size()))));
        return ready;
    }

    private static <T> T tile(ServerLevel level, BlockPos at, Class<T> type, List<String> refused) {
        BlockEntity be = level.getBlockEntity(at);
        if (type.isInstance(be)) return type.cast(be);
        refused.add("no " + type.getSimpleName() + " at " + at);
        return null;
    }

    private static BlockPos at(BlockPos origin, int[] rel) {
        return origin.offset(rel[0], rel[1], rel[2]);
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
    }

    // ------------------------------------------------------------------ crystals

    /** Links the network both ways, faces the I/O crystals down (In or Out) and gives each wireless crystal its receiver. */
    static int crystals(ServerLevel level, List<DePlan.Crystal> net, BlockPos origin, List<String> refused) {
        List<TileCrystalBase> tiles = new ArrayList<>();
        for (DePlan.Crystal c : net) tiles.add(tile(level, origin.offset(c.x(), c.y(), c.z()), TileCrystalBase.class, refused));
        if (tiles.contains(null)) return 0;
        for (int i = 0; i < net.size(); i++) {
            DePlan.Crystal c = net.get(i);
            TileCrystalBase t = tiles.get(i);
            for (int j : c.links())
                if (j > i) {
                    TileCrystalBase o = tiles.get(j);
                    if (!t.getLinks().contains(o.getBlockPos())) t.createLink(o);
                    if (!o.getLinks().contains(t.getBlockPos())) o.createLink(t);
                }
            if (t instanceof TileCrystalDirectIO io) {
                io.facing.set(Direction.DOWN);
                io.outputMode.set(c.role() == DePlan.Role.IO_OUT);
            }
            if (t instanceof TileCrystalWirelessIO w) {
                w.inputMode.set(false);
                if (c.receiver() != null) w.addReceiver(at(origin, c.receiver()), Direction.UP);
            }
        }
        int ok = 0;
        for (int i = 0; i < net.size(); i++) {
            if (tiles.get(i).getLinks().size() == net.get(i).links().size()) ok++;
            else if (refused.size() < 8) refused.add("crystal " + i + " has " + tiles.get(i).getLinks().size() + " links, not " + net.get(i).links().size());
        }
        return ok;
    }

    /** The client scene's DA side: Rift Crystals in place (PerfWorld.bind puts them on the bench channel). */
    static int riftCrystals(ServerLevel level, List<int[]> spots, BlockPos origin, List<String> refused) {
        int ok = 0;
        for (int[] s : spots) if (tile(level, origin.offset(s[0], 1, s[1]), RiftCrystalTile.class, refused) != null) ok++;
        return ok;
    }

    // ------------------------------------------------------------------ energy core

    /** Tier, shell (Draconic's own multiblock definition for the tier), the pylons' glass and modes, then Activate. */
    static int core(ServerLevel level, BlockPos origin, boolean working, List<String> refused) {
        BlockPos c = at(origin, DePlan.CORE);
        TileEnergyCore core = tile(level, c, TileEnergyCore.class, refused);
        if (core == null) return 0;
        core.tier.set(DePlan.CORE_TIER);
        for (Map.Entry<BlockPos, MultiBlockPart> e : core.getMultiBlockDef().getBlocksAt(c).entrySet()) {
            if (e.getKey().equals(c)) continue;
            Block b = e.getValue().getFirstValidBlock();
            if (b != null && b != Blocks.AIR) level.setBlock(e.getKey(), b.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (int[] g : DePlan.pylonGlass()) level.setBlock(at(origin, g), Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
        if (!core.validateStructure()) refused.add("core structure not valid");
        if (!core.active.get()) core.toggleActivation();
        if (!core.active.get()) refused.add("core not active");
        int pylons = 0;
        for (int[] p : new int[][]{DePlan.PYLON_IN, DePlan.PYLON_OUT}) {
            TileEnergyPylon pylon = tile(level, at(origin, p), TileEnergyPylon.class, refused);
            if (pylon == null) continue;
            EnergyPylon.Mode want = p == DePlan.PYLON_IN ? EnergyPylon.Mode.INPUT : EnergyPylon.Mode.OUTPUT;
            if (pylon.ioMode.get() != want) pylon.toggleMode();
            if (!pylon.validateStructure()) refused.add("pylon glass not found");
            if (pylon.getCore() == null) pylon.selectNextCore();
            if (pylon.getCore() == core && pylon.ioMode.get() == want) pylons++;
            else refused.add("pylon " + want + " not on the core");
        }
        return core.active.get() && pylons == 2 ? 1 : 0;
    }

    // ------------------------------------------------------------------ reactor

    /**
     * Forms the reactor (as a stabilizer's click does). Working: Charge, then the warm-up skipped (the values Draconic's
     * own start-up sets for this fuel, at 2000 C with field and saturation at 80%), then Activate. Nothing draws from it,
     * so it runs cool; the injector's capacitor holds the field.
     */
    static int reactor(ServerLevel level, BlockPos origin, boolean working, List<String> refused) {
        TileReactorCore r = tile(level, at(origin, DePlan.REACTOR), TileReactorCore.class, refused);
        if (r == null) return 0;
        r.attemptInitialization();
        if (!r.structureValid.get()) {
            refused.add("reactor structure: " + r.structureError.get());
            return 0;
        }
        if (!working) return r.reactorState.get() == TileReactorCore.ReactorState.COLD ? 1 : 0;
        r.chargeReactor();
        double fuel = r.reactableFuel.get() + r.convertedFuel.get();
        double maxShield = fuel * 96.45061728395062 * 100;
        long maxSat = (long) (fuel * 96.45061728395062 * 1000);
        r.maxShieldCharge.set(maxShield);
        r.maxSaturation.set(maxSat);
        r.shieldCharge.set(maxShield * 0.8);
        r.saturation.set((long) (maxSat * 0.8));
        r.temperature.set(2000);
        r.startupInitialized.set(true);
        r.activateReactor();
        if (r.reactorState.get() != TileReactorCore.ReactorState.RUNNING) refused.add("reactor " + r.reactorState.get());
        return r.reactorState.get() == TileReactorCore.ReactorState.RUNNING ? 1 : 0;
    }

    // ------------------------------------------------------------------ fusion

    /** Idle: each core finds its 7 injectors. Working: the Awakened Draconium Block recipe loaded and started. */
    static int fusion(ServerLevel level, BlockPos origin, boolean working, List<String> refused) {
        int ok = 0;
        for (int[] u : DePlan.FUSION_UNITS) {
            TileFusionCraftingCore core = tile(level, origin.offset(u[0], 1, u[1]), TileFusionCraftingCore.class, refused);
            if (core == null) continue;
            if (working) {
                core.setCatalystStack(new ItemStack(item("draconicevolution:draconium_block"), 4));
                int n = 0;
                for (Object[] j : DePlan.INJECTORS) {
                    TileFusionCraftingInjector inj = tile(level, origin.offset(u[0] + (int) j[0], 1, u[1] + (int) j[1]),
                            TileFusionCraftingInjector.class, refused);
                    if (inj != null) inj.setInjectorStack(new ItemStack(item(n++ == 3 ? "draconicevolution:dragon_heart" : "draconicevolution:draconium_core")));
                }
                core.inventoryChanged();
                core.startCraft();
                if (core.isCrafting()) ok++;
                else refused.add("fusion not crafting: " + (core.userStatus.get() == null ? "-" : core.userStatus.get().getString()));
            } else {
                core.updateInjectors();
                if (core.getInjectors().size() == DePlan.INJECTORS.size()) ok++;
                else refused.add("fusion core sees " + core.getInjectors().size() + " injectors");
            }
        }
        return ok;
    }

    // ------------------------------------------------------------------ generators

    static int generators(ServerLevel level, BlockPos origin, boolean working, List<String> refused) {
        int ok = 0;
        for (int[] s : DePlan.generatorSpots()) {
            TileGenerator g = tile(level, origin.offset(s[0], 1, s[1]), TileGenerator.class, refused);
            if (g == null) continue;
            if (working) g.itemHandler.setStackInSlot(0, new ItemStack(Items.COAL, 64));
            ok++;
        }
        return ok;
    }

    /** The working generators' sinks with no generator: each is ready as it stands (nothing to set up). */
    static int generatorSinks(ServerLevel level, BlockPos origin, List<String> refused) {
        int ok = 0;
        for (int[] s : DePlan.generatorSpots())
            if (tile(level, origin.offset(s[0], 0, s[1]), CompactCoreTile.class, refused) != null) ok++;
        return ok;
    }

    // ------------------------------------------------------------------ clear

    /**
     * Clears the scene: the reactor set cold and the energy core switched off first (so nothing reacts to its parts
     * going), fusion items and fuel taken out (so nothing drops), then every block in the scene's box set to air,
     * again until a pass finds none (a part Draconic puts back as it goes), and any dropped item removed.
     */
    public static void clear(ServerLevel level, DePlan.Scene s, BlockPos origin) {
        int[] b = DePlan.box(s);
        BlockPos lo = origin.offset(b[0], b[1], b[2]), hi = origin.offset(b[3], b[4], b[5]);
        for (BlockPos p : BlockPos.betweenClosed(lo, hi)) {
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof TileReactorCore r) {
                r.reactorState.set(TileReactorCore.ReactorState.COLD);
                r.temperature.set(20);
                r.shieldCharge.set(0);
                r.saturation.set(0);
            } else if (be instanceof TileEnergyCore core && core.active.get()) {
                core.deactivateCore();
            } else if (be instanceof TileFusionCraftingCore core) {
                for (int i = 0; i < core.itemHandler.getSlots(); i++) core.itemHandler.setStackInSlot(i, ItemStack.EMPTY);
            } else if (be instanceof TileFusionCraftingInjector inj) {
                inj.setInjectorStack(ItemStack.EMPTY);
            } else if (be instanceof TileGenerator g) {
                for (int i = 0; i < g.itemHandler.getSlots(); i++) g.itemHandler.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
        for (int pass = 0; pass < 4; pass++) {
            int cleared = 0;
            for (BlockPos p : BlockPos.betweenClosed(lo, hi))
                if (!level.getBlockState(p).isAir()) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    cleared++;
                }
            if (cleared == 0) break;
        }
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(lo.getX(), lo.getY(), lo.getZ(), hi.getX() + 1, hi.getY() + 1,
                hi.getZ() + 1).inflate(2))) e.discard();
    }
}
