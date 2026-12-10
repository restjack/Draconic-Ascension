package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import dev.restjack.draconicascension.client.RadialWheel;
import dev.restjack.draconicascension.tablet.TabletLogic;
import dev.restjack.draconicascension.tablet.client.TabletClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec2;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.gadget.client.PointText.jb;
import static dev.restjack.draconicascension.gadget.client.PointText.jl;
import static dev.restjack.draconicascension.gadget.client.PointText.js;

/**
 * The tablet's quick wheel (job 07): hold ` (with a tablet held or worn), point, let go. No window, the world darkened
 * behind, the game not paused, and the movement keys keep working. Outer ring: up to 8 points a page, the favourites
 * among the active points (or every active point when none is a favourite); the mouse wheel turns pages. Inner ring:
 * Back on the left, Recall home on the right (Draconic and up). The middle shows the hovered point's icon (job 08: its
 * picture) and its cost (x4 in red to another dimension), or why it can't open; letting go there cancels. A flick past
 * the rim still picks. Clicks do nothing: letting go of the key picks.
 */
public final class TabletWheelView extends TabletBase {
    private static final int W = 300, H = 236, CX = W / 2, CY = 100; // wide enough for the status lines
    static final int BACK = 0, HOME = 1;
    private RadialWheel wheel;
    private int page;
    private boolean picked;
    private ClientInput savedInput;

    TabletWheelView(String tid) {
        super(tid);
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && !(player.input instanceof PassThrough)) {
            savedInput = player.input;
            player.input = new PassThrough(Minecraft.getInstance());
        }
    }

    @Override int viewTab() { return dev.restjack.draconicascension.tablet.TabletService.TAB_WHEEL; }
    @Override int width() { return W; }
    @Override int height() { return H; }
    @Override boolean frameless() { return true; }
    @Override boolean pauses() { return false; }

    @Override
    void build(GuiElement<?> root) {
        wheel = new RadialWheel(root, new Model()).setHoldMode(true).setInnerRotation(270);
        place(wheel, root, CX - 100, CY - 100, 200, 200);
        statusBox(root, 10, 210, W - 20, this::wheelSummary, this::secondLine);
    }

    // ------------------------------------------------------------------ the list

    private List<JsonObject> all() {
        return wheelPoints();
    }

    private List<JsonObject> pageList() {
        return TabletLogic.wheelPage(all(), page);
    }

    private int pages() {
        return TabletLogic.wheelPages(all().size());
    }

    // ------------------------------------------------------------------ hold and release

    @Override
    boolean keyReleased(KeyEvent event) {
        if (!TabletClient.WHEEL.matches(event)) return false;
        pick();
        return true;
    }

    @Override
    void tick() {
        if (!picked && !physicallyDown(TabletClient.WHEEL)) pick(); // the key came up while the game had no focus
    }

    static boolean physicallyDown(KeyMapping key) {
        Minecraft mc = Minecraft.getInstance();
        InputConstants.Key k = key.getKey();
        if (k.getType() == InputConstants.Type.MOUSE) return GLFW.glfwGetMouseButton(mc.getWindow().handle(), k.getValue()) == GLFW.GLFW_PRESS;
        if (k.getType() == InputConstants.Type.KEYSYM && k.getValue() != InputConstants.UNKNOWN.getValue()) return InputConstants.isKeyDown(mc.getWindow(), k.getValue());
        return false;
    }

    /** Let go: whatever is under the mouse (a flick past the rim counts); the middle or nothing = cancel. */
    private void pick() {
        if (picked) return;
        picked = true;
        if (wheel == null || !wheel.release()) close();
    }

    private void close() {
        Minecraft.getInstance().setScreen(null);
    }

    @Override
    void closed() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && savedInput != null && player.input instanceof PassThrough) player.input = savedInput;
        savedInput = null;
    }

    /** The wheel closes at once, so refusals go to the action bar; the server's answers come there too ("hk"). */
    private void refuse(Component why) {
        LocalPlayer player = Minecraft.getInstance().player;
        Feedback.bar(player, Feedback.line(Feedback.Kind.FAIL, why));
    }

    private void act(String action, JsonObject msg) {
        msg.addProperty("hk", true);
        send(action, msg);
    }

    private void openPicked(JsonObject p) {
        if (!b("enabled") && loaded) {
            refuse(whyText("disabled"));
        } else if (!js(p, "why").isEmpty()) {
            refuse(whyText(js(p, "why")));
        } else {
            JsonObject m = new JsonObject();
            m.addProperty("p", js(p, "id"));
            act("open", m);
        }
        close();
    }

    private void backPicked() {
        JsonObject b = obj("back");
        if (b == null) refuse(whyText("no_back"));
        else if (!js(b, "why").isEmpty()) refuse(whyText(js(b, "why")));
        else act("back", new JsonObject());
        close();
    }

    private void homePicked() {
        JsonObject r = obj("rec");
        if (!b("recall")) refuse(whyText("no_recall"));
        else if (r == null) refuse(whyText("no_home"));
        else if (!js(r, "why").isEmpty()) refuse(whyText(js(r, "why")));
        else act("home", new JsonObject());
        close();
    }

    // ------------------------------------------------------------------ text

    private Component wheelSummary() {
        WheelGeoHit h = hover();
        if (h.outer >= 0) {
            JsonObject p = pageList().get(h.outer);
            // #214 audit: the state icon in front (ready, cooldown, or ✖ and why it cannot open), not the favourite star
            String why = js(p, "why");
            StatusState st = why.isEmpty() ? StatusState.WORKING : why.equals("cooldown") ? StatusState.WAITING : StatusState.STOPPED;
            Component state = why.isEmpty() ? tk.translate("state.ready") : why.equals("cooldown")
                    ? tk.translate("cd.wait", NumberFormat.durationTicks(cooldown())) : whyText(why);
            return StatusBox.paint(Component.literal(js(p, "n") + " · ").append(state), st);
        }
        if (all().isEmpty()) return StatusBox.paint(i("act") == 0 ? tr("wheel.no_active", TabletClient.OPEN.getTranslatedKeyMessage()) : tr("wheel.empty"), StatusState.WAITING);
        return tr("wheel.hint", page + 1, pages());
    }

    /** What the mouse is on, as indexes (-1 = not that ring). */
    private record WheelGeoHit(int outer, int inner, boolean centre) {}

    private WheelGeoHit hover() {
        if (wheel == null) return new WheelGeoHit(-1, -1, false);
        var h = wheel.hover();
        int n = pageList().size();
        return new WheelGeoHit(h.ring() == dev.restjack.draconicascension.pedestal.WheelGeo.OUTER_RING && h.index() < n ? h.index() : -1,
                h.ring() == dev.restjack.draconicascension.pedestal.WheelGeo.INNER_RING ? h.index() : -1,
                h.ring() == dev.restjack.draconicascension.pedestal.WheelGeo.CENTRE);
    }

    @Override
    List<Component> infoTip() {
        return List.of(title(), tr("wheel.info").withStyle(ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------ the model

    private final class Model implements RadialWheel.Model {
        @Override
        public int outer() {
            return Math.max(1, pageList().size());
        }

        @Override
        public int inner() {
            return 2;
        }

        private JsonObject point(int i) {
            List<JsonObject> l = pageList();
            return i >= 0 && i < l.size() ? l.get(i) : null;
        }

        @Override
        public ItemStack icon(int ring, int i) {
            return ring == dev.restjack.draconicascension.pedestal.WheelGeo.OUTER_RING ? PointText.icon(point(i)) : ItemStack.EMPTY;
        }

        @Override
        public Material sprite(int ring, int i) {
            if (ring != dev.restjack.draconicascension.pedestal.WheelGeo.INNER_RING) return null;
            return GadgetView.icon(() -> i == BACK ? UiIcons.BACK.sprite() : "home").get();
        }

        @Override
        public String label(int ring, int i) {
            JsonObject p = ring == dev.restjack.draconicascension.pedestal.WheelGeo.OUTER_RING ? point(i) : null;
            return p == null ? "" : js(p, "n");
        }

        @Override
        public boolean filled(int ring, int i) {
            if (ring == dev.restjack.draconicascension.pedestal.WheelGeo.OUTER_RING) {
                JsonObject p = point(i);
                return p != null && js(p, "why").isEmpty();
            }
            if (i == BACK) return obj("back") != null && js(obj("back"), "why").isEmpty();
            return b("recall") && obj("rec") != null && js(obj("rec"), "why").isEmpty();
        }

        @Override
        public int colour(int ring, int i) {
            if (ring == dev.restjack.draconicascension.pedestal.WheelGeo.INNER_RING) return 0x405090;
            JsonObject p = point(i);
            if (p == null) return 0x303038;
            return jb(p, "fav") ? 0x9050D0 : 0x6038B0;
        }

        @Override
        public List<Component> tooltip(int ring, int i) {
            if (ring == dev.restjack.draconicascension.pedestal.WheelGeo.CENTRE)
                return List.of(tr("wheel.centre"), tr("wheel.centre.info").withStyle(ChatFormatting.GRAY));
            if (ring == dev.restjack.draconicascension.pedestal.WheelGeo.INNER_RING) {
                JsonObject o = i == BACK ? obj("back") : obj("rec");
                List<Component> tip = new ArrayList<>();
                tip.add(tr(i == BACK ? "card.back" : "card.home"));
                if (o != null) {
                    tip.add(PointText.where(o).withStyle(value()));
                    tip.add(costLine(o).withStyle(ChatFormatting.GRAY));
                    tip.add(readyText(o));
                } else tip.add(whyText(i == BACK ? "no_back" : b("recall") ? "no_home" : "no_recall").copy().withStyle(ChatFormatting.GRAY));
                tip.add(tr(i == BACK ? "card.back.info" : "card.home.info").withStyle(ChatFormatting.GRAY));
                return tip;
            }
            JsonObject p = point(i);
            if (p == null) return List.of(tr("wheel.empty"), tr("wheel.empty.info").withStyle(ChatFormatting.GRAY));
            List<Component> tip = pointTip(p, "");
            tip.add(tr("wheel.seg.info").withStyle(ChatFormatting.DARK_GRAY));
            return tip;
        }

        @Override
        public void click(int ring, int i, int button) {
            if (ring == dev.restjack.draconicascension.pedestal.WheelGeo.OUTER_RING) {
                JsonObject p = point(i);
                if (p == null) close();
                else openPicked(p);
            } else if (ring == dev.restjack.draconicascension.pedestal.WheelGeo.INNER_RING) {
                if (i == BACK) backPicked();
                else homePicked();
            } else close(); // the middle: cancel
        }

        @Override
        public void scroll(int dir) {
            int n = pages();
            if (n <= 1) {
                say("wheel.one_page");
                return;
            }
            page = Math.floorMod(page + dir, n);
            say("wheel.page", page + 1, n);
        }

        @Override
        public int pages() {
            return TabletWheelView.this.pages();
        }

        @Override
        public int page() {
            return Math.floorMod(page, Math.max(1, TabletWheelView.this.pages()));
        }

        @Override
        public void centre(GuiRender r, double cx, double cy, double radius, dev.restjack.draconicascension.pedestal.WheelGeo.Hit hover) {
            ItemStack icon = ItemStack.EMPTY;
            String line = "";
            int colour = 0xFFFFFFFF;
            JsonObject p = null;
            if (hover.ring() == dev.restjack.draconicascension.pedestal.WheelGeo.OUTER_RING) p = point(hover.index());
            else if (hover.ring() == dev.restjack.draconicascension.pedestal.WheelGeo.INNER_RING) {
                p = hover.index() == BACK ? obj("back") : obj("rec");
                icon = new ItemStack(hover.index() == BACK ? Items.RECOVERY_COMPASS : Items.COMPASS);
            }
            if (p != null) {
                if (icon.isEmpty()) icon = PointText.icon(p);
                String why = js(p, "why");
                var mc = Minecraft.getInstance();
                boolean cross = mc.level != null && !js(p, "d").equals(mc.level.dimension().identifier().toString());
                if (why.isEmpty()) {
                    line = NumberFormat.op(jl(p, "c"));
                    if (cross) colour = 0xFFFF6060; // x4 to another dimension
                } else {
                    line = why.equals("cooldown") ? NumberFormat.durationTicks(cooldown()) : whyText(why).getString();
                    colour = 0xFFFFD040;
                }
            } else if (hover.ring() == dev.restjack.draconicascension.pedestal.WheelGeo.CENTRE) line = tr("wheel.cancel").getString();
            else if (hover.ring() == dev.restjack.draconicascension.pedestal.WheelGeo.OUTER_RING) {
                // #214 audit: an empty wedge says what it is
                line = tr("wheel.empty").getString();
                colour = 0xFFA0A0AC;
            }
            PointPicture.Pic pic = p == null || hover.ring() != dev.restjack.draconicascension.pedestal.WheelGeo.OUTER_RING ? null : PointPicture.get(tid, js(p, "id"));
            PointText.centre(r, cx, cy, pic, icon, line, colour); // #214: the same middle as the pedestal's wheel
        }
    }

    // ------------------------------------------------------------------ walking while the wheel is held

    /**
     * The movement keys as they are on the keyboard right now (a screen stops the normal ones), so you can walk while
     * the wheel is open. Put back when the wheel closes.
     */
    private static final class PassThrough extends ClientInput {
        private final Minecraft mc;

        PassThrough(Minecraft mc) {
            this.mc = mc;
        }

        @Override
        public void tick() {
            var o = mc.options;
            keyPresses = new Input(physicallyDown(o.keyUp), physicallyDown(o.keyDown), physicallyDown(o.keyLeft), physicallyDown(o.keyRight),
                    physicallyDown(o.keyJump), physicallyDown(o.keyShift), physicallyDown(o.keySprint));
            float forward = keyPresses.forward() == keyPresses.backward() ? 0 : keyPresses.forward() ? 1 : -1;
            float left = keyPresses.left() == keyPresses.right() ? 0 : keyPresses.left() ? 1 : -1;
            moveVector = new Vec2(left, forward).normalized();
        }
    }
}
