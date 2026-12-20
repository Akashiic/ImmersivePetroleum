package flaxbeard.immersivepetroleum.client.projector;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.IItemRenderer.ItemRendererHelper;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class ProjectorItemRenderer implements IItemRenderer {
   private static final double[][] BOXES = new double[][]{
      {-0.36, 0.1, -0.23, 0.36, 0.52, 0.28, 0.42, 0.27, 0.14},
      {-0.39, 0.1, -0.26, -0.3, 0.55, 0.31, 0.23, 0.29, 0.31},
      {0.3, 0.1, -0.26, 0.39, 0.55, 0.31, 0.23, 0.29, 0.31},
      {-0.3, 0.1, -0.25, 0.3, 0.18, -0.19, 0.58, 0.6, 0.54},
      {-0.24, 0.02, -0.18, -0.16, 0.11, 0.2, 0.15, 0.18, 0.19},
      {0.16, 0.02, -0.18, 0.24, 0.11, 0.2, 0.15, 0.18, 0.19},
      {-0.17, 0.25, -0.37, 0.17, 0.49, -0.22, 0.55, 0.4, 0.18},
      {-0.12, 0.29, -0.4, 0.12, 0.45, -0.37, 0.28, 0.6, 0.68},
      {0.18, 0.53, -0.04, 0.26, 0.58, 0.06, 0.55, 0.57, 0.53}
   };
   private static final int[][] FACES = new int[][]{{0, 3, 2, 1}, {4, 5, 6, 7}, {0, 4, 7, 3}, {1, 2, 6, 5}, {0, 1, 5, 4}, {3, 7, 6, 2}};
   private static final int[][] NORMALS = new int[][]{{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}};
   private static final double[][] VERTICES = vertices();

   public boolean handleRenderType(ItemStack item, ItemRenderType type) {
      return type != ItemRenderType.FIRST_PERSON_MAP;
   }

   public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper) {
      return true;
   }

   public void renderItem(ItemRenderType type, ItemStack item, Object... data) {
      GL11.glPushAttrib(270337);
      GL11.glPushMatrix();

      try {
         Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
         GL11.glTranslated(0.5, 0.13, 0.5);
         GL11.glDisable(2884);
         Tessellator t = Tessellator.instance;
         IIcon icon = Blocks.iron_block.getIcon(0, 0);
         t.startDrawingQuads();
         t.setBrightness(15728880);

         for (double[] face : VERTICES) {
            t.setColorOpaque_F((float)face[15], (float)face[16], (float)face[17]);
            t.setNormal((float)face[12], (float)face[13], (float)face[14]);

            for (int i = 0; i < 4; i++) {
               t.addVertexWithUV(
                  face[i * 3],
                  face[i * 3 + 1],
                  face[i * 3 + 2],
                  i != 0 && i != 3 ? icon.getMaxU() : icon.getMinU(),
                  i < 2 ? icon.getMinV() : icon.getMaxV()
               );
            }
         }

         t.draw();
      } finally {
         GL11.glPopMatrix();
         GL11.glPopAttrib();
      }
   }

   private static double[][] vertices() {
      double[][] out = new double[BOXES.length * 6][];
      int next = 0;

      for (double[] box : BOXES) {
         double[][] points = new double[][]{
            {box[0], box[1], box[2]},
            {box[3], box[1], box[2]},
            {box[3], box[4], box[2]},
            {box[0], box[4], box[2]},
            {box[0], box[1], box[5]},
            {box[3], box[1], box[5]},
            {box[3], box[4], box[5]},
            {box[0], box[4], box[5]}
         };

         for (int f = 0; f < 6; f++) {
            double[] face = new double[18];

            for (int i = 0; i < 4; i++) {
               System.arraycopy(points[FACES[f][i]], 0, face, i * 3, 3);
            }

            face[12] = NORMALS[f][0];
            face[13] = NORMALS[f][1];
            face[14] = NORMALS[f][2];
            face[15] = box[6];
            face[16] = box[7];
            face[17] = box[8];
            out[next++] = face;
         }
      }

      return out;
   }
}
