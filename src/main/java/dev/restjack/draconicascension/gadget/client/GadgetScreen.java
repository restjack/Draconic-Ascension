package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.ModularGuiScreen;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;

/** Screen shell for a {@link GadgetView}: closes when the block is gone or out of reach, polls the server twice a second. */
final class GadgetScreen extends ModularGuiScreen {
    private final GadgetView view;
    private int poll;

    GadgetScreen(GadgetView view) {
        super(view);
        this.view = view;
        getModularGui().setGuiTitle(view.title());
    }

    @Override
    public void tick() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !view.stillThere(mc.level.getBlockEntity(view.pos))
                || mc.player.distanceToSqr(view.pos.getCenter()) > 15 * 15) {
            onClose();
            return;
        }
        super.tick();
        if (++poll >= 10) {
            poll = 0;
            view.send("get");
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE && view.escape()) return true;
        if (event.key() != GLFW.GLFW_KEY_ESCAPE && !view.typing() && view.keyPressed(event.key())) return true;
        return super.keyPressed(event);
    }

    GadgetView view() {
        return view;
    }

    void receive(JsonObject msg) {
        view.receive(msg);
    }
}
