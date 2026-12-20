package flaxbeard.immersivepetroleum.client.molotov;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.molotov.ItemMolotov;
import flaxbeard.immersivepetroleum.common.molotov.PetroleumMolotovContent;
import java.io.File;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class MolotovRendererProbe {
   public static final String PROPERTY = "immersivepetroleum.molotovRendererProbe";
   private final MolotovRenderer renderer;
   private final String runId = UUID.randomUUID().toString();
   private boolean requested;
   private boolean installed;
   private boolean matrix;
   private boolean capture;
   private int ticks;
   private int frames;
   private int draws;
   private final EntityItem[] items = new EntityItem[3];

   public MolotovRendererProbe(MolotovRenderer renderer) {
      this.renderer = renderer;
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END && "smoke".equals(System.getProperty("immersivepetroleum.molotovRendererProbe", ""))) {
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
                  ItemStack[] variants = variants();

                  for (int i = 0; i < 3; i++) {
                     this.items[i] = new EntityItem(
                        mc.theWorld,
                        mc.thePlayer.posX + (i - 1) * 1.2,
                        mc.thePlayer.posY + 1.0,
                        mc.thePlayer.posZ + 3.0,
                        variants[i]
                     );
                     this.items[i].delayBeforeCanPickup = Integer.MAX_VALUE;
                     mc.theWorld.addEntityToWorld(-7100 - i, this.items[i]);
                  }

                  mc.thePlayer.inventory.setInventorySlotContents(0, ItemMolotov.freshLit());
                  mc.thePlayer.inventory.currentItem = 0;
                  this.installed = true;
               }

               for (int i = 0; i < this.items.length; i++) {
                  if (this.items[i] != null) {
                     this.items[i]
                        .setPosition(
                           mc.thePlayer.posX + (i - 1) * 1.2, mc.thePlayer.posY + 1.0, mc.thePlayer.posZ + 3.0
                        );
                     this.items[i].motionX = this.items[i].motionY = this.items[i].motionZ = 0.0;
                  }
               }
            }
         } else if (!this.requested && mc.currentScreen != null) {
            this.requested = true;
            mc.launchIntegratedServer(
               "ip-molotov-renderer-probe-" + this.runId,
               "IP Molotov Renderer Probe",
               new WorldSettings(100730639L, GameType.CREATIVE, false, false, WorldType.FLAT)
            );
         }
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if ("smoke".equals(System.getProperty("immersivepetroleum.molotovRendererProbe", "")) && this.installed && this.ticks >= 60 && !this.capture) {
         int[] states = new int[]{2884, 3553, 2896, 3042, 2929};
         boolean[] before = new boolean[states.length];

         for (int i = 0; i < states.length; i++) {
            before[i] = GL11.glIsEnabled(states[i]);
         }

         if (!this.matrix) {
            for (ItemStack stack : variants()) {
               for (ItemRenderType type : new ItemRenderType[]{
                  ItemRenderType.INVENTORY, ItemRenderType.EQUIPPED, ItemRenderType.EQUIPPED_FIRST_PERSON, ItemRenderType.ENTITY
               }) {
                  GL11.glPushMatrix();

                  try {
                     GL11.glTranslated(4096.0, 4096.0, 4096.0);
                     this.renderer.renderItem(type, stack);
                     this.draws++;
                  } finally {
                     GL11.glPopMatrix();
                  }

                  if (GL11.glGetError() != 0) {
                     throw new IllegalStateException("Molotov offscreen GL draw failed");
                  }
               }
            }

            this.matrix = true;
         }

         for (int i = 0; i < states.length; i++) {
            if (before[i] != GL11.glIsEnabled(states[i])) {
               throw new IllegalStateException("Molotov renderer leaked GL state " + states[i]);
            }
         }

         if (++this.frames >= 5) {
            this.capture = true;
         }
      }
   }

   private static ItemStack[] variants() {
      return new ItemStack[]{new ItemStack(PetroleumMolotovContent.GASOLINE_BOTTLE), new ItemStack(PetroleumMolotovContent.MOLOTOV), ItemMolotov.freshLit()};
   }

   private void capture(Minecraft mc) {
      this.capture = false;
      File screenshot = new File(new File(mc.mcDataDir, "screenshots"), "molotov-renderer-probe-" + this.runId + ".png");
      if (screenshot.exists()) {
         throw new IllegalStateException("Molotov screenshot identity reused");
      } else {
         ScreenShotHelper.saveScreenshot(mc.mcDataDir, screenshot.getName(), mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
         if (screenshot.isFile() && screenshot.length() >= 1024L) {
            ImmersivePetroleum.logger
               .info(
                  "MOLOTOV_RENDERER_PROBE_PASS draws={} angelica={} stateRestored=true screenshot={}",
                  new Object[]{this.draws, Loader.isModLoaded("angelica"), screenshot.getAbsolutePath()}
               );
            mc.shutdown();
         } else {
            throw new IllegalStateException("Molotov screenshot missing");
         }
      }
   }
}
