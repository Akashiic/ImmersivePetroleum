package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.tile.TileEntitySeismicSurvey;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class TileRenderSeismicSurvey extends TileEntitySpecialRenderer {
   private static final double[][] BASE = base();
   private static final double[][] BARREL = barrel();

   public void renderTileEntityAt(TileEntity raw, double x, double y, double z, float partial) {
      if (raw instanceof TileEntitySeismicSurvey) {
         TileEntitySeismicSurvey tile = (TileEntitySeismicSurvey)raw;
         if (tile.isMaster()) {
            GL11.glPushMatrix();

            try {
               this.bindTexture(TextureMap.locationBlocksTexture);
               GL11.glTranslated(x + 0.5, y, z + 0.5);
               int light = tile.getWorldObj().getLightBrightnessForSkyBlocks(tile.xCoord, tile.yCoord + 1, tile.zCoord, 0);
               drawModel(Math.max(0.0F, tile.getRecoil() - partial), light);
            } finally {
               GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
               GL11.glPopMatrix();
            }
         }
      }
   }

   private static final net.minecraft.util.ResourceLocation TEXTURE = flaxbeard.immersivepetroleum.client.render.obj.IPObjRender.texture("block/obj/seismic_survey_tool.png");

   /** Draws the original seismic survey tool model; origin is the bottom centre of the lower block. */
   public static void drawModel(float recoil, int light) {
      boolean cull = GL11.glIsEnabled(2884);
      GL11.glPushMatrix();

      try {
         GL11.glDisable(2884);
         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
         flaxbeard.immersivepetroleum.client.render.obj.IPObjRender.renderBlockModel("block/seismic_survey_tool.obj", TEXTURE, -0.5, 0.0, -0.5, 0);
         GL11.glTranslated(0.0, -0.14 * Math.sin(recoil / 10.0 * Math.PI), 0.0);
         flaxbeard.immersivepetroleum.client.render.obj.IPObjRender.renderBlockModel("block/seismic_survey_tool_barrel.obj", TEXTURE, -0.5, 0.0, -0.5, 0);
         flaxbeard.immersivepetroleum.client.render.obj.IPObjRender.bind(TextureMap.locationBlocksTexture);
      } finally {
         if (cull) {
            GL11.glEnable(2884);
         } else {
            GL11.glDisable(2884);
         }

         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
         GL11.glPopMatrix();
      }
   }

   private static void draw(double[][] mesh, int light, IIcon icon, float shade) {
      Tessellator t = Tessellator.instance;
      t.startDrawingQuads();
      t.setBrightness(light);
      t.setColorOpaque_F(shade, shade, shade);

      for (double[] q : mesh) {
         t.setNormal((float)q[12], (float)q[13], (float)q[14]);

         for (int i = 0; i < 4; i++) {
            t.addVertexWithUV(
               q[i * 3],
               q[i * 3 + 1],
               q[i * 3 + 2],
               i != 0 && i != 3 ? icon.getMaxU() : icon.getMinU(),
               i < 2 ? icon.getMinV() : icon.getMaxV()
            );
         }
      }

      t.draw();
   }

   private static double[][] base() {
      List<double[]> mesh = new ArrayList<>();
      box(mesh, -0.47, 0.03, -0.47, 0.47, 0.16, 0.47);
      box(mesh, -0.38, 0.16, -0.38, 0.38, 0.26, 0.38);
      box(mesh, -0.26, 0.26, -0.26, 0.26, 0.62, 0.26);
      box(mesh, -0.46, 0.22, -0.18, -0.27, 0.71, 0.18);
      box(mesh, 0.27, 0.22, -0.18, 0.46, 0.71, 0.18);
      box(mesh, -0.37, 0.7, -0.17, -0.3, 1.17, 0.17);
      box(mesh, 0.3, 0.7, -0.17, 0.37, 1.17, 0.17);
      box(mesh, -0.4, 1.17, -0.18, 0.4, 1.25, 0.18);
      box(mesh, -0.34, 0.75, 0.18, -0.14, 1.04, 0.35);
      return mesh.toArray(new double[mesh.size()][]);
   }

   private static double[][] barrel() {
      List<double[]> mesh = new ArrayList<>();
      cylinder(mesh, 0.21, 0.42, 0.81);
      cylinder(mesh, 0.14, 0.81, 2.7);
      cylinder(mesh, 0.18, 2.63, 2.78);
      cylinder(mesh, 0.18, 1.1, 1.2);
      return mesh.toArray(new double[mesh.size()][]);
   }

   private static void cylinder(List<double[]> out, double radius, double bottom, double top) {
      for (int i = 0; i < 24; i++) {
         double a = i * Math.PI / 12.0;
         double b = (i + 1) * Math.PI / 12.0;
         double ax = radius * Math.cos(a);
         double az = radius * Math.sin(a);
         double bx = radius * Math.cos(b);
         double bz = radius * Math.sin(b);
         quad(out, new double[]{ax, bottom, az, ax, top, az, bx, top, bz, bx, bottom, bz});
         quad(out, new double[]{0.0, top, 0.0, bx, top, bz, ax, top, az, 0.0, top, 0.0});
         quad(out, new double[]{0.0, bottom, 0.0, ax, bottom, az, bx, bottom, bz, 0.0, bottom, 0.0});
      }
   }

   private static void box(List<double[]> out, double x0, double y0, double z0, double x1, double y1, double z1) {
      double[][] c = new double[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
      int[][] faces = new int[][]{{0, 3, 2, 1}, {4, 5, 6, 7}, {0, 4, 7, 3}, {1, 2, 6, 5}, {0, 1, 5, 4}, {3, 7, 6, 2}};

      for (int[] face : faces) {
         double[] q = new double[12];

         for (int i = 0; i < 4; i++) {
            System.arraycopy(c[face[i]], 0, q, i * 3, 3);
         }

         quad(out, q);
      }
   }

   private static void quad(List<double[]> out, double[] vertices) {
      double ax = vertices[3] - vertices[0];
      double ay = vertices[4] - vertices[1];
      double az = vertices[5] - vertices[2];
      double bx = vertices[6] - vertices[0];
      double by = vertices[7] - vertices[1];
      double bz = vertices[8] - vertices[2];
      double nx = ay * bz - az * by;
      double ny = az * bx - ax * bz;
      double nz = ax * by - ay * bx;
      double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
      double[] q = new double[15];
      System.arraycopy(vertices, 0, q, 0, 12);
      q[12] = nx / length;
      q[13] = ny / length;
      q[14] = nz / length;
      out.add(q);
   }
}
