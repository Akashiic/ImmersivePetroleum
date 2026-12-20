package flaxbeard.immersivepetroleum.client.projector;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.projector.ItemProjector;
import flaxbeard.immersivepetroleum.common.projector.PetroleumProjectorContent;
import flaxbeard.immersivepetroleum.common.projector.ProjectorCatalog;
import flaxbeard.immersivepetroleum.common.projector.ProjectorSettings;
import flaxbeard.immersivepetroleum.common.projector.ProjectorTemplate;
import flaxbeard.immersivepetroleum.common.projector.ProjectorTransform;
import java.io.File;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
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
public final class ProjectorRendererProbe {
   public static final String PROPERTY = "immersivepetroleum.projectorRendererProbe";
   private static final String[] IDS = new String[]{"IP:Pumpjack", "IP:DistillationTower", "IP:Derrick", "IP:OilTank", "IP:Hydrotreater", "IP:CokerUnit"};
   private boolean requested;
   private boolean installed;
   private boolean captureWorld;
   private boolean captureGui;
   private boolean resourcesChecked;
   private int guiCase;
   private final String runId = UUID.randomUUID().toString();
   private int ticks;
   private int frames;
   private int validated;
   private int guiTicks;
   private String worldImage;
   private ItemStack fixture;

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END && "smoke".equals(System.getProperty("immersivepetroleum.projectorRendererProbe", ""))) {
         Minecraft mc = Minecraft.getMinecraft();
         if (mc.theWorld != null && mc.thePlayer != null) {
            if (!this.installed) {
               if (++this.ticks >= 40) {
                  this.install(mc);
               }
            } else {
               mc.thePlayer.inventory.currentItem = 0;
               mc.thePlayer.inventory.setInventorySlotContents(0, this.fixture);
               if (this.captureWorld) {
                  this.captureWorld = false;
                  if (!this.resourcesChecked) {
                     ProjectorGuiProbe.verifyResourceReload(mc);
                     this.resourcesChecked = true;
                     this.frames = 0;
                  } else {
                     this.worldImage = capture(mc, "projector-world-probe-" + this.runId + ".png");
                     ProjectorGuiProbe.verifyOwnership(mc, this.fixture);
                     ProjectorGuiProbe.open(mc, IDS[0], false);
                     this.captureGui = true;
                     this.guiTicks = 0;
                  }
               } else {
                  if (this.captureGui && ++this.guiTicks >= 10) {
                     if (!(mc.currentScreen instanceof GuiProjector)) {
                        throw new IllegalStateException("projector GUI fixture closed");
                     }

                     String id = IDS[this.guiCase / 2].substring(3).toLowerCase(Locale.ROOT);
                     String guiImage = capture(
                        mc, "projector-gui-probe-" + id + "-" + (this.guiCase % 2 == 1 ? "materials" : "model") + "-" + this.runId + ".png"
                     );
                     if (++this.guiCase < IDS.length * 2) {
                        ProjectorGuiProbe.open(mc, IDS[this.guiCase / 2], this.guiCase % 2 == 1);
                        this.guiTicks = 0;
                        return;
                     }

                     ImmersivePetroleum.logger.info("PROJECTOR_GUI_MATRIX_PASS templates=6 views=12 search=true materials=true controls=true");
                     ImmersivePetroleum.logger
                        .info(
                           "PROJECTOR_RENDERER_PROBE_PASS poses={} angelica={} depthBlendCullRestored=true world={} gui={}",
                           new Object[]{this.validated, Loader.isModLoaded("angelica"), this.worldImage, guiImage}
                        );
                     this.captureGui = false;
                     mc.shutdown();
                  }
               }
            }
         } else {
            if (!this.requested && mc.currentScreen != null) {
               this.requested = true;
               mc.launchIntegratedServer(
                  "ip-projector-renderer-probe-" + this.runId,
                  "IP Projector Renderer Probe",
                  new WorldSettings(22608498638799700L, GameType.CREATIVE, false, false, WorldType.FLAT)
               );
            }
         }
      }
   }

   private void install(Minecraft mc) {
      mc.thePlayer.rotationYaw = mc.thePlayer.prevRotationYaw = 0.0F;
      mc.thePlayer.rotationPitch = mc.thePlayer.prevRotationPitch = -15.0F;
      int x = MathHelper.floor_double(mc.thePlayer.posX);
      int y = MathHelper.floor_double(mc.thePlayer.posY);
      int z = MathHelper.floor_double(mc.thePlayer.posZ) + 9;
      ProjectorTemplate template = ProjectorCatalog.get("IP:Derrick");
      if (template == null) {
         throw new IllegalStateException("Derrick projector template missing");
      } else {
         ProjectorSettings s = new ProjectorSettings(214442L, 778787L, 1, template.id, 0, false, true, true, mc.thePlayer.dimension, x, y, z, -1);
         this.fixture = new ItemStack(PetroleumProjectorContent.ITEM_PROJECTOR);
         ItemProjector.save(this.fixture, s);
         mc.thePlayer.inventory.currentItem = 0;
         mc.thePlayer.inventory.setInventorySlotContents(0, this.fixture);
         ProjectorTransform transform = new ProjectorTransform(template.sizeX, template.sizeY, template.sizeZ, 0, false);
         int index = 0;

         for (ProjectorTemplate.Cell cell : template.cells) {
            int px = x + transform.localX(cell.x, cell.z);
            int py = y + cell.y;
            int pz = z + transform.localZ(cell.x, cell.z);
            if (!mc.theWorld.blockExists(px, py, pz)) {
               throw new IllegalStateException("projector visual fixture outside loaded chunks");
            }

            mc.theWorld.setBlockToAir(px, py, pz);
            if (index < 3) {
               mc.theWorld.setBlock(px, py, pz, cell.block, cell.worldMeta, 2);
            } else if (index == 3) {
               mc.theWorld.setBlock(px, py, pz, Blocks.redstone_block, 0, 2);
            }

            index++;
         }

         this.installed = true;
         this.ticks = 0;
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if (this.installed && !this.captureGui && !this.captureWorld && "smoke".equals(System.getProperty("immersivepetroleum.projectorRendererProbe", ""))) {
         Minecraft mc = Minecraft.getMinecraft();
         ProjectorView view = ProjectorClient.selectedView();
         if (view != null && view.scan.visited() >= view.scan.size()) {
            if (this.validated >= IDS.length * 8) {
               if (++this.frames >= 5) {
                  if (view.scan.count((byte)2) < 1 || view.scan.count((byte)3) < 1 || view.scan.count((byte)1) < 1) {
                     throw new IllegalStateException("projector visible fixture statuses missing");
                  }

                  this.captureWorld = true;
               }
            } else {
               int combination = this.validated % 8;
               ProjectorTemplate template = ProjectorCatalog.get(IDS[this.validated / 8]);
               if (template == null) {
                  throw new IllegalStateException("missing visual template " + IDS[this.validated / 8]);
               }

               int oldErrors = 0;

               while (GL11.glGetError() != 0) {
                  if (++oldErrors >= 32) {
                     throw new IllegalStateException("persistent preexisting GL error in projector probe");
                  }
               }

               boolean cull = GL11.glIsEnabled(2884);
               boolean blend = GL11.glIsEnabled(3042);
               boolean depth = GL11.glGetBoolean(2930);
               int stack = GL11.glGetInteger(2979);
               int source = GL11.glGetInteger(3041);
               int destination = GL11.glGetInteger(3040);
               ProjectorSettings s = new ProjectorSettings(
                  1L, 2L, 0, template.id, combination / 2, combination % 2 == 1, true, true, mc.thePlayer.dimension, 8192, 80, 8192, -1
               );
               ProjectorView pose = new ProjectorView(mc.theWorld, template, s, 8192, 80, 8192, true);
               ProjectorRenderer.render(pose, 0.0, 0.0, 0.0, null);
               GL11.glPushMatrix();

               try {
                  GL11.glTranslated(8192.0, 8192.0, 8192.0);
                  ProjectorRenderer.preview(template, combination / 2, combination % 2 == 1, -1);
               } finally {
                  GL11.glPopMatrix();
               }

               int error = GL11.glGetError();
               if (error != 0
                  || cull != GL11.glIsEnabled(2884)
                  || blend != GL11.glIsEnabled(3042)
                  || depth != GL11.glGetBoolean(2930)
                  || stack != GL11.glGetInteger(2979)
                  || source != GL11.glGetInteger(3041)
                  || destination != GL11.glGetInteger(3040)) {
                  throw new IllegalStateException("projector GL state or error " + error);
               }

               this.validated++;
            }
         }
      }
   }

   private static String capture(Minecraft mc, String name) {
      File screenshot = new File(new File(mc.mcDataDir, "screenshots"), name);
      if (screenshot.exists()) {
         throw new IllegalStateException("projector screenshot identity already exists");
      } else {
         ScreenShotHelper.saveScreenshot(mc.mcDataDir, name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
         if (screenshot.isFile() && screenshot.length() >= 1024L) {
            return screenshot.getAbsolutePath();
         } else {
            throw new IllegalStateException("projector screenshot missing");
         }
      }
   }
}
