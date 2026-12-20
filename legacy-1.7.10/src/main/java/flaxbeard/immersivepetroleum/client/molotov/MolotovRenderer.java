package flaxbeard.immersivepetroleum.client.molotov;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.molotov.ItemMolotov;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.IItemRenderer.ItemRendererHelper;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class MolotovRenderer extends Render implements IItemRenderer {
   private static final float[][] PROFILE = new float[][]{{0.0F, 0.11F}, {0.035F, 0.15F}, {0.4F, 0.15F}, {0.49F, 0.063F}, {0.64F, 0.063F}};
   private static final float[][] CIRCLE = new float[13][2];

   protected ResourceLocation getEntityTexture(Entity entity) {
      return TextureMap.locationItemsTexture;
   }

   public void doRender(Entity entity, double x, double y, double z, float yaw, float partial) {
      GL11.glPushMatrix();

      try {
         GL11.glTranslated(x, y, z);
         GL11.glRotatef(yaw, 0.0F, 1.0F, 0.0F);
         GL11.glRotatef(-entity.rotationPitch, 1.0F, 0.0F, 0.0F);
         GL11.glTranslated(0.0, -0.3, 0.0);
         draw(true, true);
      } finally {
         GL11.glPopMatrix();
      }
   }

   public boolean handleRenderType(ItemStack item, ItemRenderType type) {
      return true;
   }

   public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper) {
      return true;
   }

   public void renderItem(ItemRenderType type, ItemStack item, Object... data) {
      GL11.glPushMatrix();

      try {
         GL11.glTranslatef(0.5F, 0.1F, 0.5F);
         GL11.glRotatef(-18.0F, 0.0F, 0.0F, 1.0F);
         GL11.glScalef(1.25F, 1.25F, 1.25F);
         boolean molotov = item.getItem() instanceof ItemMolotov;
         draw(molotov, molotov && ((ItemMolotov)item.getItem()).isLit());
      } finally {
         GL11.glPopMatrix();
      }
   }

   public static void draw(boolean cloth, boolean lit) {
      GL11.glPushAttrib(24641);

      try {
         GL11.glDisable(3553);
         GL11.glDisable(2884);
         Tessellator t = Tessellator.instance;
         t.startDrawingQuads();

         for (int row = 0; row < PROFILE.length - 1; row++) {
            for (int i = 0; i < 12; i++) {
               float shade = 0.78F + 0.22F * (float)Math.cos(i * Math.PI / 6.0);
               t.setColorOpaque_F(0.47F * shade, 0.31F * shade, 0.075F * shade);
               t.setNormal(CIRCLE[i][0], 0.0F, CIRCLE[i][1]);
               t.addVertex(CIRCLE[i][0] * PROFILE[row][1], PROFILE[row][0], CIRCLE[i][1] * PROFILE[row][1]);
               t.addVertex(CIRCLE[i + 1][0] * PROFILE[row][1], PROFILE[row][0], CIRCLE[i + 1][1] * PROFILE[row][1]);
               t.addVertex(CIRCLE[i + 1][0] * PROFILE[row + 1][1], PROFILE[row + 1][0], CIRCLE[i + 1][1] * PROFILE[row + 1][1]);
               t.addVertex(CIRCLE[i][0] * PROFILE[row + 1][1], PROFILE[row + 1][0], CIRCLE[i][1] * PROFILE[row + 1][1]);
            }
         }

         quad(t, -0.13, 0.17, -0.146, 0.13, 0.35, -0.146, 0.88F, 0.79F, 0.53F);
         if (cloth) {
            quad(t, -0.074, 0.61, -0.07, 0.074, 0.705, 0.07, 0.85F, 0.83F, 0.73F);
            quad(t, 0.05, 0.57, -0.085, 0.15, 0.69, -0.075, 0.77F, 0.75F, 0.64F);
         } else {
            quad(t, -0.069, 0.625, -0.069, 0.069, 0.66, 0.069, 0.44F, 0.27F, 0.12F);
         }

         t.draw();
         if (lit) {
            GL11.glDisable(2896);
            t.startDrawing(4);
            t.setNormal(0.0F, 0.0F, -1.0F);
            flame(t, 0.12, 0.69, 0.055, 0.99F, 0.4F, 0.035F);
            flame(t, 0.12, 0.71, 0.029, 1.0F, 0.86F, 0.22F);
            t.draw();
         }
      } finally {
         GL11.glPopAttrib();
      }
   }

   private static void quad(Tessellator t, double x1, double y1, double z1, double x2, double y2, double z2, float r, float g, float b) {
      t.setColorOpaque_F(r, g, b);
      t.setNormal(0.0F, 0.0F, -1.0F);
      t.addVertex(x1, y1, z1);
      t.addVertex(x2, y1, z1);
      t.addVertex(x2, y2, z2);
      t.addVertex(x1, y2, z2);
   }

   private static void flame(Tessellator t, double x, double y, double width, float r, float g, float b) {
      t.setColorOpaque_F(r, g, b);
      t.addVertex(x - width, y, -0.076);
      t.addVertex(x + width, y, -0.076);
      t.addVertex(x + 0.015, y + width * 3.8, -0.076);
      t.addVertex(x, y, -0.076 - width);
      t.addVertex(x, y, -0.076 + width);
      t.addVertex(x + 0.015, y + width * 3.8, -0.076);
   }

   static {
      for (int i = 0; i < CIRCLE.length; i++) {
         double angle = i * Math.PI / 6.0;
         CIRCLE[i][0] = (float)Math.cos(angle);
         CIRCLE[i][1] = (float)Math.sin(angle);
      }
   }
}
