package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackKinematics;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackMaterials;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityPumpjack;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class TileRenderPumpjack extends TileEntitySpecialRenderer {
   private final PumpjackKinematics.MutablePose pose = new PumpjackKinematics.MutablePose();
   private static final float EPS = 0.001F;

   public void renderTileEntityAt(TileEntity raw, double renderX, double renderY, double renderZ, float partialTicks) {
      if (raw instanceof TileEntityPumpjack) {
         TileEntityPumpjack tile = (TileEntityPumpjack)raw;
         if (tile.formed && tile.isMasterPart() && tile.getWorldObj() != null) {
            double ticks = tile.activeTicks + (tile.active ? partialTicks : 0.0F);
            PumpjackKinematics.fromTicksInto(ticks, this.pose);
            this.renderMachine(tile, this.pose, renderX, renderY, renderZ);
         }
      }
   }

   private void renderMachine(TileEntityPumpjack tile, PumpjackKinematics.MutablePose pose, double renderX, double renderY, double renderZ) {
      boolean cullWasEnabled = GL11.glIsEnabled(2884);
      GL11.glPushMatrix();

      try {
         this.bindTexture(TextureMap.locationBlocksTexture);
         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
         GL11.glDisable(2884);
         Tessellator tes = Tessellator.instance;
         tes.startDrawingQuads();
         int light = tile.getWorldObj().getLightBrightnessForSkyBlocks(tile.xCoord, tile.yCoord + 2, tile.zCoord, 0);
         tes.setBrightness(light);
         tes.setColorOpaque_F(1.0F, 1.0F, 1.0F);
         this.renderStaticBody(tes, tile, renderX, renderY, renderZ);
         this.renderDynamic(tes, tile, pose, renderX, renderY, renderZ);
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

   private void renderStaticBody(Tessellator tes, TileEntityPumpjack tile, double rx, double ry, double rz) {
      IIcon scaffold = icon(PumpjackStructure.Component.STEEL_SCAFFOLDING);
      IIcon heavy = icon(PumpjackStructure.Component.HEAVY_ENGINEERING);
      IIcon light = icon(PumpjackStructure.Component.LIGHT_ENGINEERING);
      IIcon sheet = icon(PumpjackStructure.Component.STEEL_SHEETMETAL);
      IIcon pipe = icon(PumpjackStructure.Component.FLUID_PIPE);
      IIcon redstone = icon(PumpjackStructure.Component.REDSTONE_ENGINEERING);
      box(tes, tile, rx, ry, rz, 0.08, 0.05, 0.35, 0.28, 0.24, 5.72, scaffold);
      box(tes, tile, rx, ry, rz, 2.72, 0.05, 0.35, 2.92, 0.24, 5.72, scaffold);
      box(tes, tile, rx, ry, rz, 0.22, 0.08, 0.55, 2.78, 0.2, 0.77, scaffold);
      box(tes, tile, rx, ry, rz, 0.22, 0.08, 2.7, 2.78, 0.2, 2.92, scaffold);
      box(tes, tile, rx, ry, rz, 0.22, 0.08, 5.28, 2.78, 0.2, 5.5, scaffold);
      beamZY(tes, tile, rx, ry, rz, 0.55, 2.2, 0.28, 2.48, 2.85, 0.16, scaffold);
      beamZY(tes, tile, rx, ry, rz, 2.45, 2.2, 0.28, 2.48, 2.85, 0.16, scaffold);
      beamZY(tes, tile, rx, ry, rz, 0.55, 2.92, 0.28, 2.48, 2.85, 0.16, scaffold);
      beamZY(tes, tile, rx, ry, rz, 2.45, 2.92, 0.28, 2.48, 2.85, 0.16, scaffold);
      box(tes, tile, rx, ry, rz, 0.38, 2.76, 2.3, 2.62, 3.13, 2.6, heavy);
      box(tes, tile, rx, ry, rz, 1.58, 0.28, 4.16, 2.64, 1.28, 5.18, heavy);
      box(tes, tile, rx, ry, rz, 1.72, 1.28, 4.3, 2.5, 1.58, 5.04, light);
      box(tes, tile, rx, ry, rz, 0.18, 0.28, 4.62, 0.86, 1.18, 5.48, redstone);
      box(tes, tile, rx, ry, rz, 0.28, 1.18, 4.78, 0.76, 1.52, 5.3, redstone);
      box(tes, tile, rx, ry, rz, 1.12, 0.2, 0.12, 1.88, 0.72, 0.76, pipe);
      box(tes, tile, rx, ry, rz, 0.18, 0.2, 1.72, 0.82, 0.66, 2.32, pipe);
      box(tes, tile, rx, ry, rz, 2.18, 0.2, 1.72, 2.82, 0.66, 2.32, pipe);
      box(tes, tile, rx, ry, rz, 0.72, 0.36, 1.9, 2.28, 0.54, 2.1, pipe);
      box(tes, tile, rx, ry, rz, 0.22, 0.22, 3.18, 2.78, 0.38, 3.42, sheet);
      box(tes, tile, rx, ry, rz, 0.22, 0.22, 4.02, 2.78, 0.38, 4.22, sheet);
   }

   private void renderDynamic(Tessellator tes, TileEntityPumpjack tile, PumpjackKinematics.MutablePose pose, double rx, double ry, double rz) {
      IIcon heavy = icon(PumpjackStructure.Component.HEAVY_ENGINEERING);
      IIcon sheet = icon(PumpjackStructure.Component.STEEL_SHEETMETAL);
      IIcon pipe = icon(PumpjackStructure.Component.FLUID_PIPE);
      beamZY(tes, tile, rx, ry, rz, 1.5, pose.getBeamRearZ(), pose.getBeamRearY(), pose.getBeamFrontZ(), pose.getBeamFrontY(), 0.2, sheet);
      beamZY(tes, tile, rx, ry, rz, 0.72, 4.45, 1.25, pose.getCrankZ(), pose.getCrankY(), 0.1, heavy);
      beamZY(tes, tile, rx, ry, rz, 2.28, 4.45, 1.25, pose.getCrankZ(), pose.getCrankY(), 0.1, heavy);
      box(tes, tile, rx, ry, rz, 0.44, pose.getCrankY() - 0.2, pose.getCrankZ() - 0.2, 1.0, pose.getCrankY() + 0.2, pose.getCrankZ() + 0.2, heavy);
      box(tes, tile, rx, ry, rz, 2.0, pose.getCrankY() - 0.2, pose.getCrankZ() - 0.2, 2.56, pose.getCrankY() + 0.2, pose.getCrankZ() + 0.2, heavy);
      beamZY(tes, tile, rx, ry, rz, 0.78, pose.getCrankZ(), pose.getCrankY(), pose.getBeamRearZ(), pose.getBeamRearY(), 0.055, pipe);
      beamZY(tes, tile, rx, ry, rz, 2.22, pose.getCrankZ(), pose.getCrankY(), pose.getBeamRearZ(), pose.getBeamRearY(), 0.055, pipe);
      box(tes, tile, rx, ry, rz, 0.82, pose.getHorseHeadY(), pose.getBeamFrontZ() - 0.16, 2.18, pose.getBeamFrontY() + 0.22, pose.getBeamFrontZ() + 0.16, sheet);
      box(tes, tile, rx, ry, rz, 1.44, pose.getRodBottomY(), pose.getBeamFrontZ() - 0.045, 1.56, pose.getHorseHeadY(), pose.getBeamFrontZ() + 0.045, pipe);
   }

   private static IIcon icon(PumpjackStructure.Component component) {
      return PumpjackMaterials.getBlock(component).getIcon(1, PumpjackMaterials.getMeta(component));
   }

   private static void beamZY(
      Tessellator tes,
      TileEntityPumpjack tile,
      double rx,
      double ry,
      double rz,
      double xCenter,
      double z1,
      double y1,
      double z2,
      double y2,
      double halfX,
      IIcon icon
   ) {
      double dz = z2 - z1;
      double dy = y2 - y1;
      double length = Math.hypot(dz, dy);
      if (!(length < 0.001F)) {
         double halfThickness = 0.085;
         double nz = -dy / length * halfThickness;
         double ny = dz / length * halfThickness;
         orientedPrismZY(tes, tile, rx, ry, rz, xCenter - halfX, xCenter + halfX, z1 + nz, y1 + ny, z1 - nz, y1 - ny, z2 + nz, y2 + ny, z2 - nz, y2 - ny, icon);
      }
   }

   private static void box(
      Tessellator tes, TileEntityPumpjack tile, double rx, double ry, double rz, double x0, double y0, double z0, double x1, double y1, double z1, IIcon icon
   ) {
      quad(tes, tile, rx, ry, rz, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, icon);
      quad(tes, tile, rx, ry, rz, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, icon);
      quad(tes, tile, rx, ry, rz, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, icon);
      quad(tes, tile, rx, ry, rz, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, icon);
      quad(tes, tile, rx, ry, rz, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, icon);
      quad(tes, tile, rx, ry, rz, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, icon);
   }

   private static void orientedPrismZY(
      Tessellator tes,
      TileEntityPumpjack tile,
      double rx,
      double ry,
      double rz,
      double x0,
      double x1,
      double az,
      double ay,
      double bz,
      double by,
      double cz,
      double cy,
      double dz,
      double dy,
      IIcon icon
   ) {
      quad(tes, tile, rx, ry, rz, x0, ay, az, x1, ay, az, x1, cy, cz, x0, cy, cz, icon);
      quad(tes, tile, rx, ry, rz, x1, by, bz, x0, by, bz, x0, dy, dz, x1, dy, dz, icon);
      quad(tes, tile, rx, ry, rz, x0, by, bz, x0, ay, az, x0, cy, cz, x0, dy, dz, icon);
      quad(tes, tile, rx, ry, rz, x1, ay, az, x1, by, bz, x1, dy, dz, x1, cy, cz, icon);
      quad(tes, tile, rx, ry, rz, x0, cy, cz, x1, cy, cz, x1, dy, dz, x0, dy, dz, icon);
      quad(tes, tile, rx, ry, rz, x0, by, bz, x1, by, bz, x1, ay, az, x0, ay, az, icon);
   }

   private static void quad(
      Tessellator tes,
      TileEntityPumpjack tile,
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
      Tessellator tes, TileEntityPumpjack tile, double rx, double ry, double rz, double localX, double localY, double localZ, double u, double v
   ) {
      ForgeDirection forward = tile.getFacing();
      ForgeDirection right = PumpjackStructure.lateralRight(forward, tile.mirrored);
      double lateral = localX - PumpjackStructure.MASTER.x;
      double x = rx + right.offsetX * lateral + forward.offsetX * localZ;
      double z = rz + right.offsetZ * lateral + forward.offsetZ * localZ;
      tes.addVertexWithUV(x, ry + localY, z, u, v);
   }
}
