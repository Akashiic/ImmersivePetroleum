package flaxbeard.immersivepetroleum.client.diagnostics;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.client.audio.PetroleumSoundLifecycle;
import flaxbeard.immersivepetroleum.client.gasgenerator.GasGeneratorClient;
import flaxbeard.immersivepetroleum.client.gasgenerator.GasGeneratorRenderer;
import flaxbeard.immersivepetroleum.common.gasgenerator.PetroleumGasGeneratorContent;
import flaxbeard.immersivepetroleum.common.gasgenerator.TileEntityGasGenerator;
import java.io.File;
import java.lang.reflect.Field;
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
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class GasGeneratorRendererProbe {
   public static final String PROPERTY = "immersivepetroleum.gasGeneratorRendererProbe";
   private final GasGeneratorRenderer renderer;
   private final String runId = UUID.randomUUID().toString();
   private boolean worldRequested;
   private boolean cameraPrepared;
   private boolean installed;
   private boolean matrixValidated;
   private boolean soundValidated;
   private boolean capturePending;
   private int readyTicks;
   private int installedTicks;
   private int visibleFrames;
   private int validatedDraws;
   private TileEntityGasGenerator visible;

   public GasGeneratorRendererProbe(GasGeneratorRenderer renderer) {
      if (renderer == null) {
         throw new IllegalArgumentException("renderer");
      } else {
         this.renderer = renderer;
      }
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END && "smoke".equals(System.getProperty("immersivepetroleum.gasGeneratorRendererProbe", "").trim())) {
         Minecraft mc = Minecraft.getMinecraft();
         if (this.capturePending) {
            this.capture(mc);
         } else if (mc.theWorld == null || mc.thePlayer == null) {
            this.requestWorld(mc);
         } else if (!this.cameraPrepared) {
            this.prepareCamera(mc);
         } else if (this.readyTicks++ >= 40) {
            if (!this.installed) {
               this.install(mc);
            } else if (this.installedTicks++ >= 20) {
               if (!this.soundValidated) {
                  this.validateSound(mc);
                  this.soundValidated = true;
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if ("smoke".equals(System.getProperty("immersivepetroleum.gasGeneratorRendererProbe", "").trim()) && !this.capturePending) {
         Minecraft mc = Minecraft.getMinecraft();
         if (mc.theWorld != null && mc.thePlayer != null && this.cameraPrepared && this.installed && this.installedTicks >= 20) {
            drainErrors();
            int[] flags = new int[]{2884, 3042, 2896, 2929, 3553};
            boolean[] before = new boolean[flags.length];

            for (int i = 0; i < flags.length; i++) {
               before[i] = GL11.glIsEnabled(flags[i]);
            }

            if (!this.matrixValidated) {
               this.validateMatrix(mc, event.partialTicks);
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
               throw new IllegalStateException("Gas Generator renderer left GL error");
            } else {
               for (int i = 0; i < flags.length; i++) {
                  if (before[i] != GL11.glIsEnabled(flags[i])) {
                     throw new IllegalStateException("Gas Generator renderer leaked GL state " + flags[i]);
                  }
               }

               if (++this.visibleFrames >= 5) {
                  this.capturePending = true;
               }
            }
         }
      }
   }

   private void validateMatrix(Minecraft mc, float partial) {
      int[] flags = new int[]{2884, 3042, 2896, 2929, 3553};
      boolean[] before = new boolean[flags.length];

      for (int i = 0; i < flags.length; i++) {
         before[i] = GL11.glIsEnabled(flags[i]);
      }

      for (ForgeDirection facing : new ForgeDirection[]{ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST}) {
         for (boolean active : new boolean[]{false, true}) {
            this.visible.setPlacementFacing(facing);
            applyClientActive(this.visible, active);
            this.renderer.renderTileEntityAt(this.visible, -20000.0, 0.0, 0.0, partial);
            this.validatedDraws++;
         }
      }

      ItemStack stack = new ItemStack(PetroleumGasGeneratorContent.BLOCK_GAS_GENERATOR);
      IItemRenderer item = MinecraftForgeClient.getItemRenderer(stack, ItemRenderType.ENTITY);
      if (item == null) {
         throw new IllegalStateException("Gas Generator item renderer missing");
      } else {
         GL11.glPushMatrix();

         try {
            GL11.glTranslated(-20000.0, 0.0, 0.0);
            item.renderItem(ItemRenderType.ENTITY, stack, new Object[0]);
         } finally {
            GL11.glPopMatrix();
         }

         this.validatedDraws++;
         if (GL11.glGetError() != 0) {
            throw new IllegalStateException("Gas Generator matrix/item GL error");
         } else {
            for (int i = 0; i < flags.length; i++) {
               if (before[i] != GL11.glIsEnabled(flags[i])) {
                  throw new IllegalStateException("Gas Generator matrix leaked GL state " + flags[i]);
               }
            }

            this.visible.setPlacementFacing(ForgeDirection.NORTH);
            applyClientActive(this.visible, true);
            String[] overlay = this.visible.getOverlayText(mc.thePlayer, null, false);
            if (overlay == null || overlay.length != 3 || !overlay[0].contains("RF") || !overlay[1].contains("mB")) {
               throw new IllegalStateException("Gas Generator overlay contract missing");
            }
         }
      }
   }

   private void validateSound(Minecraft mc) {
      if (!PetroleumSoundLifecycle.enabled()) {
         throw new IllegalStateException("Gas Generator sound categories muted in probe profile");
      } else {
         applyClientActive(this.visible, true);
         double distance = mc.thePlayer
            .getDistanceSq(this.visible.xCoord + 0.5, this.visible.yCoord + 0.5, this.visible.zCoord + 0.5);
         if (!(distance > 64.0) && !this.visible.isInvalid() && this.visible.getWorldObj() == mc.theWorld) {
            GasGeneratorClient.tick(this.visible);
            Map<?, ?> voices = sounds();
            if (!voices.containsKey(this.visible)) {
               throw new IllegalStateException("Gas Generator loop was not acquired distanceSq=" + distance + " voices=" + voices.size());
            } else {
               applyClientActive(this.visible, false);
               GasGeneratorClient.tick(this.visible);
               if (!voices.isEmpty()) {
                  throw new IllegalStateException("Gas Generator loop was not released on inactivity");
               } else {
                  applyClientActive(this.visible, true);
               }
            }
         } else {
            throw new IllegalStateException("Gas Generator sound fixture is not a live audible owner distanceSq=" + distance);
         }
      }
   }

   private static Map<?, ?> sounds() {
      try {
         Field field = GasGeneratorClient.class.getDeclaredField("SOUNDS");
         field.setAccessible(true);
         return (Map<?, ?>)field.get(null);
      } catch (ReflectiveOperationException var1) {
         throw new IllegalStateException("Gas Generator sound fixture inaccessible", var1);
      }
   }

   private void requestWorld(Minecraft mc) {
      if (!this.worldRequested && mc.currentScreen != null) {
         this.worldRequested = true;
         WorldSettings settings = new WorldSettings(78345895626062L, GameType.CREATIVE, false, false, WorldType.FLAT);
         mc.launchIntegratedServer("ip-gas-generator-renderer-probe", "IP Gas Generator Probe", settings);
      }
   }

   private void prepareCamera(Minecraft mc) {
      mc.thePlayer.prevRotationYaw = 0.0F;
      mc.thePlayer.rotationYaw = 0.0F;
      mc.thePlayer.prevRotationPitch = 4.0F;
      mc.thePlayer.rotationPitch = 4.0F;
      this.cameraPrepared = true;
      this.readyTicks = 0;
   }

   private void install(Minecraft mc) {
      int x = MathHelper.floor_double(mc.thePlayer.posX);
      int y = MathHelper.floor_double(mc.thePlayer.posY);
      int z = MathHelper.floor_double(mc.thePlayer.posZ) + 6;
      if (!mc.theWorld.setBlock(x, y, z, PetroleumGasGeneratorContent.BLOCK_GAS_GENERATOR, 0, 3)
         && mc.theWorld.getBlock(x, y, z) != PetroleumGasGeneratorContent.BLOCK_GAS_GENERATOR) {
         throw new IllegalStateException("Gas Generator visible block could not be installed");
      } else if (!(mc.theWorld.getTileEntity(x, y, z) instanceof TileEntityGasGenerator)) {
         throw new IllegalStateException("Gas Generator visible tile missing");
      } else {
         this.visible = (TileEntityGasGenerator)mc.theWorld.getTileEntity(x, y, z);
         this.visible.setPlacementFacing(ForgeDirection.NORTH);
         applyClientActive(this.visible, true);
         this.installed = true;
         this.installedTicks = 0;
      }
   }

   private static void applyClientActive(TileEntityGasGenerator tile, boolean active) {
      NBTTagCompound tag = new NBTTagCompound();
      tile.writeCustomNBT(tag, true);
      tag.setBoolean("active", active);
      tile.readCustomNBT(tag, true);
      if (tile.isActive() != active) {
         throw new IllegalStateException("Gas Generator active client state mismatch");
      }
   }

   private void capture(Minecraft mc) {
      this.capturePending = false;
      File screenshot = new File(new File(mc.mcDataDir, "screenshots"), "gas-generator-renderer-probe-" + this.runId + ".png");
      if (screenshot.exists()) {
         throw new IllegalStateException("Gas Generator screenshot identity reused");
      } else {
         ScreenShotHelper.saveScreenshot(mc.mcDataDir, screenshot.getName(), mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
         if (screenshot.isFile() && screenshot.length() >= 1024L) {
            ImmersivePetroleum.logger
               .info(
                  "GAS_GENERATOR_CLIENT_PROBE_PASS draws={} angelica={} stateRestored=true soundLifecycle=true overlay=true item=true screenshot={}",
                  new Object[]{this.validatedDraws, Loader.isModLoaded("angelica"), screenshot.getAbsolutePath()}
               );
            mc.shutdown();
         } else {
            throw new IllegalStateException("Gas Generator screenshot missing");
         }
      }
   }

   private static void drainErrors() {
      int count = 0;

      while (GL11.glGetError() != 0) {
         if (++count >= 32) {
            throw new IllegalStateException("Persistent preexisting GL error in Gas Generator probe");
         }
      }
   }
}
