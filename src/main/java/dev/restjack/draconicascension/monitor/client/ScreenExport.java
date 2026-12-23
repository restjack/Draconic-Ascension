package dev.restjack.draconicascension.monitor.client;

import codechicken.lib.data.MCDataOutput;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiContainer;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiScreen;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.mojang.blaze3d.platform.NativeImage;
import dev.restjack.draconicascension.DAContent;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.export.ExportCrop;
import dev.restjack.draconicascension.export.ExportFilter;
import dev.restjack.draconicascension.export.ExportPin;
import dev.restjack.draconicascension.export.ExportWindow;
import dev.restjack.draconicascension.export.client.HiddenExportWindow;
import dev.restjack.draconicascension.monitor.CoreMonitorGui;
import dev.restjack.draconicascension.monitor.CoreMonitorLogic;
import dev.restjack.draconicascension.monitor.ExportComponents;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.monitor.CoreMonitorMenu;
import dev.restjack.draconicascension.monitor.TileCoreMonitor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Dev tool (owner 2026-11-28): in-game screenshots of DA's screens, one per page, for the wiki's web rebuilds.
 * Does nothing unless {@code screen-export.request} sits in the game folder (in dev: {@code run/client}). Then, on the
 * first title screen, it sets a 1280x720 window at GUI scale 2 and, shot by shot, draws each screen in place of the
 * title screen on sample data (no world, no player, no server; packets to the server are dropped). Each shot is cropped
 * to the screen's window plus a 4 GUI pixel margin and saved as {@code screen-export/<name>.png}; then it deletes the
 * request and quits. With {@code tools/run_client_export.py --hidden} the window stays hidden ({@link HiddenExportWindow}).
 * #282: an open Settings or Info window that grows past the screen's window is in the picture too ({@link ExportCrop});
 * the title panorama behind the shots stands still, so two runs of one build give the same PNGs; and with
 * {@code --hang} (dev, {@link ExportWindow#HANG_ENV}) the export stops on purpose before the first shot, to show the
 * script's watchdog ends it. While each shot's frame is drawn, Minecraft's millisecond clock stands still (the enchant
 * glint) and animated atlas sprites (lava, water) are held at their first frame, so every run draws the same pixels.
 * A non-empty request file lists name prefixes, one per line, to export only those shots
 * ({@link ExportFilter}). With {@code shape-export.request} there too, the shape export runs first, then this one.
 * <p>
 * Screens are drawn, not opened with setScreen: their tick needs a world and a player (container screens) or closes the
 * screen when the block is missing. Shots come from {@link #SOURCES}: classes with {@code public static List<Shot>
 * shots()}, looked up by name so a missing one is skipped.
 */
public final class ScreenExport {
    /**
     * One picture: file name (no extension), how to build the screen (same supplier = same screen), how to pick its page.
     * #409: {@code player}, when set, gives the stand-in player the screen was built for; while the screen is set up,
     * ticked and drawn, that player and its level stand in for {@code mc.player} and {@code mc.level} (Draconic's item
     * screens read both), and both go back to what they were (none at the title screen) right after.
     */
    public record Shot(String name, Supplier<Screen> make, Consumer<Screen> page, Supplier<net.minecraft.client.player.LocalPlayer> player) {
        public Shot(String name, Supplier<Screen> make, Consumer<Screen> page) {
            this(name, make, page, null);
        }
    }

    /**
     * #582: a screen that draws a tooltip of its own for the export (the mouse is off the screen there) says where it
     * drew it, in GUI pixels, or null for none; {@link #cropPixels} grows the picture to hold it, as for an open window.
     */
    public interface DrawsTooltip {
        ExportCrop.Box tooltipBox();
    }

    private static final String[] SOURCES = {
            "dev.restjack.draconicascension.rift.client.RiftShots",
            "dev.restjack.draconicascension.gadget.client.GadgetShots",
            "dev.restjack.draconicascension.gadget.client.PedestalShots",
            "dev.restjack.draconicascension.gadget.client.TabletShots",
            "dev.restjack.draconicascension.riftcharge.client.ChargeShots",
            "dev.restjack.draconicascension.tank.client.TankShots",
            "dev.restjack.draconicascension.fieldcrystal.client.FieldShots",
            "dev.restjack.draconicascension.catalyst.client.CatalystShots",
            "dev.restjack.draconicascension.catalyst.client.NetworkMapShots",
            "dev.restjack.draconicascension.ward.client.WardShots",
            "dev.restjack.draconicascension.fusion.FusionShots",
            "dev.restjack.draconicascension.solar.client.SolarShots",
            "dev.restjack.draconicascension.generator.client.GeneratorShots",
            "dev.restjack.draconicascension.grinder.client.GrinderShots",
            "dev.restjack.draconicascension.spawner.client.SpawnerShots",
            "dev.restjack.draconicascension.enchanter.client.EnchanterShots", // #422
            "dev.restjack.draconicascension.celestial.client.CelestialShots",
            "dev.restjack.draconicascension.gadget.client.SensorShots",
            "dev.restjack.draconicascension.vault.client.VaultShots",
            "dev.restjack.draconicascension.deco.client.LightShots",
            "dev.restjack.draconicascension.nexus.client.NexusShots",
            "dev.restjack.draconicascension.weave.client.WeaveCardShots", // #351
            "dev.restjack.draconicascension.laserdrill.client.LaserShots", // #390: after the others, so the shots before it stay as they were
            "dev.restjack.draconicascension.export.client.DeShots", // #409: Draconic Evolution's item screens (prefix de_)
            "dev.restjack.draconicascension.ui.ChannelPickerShots", // #391: the shared channel pick page (prefix channel_picker)
            "dev.restjack.draconicascension.repair.client.RepairShots", // #421: the Repair Station (after the others, so their shots stay as they were)
            "dev.restjack.draconicascension.lance.client.LanceShots", // #428: the Chaos Lance icons, the Creative one too (last, so the others stay as they were)
            "dev.restjack.draconicascension.disenchanter.client.DisenchanterShots", // #499: the Disenchanter (after the others, so their shots stay as they were)
            "dev.restjack.draconicascension.shield.client.ShieldShots", // #506: the Shield Gauntlet's settings screen (last, so the others stay as they were)
            "dev.restjack.draconicascension.quarry.client.QuarryShots", // #511: the Quarry Controller (last, so the others stay as they were)
            "dev.restjack.draconicascension.chrono.client.ChronoShots", // #512: the Chrono Crystal (last, so the others stay as they were)
            "dev.restjack.draconicascension.gadget.client.CompanionShots", // #671: the Crystal Companion's screen (last, so the others stay as they were)
    };
    private static final int WARMUP = 30, PER_SHOT = 10, TAIL = 30, MARGIN = 4;
    /** #282: the panorama's fixed turn (degrees) behind every shot, so the background is the same in every run. */
    private static final float PANORAMA_SPIN = 0F;
    private static boolean active, done, hang;
    private static final List<Shot> shots = new ArrayList<>();
    private static Screen screen;
    private static Supplier<Screen> made;
    private static int frame, index = -1;
    private static Path dir;
    /** #282: Minecraft's clock, fixed from just before a shot's frame is drawn until just after (see {@link #onFramePre}). */
    private static final ExportPin<net.minecraft.util.TimeSource.NanoTimeSource> FRAME_TIME =
            new ExportPin<>(() -> net.minecraft.util.Util.timeSource, t -> net.minecraft.util.Util.timeSource = t);

    private ScreenExport() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ScreenExport::onInit);
        NeoForge.EVENT_BUS.addListener(ScreenExport::onRender);
        NeoForge.EVENT_BUS.addListener(ScreenExport::onFramePre);
        NeoForge.EVENT_BUS.addListener(ScreenExport::onFrame);
    }

    /** True while an export runs: screens and clients can use it to skip world-only work. */
    public static boolean running() {
        return active;
    }

    private static void onInit(ScreenEvent.Init.Post event) {
        if (active || done || !(event.getScreen() instanceof TitleScreen)) return;
        Minecraft mc = Minecraft.getInstance();
        dir = mc.gameDirectory.toPath();
        Path request = dir.resolve("screen-export.request");
        if (!Files.exists(request)) return;
        active = true;
        ScreenClock.fix(true); // #282: screen animations stand still, so every run draws the same frame
        hang = ExportWindow.hang(System.getenv(ExportWindow.HANG_ENV), name -> Files.exists(dir.resolve(name)));
        try {
            List<String> only = new java.util.ArrayList<>(ExportFilter.prefixes(Files.readAllLines(request)));
            // #196: variant lines (dev only): "theme=dark|light", "font=pixel|smooth", "scale=N"; the rest are prefixes
            int scale = 2;
            for (java.util.Iterator<String> it = only.iterator(); it.hasNext(); ) {
                String line = it.next();
                if (line.startsWith("theme=")) com.brandon3055.brandonscore.BCConfig.darkMode = line.endsWith("dark");
                else if (line.startsWith("font=")) dev.restjack.draconicascension.LookConfig.exportSmooth = line.endsWith("smooth");
                else if (line.startsWith("scale=")) scale = Integer.parseInt(line.substring(6).trim());
                else continue;
                it.remove();
            }
            Files.createDirectories(dir.resolve("screen-export"));
            bindItemComponents();
            shots.addAll(ExportFilter.pick(allShots(), Shot::name, only));
            DraconicAscension.LOG.info("Screen export: {} shots", shots.size());
            mc.getWindow().setWindowed(ExportWindow.WIDTH, ExportWindow.HEIGHT);
            mc.options.guiScale().set(scale);
            mc.resizeGui();
            // #274: a hidden run holds the render size at 1280x720 whatever the hidden window's size
            if (HiddenExportWindow.active()) HiddenExportWindow.pin(mc);
        } catch (Exception e) {
            DraconicAscension.LOG.error("Screen export failed to start", e);
            finish();
        }
    }

    /**
     * Item stacks need their default data components, which the game binds only when a world's registries load
     * ("Components not bound yet"). Bind them the way the server does, over the vanilla registry lookup. Then every
     * other entry (fluids for the Rift Tank shots, #226) gets the empty map a world load gives it.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void bindItemComponents() {
        // ponytail: one build per entry (the vanilla lookup has no tags, so tag-based components fail validation);
        // an item that fails gets name + model + stack size only, enough to draw it.
        try {
            var all = net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_INITIALIZERS;
            var lookup = net.minecraft.data.registries.VanillaRegistries.createLookup();
            List<?> entries = (List<?>) getField(all, net.minecraft.core.component.DataComponentInitializers.class, "initializers");
            java.util.Map<net.minecraft.core.Holder.Reference<?>, net.minecraft.core.component.DataComponentMap> maps = new java.util.HashMap<>();
            int ok = 0, fallback = 0;
            for (Object entry : entries) {
                var keyM = entry.getClass().getDeclaredMethod("key");
                var initM = entry.getClass().getDeclaredMethod("initializer");
                keyM.setAccessible(true);
                initM.setAccessible(true);
                net.minecraft.resources.ResourceKey key = (net.minecraft.resources.ResourceKey) keyM.invoke(entry);
                var one = new net.minecraft.core.component.DataComponentInitializers();
                one.add(key, (net.minecraft.core.component.DataComponentInitializers.Initializer) initM.invoke(entry));
                try {
                    for (var pending : one.build(lookup)) {
                        ((net.minecraft.core.component.DataComponentInitializers.PendingComponents<Object>) pending).forEach((holder, map) -> {
                            if (holder.key().equals(key)) maps.put(holder, map);
                        });
                    }
                    ok++;
                } catch (Throwable e) {
                    var holder = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(key).orElse(null);
                    if (holder instanceof net.minecraft.core.Holder.Reference<?> ref && ref.value() instanceof net.minecraft.world.item.Item item) {
                        maps.put(ref, net.minecraft.core.component.DataComponentMap.builder()
                                .set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 64)
                                .set(net.minecraft.core.component.DataComponents.ITEM_NAME, Component.translatable(item.getDescriptionId()))
                                .set(net.minecraft.core.component.DataComponents.ITEM_MODEL, key.identifier())
                                .build());
                        fallback++;
                    }
                }
            }
            maps.forEach((holder, map) -> holder.bindComponents(map));
            DraconicAscension.LOG.info("Screen export: bound components for {} entries, {} with the plain fallback", ok, fallback);
        } catch (Throwable e) {
            DraconicAscension.LOG.error("Screen export: could not bind item components; shots with items will fail", e);
        }
        // #226: fluids (and every other entry with no initializer) get the empty map a world load gives them, so
        // new FluidStack(...) works in the Rift Tank shots
        try {
            DraconicAscension.LOG.info("Screen export: bound empty components for {} other entries", ExportComponents.bindMissing());
        } catch (Throwable e) {
            DraconicAscension.LOG.error("Screen export: could not bind the other components; shots with fluids will fail", e);
        }
    }

    private static List<Shot> allShots() {
        List<Shot> all = new ArrayList<>(coreMonitorShots());
        for (String name : SOURCES) {
            try {
                @SuppressWarnings("unchecked")
                List<Shot> list = (List<Shot>) Class.forName(name).getMethod("shots").invoke(null);
                all.addAll(list);
            } catch (ClassNotFoundException e) {
                DraconicAscension.LOG.info("Screen export: no {}", name);
            } catch (Throwable e) {
                DraconicAscension.LOG.error("Screen export: {} failed", name, e);
            }
        }
        return all;
    }

    /** Draws the current shot's screen instead of the title screen. */
    private static void onRender(ScreenEvent.Render.Pre event) {
        if (!active || screen == null || !(event.getScreen() instanceof TitleScreen)) return;
        event.setCanceled(true);
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        try {
            Shot shot = index >= 0 && index < shots.size() ? shots.get(index) : null;
            if (screen.width != w || screen.height != h) {
                if (shot == null) screen.init(w, h);
                else try (InWorld iw = InWorld.enter(shot)) {
                    screen.init(w, h);
                }
            }
            // Brandon's Core draws items through item(owner = mc.player, ...), which needs a player with a level.
            boolean own = shot != null && shot.player() != null; // #409: the shot's own player and level
            var level0 = mc.level;
            if (own) {
                mc.player = shot.player().get();
                mc.level = (net.minecraft.client.multiplayer.ClientLevel) mc.player.level();
            } else {
                mc.player = standInPlayer();
            }
            int bcTicks = com.brandon3055.brandonscore.client.BCClientEventHandler.elapsedTicks;
            var timeSource = net.minecraft.util.Util.timeSource;
            try {
                pinLibraryClocks();
                screen.extractRenderStateWithTooltipAndSubtitles(event.getGuiGraphics(), -1000, -1000, ScreenClock.partialTick(event.getPartialTick()));
            } finally {
                com.brandon3055.brandonscore.client.BCClientEventHandler.elapsedTicks = bcTicks;
                net.minecraft.util.Util.timeSource = timeSource;
                mc.player = null;
                mc.level = level0;
                freezePanorama(mc);
            }
        } catch (Throwable e) {
            DraconicAscension.LOG.error("Screen export: {} failed to draw", index < shots.size() ? shots.get(index).name() : "?", e);
            screen = null;
        }
    }

    /**
     * #282: the panorama turns with real time, so its angle differed from run to run (and hidden vs visible). If the
     * screen drew it this frame, it is drawn at {@link #PANORAMA_SPIN} instead. Export only: this runs from the export's
     * draw hook.
     */
    private static void freezePanorama(Minecraft mc) {
        var gui = mc.gameRenderer.getGameRenderState().guiRenderState;
        if (gui.panoramaRenderState != null) gui.panoramaRenderState = new net.minecraft.client.renderer.state.gui.PanoramaRenderState(PANORAMA_SPIN);
    }

    /**
     * #282: the clocks that library code reads while a screen draws, set to {@link ScreenClock}'s fixed values for the
     * draw only (the caller puts them back): Brandon's Core's tick counter (the energy bar's moving shine) and
     * Minecraft's {@code Util.getMillis} (scrolling long text, the text cursor). Our own code reads {@link ScreenClock}.
     */
    private static void pinLibraryClocks() {
        com.brandon3055.brandonscore.client.BCClientEventHandler.elapsedTicks = ScreenClock.ticks(0);
        net.minecraft.util.Util.timeSource = fixedTime();
    }

    /** {@link ScreenClock#millis()} as a Minecraft time source (fixed in export mode). */
    private static net.minecraft.util.TimeSource.NanoTimeSource fixedTime() {
        long nanos = ScreenClock.millis() * 1_000_000L;
        return () -> nanos;
    }

    /**
     * #282, just before a shot's frame is drawn (the screen's draw list is built by now; the GUI batches are drawn next):
     * <ul>
     * <li>Minecraft's clock ({@code Util.timeSource}) is fixed until {@link #onFrame}. The enchant glint's texture matrix
     * ({@code TextureTransform.setupGlintTexturing}) reads {@code Util.getMillis} when the item batch is drawn, which is
     * after the per-screen pin in {@link #onRender} is lifted, so the glint moved between runs.</li>
     * <li>Animated atlas sprites (lava, water) go back to their first frame. They step once per client tick, and a hidden
     * run does a different number of ticks before each shot than a visible one.</li>
     * </ul>
     * Gated by {@link ExportPin#shotFrame}: only while the export runs, a shot's screen is up and no loading overlay is
     * drawn. Normal play never gets here past that check.
     */
    private static void onFramePre(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (!ExportPin.shotFrame(active, screen != null, mc.getOverlay() != null)) return;
        FRAME_TIME.hold(fixedTime());
        holdSpriteFrames(mc);
    }

    private static java.lang.reflect.Field atlasStates, stateFrame, stateSubFrame, stateDirty;
    private static java.lang.reflect.Method atlasUpload;
    private static boolean spritesFailed;

    /**
     * #282: every animated sprite of every texture atlas back to frame 0 (start of its first frame), then drawn into the
     * atlas, so a shot shows the same lava and water in every run. Vanilla's own fields, reached by reflection; if they
     * are missing the export logs it once and goes on with moving sprites.
     */
    private static void holdSpriteFrames(Minecraft mc) {
        if (spritesFailed) return;
        try {
            if (atlasUpload == null) {
                Class<?> atlas = net.minecraft.client.renderer.texture.TextureAtlas.class, state = net.minecraft.client.renderer.texture.SpriteContents.AnimationState.class;
                atlasStates = atlas.getDeclaredField("animatedTexturesStates");
                stateFrame = state.getDeclaredField("frame");
                stateSubFrame = state.getDeclaredField("subFrame");
                stateDirty = state.getDeclaredField("isDirty");
                java.lang.reflect.Method upload = atlas.getDeclaredMethod("uploadAnimationFrames");
                for (var a : new java.lang.reflect.AccessibleObject[]{atlasStates, stateFrame, stateSubFrame, stateDirty, upload}) a.setAccessible(true);
                atlasUpload = upload;
            }
            var all = (java.util.Map<?, ?>) getField(mc.getTextureManager(), net.minecraft.client.renderer.texture.TextureManager.class, "byPath");
            for (Object t : List.copyOf(all.values())) {
                if (!(t instanceof net.minecraft.client.renderer.texture.TextureAtlas atlas)) continue;
                List<?> states = (List<?>) atlasStates.get(atlas);
                if (states.isEmpty()) continue;
                for (Object s : states) {
                    stateFrame.setInt(s, 0);
                    stateSubFrame.setInt(s, 0);
                    stateDirty.setBoolean(s, true);
                }
                atlasUpload.invoke(atlas);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            spritesFailed = true;
            DraconicAscension.LOG.error("Screen export: could not hold animated sprites; lava and water may differ between runs", e);
        }
    }

    /**
     * #282 watchdog test ({@code run_client_export.py --hang --stall 30}): the render thread stops here for good, so the
     * log stands still and the script must kill the game. Only with {@link ExportWindow#HANG_ENV} and a request file.
     */
    private static void hangOnPurpose() {
        DraconicAscension.LOG.warn("Screen export: hanging on purpose ({} is set); the watchdog should stop the game", ExportWindow.HANG_ENV);
        while (true) {
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                // keep hanging: only the watchdog ends this run
            }
        }
    }

    /** After each finished frame: next shot, a few frames to settle (ticking the GUI), grab and crop the framebuffer. */
    private static void onFrame(RenderFrameEvent.Post event) {
        FRAME_TIME.release(); // #282: the frame is drawn; Minecraft's clock runs again
        if (!active || Minecraft.getInstance().getOverlay() != null) return; // wait out the loading overlay
        int f = ++frame - WARMUP;
        if (f < 0) return;
        if (hang) hangOnPurpose();
        int i = f / PER_SHOT, k = f % PER_SHOT;
        if (i >= shots.size()) {
            screen = null;
            if (f >= shots.size() * PER_SHOT + TAIL) finish();
            return;
        }
        Shot shot = shots.get(i);
        try {
            if (k == 0) {
                index = i;
                boolean fresh = shot.make() != made || screen == null;
                if (fresh) {
                    made = shot.make();
                    screen = shot.make().get();
                }
                try (InWorld w = InWorld.enter(shot)) {
                    if (fresh) {
                        Minecraft mc = Minecraft.getInstance();
                        screen.init(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
                    }
                    shot.page().accept(screen);
                }
            } else if (screen != null) {
                ModularGui gui = gui(screen);
                if (gui != null) try (InWorld w = InWorld.enter(shot)) {
                    gui.tick();
                }
            }
            if (k == PER_SHOT - 1 && screen != null) try (InWorld w = InWorld.enter(shot)) {
                capture(shot.name(), screen);
            }
        } catch (Throwable e) {
            DraconicAscension.LOG.error("Screen export: shot {} failed", shot.name(), e);
            screen = null;
            made = null;
        }
    }

    /**
     * #409: for a shot with its own player ({@link Shot#player}), that player and its level stand in for
     * {@code mc.player} and {@code mc.level} until {@link #close}; for any other shot it does nothing. Export only.
     */
    private record InWorld(net.minecraft.client.player.LocalPlayer player0, net.minecraft.client.multiplayer.ClientLevel level0, boolean set)
            implements AutoCloseable {
        static InWorld enter(Shot shot) {
            Minecraft mc = Minecraft.getInstance();
            InWorld w = new InWorld(mc.player, mc.level, shot.player() != null);
            if (w.set) {
                mc.player = shot.player().get();
                mc.level = (net.minecraft.client.multiplayer.ClientLevel) mc.player.level();
            }
            return w;
        }

        @Override
        public void close() {
            if (!set) return;
            Minecraft mc = Minecraft.getInstance();
            mc.player = player0;
            mc.level = level0;
        }
    }

    private static ModularGui gui(Screen s) {
        if (s instanceof ModularGuiScreen m) return m.getModularGui();
        if (s instanceof ModularGuiContainer<?> m) return m.getModularGui();
        return null;
    }

    private static void capture(String name, Screen s) {
        Minecraft mc = Minecraft.getInstance();
        int scale = (int) mc.getWindow().getGuiScale();
        int[] px = cropPixels(s);
        Path out = dir.resolve("screen-export").resolve(name + ".png");
        writeButtons(name, s, gui(s), scale, px[0], px[1]);
        writeCropped(out, px);
    }

    /**
     * Where a picture of screen {@code s} is cropped, in frame pixels {@code {left, top, right, bottom}} (right and
     * bottom may be {@link Integer#MAX_VALUE}: the frame's edge). A Brandon's Core screen is cropped to its window
     * (#282, #86; #409: a full-screen one to what its parts cover); any other screen is the whole frame. Also used by
     * {@code /da devshot} (#409).
     */
    public static int[] cropPixels(Screen s) {
        Minecraft mc = Minecraft.getInstance();
        int scale = (int) mc.getWindow().getGuiScale();
        ModularGui gui = gui(s);
        if (gui == null) return new int[]{0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE};
        // #86: a side-button tab sticks out on the right; #282: an open Settings / Info window may grow past the root
        GuiElement<?> root = gui.getRoot();
        List<ExportCrop.Box> shown = new ArrayList<>(), windows = new ArrayList<>();
        for (GuiElement<?> c : root.getChildren()) if (c.isEnabled()) shown.add(box(c));
        openWindows(root, windows);
        if (s instanceof DrawsTooltip d && d.tooltipBox() != null) windows.add(d.tooltipBox()); // #582
        ExportCrop.Box window = ExportCrop.window(box(root), shown, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
        return ExportCrop.pixels(ExportCrop.area(window, shown, windows), MARGIN, scale, Integer.MAX_VALUE, Integer.MAX_VALUE);
    }

    /** True for a Brandon's Core screen, the kind {@link #cropPixels} crops to its window (#409). */
    public static boolean croppable(Screen s) {
        return gui(s) != null;
    }

    /** Grabs the next finished frame and writes the {@code px} part of it ({@link #cropPixels}) to {@code out}. */
    public static void writeCropped(Path out, int[] px) {
        Minecraft mc = Minecraft.getInstance();
        int x0 = px[0], y0 = px[1], x1 = px[2], y1 = px[3];
        // the main render target is an offscreen texture (1280x720 here, also in a hidden run, #274), not the window
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
            try (NativeImage full = image) {
                int ax = x0, ay = y0, bx = Math.min(full.getWidth(), x1), by = Math.min(full.getHeight(), y1);
                try (NativeImage crop = new NativeImage(bx - ax, by - ay, false)) {
                    for (int y = ay; y < by; y++) for (int x = ax; x < bx; x++) crop.setPixel(x - ax, y - ay, full.getPixel(x, y));
                    crop.writeToFile(out);
                }
                DraconicAscension.LOG.info("Screen export: wrote {}", out);
            } catch (IOException e) {
                DraconicAscension.LOG.error("Screen export: could not write {}", out, e);
            }
        });
    }

    private static ExportCrop.Box box(GuiElement<?> e) {
        return new ExportCrop.Box(e.xMin(), e.yMin(), e.xMax(), e.yMax());
    }

    /** #282: every open Settings / Info window ({@link SidePanel#isExportWindow}) under {@code e}, shown parts only. */
    private static void openWindows(GuiElement<?> e, List<ExportCrop.Box> out) {
        for (GuiElement<?> c : e.getChildren()) {
            if (!c.isEnabled()) continue;
            if (SidePanel.isExportWindow(c)) out.add(box(c));
            openWindows(c, out);
        }
    }

    /**
     * Button map (#86, owner 2026-12-08): {@code screen-export/<name>.buttons.json} next to the picture, every shown
     * button with its place in the picture's pixels and its tooltip, for tools/button_map.py. Brandon's Core screens
     * walk the element tree (GuiButton, and any element with "Button" in its class name and a tooltip); vanilla screens
     * list their widgets.
     */
    private static void writeButtons(String name, Screen s, ModularGui gui, int scale, int ax, int ay) {
        com.google.gson.JsonArray list = new com.google.gson.JsonArray();
        if (gui != null) walk(gui.getRoot(), list, scale, ax, ay);
        else for (var c : s.children()) {
            if (!(c instanceof net.minecraft.client.gui.components.AbstractWidget w) || !w.visible) continue;
            list.add(button(w.getX(), w.getY(), w.getWidth(), w.getHeight(), w.getClass().getSimpleName(), List.of(w.getMessage().getString()), scale, ax, ay));
        }
        try {
            Files.writeString(dir.resolve("screen-export").resolve(name + ".buttons.json"), list.toString());
        } catch (IOException e) {
            DraconicAscension.LOG.error("Screen export: could not write the button map of {}", name, e);
        }
    }

    private static void walk(GuiElement<?> e, com.google.gson.JsonArray list, int scale, int ax, int ay) {
        for (GuiElement<?> c : e.getChildren()) {
            if (!c.isEnabled()) continue;
            String kind = c.getClass().getSimpleName();
            boolean button = c instanceof com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton || kind.contains("Button");
            if (button && c.getTooltip() != null) {
                List<String> tip = new java.util.ArrayList<>();
                try {
                    for (var line : c.getTooltip().get()) if (!line.getString().isBlank()) tip.add(line.getString());
                } catch (RuntimeException ex) {
                    tip.add("(tooltip failed: " + ex + ")");
                }
                if (!tip.isEmpty()) list.add(button(c.xMin(), c.yMin(), c.xSize(), c.ySize(), kind, tip, scale, ax, ay));
            }
            walk(c, list, scale, ax, ay);
        }
    }

    private static com.google.gson.JsonObject button(double x, double y, double w, double h, String kind, List<String> tip, int scale, int ax, int ay) {
        var o = new com.google.gson.JsonObject();
        o.addProperty("x", Math.round(x * scale) - ax);
        o.addProperty("y", Math.round(y * scale) - ay);
        o.addProperty("w", Math.round(w * scale));
        o.addProperty("h", Math.round(h * scale));
        o.addProperty("kind", kind);
        var t = new com.google.gson.JsonArray();
        tip.forEach(t::add);
        o.add("tip", t);
        return o;
    }

    private static void finish() {
        active = false;
        FRAME_TIME.release();
        ScreenClock.fix(false);
        done = true;
        screen = null;
        try {
            Files.deleteIfExists(dir.resolve("screen-export.request"));
        } catch (IOException e) {
            DraconicAscension.LOG.error("Screen export: could not delete the request file", e);
        }
        Minecraft.getInstance().stop();
    }

    private static net.minecraft.client.player.LocalPlayer standIn;

    /**
     * A LocalPlayer and ClientLevel allocated without constructors (nothing set up), only so item drawing has an owner.
     * #418: the player comes from {@code StandInPlayer.allocate}, which fills the fields a real player never leaves null.
     */
    private static net.minecraft.client.player.LocalPlayer standInPlayer() {
        if (standIn == null) {
            var player = dev.restjack.draconicascension.export.client.StandInPlayer.allocate(net.minecraft.client.player.LocalPlayer.class);
            Object level = dev.restjack.draconicascension.export.client.StandInPlayer.allocateRaw(net.minecraft.client.multiplayer.ClientLevel.class);
            setField(player, net.minecraft.world.entity.Entity.class, "level", level);
            EntityEquipment equipment = new EntityEquipment();
            setField(player, net.minecraft.world.entity.LivingEntity.class, "equipment", equipment);
            setField(player, net.minecraft.world.entity.player.Player.class, "inventory", new Inventory(player, equipment));
            setField(player, net.minecraft.world.entity.player.Player.class, "cooldowns", new net.minecraft.world.item.ItemCooldowns());
            // DE's module grid reads player.containerMenu.getCarried() on tick, so give the stand-in a real (empty) inventory menu.
            var menu = new net.minecraft.world.inventory.InventoryMenu(player.getInventory(), false, player);
            setField(player, net.minecraft.world.entity.player.Player.class, "inventoryMenu", menu);
            setField(player, net.minecraft.world.entity.player.Player.class, "containerMenu", menu);
            standIn = player;
        }
        return standIn;
    }

    // ### helpers for shot sources

    /** Sets a (static or instance) field by name, walking up the class tree. */
    public static void setField(Object target, Class<?> owner, String name, Object value) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            f.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(owner.getName() + "." + name, e);
        }
    }

    /** Reads a field by name. */
    public static Object getField(Object target, Class<?> owner, String name) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(owner.getName() + "." + name, e);
        }
    }

    /** An inventory with no player, for container menus built without a world. */
    public static Inventory noPlayerInventory() {
        return new Inventory(null, new EntityEquipment());
    }

    /** Same seeded history as the web rebuild (wiki/ui/core-monitor.html). */
    public static long[] series(long[] seed, double base, double swing) {
        long[] out = new long[60];
        for (int i = 0; i < out.length; i++) {
            seed[0] = seed[0] * 16807 % 2147483647;
            double rnd = seed[0] / 2147483647D;
            out[i] = Math.round(base + Math.sin(i / 5D) * swing + (rnd - .5) * swing);
        }
        return out;
    }

    // ### Core Monitor settings

    private static final String[] MONITOR_TABS = {"display", "control", "pylons", "alerts", "redstone", "stats"}; // #123: one tab row

    private static List<Shot> coreMonitorShots() {
        Supplier<Screen> make = ScreenExport::coreMonitor;
        List<Shot> list = new ArrayList<>();
        for (int t = 0; t < MONITOR_TABS.length; t++) {
            int tab = t;
            list.add(new Shot("core_monitor_settings_" + MONITOR_TABS[t], make, s -> setField(null, CoreMonitorGui.class, "tab", tab)));
        }
        // #123 Info; #212: Info is the shared window now, and the Settings window gets its own shot
        list.add(new Shot("core_monitor_settings_info", SidePanel.exportOpen("info", make), s -> setField(null, CoreMonitorGui.class, "tab", 0)));
        list.add(new Shot("core_monitor_settings_window", SidePanel.exportOpen("settings", make), s -> setField(null, CoreMonitorGui.class, "tab", 0)));
        // #212: the Control page for the other kinds it watches (#107): a Compact Core and a Rift channel
        list.add(new Shot("core_monitor_compact_control", () -> coreMonitor(CoreMonitorLogic.WATCH_COMPACT), s -> setField(null, CoreMonitorGui.class, "tab", 1)));
        list.add(new Shot("core_monitor_rift_control", () -> coreMonitor(CoreMonitorLogic.WATCH_RIFT), s -> setField(null, CoreMonitorGui.class, "tab", 1)));
        return list;
    }

    /** The settings screen on a client-only tile with sample values; packets to the server are dropped. */
    private static Screen coreMonitor() {
        return coreMonitor(CoreMonitorLogic.WATCH_CORE);
    }

    /** #212: as {@link #coreMonitor()}, watching {@code watch} (a Compact Core: Draconic; a Rift channel: "Main Base"). */
    private static Screen coreMonitor(int watch) {
        TileCoreMonitor tile = new TileCoreMonitor(BlockPos.ZERO, DAContent.CORE_MONITOR.get().defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
        };
        tile.linkDim.set("minecraft:overworld");
        tile.linkPos.set(new BlockPos(120, 64, -340));
        tile.tier.set((byte) 2);
        tile.capacity.set(273_000_000L);
        tile.stored.set(168_441_000L);
        tile.input.set(12_000L);
        tile.output.set(4_500L);
        tile.coreActive.set(true);
        tile.stabilizersOk.set(true);
        tile.loaded.set(true);
        tile.owner.set(UUID.nameUUIDFromBytes("Player".getBytes()));
        tile.ownerName.set("Player");
        tile.pylonCount.set((byte) 4);
        tile.clientPylons = List.of(
                new TileCoreMonitor.PylonRow(new BlockPos(114, 66, -340), true, 7_000),
                new TileCoreMonitor.PylonRow(new BlockPos(120, 66, -334), true, 5_000),
                new TileCoreMonitor.PylonRow(new BlockPos(126, 66, -340), false, 4_500),
                new TileCoreMonitor.PylonRow(new BlockPos(120, 66, -346), false, 0));
        long[] seed = {7};
        tile.statSeries = new long[][]{series(seed, 7500, 3000), series(seed, 5200, 9000), series(seed, 2600, 14000)};
        long sum = 0;
        for (long v : tile.statSeries[1]) sum += v;
        tile.statAvg = Math.round(sum / 60D);
        tile.statPeakIn = 19_000;
        tile.statPeakOut = 11_800;
        tile.statLow = 41.2F;
        tile.statMinutes = 60;
        tile.watchKind.set((byte) watch);
        if (watch == CoreMonitorLogic.WATCH_COMPACT) tile.tier.set((byte) 2);
        if (watch == CoreMonitorLogic.WATCH_RIFT) {
            tile.riftChannel.set(java.util.UUID.nameUUIDFromBytes("Main Base".getBytes()).toString());
            tile.riftName.set("Main Base");
            tile.riftColour.set(0x3FA9F5);
            tile.members.set(3);
            tile.online.set(2);
        }
        Inventory inv = noPlayerInventory();
        return new CoreMonitorGui.Screen(new CoreMonitorMenu(0, inv, tile), inv, Component.literal("Monitor"));
    }
}
