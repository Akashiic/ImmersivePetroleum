package flaxbeard.immersivepetroleum.client.diagnostics;

import blusunrize.immersiveengineering.client.gui.GuiRefinery;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityRefinery;
import blusunrize.immersiveengineering.common.gui.ContainerRefinery;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluids;
import flaxbeard.immersivepetroleum.common.fluids.world.PetroleumWorldFluids;
import java.io.File;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

@SideOnly(Side.CLIENT)
public final class CatalystRefineryClientProbe {
   public static final String PROPERTY = "immersivepetroleum.catalystRefineryClientProbe";
   private final String runId = UUID.randomUUID().toString();
   private boolean worldRequested;
   private boolean prepared;
   private int readyTicks;
   private int guiTicks;

   private CatalystRefineryClientProbe() {
   }

   public static void register() {
      CatalystRefineryClientProbe probe = new CatalystRefineryClientProbe();
      FMLCommonHandler.instance().bus().register(probe);
   }

   @SubscribeEvent
   public void clientTick(ClientTickEvent event) {
      if (event.phase == Phase.END && "smoke".equals(System.getProperty("immersivepetroleum.catalystRefineryClientProbe", "").trim())) {
         Minecraft minecraft = Minecraft.getMinecraft();
         if (minecraft.theWorld != null && minecraft.thePlayer != null) {
            if (!this.prepared) {
               if (this.readyTicks++ >= 60) {
                  this.prepare(minecraft);
                  this.prepared = true;
               }
            } else if (++this.guiTicks >= 20) {
               this.captureAndShutdown(minecraft);
            }
         } else {
            if (!this.worldRequested && minecraft.currentScreen != null) {
               this.launch(minecraft);
            }
         }
      }
   }

   private void launch(Minecraft minecraft) {
      this.worldRequested = true;
      WorldSettings settings = new WorldSettings(4846247386353650737L, GameType.CREATIVE, false, false, WorldType.FLAT);
      minecraft.launchIntegratedServer("ip-catalyst-refinery-client-probe-" + this.runId, "IP Catalyst Refinery Client Probe", settings);
   }

   private void prepare(Minecraft minecraft) {
      Fluid acetaldehyde = FluidRegistry.getFluid("acetaldehyde");
      require(acetaldehyde != null && PetroleumFluids.getByRegistryName("acetaldehyde") != null, "acetaldehyde client registry");
      require(PetroleumWorldFluids.block("acetaldehyde") != null && PetroleumWorldFluids.bucket("acetaldehyde") != null, "acetaldehyde client block/bucket");
      String localized = new FluidStack(acetaldehyde, 1000).getLocalizedName();
      require(localized != null && !localized.trim().isEmpty() && !localized.contains("acetaldehyde.name"), "acetaldehyde localization");
      TileEntityRefinery tile = tile(minecraft);
      ItemStack catalyst = OreDictionary.getOres("plateConstantan").isEmpty()
         ? null
         : ((ItemStack)OreDictionary.getOres("plateConstantan").get(0)).copy();
      require(catalyst != null, "plateConstantan client ingredient");
      tile.inventory[6] = catalyst;
      tile.tank0.setFluid(new FluidStack(FluidRegistry.getFluid("petroleum_gas"), 15));
      tile.tank2.setFluid(new FluidStack(acetaldehyde, 15));
      tile.energyStorage.setEnergyStored(1234);
      ContainerRefinery container = new ContainerRefinery(minecraft.thePlayer.inventory, tile);
      require(container.inventorySlots.size() == 43, "transformed client container slot count");
      Slot slot = container.getSlot(6);
      require(slot.getSlotIndex() == 6 && slot.xDisplayPosition == 73 && slot.yDisplayPosition == 26, "client catalyst slot geometry");
      require(slot.isItemValid(catalyst), "client catalyst slot rejected catalyst");
      minecraft.displayGuiScreen(new GuiRefinery(minecraft.thePlayer.inventory, tile));
      this.guiTicks = 0;
   }

   private static TileEntityRefinery tile(Minecraft minecraft) {
      TileEntityRefinery tile = new TileEntityRefinery();
      tile.setWorldObj(minecraft.theWorld);
      tile.xCoord = (int)Math.floor(minecraft.thePlayer.posX);
      tile.yCoord = (int)Math.floor(minecraft.thePlayer.posY);
      tile.zCoord = (int)Math.floor(minecraft.thePlayer.posZ);
      tile.formed = true;
      tile.pos = 17;
      tile.facing = 3;
      tile.computerControlled = true;
      tile.computerOn = true;
      require(tile.inventory != null && tile.inventory.length == 7, "client Refinery constructor was not transformed");
      return tile;
   }

   private void captureAndShutdown(Minecraft minecraft) {
      require(minecraft.currentScreen instanceof GuiRefinery, "Refinery GUI closed before capture");
      File screenshot = new File(new File(minecraft.mcDataDir, "screenshots"), "catalyst-refinery-gui-" + this.runId + ".png");
      if (screenshot.exists()) {
         throw new IllegalStateException("Catalyst Refinery screenshot identity reused");
      } else {
         ScreenShotHelper.saveScreenshot(
            minecraft.mcDataDir, screenshot.getName(), minecraft.displayWidth, minecraft.displayHeight, minecraft.getFramebuffer()
         );
         require(screenshot.isFile() && screenshot.length() > 1024L, "Catalyst Refinery screenshot missing");
         ImmersivePetroleum.logger
            .info(
               "CATALYST_REFINERY_CLIENT_PASS slots=43 catalystIndex=6 x=73 y=26 acetaldehyde=true bucket=true angelica={} screenshot={}",
               new Object[]{Loader.isModLoaded("angelica"), screenshot.getAbsolutePath()}
            );
         minecraft.shutdown();
      }
   }

   private static void require(boolean condition, String reason) {
      if (!condition) {
         throw new IllegalStateException("Catalyst Refinery client probe: " + reason);
      }
   }
}
