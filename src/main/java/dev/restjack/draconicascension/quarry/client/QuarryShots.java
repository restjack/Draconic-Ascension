package dev.restjack.draconicascension.quarry.client;

import codechicken.lib.data.MCDataOutput;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import dev.restjack.draconicascension.ManagedBytes;
import dev.restjack.draconicascension.export.ExportCrop;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.quarry.Quarries;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryMenu;
import dev.restjack.draconicascension.quarry.QuarrySpecs;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.quarry.QuarryMath.State;

/**
 * Dev screen export (see {@link ScreenExport}): the Quarry Controller screen (#511 parts 1, 2 and 4a). Default config numbers; the
 * export has no world, so the depth row counts from Y -64.
 */
public final class QuarryShots {
    private QuarryShots() {}

    private static final BlockPos POS = new BlockPos(-212, 70, 388);

    public static List<Shot> shots() {
        List<Shot> list = new ArrayList<>();
        list.add(new Shot("quarry_idle", () -> idle(QuarryMath.DRAKE), s -> {}));
        list.add(new Shot("quarry_running", () -> running(QuarryMath.DRACONIC, State.RUNNING, 0), s -> {}));
        list.add(new Shot("quarry_output_full", () -> running(QuarryMath.CHAOTIC, State.OUTPUT_FULL, 1_408), s -> {}));
        list.add(new Shot("quarry_not_formed", QuarryShots::notFormed, s -> {}));
        list.add(new Shot("quarry_creative", () -> running(QuarryMath.CREATIVE, State.RUNNING, 0), s -> {}));
        // part 2: Box and Tunnel setups, a preset, the queue, a tunnel short of blocks, a forgotten quarry
        list.add(new Shot("quarry_box", () -> box(false), s -> {}));
        list.add(new Shot("quarry_box_flatten", () -> box(true), s -> {}));
        list.add(new Shot("quarry_tunnel", QuarryShots::tunnel, s -> {}));
        list.add(new Shot("quarry_tunnel_short", () -> runningTunnel(State.RUNNING, true), s -> {}));
        list.add(new Shot("quarry_queue", QuarryShots::queue, s -> {}));
        // #534: the Jobs tab running with a map and jobs waiting, and a finished job's summary
        list.add(new Shot("quarry_jobs", QuarryShots::jobs, s -> {}));
        list.add(new Shot("quarry_done", QuarryShots::done, s -> {}));
        list.add(new Shot("quarry_forgotten", () -> running(QuarryMath.WYVERN, State.FORGOTTEN, 0), s -> {}));
        // part 4a: the Modules page
        list.add(new Shot("quarry_modules", QuarryShots::modules, s -> {}));
        list.add(new Shot("quarry_modules_creative", QuarryShots::modulesCreative, s -> {}));
        // #530: the All modules window over the Modules page (Draconic: Extra Head fits, Overclock gone)
        list.add(new Shot("quarry_modules_guide", SidePanel.exportOpen("modules", QuarryShots::modules), s -> {}));
        // #517: the Restore and Sides tabs
        list.add(new Shot("quarry_restore", QuarryShots::restore, s -> {}));
        // #527 redesign: the Restore tab without the module (greyed), and the Jobs tab while Restore fills
        list.add(new Shot("quarry_restore_no_module", QuarryShots::restoreNoModule, s -> {}));
        list.add(new Shot("quarry_filling", QuarryShots::filling, s -> {}));
        list.add(new Shot("quarry_sides", QuarryShots::sides, s -> {}));
        // #535: the Jobs tab's card with finds (no pause at a find now)
        list.add(new Shot("quarry_finds", QuarryShots::finds, s -> {}));
        // #535: the Quarry settings side window (Alerts, Beacon, Keep structures and geodes, Sound volume; #554: Heads)
        list.add(new Shot("quarry_options", SidePanel.exportOpen("quarry_settings", QuarryShots::finds), s -> {}));
        // #582: the Job reports window (two finished jobs), and the Jobs card with a live report (its tooltip)
        list.add(new Shot("quarry_reports", SidePanel.exportOpen("quarry_reports", QuarryShots::reports), s -> {}));
        // #582: the Jobs tab hovered: the card's tooltip with a live ore report, and an Up next row's tooltip (its full words)
        list.add(new Shot("quarry_jobs_card_tip", QuarryShots::jobsCardTip, s -> {}));
        list.add(new Shot("quarry_jobs_next_tip", QuarryShots::jobsNextTip, s -> {}));
        // #515: the Control panel open (With signal, no signal: paused by redstone), and the red Control tab it closes to
        list.add(new Shot("quarry_control", dev.restjack.draconicascension.ui.ControlPanel.exportOpen(QuarryShots::redstone), s -> {}));
        list.add(new Shot("quarry_redstone", QuarryShots::redstone, s -> {}));
        for (String w : new String[]{"settings", "info"})
            list.add(new Shot("quarry_" + w, SidePanel.exportOpen(w, () -> idle(QuarryMath.WYVERN)), s -> {}));
        return list;
    }

    /** Formed, no job: the lane settings (East, 8 chunks, down to Y 0), a third of its OP. */
    private static Screen idle(int tier) {
        QuarryTile t = tile(tier);
        t.dir.set((byte) QuarryMath.EAST);
        t.length.set(8);
        t.floor.set(0);
        ManagedBytes.set(t.state, State.IDLE.ordinal());
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() / 3);
        return open(t);
    }

    /** A job running North, 6 chunks long: chunk 5 of 12 (Draconic, 2 wide), layer Y 42. {@code held}: items waiting for room. */
    private static Screen running(int tier, State st, int held) {
        return open(runningTile(tier, st, held));
    }

    private static QuarryTile runningTile(int tier, State st, int held) {
        QuarryTile t = tile(tier);
        QuarryMath.Lane lane = new QuarryMath.Lane(QuarryMath.NORTH, QuarryMath.width(QuarryMath.Tuning.DEFAULT, tier), 6);
        t.length.set(6);
        t.jobOn.set(true);
        t.running.set(true);
        t.total.set(lane.total());
        t.index.set(4);
        t.layer.set(42);
        t.chunkX.set(-14);
        t.chunkZ.set(21);
        t.mined.set(183_204);
        t.costNow.set(QuarryMath.cost(QuarryMath.Tuning.DEFAULT, tier, 3));
        t.held.set(held);
        ManagedBytes.set(t.state, st.ordinal());
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() * 3 / 5);
        return t;
    }

    /** #515: the Draconic job paused by redstone: With signal and no signal (the export has no world). */
    private static Screen redstone() {
        QuarryTile t = runningTile(QuarryMath.DRACONIC, State.REDSTONE, 0);
        t.redstone.set((byte) dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.code(dev.restjack.draconicascension.ui.RedstoneControl.Mode.WITH_SIGNAL));
        return open(t);
    }

    /** #535: the Draconic job with three finds on its list (a spawner, storage, a structure), Beacon on, Alerts on problems. */
    private static Screen finds() {
        QuarryTile t = runningTile(QuarryMath.DRACONIC, State.RUNNING, 0);
        net.minecraft.nbt.CompoundTag all = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        l.add(find("spawner", "block.minecraft.spawner", 10, -20, 33));
        l.add(find("chest", "block.minecraft.chest", 12, -20, 35));
        l.add(find("structure", "#stronghold", 24, -30, 40));
        all.put("l", l);
        t.finds.set(all);
        t.alertMode.set((byte) dev.restjack.draconicascension.quarry.QuarryInfo.ALERTS_PROBLEMS);
        t.beacon.set(true);
        return open(t);
    }

    /** #582: the Draconic job with a live ore report and two finished jobs in the history. */
    private static Screen reports() {
        QuarryTile t = runningTile(QuarryMath.DRACONIC, State.RUNNING, 0);
        dev.restjack.draconicascension.quarry.QuarryReport r = liveReport(t);
        net.minecraft.nbt.CompoundTag h = new net.minecraft.nbt.CompoundTag();
        r.clear();
        for (int i = 0; i < 12; i++) r.ore("minecraft:coal_ore");
        h = dev.restjack.draconicascension.quarry.QuarryReport.push(h, r.save(40_960), QuarrySpecs.save(QuarryMath.Spec.DEFAULT), 36_000);
        h = dev.restjack.draconicascension.quarry.QuarryReport.push(h, t.report.get(), QuarrySpecs.save(QuarryMath.Spec.DEFAULT.withLane(QuarryMath.NORTH, 6, 0)), 144_000);
        t.reports.set(h);
        return open(t);
    }

    /** #582: a live ore report on {@code t}: four ore kinds, 183,204 blocks mined, 1,204 drops voided, 37 liquid sources. */
    private static dev.restjack.draconicascension.quarry.QuarryReport liveReport(QuarryTile t) {
        dev.restjack.draconicascension.quarry.QuarryReport r = new dev.restjack.draconicascension.quarry.QuarryReport();
        for (int i = 0; i < 23; i++) r.ore("minecraft:deepslate_diamond_ore");
        for (int i = 0; i < 4; i++) r.ore("minecraft:ancient_debris");
        for (int i = 0; i < 61; i++) r.ore("minecraft:deepslate_iron_ore");
        for (int i = 0; i < 2; i++) r.ore("minecraft:emerald_ore");
        r.voided(1_204);
        for (int i = 0; i < 37; i++) r.liquid();
        t.report.set(r.save(183_204));
        return r;
    }

    private static net.minecraft.nbt.CompoundTag find(String kind, String name, int x, int y, int z) {
        net.minecraft.nbt.CompoundTag f = new net.minecraft.nbt.CompoundTag();
        f.putString("kind", kind);
        f.putString("key", kind + x);
        f.putString("name", name);
        f.putInt("x", x);
        f.putInt("y", y);
        f.putInt("z", z);
        return f;
    }

    /** Wyvern, Box mode: 25 x 25 x 25 on the east side, its top level with the controller ({@code flatten}: Quick shape Flatten to Y 60, #586: the Flatten shape, level at Y 59). */
    private static Screen box(boolean flatten) {
        QuarryTile t = tile(QuarryMath.WYVERN);
        QuarryMath.Spec s = QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).onSide(QuarryMath.EAST).resized(25, 25, 25);
        if (flatten) s = QuarryMath.preset(s.withBox(s.side(), s.bx(), 60 - POS.getY(), s.bz(), s.bw(), s.boxTop() - (60 - POS.getY()) + 1, s.bl()),
                QuarryMath.FLATTEN, POS.getY(), 319);
        set(t, s);
        if (flatten) { // #586 fix: the server's estimate from the ground: low land a few blocks over the level, some trees
            long each = QuarryMath.cost(t.tuning(), QuarryMath.WYVERN, 1);
            long cut = 4_210, fill = 1_385;
            net.minecraft.nbt.CompoundTag d = new net.minecraft.nbt.CompoundTag();
            d.putLongArray("flat", new dev.restjack.draconicascension.quarry.QuarryFlatten.Estimate(cut, fill, cut * each,
                    fill * dev.restjack.draconicascension.quarry.QuarryRestore.blockCost(each, t.moduleCosts().restore()), 0, 0).save());
            d.putIntArray("flatAt", t.planOf(t.setup()).bounds());
            t.screenData.set(d);
        }
        ManagedBytes.set(t.state, State.IDLE.ordinal());
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() / 2);
        return open(t, QuarryScreen.SETUP);
    }

    /** Draconic, Tunnel mode: 5 x 5 going east, 96 long, its floor at Y 12, floor and lights on. */
    private static Screen tunnel() {
        QuarryTile t = tile(QuarryMath.DRACONIC);
        set(t, QuarryMath.Spec.DEFAULT.withMode(QuarryMath.TUNNEL).withLane(QuarryMath.EAST, 4, QuarryMath.FLOOR_BEDROCK)
                .withTunnel(5, 96, 12 - POS.getY(), true));
        ManagedBytes.set(t.state, State.IDLE.ordinal());
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() / 4);
        return open(t, QuarryScreen.SETUP);
    }

    /** That tunnel running with no blocks or torches next to it ({@code short_}): the second line says the floor is skipped. */
    private static Screen runningTunnel(State st, boolean short_) {
        QuarryTile t = tile(QuarryMath.DRACONIC);
        t.jobOn.set(true);
        t.running.set(true);
        ManagedBytes.set(t.jobMode, QuarryMath.TUNNEL);
        t.total.set(7);
        t.index.set(2);
        t.layer.set(15);
        t.chunkX.set(-12);
        t.chunkZ.set(24);
        t.mined.set(2_310);
        t.costNow.set(QuarryMath.cost(QuarryMath.Tuning.DEFAULT, QuarryMath.DRACONIC, 2));
        t.skipped.set(short_);
        ManagedBytes.set(t.state, st.ordinal());
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() / 2);
        return open(t, QuarryScreen.JOB);
    }

    /** Chaotic, the Jobs tab with no job (#534: was the Queue page): a box, a tunnel and a lane waiting. */
    private static Screen queue() {
        QuarryTile t = tile(QuarryMath.CHAOTIC);
        net.minecraft.nbt.CompoundTag q = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.ListTag jobs = new net.minecraft.nbt.ListTag();
        QuarryMath.Spec d = QuarryMath.Spec.DEFAULT;
        jobs.add(QuarrySpecs.save(d.withMode(QuarryMath.BOX).onSide(QuarryMath.SOUTH).resized(64, 40, 48)));
        jobs.add(QuarrySpecs.save(d.withMode(QuarryMath.TUNNEL).withLane(QuarryMath.WEST, 4, QuarryMath.FLOOR_BEDROCK).withTunnel(3, 200, -40, true)));
        jobs.add(QuarrySpecs.save(d.withLane(QuarryMath.NORTH, 6, 0)));
        q.put("jobs", jobs);
        t.queue.set(q);
        ManagedBytes.set(t.state, State.IDLE.ordinal());
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() / 3);
        return open(t, QuarryScreen.JOB);
    }

    /** A 4 x 3 lane map from chunk -14, 18 north: {@code done} chunks done, the next one being mined. */
    private static net.minecraft.nbt.CompoundTag laneMap(int done, boolean working) {
        int n = 12;
        int[] cx = new int[n], cz = new int[n], ore = new int[n], mn = new int[n];
        byte[] st = new byte[n];
        for (int i = 0; i < n; i++) {
            cx[i] = -15 + i % 3;
            cz[i] = 23 - i / 3;
            ore[i] = -1;
            st[i] = i < done ? QuarryTile.MAP_DONE : i == done && working ? QuarryTile.MAP_WORKING : QuarryTile.MAP_WAITING;
            mn[i] = i < done ? 15_270 : i == done && working ? 6_118 : 0;
        }
        net.minecraft.nbt.CompoundTag m = new net.minecraft.nbt.CompoundTag();
        m.putIntArray("cx", cx);
        m.putIntArray("cz", cz);
        m.putByteArray("st", st);
        m.putIntArray("ore", ore);
        m.putIntArray("mn", mn);
        return m;
    }

    /** #534, the Jobs tab: a Chaotic lane north, 4 x 3 chunks, chunk 5 of 12 at 38%, two jobs waiting. */
    private static Screen jobs() {
        return open(jobsTile(), QuarryScreen.JOB);
    }

    private static QuarryTile jobsTile() {
        QuarryTile t = runningTile(QuarryMath.CHAOTIC, State.RUNNING, 0);
        QuarryMath.Spec lane = QuarryMath.Spec.DEFAULT.withLane(QuarryMath.NORTH, 4, QuarryMath.FLOOR_BEDROCK);
        t.jobSpec.set(QuarrySpecs.save(lane));
        t.total.set(12);
        t.map.set(laneMap(4, true));
        ManagedBytes.set(t.fill, 8);
        t.workTicks.set(20 * 60 * 9);
        net.minecraft.nbt.CompoundTag q = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.ListTag jobs = new net.minecraft.nbt.ListTag();
        jobs.add(QuarrySpecs.save(QuarryMath.Spec.DEFAULT.withMode(QuarryMath.BOX).onSide(QuarryMath.SOUTH).resized(64, 40, 48)));
        jobs.add(QuarrySpecs.save(QuarryMath.Spec.DEFAULT.withLane(QuarryMath.EAST, 6, 0)));
        q.put("jobs", jobs);
        t.queue.set(q);
        return t;
    }

    /** #582: the {@link #jobs} tab with a live ore report, the mouse on the card: its tooltip with the report. */
    private static Screen jobsCardTip() {
        QuarryTile t = jobsTile();
        liveReport(t);
        return open(t, QuarryScreen.JOB, l -> l.lines[2]);
    }

    /** #582: the {@link #jobs} tab, the mouse on the first Up next row (the box, cut off): its tooltip with the full words. */
    private static Screen jobsNextTip() {
        return open(jobsTile(), QuarryScreen.JOB, l -> l.row(0, true).text());
    }

    /** #534: the Jobs tab after that lane finished: the summary and the map all done, nothing waiting. */
    private static Screen done() {
        QuarryTile t = tile(QuarryMath.CHAOTIC);
        t.finished.set(true);
        t.done.set(QuarryTile.doneTag(QuarrySpecs.save(QuarryMath.Spec.DEFAULT.withLane(QuarryMath.NORTH, 4, QuarryMath.FLOOR_BEDROCK)), 12, 183_240, false, 20L * 60 * 26, 1_250_000_000L));
        t.map.set(laneMap(12, false));
        ManagedBytes.set(t.state, State.FINISHED.ordinal());
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() / 2);
        return open(t, QuarryScreen.JOB);
    }

    /** Draconic, the Modules page: Fortune II, Shears, Filter (5 boxes copied, switched off) and a Speed in 4 of its 6 slots; #530: Sound 50%. */
    private static Screen modules() {
        QuarryTile t = tile(QuarryMath.DRACONIC);
        net.minecraft.nbt.CompoundTag m = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.ListTag items = new net.minecraft.nbt.ListTag();
        for (String id : new String[]{"item_draconic_laser_fortune", "item_drake_laser_shears", "item_drake_laser_filter", "quarry_module_speed"})
            items.add(net.minecraft.nbt.StringTag.valueOf("draconicascension:" + id));
        m.put("items", items);
        net.minecraft.nbt.ListTag off = new net.minecraft.nbt.ListTag();
        off.add(net.minecraft.nbt.StringTag.valueOf("filter"));
        m.put("off", off);
        java.util.List<dev.restjack.draconicascension.laserdrill.LaserFilter.Rule> rules = new java.util.ArrayList<>();
        String[] ids = {"minecraft:cobblestone", "minecraft:cobbled_deepslate", "minecraft:dirt", "minecraft:gravel", "minecraft:andesite"};
        for (int i = 0; i < ids.length; i++) rules.add(new dev.restjack.draconicascension.laserdrill.LaserFilter.Rule(i, ids[i], "",
                dev.restjack.draconicascension.laserdrill.LaserFilter.VOID));
        dev.restjack.draconicascension.laserdrill.LaserFilters.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,
                new dev.restjack.draconicascension.laserdrill.LaserFilter.Filter(true, dev.restjack.draconicascension.laserdrill.LaserFilter.CHEST, rules))
                .result().ifPresent(f -> m.put("filter", f));
        t.mods.set(m);
        ManagedBytes.set(t.volume, 50);
        ManagedBytes.set(t.state, State.IDLE.ordinal());
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() / 2);
        return open(t, QuarryScreen.MODULES);
    }

    /** Creative, the Modules page: every module built in, Fortune, Shears, Filter and Restore switched off, the rest on. */
    private static Screen modulesCreative() {
        QuarryTile t = tile(QuarryMath.CREATIVE);
        net.minecraft.nbt.CompoundTag m = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.ListTag off = new net.minecraft.nbt.ListTag();
        for (String k : new String[]{"fortune", "shears", "filter", "restore"}) off.add(net.minecraft.nbt.StringTag.valueOf(k));
        m.put("off", off);
        t.mods.set(m);
        ManagedBytes.set(t.state, State.IDLE.ordinal());
        return open(t, QuarryScreen.MODULES);
    }

    /** A Draconic one with the Restore module (shots of #517). */
    private static QuarryTile restoreTile() {
        QuarryTile t = tile(QuarryMath.DRACONIC);
        net.minecraft.nbt.CompoundTag m = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.ListTag items = new net.minecraft.nbt.ListTag();
        items.add(net.minecraft.nbt.StringTag.valueOf("draconicascension:item_wyvern_laser_restore"));
        m.put("items", items);
        t.mods.set(m);
        ManagedBytes.set(t.state, State.IDLE.ordinal());
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() / 2);
        return t;
    }

    /**
     * #527 redesign, the Restore tab: Put land back As it digs, Fill with Like before; needs and has: dirt 280 needed,
     * 105 to hand (short, stone fills in), stone 7,898 needed, 424,552 to hand.
     */
    private static Screen restore() {
        QuarryTile t = restoreTile();
        t.restoreSet.set(QuarryTile.restoreTag(dev.restjack.draconicascension.quarry.QuarryRestoreSettings.DEFAULT
                .withPutBack(dev.restjack.draconicascension.quarry.QuarryRestoreSettings.PUT_AS_DIGS)));
        restoreNumbers(t);
        return open(t, QuarryScreen.RESTORE);
    }

    private static void restoreNumbers(QuarryTile t) {
        net.minecraft.nbt.CompoundTag d = new net.minecraft.nbt.CompoundTag();
        d.putLongArray("need", new long[]{280, 7_898, 0});
        d.putLongArray("have", new long[]{105, 424_552});
        t.screenData.set(d);
    }

    /** #527 redesign: the same tab on a Draconic one without the Restore module: both switches and Restore greyed. */
    private static Screen restoreNoModule() {
        QuarryTile t = tile(QuarryMath.DRACONIC);
        ManagedBytes.set(t.state, State.IDLE.ordinal());
        restoreNumbers(t);
        return open(t, QuarryScreen.RESTORE);
    }

    /**
     * #527 redesign: the Jobs tab while Restore fills a 12-chunk area: chunk 4 of 12, filled 3,200 of 8,100 blocks
     * (39%), the map with three chunks filled and one at work.
     */
    private static Screen filling() {
        QuarryTile t = restoreTile();
        t.jobOn.set(true);
        t.running.set(true);
        t.fillJob.set(true);
        t.filled.set(3_200);
        t.fillTotal.set(8_100);
        t.total.set(12);
        t.chunkX.set(-14);
        t.chunkZ.set(21);
        t.costNow.set(QuarryMath.cost(QuarryMath.Tuning.DEFAULT, QuarryMath.DRACONIC, 1));
        int[] cx = new int[12], cz = new int[12], ore = new int[12];
        byte[] st = new byte[12];
        for (int i = 0; i < 12; i++) {
            cx[i] = -14 + i % 4;
            cz[i] = 21 + i / 4;
            ore[i] = -1;
            st[i] = i < 3 ? QuarryTile.MAP_DONE : i == 3 ? QuarryTile.MAP_WORKING : QuarryTile.MAP_WAITING;
        }
        net.minecraft.nbt.CompoundTag m = new net.minecraft.nbt.CompoundTag();
        m.putIntArray("cx", cx);
        m.putIntArray("cz", cz);
        m.putByteArray("st", st);
        m.putIntArray("ore", ore);
        t.map.set(m);
        ManagedBytes.set(t.state, State.RESTORING.ordinal());
        return open(t, QuarryScreen.JOB);
    }

    /**
     * #517, the Sides tab: a Rift Vault under a casing (Both), a barrel beside one (Out), a chest set to In and a Rift
     * Tank set to Off. The export has no world: the blocks are drawn from their ids (a chest draws no model there).
     */
    private static Screen sides() {
        QuarryTile t = restoreTile();
        net.minecraft.nbt.CompoundTag d = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.ListTag n = new net.minecraft.nbt.ListTag();
        Object[][] ns = {{-1, -1, 1, "draconicascension:draconic_rift_vault", 1, 3}, {2, 0, 0, "minecraft:barrel", 1, 2},
                {0, 0, -2, "minecraft:chest", 1, 1}, {1, 1, -1, "draconicascension:draconic_rift_tank", 2, 0}};
        for (Object[] e : ns) {
            net.minecraft.nbt.CompoundTag c = new net.minecraft.nbt.CompoundTag();
            c.putInt("p", dev.restjack.draconicascension.quarry.QuarrySides.key((int) e[0], (int) e[1], (int) e[2]));
            c.putString("b", (String) e[3]);
            c.putByte("k", (byte) (int) e[4]);
            c.putByte("m", (byte) (int) e[5]);
            n.add(c);
        }
        d.put("n", n);
        t.screenData.set(d);
        return open(t, QuarryScreen.SIDES);
    }

    private static void set(QuarryTile t, QuarryMath.Spec s) {
        ManagedBytes.set(t.mode, s.mode());
        ManagedBytes.set(t.dir, s.dir());
        t.length.set(s.length());
        t.floor.set(s.floor());
        ManagedBytes.set(t.side, s.side());
        t.bx.set(s.bx());
        t.by.set(s.by());
        t.bz.set(s.bz());
        t.bw.set(s.bw());
        t.bh.set(s.bh());
        t.bl.set(s.bl());
        ManagedBytes.set(t.tsize, s.tsize());
        t.tlength.set(s.tlength());
        t.ty.set(s.ty());
        t.lights.set(s.lights());
    }

    /** A Drake controller with its casings not all in place: "Not formed". */
    private static Screen notFormed() {
        QuarryTile t = tile(QuarryMath.DRAKE);
        t.formed.set(false);
        ManagedBytes.set(t.state, State.NOT_FORMED.ordinal());
        return open(t);
    }

    private static QuarryTile tile(int tier) {
        QuarryTile t = new QuarryTile(POS, Quarries.CONTROLLERS.get(tier).get().defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
        };
        t.formed.set(true);
        return t;
    }

    private static Screen open(QuarryTile tile) {
        return open(tile, tile.jobOn.get() ? QuarryScreen.JOB : QuarryScreen.SETUP);
    }

    private static Screen open(QuarryTile tile, int page) {
        Inventory inv = ScreenExport.noPlayerInventory();
        return new QuarryScreen.Screen(new QuarryMenu(0, inv, tile), inv, tile.getBlockState().getBlock().getName(), page);
    }

    /**
     * #582: as {@link #open(QuarryTile, int)}, drawn as if the mouse were on the Jobs tab's part {@code where} (the export
     * draws with the mouse off the screen): the element under that point draws its own tooltip there, as on a real hover.
     */
    private static Screen open(QuarryTile tile, int page, java.util.function.Function<QuarryJobLayout, QuarryJobLayout.Rect> where) {
        Inventory inv = ScreenExport.noPlayerInventory();
        return new TipScreen(new QuarryMenu(0, inv, tile), inv, tile.getBlockState().getBlock().getName(), page, where);
    }

    /**
     * #582: the screen of {@link #open(QuarryTile, int, java.util.function.Function)}. It keeps the box its tooltip was
     * drawn in (Brandon's Core draws the background through {@code toolTipBackground}), so the export crop holds the
     * whole tooltip, not only the block window.
     */
    private static final class TipScreen extends QuarryScreen.Screen implements ScreenExport.DrawsTooltip {
        private final java.util.function.Function<QuarryJobLayout, QuarryJobLayout.Rect> where;
        private ExportCrop.Box tip;

        TipScreen(QuarryMenu menu, Inventory inv, net.minecraft.network.chat.Component title, int page,
                  java.util.function.Function<QuarryJobLayout, QuarryJobLayout.Rect> where) {
            super(menu, inv, title, page);
            this.where = where;
        }

        @Override
        public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTicks) {
            super.extractRenderState(g, mouseX, mouseY, partialTicks);
            GuiElement<?> root = getModularGui().getRoot();
            QuarryJobLayout.Rect r = where.apply(QuarryScreen.jobLayout());
            double x = root.xMin() + r.x() + Math.min(r.w() / 2, 40), y = root.yMin() + r.y() + r.h() / 2.0;
            GuiElement<?> e = under(root, x, y);
            if (e == null) return;
            e.renderTooltip(new GuiRender(net.minecraft.client.Minecraft.getInstance(), g) {
                @Override
                public void toolTipBackground(double x0, double y0, double w, double h, int c1, int c2, int c3, int c4, boolean b) {
                    tip = new ExportCrop.Box(x0, y0, x0 + w, y0 + h);
                    super.toolTipBackground(x0, y0, w, h, c1, c2, c3, c4, b);
                }
            }, x, y);
        }

        @Override
        public ExportCrop.Box tooltipBox() {
            return tip;
        }
    }

    /** The last drawn (topmost) shown element with a tooltip under {@code x, y}, or null. */
    private static GuiElement<?> under(GuiElement<?> e, double x, double y) {
        GuiElement<?> found = null;
        for (GuiElement<?> c : e.getChildren()) {
            if (!c.isEnabled()) continue;
            if (c.getTooltip() != null && x >= c.xMin() && x < c.xMax() && y >= c.yMin() && y < c.yMax()) found = c;
            GuiElement<?> d = under(c, x, y);
            if (d != null) found = d;
        }
        return found;
    }
}
