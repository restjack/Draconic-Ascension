package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiProvider;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * The shared channel pick page (#93) for blocks that use a Rift channel but don't manage one (Rift Charger, Compact
 * Core storage, the Rift Vault's push card, the Rift Magnet and the Portal Pedestal's power page, #156): the {@link ChannelList} with "No channel" first, over the block's screen.
 * Click a channel to join it ("Click: join MyNetwork"; the joined one has the "Joined" marker, #85); the page closes
 * and the block's screen comes back (Esc or Back: nothing changes). Making
 * channels, members and roles stay on a Rift Crystal's Channel page. With no channels to pick, the list's empty text
 * ("make one at a Rift Crystal") shows under the "No channel" row (#415).
 * <p>
 * The block's screen stays open behind it (a container screen keeps its menu); the rows are the ones that screen last
 * got from the server. Client only, Brandon's Core.
 */
public final class ChannelPicker extends DaScreen {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("ui.draconicascension.channel");
    private static final int W = 220, H = 196;
    /** The channel list's width (its scroll bar to the right); #415: the empty text's fit test reads it. */
    static final int LIST_W = W - 26;

    private final Screen parent;

    private ChannelPicker(Screen parent, View view) {
        super(view);
        this.parent = parent;
        view.picker = this;
        getModularGui().setGuiTitle(view.title);
    }

    /**
     * Opens the page over the current screen. {@code title} names what the channel is for ("Charger channel");
     * {@code rows} are {@link ChannelRows} rows; {@code pick} gets the chosen row (an empty id = no channel) and sends it.
     */
    public static void open(Component title, JsonArray rows, String current, Consumer<JsonObject> pick) {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new ChannelPicker(mc.screen, new View(title, rows == null ? new JsonArray() : rows, current == null ? "" : current, pick)));
    }

    /**
     * #391: the page for the screen export ({@code ChannelPickerShots}), built on sample rows with no block screen
     * behind it; a pick does nothing.
     */
    static ChannelPicker forExport(Component title, JsonArray rows, String current) {
        return new ChannelPicker(null, new View(title, rows, current, row -> {}));
    }

    /** Back to the block's screen. */
    void back() {
        Minecraft mc = Minecraft.getInstance();
        // a container the server closed meanwhile is gone: don't bring its screen back
        if (parent instanceof AbstractContainerScreen<?> c && (mc.player == null || mc.player.containerMenu != c.getMenu())) mc.setScreen(null);
        else mc.setScreen(parent);
    }

    @Override
    public void onClose() {
        back();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final class View implements GuiProvider {
        private final Component title;
        private final JsonArray rows;
        private final String current;
        private final Consumer<JsonObject> pick;
        private ChannelPicker picker;

        View(Component title, JsonArray rows, String current, Consumer<JsonObject> pick) {
            this.title = title;
            this.rows = rows;
            this.current = current;
            this.pick = pick;
        }

        @Override
        public GuiElement<?> createRootElement(ModularGui gui) {
            GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
            GuiTexture bg = new GuiTexture(root.getContentElement(), BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
            Constraints.bind(bg, root.getContentElement());
            return root;
        }

        @Override
        public void buildGui(ModularGui gui) {
            gui.initStandardGui(W, H);
            GuiElement<?> root = gui.getRoot();
            TOOLKIT.createHeading(root, gui.getGuiTitle(), true);
            ChannelList.build(TOOLKIT, root, 8, 18, LIST_W, H - 48, () -> ChannelList.tr("picker.empty"), new ChannelList.Host() {
                @Override
                public JsonArray channels() {
                    return rows;
                }

                @Override
                public String current() {
                    return current;
                }

                @Override
                public void pick(JsonObject row) {
                    pick.accept(row);
                    picker.back();
                }

                @Override
                public boolean offerNone() {
                    return true;
                }
            });
            GuiButton back = TOOLKIT.createFlat3DButton(root, () -> ChannelList.tr("picker.back"))
                    .setTooltip(() -> List.of(ChannelList.tr("picker.back"), ChannelList.tr(ChatFormatting.GRAY, "picker.back.info")))
                    .onPress(() -> picker.back());
            back.constrain(LEFT, relative(root.get(LEFT), W - 8 - 50)).constrain(TOP, relative(root.get(TOP), H - 24))
                    .constrain(WIDTH, literal(50)).constrain(HEIGHT, literal(16));
            var foot = new ChannelList.Note(root, () -> ChannelList.tr("picker.foot"));
            foot.constrain(LEFT, relative(root.get(LEFT), 8)).constrain(TOP, relative(root.get(TOP), H - 20))
                    .constrain(WIDTH, literal(W - 70)).constrain(HEIGHT, literal(9));
            foot.setTooltip(() -> List.of(ChannelList.tr("picker.foot"), ChannelList.tr(ChatFormatting.GRAY, "picker.foot.info")));
        }
    }
}
