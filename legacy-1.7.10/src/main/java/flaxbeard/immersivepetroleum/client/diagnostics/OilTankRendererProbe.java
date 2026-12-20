package flaxbeard.immersivepetroleum.client.diagnostics;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.client.render.TileRenderOilTank;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankState;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityOilTank;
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
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class OilTankRendererProbe {
   public static final String PROPERTY = "immersivepetroleum.oilTankRendererProbe";
   private final TileRenderOilTank renderer;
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

   public OilTankRendererProbe(TileRenderOilTank renderer) {
      if (renderer == null) {
         throw new IllegalArgumentException("renderer");
      } else {
         this.renderer = renderer;
      }
   }

   @SubscribeEvent
   public void clientTick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         if ("smoke".equals(System.getProperty("immersivepetroleum.oilTankRendererProbe", "").trim())) {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (this.capturePending) {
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
               minecraft.launchIntegratedServer("ip-oiltank-renderer-probe", "IP OilTank Renderer Probe", settings);
            }
         }
      }
   }

   @SubscribeEvent
   public void renderWorldLast(RenderWorldLastEvent event) {
      if ("smoke".equals(System.getProperty("immersivepetroleum.oilTankRendererProbe", "").trim())) {
         if (!this.capturePending) {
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
                     throw new IllegalStateException("OilTank renderer left GL error " + error);
                  } else {
                     for (int i = 0; i < flags.length; i++) {
                        if (GL11.glIsEnabled(flags[i]) != before[i]) {
                           throw new IllegalStateException("OilTank renderer leaked GL state " + flags[i]);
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
      File screenshot = new File(new File(minecraft.mcDataDir, "screenshots"), "oiltank-renderer-probe-" + this.runId + ".png");
      if (screenshot.exists()) {
         throw new IllegalStateException("OilTank renderer screenshot identity was reused");
      } else {
         ScreenShotHelper.saveScreenshot(
            minecraft.mcDataDir, screenshot.getName(), minecraft.displayWidth, minecraft.displayHeight, minecraft.getFramebuffer()
         );
         if (screenshot.isFile() && screenshot.length() >= 1024L) {
            ImmersivePetroleum.logger
               .info(
                  "OIL_TANK_RENDERER_PROBE_PASS draws={} angelica={} stateRestored=true screenshot={}",
                  new Object[]{this.validatedDraws, Loader.isModLoaded("angelica"), screenshot.getAbsolutePath()}
               );
            minecraft.shutdown();
         } else {
            throw new IllegalStateException("OilTank renderer screenshot was not created");
         }
      }
   }

   private void installVisibleTower(Minecraft minecraft) {
      int x = MathHelper.floor_double(minecraft.thePlayer.posX);
      int y = MathHelper.floor_double(minecraft.thePlayer.posY);
      int z = MathHelper.floor_double(minecraft.thePlayer.posZ) + 12;
      boolean changed = minecraft.theWorld.setBlock(x, y, z, PetroleumBlocks.OIL_TANK_MULTIBLOCK, 0, 3);
      if (!changed && minecraft.theWorld.getBlock(x, y, z) != PetroleumBlocks.OIL_TANK_MULTIBLOCK) {
         throw new IllegalStateException("Could not install visible OilTank Tower probe master");
      } else {
         TileEntity raw = minecraft.theWorld.getTileEntity(x, y, z);
         if (!(raw instanceof TileEntityOilTank)) {
            throw new IllegalStateException("Visible OilTank Tower probe TileEntity missing");
         } else {
            TileEntityOilTank tile = (TileEntityOilTank)raw;
            tile.configureFormed(OilTankStructure.getEntry(OilTankStructure.MASTER), x, y, z, ForgeDirection.EAST, false, null);
            applyTankSnapshot(tile, true);
            tile.markDirty();
            minecraft.theWorld.markBlockForUpdate(x, y, z);
            minecraft.renderGlobal.markBlockForRenderUpdate(x, y, z);
            this.visibleTowerInstalled = true;
         }
      }
   }

   private void renderVisible(Minecraft minecraft, float partialTicks) {
      TileEntityOilTank tile = baseTile(minecraft, ForgeDirection.EAST, false, true);
      this.renderer.renderTileEntityAt(tile, 8192.0, 8192.0, 8192.0, partialTicks);
   }

   private void renderOne(Minecraft minecraft, ForgeDirection facing, boolean mirrored, boolean active, float partialTicks, int index) {
      TileEntityOilTank tile = baseTile(minecraft, facing, mirrored, active);
      this.renderer.renderTileEntityAt(tile, 4096.0 + index * 20.0, 4096.0, 4096.0, partialTicks);
      int error = GL11.glGetError();
      if (error != 0) {
         throw new IllegalStateException("OilTank renderer GL error=" + error + " facing=" + facing + " mirrored=" + mirrored + " active=" + active);
      }
   }

   private static TileEntityOilTank baseTile(Minecraft minecraft, ForgeDirection facing, boolean mirrored, boolean active) {
      TileEntityOilTank tile = new TileEntityOilTank();
      tile.setWorldObj(minecraft.theWorld);
      tile.xCoord = MathHelper.floor_double(minecraft.thePlayer.posX);
      tile.yCoord = MathHelper.floor_double(minecraft.thePlayer.posY);
      tile.zCoord = MathHelper.floor_double(minecraft.thePlayer.posZ);
      tile.configureFormed(
         OilTankStructure.getEntry(OilTankStructure.MASTER), tile.xCoord, tile.yCoord, tile.zCoord, facing, mirrored, null
      );
      applyTankSnapshot(tile, active);
      return tile;
   }

   private static void applyTankSnapshot(TileEntityOilTank tile, boolean filled) {
      OilTankState state = new OilTankState();
      if (filled) {
         state.fill("water", null, 768000, false);
      }

      NBTTagCompound tag = new NBTTagCompound();
      tile.writeToNBT(tag);
      tag.setTag("machineState", state.write());
      tile.readFromNBT(tag);
   }

   private static void drainGlErrors() {
      int i = 0;

      while (i < 32 && GL11.glGetError() != 0) {
         i++;
      }
   }
}
