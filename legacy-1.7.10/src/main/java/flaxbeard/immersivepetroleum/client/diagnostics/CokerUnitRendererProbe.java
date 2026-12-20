package flaxbeard.immersivepetroleum.client.diagnostics;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.client.gui.GuiCokerUnit;
import flaxbeard.immersivepetroleum.client.render.TileRenderCokerUnit;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.gui.CokerGuiFields;
import flaxbeard.immersivepetroleum.common.gui.ContainerCokerUnit;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityCokerUnit;
import java.io.File;
import java.lang.reflect.Method;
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
import net.minecraftforge.fluids.FluidStack;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class CokerUnitRendererProbe {
   public static final String PROPERTY = "immersivepetroleum.cokerRendererProbe";
   private final TileRenderCokerUnit renderer;
   private final String runId = UUID.randomUUID().toString();
   private boolean worldRequested;
   private boolean cameraPrepared;
   private boolean matrixValidated;
   private boolean capturePending;
   private boolean visibleTowerInstalled;
   private int worldReadyTicks;
   private int installedTicks;
   private int visibleFrames;
   private int validatedDraws;
   private int guiCaptureTicks = -1;
   private boolean customGui;

   public CokerUnitRendererProbe(TileRenderCokerUnit renderer) {
      if (renderer == null) {
         throw new IllegalArgumentException("renderer");
      } else {
         this.renderer = renderer;
      }
   }

   @SubscribeEvent
   public void clientTick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         if ("smoke".equals(System.getProperty("immersivepetroleum.cokerRendererProbe", "").trim())) {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (this.guiCaptureTicks >= 0) {
               if (++this.guiCaptureTicks >= 20) {
                  this.captureGuiAndShutdown(minecraft);
               }
            } else if (this.capturePending) {
               this.captureAndShutdown(minecraft);
            } else if (minecraft.theWorld != null && minecraft.thePlayer != null) {
               if (!this.cameraPrepared) {
                  minecraft.thePlayer.prevRotationYaw = 0.0F;
                  minecraft.thePlayer.rotationYaw = 0.0F;
                  minecraft.thePlayer.prevRotationPitch = -18.0F;
                  minecraft.thePlayer.rotationPitch = -18.0F;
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
               minecraft.launchIntegratedServer("ip-coker-renderer-probe-" + this.runId, "IP CokerUnit Renderer Probe", settings);
            }
         }
      }
   }

   @SubscribeEvent
   public void renderWorldLast(RenderWorldLastEvent event) {
      if ("smoke".equals(System.getProperty("immersivepetroleum.cokerRendererProbe", "").trim())) {
         if (!this.capturePending && this.guiCaptureTicks < 0) {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (minecraft.theWorld != null && minecraft.thePlayer != null && this.cameraPrepared) {
               if (this.worldReadyTicks >= 40 && this.visibleTowerInstalled && this.installedTicks >= 20) {
                  drainGlErrors();
                  boolean cullBefore = GL11.glIsEnabled(2884);
                  if (!this.matrixValidated) {
                     this.validateMatrix(minecraft, event.partialTicks);
                     this.matrixValidated = true;
                  }

                  this.renderVisible(minecraft, event.partialTicks);
                  this.validatedDraws++;
                  this.visibleFrames++;
                  int error = GL11.glGetError();
                  if (error != 0) {
                     throw new IllegalStateException("CokerUnit renderer left GL error " + error);
                  } else if (GL11.glIsEnabled(2884) != cullBefore) {
                     throw new IllegalStateException("CokerUnit renderer leaked GL_CULL_FACE state");
                  } else {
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
      File screenshot = new File(new File(minecraft.mcDataDir, "screenshots"), "coker-renderer-probe-" + this.runId + ".png");
      if (screenshot.exists()) {
         throw new IllegalStateException("Could not replace coker renderer screenshot");
      } else {
         ScreenShotHelper.saveScreenshot(
            minecraft.mcDataDir, screenshot.getName(), minecraft.displayWidth, minecraft.displayHeight, minecraft.getFramebuffer()
         );
         if (screenshot.isFile() && screenshot.length() >= 1024L) {
            ImmersivePetroleum.logger
               .info(
                  "COKER_UNIT_RENDERER_PROBE_PASS draws={} angelica={} cullRestored=true screenshot={}",
                  new Object[]{this.validatedDraws, Loader.isModLoaded("angelica"), screenshot.getAbsolutePath()}
               );
            TileEntityCokerUnit preview = baseTile(minecraft, ForgeDirection.NORTH, false, true);
            ContainerCokerUnit container = new ContainerCokerUnit(minecraft.thePlayer.inventory, preview);
            container.windowId = 127;
            int[] previewValues = new int[]{18000, 11000, 540, 1, 25, 15, 37, 405, 4, 0, 40, 3, 4500, 0};
            System.arraycopy(previewValues, 0, container.values, 0, previewValues.length);
            container.values[16] = container.values[18] = 60;
            container.values[20] = container.values[21] = 64;
            container.values[22] = FluidRegistry.getFluidID("water");
            container.values[24] = FluidRegistry.getFluidID("diesel_sulfur");
            minecraft.displayGuiScreen(new GuiCokerUnit(container));
            this.guiCaptureTicks = 0;
         } else {
            throw new IllegalStateException("CokerUnit renderer screenshot was not created");
         }
      }
   }

   private void captureGuiAndShutdown(Minecraft minecraft) {
      File screenshot = new File(
         new File(minecraft.mcDataDir, "screenshots"), (this.customGui ? "coker-custom-gui-probe-" : "coker-gui-probe-") + this.runId + ".png"
      );
      if (screenshot.exists()) {
         throw new IllegalStateException("Could not replace GUI screenshot");
      } else {
         ScreenShotHelper.saveScreenshot(
            minecraft.mcDataDir, screenshot.getName(), minecraft.displayWidth, minecraft.displayHeight, minecraft.getFramebuffer()
         );
         if (!screenshot.isFile() || screenshot.length() < 1024L) {
            throw new IllegalStateException("Missing GUI screenshot");
         } else if (this.customGui) {
            ImmersivePetroleum.logger
               .info("COKER_CUSTOM_GUI_PASS timer=150000 duration=300000 capacity=16 fluidNames=true screenshot={}", new Object[]{screenshot.getAbsolutePath()});
            this.guiCaptureTicks = -1;
            minecraft.shutdown();
         } else {
            ImmersivePetroleum.logger.info("COKER_UNIT_GUI_LAYOUT_PROBE_PASS screenshot={}", new Object[]{screenshot.getAbsolutePath()});
            this.showCustomGui(minecraft);
         }
      }
   }

   private void showCustomGui(Minecraft minecraft) {
      this.customGui = true;
      this.guiCaptureTicks = 0;
      TileEntityCokerUnit preview = baseTile(minecraft, ForgeDirection.NORTH, false, true);
      ContainerCokerUnit menu = new ContainerCokerUnit(minecraft.thePlayer.inventory, preview);
      menu.windowId = 127;
      int duration = 300000;
      int timer = 150000;
      int[] fields = new int[]{
         18000,
         11000,
         540,
         1,
         10,
         5,
         timer & 65535,
         65,
         4,
         0,
         40,
         3,
         4500,
         0,
         timer >>> 16,
         0,
         duration & 65535,
         duration >>> 16,
         60,
         0,
         16,
         64,
         FluidRegistry.getFluidID("lubricant"),
         0,
         FluidRegistry.getFluidID("kerosene"),
         0
      };

      for (int i = 0; i < fields.length; i++) {
         menu.updateProgressBar(i, (short)fields[i]);
      }

      if (CokerGuiFields.timer(menu.values, 0) == timer && CokerGuiFields.duration(menu.values, 0) == duration) {
         GuiCokerUnit gui = new GuiCokerUnit(menu);

         try {
            Method name = gui.getClass().getDeclaredMethod("fluidName", int.class, int.class, String.class);
            name.setAccessible(true);
            String input = (String)name.invoke(gui, 22, 23, "unresolved");
            String output = (String)name.invoke(gui, 24, 25, "unresolved");
            String expectedInput = new FluidStack(FluidRegistry.getFluid("lubricant"), 1).getLocalizedName();
            String expectedOutput = new FluidStack(FluidRegistry.getFluid("kerosene"), 1).getLocalizedName();
            if (!expectedInput.equals(input) || !expectedOutput.equals(output)) {
               throw new IllegalStateException("Custom Coker GUI fluid names did not follow synchronized IDs");
            }
         } catch (ReflectiveOperationException var13) {
            throw new IllegalStateException("Coker GUI name probe failed", var13);
         }

         minecraft.displayGuiScreen(gui);
      } else {
         throw new IllegalStateException("Custom Coker GUI wire reconstruction failed");
      }
   }

   private void installVisibleTower(Minecraft minecraft) {
      int x = MathHelper.floor_double(minecraft.thePlayer.posX);
      int y = MathHelper.floor_double(minecraft.thePlayer.posY);
      int z = MathHelper.floor_double(minecraft.thePlayer.posZ) + 34;
      boolean changed = minecraft.theWorld.setBlock(x, y, z, PetroleumBlocks.COKER_UNIT_MULTIBLOCK, 0, 3);
      if (!changed && minecraft.theWorld.getBlock(x, y, z) != PetroleumBlocks.COKER_UNIT_MULTIBLOCK) {
         throw new IllegalStateException("Could not install visible CokerUnit Tower probe master");
      } else {
         TileEntity raw = minecraft.theWorld.getTileEntity(x, y, z);
         if (!(raw instanceof TileEntityCokerUnit)) {
            throw new IllegalStateException("Visible CokerUnit Tower probe TileEntity missing");
         } else {
            TileEntityCokerUnit tile = (TileEntityCokerUnit)raw;
            tile.configureFormed(CokerStructure.getEntry(CokerStructure.MASTER), x, y, z, ForgeDirection.EAST, false, new NBTTagCompound());
            NBTTagCompound description = new NBTTagCompound();
            tile.writeCustomNBT(description, true);
            description.setInteger("phaseA", 4);
            description.setInteger("phaseB", 1);
            tile.readCustomNBT(description, true);
            tile.markDirty();
            minecraft.theWorld.markBlockForUpdate(x, y, z);
            minecraft.renderGlobal.markBlockForRenderUpdate(x, y, z);
            this.visibleTowerInstalled = true;
         }
      }
   }

   private void renderVisible(Minecraft minecraft, float partialTicks) {
      TileEntityCokerUnit tile = baseTile(minecraft, ForgeDirection.EAST, false, true);
      this.renderer.renderTileEntityAt(tile, 8192.0, 8192.0, 8192.0, partialTicks);
   }

   private void renderOne(Minecraft minecraft, ForgeDirection facing, boolean mirrored, boolean active, float partialTicks, int index) {
      TileEntityCokerUnit tile = baseTile(minecraft, facing, mirrored, active);
      this.renderer.renderTileEntityAt(tile, 4096.0 + index * 20.0, 4096.0, 4096.0, partialTicks);
      int error = GL11.glGetError();
      if (error != 0) {
         throw new IllegalStateException("CokerUnit renderer GL error=" + error + " facing=" + facing + " mirrored=" + mirrored + " active=" + active);
      }
   }

   private static TileEntityCokerUnit baseTile(Minecraft minecraft, ForgeDirection facing, boolean mirrored, boolean active) {
      TileEntityCokerUnit tile = new TileEntityCokerUnit();
      tile.setWorldObj(minecraft.theWorld);
      tile.xCoord = MathHelper.floor_double(minecraft.thePlayer.posX);
      tile.yCoord = MathHelper.floor_double(minecraft.thePlayer.posY);
      tile.zCoord = MathHelper.floor_double(minecraft.thePlayer.posZ);
      tile.configureFormed(
         CokerStructure.getEntry(CokerStructure.MASTER), tile.xCoord, tile.yCoord, tile.zCoord, facing, mirrored, new NBTTagCompound()
      );
      NBTTagCompound description = new NBTTagCompound();
      tile.writeCustomNBT(description, true);
      description.setInteger("phaseA", active ? 4 : 0);
      description.setInteger("phaseB", active ? 0 : 4);
      tile.readCustomNBT(description, true);
      return tile;
   }

   private static void drainGlErrors() {
      int i = 0;

      while (i < 32 && GL11.glGetError() != 0) {
         i++;
      }
   }
}
