package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationMaterials;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class TileRenderDistillationTower extends TileEntitySpecialRenderer {
   private static final int COLUMN_SEGMENTS = 12;
   private static final int PIPE_SEGMENTS = 8;
   private static final int FULL_BRIGHT = 15728880;

   public void renderTileEntityAt(TileEntity raw, double renderX, double renderY, double renderZ, float partialTicks) {
      if (raw instanceof TileEntityDistillationTower) {
         TileEntityDistillationTower tile = (TileEntityDistillationTower)raw;
         if (tile.formed && tile.isMasterPart() && tile.getWorldObj() != null) {
            this.renderMachine(tile, renderX, renderY, renderZ);
         }
      }
   }

   private void renderMachine(TileEntityDistillationTower tile, double rx, double ry, double rz) {
      boolean cullWasEnabled = GL11.glIsEnabled(2884);
      GL11.glPushMatrix();

      try {
         this.bindTexture(TextureMap.locationBlocksTexture);
         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
         GL11.glDisable(2884);
         Tessellator tes = Tessellator.instance;
         tes.startDrawingQuads();
         int light = tile.getWorldObj().getLightBrightnessForSkyBlocks(tile.xCoord, tile.yCoord + 8, tile.zCoord, 0);
         tes.setBrightness(light);
         tes.setColorOpaque_F(1.0F, 1.0F, 1.0F);
         renderFoundation(tes, tile, rx, ry, rz);
         renderColumn(tes, tile, rx, ry, rz);
         renderPlatforms(tes, tile, rx, ry, rz);
         renderServiceSystems(tes, tile, rx, ry, rz);
         if (tile.cooldownTicks > 0) {
            renderActiveOverlay(tes, tile, rx, ry, rz);
         }

         tes.draw();
      } finally {
         if (cullWasEnabled) {
            GL11.glEnable(2884);
         } else {
            GL11.glDisable(2884);
         }

         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
         GL11.glPopMatrix();
      }
   }

   private static void renderFoundation(Tessellator tes, TileEntityDistillationTower tile, double rx, double ry, double rz) {
      IIcon scaffold = icon(DistillationStructure.Component.STEEL_SCAFFOLDING);
      IIcon heavy = icon(DistillationStructure.Component.HEAVY_ENGINEERING);
      IIcon sheet = icon(DistillationStructure.Component.IRON_SHEETMETAL);
      IIcon pipe = icon(DistillationStructure.Component.FLUID_PIPE);
      IIcon redstone = icon(DistillationStructure.Component.REDSTONE_ENGINEERING);
      box(tes, tile, rx, ry, rz, -0.1, 0.05, -0.1, 3.1, 0.24, 0.12, scaffold);
      box(tes, tile, rx, ry, rz, -0.1, 0.05, 2.88, 3.1, 0.24, 3.1, scaffold);
      box(tes, tile, rx, ry, rz, -0.1, 0.05, 0.12, 0.12, 0.24, 2.88, scaffold);
      box(tes, tile, rx, ry, rz, 2.88, 0.05, 0.12, 3.1, 0.24, 2.88, scaffold);
      box(tes, tile, rx, ry, rz, 0.08, 0.18, 0.08, 0.42, 0.72, 0.42, heavy);
      box(tes, tile, rx, ry, rz, 2.58, 0.18, 0.08, 2.92, 0.72, 0.42, heavy);
      box(tes, tile, rx, ry, rz, 0.08, 0.18, 2.58, 0.42, 0.72, 2.92, heavy);
      box(tes, tile, rx, ry, rz, 2.58, 0.18, 2.58, 2.92, 0.72, 2.92, heavy);
      cylinderSide(tes, tile, rx, ry, rz, 1.5, 1.5, 1.18, 0.38, 2.55, 12, sheet);
      cylinderSide(tes, tile, rx, ry, rz, 1.5, 1.5, 1.25, 0.38, 0.68, 12, heavy);
      cylinderSide(tes, tile, rx, ry, rz, 1.5, 1.5, 1.25, 2.25, 2.55, 12, heavy);
      box(tes, tile, rx, ry, rz, 0.95, 2.48, 0.95, 2.05, 2.72, 2.05, heavy);
      box(tes, tile, rx, ry, rz, 2.62, 0.32, 0.42, 3.34, 1.48, 1.32, heavy);
      box(tes, tile, rx, ry, rz, 2.72, 0.58, 0.28, 3.24, 1.24, 0.43, redstone);
      box(tes, tile, rx, ry, rz, 0.22, 0.42, 2.66, 1.12, 1.0, 3.24, pipe);
      box(tes, tile, rx, ry, rz, 1.04, 0.58, 2.82, 2.38, 0.84, 3.08, pipe);
   }

   private static void renderColumn(Tessellator tes, TileEntityDistillationTower tile, double rx, double ry, double rz) {
      IIcon sheet = icon(DistillationStructure.Component.IRON_SHEETMETAL);
      IIcon heavy = icon(DistillationStructure.Component.HEAVY_ENGINEERING);
      IIcon pipe = icon(DistillationStructure.Component.FLUID_PIPE);
      cylinderSide(tes, tile, rx, ry, rz, 1.5, 1.5, 0.94, 2.55, 15.35, 12, sheet);
      double[] bands = new double[]{3.72, 4.04, 7.72, 8.04, 11.72, 12.04, 15.1};

      for (double y : bands) {
         cylinderSide(tes, tile, rx, ry, rz, 1.5, 1.5, 1.01, y, y + 0.14, 12, heavy);
      }

      box(tes, tile, rx, ry, rz, 0.49, 2.65, 1.43, 0.6, 15.18, 1.57, heavy);
      box(tes, tile, rx, ry, rz, 2.4, 2.65, 1.43, 2.51, 15.18, 1.57, heavy);
      box(tes, tile, rx, ry, rz, 1.43, 2.65, 0.49, 1.57, 15.18, 0.6, heavy);
      box(tes, tile, rx, ry, rz, 1.43, 2.65, 2.4, 1.57, 15.18, 2.51, heavy);
      cylinderSide(tes, tile, rx, ry, rz, 1.5, 1.5, 0.68, 15.35, 15.92, 12, sheet);
      cylinderSide(tes, tile, rx, ry, rz, 1.5, 1.5, 0.76, 15.82, 16.02, 12, heavy);
      cylinderSide(tes, tile, rx, ry, rz, 1.5, 1.5, 0.22, 15.98, 16.62, 8, pipe);
      box(tes, tile, rx, ry, rz, 1.4, 16.56, 1.2, 1.6, 16.76, 1.52, pipe);
   }

   private static void renderPlatforms(Tessellator tes, TileEntityDistillationTower tile, double rx, double ry, double rz) {
      IIcon grating = icon(DistillationStructure.Component.STEEL_GRATING_SLAB_TOP);
      IIcon scaffold = icon(DistillationStructure.Component.STEEL_SCAFFOLDING);
      platform(tes, tile, rx, ry, rz, 4.1, grating, scaffold);
      platform(tes, tile, rx, ry, rz, 8.1, grating, scaffold);
      platform(tes, tile, rx, ry, rz, 12.1, grating, scaffold);
      platform(tes, tile, rx, ry, rz, 15.38, grating, scaffold);
   }

   private static void platform(Tessellator tes, TileEntityDistillationTower tile, double rx, double ry, double rz, double y, IIcon deck, IIcon rail) {
      box(tes, tile, rx, ry, rz, -0.08, y, -0.08, 3.08, y + 0.1, 0.34, deck);
      box(tes, tile, rx, ry, rz, -0.08, y, 2.66, 3.08, y + 0.1, 3.08, deck);
      box(tes, tile, rx, ry, rz, -0.08, y, 0.34, 0.34, y + 0.1, 2.66, deck);
      box(tes, tile, rx, ry, rz, 2.66, y, 0.34, 3.08, y + 0.1, 2.66, deck);
      box(tes, tile, rx, ry, rz, 0.3, y + 0.02, 1.37, 2.7, y + 0.09, 1.63, deck);
      double railY = y + 0.78;
      box(tes, tile, rx, ry, rz, -0.1, railY, -0.1, 3.1, railY + 0.08, 0.0, rail);
      box(tes, tile, rx, ry, rz, -0.1, railY, 3.0, 3.1, railY + 0.08, 3.1, rail);
      box(tes, tile, rx, ry, rz, -0.1, railY, 0.0, 0.0, railY + 0.08, 3.0, rail);
      box(tes, tile, rx, ry, rz, 3.0, railY, 0.0, 3.1, railY + 0.08, 3.0, rail);
      double[] post = new double[]{-0.06, 1.46, 3.02};

      for (double p : post) {
         box(tes, tile, rx, ry, rz, p, y + 0.08, -0.06, p + 0.08, railY + 0.08, 0.02, rail);
         box(tes, tile, rx, ry, rz, p, y + 0.08, 2.98, p + 0.08, railY + 0.08, 3.06, rail);
         if (p > 0.0 && p < 3.0) {
            box(tes, tile, rx, ry, rz, -0.06, y + 0.08, p, 0.02, railY + 0.08, p + 0.08, rail);
            box(tes, tile, rx, ry, rz, 2.98, y + 0.08, p, 3.06, railY + 0.08, p + 0.08, rail);
         }
      }

      box(tes, tile, rx, ry, rz, -0.02, y - 0.12, 0.22, 3.02, y, 0.34, rail);
      box(tes, tile, rx, ry, rz, -0.02, y - 0.12, 2.66, 3.02, y, 2.78, rail);
   }

   private static void renderServiceSystems(Tessellator tes, TileEntityDistillationTower tile, double rx, double ry, double rz) {
      IIcon pipe = icon(DistillationStructure.Component.FLUID_PIPE);
      IIcon scaffold = icon(DistillationStructure.Component.STEEL_SCAFFOLDING);
      IIcon heavy = icon(DistillationStructure.Component.HEAVY_ENGINEERING);
      IIcon redstone = icon(DistillationStructure.Component.REDSTONE_ENGINEERING);
      cylinderSide(tes, tile, rx, ry, rz, 2.92, 2.55, 0.16, 1.0, 15.45, 8, pipe);
      double[] takeoffY = new double[]{3.25, 7.15, 11.15, 14.55};

      for (double y : takeoffY) {
         box(tes, tile, rx, ry, rz, 2.32, y, 2.44, 3.02, y + 0.18, 2.66, pipe);
         box(tes, tile, rx, ry, rz, 2.2, y - 0.06, 2.38, 2.42, y + 0.24, 2.72, heavy);
      }

      box(tes, tile, rx, ry, rz, 0.18, 2.55, 3.0, 0.28, 15.3, 3.1, scaffold);
      box(tes, tile, rx, ry, rz, 0.66, 2.55, 3.0, 0.76, 15.3, 3.1, scaffold);

      for (double y = 2.75; y < 15.25; y += 0.5) {
         box(tes, tile, rx, ry, rz, 0.24, y, 3.01, 0.7, y + 0.07, 3.09, scaffold);
      }

      box(tes, tile, rx, ry, rz, -0.28, 2.9, 0.62, 0.12, 4.02, 1.34, heavy);
      box(tes, tile, rx, ry, rz, -0.3, 3.18, 0.76, -0.27, 3.78, 1.2, redstone);
      box(tes, tile, rx, ry, rz, 0.2, 9.08, 2.54, 0.5, 9.72, 2.88, redstone);
      cylinderSide(tes, tile, rx, ry, rz, 0.35, 2.72, 0.1, 8.78, 9.98, 8, pipe);
   }

   private static void renderActiveOverlay(Tessellator tes, TileEntityDistillationTower tile, double rx, double ry, double rz) {
      IIcon glow = icon(DistillationStructure.Component.REDSTONE_ENGINEERING);
      if (glow != null) {
         tes.setBrightness(15728880);
         tes.setColorOpaque_F(1.0F, 0.58F, 0.2F);
         cylinderSide(tes, tile, rx, ry, rz, 1.5, 1.5, 1.205, 0.72, 2.2, 12, glow);
         cylinderSide(tes, tile, rx, ry, rz, 1.5, 1.5, 1.275, 1.22, 1.42, 12, glow);
         int light = tile.getWorldObj().getLightBrightnessForSkyBlocks(tile.xCoord, tile.yCoord + 2, tile.zCoord, 0);
         tes.setBrightness(light);
         tes.setColorOpaque_F(1.0F, 1.0F, 1.0F);
      }
   }

   private static IIcon icon(DistillationStructure.Component component) {
      return DistillationMaterials.getBlock(component).getIcon(1, DistillationMaterials.getWorldMeta(component));
   }

   private static void cylinderSide(
      Tessellator tes,
      TileEntityDistillationTower tile,
      double rx,
      double ry,
      double rz,
      double cx,
      double cz,
      double radius,
      double y0,
      double y1,
      int segments,
      IIcon icon
   ) {
      if (icon != null && segments >= 3 && !(radius <= 0.0) && !(y1 <= y0)) {
         double u0 = icon.getMinU();
         double u1 = icon.getMaxU();
         double v0 = icon.getMinV();
         double v1 = icon.getMaxV();

         for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2) * i / segments;
            double a1 = (Math.PI * 2) * (i + 1) / segments;
            double x0 = cx + Math.cos(a0) * radius;
            double z0 = cz + Math.sin(a0) * radius;
            double x1 = cx + Math.cos(a1) * radius;
            double z1 = cz + Math.sin(a1) * radius;
            vertex(tes, tile, rx, ry, rz, x0, y0, z0, u0, v1);
            vertex(tes, tile, rx, ry, rz, x1, y0, z1, u1, v1);
            vertex(tes, tile, rx, ry, rz, x1, y1, z1, u1, v0);
            vertex(tes, tile, rx, ry, rz, x0, y1, z0, u0, v0);
         }
      }
   }

   private static void box(
      Tessellator tes,
      TileEntityDistillationTower tile,
      double rx,
      double ry,
      double rz,
      double x0,
      double y0,
      double z0,
      double x1,
      double y1,
      double z1,
      IIcon icon
   ) {
      if (icon != null) {
         quad(tes, tile, rx, ry, rz, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, icon);
         quad(tes, tile, rx, ry, rz, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, icon);
         quad(tes, tile, rx, ry, rz, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, icon);
         quad(tes, tile, rx, ry, rz, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, icon);
         quad(tes, tile, rx, ry, rz, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, icon);
         quad(tes, tile, rx, ry, rz, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, icon);
      }
   }

   private static void quad(
      Tessellator tes,
      TileEntityDistillationTower tile,
      double rx,
      double ry,
      double rz,
      double x0,
      double y0,
      double z0,
      double x1,
      double y1,
      double z1,
      double x2,
      double y2,
      double z2,
      double x3,
      double y3,
      double z3,
      IIcon icon
   ) {
      if (icon != null) {
         double u0 = icon.getMinU();
         double u1 = icon.getMaxU();
         double v0 = icon.getMinV();
         double v1 = icon.getMaxV();
         vertex(tes, tile, rx, ry, rz, x0, y0, z0, u0, v1);
         vertex(tes, tile, rx, ry, rz, x1, y1, z1, u1, v1);
         vertex(tes, tile, rx, ry, rz, x2, y2, z2, u1, v0);
         vertex(tes, tile, rx, ry, rz, x3, y3, z3, u0, v0);
      }
   }

   private static void vertex(
      Tessellator tes, TileEntityDistillationTower tile, double rx, double ry, double rz, double localX, double localY, double localZ, double u, double v
   ) {
      ForgeDirection left = DistillationStructure.relativeLeft(tile.getFacing(), tile.mirrored);
      ForgeDirection back = tile.getFacing().getOpposite();
      double lateral = localX - DistillationStructure.MASTER.x;
      double forward = localZ - DistillationStructure.MASTER.z;
      double vertical = localY - DistillationStructure.MASTER.y;
      double x = rx + left.offsetX * lateral + back.offsetX * forward;
      double z = rz + left.offsetZ * lateral + back.offsetZ * forward;
      tes.addVertexWithUV(x, ry + vertical, z, u, v);
   }
}
