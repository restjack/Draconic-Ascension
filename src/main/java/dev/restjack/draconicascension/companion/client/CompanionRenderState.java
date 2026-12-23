package dev.restjack.draconicascension.companion.client;

import dev.restjack.draconicascension.companion.CompanionRules;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

/** What the Crystal Companion's model and glow layer need from the entity for one frame (#613). */
public class CompanionRenderState extends LivingEntityRenderState {
    public boolean sitting, lying;
    public float tailAngle = CompanionRules.Tail.LEVEL.angle;
    public float shakeAnim;
    public float wetShade = 1F;
    /** 0 day to 1 night: the heart glows brighter. */
    public float night;
    public CompanionRules.Idle idle = CompanionRules.Idle.NONE;
    public float idleWeight;
    /** 1 at the start of a pounce or bite, easing to 0 (#613 part 2). */
    public float pounce;
    /** 0 to 1 and back over the farm pose (#613 part 4): head down, seeds from the snout. */
    public float farm;
    /** 0 Draconium to 3 Chaos (#613 part 5): the shard set and the texture. */
    public int tier;
    /** The dye colour of the crystals (#613 part 6, a dye colour id), -1 for the tier's own. */
    public int dye = -1;
    /**
     * #671: the crystals' tint this frame (RGB): its own colour, the rainbow's, or the dye's; -1 for the tier's own
     * colour.
     */
    public int tint = -1;
    /** #671: the glow setting, 0 (off) to 1. */
    public float glowFactor = 1F;
    /** #671: the collar setting (off: the stone shows where the collar band was). */
    public boolean collar = true;
    /** #671: "Show area" on: the area's box, relative to the creature's feet; null when off or none. */
    public net.minecraft.world.phys.AABB area;

    /** The wolf's shake roll. */
    public float bodyRoll(float offset) {
        float p = Mth.clamp((shakeAnim + offset) / 1.8F, 0F, 1F);
        return Mth.sin(p * Mth.PI) * Mth.sin(p * Mth.PI * 11.0F) * 0.15F * Mth.PI;
    }
}
