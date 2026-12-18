package dev.restjack.draconicascension.bench;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.showcase.DevShowcase;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * Dev tool (#382): builds and clears a {@link PerfPlan.Kind} in a world, on the server thread. Shared by the client FPS
 * bench (its local server), the dedicated-server check ({@link ServerBench}) and the GameTests. {@code origin} is the
 * block on the ground's top face under the camera: layouts are relative to it.
 */
public final class PerfWorld {
    private PerfWorld() {}

    /** Runs the kind's setblock lines (the same text a function file would hold). Returns the lines that failed. */
    public static int place(ServerLevel level, PerfPlan.Kind kind, BlockPos origin) {
        CommandSourceStack src = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput();
        int failed = 0;
        for (String line : PerfPlan.commands(kind, origin.getX(), origin.getY(), origin.getZ())) {
            try {
                level.getServer().getCommands().getDispatcher().execute(line, src);
            } catch (Exception e) {
                if (failed++ == 0) DraconicAscension.LOG.warn("Perf bench (#382): {} failed: {}", line, e.getMessage());
            }
        }
        return failed;
    }

    /** Sets every block the kind placed back to air, the last placed first; #591: a working-quarry kind's ground and chests too. */
    public static void clear(ServerLevel level, PerfPlan.Kind kind, BlockPos origin) {
        if (kind.work() == PerfPlan.Work.DE) { // #518: the reactor set cold first, then the whole box (Draconic changes blocks round its own)
            BenchDraconic.clear(level, DePlan.scene(kind), origin);
            return;
        }
        List<PerfPlan.Placed> l = PerfPlan.layout(kind);
        for (int i = l.size() - 1; i >= 0; i--) {
            PerfPlan.Placed p = l.get(i);
            level.setBlock(origin.offset(p.x(), p.y(), p.z()), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        if (kind.work().quarries()) BenchQuarries.clear(level, origin);
    }

    /**
     * After {@link #place}: what the kind needs to run that a setblock line can't give. #591: the working-quarry kinds'
     * jobs ({@link BenchQuarries#start}); #518: the Draconic scenes' links, forming and starts ({@link BenchDraconic#work}).
     * Returns how many units are at work (ready, for an idle Draconic scene; 0 for the other kinds).
     */
    public static int work(ServerLevel level, PerfPlan.Kind kind, BlockPos origin) {
        if (kind.work() == PerfPlan.Work.DE) return BenchDraconic.work(level, DePlan.scene(kind), origin);
        return kind.work().quarries() ? BenchQuarries.start(level, origin) : 0;
    }

    /** {@link PerfPlan.Work#BIND} (and #518's side-by-side scene): what {@code /da devshowcase bind} does, inside the kind's box. */
    public static DevShowcase.Result bind(ServerLevel level, PerfPlan.Kind kind, BlockPos origin, ServerPlayer player) {
        int[] b = PerfPlan.box(kind);
        boolean binds = kind.work() == PerfPlan.Work.BIND || kind.work() == PerfPlan.Work.DE && DePlan.scene(kind).bind();
        if (!binds || b == null) return null;
        return DevShowcase.bind(level, origin.offset(b[0], b[1], b[2]), origin.offset(b[3], b[4], b[5]), player);
    }

    /** The block id a setblock block argument names (before its states and data). */
    public static Identifier blockId(String block) {
        int end = block.length();
        for (char c : new char[]{'[', '{'}) {
            int i = block.indexOf(c);
            if (i >= 0) end = Math.min(end, i);
        }
        return Identifier.parse(block.substring(0, end));
    }

    /** How many of the kind's blocks the world (client or server) has in their place. */
    public static int present(BlockGetter level, PerfPlan.Kind kind, BlockPos origin) {
        int n = 0;
        for (PerfPlan.Placed p : PerfPlan.layout(kind)) {
            Block want = BuiltInRegistries.BLOCK.getValue(blockId(p.block()));
            if (level.getBlockState(origin.offset(p.x(), p.y(), p.z())).getBlock() == want) n++;
        }
        return n;
    }
}
