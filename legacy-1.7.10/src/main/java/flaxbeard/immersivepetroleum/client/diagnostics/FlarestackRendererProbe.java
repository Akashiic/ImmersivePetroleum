package flaxbeard.immersivepetroleum.client.diagnostics;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.client.flarestack.FlarestackClient;
import flaxbeard.immersivepetroleum.client.flarestack.FlarestackRenderer;
import flaxbeard.immersivepetroleum.common.flarestack.FlarestackState;
import flaxbeard.immersivepetroleum.common.flarestack.PetroleumFlarestackContent;
import flaxbeard.immersivepetroleum.common.flarestack.TileEntityFlarestack;
import java.io.File;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class FlarestackRendererProbe {
   public static final String PROPERTY = "immersivepetroleum.flarestackRendererProbe";
   private final FlarestackRenderer renderer;
   private final String runId = UUID.randomUUID().toString();
   private boolean requested;
   private boolean cameraReady;
   private boolean installed;
   private boolean matrixValidated;
   private boolean clientValidated;
   private boolean capturePending;
   private int readyTicks;
   private int installedTicks;
   private int visibleFrames;
   private int draws;
   private TileEntityFlarestack visible;

   public FlarestackRendererProbe(FlarestackRenderer renderer) {
      if (renderer == null) {
         throw new IllegalArgumentException("renderer");
      } else {
         this.renderer = renderer;
      }
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END && "smoke".equals(System.getProperty("immersivepetroleum.flarestackRendererProbe", "").trim())) {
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
            } else if (this.installedTicks++ >= 20) {
               if (!this.clientValidated && (mc.theWorld.getTotalWorldTime() & 1L) == 0L) {
                  this.validateClient(mc);
                  this.clientValidated = true;
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if ("smoke".equals(System.getProperty("immersivepetroleum.flarestackRendererProbe", "").trim()) && !this.capturePending) {
         Minecraft mc = Minecraft.getMinecraft();
         if (mc.theWorld != null && mc.thePlayer != null && this.cameraReady && this.installed && this.installedTicks >= 20) {
            drainErrors();
            int[] flags = new int[]{2884, 3042, 2896, 2929, 3553};
            boolean[] before = new boolean[flags.length];

            for (int i = 0; i < flags.length; i++) {
               before[i] = GL11.glIsEnabled(flags[i]);
            }

            if (!this.matrixValidated) {
               this.validateMatrix(event.partialTicks);
               this.matrixValidated = true;
            }

            this.renderer
               .renderTileEntityAt(
                  this.visible,
                  this.visible.xCoord - mc.renderViewEntity.posX,
                  this.visible.yCoord - mc.renderViewEntity.posY,
                  this.visible.zCoord - mc.renderViewEntity.posZ,
                  event.partialTicks
               );
            if (GL11.glGetError() != 0) {
               throw new IllegalStateException("Flarestack renderer left GL error");
            } else {
               for (int i = 0; i < flags.length; i++) {
                  if (before[i] != GL11.glIsEnabled(flags[i])) {
                     throw new IllegalStateException("Flarestack renderer leaked GL state " + flags[i]);
                  }
               }

               if (++this.visibleFrames >= 5 && this.clientValidated) {
                  this.capturePending = true;
               }
            }
         }
      }
   }

   private void validateMatrix(float partial) {
      int[] flags = new int[]{2884, 3042, 2896, 2929, 3553};
      boolean[] before = new boolean[flags.length];

      for (int i = 0; i < flags.length; i++) {
         before[i] = GL11.glIsEnabled(flags[i]);
      }

      applyState(this.visible, false);
      this.renderer.renderTileEntityAt(this.visible, -20000.0, 0.0, 0.0, partial);
      this.draws++;
      applyState(this.visible, true);
      this.renderer.renderTileEntityAt(this.visible, -20000.0, 0.0, 0.0, partial);
      this.draws++;
      ItemStack stack = new ItemStack(PetroleumFlarestackContent.BLOCK_FLARESTACK);
      IItemRenderer item = MinecraftForgeClient.getItemRenderer(stack, ItemRenderType.ENTITY);
      if (item == null) {
         throw new IllegalStateException("Flarestack item renderer missing");
      } else {
         GL11.glPushMatrix();

         try {
            GL11.glTranslated(-20000.0, 0.0, 0.0);
            item.renderItem(ItemRenderType.ENTITY, stack, new Object[0]);
         } finally {
            GL11.glPopMatrix();
         }

         this.draws++;
         if (GL11.glGetError() != 0) {
            throw new IllegalStateException("Flarestack matrix/item GL error");
         } else {
            for (int i = 0; i < flags.length; i++) {
               if (before[i] != GL11.glIsEnabled(flags[i])) {
                  throw new IllegalStateException("Flarestack matrix leaked GL state " + flags[i]);
               }
            }

            String[] overlay = this.visible.getOverlayText(Minecraft.getMinecraft().thePlayer, null, false);
            if (overlay == null || overlay.length != 3 || !overlay[0].contains("mB")) {
               throw new IllegalStateException("Flarestack overlay contract missing");
            }
         }
      }
   }

   private void validateClient(Minecraft mc) {
      applyState(this.visible, true);
      double distance = mc.thePlayer.getDistanceSq(this.visible.xCoord + 0.5, this.visible.yCoord + 1.5, this.visible.zCoord + 0.5);
      if (!(distance > 256.0) && !this.visible.isInvalid() && this.visible.getWorldObj() == mc.theWorld) {
         int oldParticles = mc.gameSettings.particleSetting;
         int before = countParticles(mc);

         try {
            mc.gameSettings.particleSetting = 0;
            FlarestackClient.tick(this.visible);
         } finally {
            mc.gameSettings.particleSetting = oldParticles;
         }

         Map<?, ?> sounds = sounds();
         if (!sounds.containsKey(this.visible)) {
            throw new IllegalStateException("Flarestack fire loop was not acquired");
         } else if (countParticles(mc) > before && hasFlareParticle(mc)) {
            applyState(this.visible, false);
            FlarestackClient.tick(this.visible);
            if (sounds.containsKey(this.visible)) {
               throw new IllegalStateException("Flarestack fire loop was not released on idle");
            } else {
               applyState(this.visible, true);
            }
         } else {
            throw new IllegalStateException("Flarestack active particle was not published");
         }
      } else {
         throw new IllegalStateException("Flarestack client fixture is not audible distanceSq=" + distance);
      }
   }

   private static Map<?, ?> sounds() {
      try {
         Field f = FlarestackClient.class.getDeclaredField("SOUNDS");
         f.setAccessible(true);
         return (Map<?, ?>)f.get(null);
      } catch (ReflectiveOperationException var1) {
         throw new IllegalStateException("Flarestack sound fixture inaccessible", var1);
      }
   }

   private static List<?>[] particles(Minecraft mc) {
      try {
         Field f = mc.effectRenderer.getClass().getDeclaredField("fxLayers");
         f.setAccessible(true);
         return (List<?>[])f.get(mc.effectRenderer);
      } catch (ReflectiveOperationException var2) {
         throw new IllegalStateException("Flarestack particle fixture inaccessible", var2);
      }
   }

   private static int countParticles(Minecraft mc) {
      int count = 0;

      for (List<?> layer : particles(mc)) {
         count += layer.size();
      }

      return count;
   }

   private static boolean hasFlareParticle(Minecraft mc) {
      List[] var1 = particles(mc);
      int var2 = var1.length;

      for (int var3 = 0; var3 < var2; var3++) {
         for (Object particle : var1[var3]) {
            if (particle.getClass().getName().endsWith("FlareFireParticle")) {
               return true;
            }
         }
      }

      return false;
   }

   private void requestWorld(Minecraft mc) {
      if (!this.requested && mc.currentScreen != null) {
         this.requested = true;
         WorldSettings settings = new WorldSettings(301927060037L, GameType.CREATIVE, false, false, WorldType.FLAT);
         mc.launchIntegratedServer("ip-flarestack-renderer-probe", "IP Flarestack Probe", settings);
      }
   }

   private void prepareCamera(Minecraft mc) {
      mc.thePlayer.prevRotationYaw = 0.0F;
      mc.thePlayer.rotationYaw = 0.0F;
      mc.thePlayer.prevRotationPitch = -4.0F;
      mc.thePlayer.rotationPitch = -4.0F;
      this.cameraReady = true;
      this.readyTicks = 0;
   }

   private void install(Minecraft mc) {
      int x = MathHelper.floor_double(mc.thePlayer.posX);
      int y = MathHelper.floor_double(mc.thePlayer.posY);
      int z = MathHelper.floor_double(mc.thePlayer.posZ) + 7;
      if (!mc.theWorld.setBlock(x, y, z, PetroleumFlarestackContent.BLOCK_FLARESTACK, 0, 3)
         && mc.theWorld.getBlock(x, y, z) != PetroleumFlarestackContent.BLOCK_FLARESTACK) {
         throw new IllegalStateException("Flarestack lower cell could not be installed");
      } else if (!mc.theWorld.setBlock(x, y + 1, z, PetroleumFlarestackContent.BLOCK_FLARESTACK, 1, 3)
         && mc.theWorld.getBlock(x, y + 1, z) != PetroleumFlarestackContent.BLOCK_FLARESTACK) {
         throw new IllegalStateException("Flarestack upper cell could not be installed");
      } else if (!(mc.theWorld.getTileEntity(x, y, z) instanceof TileEntityFlarestack)) {
         throw new IllegalStateException("Flarestack visible tile missing");
      } else {
         this.visible = (TileEntityFlarestack)mc.theWorld.getTileEntity(x, y, z);
         applyState(this.visible, true);
         if (!this.visible.complete()) {
            throw new IllegalStateException("Flarestack visible column incomplete");
         } else {
            this.installed = true;
            this.installedTicks = 0;
         }
      }
   }

   private static void applyState(TileEntityFlarestack tile, boolean active) {
      FlarestackState state = new FlarestackState();
      state.fill("diesel", null, active ? 250 : 125, true);
      if (active) {
         state.tick(8, true);
      }

      ItemStack packed = new ItemStack(PetroleumFlarestackContent.BLOCK_FLARESTACK);
      NBTTagCompound outer = new NBTTagCompound();
      outer.setTag("flarestack", state.write());
      outer.setBoolean("quarantined", false);
      outer.setString("reason", "");
      packed.setTagCompound(outer);
      tile.readPacked(packed);
      if (tile.isQuarantined() || tile.isActive() != active) {
         throw new IllegalStateException("Flarestack client state mismatch");
      }
   }

   private void capture(Minecraft mc) {
      this.capturePending = false;
      File screenshot = new File(new File(mc.mcDataDir, "screenshots"), "flarestack-renderer-probe-" + this.runId + ".png");
      if (screenshot.exists()) {
         throw new IllegalStateException("Flarestack screenshot identity reused");
      } else {
         ScreenShotHelper.saveScreenshot(mc.mcDataDir, screenshot.getName(), mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
         if (screenshot.isFile() && screenshot.length() >= 1024L) {
            ImmersivePetroleum.logger
               .info(
                  "FLARESTACK_CLIENT_PROBE_PASS draws={} angelica={} stateRestored=true soundLifecycle=true particles=true overlay=true item=true screenshot={}",
                  new Object[]{this.draws, Loader.isModLoaded("angelica"), screenshot.getAbsolutePath()}
               );
            mc.shutdown();
         } else {
            throw new IllegalStateException("Flarestack screenshot missing");
         }
      }
   }

   private static void drainErrors() {
      int count = 0;

      while (GL11.glGetError() != 0) {
         if (++count >= 32) {
            throw new IllegalStateException("Persistent preexisting GL error in Flarestack probe");
         }
      }
   }
}
