package flaxbeard.immersivepetroleum.client.motorboat;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.motorboat.EntityMotorboat;
import flaxbeard.immersivepetroleum.common.motorboat.MotorboatContent;
import flaxbeard.immersivepetroleum.common.motorboat.MotorboatPhysics;
import flaxbeard.immersivepetroleum.common.motorboat.MotorboatUpgrade;
import java.io.File;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

public final class MotorboatRendererProbe {
   public static final String PROPERTY = "immersivepetroleum.motorboatRendererProbe";
   private final String id = UUID.randomUUID().toString();
   private final MotorboatRenderer renderer = new MotorboatRenderer();
   private boolean requested;
   private boolean matrix;
   private boolean sound;
   private boolean finished;
   private int ticks;
   private int frames;
   private int draws;

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END && !this.finished) {
         Minecraft client = Minecraft.getMinecraft();
         if (client.theWorld != null && client.thePlayer != null) {
            if (++this.ticks == 1) {
               client.thePlayer.rotationYaw = client.thePlayer.prevRotationYaw = 0.0F;
               client.thePlayer.rotationPitch = client.thePlayer.prevRotationPitch = 10.0F;
            }

            if (this.matrix && !this.sound) {
               this.verifySoundLifecycle(client);
               this.sound = true;
            } else if (this.sound && this.frames >= 10) {
               File screenshot = new File(new File(client.mcDataDir, "screenshots"), "motorboat-renderer-" + this.id + ".png");
               if (screenshot.exists()) {
                  throw new IllegalStateException("Unexpected existing Motorboat screenshot");
               } else {
                  ScreenShotHelper.saveScreenshot(client.mcDataDir, screenshot.getName(), client.displayWidth, client.displayHeight, client.getFramebuffer());
                  if (screenshot.isFile() && screenshot.length() >= 1024L) {
                     ImmersivePetroleum.logger
                        .info(
                           "MOTORBOAT_RENDERER_PROBE_PASS combinations=26 orientations=4 draws={} angelica={} stateRestored=true propellerWrap=true item=true screenshot={}",
                           new Object[]{this.draws, Loader.isModLoaded("angelica"), screenshot.getAbsolutePath()}
                        );
                     this.finished = true;
                     client.shutdown();
                  } else {
                     throw new IllegalStateException("Motorboat screenshot missing");
                  }
               }
            }
         } else {
            if (!this.requested && client.currentScreen != null) {
               this.requested = true;
               client.launchIntegratedServer(
                  "ip-motorboat-renderer-" + this.id,
                  "Motorboat Renderer Probe",
                  new WorldSettings(45127L, GameType.CREATIVE, false, false, WorldType.FLAT)
               );
            }
         }
      }
   }

   @SubscribeEvent
   public void draw(RenderWorldLastEvent event) {
      Minecraft client = Minecraft.getMinecraft();
      if (!this.finished && client.theWorld != null && client.thePlayer != null && this.ticks >= 40) {
         clearErrors();
         int[] flags = new int[]{3042, 2884, 2896, 2929, 3553};
         boolean[] before = new boolean[flags.length];

         for (int i = 0; i < flags.length; i++) {
            before[i] = GL11.glIsEnabled(flags[i]);
         }

         if (!this.matrix) {
            for (int mask = 0; mask < 32; mask++) {
               if (Integer.bitCount(mask) <= 3) {
                  for (int yaw = 0; yaw < 360; yaw += 90) {
                     EntityMotorboat boat = this.preview(client, mask);
                     this.renderer.doRender(boat, 4096.0, 4096.0, 4096.0, yaw, 0.5F);
                     this.draws++;
                  }
               }
            }

            require(Math.abs(MotorboatPhysics.propellerLerp(359.0F, 5.0F, 0.5F) - 362.0F) < 1.0E-6F, "propeller short-path interpolation");
            float angle = 0.0F;

            for (int i = 0; i < 100000; i++) {
               angle = MotorboatPhysics.propellerAngle(angle + 10.0F);
            }

            require(Math.abs(angle) < 360.0F, "long-running propeller escaped one turn");
            this.verifyItemRenderers();
            this.matrix = true;
         }

         int[] masks = new int[]{0, 1, 2, 4, 8, 16};

         for (int i = 0; i < masks.length; i++) {
            EntityMotorboat boat = this.preview(client, masks[i]);
            this.renderer.doRender(boat, (i - 2.5) * 1.65, -1.5, 6.0, 25.0F, 0.5F);
         }

         require(GL11.glGetError() == 0, "Motorboat draw left GL error");

         for (int i = 0; i < flags.length; i++) {
            require(before[i] == GL11.glIsEnabled(flags[i]), "Motorboat GL state leak flag=" + flags[i]);
         }

         this.frames++;
      }
   }

   private void verifyItemRenderers() {
      ItemStack boat = new ItemStack(MotorboatContent.BOAT);
      IItemRenderer item = MinecraftForgeClient.getItemRenderer(boat, ItemRenderType.INVENTORY);
      require(item != null && item.handleRenderType(boat, ItemRenderType.INVENTORY), "Motorboat item renderer missing");
      item.renderItem(ItemRenderType.INVENTORY, boat, new Object[0]);

      for (MotorboatUpgrade upgrade : MotorboatUpgrade.values()) {
         ItemStack stack = new ItemStack(MotorboatContent.upgrade(upgrade));
         IItemRenderer upgradeRenderer = MinecraftForgeClient.getItemRenderer(stack, ItemRenderType.INVENTORY);
         require(upgradeRenderer != null, "Motorboat upgrade renderer missing " + upgrade);
         upgradeRenderer.renderItem(ItemRenderType.INVENTORY, stack, new Object[0]);
      }
   }

   private void verifySoundLifecycle(Minecraft client) {
      try {
         client.getResourceManager().getResource(new ResourceLocation("immersiveengineering:sounds/dieselGenerator.ogg")).getInputStream().close();
      } catch (Exception var11) {
         throw new IllegalStateException("Installed IE engine sound unavailable", var11);
      }

      Map<EntityMotorboat, MotorboatSound> sounds = sounds();
      require(sounds.isEmpty(), "preexisting Motorboat test voice");
      float master = client.gameSettings.getSoundLevel(SoundCategory.MASTER);
      float blocks = client.gameSettings.getSoundLevel(SoundCategory.BLOCKS);
      EntityMotorboat boat = this.preview(client, 0);
      int entityId = 190004760;
      boat.setPosition(client.thePlayer.posX + 2.0, client.thePlayer.posY, client.thePlayer.posZ);
      client.theWorld.addEntityToWorld(entityId, boat);
      boat.getDataWatcher().updateObject(21, 100);
      boat.getDataWatcher().updateObject(23, (byte)4);
      boat.getDataWatcher().updateObject(27, client.thePlayer.getEntityId());
      boat.getDataWatcher().updateObject(28, 1);

      try {
         client.gameSettings.setSoundLevel(SoundCategory.MASTER, 0.0F);
         MotorboatClient.observe(boat);
         require(sounds.isEmpty(), "muted Motorboat created a voice");
         client.gameSettings.setSoundLevel(SoundCategory.MASTER, master > 0.0F ? master : 1.0F);
         client.gameSettings.setSoundLevel(SoundCategory.BLOCKS, blocks > 0.0F ? blocks : 1.0F);
         boat.setPosition(client.thePlayer.posX + 70.0, client.thePlayer.posY, client.thePlayer.posZ);
         MotorboatClient.observe(boat);
         require(sounds.isEmpty(), "out-of-range Motorboat created a voice");
         boat.setPosition(client.thePlayer.posX + 2.0, client.thePlayer.posY, client.thePlayer.posZ);
         MotorboatClient.observe(boat);
         require(sounds.size() == 1, "near Motorboat voice was not acquired");
         client.refreshResources();
         require(sounds.isEmpty(), "resource reload retained Motorboat voice");
         MotorboatClient.observe(boat);
         require(sounds.size() == 1, "Motorboat voice did not restart after reload");
         MotorboatSound loop = sounds.values().iterator().next();
         boat.setDead();
         loop.update();
         require(loop.isDonePlaying() && !loop.canRepeat(), "Motorboat loop survived entity removal");
         client.refreshResources();
         require(sounds.isEmpty(), "Motorboat sound cleanup retained ownership");
      } finally {
         client.gameSettings.setSoundLevel(SoundCategory.MASTER, master);
         client.gameSettings.setSoundLevel(SoundCategory.BLOCKS, blocks);
         if (client.theWorld.getEntityByID(entityId) != null) {
            client.theWorld.removeEntityFromWorld(entityId);
         }

         if (!sounds.isEmpty()) {
            client.refreshResources();
         }
      }

      ImmersivePetroleum.logger.info("MOTORBOAT_SOUND_LIFECYCLE_PASS resource=true mute=true range=true reload=true restart=true stop=true");
   }

   private static Map<EntityMotorboat, MotorboatSound> sounds() {
      try {
         Field field = MotorboatClient.class.getDeclaredField("SOUNDS");
         field.setAccessible(true);
         return (Map<EntityMotorboat, MotorboatSound>)field.get(null);
      } catch (ReflectiveOperationException var1) {
         throw new IllegalStateException("Motorboat sound registry inaccessible", var1);
      }
   }

   private EntityMotorboat preview(Minecraft client, int mask) {
      EntityMotorboat boat = new EntityMotorboat(client.theWorld);
      boat.getDataWatcher().updateObject(20, mask);
      boat.propeller = 85.0F;
      boat.previousPropeller = 70.0F;
      boat.steering = 0.4F;
      return boat;
   }

   private static void clearErrors() {
      int count = 0;

      while (GL11.glGetError() != 0) {
         if (++count >= 32) {
            throw new IllegalStateException("Persistent preexisting Motorboat GL error");
         }
      }
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException("Motorboat client probe: " + message);
      }
   }
}
