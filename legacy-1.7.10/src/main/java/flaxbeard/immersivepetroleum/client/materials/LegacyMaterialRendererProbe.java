package flaxbeard.immersivepetroleum.client.materials;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.compat.materials.PetroleumCandleGeometry;
import flaxbeard.immersivepetroleum.common.compat.materials.PetroleumLegacyMaterialContent;
import java.io.File;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class LegacyMaterialRendererProbe {
   public static final String PROPERTY = "immersivepetroleum.legacyMaterialRendererProbe";
   private final String runId = UUID.randomUUID().toString();
   private boolean requested;
   private boolean cameraReady;
   private boolean installed;
   private boolean matrixValidated;
   private boolean capturePending;
   private int readyTicks;
   private int visibleFrames;
   private int baseX;
   private int baseY;
   private int baseZ;
   private int draws;

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END && "smoke".equals(System.getProperty("immersivepetroleum.legacyMaterialRendererProbe", "").trim())) {
         Minecraft mc = Minecraft.getMinecraft();
         if (this.capturePending) {
            this.capture(mc);
         } else if (mc.theWorld == null || mc.thePlayer == null) {
            this.requestWorld(mc);
         } else if (!this.cameraReady) {
            this.prepareCamera(mc);
         } else if (this.readyTicks++ >= 40) {
            if (!this.installed) {
               this.install(mc);
            }
         }
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if ("smoke".equals(System.getProperty("immersivepetroleum.legacyMaterialRendererProbe", "").trim()) && !this.capturePending) {
         Minecraft mc = Minecraft.getMinecraft();
         if (mc.theWorld != null && mc.thePlayer != null && this.cameraReady && this.installed) {
            drainErrors();
            int[] flags = new int[]{2884, 3042, 2896, 2929, 3553};
            boolean[] before = new boolean[flags.length];

            for (int i = 0; i < flags.length; i++) {
               before[i] = GL11.glIsEnabled(flags[i]);
            }

            if (!this.matrixValidated) {
               this.validateMatrix();
               this.matrixValidated = true;
            }

            if (GL11.glGetError() != 0) {
               throw new IllegalStateException("Material renderer left GL error");
            } else {
               for (int i = 0; i < flags.length; i++) {
                  if (before[i] != GL11.glIsEnabled(flags[i])) {
                     throw new IllegalStateException("Material renderer leaked GL state " + flags[i]);
                  }
               }

               if (++this.visibleFrames >= 5) {
                  this.capturePending = true;
               }
            }
         }
      }
   }

   private void requestWorld(Minecraft mc) {
      if (!this.requested && mc.currentScreen != null) {
         this.requested = true;
         WorldSettings settings = new WorldSettings(5566823271116652876L, GameType.CREATIVE, false, false, WorldType.FLAT);
         mc.launchIntegratedServer("ip-material-renderer-probe", "IP Material Probe", settings);
      }
   }

   private void prepareCamera(Minecraft mc) {
      mc.thePlayer.prevRotationYaw = 0.0F;
      mc.thePlayer.rotationYaw = 0.0F;
      mc.thePlayer.prevRotationPitch = 12.0F;
      mc.thePlayer.rotationPitch = 12.0F;
      this.cameraReady = true;
      this.readyTicks = 0;
   }

   private void install(Minecraft mc) {
      this.baseX = MathHelper.floor_double(mc.thePlayer.posX) - 2;
      this.baseY = MathHelper.floor_double(mc.thePlayer.posY);
      this.baseZ = MathHelper.floor_double(mc.thePlayer.posZ) + 6;

      for (int row = 0; row < 2; row++) {
         for (int col = 0; col < 4; col++) {
            int x = this.baseX + col;
            int z = this.baseZ + row;
            mc.theWorld.setBlock(x, this.baseY - 1, z, Blocks.stone, 0, 3);
            int metadata = PetroleumCandleGeometry.metadata(col + 1, row == 1);
            if (!mc.theWorld.setBlock(x, this.baseY, z, PetroleumLegacyMaterialContent.CANDLE, metadata, 3)
               && mc.theWorld.getBlock(x, this.baseY, z) != PetroleumLegacyMaterialContent.CANDLE) {
               throw new IllegalStateException("Visible candle placement failed");
            }

            if (mc.theWorld.getBlockMetadata(x, this.baseY, z) != metadata || mc.theWorld.getTileEntity(x, this.baseY, z) != null) {
               throw new IllegalStateException("Visible candle metadata/tile mismatch");
            }

            if (PetroleumLegacyMaterialContent.CANDLE.getLightValue(mc.theWorld, x, this.baseY, z) != (row == 1 ? (col + 1) * 3 : 0)) {
               throw new IllegalStateException("Visible candle light mismatch");
            }
         }
      }

      mc.thePlayer.inventory.currentItem = 0;
      mc.thePlayer.inventory.setInventorySlotContents(0, new ItemStack(PetroleumLegacyMaterialContent.ERSATZ_LEATHER));
      if (PetroleumLegacyMaterialContent.ERSATZ_LEATHER.getColorFromItemStack(mc.thePlayer.getCurrentEquippedItem(), 0) != 10187602) {
         throw new IllegalStateException("Ersatz leather tint drift");
      } else {
         this.installed = true;
         this.visibleFrames = 0;
      }
   }

   private void validateMatrix() {
      Minecraft mc = Minecraft.getMinecraft();
      int[] flags = new int[]{2884, 3042, 2896, 2929, 3553};
      boolean[] before = new boolean[flags.length];

      for (int i = 0; i < flags.length; i++) {
         before[i] = GL11.glIsEnabled(flags[i]);
      }

      CandleRenderer candle = new CandleRenderer(PetroleumLegacyMaterialContent.CANDLE.getRenderType());
      GL11.glPushMatrix();

      try {
         GL11.glTranslatef(-20000.0F, -20000.0F, 0.0F);
         candle.renderInventoryBlock(
            PetroleumLegacyMaterialContent.CANDLE, 0, PetroleumLegacyMaterialContent.CANDLE.getRenderType(), RenderBlocks.getInstance()
         );
         this.draws++;
         candle.renderInventoryBlock(
            PetroleumLegacyMaterialContent.CANDLE,
            PetroleumCandleGeometry.metadata(4, true),
            PetroleumLegacyMaterialContent.CANDLE.getRenderType(),
            RenderBlocks.getInstance()
         );
         this.draws++;
      } finally {
         GL11.glPopMatrix();
      }

      if (GL11.glGetError() != 0) {
         throw new IllegalStateException("Candle inventory renderer left GL error");
      } else {
         for (int i = 0; i < flags.length; i++) {
            if (before[i] != GL11.glIsEnabled(flags[i])) {
               throw new IllegalStateException("Candle inventory renderer leaked GL state " + flags[i]);
            }
         }

         GL11.glPushAttrib(1048575);

         try {
            RenderItem.getInstance()
               .renderItemAndEffectIntoGUI(mc.fontRenderer, mc.getTextureManager(), new ItemStack(PetroleumLegacyMaterialContent.ERSATZ_LEATHER), -20000, -20000);
            this.draws++;
         } finally {
            GL11.glPopAttrib();
         }

         if (GL11.glGetError() != 0) {
            throw new IllegalStateException("Material inventory rendering left GL error");
         } else {
            for (int ix = 0; ix < flags.length; ix++) {
               if (before[ix] != GL11.glIsEnabled(flags[ix])) {
                  throw new IllegalStateException("Material inventory caller failed to restore GL state " + flags[ix]);
               }
            }

            if (PetroleumLegacyMaterialContent.CANDLE.getRenderType() <= 0) {
               throw new IllegalStateException("Candle custom render id missing");
            }
         }
      }
   }

   private void capture(Minecraft mc) {
      this.capturePending = false;
      File screenshot = new File(new File(mc.mcDataDir, "screenshots"), "material-chain-renderer-" + this.runId + ".png");
      if (screenshot.exists()) {
         throw new IllegalStateException("Material screenshot identity reused");
      } else {
         ScreenShotHelper.saveScreenshot(mc.mcDataDir, screenshot.getName(), mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
         if (screenshot.isFile() && screenshot.length() >= 1024L) {
            ImmersivePetroleum.logger
               .info(
                  "MATERIAL_CHAIN_CLIENT_PASS candles=8 counts=4 lit=true angelica={} glRestored=true item=true ersatz=true draws={} screenshot={}",
                  new Object[]{Loader.isModLoaded("angelica"), this.draws, screenshot.getAbsolutePath()}
               );
            mc.shutdown();
         } else {
            throw new IllegalStateException("Material screenshot missing");
         }
      }
   }

   private static void drainErrors() {
      int count = 0;

      while (GL11.glGetError() != 0) {
         if (++count >= 32) {
            throw new IllegalStateException("Persistent preexisting GL error in material probe");
         }
      }
   }
}
