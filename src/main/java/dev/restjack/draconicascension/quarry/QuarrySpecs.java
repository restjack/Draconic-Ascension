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
        t.putInt("floor", s.floor());
        t.putInt("side", s.side());
        t.putIntArray("box", new int[]{s.bx(), s.by(), s.bz(), s.bw(), s.bh(), s.bl()});
        t.putInt("tsize", s.tsize());
        t.putInt("tlength", s.tlength());
        t.putInt("ty", s.ty());
        t.putBoolean("lights", s.lights());
        if (s.after() != 0) t.putInt("after", s.after()); // #537
        if (s.tmark()) t.putIntArray("tmark", new int[]{s.tx(), s.tz()});
        if (s.drain()) t.putBoolean("drain", true); // #540: Drain only is the job's own
        return t;
    }

    /**
     * #532: a setup saved as a Lane with Turn at the end (removed): it loads as the Box it covered
     * ({@link QuarryMath#turnBox}), which needs the quarry's place, so the tile converts it.
     */
    public static boolean turned(CompoundTag t) {
        return t.getBooleanOr("turn", false) && t.getIntOr("mode", Spec.DEFAULT.mode()) == QuarryMath.LANE;
    }

    /** A setup from NBT; what is missing takes {@link Spec#DEFAULT}'s value (an old Turn flag is dropped: see {@link #turned}). */
    public static Spec load(CompoundTag t) {
        Spec d = Spec.DEFAULT;
        int[] b = t.getIntArray("box").orElse(new int[0]);
        if (b.length != 6) b = new int[]{d.bx(), d.by(), d.bz(), d.bw(), d.bh(), d.bl()};
        int[] m = t.getIntArray("tmark").orElse(new int[0]);
        return new Spec(t.getIntOr("mode", d.mode()), t.getIntOr("dir", d.dir()), t.getIntOr("length", d.length()), t.getIntOr("floor", d.floor()), t.getIntOr("side", d.side()), b[0], b[1], b[2], b[3], b[4], b[5],
                t.getIntOr("tsize", d.tsize()), t.getIntOr("tlength", d.tlength()), t.getIntOr("ty", d.ty()), t.getBooleanOr("lights", d.lights()),
                t.getIntOr("after", 0), m.length == 2, m.length == 2 ? m[0] : 0, m.length == 2 ? m[1] : 0, // #537: older saves start just past the casings
                t.getBooleanOr("drain", false)); // #540: older saves: off (the tile's own "drain_only" said it for the set job)
    }
}
