package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankMaterials;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankState;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityOilTank;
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
public final class TileRenderOilTank extends TileEntitySpecialRenderer {
   private static final TileRenderOilTank.Mesh STATIC = buildStatic();
   private static final TileRenderOilTank.Mesh[] PORTS = buildPorts();
   private static final TileRenderOilTank.Mesh GAUGE = buildGauge();

   public static int getQuadCount() {
      int count = STATIC.quads.length + GAUGE.quads.length;

      for (TileRenderOilTank.Mesh port : PORTS) {
         count += port.quads.length;
      }

      return count;
   }

   public void renderTileEntityAt(TileEntity raw, double x, double y, double z, float partialTicks) {
      if (raw instanceof TileEntityOilTank) {
         TileEntityOilTank tile = (TileEntityOilTank)raw;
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

               for (OilTankState.Port port : OilTankState.Port.values()) {
                  boolean output = tile.isOutput(port);
                  PORTS[port.ordinal()].draw(brightness, output ? 1.0F : 0.25F, output ? 0.55F : 0.65F, output ? 0.18F : 1.0F);
               }

               GL11.glTranslated(0.0, 0.6, 0.0);
               GL11.glScalef(1.0F, Math.max(0.001F, tile.getTankAmount() / 1024000.0F), 1.0F);
               GAUGE.draw(brightness, 0.2F, 0.7F, 0.85F);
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

   private static TileRenderOilTank.Mesh buildStatic() {
      TileRenderOilTank.Builder b = new TileRenderOilTank.Builder();
      OilTankStructure.Component sheet = OilTankStructure.Component.IRON_SHEETMETAL;
      OilTankStructure.Component steel = OilTankStructure.Component.STEEL_SCAFFOLDING;
      b.cylinder(2.31, 0.5, 2.92, sheet);
      b.cylinder(2.38, 0.48, 0.62, steel);
      b.cylinder(2.36, 1.61, 1.69, steel);
      b.cylinder(2.39, 2.82, 2.95, steel);

      for (int sx : new int[]{-1, 1}) {
         for (int sz : new int[]{-1, 1}) {
            b.box(sx * 1.7 - 0.26, 0.0, sz * 1.7 - 0.26, sx * 1.7 + 0.26, 0.55, sz * 1.7 + 0.26, steel);
         }
      }

      b.box(-2.5, 2.92, -2.5, 2.5, 3.02, -2.12, steel);
      b.box(-2.5, 2.92, 2.12, 2.5, 3.02, 2.5, steel);
      b.box(-2.5, 2.92, -2.12, -2.12, 3.02, 2.12, steel);
      b.box(2.12, 2.92, -2.12, 2.5, 3.02, 2.12, steel);

      for (int side : new int[]{-1, 1}) {
         b.box(-2.48, 3.84, side * 2.45 - 0.04, 2.48, 3.91, side * 2.45 + 0.04, steel);
         b.box(side * 2.45 - 0.04, 3.84, -2.48, side * 2.45 + 0.04, 3.91, 2.48, steel);

         for (int post = -2; post <= 2; post += 2) {
            b.box(post - 0.045, 3.0, side * 2.45 - 0.045, post + 0.045, 3.91, side * 2.45 + 0.045, steel);
            b.box(side * 2.45 - 0.045, 3.0, post - 0.045, side * 2.45 + 0.045, 3.91, post + 0.045, steel);
         }
      }

      b.box(0.6, 0.45, -2.56, 0.68, 3.08, -2.47, steel);
      b.box(1.32, 0.45, -2.56, 1.4, 3.08, -2.47, steel);

      for (int rung = 0; rung < 9; rung++) {
         b.box(0.58, 0.52 + rung * 0.29, -2.59, 1.42, 0.57 + rung * 0.29, -2.45, steel);
      }

      b.box(0.45, 2.91, -3.48, 1.55, 3.03, -2.48, steel);
      b.box(-0.38, 2.96, -0.38, 0.38, 3.14, 0.38, sheet);
      b.box(2.35, 0.54, -0.15, 2.47, 2.82, 0.15, steel);

      for (int tick = 0; tick <= 8; tick++) {
         b.box(2.47, 0.6 + tick * 0.265, -0.18, 2.5, 0.625 + tick * 0.265, 0.18, sheet);
      }

      return b.build();
   }

   private static TileRenderOilTank.Mesh[] buildPorts() {
      TileRenderOilTank.Mesh[] meshes = new TileRenderOilTank.Mesh[OilTankState.Port.values().length];

      for (OilTankState.Port port : OilTankState.Port.values()) {
         TileRenderOilTank.Builder b = new TileRenderOilTank.Builder();
         double x = port.pos.x - 2;
         double z = port.pos.z - 3;
         if (port == OilTankState.Port.TOP) {
            b.box(-0.23, 2.72, -0.23, 0.23, 3.13, 0.23, OilTankStructure.Component.IRON_SHEETMETAL);
         } else if (port == OilTankState.Port.BOTTOM) {
            b.box(-0.23, 0.0, -0.23, 0.23, 0.51, 0.23, OilTankStructure.Component.IRON_SHEETMETAL);
         } else {
            double edge = x < 0.0 ? -2.53 : 2.53;
            b.box(Math.min(x, edge), 1.2, z - 0.22, Math.max(x, edge), 1.8, z + 0.22, OilTankStructure.Component.IRON_SHEETMETAL);
         }

         meshes[port.ordinal()] = b.build();
      }

      return meshes;
   }

   private static TileRenderOilTank.Mesh buildGauge() {
      TileRenderOilTank.Builder b = new TileRenderOilTank.Builder();
      b.box(2.48, 0.0, -0.095, 2.51, 2.12, 0.095, OilTankStructure.Component.IRON_SHEETMETAL);
      return b.build();
   }

   private static final class Builder {
      final List<TileRenderOilTank.Quad> quads = new ArrayList<>();

      private Builder() {
      }

      TileRenderOilTank.Mesh build() {
         return new TileRenderOilTank.Mesh(this.quads);
      }

      void box(double x0, double y0, double z0, double x1, double y1, double z1, OilTankStructure.Component material) {
         this.corners(new double[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}}, material);
      }

      void cylinder(double radius, double y0, double y1, OilTankStructure.Component material) {
         for (int i = 0; i < 32; i++) {
            double a = i * Math.PI / 16.0;
            double c = (i + 1) * Math.PI / 16.0;
            double x0 = Math.cos(a) * radius;
            double z0 = Math.sin(a) * radius;
            double x1 = Math.cos(c) * radius;
            double z1 = Math.sin(c) * radius;
            this.quads.add(new TileRenderOilTank.Quad(new double[]{x0, y0, z0, x0, y1, z0, x1, y1, z1, x1, y0, z1}, material));
            this.quads.add(new TileRenderOilTank.Quad(new double[]{0.0, y1, 0.0, x1, y1, z1, x0, y1, z0, 0.0, y1, 0.0}, material));
            this.quads.add(new TileRenderOilTank.Quad(new double[]{0.0, y0, 0.0, x0, y0, z0, x1, y0, z1, 0.0, y0, 0.0}, material));
         }
      }

      void corners(double[][] c, OilTankStructure.Component material) {
         int[][] faces = new int[][]{{0, 3, 2, 1}, {4, 5, 6, 7}, {0, 4, 7, 3}, {1, 2, 6, 5}, {0, 1, 5, 4}, {3, 7, 6, 2}};

         for (int[] face : faces) {
            double[] xyz = new double[12];

            for (int v = 0; v < 4; v++) {
               System.arraycopy(c[face[v]], 0, xyz, v * 3, 3);
            }

            this.quads.add(new TileRenderOilTank.Quad(xyz, material));
         }
      }
   }

   private static final class Mesh {
      private final TileRenderOilTank.Quad[] quads;

      Mesh(List<TileRenderOilTank.Quad> quads) {
         this.quads = quads.toArray(new TileRenderOilTank.Quad[quads.size()]);
      }

      void draw(int brightness) {
         this.draw(brightness, 1.0F, 1.0F, 1.0F);
      }

      void draw(int brightness, float red, float green, float blue) {
         Tessellator tess = Tessellator.instance;
         tess.startDrawingQuads();
         tess.setBrightness(brightness);
         tess.setColorOpaque_F(red, green, blue);

         for (TileRenderOilTank.Quad quad : this.quads) {
            IIcon icon = OilTankMaterials.getBlock(quad.material).getIcon(0, OilTankMaterials.getWorldMeta(quad.material));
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
      final OilTankStructure.Component material;

      Quad(double[] xyz, OilTankStructure.Component material) {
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
