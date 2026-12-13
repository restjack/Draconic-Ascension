package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.ModuleCategory;
import com.brandon3055.draconicevolution.api.modules.ModuleRegistry;
import com.brandon3055.draconicevolution.api.modules.ModuleType;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleEntity;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleHostImpl;
import com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * #401: the Creative Laser Drill's built-in modules. It is the Chaotic drill with a "has everything" flag
 * ({@link LaserDrillItem#everything}): its module grid holds every Laser Drill module kind at its highest tier and
 * Draconic's mining modules (AOE, Speed, Junk Filter, Ender Collection), put in when the drill is made (the creative tab)
 * or first seen without them (a {@code /give}). They are real modules, so the rest of the drill reads them as it reads
 * any drill's: no second drill path. Each can still be switched off on the strip's Modules tab (#400).
 * <ul>
 *   <li>Range: enough Chaotic Range modules for 64 blocks ({@link LaserDrillMath#creativeRangeModules}); Speed: 8
 *       Chaotic (Draconic's most); one of every other kind.</li>
 *   <li>Fortune III and Silk Touch are both in; only one is on at a time (Fortune on a new drill).</li>
 *   <li>#419: the Muffler is in too (every Laser kind is), but switched off on a new drill, so it is heard as loud as
 *       any drill until it is switched on.</li>
 *   <li>The grid can't be changed: nothing goes in ({@link Host#isModuleSupported}) and nothing comes out.</li>
 *   <li>No energy: it never uses any (see {@link LaserDrillItem#drillTick}).</li>
 *   <li>#416: a Creative drill saved before a kind was added (the Shears module) gets that kind in a free spot.</li>
 *   <li>#417: the Liquid Void is in and switched on, on a new drill and by the top-up alike: Freeze is on too and goes
 *       first, so it only clears fluid once Freeze is switched off.</li>
 *   <li>#437: the Restore module is in but starts switched off (new drill and top-up), so the Creative drill still digs
 *       until it is switched on.</li>
 * </ul>
 */
public final class LaserDrillBuiltIn {
    private LaserDrillBuiltIn() {}

    /** Draconic's mining module kinds the Creative drill has. */
    static final Set<String> DE_KINDS = Set.of(LaserModules.AOE, LaserModules.SPEED, LaserModules.JUNK_FILTER, LaserModules.ENDER_COLLECTION);

    /** Is {@code stack} the Creative Laser Drill. */
    public static boolean is(ItemStack stack) {
        return stack.getItem() instanceof LaserDrillItem d && d.everything;
    }

    /** The grid of the Creative drill: shows its modules, takes none and gives none back. */
    static final class Host extends ModuleHostImpl {
        Host(TechLevel level, int grid, String name, boolean deleteInvalid, ModuleCategory... categories) {
            super(level, grid, grid, name, deleteInvalid, categories);
            setRemoveCheck((e, reason) -> {
                reason.add(Component.translatable("msg.draconicascension.laser_drill.built_in"));
                return false;
            });
        }

        @Override
        public boolean isModuleSupported(ModuleEntity<?> entity) {
            return false;
        }
    }

    /** The modules built in, highest tier of each kind, biggest first (the order they go in the grid). */
    public static List<Module<?>> modules() {
        Map<ModuleType<?>, Module<?>> best = new LinkedHashMap<>();
        for (var holder : LaserModules.ITEM_LIST) pick(best, holder.get().getModule());
        for (Module<?> m : ModuleRegistry.getRegistry()) if (DE_KINDS.contains(m.getType().getName())) pick(best, m);
        List<Module<?>> out = new ArrayList<>();
        for (Module<?> m : best.values()) {
            String kind = m.getType().getName();
            int n = kind.equals(LaserModules.RANGE) ? LaserDrillMath.creativeRangeModules(LaserDrillConfig.tuning())
                    : kind.equals(LaserModules.SPEED) ? LaserDrillMath.CREATIVE_SPEED_MODULES : 1;
            for (int i = 0; i < n; i++) out.add(m);
        }
        // biggest first, then the strip's tile order, so the grid packs tight and reads in order
        out.sort(Comparator.comparingInt((Module<?> m) -> -m.getProperties().getWidth() * m.getProperties().getHeight())
                .thenComparingInt(m -> LaserDrillMath.pageOrder(m.getType().getName())));
        return out;
    }

    private static Set<String> kinds;

    /** #416: the kinds built in (type names), worked out once. */
    static synchronized Set<String> kinds() {
        if (kinds == null) {
            Set<String> k = new java.util.HashSet<>();
            for (Module<?> m : modules()) k.add(m.getType().getName());
            kinds = Set.copyOf(k);
        }
        return kinds;
    }

    private static void pick(Map<ModuleType<?>, Module<?>> best, Module<?> m) {
        Module<?> had = best.get(m.getType());
        if (had == null || m.getModuleTechLevel().index > had.getModuleTechLevel().index) best.put(m.getType(), m);
    }

    /**
     * Puts the built-in modules in a Creative drill that has none (a new one, or one from {@code /give}). #416: one that
     * has them but not every kind (saved before a kind was added) gets the kinds it lacks, in the free cells. True when it
     * put any in; false for any other drill or one that has every kind.
     */
    public static boolean fill(ItemStack stack) {
        if (!is(stack)) return false;
        boolean put = false, muffler = false, restore = false;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            if (host == null) return false;
            List<ModuleEntity<?>> had = host.getModuleEntities();
            Set<String> have = new java.util.HashSet<>();
            for (ModuleEntity<?> e : had) have.add(e.getModule().getType().getName());
            if (!had.isEmpty() && have.containsAll(kinds())) return false; // the usual case, every tick: nothing to do
            List<Module<?>> modules = new ArrayList<>(modules());
            modules.removeIf(m -> have.contains(m.getType().getName()));
            if (modules.isEmpty()) return false;
            boolean[][] used = new boolean[LaserDrillMath.CREATIVE_GRID][LaserDrillMath.CREATIVE_GRID];
            for (ModuleEntity<?> e : had)
                for (int y = e.getGridY(); y < e.getGridY() + e.getHeight(); y++)
                    for (int x = e.getGridX(); x < e.getGridX() + e.getWidth(); x++)
                        if (y >= 0 && x >= 0 && y < used.length && x < used.length) used[y][x] = true;
            List<int[]> sizes = new ArrayList<>();
            for (Module<?> m : modules) sizes.add(new int[]{m.getProperties().getWidth(), m.getProperties().getHeight()});
            int[][] at = LaserDrillMath.pack(used, sizes);
            for (int i = 0; i < modules.size(); i++) {
                if (at[i] == null) continue; // no room (a pack that changed module sizes): left out
                ModuleEntity<?> e = modules.get(i).createEntity();
                e.setPos(at[i][0], at[i][1]);
                host.addModule(e, new StackModuleContext(stack, null, EquipmentSlot.MAINHAND));
                put = true;
                muffler |= LaserModules.MUFFLER.equals(modules.get(i).getType().getName());
                restore |= LaserModules.RESTORE.equals(modules.get(i).getType().getName());
            }
        }
        // #419: the Muffler starts switched off (outside the host: the off list is the drill's own data). #416: also when
        // it comes in by a top-up, so an old Creative drill sounds as before until the player switches it on.
        if (muffler) LaserModules.setOn(stack, LaserModules.MUFFLER, false);
        if (restore) LaserModules.setOn(stack, LaserModules.RESTORE, false); // #437: fills instead of digging, so off at first
        return put;
    }

    /** An endless energy store, so what the Creative drill hands energy costs to (Draconic's Ender Collection) never runs dry. */
    static com.brandon3055.brandonscore.api.power.IOPStorage endless() {
        com.brandon3055.brandonscore.api.power.OPStorage op = new com.brandon3055.brandonscore.api.power.OPStorage(Long.MAX_VALUE);
        op.modifyEnergyStored(Long.MAX_VALUE);
        return op;
    }

    /** A creative tab's stack of {@code item}: #401 the Creative drill with its modules in, anything else plain. */
    public static ItemStack tabStack(net.minecraft.world.item.Item item) {
        ItemStack s = new ItemStack(item);
        fill(s);
        return s;
    }

    /** A new Creative Laser Drill with its modules in (the creative tab's). */
    public static ItemStack stack() {
        ItemStack s = new ItemStack(LaserDrills.CREATIVE.get());
        fill(s);
        return s;
    }
}
