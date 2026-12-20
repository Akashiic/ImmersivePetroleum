package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterMaterials;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityHydrotreater;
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
public final class TileRenderHydrotreater extends TileEntitySpecialRenderer {
   private static final TileRenderHydrotreater.Mesh STATIC = buildStatic();
   private static final TileRenderHydrotreater.Mesh INDICATOR = buildIndicator();

   public static int getQuadCount() {
      return STATIC.quads.length + INDICATOR.quads.length;
   }

   public void renderTileEntityAt(TileEntity raw, double x, double y, double z, float partialTicks) {
      if (raw instanceof TileEntityHydrotreater) {
         TileEntityHydrotreater tile = (TileEntityHydrotreater)raw;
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

               int brightness = tile.getWorldObj().getLightBrightnessForSkyBlocks(tile.xCoord, tile.yCoord + 3, tile.zCoord, 0);
               STATIC.draw(brightness);
               boolean active = tile.isActive();
               INDICATOR.draw(brightness, active ? 0.95F : 0.25F, active ? 0.45F : 0.55F, 0.12F);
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

   private static TileRenderHydrotreater.Mesh buildStatic() {
      TileRenderHydrotreater.Builder b = new TileRenderHydrotreater.Builder();
      HydrotreaterStructure.Component sheet = HydrotreaterStructure.Component.IRON_SHEETMETAL;
      HydrotreaterStructure.Component steel = HydrotreaterStructure.Component.STEEL_SCAFFOLDING;
      HydrotreaterStructure.Component heavy = HydrotreaterStructure.Component.HEAVY_ENGINEERING;
      b.box(-1.48, 0.0, -2.48, 1.48, 0.22, 1.48, steel);
      b.box(-1.2, 0.22, -1.85, -0.8, 0.7, -1.4, heavy);
      b.box(0.8, 0.22, -1.85, 1.2, 0.7, -1.4, heavy);
      b.box(-1.2, 0.22, -0.35, -0.8, 0.7, 0.1, heavy);
      b.box(0.8, 0.22, -0.35, 1.2, 0.7, 0.1, heavy);
      b.horizontalCylinder(0.95, 1.57, -2.34, 0.33, sheet);
      b.horizontalCylinder(1.01, 1.57, -2.12, -2.02, heavy);
      b.horizontalCylinder(1.01, 1.57, -0.78, -0.68, heavy);
      b.box(0.2, 0.22, 0.38, 1.42, 2.82, 1.42, heavy);
      b.box(0.1, 2.74, 0.3, 1.47, 2.95, 1.47, steel);
      b.box(-0.23, 0.26, 0.25, 0.23, 0.67, 1.52, HydrotreaterStructure.Component.LIGHT_ENGINEERING);
      b.box(-1.49, 0.92, -0.24, -0.78, 1.16, 0.24, sheet);
      b.box(-1.23, 1.04, -0.23, -0.77, 2.11, 0.23, HydrotreaterStructure.Component.LIGHT_ENGINEERING);
      b.box(0.78, 2.23, -1.22, 1.22, 3.09, -0.78, HydrotreaterStructure.Component.LIGHT_ENGINEERING);
      b.box(0.76, 2.92, 0.76, 1.24, 3.08, 1.24, HydrotreaterStructure.Component.LIGHT_ENGINEERING);
      b.box(-1.45, 0.75, 0.88, -0.61, 1.83, 1.44, HydrotreaterStructure.Component.REDSTONE_ENGINEERING);
      b.box(-1.52, 0.23, -0.26, -0.85, 0.59, 0.26, steel);

      for (int vent = 0; vent < 7; vent++) {
         b.box(1.425, 0.6 + vent * 0.25, 0.52, 1.46, 0.69 + vent * 0.25, 1.2, sheet);
      }

      return b.build();
   }

   private static TileRenderHydrotreater.Mesh buildIndicator() {
      TileRenderHydrotreater.Builder b = new TileRenderHydrotreater.Builder();
      b.box(-1.29, 1.53, 1.445, -1.1, 1.68, 1.47, HydrotreaterStructure.Component.IRON_SHEETMETAL);
      b.box(-0.96, 1.53, 1.445, -0.77, 1.68, 1.47, HydrotreaterStructure.Component.IRON_SHEETMETAL);
      return b.build();
   }

   private static final class Builder {
      final List<TileRenderHydrotreater.Quad> quads = new ArrayList<>();

      private Builder() {
      }

      TileRenderHydrotreater.Mesh build() {
         return new TileRenderHydrotreater.Mesh(this.quads);
      }

      void box(double x0, double y0, double z0, double x1, double y1, double z1, HydrotreaterStructure.Component material) {
         this.corners(new double[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}}, material);
      }

      void horizontalCylinder(double radius, double centerY, double z0, double z1, HydrotreaterStructure.Component material) {
         for (int i = 0; i < 32; i++) {
            double a = i * Math.PI / 16.0;
            double c = (i + 1) * Math.PI / 16.0;
            double x0 = Math.cos(a) * radius;
            double y0 = centerY + Math.sin(a) * radius;
            double x1 = Math.cos(c) * radius;
            double y1 = centerY + Math.sin(c) * radius;
            this.quads.add(new TileRenderHydrotreater.Quad(new double[]{x0, y0, z0, x0, y0, z1, x1, y1, z1, x1, y1, z0}, material));
            this.quads.add(new TileRenderHydrotreater.Quad(new double[]{0.0, centerY, z1, x1, y1, z1, x0, y0, z1, 0.0, centerY, z1}, material));
            this.quads.add(new TileRenderHydrotreater.Quad(new double[]{0.0, centerY, z0, x0, y0, z0, x1, y1, z0, 0.0, centerY, z0}, material));
         }
      }

      void corners(double[][] c, HydrotreaterStructure.Component material) {
         int[][] faces = new int[][]{{0, 3, 2, 1}, {4, 5, 6, 7}, {0, 4, 7, 3}, {1, 2, 6, 5}, {0, 1, 5, 4}, {3, 7, 6, 2}};

         for (int[] face : faces) {
            double[] xyz = new double[12];

            for (int v = 0; v < 4; v++) {
               System.arraycopy(c[face[v]], 0, xyz, v * 3, 3);
            }

            this.quads.add(new TileRenderHydrotreater.Quad(xyz, material));
         }
      }
   }

   private static final class Mesh {
      private final TileRenderHydrotreater.Quad[] quads;

      Mesh(List<TileRenderHydrotreater.Quad> quads) {
         this.quads = quads.toArray(new TileRenderHydrotreater.Quad[quads.size()]);
      }

      void draw(int brightness) {
         this.draw(brightness, 1.0F, 1.0F, 1.0F);
      }

      void draw(int brightness, float red, float green, float blue) {
         Tessellator tess = Tessellator.instance;
         tess.startDrawingQuads();
         tess.setBrightness(brightness);
         tess.setColorOpaque_F(red, green, blue);

         for (TileRenderHydrotreater.Quad quad : this.quads) {
            IIcon icon = HydrotreaterMaterials.getBlock(quad.material).getIcon(0, HydrotreaterMaterials.getWorldMeta(quad.material));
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
      final HydrotreaterStructure.Component material;

      Quad(double[] xyz, HydrotreaterStructure.Component material) {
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
