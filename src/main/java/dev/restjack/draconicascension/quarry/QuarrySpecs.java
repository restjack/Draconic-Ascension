package dev.restjack.draconicascension.quarry;

import net.minecraft.nbt.CompoundTag;

import static dev.restjack.draconicascension.quarry.QuarryMath.Spec;

/**
 * #511 part 2: a Crystal Quarry job setup ({@link Spec}) as NBT, for the tile, the dropped controller, the queue and the
 * screen's setup packet. Kept out of {@link QuarryMath} so its unit tests need no game classes.
 */
public final class QuarrySpecs {
    private QuarrySpecs() {}

    public static CompoundTag save(Spec s) {
        CompoundTag t = new CompoundTag();
        t.putInt("mode", s.mode());
        t.putInt("dir", s.dir());
        t.putInt("length", s.length());
        t.putBoolean("turn", s.turn());
        t.putInt("floor", s.floor());
        t.putInt("side", s.side());
        t.putIntArray("box", new int[]{s.bx(), s.by(), s.bz(), s.bw(), s.bh(), s.bl()});
        t.putInt("tsize", s.tsize());
        t.putInt("tlength", s.tlength());
        t.putInt("ty", s.ty());
        t.putBoolean("lights", s.lights());
        return t;
    }

    /** A setup from NBT; what is missing takes {@link Spec#DEFAULT}'s value. */
    public static Spec load(CompoundTag t) {
        Spec d = Spec.DEFAULT;
        int[] b = t.getIntArray("box").orElse(new int[0]);
        if (b.length != 6) b = new int[]{d.bx(), d.by(), d.bz(), d.bw(), d.bh(), d.bl()};
        return new Spec(t.getIntOr("mode", d.mode()), t.getIntOr("dir", d.dir()), t.getIntOr("length", d.length()), t.getBooleanOr("turn", d.turn()),
                t.getIntOr("floor", d.floor()), t.getIntOr("side", d.side()), b[0], b[1], b[2], b[3], b[4], b[5],
                t.getIntOr("tsize", d.tsize()), t.getIntOr("tlength", d.tlength()), t.getIntOr("ty", d.ty()), t.getBooleanOr("lights", d.lights()));
    }
}
