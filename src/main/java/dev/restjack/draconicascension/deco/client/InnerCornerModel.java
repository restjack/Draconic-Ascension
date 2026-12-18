package dev.restjack.draconicascension.deco.client;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

import dev.restjack.draconicascension.deco.Deco;
import dev.restjack.draconicascension.deco.DecoIds;
import dev.restjack.draconicascension.deco.DecoJoin;
import dev.restjack.draconicascension.deco.JoinSides;
import dev.restjack.draconicascension.deco.LightMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jspecify.annotations.Nullable;

/**
 * Inside corners of joined decorative blocks (#221). A face quarter whose two sides are joined but whose diagonal is
 * not ({@link DecoJoin#innerCorners}) is the concave corner of an L: the blockstate's multipart only knows the six
 * sides, so it draws the middle there. This model wraps the baked model of every joining block (Rift lamps (not the old
 * inverted ones, #552), Rift rune stone, polished stone, Crystal Glass (#371), every tier), looks the diagonal up while the chunk mesh is built,
 * and draws the inside-corner quarter models of tools/make_deco_connect.py ({@code ..._i}) there:
 * <ul>
 * <li>lamps and polished stone: the middle quads of that quarter are dropped and the inside-corner piece takes their
 * place (the lamp's glow is drawn in a later pass, so laying a piece over it would not hide it);</li>
 * <li>rune stone: only the frame's inside corner is laid over the middle, so the #220 vein variant stays as picked.</li>
 * </ul>
 * Nothing is stored: no blockstate property, no block entity, so old saves load as before. A block placed or broken on
 * the diagonal re-meshes the sections around it, so the corner follows.
 */
public final class InnerCornerModel extends DelegateBlockStateModel {
    /** How one joining block draws its inside corners: per {@link DecoJoin#PAIRS} entry, lit and unlit (lamps). */
    record Look(Block block, String lit, @Nullable String unlit, boolean overlay) {}

    private static final List<Look> LOOKS = new ArrayList<>();
    private static final Map<String, StandaloneModelKey<BlockStateModelPart>> KEYS = new HashMap<>();

    private final BlockStateModelPart[] lit, unlit;
    private final boolean overlay;

    private InnerCornerModel(BlockStateModel delegate, BlockStateModelPart[] lit, BlockStateModelPart[] unlit, boolean overlay) {
        super(delegate);
        this.lit = lit;
        this.unlit = unlit;
        this.overlay = overlay;
    }

    /** The looks, once the blocks exist: model folders as make_deco_connect.py names them. */
    private static List<Look> looks() {
        if (LOOKS.isEmpty()) {
            for (String t : Deco.TIERS) {
                var id = DecoIds.ids(t);
                String lamp = "block/deco/join/" + id.get("lamp") + "/";
                // #552: not the old inverted lamp: it has one look (it becomes the plain lamp on chunk load)
                LOOKS.add(new Look(Deco.ALL.get(id.get("lamp")).get(), lamp + "on/", lamp + "off/", false));
                LOOKS.add(new Look(Deco.ALL.get(id.get("rune")).get(), "block/deco/join/" + id.get("rune") + "/", null, true));
                LOOKS.add(new Look(Deco.ALL.get(id.get("polished")).get(), "block/deco/join/" + id.get("polished") + "/", null, false));
                for (String g : List.of("glass", "tinted_glass", "clear_glass")) // #371, #378: the frame's inside corner, like polished stone
                    LOOKS.add(new Look(Deco.ALL.get(id.get(g)).get(), "block/deco/join/" + id.get(g) + "/", null, false));
            }
        }
        return LOOKS;
    }

    private static StandaloneModelKey<BlockStateModelPart> key(String folder, DecoJoin.Pair pair) {
        String path = folder + pair.modelName() + "_i";
        return KEYS.computeIfAbsent(path, p -> new StandaloneModelKey<>(() -> MODID + ":" + p));
    }

    /** Loads every inside-corner quarter model with the other models. */
    static void registerModels(ModelEvent.RegisterStandalone e) {
        java.util.Set<String> done = new java.util.HashSet<>();
        for (Look look : looks())
            for (String folder : look.unlit() == null ? List.of(look.lit()) : List.of(look.lit(), look.unlit()))
                for (DecoJoin.Pair pair : DecoJoin.PAIRS)
                    if (done.add(folder + pair.modelName()))
                        e.register(key(folder, pair), SimpleUnbakedStandaloneModel.simpleModelWrapper(
                                Identifier.fromNamespaceAndPath(MODID, folder + pair.modelName() + "_i")));
    }

    /** Wraps the baked model of every state of every joining block. */
    static void wrapModels(ModelEvent.ModifyBakingResult e) {
        var result = e.getBakingResult();
        for (Look look : looks()) {
            BlockStateModelPart[] lit = parts(result, look.lit());
            BlockStateModelPart[] unlit = look.unlit() == null ? lit : parts(result, look.unlit());
            for (BlockState s : look.block().getStateDefinition().getPossibleStates())
                result.blockStateModels().computeIfPresent(s, (k, m) -> new InnerCornerModel(m, lit, unlit, look.overlay()));
        }
    }

    private static BlockStateModelPart[] parts(net.minecraft.client.resources.model.ModelBakery.BakingResult result, String folder) {
        BlockStateModelPart[] out = new BlockStateModelPart[DecoJoin.PAIRS.size()];
        for (int i = 0; i < out.length; i++) out[i] = result.standaloneModels().get(key(folder, DecoJoin.PAIRS.get(i)));
        return out;
    }

    /** Lamps: lit as the blockstate picks it (make_deco_connect.LIT). */
    private static boolean lit(BlockState state) {
        if (!state.hasProperty(LightMode.MODE) || !state.hasProperty(RedstoneLampBlock.LIT)) return true;
        return state.getValue(LightMode.MODE).lit(state.getValue(RedstoneLampBlock.LIT));
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        int corners = JoinSides.innerCorners(state, level, pos);
        if (corners == 0) {
            delegate.collectParts(level, pos, state, random, parts);
            return;
        }
        if (overlay) {
            delegate.collectParts(level, pos, state, random, parts);
        } else {
            List<BlockStateModelPart> own = new ArrayList<>();
            delegate.collectParts(level, pos, state, random, own);
            for (BlockStateModelPart p : own) parts.add(new Without(p, corners));
        }
        BlockStateModelPart[] mine = lit(state) ? lit : unlit;
        for (int i = 0; i < mine.length; i++)
            if ((corners & 1 << i) != 0 && mine[i] != null) parts.add(mine[i]);
    }

    /** True when {@code quad} lies on a face quarter that is an inside corner (a bit of {@code corners}). */
    static boolean inCorner(BakedQuad quad, int corners) {
        Direction.Axis axis = quad.direction().getAxis();
        float x = 0, y = 0, z = 0;
        for (int v = 0; v < 4; v++) {
            x += quad.position(v).x() / 4;
            y += quad.position(v).y() / 4;
            z += quad.position(v).z() / 4;
        }
        for (int i = 0; i < DecoJoin.PAIRS.size(); i++) {
            if ((corners & 1 << i) == 0) continue;
            DecoJoin.Pair p = DecoJoin.PAIRS.get(i);
            if (!p.axis().equals(axis.getName())) continue;
            if (towards(JoinSides.direction(p.du()), x, y, z) && towards(JoinSides.direction(p.dv()), x, y, z)) return true;
        }
        return false;
    }

    private static boolean towards(Direction d, float x, float y, float z) {
        double c = d.getAxis().choose(x, y, z);
        return d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? c > 0.5 : c < 0.5;
    }

    /** A part with the quads of the inside-corner quarters left out (their middle piece). */
    private record Without(BlockStateModelPart part, int corners) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            List<BakedQuad> quads = part.getQuads(direction);
            List<BakedQuad> out = null;
            for (int i = 0; i < quads.size(); i++) {
                BakedQuad q = quads.get(i);
                if (inCorner(q, corners)) {
                    if (out == null) out = new ArrayList<>(quads.subList(0, i));
                } else if (out != null) {
                    out.add(q);
                }
            }
            return out == null ? quads : out;
        }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() {
            return part.useAmbientOcclusion();
        }

        @Override
        public TriState ambientOcclusion() {
            return part.ambientOcclusion();
        }

        @Override
        public Material.Baked particleMaterial() {
            return part.particleMaterial();
        }

        @Override
        public int materialFlags() {
            return part.materialFlags();
        }
    }
}
