package flaxbeard.immersivepetroleum.client.diagnostics;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.client.gui.GuiHydrotreater;
import flaxbeard.immersivepetroleum.client.render.TileRenderHydrotreater;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.gui.ContainerHydrotreater;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterRecipes;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterState;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityHydrotreater;
import java.io.File;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class HydrotreaterRendererProbe {
   public static final String PROPERTY = "immersivepetroleum.hydrotreaterRendererProbe";
   private final TileRenderHydrotreater renderer;
   private boolean worldRequested;
   private boolean cameraPrepared;
   private boolean matrixValidated;
   private boolean capturePending;
   private boolean visibleTowerInstalled;
   private int worldReadyTicks;
   private int installedTicks;
   private int visibleFrames;
   private int validatedDraws;
   private final String runId = UUID.randomUUID().toString();
   private int guiTicks = -1;

   public HydrotreaterRendererProbe(TileRenderHydrotreater renderer) {
      if (renderer == null) {
         throw new IllegalArgumentException("renderer");
      } else {
         this.renderer = renderer;
      }
   }

   @SubscribeEvent
   public void clientTick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         if ("smoke".equals(System.getProperty("immersivepetroleum.hydrotreaterRendererProbe", "").trim())) {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (this.guiTicks >= 0) {
               if (++this.guiTicks >= 20) {
                  this.captureGui(minecraft);
               }
            } else if (this.capturePending) {
               this.captureAndShutdown(minecraft);
            } else if (minecraft.theWorld != null && minecraft.thePlayer != null) {
               if (!this.cameraPrepared) {
                  minecraft.thePlayer.prevRotationYaw = 0.0F;
                  minecraft.thePlayer.rotationYaw = 0.0F;
                  minecraft.thePlayer.prevRotationPitch = -5.0F;
                  minecraft.thePlayer.rotationPitch = -5.0F;
                  this.cameraPrepared = true;
                  this.worldReadyTicks = 0;
               } else if (this.worldReadyTicks < 40) {
                  this.worldReadyTicks++;
               } else if (!this.visibleTowerInstalled) {
                  this.installVisibleTower(minecraft);
                  this.installedTicks = 0;
               } else {
                  if (this.installedTicks < 20) {
                     this.installedTicks++;
                  }
               }
            } else if (!this.worldRequested && minecraft.currentScreen != null) {
               this.worldRequested = true;
               WorldSettings settings = new WorldSettings(4923371504420605508L, GameType.CREATIVE, false, false, WorldType.FLAT);
               minecraft.launchIntegratedServer("ip-hydrotreater-renderer-probe", "IP Hydrotreater Renderer Probe", settings);
            }
         }
      }
   }

   @SubscribeEvent
   public void renderWorldLast(RenderWorldLastEvent event) {
      if ("smoke".equals(System.getProperty("immersivepetroleum.hydrotreaterRendererProbe", "").trim())) {
         if (!this.capturePending && this.guiTicks < 0) {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (minecraft.theWorld != null && minecraft.thePlayer != null && this.cameraPrepared) {
               if (this.worldReadyTicks >= 40 && this.visibleTowerInstalled && this.installedTicks >= 20) {
                  drainGlErrors();
                  int[] flags = new int[]{2884, 3042, 2896, 2929, 3553};
                  boolean[] before = new boolean[flags.length];

                  for (int i = 0; i < flags.length; i++) {
                     before[i] = GL11.glIsEnabled(flags[i]);
                  }

                  if (!this.matrixValidated) {
                     this.validateMatrix(minecraft, event.partialTicks);
                     this.matrixValidated = true;
                  }

                  this.renderVisible(minecraft, event.partialTicks);
                  this.validatedDraws++;
                  this.visibleFrames++;
                  int error = GL11.glGetError();
                  if (error != 0) {
                     throw new IllegalStateException("Hydrotreater renderer left GL error " + error);
                  } else {
                     for (int i = 0; i < flags.length; i++) {
                        if (GL11.glIsEnabled(flags[i]) != before[i]) {
                           throw new IllegalStateException("Hydrotreater renderer leaked GL state " + flags[i]);
                        }
                     }

                     if (this.visibleFrames >= 5) {
                        this.capturePending = true;
                     }
                  }
               }
            }
         }
      }
   }

   private void validateMatrix(Minecraft minecraft, float partialTicks) {
      int index = 0;
      ForgeDirection[] facings = new ForgeDirection[]{ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST};

      for (ForgeDirection facing : facings) {
         for (boolean mirrored : new boolean[]{false, true}) {
            this.renderOne(minecraft, facing, mirrored, false, partialTicks, index++);
            this.renderOne(minecraft, facing, mirrored, true, partialTicks, index++);
         }
      }

      this.validatedDraws = index;
   }

   private void captureAndShutdown(Minecraft minecraft) {
      this.capturePending = false;
      File screenshot = new File(new File(minecraft.mcDataDir, "screenshots"), "hydrotreater-renderer-probe-" + this.runId + ".png");
      if (screenshot.exists()) {
         throw new IllegalStateException("Hydrotreater renderer screenshot identity was reused");
      } else {
         ScreenShotHelper.saveScreenshot(
            minecraft.mcDataDir, screenshot.getName(), minecraft.displayWidth, minecraft.displayHeight, minecraft.getFramebuffer()
         );
         if (screenshot.isFile() && screenshot.length() >= 1024L) {
            ImmersivePetroleum.logger
               .info(
                  "HYDROTREATER_RENDERER_PROBE_PASS draws={} angelica={} stateRestored=true screenshot={}",
                  new Object[]{this.validatedDraws, Loader.isModLoaded("angelica"), screenshot.getAbsolutePath()}
               );
            TileEntityHydrotreater preview = baseTile(minecraft, ForgeDirection.NORTH, false, true);
            ContainerHydrotreater container = new ContainerHydrotreater(minecraft.thePlayer, preview);
            container.windowId = 126;
            container.energy = 4000;
            container.progress = 50;
            container.target = 100;
            container.active = 1;
            container.amounts[0] = 1000;
            container.amounts[1] = 500;
            container.amounts[2] = 5000;
            container.fluidIds[0] = FluidRegistry.getFluidID("diesel_sulfur");
            container.fluidIds[1] = FluidRegistry.getFluidID("water");
            container.fluidIds[2] = FluidRegistry.getFluidID("diesel");
            minecraft.displayGuiScreen(new GuiHydrotreater(container));
            this.guiTicks = 0;
         } else {
            throw new IllegalStateException("Hydrotreater renderer screenshot was not created");
         }
      }
   }

   private void captureGui(Minecraft minecraft) {
      File screenshot = new File(new File(minecraft.mcDataDir, "screenshots"), "hydrotreater-gui-probe-" + this.runId + ".png");
      if (screenshot.exists()) {
         throw new IllegalStateException("Hydrotreater GUI screenshot identity was reused");
      } else {
         ScreenShotHelper.saveScreenshot(
            minecraft.mcDataDir, screenshot.getName(), minecraft.displayWidth, minecraft.displayHeight, minecraft.getFramebuffer()
         );
         if (screenshot.isFile() && screenshot.length() >= 1024L) {
            ImmersivePetroleum.logger.info("HYDROTREATER_GUI_LAYOUT_PROBE_PASS screenshot={}", new Object[]{screenshot.getAbsolutePath()});
            this.guiTicks = -1;
            minecraft.shutdown();
         } else {
            throw new IllegalStateException("Missing Hydrotreater GUI screenshot");
         }
      }
   }

   private void installVisibleTower(Minecraft minecraft) {
      int x = MathHelper.floor_double(minecraft.thePlayer.posX);
      int y = MathHelper.floor_double(minecraft.thePlayer.posY);
      int z = MathHelper.floor_double(minecraft.thePlayer.posZ) + 12;
      boolean changed = minecraft.theWorld.setBlock(x, y, z, PetroleumBlocks.HYDROTREATER_MULTIBLOCK, 0, 3);
      if (!changed && minecraft.theWorld.getBlock(x, y, z) != PetroleumBlocks.HYDROTREATER_MULTIBLOCK) {
         throw new IllegalStateException("Could not install visible Hydrotreater Tower probe master");
      } else {
         TileEntity raw = minecraft.theWorld.getTileEntity(x, y, z);
         if (!(raw instanceof TileEntityHydrotreater)) {
            throw new IllegalStateException("Visible Hydrotreater Tower probe TileEntity missing");
         } else {
            TileEntityHydrotreater tile = (TileEntityHydrotreater)raw;
            tile.configureFormed(HydrotreaterStructure.getEntry(HydrotreaterStructure.MASTER), x, y, z, ForgeDirection.EAST, false, null);
            applyTankSnapshot(tile, true);
            tile.markDirty();
            minecraft.theWorld.markBlockForUpdate(x, y, z);
            minecraft.renderGlobal.markBlockForRenderUpdate(x, y, z);
            this.visibleTowerInstalled = true;
         }
      }
   }

   private void renderVisible(Minecraft minecraft, float partialTicks) {
      TileEntityHydrotreater tile = baseTile(minecraft, ForgeDirection.EAST, false, true);
      this.renderer.renderTileEntityAt(tile, 8192.0, 8192.0, 8192.0, partialTicks);
   }

   private void renderOne(Minecraft minecraft, ForgeDirection facing, boolean mirrored, boolean active, float partialTicks, int index) {
      TileEntityHydrotreater tile = baseTile(minecraft, facing, mirrored, active);
      this.renderer.renderTileEntityAt(tile, 4096.0 + index * 20.0, 4096.0, 4096.0, partialTicks);
      int error = GL11.glGetError();
      if (error != 0) {
         throw new IllegalStateException("Hydrotreater renderer GL error=" + error + " facing=" + facing + " mirrored=" + mirrored + " active=" + active);
      }
   }

   private static TileEntityHydrotreater baseTile(Minecraft minecraft, ForgeDirection facing, boolean mirrored, boolean active) {
      TileEntityHydrotreater tile = new TileEntityHydrotreater();
      tile.setWorldObj(minecraft.theWorld);
      tile.xCoord = MathHelper.floor_double(minecraft.thePlayer.posX);
      tile.yCoord = MathHelper.floor_double(minecraft.thePlayer.posY);
      tile.zCoord = MathHelper.floor_double(minecraft.thePlayer.posZ);
      tile.configureFormed(
         HydrotreaterStructure.getEntry(HydrotreaterStructure.MASTER), tile.xCoord, tile.yCoord, tile.zCoord, facing, mirrored, null
      );
      applyTankSnapshot(tile, active);
      return tile;
   }

   private static void applyTankSnapshot(TileEntityHydrotreater tile, boolean active) {
      HydrotreaterState state = new HydrotreaterState();
      if (active) {
         HydrotreaterRecipes book = HydrotreaterRecipes.modernDefaults();
         state.fillInput(0, "diesel_sulfur", 1000, false, book);
         state.fillInput(1, "water", 500, false, book);
         state.receiveEnergy(8000, false);

         for (int i = 0; i < 50; i++) {
            state.tick(true, book);
         }
      }

      NBTTagCompound tag = new NBTTagCompound();
      tile.writeToNBT(tag);
      tag.getCompoundTag("machineState").setTag("core", state.write());
      tag.setBoolean("active", active);
      tag.setInteger("cooldown", active ? 20 : 0);
      tile.readFromNBT(tag);
   }

   private static void drainGlErrors() {
      int i = 0;

      while (i < 32 && GL11.glGetError() != 0) {
         i++;
      }
   }
}
