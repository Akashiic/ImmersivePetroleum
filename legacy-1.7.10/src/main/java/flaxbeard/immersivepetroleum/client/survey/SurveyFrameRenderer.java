package flaxbeard.immersivepetroleum.client.survey;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.items.ItemSurveyResult;
import flaxbeard.immersivepetroleum.common.survey.SurveyReport;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderItemInFrameEvent;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;

/**
 * Upstream SeismicResultRenderer: a seismic map survey result in an item frame is drawn like a
 * vanilla map, as the greyscale scan with the grid overlay.
 */
@SideOnly(Side.CLIENT)
public final class SurveyFrameRenderer {
   private static final ResourceLocation OVERLAY = new ResourceLocation("immersivepetroleum", "textures/gui/seismicsurvey_overlay.png");
   private static final int MAX_CACHED = 32;
   private static boolean registered;
   private final Map<UUID, Scan> scans = new LinkedHashMap<UUID, Scan>(16, 0.75F, true) {
      protected boolean removeEldestEntry(Map.Entry<UUID, Scan> eldest) {
         if (this.size() > MAX_CACHED) {
            eldest.getValue().release();
            return true;
         }
         return false;
      }
   };

   private SurveyFrameRenderer() {
   }

   public static synchronized void register() {
      if (!registered) {
         MinecraftForge.EVENT_BUS.register(new SurveyFrameRenderer());
         registered = true;
      }
   }

   @SubscribeEvent
   public void onRenderInFrame(RenderItemInFrameEvent event) {
      if (event.item == null || !(event.item.getItem() instanceof ItemSurveyResult)) {
         return;
      }
      // Parsing the report every frame for every item frame on screen is costly, so a scan
      // remembers the tag objects it was drawn for (compared by identity, not content).
      NBTTagCompound tag = event.item.getTagCompound();
      Scan scan = null;
      for (Scan known : this.scans.values()) {
         if (tag != null && known.drawnFor(tag)) {
            scan = known;
            break;
         }
      }
      if (scan == null) {
         SurveyReport report;
         try {
            report = ItemSurveyResult.readReport(event.item);
         } catch (RuntimeException invalid) {
            return;
         }
         if (report == null || !report.isMap() || report.getId() == null) {
            return;
         }
         scan = this.scans.get(report.getId());
         if (scan == null) {
            scan = new Scan(report);
            this.scans.put(report.getId(), scan);
         }
         scan.remember(tag);
      }

      // Same placement as a vanilla filled map in RenderItemFrame.
      GL11.glRotatef(180.0F, 0.0F, 1.0F, 0.0F);
      GL11.glRotatef(180.0F, 0.0F, 0.0F, 1.0F);
      GL11.glScalef(0.0078125F, 0.0078125F, 0.0078125F);
      switch (event.entityItemFrame.getRotation()) {
         case 0:
            GL11.glTranslatef(-64.0F, -87.0F, -1.5F);
            break;
         case 1:
            GL11.glTranslatef(-66.5F, -84.5F, -1.5F);
            break;
         case 2:
            GL11.glTranslatef(-64.0F, -82.0F, -1.5F);
            break;
         case 3:
            GL11.glTranslatef(-61.5F, -84.5F, -1.5F);
      }
      GL11.glNormal3f(0.0F, 0.0F, -1.0F);
      GL11.glTranslatef(0.0F, 0.0F, -1.0F);
      GL11.glDisable(GL11.GL_LIGHTING);
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      Minecraft.getMinecraft().getTextureManager().bindTexture(scan.location);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
      quad(-0.01);
      Minecraft.getMinecraft().getTextureManager().bindTexture(OVERLAY);
      GL11.glEnable(GL11.GL_BLEND);
      GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
      quad(-0.02);
      GL11.glDisable(GL11.GL_BLEND);
      GL11.glEnable(GL11.GL_LIGHTING);
      event.setCanceled(true);
   }

   private static void quad(double z) {
      Tessellator t = Tessellator.instance;
      t.startDrawingQuads();
      t.addVertexWithUV(0.0, 128.0, z, 0.0, 1.0);
      t.addVertexWithUV(128.0, 128.0, z, 1.0, 1.0);
      t.addVertexWithUV(128.0, 0.0, z, 1.0, 0.0);
      t.addVertexWithUV(0.0, 0.0, z, 0.0, 0.0);
      t.draw();
   }

   private static final class Scan {
      final DynamicTexture texture = new DynamicTexture(SurveyReport.SIZE, SurveyReport.SIZE);
      final ResourceLocation location;
      /** The last few item tags this scan was drawn for; weak so a dropped item can be collected. */
      private final java.lang.ref.WeakReference<?>[] tags = new java.lang.ref.WeakReference<?>[4];
      private int nextTag;

      boolean drawnFor(NBTTagCompound tag) {
         for (java.lang.ref.WeakReference<?> ref : this.tags) {
            if (ref != null && ref.get() == tag) {
               return true;
            }
         }
         return false;
      }

      void remember(NBTTagCompound tag) {
         this.tags[this.nextTag] = new java.lang.ref.WeakReference<>(tag);
         this.nextTag = (this.nextTag + 1) % this.tags.length;
      }

      Scan(SurveyReport report) {
         int[] data = this.texture.getTextureData();
         for (int i = 0; i < SurveyReport.CELLS; i++) {
            data[i] = 0xFF000000 | (report.intensity(i) & 0xFF) * 0x010101;
         }
         this.texture.updateDynamicTexture();
         this.location = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("petroleum_survey_frame", this.texture);
      }

      void release() {
         Minecraft.getMinecraft().getTextureManager().deleteTexture(this.location);
      }
   }
}
