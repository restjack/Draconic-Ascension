package dev.restjack.draconicascension.deco.client;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

import com.mojang.math.Quadrant;
import dev.restjack.draconicascension.deco.Deco;
import dev.restjack.draconicascension.deco.DecoIds;
import dev.restjack.draconicascension.deco.DecoJoin.Side;
import dev.restjack.draconicascension.deco.EnergyTrimBlock;
import dev.restjack.draconicascension.deco.TrimJoin;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/**
 * Energy trim corners (#295). The blockstate only knows the trims next to a trim on its own face; a corner needs the
 * trim in front of it (inside corners) too. This model wraps the baked model of every trim state, looks the corners up
 * with {@link EnergyTrimBlock#kind} while the chunk mesh is built and adds the corner pieces of
 * tools/make_deco_blocks.py, turned like the trim's own multipart: the arm and the bend of an inside corner
 * ({@code <trim>_bend_<side>}), the arm and, on one of the two trims, the cap over the edge of an outside corner
 * ({@code <trim>_cap_<side>}, #312). Nothing is stored, so
 * old saves load as before; a trim placed or broken next to a corner re-meshes the sections around it.
 */
public final class TrimCornerModel extends DelegateBlockStateModel {
    /** One trim block and its id (the folder of its piece models). */
    private record Look(Block block, String trim) {}

    private static final Map<String, StandaloneModelKey<BlockStateModelPart>> KEYS = new HashMap<>();
    private static final String[] PIECES = {"arm", "bend", "cap"};

    /** Per facing (Direction order) and world side (Direction order): the arm, bend and cap, or null off the plane. */
    private final BlockStateModelPart[][][] parts;

    private TrimCornerModel(BlockStateModel delegate, BlockStateModelPart[][][] parts) {
        super(delegate);
        this.parts = parts;
    }

    private static List<Look> looks() {
        List<Look> out = new java.util.ArrayList<>();
        for (int i = 0; i < Deco.TIERS.length; i++) out.add(new Look(Deco.TRIMS.get(i).get(), DecoIds.ids(Deco.TIERS[i]).get("trim")));
        return out;
    }

    private static String path(String trim, String piece, Side local) {
        return "block/deco/" + trim + "_" + piece + "_" + local.key();
    }

    private static StandaloneModelKey<BlockStateModelPart> key(String path, Side facing) {
        return KEYS.computeIfAbsent(path + "@" + facing.key(), k -> new StandaloneModelKey<>(() -> MODID + ":" + k));
    }

    /** Loads every corner piece, once per facing with the trim multipart's rotation. */
    static void registerModels(ModelEvent.RegisterStandalone e) {
        for (Look look : looks())
            for (Side facing : Side.values()) {
                int[] r = TrimJoin.rotation(facing);
                var state = new Variant.SimpleModelState(quadrant(r[0]), quadrant(r[1]), Quadrant.R0, false).asModelState();
                for (String piece : PIECES)
                    for (Side local : new Side[]{Side.NORTH, Side.SOUTH, Side.WEST, Side.EAST}) {
                        String path = path(look.trim(), piece, local);
                        e.register(key(path, facing), SimpleUnbakedStandaloneModel.simpleModelWrapper(
                                Identifier.fromNamespaceAndPath(MODID, path), state));
                    }
            }
    }

    private static Quadrant quadrant(int quarters) {
        return Quadrant.values()[quarters & 3];
    }

    /** Wraps the baked model of every state of every trim. */
    static void wrapModels(ModelEvent.ModifyBakingResult e) {
        var result = e.getBakingResult();
        for (Look look : looks()) {
            BlockStateModelPart[][][] parts = new BlockStateModelPart[6][6][];
            for (Side facing : Side.values())
                for (Side world : Side.values()) {
                    if (!TrimJoin.inPlane(facing, world)) continue;
                    Side local = TrimJoin.local(facing, world);
                    BlockStateModelPart[] p = new BlockStateModelPart[PIECES.length];
                    for (int i = 0; i < PIECES.length; i++)
                        p[i] = result.standaloneModels().get(key(path(look.trim(), PIECES[i], local), facing));
                    parts[facing.ordinal()][world.ordinal()] = p;
                }
            for (BlockState s : look.block().getStateDefinition().getPossibleStates())
                result.blockStateModels().computeIfPresent(s, (k, m) -> new TrimCornerModel(m, parts));
        }
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> out) {
        delegate.collectParts(level, pos, state, random, out);
        Direction facing = state.getValue(EnergyTrimBlock.FACING);
        for (Direction d : Direction.values()) {
            if (d.getAxis() == facing.getAxis()) continue;
            TrimJoin.Kind kind = EnergyTrimBlock.kind(state, level, pos, d);
            if (kind != TrimJoin.Kind.INNER && kind != TrimJoin.Kind.OUTER) continue;
            BlockStateModelPart[] p = parts[facing.ordinal()][d.ordinal()];
            add(out, p[0]);
            if (kind == TrimJoin.Kind.INNER) add(out, p[1]);
            else if (TrimJoin.cap(EnergyTrimBlock.side(facing), EnergyTrimBlock.side(d))) add(out, p[2]); // #312
        }
    }

    private static void add(List<BlockStateModelPart> out, BlockStateModelPart part) {
        if (part != null) out.add(part);
    }
}
