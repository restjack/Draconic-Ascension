package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * #517: a multiblock and the storage touching it in 3D, turned with the mouse, each neighbour clickable. Built on the
 * 3D sides view's parts (#182): the camera and its maths ({@link SceneView}) and the real-block picture
 * ({@link SidesSceneRender}), so blocks look the same as in the sides picker. The multiblock is drawn solid; each
 * neighbour gets a wash in its {@link SideControl.Mode} colour (Off: none) on the faces toward the camera. Drag: turn
 * (it eases to a stop). Wheel: zoom. Click a neighbour: next mode; right-click: back. Pointing at one lights it and the
 * tooltip names the block and its mode.
 * <p>
 * The neighbours come with their own keys; the caller says what a click does. Client only.
 */
public final class MultiblockSides extends GuiElement<MultiblockSides> implements BackgroundRender {
    /** One block: its state, its block entity (may be null), where it sits (blocks from the view's centre). */
    public record Block(BlockState state, @Nullable BlockEntity tile, int x, int y, int z) {}

    /** One clickable neighbour: its key, the block, its mode. */
    public record Neighbour(int key, Block block, SideControl.Mode mode) {}

    /** The start zoom: a 3 x 3 multiblock and the storage round it fill the square. */
    public static final double START_ZOOM = 0.6;

    private final Supplier<List<Block>> own;
    private final Supplier<List<Neighbour>> neighbours;
    private final ClickHandler click;
    private final Function<Neighbour, List<Component>> tip;
    final SceneView view = new SceneView();
    private boolean started;
    // mouse
    private boolean pressed, dragged;
    private int pressButton;
    private double pressX, pressY, lastX, lastY;
    private int hover = Integer.MIN_VALUE;

    /** A click on neighbour {@code key}: {@code steps} 1 (left) or -1 (right). */
    public interface ClickHandler {
        void click(int key, int steps);
    }

    public MultiblockSides(@NotNull GuiParent<?> parent, Supplier<List<Block>> own, Supplier<List<Neighbour>> neighbours, ClickHandler click,
                           Function<Neighbour, List<Component>> tip) {
        super(parent);
        this.own = own;
        this.neighbours = neighbours;
        this.click = click;
        this.tip = tip;
        setTooltip(() -> {
            Neighbour n = hovered();
            return n == null ? List.of() : this.tip.apply(n);
        });
    }

    /** The neighbour under the mouse on the last frame, or null. */
    public @Nullable Neighbour hovered() {
        if (hover == Integer.MIN_VALUE) return null;
        for (Neighbour n : neighbours.get()) if (n.key() == hover) return n;
        return null;
    }

    /** Back to the start view. */
    public void resetView() {
        view.reset();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        double x = xMin(), y = yMin(), s = Math.min(xSize(), ySize());
        long now = ScreenClock.millis();
        if (!started) {
            started = true;
            view.startZoom = START_ZOOM;
            view.front(SideFrame.SOUTH);
        }
        view.tick(now);
        double cx = x + s / 2, cy = y + s / 2;
        boolean dark = BCConfig.darkMode;
        List<Neighbour> ns = neighbours.get();
        hover = isMouseOver() && !dragged ? pick(ns, mouseX - cx, mouseY - cy, s) : Integer.MIN_VALUE;
        r.pushScissorRect(x, y, s, s);
        try {
            r.fill(x, y, x + s, y + s, dark ? 0xFF26262E : 0xFFB4B6BE);
            Matrix4f model = new Matrix4f().scale((float) view.scale(s), (float) -view.scale(s), (float) view.scale(s))
                    .rotateX((float) Math.toRadians(view.pitch)).rotateY((float) Math.toRadians(view.yaw));
            List<SidesSceneRender.Part> back = new ArrayList<>(), front = new ArrayList<>(), mid = new ArrayList<>();
            List<Neighbour> backN = new ArrayList<>(), frontN = new ArrayList<>();
            for (Neighbour n : ns) {
                boolean near = view.view(n.block().x(), n.block().y(), n.block().z())[2] > 0;
                (near ? front : back).add(part(n.block()));
                (near ? frontN : backN).add(n);
            }
            for (Block b : own.get()) mid.add(part(b));
            picture(r, x, y, s, back, model);
            for (Neighbour n : sorted(backN)) wash(r, cx, cy, s, n);
            picture(r, x, y, s, mid, model);
            picture(r, x, y, s, front, model);
            for (Neighbour n : sorted(frontN)) wash(r, cx, cy, s, n);
        } finally {
            r.popScissor();
        }
    }

    private static SidesSceneRender.Part part(Block b) {
        return new SidesSceneRender.Part(b.state(), b.tile(), b.x(), b.y(), b.z());
    }

    /** Far first, so a nearer wash lies over a farther one. */
    private List<Neighbour> sorted(List<Neighbour> l) {
        List<Neighbour> out = new ArrayList<>(l);
        out.sort((a, b) -> Double.compare(depth(a.block()), depth(b.block())));
        return out;
    }

    private double depth(Block b) {
        return view.view(b.x(), b.y(), b.z())[2];
    }

    /** A neighbour's faces toward the camera in its mode's colour (Off: a faint grey); lighter and outlined when pointed at. */
    private void wash(GuiRender r, double cx, double cy, double s, Neighbour n) {
        boolean lit = n.key() == hover;
        int c = n.mode().colour & 0xFFFFFF;
        int fill = n.mode() == SideControl.Mode.OFF ? 0x30000000 | c : 0x80000000 | c;
        for (int side = 0; side < 6; side++) {
            if (!view.faces(side)) continue;
            double[][] q = face(n.block(), side, s);
            quad(r, cx, cy, q, fill);
            if (lit) {
                quad(r, cx, cy, q, 0x50FFFFFF);
                outline(r, cx, cy, q, 0xFFFFFFFF);
            } else outline(r, cx, cy, q, 0xFF000000 | c);
        }
    }

    /** One picture layer, then a new stratum so what follows draws over it. */
    private static void picture(GuiRender r, double x, double y, double s, List<SidesSceneRender.Part> parts, Matrix4f model) {
        if (parts.isEmpty()) return;
        GuiGraphicsExtractor ext = r.guiGraphicsWrapper();
        r.withExtraction(() -> ext.submitPictureInPictureRenderState(new SidesSceneRender.State((int) x, (int) y,
                (int) Math.ceil(x + s), (int) Math.ceil(y + s), List.copyOf(parts), new Matrix4f(model), 1F,
                new Matrix3x2f(ext.pose()), ext.peekScissorStack())));
        ext.nextStratum();
    }

    /** A side's face of a block, as four screen points from the view's centre. */
    private double[][] face(Block b, int side, double size) {
        double[][] out = new double[4][];
        double[][] uv = {{-0.5, -0.5}, {0.5, -0.5}, {0.5, 0.5}, {-0.5, 0.5}};
        for (int k = 0; k < 4; k++) {
            double[] p = SceneView.onFace(side, uv[k][0], uv[k][1]);
            out[k] = view.project(b.x() + p[0], b.y() + p[1], b.z() + p[2], size);
        }
        return out;
    }

    /**
     * The neighbour whose block is nearest the camera under (mx, my) from the view's centre, or {@link Integer#MIN_VALUE}
     * for none (or when the multiblock is in front of it).
     */
    int pick(List<Neighbour> ns, double mx, double my, double size) {
        double best = Double.NEGATIVE_INFINITY;
        int key = Integer.MIN_VALUE;
        for (Neighbour n : ns) {
            double d = hit(n.block(), mx, my, size);
            if (d > best) {
                best = d;
                key = n.key();
            }
        }
        for (Block b : own.get()) if (hit(b, mx, my, size) > best) return Integer.MIN_VALUE;
        return key;
    }

    /** The depth of a block's centre when (mx, my) is on one of its faces toward the camera, else -infinity. */
    private double hit(Block b, double mx, double my, double size) {
        for (int side = 0; side < 6; side++) {
            if (!view.faces(side)) continue;
            if (SceneView.inside(face(b, side, size), mx, my)) return depth(b);
        }
        return Double.NEGATIVE_INFINITY;
    }

    private static void quad(GuiRender r, double cx, double cy, double[][] q, int argb) {
        float[] xs = new float[4], ys = new float[4];
        double area = 0;
        for (int k = 0; k < 4; k++) area += q[k][0] * q[(k + 1) % 4][1] - q[(k + 1) % 4][0] * q[k][1];
        for (int k = 0; k < 4; k++) {
            int j = area > 0 ? 3 - k : k;
            xs[k] = (float) (cx + q[j][0]);
            ys[k] = (float) (cy + q[j][1]);
        }
        r.colouredQuad(xs, ys, new int[]{argb, argb, argb, argb});
    }

    private static void outline(GuiRender r, double cx, double cy, double[][] q, int col) {
        for (int k = 0; k < 4; k++) {
            double[] a = q[k], b = q[(k + 1) % 4];
            SidesScene.line(r, cx + a[0], cy + a[1], cx + b[0], cy + b[1], col, 1, false);
        }
    }

    // ------------------------------------------------------------------ mouse

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isMouseOver() || button > 1) return false;
        pressed = true;
        dragged = false;
        pressButton = button;
        pressX = lastX = mouseX;
        pressY = lastY = mouseY;
        return true;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        if (pressed) {
            if (!dragged && Math.hypot(mouseX - pressX, mouseY - pressY) > 3) dragged = true;
            if (dragged) view.drag(mouseX - lastX, mouseY - lastY, ScreenClock.millis());
            lastX = mouseX;
            lastY = mouseY;
        }
        super.mouseMoved(mouseX, mouseY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button, boolean consumed) {
        if (pressed) { // always, so a drag that ends outside still stops
            pressed = false;
            if (dragged) {
                dragged = false;
                view.letGo(ScreenClock.millis());
            } else {
                double s = Math.min(xSize(), ySize());
                int key = pick(neighbours.get(), mouseX - (xMin() + s / 2), mouseY - (yMin() + s / 2), s);
                if (key != Integer.MIN_VALUE) {
                    click.click(key, pressButton == 1 ? -1 : 1);
                    UiSounds.Client.click();
                }
            }
        }
        return super.mouseReleased(mouseX, mouseY, button, consumed);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!isMouseOver()) return false;
        view.scroll(scrollY);
        return true;
    }
}
