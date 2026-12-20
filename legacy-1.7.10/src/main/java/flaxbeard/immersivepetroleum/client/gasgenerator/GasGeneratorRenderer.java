package flaxbeard.immersivepetroleum.client.gasgenerator;

import blusunrize.immersiveengineering.client.render.TileRenderImmersiveConnectable;
import blusunrize.immersiveengineering.common.util.chickenbones.Matrix4;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.gasgenerator.TileEntityGasGenerator;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class GasGeneratorRenderer extends TileRenderImmersiveConnectable {
   private static final double[][] MESH = mesh();

   public void renderStatic(TileEntity tile, Tessellator tessellator, Matrix4 translation, Matrix4 rotation) {
   }

   public void renderDynamic(TileEntity raw, double x, double y, double z, float partial) {
      super.renderDynamic(raw, x, y, z, partial);
      if (raw instanceof TileEntityGasGenerator) {
         TileEntityGasGenerator tile = (TileEntityGasGenerator)raw;
         GL11.glPushAttrib(8193);
         GL11.glPushMatrix();

         try {
            this.bindTexture(TextureMap.locationBlocksTexture);
            GL11.glTranslated(x + 0.5, y, z + 0.5);
            ForgeDirection facing = tile.getFacing();
            GL11.glRotatef(
               facing == ForgeDirection.EAST ? -90.0F : (facing == ForgeDirection.SOUTH ? 180.0F : (facing == ForgeDirection.WEST ? 90.0F : 0.0F)),
               0.0F,
               1.0F,
               0.0F
            );
            draw(tile.isActive(), tile.getWorldObj().getLightBrightnessForSkyBlocks(tile.xCoord, tile.yCoord, tile.zCoord, 0));
         } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
         }
      }
   }

   public static void draw(boolean active, int brightness) {
      GL11.glDisable(2884);
      IIcon icon = Blocks.iron_block.getIcon(0, 0);
      Tessellator t = Tessellator.instance;
      t.startDrawingQuads();
      t.setBrightness(brightness);

      for (double[] face : MESH) {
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
      t.startDrawingQuads();
      t.setBrightness(active ? 15728880 : brightness);
      t.setColorOpaque_F(active ? 0.25F : 0.35F, active ? 1.0F : 0.15F, 0.15F);
      t.setNormal(0.0F, 0.0F, -1.0F);
      t.addVertexWithUV(0.19, 0.63, -0.456, icon.getMinU(), icon.getMinV());
      t.addVertexWithUV(0.19, 0.69, -0.456, icon.getMinU(), icon.getMaxV());
      t.addVertexWithUV(0.26, 0.69, -0.456, icon.getMaxU(), icon.getMaxV());
      t.addVertexWithUV(0.26, 0.63, -0.456, icon.getMaxU(), icon.getMinV());
      t.draw();
   }

   private static double[][] mesh() {
      List<double[]> out = new ArrayList<>();
      box(out, -0.44, 0.04, -0.44, 0.44, 0.12, 0.44, 0.2, 0.23, 0.24);

      for (double x : new double[]{-0.44, 0.38}) {
         box(out, x, 0.12, -0.4, x + 0.06, 0.89, -0.34, 0.32, 0.35, 0.36);
         box(out, x, 0.12, 0.34, x + 0.06, 0.89, 0.4, 0.32, 0.35, 0.36);
         box(out, x, 0.85, -0.4, x + 0.06, 0.93, 0.4, 0.32, 0.35, 0.36);
      }

      box(out, -0.33, 0.63, -0.28, 0.33, 0.82, 0.3, 0.72, 0.24, 0.13);
      box(out, -0.08, 0.82, -0.06, 0.08, 0.86, 0.1, 0.18, 0.19, 0.2);
      box(out, -0.27, 0.18, -0.3, 0.08, 0.59, 0.28, 0.45, 0.46, 0.43);

      for (int i = 0; i < 7; i++) {
         box(out, -0.31, 0.23 + i * 0.047, -0.31, 0.12, 0.249 + i * 0.047, 0.3, 0.22, 0.24, 0.25);
      }

      box(out, 0.1, 0.19, -0.3, 0.34, 0.59, 0.26, 0.78, 0.62, 0.26);
      box(out, -0.32, 0.28, 0.3, -0.22, 0.48, 0.46, 0.18, 0.19, 0.2);
      box(out, 0.09, 0.4, -0.45, 0.34, 0.72, -0.32, 0.24, 0.27, 0.28);
      box(out, -0.07, 0.41, -0.5, 0.07, 0.57, -0.34, 0.48, 0.32, 0.16);
      return out.toArray(new double[out.size()][]);
   }

   private static void box(List<double[]> out, double x0, double y0, double z0, double x1, double y1, double z1, double r, double g, double b) {
      double[][] v = new double[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
      int[][] faces = new int[][]{{0, 3, 2, 1}, {4, 5, 6, 7}, {0, 4, 7, 3}, {1, 2, 6, 5}, {0, 1, 5, 4}, {3, 7, 6, 2}};
      int[][] normals = new int[][]{{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, -1, 0}, {0, 1, 0}};

      for (int f = 0; f < 6; f++) {
         double[] q = new double[18];

         for (int i = 0; i < 4; i++) {
            System.arraycopy(v[faces[f][i]], 0, q, i * 3, 3);
         }

         q[12] = normals[f][0];
         q[13] = normals[f][1];
         q[14] = normals[f][2];
         q[15] = r;
         q[16] = g;
         q[17] = b;
         out.add(q);
      }
   }
}
