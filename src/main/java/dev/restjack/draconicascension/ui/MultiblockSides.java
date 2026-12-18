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
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * #517: a multiblock and the storage touching it in 3D, turned with the mouse, each neighbour clickable. Built on the
 * 3D sides view's parts (#182): the camera and its maths ({@link SceneView}) and the real-block picture
 * ({@link SidesSceneRender}), so blocks look the same as in the sides picker. The multiblock is drawn solid; each
 * neighbour gets a wash in its {@link SideControl.Mode} colour (Off: a faint grey) on the faces toward the camera.
 * #531: the multiblock, the neighbours and their washes are one 3D picture: the washes are drawn after every block, far
 * first, a little outside their block, depth tested but not written, so a nearer block hides them evenly from every
 * angle and they never fight the block's own faces. Drag: turn
 * (it eases to a stop). Wheel: zoom. Click a neighbour: next mode; right-click: back. Pointing at one lights it, names
 * it on the tag and the tooltip names the block and its mode.
 * <p>
 * #564: the same view as every other sides view ({@link SidesStage}): the backdrop and the edge in the block's theme
 * colour, the floor with its shadow and N / E / S / W, the start view turned toward the player and fitted, the corner
 * bar (Reset view, Fit, Show neighbours; Beams and Follow the list do nothing here and are greyed), the name tag, and
 * the legend under the square when the element is tall enough ({@link SidesLayout#drawingHeight}).
 * <p>
 * The neighbours come with their own keys; the caller says what a click does. Client only.
 */
public final class MultiblockSides extends GuiElement<MultiblockSides> implements BackgroundRender {
    /** One block: its state, its block entity (may be null), where it sits (blocks from the view's centre). */
    public record Block(BlockState state, @Nullable BlockEntity tile, int x, int y, int z) {}

    /** One clickable neighbour: its key, the block, its mode. */
    public record Neighbour(int key, Block block, SideControl.Mode mode) {}

    /** The legend's states, in the cycle order. */
    private static final List<SideControl.Mode> MODES = List.of(SideControl.Mode.values());

    private final Supplier<List<Block>> own;
    private final Supplier<List<Neighbour>> neighbours;
    private final ClickHandler click;
    private final Function<Neighbour, List<Component>> tip;
    final SceneView view = new SceneView();
    private boolean started, showBlocks = true;
    private int theme = SidesPicker.DEFAULT_THEME;
    private Consumer<Component> say = c -> {};
    private Supplier<List<Component>> drawingTip = List::of, legendTip = List::of;
    /** The corner bar: Reset and Fit act, Show neighbours toggles the neighbours' blocks (their washes stay). */
    private final SidesStage.Bar bar = new SidesStage.Bar(b -> b == SidesStage.B_NEIGHBOURS && showBlocks,
            b -> b != SidesStage.B_BEAMS && b != SidesStage.B_FOLLOW);
    // mouse
    private boolean pressed, dragged;
    private int pressButton;
    private double pressX, pressY, lastX, lastY, mx, my;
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
        setTooltip(this::tooltip);
    }

    /** #564: the block's theme colour (the view's edge). */
    public MultiblockSides theme(int argb) {
        this.theme = argb;
        return this;
    }

    /** #564: where the corner bar's messages go ("View reset"). */
    public MultiblockSides onSay(Consumer<Component> say) {
        this.say = say;
        return this;
    }

    /** #564: the tooltips of the view away from a neighbour and of the legend. */
    public MultiblockSides tips(Supplier<List<Component>> drawing, Supplier<List<Component>> legend) {
        this.drawingTip = drawing;
        this.legendTip = legend;
        return this;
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

    /** The view's square: the element's width (the legend goes under it). */
    private double square() {
        return Math.min(xSize(), ySize());
    }

    private boolean hasLegend() {
        return ySize() >= SidesLayout.drawingHeight((int) xSize(), true);
    }

    private boolean onSquare(double x, double y) {
        double s = square();
        return x >= xMin() && x < xMin() + s && y >= yMin() && y < yMin() + s;
    }

    // ------------------------------------------------------------------ drawing

    /** Every block's centre, for the fit zoom. */
    private double[][] centres(List<Neighbour> ns) {
        List<Block> blocks = new ArrayList<>(own.get());
        for (Neighbour n : ns) blocks.add(n.block());
        double[][] c = new double[blocks.size()][];
        for (int i = 0; i < c.length; i++) c[i] = new double[]{blocks.get(i).x(), blocks.get(i).y(), blocks.get(i).z()};
        return c;
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        mx = mouseX;
        my = mouseY;
        double x = xMin(), y = yMin(), s = square();
        long now = ScreenClock.millis();
        List<Neighbour> ns = neighbours.get();
        if (!started) {
            started = true;
            view.front(SidesPicker.towardViewer());
            view.fit(centres(ns));
        }
        view.tick(now);
        bar.place(x, y, s);
        double cx = x + s / 2, cy = y + s / 2;
        boolean dark = BCConfig.darkMode;
        hover = isMouseOver() && onSquare(mouseX, mouseY) && !bar.over(mouseX, mouseY) && !dragged ? pick(ns, mouseX - cx, mouseY - cy, s) : Integer.MIN_VALUE;
        r.pushScissorRect(x, y, s, s);
        try {
            SidesStage.backdrop(r, x, y, s, dark);
            floor(r, ns, x, y, s, dark);
            Matrix4f model = new Matrix4f().scale((float) view.scale(s), (float) -view.scale(s), (float) view.scale(s))
                    .rotateX((float) Math.toRadians(view.pitch)).rotateY((float) Math.toRadians(view.yaw));
            // #531: one picture, blocks and washes together, so the depth test decides what hides what
            List<SidesSceneRender.Part> parts = new ArrayList<>();
            for (Block b : own.get()) parts.add(part(b));
            if (showBlocks) for (Neighbour n : ns) parts.add(part(n.block()));
            List<SidesSceneRender.Overlay> washes = new ArrayList<>();
            for (Neighbour n : sorted(ns)) washes.add(wash(n));
            picture(r, x, y, s, parts, washes, model);
            letters(ns, r, x, y, s, dark); // #564: over the blocks
            Neighbour h = hovered();
            if (h != null) SidesStage.tag(r, x, y, s, h.block().state().getBlock().getName().getString() + " · " + Component.translatable(h.mode().key()).getString());
            bar.draw(r, mouseX, mouseY);
            SidesStage.edge(r, x, y, s, theme);
        } finally {
            r.popScissor();
        }
        if (hasLegend()) SidesStage.legend(r, x, y + s + 1, MODES, m -> Component.translatable(m.key()).getString(), 0xFF8A8A8A);
    }

    /** The floor under the lowest block; the letters and the shadow past the storage round the multiblock. */
    private void floor(GuiRender r, List<Neighbour> ns, double x, double y, double s, boolean dark) {
        int low = 0, far = 1;
        for (Block b : own.get()) low = Math.min(low, b.y());
        for (Neighbour n : ns) {
            low = Math.min(low, n.block().y());
            far = Math.max(far, Math.max(Math.abs(n.block().x()), Math.abs(n.block().z())));
        }
        double out = far + 1.0;
        SidesStage.floor(r, view, x, y, s, dark, low - 0.52, showBlocks ? far + 0.6 : 1.9, far + 1, new double[]{out, out, out, out, out, out},
                view.front(), false); // #564: the letters go on after the blocks
    }

    /** #564: the floor's letters, drawn after the blocks on a soft pill so a storage block never hides one. */
    private void letters(List<Neighbour> ns, GuiRender r, double x, double y, double s, boolean dark) {
        int low = 0, far = 1;
        for (Block b : own.get()) low = Math.min(low, b.y());
        for (Neighbour n : ns) {
            low = Math.min(low, n.block().y());
            far = Math.max(far, Math.max(Math.abs(n.block().x()), Math.abs(n.block().z())));
        }
        double out = far + 1.0;
        SidesStage.letters(r, view, x, y, s, dark, low - 0.52, new double[]{out, out, out, out, out, out}, view.front(), true);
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

    /**
     * A neighbour's wash: its faces toward the camera in its mode's colour (Off: a faint grey), edged in that colour;
     * lighter with a white edge when pointed at. In block lengths, {@link SidesWash#OUT} outside the block.
     */
    private SidesSceneRender.Overlay wash(Neighbour n) {
        boolean lit = n.key() == hover;
        int c = n.mode().colour & 0xFFFFFF;
        int fill = n.mode() == SideControl.Mode.OFF ? 0x30000000 | c : 0x80000000 | c;
        if (lit) fill = SidesWash.litFill(fill);
        boolean[] toward = new boolean[6];
        for (int side = 0; side < 6; side++) toward[side] = view.faces(side);
        return new SidesSceneRender.Overlay(SidesWash.quads(n.block().x(), n.block().y(), n.block().z(), toward), fill, lit ? 0xFFFFFFFF : 0xFF000000 | c);
    }

    /** The picture: every block, then the washes over them in the same 3D pass (#531). */
    private static void picture(GuiRender r, double x, double y, double s, List<SidesSceneRender.Part> parts, List<SidesSceneRender.Overlay> washes,
                                Matrix4f model) {
        if (parts.isEmpty()) return;
        GuiGraphicsExtractor ext = r.guiGraphicsWrapper();
        r.withExtraction(() -> ext.submitPictureInPictureRenderState(new SidesSceneRender.State((int) x, (int) y,
                (int) Math.ceil(x + s), (int) Math.ceil(y + s), List.copyOf(parts), new Matrix4f(model), 1F,
                new Matrix3x2f(ext.pose()), ext.peekScissorStack(), List.copyOf(washes))));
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

    // ------------------------------------------------------------------ tooltip and mouse

    private List<Component> tooltip() {
        if (!isMouseOver()) return List.of();
        List<Component> b = bar.tip(mx, my);
        if (b != null) return b;
        Neighbour n = hovered();
        if (n != null) return tip.apply(n);
        if (onSquare(mx, my)) return drawingTip.get();
        return hasLegend() ? legendTip.get() : List.of();
    }

    /** A corner button: Reset view, Fit, or Show neighbours. */
    private void press(int b) {
        String said = switch (b) {
            case SidesStage.B_NEIGHBOURS -> (showBlocks = !showBlocks) ? "neighbours.on" : "neighbours.off";
            case SidesStage.B_FIT -> {
                view.fit(centres(neighbours.get()));
                yield "fit.done";
            }
            default -> {
                view.reset();
                yield "reset.done";
            }
        };
        say.accept(Component.translatable("ui.draconicascension.sides.scene." + said));
        UiSounds.Client.click();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isMouseOver() || button > 1 || !onSquare(mouseX, mouseY)) return false;
        if (bar.over(mouseX, mouseY)) {
            if (button != 0) return true;
            int b = bar.pressed(mouseX, mouseY);
            if (b >= 0) press(b);
            else if (bar.at(mouseX, mouseY) >= 0) say.accept(SidesStage.none());
            return true;
        }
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
                double s = square();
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
        if (!isMouseOver() || !onSquare(mouseX, mouseY)) return false;
        view.scroll(scrollY);
        return true;
    }
}
