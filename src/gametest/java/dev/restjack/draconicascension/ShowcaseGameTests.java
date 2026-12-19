package dev.restjack.draconicascension;

import com.brandon3055.draconicevolution.blocks.reactor.tileentity.TileReactorCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingInjector;
import com.brandon3055.brandonscore.api.TechLevel;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.restjack.draconicascension.deco.GlyphTileBlock;
import dev.restjack.draconicascension.grinder.MobGrinderTile;
import dev.restjack.draconicascension.launchpad.LaunchPadTile;
import dev.restjack.draconicascension.rift.RiftChannel;
import dev.restjack.draconicascension.rift.RiftCrystalTile;
import dev.restjack.draconicascension.rift.RiftData;
import dev.restjack.draconicascension.rift.RiftDeviceTile;
import dev.restjack.draconicascension.rift.RiftEngine;
import dev.restjack.draconicascension.riftcharge.ChargerTile;
import dev.restjack.draconicascension.showcase.DevShowcase;
import dev.restjack.draconicascension.spawner.SoulSpawnerTile;
import dev.restjack.draconicascension.spawner.SpawnerLogic;
import dev.restjack.draconicascension.tank.TankTile;
import dev.restjack.draconicascension.vault.VaultTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.functions.CommandFunction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #360: the showcase datapack (tools/capture/da_showcase) on the real command parser. ShowcaseCoverageTest checks that
 * all_showcase places every blockstate file's block; here the blockstate files must match the registered DA blocks, and
 * every command line of every showcase function must parse (block ids, block states, data) on this Minecraft version.
 * The big functions are not run: the showcase is far bigger than a test plot (the powered rows' parts and, #409,
 * da:de_screens whole are, below). Files are read from the checkout, found by
 * walking up from the server's folder.
 */
public final class ShowcaseGameTests {
    private ShowcaseGameTests() {}

    private static final String FUNCTIONS = "tools/capture/da_showcase/data/da/function";
    private static final String BLOCKSTATES = "src/main/resources/assets/draconicascension/blockstates";

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("showcase_blockstates_match_registry", DAGameTests.AIR_5x4x5, 20, ShowcaseGameTests::matchRegistry),
                new DAGameTests.Test("showcase_commands_parse", DAGameTests.AIR_5x4x5, 20, ShowcaseGameTests::commandsParse),
                new DAGameTests.Test("powered_deco_joins_hold", DAGameTests.AIR_32x6x32, 40, ShowcaseGameTests::decoJoinsHold), // #366
                new DAGameTests.Test("powered_weave_lamps_light", DAGameTests.AIR_32x4x32, 100, ShowcaseGameTests::weaveLampsLight), // #366
                new DAGameTests.Test("powered_bind_feeds_machines", DAGameTests.AIR_32x4x32, 300, ShowcaseGameTests::bindFeedsMachines), // #366
                new DAGameTests.Test("powered_showcase_binds_in_a_normal_game", DAGameTests.AIR_32x4x32, 300, ShowcaseGameTests::bindsInANormalGame), // #601
                new DAGameTests.Test("de_screens_function_builds", DAGameTests.AIR_40x12x30, 80, ShowcaseGameTests::deScreensBuilds), // #409
                new DAGameTests.Test("newer_showcase_areas_load", DAGameTests.AIR_40x12x30, 200, ShowcaseGameTests::newerAreasLoad)); // #597
    }

    /** The checkout root: the nearest folder up from the server's working folder that holds the showcase. */
    private static Path root(GameTestHelper helper) {
        for (Path p = Path.of("").toAbsolutePath(); p != null; p = p.getParent())
            if (Files.isDirectory(p.resolve(FUNCTIONS))) return p;
        helper.assertTrue(false, "no " + FUNCTIONS + " above " + Path.of("").toAbsolutePath());
        return null;
    }

    static void matchRegistry(GameTestHelper helper) {
        Set<String> registered = new TreeSet<>();
        for (Identifier key : BuiltInRegistries.BLOCK.keySet())
            if (key.getNamespace().equals(MODID)) registered.add(key.getPath());
        Set<String> files = new TreeSet<>();
        try (Stream<Path> s = Files.list(root(helper).resolve(BLOCKSTATES))) {
            s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .forEach(n -> files.add(n.substring(0, n.length() - ".json".length())));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Set<String> noFile = new TreeSet<>(registered);
        noFile.removeAll(files);
        Set<String> noBlock = new TreeSet<>(files);
        noBlock.removeAll(registered);
        helper.assertTrue(noFile.isEmpty() && noBlock.isEmpty(), "registered DA blocks and blockstate files differ "
                + "(ShowcaseCoverageTest reads the files): registered without a file " + noFile + ", file without a block " + noBlock);
        helper.succeed();
    }

    static void commandsParse(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        CommandSourceStack src = server.createCommandSourceStack().withLevel(helper.getLevel()).withSuppressedOutput();
        var dispatcher = server.getCommands().getDispatcher();
        List<String> bad = new ArrayList<>();
        int count = 0;
        try (Stream<Path> s = Files.list(root(helper).resolve(FUNCTIONS))) {
            for (Path f : s.filter(p -> p.toString().endsWith(".mcfunction")).sorted().toList()) {
                List<String> lines = Files.readAllLines(f, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i).strip();
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    count++;
                    ParseResults<CommandSourceStack> parse = dispatcher.parse(line, src);
                    var error = Commands.getParseException(parse);
                    if (error != null) bad.add(f.getFileName() + ":" + (i + 1) + ": " + error.getMessage());
                    else if (parse.getReader().canRead()) bad.add(f.getFileName() + ":" + (i + 1) + ": not parsed to the end");
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        helper.assertTrue(count > 300, "only " + count + " showcase command lines found");
        helper.assertTrue(bad.isEmpty(), bad.size() + " showcase line(s) don't parse:\n" + String.join("\n", bad));
        helper.succeed();
    }

    // ------------------------------------------------------------------ #366: the powered showcase

    /**
     * The plot's world corner with the lowest x and z (on its floor layer). The showcase lines use world offsets
     * ({@code ~x ~y ~z}), so they start there whatever way the plot is turned.
     */
    static BlockPos worldMin(GameTestHelper helper, int sizeX, int sizeZ) {
        BlockPos a = helper.absolutePos(BlockPos.ZERO), b = helper.absolutePos(new BlockPos(sizeX - 1, 0, sizeZ - 1));
        return new BlockPos(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()));
    }

    /** Runs a showcase function's setblock / fill lines from the world position {@code at}; returns the lines that failed. */
    static List<String> runLines(GameTestHelper helper, List<String> lines, BlockPos at) {
        var server = helper.getLevel().getServer();
        CommandSourceStack src = server.createCommandSourceStack().withLevel(helper.getLevel())
                .withPosition(Vec3.atLowerCornerOf(at)).withSuppressedOutput();
        var dispatcher = server.getCommands().getDispatcher();
        List<String> bad = new ArrayList<>();
        for (String raw : lines) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            try {
                dispatcher.execute(line, src);
            } catch (CommandSyntaxException e) {
                // a fill that finds the blocks already there (air on an empty plot) reports it; in a function it is harmless
                if (line.startsWith("fill ") && e.getMessage().contains("No blocks were filled")) continue;
                bad.add(line + " -> " + e.getMessage());
            }
        }
        return bad;
    }

    static List<String> function(GameTestHelper helper, String name) {
        try {
            return Files.readAllLines(root(helper).resolve(FUNCTIONS).resolve(name + ".mcfunction"), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @SuppressWarnings("unchecked")
    static <T> T tile(GameTestHelper helper, BlockPos world, Class<T> type) {
        var be = helper.getLevel().getBlockEntity(world);
        helper.assertTrue(type.isInstance(be), "no " + type.getSimpleName() + " at " + world.toShortString() + " (" + be + ")");
        return (T) be;
    }

    /**
     * da:powered_deco on a plot: every line runs, and every DA block keeps its state when it reads its neighbours again
     * (the walls, fences, gates, pillars and trims written there are the joins the game works out itself). The unlit
     * glyph squares get no signal, the lit ones do.
     */
    static void decoJoinsHold(GameTestHelper helper) {
        BlockPos o = worldMin(helper, 32, 32).above();
        List<String> bad = runLines(helper, function(helper, "powered_deco"), o);
        helper.assertTrue(bad.isEmpty(), "powered_deco lines failed:\n" + String.join("\n", bad));
        List<String> drift = new ArrayList<>();
        int count = 0;
        for (int x = 0; x < 32; x++)
            for (int y = -1; y < 5; y++)
                for (int z = 0; z < 32; z++) {
                    BlockPos at = o.offset(x, y, z);
                    BlockState st = helper.getLevel().getBlockState(at);
                    if (!BuiltInRegistries.BLOCK.getKey(st.getBlock()).getNamespace().equals(MODID)) continue;
                    count++;
                    String where = x + " " + y + " " + z;
                    BlockState again = Block.updateFromNeighbourShapes(st, helper.getLevel(), at);
                    if (!again.equals(st)) drift.add(where + " " + st + " -> " + again);
                    if (st.getBlock() instanceof GlyphTileBlock) {
                        int power = st.getValue(GlyphTileBlock.POWER);
                        if (z >= 18 && z <= 22 && power != 0) drift.add(where + " unlit glyph has signal " + power);
                        if (z >= 24 && z <= 28 && power == 0) drift.add(where + " lit glyph has no signal");
                    }
                }
        helper.assertTrue(count > 250, "only " + count + " DA blocks placed");
        helper.assertTrue(drift.isEmpty(), drift.size() + " deco block(s) change when they read their neighbours:\n" + String.join("\n", drift));
        helper.succeed();
    }

    static FakePlayer player(GameTestHelper helper, String name) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(helper.getLevel(), new GameProfile(id, name + "-" + id.toString().substring(0, 6)));
    }

    /** Deletes the test player's showcase channel (the Rift data is saved per world, not per plot). */
    static void dropChannel(GameTestHelper helper, FakePlayer p) {
        for (RiftChannel ch : List.copyOf(RiftData.get(helper.getLevel().getServer()).channels.values()))
            if (p.getUUID().equals(ch.owner)) RiftEngine.INSTANCE.delete(ch, "gametest");
    }

    /** da:powered_weave on a plot, then the dev binder: every lamp lights from its lever through the Weave. */
    static void weaveLampsLight(GameTestHelper helper) {
        BlockPos min = worldMin(helper, 32, 32), o = min.offset(2, 1, 2), max = min.offset(31, 3, 31);
        List<String> bad = runLines(helper, function(helper, "powered_weave"), o);
        helper.assertTrue(bad.isEmpty(), "powered_weave lines failed:\n" + String.join("\n", bad));
        FakePlayer p = player(helper, "da-test-weave");
        DevShowcase.Result r = DevShowcase.bind(helper.getLevel(), min, max, p);
        helper.assertValueEqual(r.weaveLinks(), 9, "Weave links (two per tier, one for Creative)");
        helper.assertValueEqual(r.weaveSides(), 10, "Weave sides (a lever and a lamp per tier)");
        List<BlockPos> lamps = new ArrayList<>();
        for (int i = 0; i < 4; i++) lamps.add(o.offset(9, 0, 3 * i));
        lamps.add(o.offset(2, 0, 12));
        helper.succeedWhen(() -> {
            for (BlockPos l : lamps)
                helper.assertTrue(helper.getLevel().getBlockState(l).getValue(RedstoneLampBlock.LIT), "lamp at " + l.subtract(o).toShortString() + " is lit");
            helper.assertValueEqual(DevShowcase.bind(helper.getLevel(), min, max, p).weaveLinks(), 0, "links added by a second bind");
        });
    }

    /** #369: the spawner as da:powered_area places it (its data must match the showcase's spawner lines). */
    static final String SPAWNER_DATA = "{bc_managed_data:{rs_mode:{value:1b},cap:4}}";
    static final String SPAWNER_LINE = "setblock ~7 ~0 ~3 draconicascension:wyvern_soul_spawner" + SPAWNER_DATA;

    /** The small copy of the powered rows that bindFeedsMachines and #601's bindsInANormalGame build. */
    static final List<String> BIND_ROWS = List.of(
            "fill ~-4 ~-1 ~-4 ~20 ~-1 ~20 minecraft:smooth_stone",
            "setblock ~0 ~0 ~0 draconicevolution:creative_op_capacitor",
            "setblock ~0 ~1 ~0 draconicevolution:chaotic_io_crystal{tech_level:3b,linked_crystals:[[I;0,1,-4]]}",
            "setblock ~0 ~0 ~4 draconicevolution:draconic_relay_crystal{tech_level:2b,linked_crystals:[[I;0,-1,4],[I;-3,0,0],[I;-6,0,0],[I;-9,0,0]]}",
            "setblock ~3 ~0 ~4 draconicascension:drake_rift_charger",
            "setblock ~6 ~0 ~4 draconicascension:drake_rift_crystal{tech_level:0b,rc_set:{mode:0},linked_crystals:[[I;6,0,0]]}",
            "setblock ~9 ~0 ~4 draconicascension:drake_field_crystal{tech_level:0b,fc_rad:[I;4,1,1],linked_crystals:[[I;9,0,0]]}",
            "setblock ~12 ~0 ~4 draconicascension:creative_rift_crystal{tech_level:3b,rc_set:{void:1b,mode:1,vcap:1000L}}",
            "setblock ~15 ~0 ~4 draconicascension:rift_meter",
            "setblock ~8 ~0 ~5 draconicascension:drake_launch_pad[facing=south]",
            "setblock ~10 ~0 ~5 draconicascension:drake_rift_tank{tank:{c:[I;14,14,11],scope:0}}",
            "setblock ~11 ~0 ~3 draconicascension:drake_rift_vault[facing=north]{rv:{key:\"public/14.14.11\"}}",
            SPAWNER_LINE,
            "setblock ~7 ~0 ~2 minecraft:lever[face=floor,facing=north,powered=false]",
            "setblock ~7 ~0 ~7 draconicascension:wyvern_mob_grinder[facing=north]");

    /**
     * A small copy of the powered rows, in the same command forms as da:powered_area: a Creative OP Capacitor and an I/O
     * Crystal feed a relay linked (DE's saved offsets, this crystal minus the other) to a Charger, a Drake Rift Crystal (In) and a Drake Field Crystal whose
     * box holds a Launch Pad, a Rift Tank, a Rift Vault and a Soul Spawner; a Creative Rift Crystal (Void) and a Meter
     * wait for a channel. After /da devshowcase bind's work: the Charger lists the relay and fills, the Rift Crystals
     * and Meter share the showcase channel and the Void eats what the In crystal sends, the Field Crystal powers the
     * pad, the tank and vault are on their public channels, and the spawner has a soul. #369: the spawner is placed as
     * da:powered_area places it (With signal, cap 4, an off lever north of it, a Mob Grinder 4 south facing it): it
     * stays off and makes no mob without a signal, and the grinder's box covers its spawn area.
     */
    static void bindFeedsMachines(GameTestHelper helper) {
        for (String l : function(helper, "powered_area"))
            if (l.contains("_soul_spawner")) helper.assertTrue(l.endsWith("_soul_spawner" + SPAWNER_DATA), "powered_area spawner line differs from this test's: " + l);
        BlockPos min = worldMin(helper, 32, 32), o = min.offset(4, 1, 4);
        List<String> bad = runLines(helper, BIND_ROWS, o);
        helper.assertTrue(bad.isEmpty(), "lines failed:\n" + String.join("\n", bad));
        FakePlayer p = player(helper, "da-test-bind");
        DevShowcase.Result r = DevShowcase.bind(helper.getLevel(), min, min.offset(31, 3, 31), p);
        helper.assertValueEqual(r.ports(), 1, "crystal port links (the Charger)");
        helper.assertValueEqual(r.riftMembers(), 3, "Rift members (two crystals and the Meter)");
        helper.assertValueEqual(r.souls(), 1, "souls");
        BlockPos relay = o.offset(0, 0, 4);
        ChargerTile charger = tile(helper, o.offset(3, 0, 4), ChargerTile.class);
        RiftCrystalTile in = tile(helper, o.offset(6, 0, 4), RiftCrystalTile.class);
        RiftCrystalTile sink = tile(helper, o.offset(12, 0, 4), RiftCrystalTile.class);
        RiftDeviceTile meter = tile(helper, o.offset(15, 0, 4), RiftDeviceTile.class);
        LaunchPadTile pad = tile(helper, o.offset(8, 0, 5), LaunchPadTile.class);
        TankTile tank = tile(helper, o.offset(10, 0, 5), TankTile.class);
        VaultTile vault = tile(helper, o.offset(11, 0, 3), VaultTile.class);
        SoulSpawnerTile spawner = tile(helper, o.offset(7, 0, 3), SoulSpawnerTile.class);
        helper.assertTrue(charger.getLinks().contains(relay), "the Charger lists the relay");
        helper.assertTrue(in.channel() != null && in.channel().equals(sink.channel()) && in.channel().equals(meter.channel()), "one channel for the Rift blocks");
        helper.assertTrue(!spawner.soul.get().isEmpty(), "the spawner has a soul");
        helper.assertValueEqual(spawner.redstoneCode(), 1, "the spawner's redstone mode (With signal)");
        helper.assertValueEqual(spawner.localCap(), Math.min(4, spawner.maxCap()), "the spawner's local cap");
        MobGrinderTile grinder = tile(helper, o.offset(7, 0, 7), MobGrinderTile.class);
        helper.assertTrue(grinder.zone().intersects(spawner.spawnArea()), "the Mob Grinder's box covers the spawner's area");
        long start = helper.getLevel().getGameTime();
        helper.succeedWhen(() -> {
            helper.assertTrue(charger.opStorage.getOPStored() > 0, "the Charger fills from the relay");
            helper.assertTrue(sink.voidTotal() > 0, "the Void eats what the In crystal takes from the relay");
            helper.assertTrue(pad.energy.getOPStored() > 0, "the Field Crystal powers the Launch Pad");
            helper.assertTrue(tank.channelKey() != null, "the tank is on its public channel");
            helper.assertTrue(vault.channelId() != null, "the vault is on its public channel");
            helper.assertTrue(helper.getLevel().getGameTime() - start >= 100, "the spawner has had 5 seconds to start");
            helper.assertTrue(!spawner.redstoneLetsRun(), "the spawner must not run without a signal");
            helper.assertValueEqual((int) spawner.status.get(), SpawnerLogic.ST_OFF, "the spawner's status (off by redstone)");
            helper.assertValueEqual(spawner.spawned.get(), 0L, "mobs made with the lever off");
            helper.killAllEntitiesOfClass(Cow.class);
            dropChannel(helper, p);
        });
    }

    /** #601: how high above its plot bindsInANormalGame builds, so the marker's full-size box holds no other test's blocks. */
    static final int SKY = 100;

    /**
     * #601: the bind in a normal game. A {@code /da} tree registered as a release jar registers it (no dev run, no
     * system property) has {@code /da devshowcase bind}, op-only at permission level 2, and not the dev-only form,
     * devlook and devshot. da:powered_showcase schedules da:powered_bind, which runs that bind. Then the small copy of
     * the rows is built high above the plot with the function's marker, and the bind runs through that normal-game tree
     * as a level 2 player: the Charger lists its relay and fills, the Rift blocks share the showcase channel and power
     * flows, the spawner has a soul. Blocks just above and below the marker's box, and a Rift Crystal in the box that
     * another player owns, are left alone; a second run changes nothing.
     */
    static void bindsInANormalGame(GameTestHelper helper) {
        var level = helper.getLevel();
        com.mojang.brigadier.CommandDispatcher<CommandSourceStack> normal = new com.mojang.brigadier.CommandDispatcher<>();
        FeatureCommand.register(normal, false);
        var da = normal.getRoot().getChild("da");
        var dev = da.getChild("devshowcase");
        helper.assertTrue(dev != null && dev.getChild("bind") != null, "/da devshowcase bind is registered in a normal game");
        helper.assertTrue(dev.getChild("form") == null && da.getChild("devlook") == null && da.getChild("devshot") == null,
                "form, devlook and devshot stay dev-only");
        CommandSourceStack base = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput();
        helper.assertTrue(!dev.canUse(base.withPermission(PermissionSet.NO_PERMISSIONS)), "a player who is not an op can't use the bind");
        helper.assertTrue(!dev.canUse(base.withPermission(LevelBasedPermissionSet.MODERATOR)), "permission level 1 can't use the bind");
        helper.assertTrue(dev.canUse(base.withPermission(LevelBasedPermissionSet.GAMEMASTER)), "permission level 2 can use the bind");

        helper.assertTrue(function(helper, "powered_showcase").stream().anyMatch(l -> l.startsWith("schedule function da:powered_bind ")),
                "da:powered_showcase schedules da:powered_bind");
        helper.assertTrue(function(helper, "powered_bind").stream().anyMatch(l -> !l.startsWith("#") && l.endsWith(" run da devshowcase bind")),
                "da:powered_bind runs /da devshowcase bind");
        CommandSourceStack op = base.withPermission(LevelBasedPermissionSet.GAMEMASTER);
        helper.assertTrue(Commands.getParseException(normal.parse("da devshowcase bind", op)) == null, "the bind parses on the normal-game tree");

        BlockPos min = worldMin(helper, 32, 32), o = min.offset(4, 1 + SKY, 4);
        List<String> bad = runLines(helper, BIND_ROWS, o);
        BlockPos above = o.offset(7, DevShowcase.MAX_Y + 1, 3), below = o.offset(7, DevShowcase.MIN_Y - 1, 3), foreignAt = o.offset(14, 0, 9);
        bad.addAll(runLines(helper, List.of(
                "setblock ~7 ~" + (DevShowcase.MAX_Y + 1) + " ~3 draconicascension:wyvern_soul_spawner",
                "setblock ~7 ~" + (DevShowcase.MIN_Y - 1) + " ~3 draconicascension:wyvern_soul_spawner",
                "setblock ~7 ~" + (DevShowcase.MAX_Y + 1) + " ~6 draconicascension:drake_rift_crystal",
                "setblock ~14 ~0 ~9 draconicascension:drake_rift_crystal",
                "summon minecraft:marker ~ ~ ~ {Tags:[\"" + DevShowcase.MARKER_TAG + "\"]}"), o));
        helper.assertTrue(bad.isEmpty(), "lines failed:\n" + String.join("\n", bad));
        FakePlayer other = player(helper, "da-test-other");
        RiftCrystalTile foreign = tile(helper, foreignAt, RiftCrystalTile.class);
        foreign.riftClaim(other);
        RiftCrystalTile outside = tile(helper, o.offset(7, DevShowcase.MAX_Y + 1, 6), RiftCrystalTile.class);

        FakePlayer p = player(helper, "da-test-601");
        p.setPos(Vec3.atCenterOf(o));
        CommandSourceStack src = op.withEntity(p).withPosition(Vec3.atCenterOf(o));
        int[] ran = new int[2];
        try {
            ran[0] = normal.execute("da devshowcase bind", src);
        } catch (CommandSyntaxException e) {
            helper.fail("the bind failed in a normal game: " + e.getMessage());
        }
        helper.assertValueEqual(ran[0], 1, "markers bound");

        BlockPos relay = o.offset(0, 0, 4);
        ChargerTile charger = tile(helper, o.offset(3, 0, 4), ChargerTile.class);
        RiftCrystalTile in = tile(helper, o.offset(6, 0, 4), RiftCrystalTile.class);
        RiftCrystalTile sink = tile(helper, o.offset(12, 0, 4), RiftCrystalTile.class);
        RiftDeviceTile meter = tile(helper, o.offset(15, 0, 4), RiftDeviceTile.class);
        LaunchPadTile pad = tile(helper, o.offset(8, 0, 5), LaunchPadTile.class);
        SoulSpawnerTile spawner = tile(helper, o.offset(7, 0, 3), SoulSpawnerTile.class);
        helper.assertTrue(charger.getLinks().contains(relay), "the Charger lists the relay");
        var channel = in.channel();
        helper.assertTrue(channel != null && channel.equals(sink.channel()) && channel.equals(meter.channel()), "one channel for the Rift blocks");
        helper.assertTrue(p.getUUID().equals(in.owner()), "the player who ran the bind owns the Rift Crystal");
        helper.assertTrue(!spawner.soul.get().isEmpty(), "the spawner in the box has a soul");
        helper.assertTrue(tile(helper, above, SoulSpawnerTile.class).soul.get().isEmpty(), "a spawner just above the box keeps no soul");
        helper.assertTrue(tile(helper, below, SoulSpawnerTile.class).soul.get().isEmpty(), "a spawner just below the box keeps no soul");
        helper.assertTrue(outside.owner() == null && outside.channel() == null, "a Rift Crystal just above the box is not claimed");
        helper.assertTrue(other.getUUID().equals(foreign.owner()) && foreign.channel() == null, "a Rift Crystal another player owns keeps its owner");

        int links = charger.getLinks().size();
        try {
            ran[1] = normal.execute("da devshowcase bind", src);
        } catch (CommandSyntaxException e) {
            helper.fail("the second bind failed: " + e.getMessage());
        }
        helper.assertValueEqual(ran[1], 1, "markers bound the second time");
        helper.assertValueEqual(charger.getLinks().size(), links, "the Charger's links after a second bind");
        helper.assertTrue(channel.equals(in.channel()) && channel.equals(meter.channel()), "the same channel after a second bind");
        long showcaseChannels = RiftData.get(level.getServer()).channels.values().stream()
                .filter(ch -> DevShowcase.CHANNEL.equals(ch.name) && p.getUUID().equals(ch.owner)).count();
        helper.assertValueEqual((int) showcaseChannels, 1, "showcase channels after a second bind");

        helper.succeedWhen(() -> {
            helper.assertTrue(charger.opStorage.getOPStored() > 0, "the Charger fills from the relay");
            helper.assertTrue(sink.voidTotal() > 0, "the Void eats what the In crystal takes from the relay");
            helper.assertTrue(pad.energy.getOPStored() > 0, "the Field Crystal powers the Launch Pad");
            for (var m : level.getEntitiesOfClass(net.minecraft.world.entity.Marker.class, new net.minecraft.world.phys.AABB(o).inflate(2)))
                m.discard();
            helper.killAllEntitiesOfClass(Cow.class);
            dropChannel(helper, p);
        });
    }

    // ------------------------------------------------------------------ #409: the DE screen capture's blocks

    /** A {@code setblock ~x ~y ~z ns:id...} line of a showcase function: the offset and the block id. */
    private static final Pattern SETBLOCK = Pattern.compile("^setblock ~(-?\\d*) ~(-?\\d*) ~(-?\\d*) ([a-z0-9_]+:[a-z0-9_]+)");

    private static int offset(String s) {
        return s.isEmpty() || s.equals("-") ? 0 : Integer.parseInt(s);
    }

    /**
     * #409: da:de_screens RUN as a function (the way {@code /function} runs it, not only parsed), on a plot: every block
     * it names is where it says, the reactor core has its fuel, and both multiblocks form: the Energy Core with
     * {@code /da devshowcase form}'s code, the reactor as an empty hand on a stabilizer does. The Fusion Crafting Core
     * (#409 step 2): six Wyvern Injectors on the floor face it and hold their items, and after {@code form} DE links
     * all six and finds the Wyvern Pickaxe recipe ready to start, but nothing starts it: a second later it is still
     * idle and every item is still there. On a miss, each line is run again alone to name the one that fails.
     */
    static void deScreensBuilds(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        BlockPos min = worldMin(helper, 40, 30), o = min.offset(4, 1, 4);
        List<String> lines = function(helper, "de_screens");
        CommandSourceStack src = server.createCommandSourceStack().withLevel(helper.getLevel())
                .withPosition(Vec3.atLowerCornerOf(o)).withSuppressedOutput();
        CommandFunction<CommandSourceStack> fn = CommandFunction.fromLines(Identifier.fromNamespaceAndPath("da", "de_screens"),
                server.getCommands().getDispatcher(), src, lines);
        server.getFunctions().execute(fn, src);
        List<String> missing = new ArrayList<>();
        int placed = 0;
        for (String raw : lines) {
            Matcher m = SETBLOCK.matcher(raw.strip());
            if (!m.find()) continue;
            placed++;
            BlockPos at = o.offset(offset(m.group(1)), offset(m.group(2)), offset(m.group(3)));
            String got = BuiltInRegistries.BLOCK.getKey(helper.getLevel().getBlockState(at).getBlock()).toString();
            if (!got.equals(m.group(4))) missing.add(raw.strip() + " -> " + got);
        }
        if (!missing.isEmpty()) {
            List<String> alone = new ArrayList<>();
            for (String raw : lines) {
                String line = raw.strip();
                if (line.isEmpty() || line.startsWith("#")) continue;
                try {
                    server.getCommands().getDispatcher().execute(line, src);
                } catch (CommandSyntaxException e) {
                    if (!(line.startsWith("fill ") && e.getMessage().contains("No blocks were filled"))) alone.add(line + " -> " + e.getMessage());
                } catch (RuntimeException e) {
                    alone.add(line + " -> " + e);
                }
            }
            helper.assertTrue(false, missing.size() + " block(s) of da:de_screens missing after the function ran:\n"
                    + String.join("\n", missing) + "\nlines that fail alone:\n" + String.join("\n", alone));
        }
        helper.assertTrue(placed >= 23, "only " + placed + " setblock lines in da:de_screens");
        TileReactorCore reactor = tile(helper, o.offset(26, 0, 12), TileReactorCore.class);
        helper.assertValueEqual(reactor.reactableFuel.get(), 5184.0, "the reactor's fuel");
        reactor.attemptInitialization();
        helper.assertTrue(reactor.structureValid.get(), "the reactor forms (four stabilizers and the injector)");
        helper.assertValueEqual(reactor.reactorState.get(), TileReactorCore.ReactorState.COLD, "the formed reactor's state");
        TileEnergyCore core = tile(helper, o.offset(14, 0, 12), TileEnergyCore.class);
        int[] formed = DevShowcase.form(DevShowcase.tiles(helper.getLevel(), min, min.offset(39, 11, 29)));
        helper.assertValueEqual(formed[0], 1, "Energy Cores formed by /da devshowcase form");
        helper.assertTrue(core.active.get(), "the Energy Core is formed");
        helper.assertValueEqual(DevShowcase.form(DevShowcase.tiles(helper.getLevel(), min, min.offset(39, 11, 29)))[2], 1,
                "a second form finds the core already formed");
        // the Fusion Crafting Core: injectors 3 west and 3 east (z 11 to 13), facing it, each holding one item
        BlockPos fusionAt = o.offset(2, 0, 12);
        TileFusionCraftingCore fusion = tile(helper, fusionAt, TileFusionCraftingCore.class);
        helper.assertTrue(fusion.getCatalystStack().is(net.minecraft.world.item.Items.DIAMOND_PICKAXE),
                "the fusion core holds a Diamond Pickaxe, not " + fusion.getCatalystStack());
        List<String> injectorItems = new ArrayList<>();
        for (int dx : new int[]{-3, 3})
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos ip = fusionAt.offset(dx, 0, dz);
                TileFusionCraftingInjector inj = tile(helper, ip, TileFusionCraftingInjector.class);
                Direction toCore = dx < 0 ? Direction.EAST : Direction.WEST;
                helper.assertValueEqual(inj.getRotation(), toCore, "the injector at " + dx + "," + dz + " faces the core");
                helper.assertValueEqual(inj.getInjectorTier(), TechLevel.WYVERN, "the injector at " + dx + "," + dz + "'s tier");
                helper.assertTrue(!inj.getInjectorStack().isEmpty(), "the injector at " + dx + "," + dz + " holds an item");
                injectorItems.add(BuiltInRegistries.ITEM.getKey(inj.getInjectorStack().getItem()).getPath());
            }
        helper.assertValueEqual(injectorItems.stream().sorted().toList(), List.of("basic_relay_crystal", "basic_relay_crystal",
                "draconium_core", "draconium_ingot", "draconium_ingot", "wyvern_energy_core"), "the injectors' items");
        int[] ready = DevShowcase.readyFusion(DevShowcase.tiles(helper.getLevel(), min, min.offset(39, 11, 29)));
        helper.assertValueEqual(ready[1], 1, "Fusion Crafting Cores found by /da devshowcase form");
        helper.assertValueEqual(fusion.getInjectors().size(), 6, "injectors DE links to the fusion core");
        helper.assertTrue(fusion.getActiveRecipe() != null, "DE finds a fusion recipe (status: " + fusion.userStatus.get() + ")");
        helper.assertValueEqual(fusion.getActiveRecipe().id().identifier().toString(), "draconicevolution:tools/wyvern_pickaxe", "the fusion recipe");
        helper.assertTrue(fusion.getActiveRecipe().value().matches(fusion, helper.getLevel()), "the recipe matches the core and injectors");
        helper.assertValueEqual(ready[0], 1, "fusion cores ready to start (status: " + fusion.userStatus.get() + ")");
        helper.assertTrue(!fusion.isCrafting(), "form does not start the craft");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(!fusion.isCrafting(), "a second later the fusion core is still idle");
            helper.assertTrue(fusion.getCatalystStack().is(net.minecraft.world.item.Items.DIAMOND_PICKAXE), "the catalyst is still there");
            helper.assertTrue(fusion.getInjectors().stream().noneMatch(i -> i.getInjectorStack().isEmpty()), "the injectors still hold their items");
            core.deactivateCore(); // puts its structure back before the plot is cleared
            helper.succeed();
        });
    }

    // ------------------------------------------------------------------ #597: the newer areas' block data

    /** The setblock / fill lines of {@code lines} whose z offsets all lie in {@code zMin..zMax} (a part of a function). */
    static List<String> partZ(List<String> lines, int zMin, int zMax) {
        Pattern at = Pattern.compile("~(-?\\d*) ~(-?\\d*) ~(-?\\d*)");
        List<String> out = new ArrayList<>();
        for (String raw : lines) {
            String line = raw.strip();
            if (!line.startsWith("setblock ") && !line.startsWith("fill ")) continue;
            Matcher m = at.matcher(line);
            boolean in = true;
            while (m.find()) {
                int z = offset(m.group(3));
                if (z < zMin || z > zMax) in = false;
            }
            if (in) out.add(line);
        }
        return out;
    }

    /**
     * #597: what the newer showcase areas set in block data takes. The miner of da:quarry_showcase (its own lines, z 1
     * to 8) forms, gets power from its capacitor, keeps its Box setup and modules, and starts as da:quarry_start starts
     * it; da:core_showcase's cores hold their fill; da:jewel_showcase's lit I/O uses colours, the new one none, the
     * Always off one is stopped (grey); da:kit_new's first chest holds the quarry kit.
     */
    static void newerAreasLoad(GameTestHelper helper) {
        BlockPos min = worldMin(helper, 40, 30), oq = min.offset(2, 1, 2), oc = min.offset(20, 1, 2), oj = min.offset(2, 1, 16), ok = min.offset(28, 1, 20);
        List<String> bad = new ArrayList<>();
        List<String> quarry = partZ(function(helper, "quarry_showcase"), 1, 8);
        helper.assertTrue(quarry.size() >= 12, "only " + quarry.size() + " lines of the miner in da:quarry_showcase");
        bad.addAll(runLines(helper, quarry, oq));
        bad.addAll(runLines(helper, function(helper, "core_showcase"), oc));
        bad.addAll(runLines(helper, function(helper, "jewel_showcase"), oj));
        bad.addAll(runLines(helper, function(helper, "kit_new"), ok));
        helper.assertTrue(bad.isEmpty(), "showcase lines failed:\n" + String.join("\n", bad));
        var q = tile(helper, oq.offset(10, 0, 4), dev.restjack.draconicascension.quarry.QuarryTile.class);
        helper.assertValueEqual(q.setup().mode(), dev.restjack.draconicascension.quarry.QuarryMath.BOX, "the miner's setup mode");
        helper.assertValueEqual(q.setup().bw(), 8, "the miner's box width");
        helper.assertTrue(q.activeModules().on().contains(dev.restjack.draconicascension.quarry.QuarryModules.Kind.XP_COLLECTOR), "the miner has its XP Collector (" + q.activeModules().on() + ")");
        var core = tile(helper, oc.offset(3, 0, 6), dev.restjack.draconicascension.compactcore.CompactCoreTile.class);
        helper.assertValueEqual(core.energy.getOPStored(), 250_000_000L, "the quarter-full Draconic core");
        var full = tile(helper, oc.offset(9, 0, 9), dev.restjack.draconicascension.compactcore.CompactCoreTile.class);
        helper.assertValueEqual(full.energy.getOPStored(), full.energy.getMaxOPStored(), "the full Chaotic core");
        var fresh = tile(helper, oj.offset(6, 0, 0), dev.restjack.draconicascension.weave.WeaveTile.class);
        var lit = tile(helper, oj.offset(6, 0, 3), dev.restjack.draconicascension.weave.WeaveTile.class);
        var grey = tile(helper, oj.offset(6, 0, 6), dev.restjack.draconicascension.weave.WeaveTile.class);
        helper.assertValueEqual(fresh.cardMask(), 0, "colours the new I/O uses");
        helper.assertValueEqual(Integer.bitCount(lit.cardMask()), 12, "colours the lit I/O uses");
        var chest = tile(helper, ok, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        helper.assertValueEqual(BuiltInRegistries.ITEM.getKey(chest.getItem(0).getItem()).toString(), "draconicascension:drake_quarry_controller", "the quarry kit's first item");
        helper.succeedWhen(() -> {
            helper.assertTrue((grey.jewelUse() & dev.restjack.draconicascension.weave.WeaveJewels.OFF) != 0, "the Always off I/O is stopped (grey)");
            helper.assertTrue(q.isFormed(), "the miner forms");
            helper.assertTrue(q.energy.getOPStored() > 0, "the capacitor powers the miner");
            if (!q.jobOn.get()) q.start(null);
            helper.assertTrue(q.jobOn.get() && q.running.get(), "the miner starts (status: " + q.status.get().getString() + ")");
        });
    }
}
