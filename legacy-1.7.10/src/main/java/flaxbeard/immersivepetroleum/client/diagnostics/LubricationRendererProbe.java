package flaxbeard.immersivepetroleum.client.diagnostics;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.gameevent.TickEvent.RenderTickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.client.render.TileRenderAutoLubricator;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluids;
import flaxbeard.immersivepetroleum.common.lubrication.PetroleumLubricationContent;
import flaxbeard.immersivepetroleum.common.tile.TileEntityAutoLubricator;
import java.io.File;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class LubricationRendererProbe {
   public static final String PROPERTY = "immersivepetroleum.lubricationRendererProbe";
   private final TileRenderAutoLubricator renderer;
   private boolean requested;
   private boolean installed;
   private boolean matrix;
   private boolean capture;
   private int ticks;
   private int frames;
   private int draws;
   private long nextReport;
   private int reports;
   private boolean stateCaptured;

   public LubricationRendererProbe(TileRenderAutoLubricator renderer) {
      this.renderer = renderer;
   }

   @SubscribeEvent
   public void report(RenderTickEvent event) {
      if (event.phase == Phase.END && "smoke".equals(System.getProperty("immersivepetroleum.lubricationRendererProbe", ""))) {
         long now = System.nanoTime();
         if (now >= this.nextReport) {
            this.nextReport = now + 10000000000L;
            this.reports++;
            Minecraft mc = Minecraft.getMinecraft();
            ImmersivePetroleum.logger
               .info(
                  "LUBRICATION_CLIENT_STATE screen={} world={} player={} focus={} displayActive={} ticks={} installed={} matrix={} frames={}",
                  new Object[]{
                     mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getName(),
                     mc.theWorld != null,
                     mc.thePlayer != null,
                     mc.inGameHasFocus,
                     Display.isActive(),
                     this.ticks,
                     this.installed,
                     this.matrix,
                     this.frames
                  }
               );
            if (this.reports >= 3 && this.requested && !this.stateCaptured) {
               String filename = "lubrication-client-state-" + UUID.randomUUID() + ".png";
               ScreenShotHelper.saveScreenshot(mc.mcDataDir, filename, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
               this.stateCaptured = true;
               ImmersivePetroleum.logger.info("LUBRICATION_CLIENT_STATE_CAPTURE {}", new Object[]{filename});
            }
         }
      }
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END && "smoke".equals(System.getProperty("immersivepetroleum.lubricationRendererProbe", ""))) {
         Minecraft mc = Minecraft.getMinecraft();
         if (this.capture) {
            this.capture(mc);
         } else if (mc.theWorld != null && mc.thePlayer != null) {
            if (++this.ticks >= 40) {
               if (!this.installed) {
                  mc.thePlayer.rotationYaw = 0.0F;
                  mc.thePlayer.prevRotationYaw = 0.0F;
                  mc.thePlayer.rotationPitch = 0.0F;
                  mc.thePlayer.prevRotationPitch = 0.0F;
                  int x = MathHelper.floor_double(mc.thePlayer.posX);
                  int y = MathHelper.floor_double(mc.thePlayer.posY);
                  int z = MathHelper.floor_double(mc.thePlayer.posZ) + 5;

                  for (int i = 0; i < 3; i++) {
                     this.install(mc, x + (i - 1) * 2, y, z, i * 4000);
                  }

                  ItemStack can = new ItemStack(PetroleumLubricationContent.ITEM_OIL_CAN);
                  PetroleumLubricationContent.ITEM_OIL_CAN
                     .fill(can, new FluidStack(PetroleumFluids.getByRegistryName("lubricant").getCurrentDefault(), 6000), true);
                  mc.thePlayer.inventory.setInventorySlotContents(0, can);
                  mc.thePlayer.inventory.currentItem = 0;
                  this.installed = true;
                  this.ticks = 40;
               }
            }
         } else if (!this.requested && mc.currentScreen != null) {
            this.requested = true;
            mc.launchIntegratedServer(
               "ip-lubrication-renderer-probe-" + UUID.randomUUID(),
               "IP Lubrication Renderer Probe",
               new WorldSettings(27991207L, GameType.CREATIVE, false, false, WorldType.FLAT)
            );
         }
      }
   }

   private void install(Minecraft mc, int x, int y, int z, int amount) {
      String token = TileEntityAutoLubricator.newToken();

      for (int dy = 0; dy < 2; dy++) {
         mc.theWorld.setBlock(x, y + dy, z, PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR, dy, 3);
         TileEntityAutoLubricator tile = (TileEntityAutoLubricator)mc.theWorld.getTileEntity(x, y + dy, z);
         if (tile == null) {
            throw new IllegalStateException("visible lubricant TE missing");
         }

         tile.configure(dy == 1, ForgeDirection.NORTH, token);
         if (dy == 0) {
            state(tile, amount);
         }

         mc.renderGlobal.markBlockForRenderUpdate(x, y + dy, z);
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if ("smoke".equals(System.getProperty("immersivepetroleum.lubricationRendererProbe", "")) && this.installed && this.ticks >= 60 && !this.capture) {
         Minecraft mc = Minecraft.getMinecraft();
         boolean cull = GL11.glIsEnabled(2884);
         if (!this.matrix) {
            for (ForgeDirection f : new ForgeDirection[]{ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST}) {
               for (int amount : new int[]{0, 4000, 8000}) {
                  TileEntityAutoLubricator tile = new TileEntityAutoLubricator();
                  tile.setWorldObj(mc.theWorld);
                  tile.xCoord = MathHelper.floor_double(mc.thePlayer.posX);
                  tile.yCoord = MathHelper.floor_double(mc.thePlayer.posY);
                  tile.zCoord = MathHelper.floor_double(mc.thePlayer.posZ);
                  tile.configure(false, f, TileEntityAutoLubricator.newToken());
                  state(tile, amount);
                  this.renderer.renderTileEntityAt(tile, 4096 + this.draws * 4, 4096.0, 4096.0, event.partialTicks);
                  this.draws++;
                  if (GL11.glGetError() != 0 || GL11.glIsEnabled(2884) != cull) {
                     throw new IllegalStateException("lubricator GL matrix failed");
                  }
               }
            }

            for (int amountx : new int[]{0, 4000, 8000}) {
               GL11.glPushMatrix();

               try {
                  GL11.glTranslated(8192.0, 8192.0, 8192.0);
                  TileRenderAutoLubricator.drawCan(amountx, 15728880);
                  this.draws++;
               } finally {
                  GL11.glPopMatrix();
               }
            }

            this.matrix = true;
         }

         if (GL11.glGetError() == 0 && GL11.glIsEnabled(2884) == cull) {
            if (++this.frames >= 5) {
               this.capture = true;
            }
         } else {
            throw new IllegalStateException("lubrication GL state leak");
         }
      }
   }

   private static void state(TileEntityAutoLubricator tile, int amount) {
      NBTTagCompound tag = new NBTTagCompound();
      tag.setInteger("schema", 1);
      tag.setInteger("phase", 0);
      tag.setString("quarantine", "");
      tag.setBoolean("uncertain", false);
      if (amount > 0) {
         tag.setTag("fluid", new FluidStack(PetroleumFluids.getByRegistryName("lubricant").getCurrentDefault(), amount).writeToNBT(new NBTTagCompound()));
      }

      tile.readState(tag);
   }

   private void capture(Minecraft mc) {
      this.capture = false;
      File screenshot = new File(new File(mc.mcDataDir, "screenshots"), "lubrication-renderer-probe.png");
      if (screenshot.exists() && !screenshot.delete()) {
         throw new IllegalStateException("could not replace lubrication screenshot");
      } else {
         ScreenShotHelper.saveScreenshot(mc.mcDataDir, screenshot.getName(), mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
         if (screenshot.isFile() && screenshot.length() >= 1024L) {
            ImmersivePetroleum.logger
               .info(
                  "LUBRICATION_RENDERER_PROBE_PASS draws={} angelica={} cullRestored=true screenshot={}",
                  new Object[]{this.draws, Loader.isModLoaded("angelica"), screenshot.getAbsolutePath()}
               );
            mc.shutdown();
         } else {
            throw new IllegalStateException("lubrication screenshot missing");
         }
      }
   }
}
