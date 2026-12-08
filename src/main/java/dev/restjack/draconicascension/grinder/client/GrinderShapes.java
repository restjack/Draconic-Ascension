package dev.restjack.draconicascension.grinder.client;

import codechicken.lib.vec.Vector3;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.export.ShapeWriter;
import dev.restjack.draconicascension.grinder.GrinderLogic;
import dev.restjack.draconicascension.rift.client.ShapeExport;
import dev.restjack.draconicascension.ui.BoxPicker;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;

import java.util.List;

/**
 * Shape export source (see {@link ShapeExport}): the Draconic Mob Grinder's two swords (DA's own, UVs 0..1 on
 * {@code sword_draconic.png}), facing north, the swords taking turns to strike one sample mob
 * 2 blocks out at the Draconic strike interval (default config). The kill zone goes in the meta as {@code area}
 * (block corners, the grinder at 0, 0, 0): the shared zone box of a new grinder (#126 on #109's box, front of the face;
 * {@link GrinderLogic#newBox}), with its {@code radius}, {@code offset} and {@code anchor} (#160).
 */
public final class GrinderShapes {
    private GrinderShapes() {}

    private static final int TIER = GrinderLogic.DRACONIC, LIGHT = 0xF000F0;
    private static final Direction FACING = Direction.NORTH;
    private static final GrinderLogic.Tuning TU = GrinderLogic.Tuning.DEFAULT;
    /** A zombie-sized mob standing 2 blocks in front: aimed at half its height. */
    private static final Vector3 CENTRE = new Vector3(0.5, 0.5, 0.5), TARGET = new Vector3(0.5, 0.9, -1.5);

    public static List<ShapeExport.Source> sources() {
        return List.of(new Grinder());
    }

    private static final class Grinder implements ShapeExport.Source {
        private final int interval = TU.interval()[TIER];
        /** As MobGrinderTile.animSpeed. */
        private final float speed = 0.425F / Math.max(1, interval);

        @Override
        public String name() {
            return "mob_grinder";
        }

        @Override
        public void head(JsonObject meta) {
            meta.addProperty("block", GrinderLogic.TIER_NAMES[TIER] + "_mob_grinder");
            meta.addProperty("tier", TIER);
            meta.addProperty("facing", FACING.getSerializedName());
            meta.addProperty("interval", interval);
            JsonArray target = new JsonArray();
            target.add(TARGET.x);
            target.add(TARGET.y);
            target.add(TARGET.z);
            meta.add("target", target);
            int size = TU.maxSize()[TIER];
            int[] z = GrinderLogic.newBox(size, BoxPicker.Face.of(FACING.getStepX(), FACING.getStepY(), FACING.getStepZ()));
            JsonArray area = new JsonArray();
            for (int k = 0; k < 6; k++) area.add(k < 3 ? z[k] : z[k] + 1);
            meta.add("area", area); // minX, minY, minZ, maxX, maxY, maxZ
            meta.add("radius", ints(GrinderLogic.radiusFromSize(size)));
            meta.add("offset", ints(new int[3]));
            meta.addProperty("anchor", "front");
            meta.addProperty("size", size); // the tier's largest old zone size (before #126), kept for older readers
        }

        private static JsonArray ints(int[] v) {
            JsonArray a = new JsonArray();
            for (int i : v) a.add(i);
            return a;
        }

        @Override
        public void emit(MultiBufferSource buffers, int frame) {
            float a = ShapeWriter.strikeAnim(frame, interval, 0, speed), b = ShapeWriter.strikeAnim(frame, interval, 1, speed);
            PoseStack.Pose pose = new PoseStack().last();
            // a finished animation drops its target (MobGrinderTile.clientTick): the sword rests
            GrinderRenderer.swords(pose, buffers.getBuffer(GrinderRenderer.sword(TIER)), LIGHT, FACING, CENTRE.copy(),
                    a < 1 ? TARGET.copy() : null, a, b < 1 ? TARGET.copy() : null, b);
        }
    }
}
