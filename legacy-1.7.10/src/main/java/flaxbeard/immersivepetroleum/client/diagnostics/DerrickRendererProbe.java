package flaxbeard.immersivepetroleum.client.diagnostics;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.client.gui.GuiDerrick;
import flaxbeard.immersivepetroleum.client.render.TileRenderDerrick;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.gui.ContainerDerrick;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDerrick;
import java.io.File;
import java.util.UUID;
import net.minecraft.client.Minecraft;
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
public final class DerrickRendererProbe {
   public static final String PROPERTY = "immersivepetroleum.derrickRendererProbe";
   private final TileRenderDerrick renderer;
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
   private int guiCapturePhase;
   private ContainerDerrick guiContainer;
   private final String runId = UUID.randomUUID().toString();

   public DerrickRendererProbe(TileRenderDerrick renderer) {
      if (renderer == null) {
         throw new IllegalArgumentException("renderer");
      } else {
         this.renderer = renderer;
      }
   }

   @SubscribeEvent
   public void clientTick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         if ("smoke".equals(System.getProperty("immersivepetroleum.derrickRendererProbe", "").trim())) {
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
                  minecraft.thePlayer.prevRotationPitch = -12.0F;
                  minecraft.thePlayer.rotationPitch = -12.0F;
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
               minecraft.launchIntegratedServer("ip-derrick-renderer-probe-" + this.runId, "IP Derrick Renderer Probe", settings);
            }
         }
      }
   }

   @SubscribeEvent
   public void renderWorldLast(RenderWorldLastEvent event) {
      if ("smoke".equals(System.getProperty("immersivepetroleum.derrickRendererProbe", "").trim())) {
         if (!this.capturePending && this.guiCaptureTicks < 0) {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (minecraft.theWorld != null && minecraft.thePlayer != null && this.cameraPrepared) {
               if (this.worldReadyTicks >= 40 && this.visibleTowerInstalled && this.installedTicks >= 20) {
                  drainGlErrors();
                  boolean cullBefore = GL11.glIsEnabled(2884);
                  boolean textureBefore = GL11.glIsEnabled(3553);
                  boolean lightingBefore = GL11.glIsEnabled(2896);
                  boolean blendBefore = GL11.glIsEnabled(3042);
                  boolean depthBefore = GL11.glIsEnabled(2929);
                  if (!this.matrixValidated) {
                     this.validateMatrix(minecraft, event.partialTicks);
                     this.matrixValidated = true;
                  }

                  this.renderVisible(minecraft, event.partialTicks);
                  this.validatedDraws++;
                  this.visibleFrames++;
                  int error = GL11.glGetError();
                  if (error != 0) {
                     throw new IllegalStateException("Derrick renderer left GL error " + error);
                  } else if (GL11.glIsEnabled(2884) == cullBefore
                     && GL11.glIsEnabled(3553) == textureBefore
                     && GL11.glIsEnabled(2896) == lightingBefore
                     && GL11.glIsEnabled(3042) == blendBefore
                     && GL11.glIsEnabled(2929) == depthBefore) {
                     if (this.visibleFrames >= 5) {
                        this.capturePending = true;
                     }
                  } else {
                     throw new IllegalStateException("Derrick renderer leaked GL enable state");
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
      File screenshot = new File(new File(minecraft.mcDataDir, "screenshots"), "derrick-renderer-probe-" + this.runId + ".png");
      if (screenshot.exists()) {
         throw new IllegalStateException("Derrick renderer screenshot identity was reused");
      } else {
         ScreenShotHelper.saveScreenshot(
            minecraft.mcDataDir, screenshot.getName(), minecraft.displayWidth, minecraft.displayHeight, minecraft.getFramebuffer()
         );
         if (screenshot.isFile() && screenshot.length() >= 1024L) {
            ImmersivePetroleum.logger
               .info(
                  "DERRICK_RENDERER_PROBE_PASS draws={} angelica={} cullRestored=true screenshot={}",
                  new Object[]{this.validatedDraws, Loader.isModLoaded("angelica"), screenshot.getAbsolutePath()}
               );
            TileEntityDerrick preview = baseTile(minecraft, ForgeDirection.NORTH, false, true);
            ContainerDerrick container = new ContainerDerrick(minecraft.thePlayer.inventory, preview);
            this.guiContainer = container;
            container.windowId = 127;
            container.energy = 12000;
            container.fluidAmount = 4000;
            container.fluidId = FluidRegistry.getFluidID("water");
            container.progress = 192;
            container.target = 384;
            container.active = 1;
            minecraft.displayGuiScreen(new GuiDerrick(container));
            this.guiCapturePhase = 0;
            this.guiCaptureTicks = 0;
         } else {
            throw new IllegalStateException("Derrick renderer screenshot was not created");
         }
      }
   }

   private void captureGuiAndShutdown(Minecraft minecraft) {
      String name = this.guiCapturePhase == 0 ? "derrick-gui-probe-" + this.runId + ".png" : "derrick-grid-probe-" + this.runId + ".png";
      File screenshot = new File(new File(minecraft.mcDataDir, "screenshots"), name);
      if (screenshot.exists()) {
         throw new IllegalStateException("Derrick GUI screenshot identity was reused");
      } else {
         ScreenShotHelper.saveScreenshot(
            minecraft.mcDataDir, screenshot.getName(), minecraft.displayWidth, minecraft.displayHeight, minecraft.getFramebuffer()
         );
         if (!screenshot.isFile() || screenshot.length() < 1024L) {
            throw new IllegalStateException("Missing Derrick GUI screenshot");
         } else if (this.guiCapturePhase == 0) {
            ImmersivePetroleum.logger.info("DERRICK_GUI_LAYOUT_PROBE_PASS screenshot={}", new Object[]{screenshot.getAbsolutePath()});
            GuiDerrick editor = DerrickGridClientProbe.verifyAndOpen(minecraft, this.guiContainer);
            if (minecraft.currentScreen != editor) {
               throw new IllegalStateException("Derrick editor fixture was not retained");
            } else {
               this.guiCapturePhase = 1;
               this.guiCaptureTicks = 0;
            }
         } else {
            ImmersivePetroleum.logger.info("DERRICK_GRID_GUI_CAPTURE_PASS screenshot={}", new Object[]{screenshot.getAbsolutePath()});
            this.guiCaptureTicks = -1;
            minecraft.shutdown();
         }
      }
   }

   private void installVisibleTower(Minecraft minecraft) {
      int x = MathHelper.floor_double(minecraft.thePlayer.posX);
      int y = MathHelper.floor_double(minecraft.thePlayer.posY);
      int z = MathHelper.floor_double(minecraft.thePlayer.posZ) + 17;
      boolean changed = minecraft.theWorld.setBlock(x, y, z, PetroleumBlocks.DERRICK_MULTIBLOCK, 0, 3);
      if (!changed && minecraft.theWorld.getBlock(x, y, z) != PetroleumBlocks.DERRICK_MULTIBLOCK) {
         throw new IllegalStateException("Could not install visible Derrick Tower probe master");
      } else {
         TileEntity raw = minecraft.theWorld.getTileEntity(x, y, z);
         if (!(raw instanceof TileEntityDerrick)) {
            throw new IllegalStateException("Visible Derrick Tower probe TileEntity missing");
         } else {
            TileEntityDerrick tile = (TileEntityDerrick)raw;
            tile.pos = DerrickStructure.canonicalIndex(DerrickStructure.MASTER);
            tile.formed = true;
            tile.offset = new int[]{0, 0, 0};
            tile.facing = ForgeDirection.EAST.ordinal();
            tile.mirrored = false;
            tile.active = true;
            tile.markDirty();
            minecraft.theWorld.markBlockForUpdate(x, y, z);
            minecraft.renderGlobal.markBlockForRenderUpdate(x, y, z);
            this.visibleTowerInstalled = true;
         }
      }
   }

   private void renderVisible(Minecraft minecraft, float partialTicks) {
      TileEntityDerrick tile = baseTile(minecraft, ForgeDirection.EAST, false, true);
      this.renderer.renderTileEntityAt(tile, 8192.0, 8192.0, 8192.0, partialTicks);
   }

   private void renderOne(Minecraft minecraft, ForgeDirection facing, boolean mirrored, boolean active, float partialTicks, int index) {
      TileEntityDerrick tile = baseTile(minecraft, facing, mirrored, active);
      this.renderer.renderTileEntityAt(tile, 4096.0 + index * 20.0, 4096.0, 4096.0, partialTicks);
      int error = GL11.glGetError();
      if (error != 0) {
         throw new IllegalStateException("Derrick renderer GL error=" + error + " facing=" + facing + " mirrored=" + mirrored + " active=" + active);
      }
   }

   private static TileEntityDerrick baseTile(Minecraft minecraft, ForgeDirection facing, boolean mirrored, boolean active) {
      TileEntityDerrick tile = new TileEntityDerrick();
      tile.setWorldObj(minecraft.theWorld);
      tile.xCoord = MathHelper.floor_double(minecraft.thePlayer.posX);
      tile.yCoord = MathHelper.floor_double(minecraft.thePlayer.posY);
      tile.zCoord = MathHelper.floor_double(minecraft.thePlayer.posZ);
      tile.pos = DerrickStructure.canonicalIndex(DerrickStructure.MASTER);
      tile.formed = true;
      tile.offset = new int[]{0, 0, 0};
      tile.facing = facing.ordinal();
      tile.mirrored = mirrored;
      tile.active = active;
      return tile;
   }

   private static void drainGlErrors() {
      for (int i = 0; i < 32; i++) {
         if (GL11.glGetError() == 0) {
            return;
         }
      }

      throw new IllegalStateException("Persistent preexisting GL error in Derrick probe");
   }
}
