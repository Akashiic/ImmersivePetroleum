package flaxbeard.immersivepetroleum;

import blusunrize.immersiveengineering.api.MultiblockHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.Mod.EventHandler;
import cpw.mods.fml.common.Mod.Instance;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.event.FMLServerStoppedEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import flaxbeard.immersivepetroleum.common.CommonProxy;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.PetroleumMaterialContent;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.compat.drilloil.PetroleumDrillOilContent;
import flaxbeard.immersivepetroleum.common.compat.materials.PetroleumLegacyMaterialContent;
import flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumRecipeCompatibility;
import flaxbeard.immersivepetroleum.common.compat.refinery.CatalystRefineryProbe;
import flaxbeard.immersivepetroleum.common.compat.refinery.PetroleumCatalystRefinery;
import flaxbeard.immersivepetroleum.common.crafting.PetroleumSurvivalRecipes;
import flaxbeard.immersivepetroleum.common.diagnostics.CokerUnitProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.DerrickFoundationProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.DerrickMultiblockProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.DistillationFoundationProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.DistillationMultiblockProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.FluidRegistrationProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.HydrotreaterMultiblockProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.LubricationProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.OilTankMultiblockProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.PumpjackKernelProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.PumpjackMultiblockProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.ReservoirGenesisProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.ReservoirPersistenceProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.SeismicSurveyProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.WellInfrastructureProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.WellStateProbe;
import flaxbeard.immersivepetroleum.common.flarestack.FlarestackProbe;
import flaxbeard.immersivepetroleum.common.flarestack.PetroleumFlarestackContent;
import flaxbeard.immersivepetroleum.common.fluids.DerrickCompatFluids;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluids;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFuelIntegration;
import flaxbeard.immersivepetroleum.common.fluids.world.PetroleumBucketDispensers;
import flaxbeard.immersivepetroleum.common.fluids.world.PetroleumWorldFluidProbe;
import flaxbeard.immersivepetroleum.common.fluids.world.PetroleumWorldFluids;
import flaxbeard.immersivepetroleum.common.gasgenerator.GasGeneratorProbe;
import flaxbeard.immersivepetroleum.common.gasgenerator.PetroleumGasGeneratorContent;
import flaxbeard.immersivepetroleum.common.lubrication.PetroleumLubricationContent;
import flaxbeard.immersivepetroleum.common.molotov.MolotovProbe;
import flaxbeard.immersivepetroleum.common.molotov.PetroleumMolotovContent;
import flaxbeard.immersivepetroleum.common.motorboat.MotorboatContent;
import flaxbeard.immersivepetroleum.common.motorboat.MotorboatNetwork;
import flaxbeard.immersivepetroleum.common.motorboat.MotorboatServerProbe;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockCokerUnit;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockDerrick;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockDistillationTower;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockHydrotreater;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockOilTank;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockPumpjack;
import flaxbeard.immersivepetroleum.common.network.DerrickNetwork;
import flaxbeard.immersivepetroleum.common.projector.PetroleumProjectorContent;
import flaxbeard.immersivepetroleum.common.projector.ProjectorNetwork;
import flaxbeard.immersivepetroleum.common.projector.ProjectorProbe;
import flaxbeard.immersivepetroleum.common.survey.PetroleumSurveyContent;
import net.minecraft.server.MinecraftServer;
import org.apache.logging.log4j.Logger;

@Mod(
   modid = "immersivepetroleum",
   name = "Immersive Petroleum - Forbidden Backport",
   version = "0.1.0-alpha.10",
   dependencies = "required-after:ImmersiveEngineering"
)
public final class ImmersivePetroleum {
   public static final String MODID = "immersivepetroleum";
   public static final String MODNAME = "Immersive Petroleum - Forbidden Backport";
   public static final String VERSION = "0.1.0-alpha.10";
   @Instance("immersivepetroleum")
   public static ImmersivePetroleum instance;
   @SidedProxy(
      clientSide = "flaxbeard.immersivepetroleum.client.ClientProxy",
      serverSide = "flaxbeard.immersivepetroleum.common.CommonProxy"
   )
   public static CommonProxy proxy;
   public static Logger logger;
   private static java.io.File configDirectory;

   @EventHandler
   public void preInit(FMLPreInitializationEvent event) {
      logger = event.getModLog();
      PetroleumConfig.load(event.getSuggestedConfigurationFile());
      configDirectory = event.getModConfigurationDirectory();
      PetroleumFluids.registerAll();
      PetroleumWorldFluids.registerAll();
      DerrickCompatFluids.registerAll();
      PetroleumItems.registerAll();
      PetroleumMaterialContent.registerAll();
      PetroleumLegacyMaterialContent.registerAll();
      PetroleumBlocks.registerAll();
      PetroleumSurveyContent.registerAll();
      PetroleumGasGeneratorContent.registerAll();
      PetroleumFlarestackContent.registerAll();
      PetroleumLubricationContent.register();
      PetroleumProjectorContent.registerAll();
      PetroleumDrillOilContent.register();
      PetroleumMolotovContent.register();
      MotorboatContent.configureFuels(PetroleumConfig.motorboatFuels);
      MotorboatContent.preInit();
      logger.info("Bootstrapping Immersive Petroleum 1.7.10 backport baseline with {} fluids", new Object[]{PetroleumFluids.getRegisteredFluids().size()});
   }

   @EventHandler
   public void init(FMLInitializationEvent event) {
      PetroleumSurvivalRecipes.registerAll();
      PetroleumMaterialContent.registerRecipes();
      PetroleumCatalystRefinery.registerRecipes();
      PetroleumLegacyMaterialContent.registerRecipes();
      PetroleumFuelIntegration.register();
      PetroleumSurveyContent.registerRecipes();
      PetroleumGasGeneratorContent.registerRecipes();
      PetroleumFlarestackContent.registerRecipes();
      PetroleumWorldFluids.initializeEffects();
      PetroleumLubricationContent.registerEvents();
      PetroleumProjectorContent.registerRecipes();
      PetroleumDrillOilContent.registerRecipes();
      PetroleumMolotovContent.registerRecipesAndEvents();
      MotorboatContent.init();
      DerrickNetwork.register();
      MultiblockHandler.registerMultiblock(MultiblockPumpjack.INSTANCE);
      MultiblockHandler.registerMultiblock(MultiblockDistillationTower.INSTANCE);
      MultiblockHandler.registerMultiblock(MultiblockDerrick.INSTANCE);
      MultiblockHandler.registerMultiblock(MultiblockOilTank.INSTANCE);
      MultiblockHandler.registerMultiblock(MultiblockHydrotreater.INSTANCE);
      MultiblockHandler.registerMultiblock(MultiblockCokerUnit.INSTANCE);
      NetworkRegistry.INSTANCE.registerGuiHandler(instance, proxy);
      proxy.initClient();
      logger.info("Immersive Petroleum initialized; six industrial multiblocks and utility families registered");
   }

   @EventHandler
   public void postInit(FMLPostInitializationEvent event) {
      PetroleumRecipeCompatibility.register();
      flaxbeard.immersivepetroleum.common.reservoir.ReservoirRuntime.install(
         flaxbeard.immersivepetroleum.common.reservoir.ReservoirConfigLoader.load(configDirectory)
      );
      PetroleumBucketDispensers.install();
      flaxbeard.immersivepetroleum.common.achievements.PetroleumAchievements.register();
      proxy.postInitClient();
   }

   @EventHandler
   public void serverStarting(cpw.mods.fml.common.event.FMLServerStartingEvent event) {
      event.registerServerCommand(new flaxbeard.immersivepetroleum.common.command.CommandImmersivePetroleum());
   }

   @EventHandler
   public void serverStopped(FMLServerStoppedEvent event) {
      DerrickNetwork.clearServer();
      ProjectorNetwork.clearServer();
      MotorboatNetwork.clearServer();
   }

   @EventHandler
   public void serverStarted(FMLServerStartedEvent event) {
      MinecraftServer server = MinecraftServer.getServer();
      PetroleumRecipeCompatibility.runProbeIfRequested(server);
      CatalystRefineryProbe.runIfRequested(server);
      ReservoirPersistenceProbe.runIfRequested(server);
      ReservoirGenesisProbe.runIfRequested(server);
      OilTankMultiblockProbe.runIfRequested(server);
      HydrotreaterMultiblockProbe.runIfRequested(server);
      SeismicSurveyProbe.runIfRequested(server);
      CokerUnitProbe.runIfRequested(server);
      GasGeneratorProbe.runIfRequested(server);
      FlarestackProbe.runIfRequested(server);
      PetroleumWorldFluidProbe.runIfRequested(server);
      LubricationProbe.runIfRequested(server);
      ProjectorProbe.runIfRequested(server);
      MolotovProbe.runIfRequested(server);
      MotorboatServerProbe.runIfRequested(server);
      DerrickFoundationProbe.runIfRequested(server);
      DerrickMultiblockProbe.runIfRequested(server);
      DistillationFoundationProbe.runIfRequested(server);
      FluidRegistrationProbe.runIfRequested(server);
      DistillationMultiblockProbe.runIfRequested(server);
      PumpjackKernelProbe.runIfRequested(server);
      PumpjackMultiblockProbe.runIfRequested(server);
      WellStateProbe.runIfRequested(server);
      WellInfrastructureProbe.runIfRequested(server);
   }
}
