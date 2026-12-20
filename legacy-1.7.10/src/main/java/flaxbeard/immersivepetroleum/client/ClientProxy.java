package flaxbeard.immersivepetroleum.client;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import flaxbeard.immersivepetroleum.client.diagnostics.MultiblockShowcase;
import flaxbeard.immersivepetroleum.client.diagnostics.CatalystRefineryClientProbe;
import flaxbeard.immersivepetroleum.client.diagnostics.CokerUnitRendererProbe;
import flaxbeard.immersivepetroleum.client.diagnostics.DerrickRendererProbe;
import flaxbeard.immersivepetroleum.client.diagnostics.DistillationRendererProbe;
import flaxbeard.immersivepetroleum.client.diagnostics.HydrotreaterRendererProbe;
import flaxbeard.immersivepetroleum.client.diagnostics.OilTankRendererProbe;
import flaxbeard.immersivepetroleum.client.diagnostics.PumpjackRendererProbe;
import flaxbeard.immersivepetroleum.client.flarestack.FlarestackClient;
import flaxbeard.immersivepetroleum.client.gasgenerator.GasGeneratorClient;
import flaxbeard.immersivepetroleum.client.gui.GuiCokerUnit;
import flaxbeard.immersivepetroleum.client.gui.GuiDerrick;
import flaxbeard.immersivepetroleum.client.gui.GuiHydrotreater;
import flaxbeard.immersivepetroleum.client.lubrication.LubricationClient;
import flaxbeard.immersivepetroleum.client.materials.LegacyMaterialClient;
import flaxbeard.immersivepetroleum.client.molotov.MolotovClient;
import flaxbeard.immersivepetroleum.client.motorboat.MotorboatClient;
import flaxbeard.immersivepetroleum.client.projector.ProjectorClient;
import flaxbeard.immersivepetroleum.client.render.TileRenderCokerUnit;
import flaxbeard.immersivepetroleum.client.render.TileRenderDerrick;
import flaxbeard.immersivepetroleum.client.render.TileRenderDistillationTower;
import flaxbeard.immersivepetroleum.client.render.TileRenderHydrotreater;
import flaxbeard.immersivepetroleum.client.render.TileRenderOilTank;
import flaxbeard.immersivepetroleum.client.render.TileRenderPumpjack;
import flaxbeard.immersivepetroleum.client.survey.SeismicSurveyClient;
import flaxbeard.immersivepetroleum.common.CommonProxy;
import flaxbeard.immersivepetroleum.common.gui.ContainerDerrick;
import flaxbeard.immersivepetroleum.common.gui.ContainerHydrotreater;
import flaxbeard.immersivepetroleum.common.tile.TileEntityCokerUnit;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDerrick;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
import flaxbeard.immersivepetroleum.common.tile.TileEntityHydrotreater;
import flaxbeard.immersivepetroleum.common.tile.TileEntityOilTank;
import flaxbeard.immersivepetroleum.common.tile.TileEntityPumpjack;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;

public final class ClientProxy extends CommonProxy {
   @Override
   public void postInitClient() {
      PetroleumManual.register();
      if ("smoke".equals(System.getProperty("immersivepetroleum.neiProbe", ""))) {
         if (!Loader.isModLoaded("NotEnoughItems")) {
            throw new IllegalStateException("NEI diagnostic requires the optional client profile");
         } else {
            try {
               Class.forName("flaxbeard.immersivepetroleum.client.nei.PetroleumNEIProbe").getMethod("register").invoke(null);
            } catch (ReflectiveOperationException var2) {
               throw new IllegalStateException("NEI diagnostic bootstrap failed", var2);
            }
         }
      }
   }

   @Override
   public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
      if (id == 3) {
         flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower machine = this.findDistillationTower(player, world, x, y, z);
         return machine == null ? null : new flaxbeard.immersivepetroleum.client.gui.GuiDistillationTower(
            new flaxbeard.immersivepetroleum.common.gui.ContainerDistillationTower(player, machine));
      } else if (id == 2) {
         TileEntityCokerUnit machine = this.findCokerUnit(player, world, x, y, z);
         return machine == null ? null : new GuiCokerUnit(player.inventory, machine);
      } else if (id == 1) {
         TileEntityHydrotreater machine = this.findHydrotreater(player, world, x, y, z);
         return machine == null ? null : new GuiHydrotreater(new ContainerHydrotreater(player, machine));
      } else if (id != 0) {
         return null;
      } else {
         TileEntityDerrick master = this.findDerrick(player, world, x, y, z);
         return master == null ? null : new GuiDerrick(new ContainerDerrick(player.inventory, master));
      }
   }

   @Override
   public void initClient() {
      PetroleumFluidIcons.register();
      flaxbeard.immersivepetroleum.client.survey.SurveyFrameRenderer.register();
      LubricationClient.register();
      ProjectorClient.register();
      MolotovClient.register();
      MotorboatClient.init();
      GasGeneratorClient.register();
      FlarestackClient.register();
      LegacyMaterialClient.register();
      if ("smoke".equals(System.getProperty("immersivepetroleum.catalystRefineryClientProbe", "").trim())) {
         CatalystRefineryClientProbe.register();
      }

      MultiblockShowcase.registerIfRequested();
      flaxbeard.immersivepetroleum.client.diagnostics.ManualShowcase.registerIfRequested();
      TileRenderCokerUnit cokerRenderer = new TileRenderCokerUnit();
      ClientRegistry.bindTileEntitySpecialRenderer(TileEntityCokerUnit.class, cokerRenderer);
      if ("smoke".equals(System.getProperty("immersivepetroleum.cokerRendererProbe", "").trim())) {
         CokerUnitRendererProbe probe = new CokerUnitRendererProbe(cokerRenderer);
         MinecraftForge.EVENT_BUS.register(probe);
         FMLCommonHandler.instance().bus().register(probe);
      }

      TileRenderHydrotreater hydroRenderer = new TileRenderHydrotreater();
      ClientRegistry.bindTileEntitySpecialRenderer(TileEntityHydrotreater.class, hydroRenderer);
      if ("smoke".equals(System.getProperty("immersivepetroleum.hydrotreaterRendererProbe", "").trim())) {
         HydrotreaterRendererProbe hydroProbe = new HydrotreaterRendererProbe(hydroRenderer);
         MinecraftForge.EVENT_BUS.register(hydroProbe);
         FMLCommonHandler.instance().bus().register(hydroProbe);
      }

      SeismicSurveyClient.register();
      TileRenderOilTank oilTankRenderer = new TileRenderOilTank();
      ClientRegistry.bindTileEntitySpecialRenderer(TileEntityOilTank.class, oilTankRenderer);
      if ("smoke".equals(System.getProperty("immersivepetroleum.oilTankRendererProbe", "").trim())) {
         OilTankRendererProbe probe = new OilTankRendererProbe(oilTankRenderer);
         MinecraftForge.EVENT_BUS.register(probe);
         FMLCommonHandler.instance().bus().register(probe);
      }

      TileRenderDerrick derrickRenderer = new TileRenderDerrick();
      ClientRegistry.bindTileEntitySpecialRenderer(TileEntityDerrick.class, derrickRenderer);
      if ("smoke".equals(System.getProperty("immersivepetroleum.derrickRendererProbe", "").trim())) {
         DerrickRendererProbe probe = new DerrickRendererProbe(derrickRenderer);
         MinecraftForge.EVENT_BUS.register(probe);
         FMLCommonHandler.instance().bus().register(probe);
      }

      TileRenderPumpjack renderer = new TileRenderPumpjack();
      ClientRegistry.bindTileEntitySpecialRenderer(TileEntityPumpjack.class, renderer);
      TileRenderDistillationTower distillationRenderer = new TileRenderDistillationTower();
      ClientRegistry.bindTileEntitySpecialRenderer(TileEntityDistillationTower.class, distillationRenderer);
      if ("smoke".equals(System.getProperty("immersivepetroleum.pumpjackRendererProbe", "").trim())) {
         PumpjackRendererProbe probe = new PumpjackRendererProbe(renderer);
         MinecraftForge.EVENT_BUS.register(probe);
         FMLCommonHandler.instance().bus().register(probe);
      }

      if ("smoke".equals(System.getProperty("immersivepetroleum.distillationRendererProbe", "").trim())) {
         DistillationRendererProbe probe = new DistillationRendererProbe(distillationRenderer);
         MinecraftForge.EVENT_BUS.register(probe);
         FMLCommonHandler.instance().bus().register(probe);
      }
   }
}
