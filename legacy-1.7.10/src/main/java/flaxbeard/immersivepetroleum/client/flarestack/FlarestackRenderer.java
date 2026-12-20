package flaxbeard.immersivepetroleum.client.flarestack;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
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
public final class FlarestackRenderer extends TileEntitySpecialRenderer {
   private static final double[][] MESH = build();

   public void renderTileEntityAt(TileEntity tile, double x, double y, double z, float partial) {
      GL11.glPushAttrib(8193);
      GL11.glPushMatrix();

      try {
         this.bindTexture(TextureMap.locationBlocksTexture);
         GL11.glTranslated(x + 0.5, y, z + 0.5);
         draw(tile.getWorldObj().getLightBrightnessForSkyBlocks(tile.xCoord, tile.yCoord, tile.zCoord, 0));
      } finally {
         GL11.glPopMatrix();
         GL11.glPopAttrib();
      }
   }

   public static int getQuadCount() {
      return MESH.length;
   }

   public static void draw(int brightness) {
      GL11.glDisable(2884);
      IIcon icon = Blocks.iron_block.getIcon(0, 0);
      Tessellator t = Tessellator.instance;
      t.startDrawingQuads();
      t.setBrightness(brightness);

      for (double[] q : MESH) {
         t.setNormal((float)q[12], (float)q[13], (float)q[14]);
         t.setColorOpaque_F((float)q[15], (float)q[16], (float)q[17]);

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

   private static double[][] build() {
      List<double[]> q = new ArrayList<>();
      tube(q, 0.36, 0.34, 0.0, 0.15, 0.26, 0.29, 0.3);
      tube(q, 0.17, 0.17, 0.15, 0.72, 0.31, 0.34, 0.35);
      tube(q, 0.43, 0.43, 0.51, 0.64, 0.19, 0.22, 0.23);
      tube(q, 0.37, 0.37, 0.64, 1.25, 0.39, 0.41, 0.4);
      tube(q, 0.37, 0.43, 1.25, 1.375, 0.25, 0.27, 0.26);
      tube(q, 0.43, 0.43, 1.375, 1.5, 0.2, 0.22, 0.21);
      tube(q, 0.37, 0.37, 1.5, 1.72, 0.28, 0.3, 0.29);
      tube(q, 0.31, 0.31, 1.5, 1.72, 0.12, 0.13, 0.12);
      ring(q, 0.31, 0.37, 1.72, 0.49, 0.41, 0.3);
      ring(q, 0.0, 0.31, 1.5, 0.1, 0.1, 0.09);
      ring(q, 0.17, 0.43, 0.64, 0.27, 0.3, 0.3);

      for (int i = 0; i < 4; i++) {
         double angle = i * Math.PI / 2.0 + 0.785398;
         double x = Math.cos(angle) * 0.3;
         double z = Math.sin(angle) * 0.3;
         box(q, x - 0.035, 0.13, z - 0.035, x + 0.035, 0.75, z + 0.035, 0.44, 0.46, 0.43);
      }

      box(q, 0.18, 0.23, -0.4, 0.29, 0.48, -0.28, 0.53, 0.28, 0.12);
      box(q, 0.21, 0.44, -0.32, 0.25, 1.62, -0.28, 0.63, 0.47, 0.22);
      box(q, -0.16, 1.53, -0.02, 0.16, 1.58, 0.02, 0.23, 0.25, 0.24);
      box(q, -0.02, 1.53, -0.16, 0.02, 1.58, 0.16, 0.23, 0.25, 0.24);
      return q.toArray(new double[q.size()][]);
   }

   private static void tube(List<double[]> q, double lower, double upper, double y0, double y1, double r, double g, double b) {
      for (int i = 0; i < 12; i++) {
         double a = i * Math.PI / 6.0;
         double c = (i + 1) * Math.PI / 6.0;
         face(
            q,
            new double[]{
               Math.cos(a) * lower,
               y0,
               Math.sin(a) * lower,
               Math.cos(c) * lower,
               y0,
               Math.sin(c) * lower,
               Math.cos(c) * upper,
               y1,
               Math.sin(c) * upper,
               Math.cos(a) * upper,
               y1,
               Math.sin(a) * upper
            },
            Math.cos((a + c) / 2.0),
            0.0,
            Math.sin((a + c) / 2.0),
            r,
            g,
            b
         );
      }
   }

   private static void ring(List<double[]> q, double inside, double outside, double y, double r, double g, double b) {
      for (int i = 0; i < 12; i++) {
         double a = i * Math.PI / 6.0;
         double c = (i + 1) * Math.PI / 6.0;
         face(
            q,
            new double[]{
               Math.cos(a) * inside,
               y,
               Math.sin(a) * inside,
               Math.cos(a) * outside,
               y,
               Math.sin(a) * outside,
               Math.cos(c) * outside,
               y,
               Math.sin(c) * outside,
               Math.cos(c) * inside,
               y,
               Math.sin(c) * inside
            },
            0.0,
            1.0,
            0.0,
            r,
            g,
            b
         );
      }
   }

   private static void box(List<double[]> q, double x0, double y0, double z0, double x1, double y1, double z1, double r, double g, double b) {
      double[][] v = new double[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
      int[][] f = new int[][]{{0, 3, 2, 1}, {4, 5, 6, 7}, {0, 4, 7, 3}, {1, 2, 6, 5}, {0, 1, 5, 4}, {3, 7, 6, 2}};
      int[][] n = new int[][]{{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}};

      for (int j = 0; j < 6; j++) {
         double[] vertices = new double[12];

         for (int i = 0; i < 4; i++) {
            System.arraycopy(v[f[j][i]], 0, vertices, i * 3, 3);
         }

         face(q, vertices, n[j][0], n[j][1], n[j][2], r, g, b);
      }
   }

   private static void face(List<double[]> q, double[] vertices, double nx, double ny, double nz, double r, double g, double b) {
      double[] row = new double[18];
      System.arraycopy(vertices, 0, row, 0, 12);
      row[12] = nx;
      row[13] = ny;
      row[14] = nz;
      row[15] = r;
      row[16] = g;
      row[17] = b;
      q.add(row);
   }
}
