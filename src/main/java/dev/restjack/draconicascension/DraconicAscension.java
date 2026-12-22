package dev.restjack.draconicascension;

import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Draconic Ascension: an unofficial add-on for Draconic Evolution (our FTB Evolution 2 server). What lives where:
 * - fieldcrystal: Field Crystals (power every machine in a box). catalyst: Crystal Catalyst (energy network overview).
 * - Installer: Draconic quest chapter into config/, Chaos Island spacing in Draconic's config, retires old KubeJS scripts.
 * - Retrogen: Draconium ore in chunks generated before Draconic Evolution was installed.
 * - DAContent / fusion / monitor: Fusion Conductor and Core Monitor (from our fork, 1.1.0). compat: Jade, JEI, CC.
 * - drakegear: Drake tier of Draconic's pickaxe, sword, bow and chestpiece, fused from Netherite.
 * - Config: switches (crusher recipes). resources/data: Mystical Agriculture ore infusion fix, crusher recipes for other
 *   mods' machines, enchantment allow-list tags for Draconic gear.
 * Moved here from Evo Tweaks and our Draconic fork on 2026-11-27. Old ids keep working through registry aliases.
 */
@Mod(DraconicAscension.MODID)
public final class DraconicAscension {
    public static final String MODID = "draconicascension";
    public static final Logger LOG = LoggerFactory.getLogger("DraconicAscension");

    public DraconicAscension(IEventBus modBus, ModContainer container) {
        ConfigFiles.register(container, modBus); // one common, server and client file; old files move in once (#134)
        Config.register(modBus);
        dev.restjack.draconicascension.advancement.DATriggers.register(modBus); // advancement triggers (issue #13)
        Installer.setup(container, FMLPaths.GAMEDIR.get(), FMLPaths.CONFIGDIR.get()); // audit L33: packInstaller
        Installer.run(FMLPaths.GAMEDIR.get());
        // #445: data files only, no FTB Quests class; copied once when FTB Quests is installed
        Installer.installQuestChapter(FMLPaths.GAMEDIR.get(), net.neoforged.fml.ModList.get().isLoaded("ftbquests"));
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> Installer.applyDraconicRuntime());
        // #301: a dedicated server's own strings (its console) fill DA's energy unit tokens with the default unit
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> {
            if (FMLEnvironment.getDist() == Dist.DEDICATED_SERVER) dev.restjack.draconicascension.ui.UnitLanguage.apply(dev.restjack.draconicascension.ui.EnergyUnit.DEFAULT);
        });
        Retrogen.register(NeoForge.EVENT_BUS);
        dev.restjack.draconicascension.bench.ServerBench.register(); // dev tool (#382): only with -Ddraconicascension.serverbench=<kinds>
        LoadMigrations.register(NeoForge.EVENT_BUS); // removed blocks load as their new form (#145)
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> NetRate.SERVER.forget(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> NetRate.SERVER.clear()); // screen read limits (audit L7)
        dev.restjack.draconicascension.fieldcrystal.FieldCrystals.register(modBus);
        dev.restjack.draconicascension.catalyst.Catalyst.register(modBus);
        dev.restjack.draconicascension.ward.WardCrystals.register(modBus); // Ward Crystal (1.2.0)
        DAContent.register(modBus); // Fusion Conductor + Core Monitor
        Dismantle.register(); // sneak + wrench picks up our blocks
        FeatureCommand.register(); // /da feature: switch features without a restart
        dev.restjack.draconicascension.team.TeamProtection.register(container); // owner / team rules (issue #14)
        DATab.register(modBus); // our own creative tab
        dev.restjack.draconicascension.rift.RiftContent.register(container, modBus); // Rift (1.4.0)
        dev.restjack.draconicascension.riftcharge.RiftCharge.register(modBus, container); // Rift charging (1.4.0)
        dev.restjack.draconicascension.gadget.Gadgets.register(modBus, container); // Compact Energy Core + Rift Magnet (1.4.0)
        dev.restjack.draconicascension.solar.SolarCrystals.register(modBus, container); // Solar Crystal (1.5.0)
        dev.restjack.draconicascension.injector.InjectorKits.register(modBus); // Fusion Injector Upgrade Kits (1.6.0)
        dev.restjack.draconicascension.soulbound.Soulbound.register(modBus, container); // Soulbound module (1.6.0)
        dev.restjack.draconicascension.respawn.GuardianRespawn.register(modBus, container); // Chaos Guardian respawn (1.7.0)
        dev.restjack.draconicascension.generator.CompactGenerators.register(modBus, container); // Compact Generator
        // Chaos crop: Mystical Agriculture types stay in chaoscrop.ma / chaoscrop.agritech, so only call it with MA there
        if (net.neoforged.fml.ModList.get().isLoaded("mysticalagriculture"))
            dev.restjack.draconicascension.chaoscrop.ChaosCrop.register(modBus, container);
        dev.restjack.draconicascension.drakegear.DrakeGear.register(modBus, container); // Drake gear from Netherite (job 04)
        dev.restjack.draconicascension.scythe.Scythes.register(modBus, container); // Scythes + Looting modules (job 10)
        dev.restjack.draconicascension.sensor.Sensors.register(modBus, container); // Sensor (job 09)
        dev.restjack.draconicascension.launchpad.LaunchPads.register(modBus); // Launch Pads (#357)
        dev.restjack.draconicascension.elevator.Elevators.register(modBus); // Elevator Crystals (#358)
        dev.restjack.draconicascension.lance.ChaosLances.register(modBus); // Chaos Lance (#374)
        dev.restjack.draconicascension.laserdrill.LaserDrills.register(modBus); // Crystal Laser Drill (#375)
        dev.restjack.draconicascension.repair.RepairStations.register(modBus); // Repair Stations (#421)
        dev.restjack.draconicascension.disenchanter.Disenchanters.register(modBus); // Disenchanters (#499)
        dev.restjack.draconicascension.quarry.Quarries.register(modBus); // Crystal Quarry (#511)
        dev.restjack.draconicascension.chrono.Chronos.register(modBus); // Chrono Crystal (#512)
        dev.restjack.draconicascension.shield.ShieldGauntlets.register(modBus); // Shield Gauntlet (#500)
        dev.restjack.draconicascension.companion.Companions.register(modBus); // Crystal Companion (#613)
        dev.restjack.draconicascension.weave.Weave.register(modBus, container); // Crystal Weave part 1 (#80)
        dev.restjack.draconicascension.celestial.Celestials.register(modBus, container); // Celestial Manipulator tiers
        dev.restjack.draconicascension.grinder.MobGrinders.register(modBus, container); // Mob Grinder tiers (job 12)
        dev.restjack.draconicascension.spawner.SoulSpawners.register(modBus, container); // Soul Spawner tiers (#16)
        dev.restjack.draconicascension.enchanter.Enchanters.register(modBus); // Draconic Enchanter (#422)
        dev.restjack.draconicascension.pedestal.Pedestals.register(modBus, container); // Portal Pedestal
        dev.restjack.draconicascension.vault.RiftVaults.register(modBus, container); // Rift Vault (job 19)
        dev.restjack.draconicascension.tank.Tanks.register(modBus, container); // Rift Tanks (#11)
        dev.restjack.draconicascension.nexus.Nexus.register(modBus, container); // Chaotic Rift Nexus (#12)
        dev.restjack.draconicascension.tablet.Tablets.register(modBus); // Portal Tablet (job 07)
        dev.restjack.draconicascension.deco.Deco.register(modBus); // decorative blocks (issue #67)
        dev.restjack.draconicascension.reset.Resets.register(modBus); // reset recipe: a modular item alone in a grid (#612)
        modBus.addListener(dev.restjack.draconicascension.ui.SidesNet::register); // 3D sides view: neighbour storage bits (#182)
        modBus.addListener(dev.restjack.draconicascension.ui.GuideNet::register); // the Info window's Guide button (#256)
        ReportCommand.register(modBus); // /da report: DA warnings kept in memory, the copy packet (#453)
        TuningSync.register(modBus); // the server's pedestal, tablet and chaos crop numbers for tooltips (job 17)
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            dev.restjack.draconicascension.solar.client.SolarClient.register(modBus);
            dev.restjack.draconicascension.generator.client.GeneratorClient.register(modBus);
            dev.restjack.draconicascension.celestial.client.CelestialClient.register(modBus);
            dev.restjack.draconicascension.grinder.client.GrinderClient.register(modBus);
            dev.restjack.draconicascension.spawner.client.SpawnerClient.register(modBus); // Soul Spawner screen (#227)
            dev.restjack.draconicascension.enchanter.client.EnchanterClient.register(modBus); // Draconic Enchanter screen (#422)
            dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient.register(modBus);
            dev.restjack.draconicascension.catalyst.client.CatalystClient.register(modBus);
            dev.restjack.draconicascension.ward.client.WardClient.register(modBus);
            DAClient.register(modBus);
            DAClient.configScreen(container); // Mods list Config button
            dev.restjack.draconicascension.rift.client.RiftClient.register(modBus); // Rift (1.4.0)
            dev.restjack.draconicascension.riftcharge.client.ChargeClient.register(modBus);
            dev.restjack.draconicascension.gadget.client.GadgetClient.register(modBus); // gadget screens + magnet area
            dev.restjack.draconicascension.weave.client.WeaveClient.register(modBus); // Crystal Weave renderer (#80)
            dev.restjack.draconicascension.drakegear.client.DrakeGearClient.register(modBus); // Drake gear models
            dev.restjack.draconicascension.pedestal.client.PedestalClient.register(modBus); // pedestal renderer + screen
            dev.restjack.draconicascension.tablet.client.TabletClient.register(modBus); // tablet keys, screens, wheel
            dev.restjack.draconicascension.vault.client.VaultClient.register(modBus); // Rift Vault screen + confirm (job 19)
            dev.restjack.draconicascension.tank.client.TankClient.register(modBus); // Rift Tank screen + renderer (#11)
            dev.restjack.draconicascension.nexus.client.NexusClient.register(modBus); // Rift Nexus screen (#12)
            dev.restjack.draconicascension.vault.client.RiftRemoteClient.register(modBus); // Vault Tablet hotkey + list (job 19 part 2)
            dev.restjack.draconicascension.picture.client.PictureClient.register(modBus); // point pictures (job 08)
            dev.restjack.draconicascension.deco.client.DecoClient.register(modBus); // trophy pedestal item (issue #67)
            dev.restjack.draconicascension.elevator.client.ElevatorClient.register(modBus); // Elevator Crystal jump / sneak keys (#358)
            dev.restjack.draconicascension.lance.client.LanceClient.register(modBus); // Chaos Lance beams (#374)
            dev.restjack.draconicascension.laserdrill.client.LaserDrillClient.register(modBus); // Crystal Laser Drill beams (#375)
            dev.restjack.draconicascension.repair.client.RepairClient.register(modBus); // Repair Station screen (#421)
            dev.restjack.draconicascension.disenchanter.client.DisenchanterClient.register(modBus); // Disenchanter screen (#499)
            dev.restjack.draconicascension.quarry.client.QuarryClient.register(modBus); // Crystal Quarry screen (#511)
            dev.restjack.draconicascension.chrono.client.ChronoClient.register(modBus); // Chrono Crystal renderer + screen (#512)
            dev.restjack.draconicascension.shield.client.ShieldClient.register(modBus); // Shield Gauntlet dome (#500)
            dev.restjack.draconicascension.companion.client.CompanionClient.register(modBus); // Crystal Companion model (#613)
            dev.restjack.draconicascension.reset.client.ResetTooltip.register(); // reset recipe result lines (#612)
            if (net.neoforged.fml.ModList.get().isLoaded("mysticalagriculture"))
                dev.restjack.draconicascension.chaoscrop.client.CropTooltips.register(); // Chaos Seeds / Essence hints (job 17)
        }
    }

    /**
     * Worlds made before the split name these entries with their old mod id. An alias makes the old id load as ours,
     * so placed blocks, their data and items in chests survive. Keep the aliases forever. {@code name} is today's name;
     * the old mod's names for it come from the rename table too (evotweaks:basic_field_crystal -> drake_field_crystal).
     */
    public static void aliasFrom(String oldModId, DeferredRegister<?> register, String name) {
        Identifier to = Identifier.fromNamespaceAndPath(MODID, name);
        register.addAlias(Identifier.fromNamespaceAndPath(oldModId, name), to);
        for (String old : Renames.oldNames(name)) register.addAlias(Identifier.fromNamespaceAndPath(oldModId, old), to);
    }

    /**
     * Adds an alias (our namespace) from every old name in the rename table ({@link Renames}) to each entry of this
     * register that has one. Called on every block and item register before it goes on the mod bus.
     */
    public static void aliasRenamed(DeferredRegister<?> register) {
        for (var h : register.getEntries())
            for (String old : Renames.oldNames(h.getId().getPath()))
                register.addAlias(Identifier.fromNamespaceAndPath(MODID, old), h.getId());
    }

    /**
     * #128: aliases every merged old block id ({@link Migrations#merges}) to its new block. Block registers only: the
     * old item stays registered (hidden) so it can place the new block in the old block's mode.
     */
    public static void aliasMerged(DeferredRegister<net.minecraft.world.level.block.Block> blocks) {
        for (var h : blocks.getEntries())
            for (String old : Migrations.mergedInto(h.getId().getPath()))
                blocks.addAlias(Identifier.fromNamespaceAndPath(MODID, old), h.getId());
    }

    /**
     * #107: aliases every handed-over old item id ({@link Migrations#handovers}) and its own old names ({@link Renames})
     * to the new item, so old items in chests and inventories load as the new item with their data. Item registers
     * only: the old block stays registered (hidden) so its tile can hand its data over.
     */
    public static void aliasHandedOver(DeferredRegister<net.minecraft.world.item.Item> items) {
        for (var h : items.getEntries())
            for (String old : Migrations.handedOverInto(h.getId().getPath())) {
                items.addAlias(Identifier.fromNamespaceAndPath(MODID, old), h.getId());
                for (String older : Renames.oldNames(old)) items.addAlias(Identifier.fromNamespaceAndPath(MODID, older), h.getId());
            }
    }
}
