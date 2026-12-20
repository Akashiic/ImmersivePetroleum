package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickMaterials;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDerrick;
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
public final class TileRenderDerrick extends TileEntitySpecialRenderer {
   private static final TileRenderDerrick.Mesh STATIC = buildStatic();
   private static final TileRenderDerrick.Mesh CARRIAGE = buildCarriage();

   public static int getQuadCount() {
      return STATIC.quads.length + CARRIAGE.quads.length;
   }

   public void renderTileEntityAt(TileEntity raw, double x, double y, double z, float partialTicks) {
      if (raw instanceof TileEntityDerrick) {
         TileEntityDerrick tile = (TileEntityDerrick)raw;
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

               int brightness = tile.getWorldObj().getLightBrightnessForSkyBlocks(tile.xCoord, tile.yCoord + 7, tile.zCoord, 0);
               STATIC.draw(brightness);
               double phase = (tile.rotation + (tile.isActive() ? partialTicks * 10.0 : 0.0)) / 2160.0;
               double travel = 0.7 * (1.0 - Math.cos(phase * Math.PI * 2.0));
               GL11.glTranslated(0.0, travel, 0.0);
               CARRIAGE.draw(brightness);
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

   private static TileRenderDerrick.Mesh buildStatic() {
      TileRenderDerrick.Builder b = new TileRenderDerrick.Builder();
      DerrickStructure.Component steel = DerrickStructure.Component.STEEL_SCAFFOLDING;
      DerrickStructure.Component heavy = DerrickStructure.Component.HEAVY_ENGINEERING;
      DerrickStructure.Component pipe = DerrickStructure.Component.FLUID_PIPE;
      b.box(-2.45, 0.06, -2.45, 2.45, 0.26, -2.2, steel);
      b.box(-2.45, 0.06, 2.2, 2.45, 0.26, 2.45, steel);
      b.box(-2.45, 0.06, -2.2, -2.2, 0.26, 2.2, steel);
      b.box(2.2, 0.06, -2.2, 2.45, 0.26, 2.2, steel);
      b.box(-1.65, 0.26, -1.6, 1.65, 0.38, 1.6, DerrickStructure.Component.STEEL_GRATING_SLAB_TOP);
      b.box(-1.4, 0.26, -2.35, 1.4, 1.3, -1.68, heavy);
      b.box(-1.1, 1.3, -2.3, 1.1, 1.55, -1.75, DerrickStructure.Component.LIGHT_ENGINEERING);
      b.box(-0.18, 1.55, -2.18, 0.18, 2.0, -1.82, DerrickStructure.Component.LIGHT_ENGINEERING);
      b.box(-2.32, 0.4, -1.38, -1.66, 1.66, -0.72, DerrickStructure.Component.REDSTONE_ENGINEERING);
      b.box(1.55, 0.36, -0.14, 2.5, 0.67, 0.14, pipe);
      b.box(-0.16, 0.36, 1.34, 0.16, 0.67, 2.5, pipe);
      b.box(-0.48, 0.35, -0.48, 0.48, 0.86, 0.48, heavy);
      b.box(-0.105, 0.86, -0.105, 0.105, 7.65, 0.105, pipe);

      for (int sx : new int[]{-1, 1}) {
         for (int sz : new int[]{-1, 1}) {
            b.box(sx * 1.35 - 0.24, 0.27, sz * 1.35 - 0.24, sx * 1.35 + 0.24, 0.7, sz * 1.35 + 0.24, heavy);
            b.beam(sx * 1.35, 0.55, sz * 1.35, sx * 0.43, 7.75, sz * 0.43, 0.15, steel);
         }
      }

      for (int level = 0; level < 5; level++) {
         double y0 = 1.0 + level * 1.3;
         double y1 = y0 + 1.3;
         double r0 = 1.35 - (y0 - 0.55) / 7.2 * 0.92;
         double r1 = 1.35 - (y1 - 0.55) / 7.2 * 0.92;

         for (int side : new int[]{-1, 1}) {
            b.beam(-r0, y0, side * r0, r0, y0, side * r0, 0.09, steel);
            b.beam(side * r0, y0, -r0, side * r0, y0, r0, 0.09, steel);
            b.beam(-r0, y0, side * r0, r1, y1, side * r1, 0.055, steel);
            b.beam(r0, y0, side * r0, -r1, y1, side * r1, 0.055, steel);
            b.beam(side * r0, y0, -r0, side * r1, y1, r1, 0.055, steel);
            b.beam(side * r0, y0, r0, side * r1, y1, -r1, 0.055, steel);
         }
      }

      b.box(-0.65, 7.65, -0.65, 0.65, 7.9, 0.65, heavy);
      b.box(-0.46, 7.9, -0.16, 0.46, 8.05, 0.16, pipe);
      b.box(-1.7, 0.4, 0.9, -1.64, 3.7, 0.98, steel);
      b.box(-1.7, 0.4, 1.35, -1.64, 3.7, 1.43, steel);

      for (int rung = 0; rung < 11; rung++) {
         double yy = 0.5 + rung * 0.29;
         b.box(-1.73, yy, 0.9, -1.61, yy + 0.045, 1.43, steel);
      }

      b.box(-1.72, 2.88, -1.65, 1.72, 3.02, -1.38, DerrickStructure.Component.STEEL_GRATING_SLAB_TOP);
      b.box(-1.72, 2.88, 1.38, 1.72, 3.02, 1.65, DerrickStructure.Component.STEEL_GRATING_SLAB_TOP);
      return b.build();
   }

   private static TileRenderDerrick.Mesh buildCarriage() {
      TileRenderDerrick.Builder b = new TileRenderDerrick.Builder();
      b.box(-0.3, 4.2, -0.3, 0.3, 4.72, 0.3, DerrickStructure.Component.HEAVY_ENGINEERING);
      b.box(-0.42, 4.64, -0.34, 0.42, 4.8, 0.34, DerrickStructure.Component.LIGHT_ENGINEERING);
      b.box(-0.035, 4.8, -0.035, 0.035, 6.1, 0.035, DerrickStructure.Component.FLUID_PIPE);
      return b.build();
   }

   private static final class Builder {
      final List<TileRenderDerrick.Quad> quads = new ArrayList<>();

      private Builder() {
      }

      TileRenderDerrick.Mesh build() {
         return new TileRenderDerrick.Mesh(this.quads);
      }

      void box(double x0, double y0, double z0, double x1, double y1, double z1, DerrickStructure.Component material) {
         this.corners(new double[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}}, material);
      }

      void beam(double x0, double y0, double z0, double x1, double y1, double z1, double radius, DerrickStructure.Component material) {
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

      void corners(double[][] c, DerrickStructure.Component material) {
         int[][] faces = new int[][]{{0, 3, 2, 1}, {4, 5, 6, 7}, {0, 4, 7, 3}, {1, 2, 6, 5}, {0, 1, 5, 4}, {3, 7, 6, 2}};

         for (int[] face : faces) {
            double[] xyz = new double[12];

            for (int v = 0; v < 4; v++) {
               System.arraycopy(c[face[v]], 0, xyz, v * 3, 3);
            }

            this.quads.add(new TileRenderDerrick.Quad(xyz, material));
         }
      }
   }

   private static final class Mesh {
      private final TileRenderDerrick.Quad[] quads;

      Mesh(List<TileRenderDerrick.Quad> quads) {
         this.quads = quads.toArray(new TileRenderDerrick.Quad[quads.size()]);
      }

      void draw(int brightness) {
         Tessellator tess = Tessellator.instance;
         tess.startDrawingQuads();
         tess.setBrightness(brightness);
         tess.setColorOpaque_F(1.0F, 1.0F, 1.0F);

         for (TileRenderDerrick.Quad quad : this.quads) {
            IIcon icon = DerrickMaterials.getBlock(quad.material).getIcon(0, DerrickMaterials.getWorldMeta(quad.material));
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
      final DerrickStructure.Component material;

      Quad(double[] xyz, DerrickStructure.Component material) {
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
