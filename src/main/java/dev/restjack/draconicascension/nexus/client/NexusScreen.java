package dev.restjack.draconicascension.nexus.client;

import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import dev.restjack.draconicascension.nexus.NexusLogic;
import dev.restjack.draconicascension.nexus.NexusMenu;
import dev.restjack.draconicascension.nexus.NexusTile;
import dev.restjack.draconicascension.ui.DaContainerScreen;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SoftStatus;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.relative;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Chaotic Rift Nexus screen (#12), flat look (style guide 1b), 232 x 150: title only; the energy bar on the left; the
 * Link switch; a stats card (upkeep, how long the buffer lasts, whom it covers, the covered power / vault / tank
 * channels); the soft status box (the state, then the buffer). Side column: Settings (theme) and Info. No slots.
 */
public class NexusScreen extends ContainerGuiProvider<NexusMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.rift_nexus");
    /** #257: the 34 px status box ({@link SoftStatus}, 3 rows): a long state (Standby) wraps and the buffer line stays. */
    static final int W = 232, H = 152, STATUS_H = 34, STATS_Y = 50, STATS_ROWS = 6;
    private static final int GOLD = 0xFFFFAA00;

    private NexusTile tile;
    private Supplier<Component> flash;
    private long flashUntil;
    private int seqAtClick = -1, lastSeq = -1;
    private long serverUntil;

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
        GuiTexture bg = new GuiTexture(root.getContentElement(), BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
        Constraints.bind(bg, root.getContentElement());
        return root;
    }

    private static MutableComponent tr(String k, Object... args) {
        return TOOLKIT.translate(k, args);
    }

    private void show(Component c) {
        flash = () -> c;
        flashUntil = System.currentTimeMillis() + StatusBox.FLASH_MS;
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<NexusMenu> screenAccess) {
        gui.initStandardGui(W, H);
        tile = screenAccess.getMenu().tile;
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        // #86: title only; Settings and Info in the side column
        SidePanel settings = SidePanel.create("settings").flat(true), info = SidePanel.create("info").flat(true);
        SidePanel.pair(settings, info);
        SideButtons side = SideButtons.of(TOOLKIT, root, W, 16).flat(true);
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        var energyBar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        energyBar.container().constrain(TOP, relative(root.get(TOP), 18)).constrain(LEFT, relative(root.get(LEFT), 5))
                .constrain(HEIGHT, literal(H - 18 - 5 - STATUS_H - 4)).constrain(WIDTH, literal(14));

        // the Link switch: off pauses the link by hand and takes no upkeep
        SidePanel.flatToggleRow(root, 24, 22, tile.linkOn::get, this::toggleLink, tr("link.row"), () -> List.of(tr("link"),
                StatusBox.word(tr(tile.linkOn.get() ? "on" : "off"), StatusState.on(tile.linkOn.get())), tr("link.info").withStyle(ChatFormatting.GRAY)));

        StatRows stats = StatRows.create(root, this::statRows);
        stats.setTooltip(() -> List.of(tr("stats"), tr("stats.info").withStyle(ChatFormatting.GRAY)));
        place(stats, root, 24, STATS_Y - 8, W - 29, StatRows.height(STATS_ROWS));

        GuiElement<?> status = SoftStatus.create(root, this::statusTop, this::bufferLine);
        status.setTooltip(() -> List.of(statusTop(), bufferLine(), tr("status.info").withStyle(ChatFormatting.GRAY)));
        place(status, root, 5, H - 5 - STATUS_H, W - 10, STATUS_H);

        // last: the Settings and Info windows lie over everything
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 170, SidePanel.TITLE + 13 + SidePanel.ROW + 4, this::show);
        SidePanel.flatHeading(sb, 0, 0, 160, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.flatThemeRow(sb, 0, 13, this::show);
        info.info(TOOLKIT, root, 220, 44, this::infoLines, () -> Palette.BG.text(), this::show);
    }

    private void toggleLink() {
        boolean on = !tile.linkOn.get();
        tile.sendPacketToServer(out -> out.writeInt(on ? 1 : 0), NexusTile.PKT_LINK);
        seqAtClick = tile.statusSeq.get();
        show(tr("link").append(": ").append(StatusBox.word(tr(on ? "on" : "off"), StatusState.on(on))));
    }

    private static void place(GuiElement<?> e, GuiElement<?> root, int x, int y, int w, int h) {
        e.constrain(LEFT, relative(root.get(LEFT), x)).constrain(TOP, relative(root.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
    }

    private static int rgb(int argb) {
        return ListColours.on(argb) & 0xFFFFFF;
    }

    /** Stats card: upkeep, buffer time, whom it covers, and the covered channels of each kind. */
    List<StatRows.Row> statRows() {
        NexusLogic.Tuning t = tile.tuning();
        String team = tile.teamName.get();
        Component covers = tile.ownerName.get().isEmpty() ? tr("covers.nobody")
                : team.isEmpty() ? Component.literal(tile.ownerName.get()) : tr("covers.team", tile.ownerName.get(), team);
        return List.of(
                StatRows.row(tr("stat.upkeep"), Component.literal(NumberFormat.shortNum(t.upkeep()) + " OP/t"), rgb(GOLD)),
                StatRows.row(tr("stat.lasts"), Component.literal(lasts())),
                StatRows.row(tr("stat.covers"), covers),
                StatRows.row(tr("stat.power"), Component.literal(Integer.toString(tile.powerChannels.get()))),
                StatRows.row(tr("stat.vaults"), Component.literal(Integer.toString(tile.vaultChannels.get()))),
                StatRows.row(tr("stat.tanks"), Component.literal(Integer.toString(tile.tankChannels.get()))));
    }

    private String lasts() {
        long s = NexusLogic.secondsLeft(tile.opStorage.getOPStored(), tile.tuning());
        return s == Long.MAX_VALUE ? "-" : NumberFormat.duration(s);
    }

    /** Status line 2: the buffer and how long it lasts. */
    Component bufferLine() {
        return tr("buffer", NumberFormat.op(tile.opStorage.getOPStored()), lasts());
    }

    /** Status line 1: a click's message, then the server's reply; else the state in its colour with its icon (#101, #102). */
    Component statusTop() {
        long now = System.currentTimeMillis();
        int seq = tile.statusSeq.get();
        if (seq != lastSeq) {
            if (lastSeq != -1) serverUntil = now + 8000;
            lastSeq = seq;
        }
        boolean answered = seqAtClick != -1 && seq != seqAtClick;
        if (tile.status.get() != null && now < serverUntil && (answered || flash == null || now >= flashUntil)) return tile.status.get();
        if (flash != null && now < flashUntil) return flash.get();
        int s = tile.state();
        return StatusBox.paint(tr("state." + NexusLogic.stateKey(s), NumberFormat.shortNum(NexusLogic.needed(tile.tuning(), false))), NexusLogic.statusState(s));
    }

    /** Info window: owner, upkeep, the resume rule, what it links and what happens when it stops. */
    List<Component> infoLines() {
        NexusLogic.Tuning t = tile.tuning();
        List<Component> l = new ArrayList<>();
        l.add(line("info.owner", Component.literal(tile.ownerName.get().isEmpty() ? "-" : tile.ownerName.get())));
        l.add(line("info.upkeep", Component.literal(NumberFormat.shortNum(t.upkeep()) + " OP/t")));
        l.add(line("info.resume", tr("info.resume.value", NumberFormat.duration(t.resumeSeconds()))));
        l.add(tr("info.power"));
        l.add(tr("info.vaults"));
        l.add(tr("info.tanks"));
        l.add(tr("info.safe"));
        l.add(tr("info.chunk"));
        return l;
    }

    private static Component line(String label, Component value) {
        return Component.empty().append(tr(label).withColor(rgb(GOLD))).append(": ").append(value);
    }

    public static class Screen extends DaContainerScreen<NexusMenu> {
        public Screen(NexusMenu menu, Inventory inv, Component title) {
            super(menu, inv, new NexusScreen());
            getModularGui().setGuiTitle(title);
        }
    }
}
