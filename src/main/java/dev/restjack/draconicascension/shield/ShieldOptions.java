package dev.restjack.draconicascension.shield;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * #506: the settings a Shield Gauntlet keeps (its settings screen, {@code ShieldScreen}), saved on the item as the
 * {@code shield_options} component. A gauntlet without it uses {@link #DEFAULT}. Reflect and who passes keep their own
 * components from #500 ({@code shield_reflect}, {@code shield_friends}).
 *
 * @param on         the shield is switched on (off: no shield and no drain)
 * @param radius     the size picked, in blocks; 0: the tier's full size. Never above the tier's radius on the server.
 * @param pulseOnHit a knockback pulse goes off by itself when a hit wakes the shield (if the server allows it)
 * @param edgeDamage hostile mobs pushed out take a little damage (if the server allows it)
 * @param look       how the wearer sees their own dome: {@link ShieldMath.DomeLook} ordinal (Normal, Faint, Hidden)
 * @param ground     the bright ring where the dome meets the ground; off: no ring, and the dome fades out toward the
 *                   ground, so it leaves no circle on the floor
 * @param myShots    #509 "My shots pass": the wearer's own shots (and friends', if friends pass) go out through the
 *                   shield; off: they stop at the edge like everyone else's (if the server allows the setting)
 */
public record ShieldOptions(boolean on, int radius, boolean pulseOnHit, boolean edgeDamage, int look, boolean ground, boolean myShots) {
    public static final ShieldOptions DEFAULT = new ShieldOptions(true, 0, true, true, 0, true, true);

    /** #506 settings without the #509 field: "My shots pass" on. */
    public ShieldOptions(boolean on, int radius, boolean pulseOnHit, boolean edgeDamage, int look, boolean ground) {
        this(on, radius, pulseOnHit, edgeDamage, look, ground, true);
    }

    /** Saved form: every field optional, a missing one takes its default. */
    public static final Codec<ShieldOptions> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("on", true).forGetter(ShieldOptions::on),
            Codec.INT.optionalFieldOf("radius", 0).forGetter(ShieldOptions::radius),
            Codec.BOOL.optionalFieldOf("pulse_on_hit", true).forGetter(ShieldOptions::pulseOnHit),
            Codec.BOOL.optionalFieldOf("edge_damage", true).forGetter(ShieldOptions::edgeDamage),
            Codec.INT.optionalFieldOf("look", 0).forGetter(ShieldOptions::look),
            Codec.BOOL.optionalFieldOf("ground", true).forGetter(ShieldOptions::ground),
            Codec.BOOL.optionalFieldOf("my_shots", true).forGetter(ShieldOptions::myShots) // #509
    ).apply(i, ShieldOptions::new));

    public static final StreamCodec<ByteBuf, ShieldOptions> STREAM = StreamCodec.composite(
            ByteBufCodecs.BOOL, ShieldOptions::on,
            ByteBufCodecs.VAR_INT, ShieldOptions::radius,
            ByteBufCodecs.BOOL, ShieldOptions::pulseOnHit,
            ByteBufCodecs.BOOL, ShieldOptions::edgeDamage,
            ByteBufCodecs.VAR_INT, ShieldOptions::look,
            ByteBufCodecs.BOOL, ShieldOptions::ground,
            ByteBufCodecs.BOOL, ShieldOptions::myShots,
            ShieldOptions::new);

    /** The gauntlet's settings, or {@link #DEFAULT}. */
    public static ShieldOptions of(ItemStack stack) {
        ShieldOptions o = stack.isEmpty() ? null : stack.get(ShieldGauntlets.OPTIONS.get());
        return o != null ? o : DEFAULT;
    }

    /**
     * What the server keeps of settings a client sent: the size 1 up to {@code max} (the tier's radius on this server;
     * the full size is kept as 0, so it follows the server's radius), the look one of the three.
     */
    public ShieldOptions clean(int max) {
        int r = radius <= 0 || radius >= max ? 0 : Math.max(1, radius);
        int l = look >= 0 && look < ShieldMath.DomeLook.values().length ? look : 0;
        return new ShieldOptions(on, r, pulseOnHit, edgeDamage, l, ground, myShots);
    }

    public ShieldMath.DomeLook domeLook() {
        return ShieldMath.DomeLook.of(look);
    }

    public ShieldOptions withOn(boolean v) {
        return new ShieldOptions(v, radius, pulseOnHit, edgeDamage, look, ground, myShots);
    }

    public ShieldOptions withRadius(int v) {
        return new ShieldOptions(on, v, pulseOnHit, edgeDamage, look, ground, myShots);
    }

    public ShieldOptions withPulseOnHit(boolean v) {
        return new ShieldOptions(on, radius, v, edgeDamage, look, ground, myShots);
    }

    public ShieldOptions withEdgeDamage(boolean v) {
        return new ShieldOptions(on, radius, pulseOnHit, v, look, ground, myShots);
    }

    public ShieldOptions withLook(int v) {
        return new ShieldOptions(on, radius, pulseOnHit, edgeDamage, v, ground, myShots);
    }

    public ShieldOptions withGround(boolean v) {
        return new ShieldOptions(on, radius, pulseOnHit, edgeDamage, look, v, myShots);
    }

    public ShieldOptions withMyShots(boolean v) {
        return new ShieldOptions(on, radius, pulseOnHit, edgeDamage, look, ground, v);
    }
}
