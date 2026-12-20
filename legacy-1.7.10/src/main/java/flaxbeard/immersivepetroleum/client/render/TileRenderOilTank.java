package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.render.obj.TileRenderObjMultiblock;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankState;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityOilTank;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import org.lwjgl.opengl.GL11;

/** Oil tank drawn with the original Immersive Petroleum model (multiblock/oiltank.obj). */
@SideOnly(Side.CLIENT)
public final class TileRenderOilTank extends TileRenderObjMultiblock<TileEntityOilTank> {
   public TileRenderOilTank() {
      super(TileEntityOilTank.class, "multiblock/oiltank.obj", "multiblock/oiltank.png");
   }

   @Override
   protected boolean shouldRender(TileEntityOilTank tile) {
      return tile.isFormed() && tile.isMasterPart();
   }

   @Override
   protected int[] worldOffset(TileEntityOilTank tile, int dx, int dz) {
      OilTankStructure.WorldPos origin = OilTankStructure.toWorld(0, 0, 0, tile.getFacing(), tile.isMirrored(), OilTankStructure.MASTER);
      OilTankStructure.WorldPos moved = OilTankStructure.toWorld(
         0, 0, 0, tile.getFacing(), tile.isMirrored(), new OilTankStructure.LocalPos(OilTankStructure.MASTER.x + dx, OilTankStructure.MASTER.y, OilTankStructure.MASTER.z + dz)
      );
      return new int[]{moved.x - origin.x, moved.z - origin.z};
   }

   /**
    * Port of the upstream renderer extras: the fluid gauge on the front face and the
    * input (blue) / output (orange) markers on the four configurable side ports A-D.
    * Coordinates are template space relative to the master block, as in upstream.
    */
   @Override
   protected void renderDynamic(TileEntityOilTank tile, float partialTicks, boolean reflected) {
      Tessellator t = Tessellator.instance;
      int mx = OilTankStructure.MASTER.x;
      int my = OilTankStructure.MASTER.y;
      int mz = OilTankStructure.MASTER.z;

      // Side ports: texture oiltank.png, input icon at u 0.0, output icon at u 0.1, v 0.5..0.6.
      t.startDrawingQuads();
      t.setColorOpaque_F(1F, 1F, 1F);
      for (OilTankState.Port port : OilTankState.Port.values()) {
         if (!port.isDynamic()) {
            continue;
         }
         double px = port.pos.x - mx;
         double py = port.pos.y - my;
         double pz = port.pos.z - mz;
         double u0 = tile.isOutput(port) ? 0.1 : 0.0;
         double u1 = u0 + 0.1;
         double v0 = 0.5;
         double v1 = 0.6;
         if (port.pos.x == 4) {
            double x = px + 1.001;
            t.setNormal(1F, 0F, 0F);
            t.addVertexWithUV(x, py, pz, u1, v1);
            t.addVertexWithUV(x, py + 1, pz, u1, v0);
            t.addVertexWithUV(x, py + 1, pz + 1, u0, v0);
            t.addVertexWithUV(x, py, pz + 1, u0, v1);
         } else {
            double x = px - 0.001;
            t.setNormal(-1F, 0F, 0F);
            t.addVertexWithUV(x, py, pz, u0, v1);
            t.addVertexWithUV(x, py, pz + 1, u1, v1);
            t.addVertexWithUV(x, py + 1, pz + 1, u1, v0);
            t.addVertexWithUV(x, py + 1, pz, u0, v0);
         }
      }
      t.draw();

      // Gauge: the model has a window recess at x 1..2, y 1.5..3 on the z = -2.9375 face.
      double gx0 = 1.0;
      double gx1 = 2.0;
      double gy0 = 1.5;
      double gy1 = 3.0;
      double gz = -2.9375 - 0.002;
      GL11.glDisable(GL11.GL_TEXTURE_2D);
      t.startDrawingQuads();
      t.setColorOpaque(34, 34, 34);
      t.setNormal(0F, 0F, -1F);
      t.addVertex(gx0, gy0, gz);
      t.addVertex(gx0, gy1, gz);
      t.addVertex(gx1, gy1, gz);
      t.addVertex(gx1, gy0, gz);
      t.draw();
      GL11.glEnable(GL11.GL_TEXTURE_2D);

      // Fluid level, drawn with the fluid's still icon.
      int amount = tile.getTankAmount();
      String name = tile.getTankFluidName();
      Fluid fluid = name == null ? null : FluidRegistry.getFluid(name);
      if (fluid == null || amount <= 0) {
         return;
      }
      IIcon icon = fluid.getStillIcon();
      if (icon == null) {
         icon = fluid.getIcon();
      }
      if (icon == null) {
         return;
      }
      float h = Math.min(1F, amount / (float)OilTankState.CAPACITY);
      Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
      int color = fluid.getColor();
      double x0 = gx0 + 0.0625;
      double x1 = gx1 - 0.0625;
      double yBottom = gy0 + 0.0625;
      double yTop = yBottom + h * (gy1 - gy0 - 0.125);
      double z = gz - 0.002;
      double u0 = icon.getMinU();
      double u1 = icon.getMaxU();
      double v1 = icon.getMaxV();
      double v0 = icon.getInterpolatedV(16.0 * (1.0 - h));
      t.startDrawingQuads();
      t.setColorOpaque((color >> 16) & 255, (color >> 8) & 255, color & 255);
      t.setNormal(0F, 0F, -1F);
      t.addVertexWithUV(x0, yBottom, z, u0, v1);
      t.addVertexWithUV(x0, yTop, z, u0, v0);
      t.addVertexWithUV(x1, yTop, z, u1, v0);
      t.addVertexWithUV(x1, yBottom, z, u1, v1);
      t.draw();
   }
}
