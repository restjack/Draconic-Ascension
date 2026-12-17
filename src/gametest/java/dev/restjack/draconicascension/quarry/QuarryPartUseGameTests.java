package dev.restjack.draconicascension.quarry;

import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #511 fix: the controller is boxed in once built, so using a Quarry Casing or the Quarry Crystal of a formed quarry acts
 * as using the controller: the screen opens (the player's menu is that controller's {@link QuarryMenu}), a module item
 * goes into the controller (with the owner check), and a Laser Drill sneak-use links to the controller. A lone casing, or
 * one next to an unformed controller, does nothing; an unformed controller used says what is missing.
 */
public final class QuarryPartUseGameTests {
    private QuarryPartUseGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_part_opens_screen", box, 60, QuarryPartUseGameTests::opensScreen),
                new DAGameTests.Test("quarry_part_takes_module", box, 60, QuarryPartUseGameTests::takesModule),
                new DAGameTests.Test("quarry_part_unformed_does_nothing", box, 60, QuarryPartUseGameTests::unformed),
                new DAGameTests.Test("quarry_crystal_takes_power", box, 60, QuarryPartUseGameTests::crystalPower));
    }

    /** A fake player whose opened menu is kept (NeoForge's fake player opens none), like a real player's. */
    static final class MenuPlayer extends FakePlayer {
        MenuPlayer(GameTestHelper h) {
            this(h, UUID.randomUUID());
        }

        private MenuPlayer(GameTestHelper h, UUID id) {
            super(h.getLevel(), new GameProfile(id, "da-qp-" + id.toString().substring(0, 6)));
        }

        @Override
        public OptionalInt openMenu(@Nullable MenuProvider provider, @Nullable Consumer<RegistryFriendlyByteBuf> extra) {
            if (provider == null) return OptionalInt.empty();
            containerMenu = provider.createMenu(1, getInventory(), this);
            return OptionalInt.of(1);
        }
    }

    static BlockHitResult hit(BlockPos abs) {
        return new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
    }

    /** Uses the block at {@code abs} with what the player holds in the main hand, as the game does (item first, then empty hand). */
    static InteractionResult use(GameTestHelper h, MenuPlayer p, BlockPos abs) {
        BlockState st = h.getLevel().getBlockState(abs);
        ItemStack held = p.getMainHandItem();
        if (!held.isEmpty()) {
            InteractionResult r = st.useItemOn(held, h.getLevel(), p, InteractionHand.MAIN_HAND, hit(abs));
            if (!(r instanceof InteractionResult.TryEmptyHandInteraction)) return r;
        }
        return st.useWithoutItem(h.getLevel(), p, hit(abs));
    }

    static void assertOpened(GameTestHelper h, MenuPlayer p, QuarryTile t, String what) {
        h.assertTrue(p.containerMenu instanceof QuarryMenu m && m.tile == t, what + ": the controller's screen opens (menu " + p.containerMenu + ")");
        p.containerMenu = p.inventoryMenu;
    }

    /** An empty hand on a casing (each of the eight) and on the crystal opens the controller's screen. */
    static void opensScreen(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        MenuPlayer p = new MenuPlayer(h);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "formed"))
                .thenExecute(() -> {
                    BlockPos c = h.absolutePos(s.controller());
                    for (int dx = -1; dx <= 1; dx++)
                        for (int dz = -1; dz <= 1; dz++) {
                            if (dx == 0 && dz == 0) continue;
                            InteractionResult r = use(h, p, c.offset(dx, 0, dz));
                            h.assertTrue(r.consumesAction(), "casing " + dx + "," + dz + " used: " + r);
                            assertOpened(h, p, t, "casing " + dx + "," + dz);
                        }
                    h.assertTrue(use(h, p, c.above()).consumesAction(), "crystal used");
                    assertOpened(h, p, t, "crystal");
                    h.assertTrue(Quarries.formedOf(h.getLevel(), c.above()) == t, "the crystal's quarry");
                    h.assertTrue(Quarries.formedOf(h.getLevel(), c.north()) == t, "a casing's quarry");
                    h.assertTrue(Quarries.formedOf(h.getLevel(), c) == null, "the controller is no part");
                })
                .thenSucceed();
    }

    /**
     * A module item used on a casing goes into the controller (used up, one fitted, no screen); a stranger's module on
     * an owned quarry is refused (the owner rule, as on the controller); a Laser Drill sneak-use on a casing links it to
     * the controller (the same controller again cancels).
     */
    static void takesModule(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        MenuPlayer p = new MenuPlayer(h), stranger = new MenuPlayer(h);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "formed"))
                .thenExecute(() -> {
                    BlockPos c = h.absolutePos(s.controller());
                    t.owner.placed(p);
                    ItemStack mod = QuarryModuleGameTests.module(h, "item_drake_laser_shears");
                    p.setItemInHand(InteractionHand.MAIN_HAND, mod);
                    h.assertTrue(use(h, p, c.east()).consumesAction(), "module on a casing used");
                    h.assertTrue(mod.isEmpty(), "the module item was used up");
                    h.assertValueEqual(t.fitted().size(), 1, "one module fitted in the controller");
                    h.assertTrue(!(p.containerMenu instanceof QuarryMenu), "a module goes in, no screen");
                    ItemStack other = QuarryModuleGameTests.module(h, "item_drake_laser_muffler");
                    stranger.setItemInHand(InteractionHand.MAIN_HAND, other);
                    use(h, stranger, c.west());
                    h.assertValueEqual(other.getCount(), 1, "a stranger's module is refused");
                    h.assertValueEqual(t.fitted().size(), 1, "still one fitted");
                    // the Laser Drill: sneak + use on a casing links to the controller
                    ItemStack drill = new ItemStack(dev.restjack.draconicascension.laserdrill.LaserDrills.all().get(0));
                    p.setItemInHand(InteractionHand.MAIN_HAND, drill);
                    p.setShiftKeyDown(true);
                    drill.getItem().useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit(c.south())));
                    h.assertTrue(QuarryMarker.active(drill), "the drill links from a casing");
                    h.assertValueEqual(QuarryMarker.link(p, drill, c), QuarryMarker.Mark.CANCELLED, "linked to that controller");
                })
                .thenSucceed();
    }

    /**
     * A lone casing and a casing next to an unformed controller do nothing (no screen, the use passes on); the unformed
     * controller used says what is missing (3 of 8 casings, no crystal).
     */
    static void unformed(GameTestHelper h) {
        Site s = site(h);
        BlockPos lone = s.controller().offset(0, 2, 4), ctrl = s.controller().offset(0, 2, -4);
        h.setBlock(lone, Quarries.CASING.get());
        h.setBlock(ctrl, Quarries.CONTROLLERS.get(QuarryMath.DRAKE).get());
        h.setBlock(ctrl.north(), Quarries.CASING.get());
        h.setBlock(ctrl.south(), Quarries.CASING.get());
        h.setBlock(ctrl.east(), Quarries.CASING.get());
        QuarryTile t = h.getBlockEntity(ctrl, QuarryTile.class);
        t.testFeature = true;
        MenuPlayer p = new MenuPlayer(h);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(!t.isFormed(), "not formed");
                    for (BlockPos rel : new BlockPos[]{lone, ctrl.north()}) {
                        BlockPos abs = h.absolutePos(rel);
                        InteractionResult r = use(h, p, abs);
                        h.assertTrue(!r.consumesAction(), "an unformed casing passes: " + r);
                        h.assertTrue(!(p.containerMenu instanceof QuarryMenu), "no screen from an unformed casing");
                        h.assertTrue(Quarries.formedOf(h.getLevel(), abs) == null, "no formed quarry");
                    }
                    // the unformed controller: its screen opens and the status says what is missing
                    use(h, p, h.absolutePos(ctrl));
                    assertOpened(h, p, t, "unformed controller");
                    h.assertTrue(t.status.get().getContents() instanceof TranslatableContents tc
                            && tc.getKey().equals("msg.draconicascension.quarry.build_hint")
                            && tc.getArgs().length == 2 && Integer.valueOf(3).equals(tc.getArgs()[0])
                            && tc.getArgs()[1] instanceof net.minecraft.network.chat.Component m
                            && m.getContents() instanceof TranslatableContents mc && mc.getKey().endsWith(".missing"),
                            "the build hint: 3 of 8 casings, crystal missing (" + t.status.get() + ")");
                })
                .thenSucceed();
    }

    /**
     * #524: power into the Quarry Crystal of a formed quarry goes to the controller under it (OP and Energy, like a
     * casing); the crystal on an unformed controller takes none.
     */
    static void crystalPower(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        t.energy.modifyEnergyStored(-t.energy.getOPStored());
        // an unformed one beside it: a controller with only the crystal on top, no casings
        BlockPos ctrl = s.controller().offset(0, 0, 4);
        h.setBlock(ctrl, Quarries.CONTROLLERS.get(QuarryMath.DRAKE).get());
        h.setBlock(ctrl.above(), Quarries.CRYSTAL.get());
        QuarryTile lone = h.getBlockEntity(ctrl, QuarryTile.class);
        lone.testFeature = true;
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "formed"))
                .thenExecute(() -> {
                    BlockPos crystal = h.absolutePos(s.controller()).above();
                    h.assertValueEqual(t.energy.getOPStored(), 0L, "empty");
                    var op = h.getLevel().getCapability(CapabilityOP.OP, crystal, Direction.UP);
                    h.assertTrue(op != null, "power goes in through the crystal");
                    h.assertTrue(h.getLevel().getCapability(Capabilities.Energy.BLOCK, crystal, Direction.UP) != null,
                            "the crystal takes Energy too");
                    long in = op.receiveOP(1_000, false);
                    h.assertValueEqual(in, 1_000L, "it took the power");
                    h.assertValueEqual(t.energy.getOPStored(), 1_000L, "the controller under it holds it");
                    BlockPos loneCrystal = h.absolutePos(ctrl).above();
                    h.assertTrue(!lone.isFormed(), "the other one is not formed");
                    h.assertTrue(h.getLevel().getCapability(CapabilityOP.OP, loneCrystal, Direction.UP) == null,
                            "an unformed crystal takes no OP");
                    h.assertTrue(h.getLevel().getCapability(Capabilities.Energy.BLOCK, loneCrystal, Direction.UP) == null,
                            "an unformed crystal takes no Energy");
                    h.assertValueEqual(lone.energy.getOPStored(), 0L, "the unformed controller got nothing");
                })
                .thenSucceed();
    }
}
