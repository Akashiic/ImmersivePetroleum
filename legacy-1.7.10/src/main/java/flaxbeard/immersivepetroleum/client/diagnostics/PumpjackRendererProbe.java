package flaxbeard.immersivepetroleum.client.diagnostics;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.client.render.TileRenderPumpjack;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityPumpjack;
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
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class PumpjackRendererProbe {
   public static final String PROPERTY = "immersivepetroleum.pumpjackRendererProbe";
   private final TileRenderPumpjack renderer;
   private final String id = UUID.randomUUID().toString();
   private boolean worldRequested;
   private boolean cameraPrepared;
   private boolean matrixValidated;
   private boolean capturePending;
   private boolean visiblePumpjackInstalled;
   private int worldReadyTicks;
   private int installedTicks;
   private int visibleFrames;
   private int validatedDraws;

   public PumpjackRendererProbe(TileRenderPumpjack renderer) {
      if (renderer == null) {
         throw new IllegalArgumentException("renderer");
      } else {
         this.renderer = renderer;
      }
   }

   @SubscribeEvent
   public void clientTick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         if ("smoke".equals(System.getProperty("immersivepetroleum.pumpjackRendererProbe", "").trim())) {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (this.capturePending) {
               this.captureAndShutdown(minecraft);
            } else if (minecraft.theWorld != null && minecraft.thePlayer != null) {
               if (!this.cameraPrepared) {
                  minecraft.thePlayer.capabilities.allowFlying = true;
                  minecraft.thePlayer.capabilities.isFlying = true;
                  minecraft.thePlayer.motionX = minecraft.thePlayer.motionY = minecraft.thePlayer.motionZ = 0.0;
                  minecraft.thePlayer.setPosition(0.5, 7.5, 0.5);
                  minecraft.thePlayer.prevRotationYaw = 0.0F;
                  minecraft.thePlayer.rotationYaw = 0.0F;
                  minecraft.thePlayer.prevRotationPitch = 8.0F;
                  minecraft.thePlayer.rotationPitch = 8.0F;
                  this.cameraPrepared = true;
                  this.worldReadyTicks = 0;
               } else if (this.worldReadyTicks < 40) {
                  this.worldReadyTicks++;
               } else if (!this.visiblePumpjackInstalled) {
                  this.installVisiblePumpjack(minecraft);
                  this.installedTicks = 0;
               } else {
                  if (this.installedTicks < 20) {
                     this.installedTicks++;
                  }
               }
            } else if (!this.worldRequested && minecraft.currentScreen != null) {
               this.worldRequested = true;
               WorldSettings settings = new WorldSettings(5785527128930141522L, GameType.CREATIVE, false, false, WorldType.FLAT);
               minecraft.launchIntegratedServer("ip-pumpjack-renderer-" + this.id, "IP Pumpjack Renderer Probe", settings);
            }
         }
      }
   }

   @SubscribeEvent
   public void renderWorldLast(RenderWorldLastEvent event) {
      if ("smoke".equals(System.getProperty("immersivepetroleum.pumpjackRendererProbe", "").trim())) {
         if (!this.capturePending) {
            Minecraft minecraft = Minecraft.getMinecraft();
            if (minecraft.theWorld != null && minecraft.thePlayer != null && this.cameraPrepared) {
               if (this.worldReadyTicks >= 40 && this.visiblePumpjackInstalled && this.installedTicks >= 20) {
                  drainGlErrors();
                  int[] states = new int[]{3553, 2884, 2896, 2929, 3042};
                  boolean[] before = new boolean[states.length];

                  for (int i = 0; i < states.length; i++) {
                     before[i] = GL11.glIsEnabled(states[i]);
                  }

                  if (!this.matrixValidated) {
                     int index = 0;
                     ForgeDirection[] facings = new ForgeDirection[]{ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST};
                     double[] ticks = new double[]{0.0, 13.5, 31.25, 67.75};

                     for (ForgeDirection facing : facings) {
                        for (boolean mirrored : new boolean[]{false, true}) {
                           for (double activeTicks : ticks) {
                              this.renderOne(minecraft, facing, mirrored, activeTicks, event.partialTicks, index++);
                           }
                        }
                     }

                     this.validatedDraws = index;
                     this.matrixValidated = true;
                  }

                  this.renderVisible(minecraft, event.partialTicks);
                  this.validatedDraws++;
                  this.visibleFrames++;
                  int error = GL11.glGetError();
                  if (error != 0) {
                     throw new IllegalStateException("Pumpjack renderer left GL error " + error);
                  } else {
                     for (int i = 0; i < states.length; i++) {
                        if (GL11.glIsEnabled(states[i]) != before[i]) {
                           throw new IllegalStateException("Pumpjack renderer leaked GL state " + states[i]);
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

   private void captureAndShutdown(Minecraft minecraft) {
      this.capturePending = false;
      File screenshot = new File(new File(minecraft.mcDataDir, "screenshots"), "pumpjack-renderer-probe-" + this.id + ".png");
      if (screenshot.exists()) {
         throw new IllegalStateException("Pumpjack screenshot identity already exists");
      } else {
         ScreenShotHelper.saveScreenshot(
            minecraft.mcDataDir, screenshot.getName(), minecraft.displayWidth, minecraft.displayHeight, minecraft.getFramebuffer()
         );
         if (screenshot.isFile() && screenshot.length() >= 1024L) {
            ImmersivePetroleum.logger
               .info(
                  "PUMPJACK_RENDERER_PROBE_PASS draws={} angelica={} stateRestored=true screenshot={}",
                  new Object[]{this.validatedDraws, Loader.isModLoaded("angelica"), screenshot.getAbsolutePath()}
               );
            minecraft.shutdown();
         } else {
            throw new IllegalStateException("Renderer probe screenshot was not created");
         }
      }
   }

   private void installVisiblePumpjack(Minecraft minecraft) {
      int x = MathHelper.floor_double(minecraft.thePlayer.posX);
      int y = 4;
      int z = MathHelper.floor_double(minecraft.thePlayer.posZ) + 12;
      boolean changed = minecraft.theWorld.setBlock(x, y, z, PetroleumBlocks.PUMPJACK_MULTIBLOCK, 0, 3);
      if (!changed && minecraft.theWorld.getBlock(x, y, z) != PetroleumBlocks.PUMPJACK_MULTIBLOCK) {
         throw new IllegalStateException("Could not install visible Pumpjack probe master");
      } else {
         TileEntity raw = minecraft.theWorld.getTileEntity(x, y, z);
         if (!(raw instanceof TileEntityPumpjack)) {
            throw new IllegalStateException("Visible Pumpjack probe TileEntity missing");
         } else {
            TileEntityPumpjack tile = (TileEntityPumpjack)raw;
            tile.configureFormed(PumpjackStructure.getEntry(PumpjackStructure.MASTER), x, y, z, ForgeDirection.EAST, false, null);
            tile.active = true;
            tile.activeTicks = 22.5F;
            tile.markDirty();
            minecraft.theWorld.markBlockForUpdate(x, y, z);
            minecraft.renderGlobal.markBlockForRenderUpdate(x, y, z);
            this.visiblePumpjackInstalled = true;
         }
      }
   }

   private void renderVisible(Minecraft minecraft, float partialTicks) {
      TileEntityPumpjack tile = new TileEntityPumpjack();
      tile.setWorldObj(minecraft.theWorld);
      tile.xCoord = MathHelper.floor_double(minecraft.thePlayer.posX);
      tile.yCoord = MathHelper.floor_double(minecraft.thePlayer.posY);
      tile.zCoord = MathHelper.floor_double(minecraft.thePlayer.posZ);
      tile.formed = true;
      tile.offset = new int[]{0, 0, 0};
      tile.facing = ForgeDirection.EAST.ordinal();
      tile.mirrored = false;
      tile.active = true;
      tile.activeTicks = 22.5F;
      this.renderer.renderTileEntityAt(tile, 8192.0, 8192.0, 8192.0, partialTicks);
   }

   private void renderOne(Minecraft minecraft, ForgeDirection facing, boolean mirrored, double activeTicks, float partialTicks, int index) {
      TileEntityPumpjack tile = new TileEntityPumpjack();
      tile.setWorldObj(minecraft.theWorld);
      tile.xCoord = MathHelper.floor_double(minecraft.thePlayer.posX);
      tile.yCoord = MathHelper.floor_double(minecraft.thePlayer.posY);
      tile.zCoord = MathHelper.floor_double(minecraft.thePlayer.posZ);
      tile.formed = true;
      tile.offset = new int[]{0, 0, 0};
      tile.facing = facing.ordinal();
      tile.mirrored = mirrored;
      tile.active = true;
      tile.activeTicks = (float)activeTicks;
      this.renderer.renderTileEntityAt(tile, 4096.0 + index * 16.0, 4096.0, 4096.0, partialTicks);
      int error = GL11.glGetError();
      if (error != 0) {
         throw new IllegalStateException("Pumpjack renderer GL error=" + error + " facing=" + facing + " mirrored=" + mirrored + " ticks=" + activeTicks);
      }
   }

   private static void drainGlErrors() {
      for (int i = 0; i < 32; i++) {
         if (GL11.glGetError() == 0) {
            return;
         }
      }

      throw new IllegalStateException("Persistent preexisting GL error before Pumpjack probe");
   }
}
