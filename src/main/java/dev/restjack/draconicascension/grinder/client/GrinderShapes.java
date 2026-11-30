package dev.restjack.draconicascension.grinder.client;

import codechicken.lib.vec.Vector3;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.export.ShapeWriter;
import dev.restjack.draconicascension.grinder.GrinderLogic;
import dev.restjack.draconicascension.rift.client.ShapeExport;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;

import java.util.List;

/**
 * Shape export source (see {@link ShapeExport}): the Draconic Mob Grinder's fan and two swords (Draconic Evolution's
 * models, so private viewer only), facing north, fan at full speed, the swords taking turns to strike one sample mob
 * 2 blocks out at the Draconic strike interval (default config). The kill zone at the tier's largest size goes in the
 * meta as {@code area} (block corners, the grinder at 0, 0, 0).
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
            meta.addProperty("fanSpeed", 1F);
            JsonArray target = new JsonArray();
            target.add(TARGET.x);
            target.add(TARGET.y);
            target.add(TARGET.z);
            meta.add("target", target);
            int size = TU.maxSize()[TIER];
            int[] z = GrinderLogic.zone(0, 0, 0, FACING.getStepX(), FACING.getStepZ(), size);
            JsonArray area = new JsonArray();
            for (int k = 0; k < 6; k++) area.add(k < 3 ? z[k] : z[k] + 1);
            meta.add("area", area); // minX, minY, minZ, maxX, maxY, maxZ
            meta.addProperty("size", size);
        }

        @Override
        public void emit(MultiBufferSource buffers, int frame) {
            float a = ShapeWriter.strikeAnim(frame, interval, 0, speed), b = ShapeWriter.strikeAnim(frame, interval, 1, speed);
            PoseStack.Pose pose = new PoseStack().last();
            // a finished animation drops its target (MobGrinderTile.clientTick): the sword rests
            GrinderRenderer.swords(pose, buffers.getBuffer(GrinderRenderer.SWORD), LIGHT, FACING, CENTRE.copy(),
                    a < 1 ? TARGET.copy() : null, a, b < 1 ? TARGET.copy() : null, b);
            GrinderRenderer.fan(pose, buffers.getBuffer(GrinderRenderer.FAN), LIGHT, FACING, frame * 1.0);
        }
    }
}
