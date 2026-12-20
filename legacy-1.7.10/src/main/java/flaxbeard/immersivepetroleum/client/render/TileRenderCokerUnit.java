package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerMaterials;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityCokerUnit;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class TileRenderCokerUnit extends TileEntitySpecialRenderer {
   private static final TileRenderCokerUnit.Mesh STATIC = buildStatic();
   private static final TileRenderCokerUnit.Mesh GATE = buildGate();

   public static int getQuadCount() {
      return STATIC.quads.length + 2 * GATE.quads.length;
   }

   public void renderTileEntityAt(TileEntity raw, double x, double y, double z, float partialTicks) {
      if (raw instanceof TileEntityCokerUnit) {
         TileEntityCokerUnit tile = (TileEntityCokerUnit)raw;
         if (tile.isFormed() && tile.isMasterPart() && tile.getWorldObj() != null) {
            boolean cull = GL11.glIsEnabled(2884);
            GL11.glPushMatrix();

            try {
               this.bindTexture(TextureMap.locationBlocksTexture);
               GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
               GL11.glDisable(2884);
               GL11.glTranslated(x + 0.5, y, z + 0.5);
               ForgeDirection facing = tile.getFacing();
               float angle = facing == ForgeDirection.EAST
                  ? -90.0F
                  : (facing == ForgeDirection.SOUTH ? 180.0F : (facing == ForgeDirection.WEST ? 90.0F : 0.0F));
               GL11.glRotatef(angle, 0.0F, 1.0F, 0.0F);
               if (tile.isMirrored()) {
                  GL11.glScalef(-1.0F, 1.0F, 1.0F);
               }

               int brightness = tile.getWorldObj().getLightBrightnessForSkyBlocks(tile.xCoord, tile.yCoord + 22, tile.zCoord, 0);
               STATIC.draw(brightness);

               for (int chamber = 0; chamber < 2; chamber++) {
                  GL11.glPushMatrix();

                  try {
                     GL11.glTranslated(chamber == 0 ? -2.0 : 2.0, 0.0, tile.getChamberPhase(chamber) == 4 ? -0.6 : 0.0);
                     GATE.draw(brightness);
                  } finally {
                     GL11.glPopMatrix();
                  }
               }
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
      }
   }

   private static TileRenderCokerUnit.Mesh buildStatic() {
      TileRenderCokerUnit.Builder b = new TileRenderCokerUnit.Builder();
      CokerStructure.Component steel = CokerStructure.Component.STEEL_SCAFFOLDING;
      CokerStructure.Component sheet = CokerStructure.Component.IRON_SHEETMETAL;
      CokerStructure.Component heavy = CokerStructure.Component.HEAVY_ENGINEERING;
      b.box(-4.45, 0.0, -2.45, 4.45, 0.25, 2.45, CokerStructure.Component.CONCRETE_TILE);
      b.box(-1.35, 0.25, 1.4, 1.35, 1.5, 2.4, heavy);
      b.box(-1.0, 0.3, 1.9, 1.0, 1.8, 2.45, CokerStructure.Component.LIGHT_ENGINEERING);

      for (int side : new int[]{-1, 1}) {
         double cx = side * 2.0;

         for (double x : new double[]{cx - 1.25, cx + 1.25}) {
            for (double z : new double[]{-1.25, 1.25}) {
               b.box(x - 0.12, 0.25, z - 0.12, x + 0.12, 3.8, z + 0.12, steel);
            }
         }

         cylinder(b, cx, 0.0, 2.9, 12.5, 1.4, sheet);
         taper(b, cx, 0.0, 1.7, 2.9, 0.32, 1.4, heavy);
         taper(b, cx, 0.0, 12.5, 13.5, 1.4, 0.45, sheet);
         cylinder(b, cx, 0.0, 13.5, 14.0, 0.45, heavy);

         for (int band = 0; band < 6; band++) {
            cylinder(b, cx, 0.0, 3.5 + band * 1.55, 3.59 + band * 1.55, 1.43, steel);
         }

         b.box(cx - 0.12, 14.0, -0.12, cx + 0.12, 22.8, 0.12, CokerStructure.Component.FLUID_PIPE);
         b.box(cx - 1.25, 13.75, -1.55, cx + 1.25, 13.93, 1.55, CokerStructure.Component.STEEL_GRATING_SLAB_TOP);
      }

      for (int side : new int[]{-1, 1}) {
         for (double z : new double[]{-1.8, 1.8}) {
            b.box(side * 4.05 - 0.12, 0.25, z - 0.12, side * 4.05 + 0.12, 22.8, z + 0.12, steel);

            for (int level = 0; level < 7; level++) {
               double yy = 1.5 + level * 3;
               b.beam(side * 4.05, yy, -1.8, side * 4.05, yy + 3.0, 1.8, 0.07, steel);
               b.beam(side * 4.05, yy, 1.8, side * 4.05, yy + 3.0, -1.8, 0.07, steel);
            }
         }
      }

      for (int level = 0; level < 4; level++) {
         double yy = 1.4 + level * 4.15;
         b.box(-4.25, yy, 1.55, 4.25, yy + 0.15, 2.3, CokerStructure.Component.STEEL_GRATING_SLAB_TOP);
         b.box(-4.25, yy + 1.0, 2.21, 4.25, yy + 1.06, 2.28, CokerStructure.Component.STEEL_FENCE);

         for (int post = 0; post < 9; post++) {
            b.box(post - 4.05, yy, 2.21, post - 3.99, yy + 1.06, 2.28, CokerStructure.Component.STEEL_FENCE);
         }
      }

      b.box(-4.25, 22.5, -2.1, 4.25, 22.8, 2.1, steel);
      b.box(-2.6, 22.8, -0.65, -1.4, 23.0, 0.65, heavy);
      b.box(1.4, 22.8, -0.65, 2.6, 23.0, 0.65, heavy);
      b.box(-4.15, 0.3, -0.65, -4.05, 22.8, -0.57, steel);
      b.box(-4.15, 0.3, 0.57, -4.05, 22.8, 0.65, steel);

      for (int rung = 0; rung < 70; rung++) {
         double yy = 0.45 + rung * 0.32;
         b.box(-4.19, yy, -0.65, -4.01, yy + 0.06, 0.65, steel);
      }

      b.box(-2.2, 0.4, 1.4, -1.8, 0.75, 2.5, CokerStructure.Component.FLUID_PIPE);
      b.box(0.8, 0.4, 1.4, 1.2, 0.75, 2.5, CokerStructure.Component.FLUID_PIPE);
      b.box(1.55, 1.1, 1.6, 3.4, 1.8, 2.5, CokerStructure.Component.LIGHT_ENGINEERING);
      return b.build();
   }

   private static void cylinder(TileRenderCokerUnit.Builder b, double x, double z, double bottom, double top, double radius, CokerStructure.Component c) {
      taper(b, x, z, bottom, top, radius, radius, c);
   }

   private static void taper(TileRenderCokerUnit.Builder b, double x, double z, double bottom, double top, double r0, double r1, CokerStructure.Component c) {
      for (int i = 0; i < 24; i++) {
         double a = i * Math.PI * 2.0 / 24.0;
         double aa = (i + 1) * Math.PI * 2.0 / 24.0;
         b.quads
            .add(
               new TileRenderCokerUnit.Quad(
                  new double[]{
                     x + Math.cos(a) * r0,
                     bottom,
                     z + Math.sin(a) * r0,
                     x + Math.cos(aa) * r0,
                     bottom,
                     z + Math.sin(aa) * r0,
                     x + Math.cos(aa) * r1,
                     top,
                     z + Math.sin(aa) * r1,
                     x + Math.cos(a) * r1,
                     top,
                     z + Math.sin(a) * r1
                  },
                  c
               )
            );
      }
   }

   private static TileRenderCokerUnit.Mesh buildGate() {
      TileRenderCokerUnit.Builder b = new TileRenderCokerUnit.Builder();
      b.box(-0.48, 1.48, -0.48, 0.48, 1.66, 0.48, CokerStructure.Component.HEAVY_ENGINEERING);
      return b.build();
   }

   private static final class Builder {
      final List<TileRenderCokerUnit.Quad> quads = new ArrayList<>();

      private Builder() {
      }

      TileRenderCokerUnit.Mesh build() {
         return new TileRenderCokerUnit.Mesh(this.quads);
      }

      void box(double x0, double y0, double z0, double x1, double y1, double z1, CokerStructure.Component material) {
         this.corners(new double[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}}, material);
      }

      void beam(double x0, double y0, double z0, double x1, double y1, double z1, double radius, CokerStructure.Component material) {
         double dx = x1 - x0;
         double dy = y1 - y0;
         double dz = z1 - z0;
         double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
         double vx = -dz;
         double vy = 0.0;
         double vz = dx;
         double vl = Math.sqrt(vx * vx + dx * dx);
         if (vl < 1.0E-9) {
            vx = 1.0;
            vz = 0.0;
            vl = 1.0;
         }

         vx = vx / vl * radius;
         vz = vz / vl * radius;
         double wx = (dy * vz - dz * vy) / length;
         double wy = (dz * vx - dx * vz) / length;
         double wz = (dx * vy - dy * vx) / length;
         this.corners(
            new double[][]{
               {x0 - vx - wx, y0 - vy - wy, z0 - vz - wz},
               {x0 + vx - wx, y0 + vy - wy, z0 + vz - wz},
               {x1 + vx - wx, y1 + vy - wy, z1 + vz - wz},
               {x1 - vx - wx, y1 - vy - wy, z1 - vz - wz},
               {x0 - vx + wx, y0 - vy + wy, z0 - vz + wz},
               {x0 + vx + wx, y0 + vy + wy, z0 + vz + wz},
               {x1 + vx + wx, y1 + vy + wy, z1 + vz + wz},
               {x1 - vx + wx, y1 - vy + wy, z1 - vz + wz}
            },
            material
         );
      }

      void corners(double[][] c, CokerStructure.Component material) {
         int[][] faces = new int[][]{{0, 3, 2, 1}, {4, 5, 6, 7}, {0, 4, 7, 3}, {1, 2, 6, 5}, {0, 1, 5, 4}, {3, 7, 6, 2}};

         for (int[] face : faces) {
            double[] xyz = new double[12];

            for (int v = 0; v < 4; v++) {
               System.arraycopy(c[face[v]], 0, xyz, v * 3, 3);
            }

            this.quads.add(new TileRenderCokerUnit.Quad(xyz, material));
         }
      }
   }

   private static final class Mesh {
      private final TileRenderCokerUnit.Quad[] quads;

      Mesh(List<TileRenderCokerUnit.Quad> quads) {
         this.quads = quads.toArray(new TileRenderCokerUnit.Quad[quads.size()]);
      }

      void draw(int brightness) {
         Tessellator tess = Tessellator.instance;
         tess.startDrawingQuads();
         tess.setBrightness(brightness);
         tess.setColorOpaque_F(1.0F, 1.0F, 1.0F);

         for (TileRenderCokerUnit.Quad quad : this.quads) {
            IIcon icon = CokerMaterials.getBlock(quad.material).getIcon(0, CokerMaterials.getWorldMeta(quad.material));
            if (icon == null) {
               icon = Blocks.iron_block.getIcon(0, 0);
            }

            tess.setNormal(quad.nx, quad.ny, quad.nz);

            for (int v = 0; v < 4; v++) {
               int index = v * 3;
               tess.addVertexWithUV(
                  quad.xyz[index],
                  quad.xyz[index + 1],
                  quad.xyz[index + 2],
                  v != 0 && v != 3 ? icon.getMaxU() : icon.getMinU(),
                  v < 2 ? icon.getMinV() : icon.getMaxV()
               );
            }
         }

         tess.draw();
      }
   }

   private static final class Quad {
      final double[] xyz;
      final float nx;
      final float ny;
      final float nz;
      final CokerStructure.Component material;

      Quad(double[] xyz, CokerStructure.Component material) {
         this.xyz = xyz;
         this.material = material;
         double ax = xyz[3] - xyz[0];
         double ay = xyz[4] - xyz[1];
         double az = xyz[5] - xyz[2];
         double bx = xyz[6] - xyz[0];
         double by = xyz[7] - xyz[1];
         double bz = xyz[8] - xyz[2];
         double x = ay * bz - az * by;
         double y = az * bx - ax * bz;
         double z = ax * by - ay * bx;
         double length = Math.sqrt(x * x + y * y + z * z);
         if (length <= 0.0) {
            throw new IllegalArgumentException("degenerate quad");
         } else {
            this.nx = (float)(x / length);
            this.ny = (float)(y / length);
            this.nz = (float)(z / length);
         }
      }
   }
}
